package com.ravi.kavach

import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.OsConstants
import android.util.Log
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors

/**
 * Network shield: एक local "VPN" जो सिर्फ DNS देखता है (बाकी internet सीधा जाता है)।
 * Instagram / Facebook / Telegram / Snapchat वगैरह के domains हर app में बंद —
 * Chrome हो, Google app हो, Gmail का link हो या किसी app का अंदर का browser।
 * Device Owner इसे "always-on" रखता है, इसलिए बंद नहीं होता।
 */
class DnsVpnService : VpnService() {

    companion object {
        private const val TAG = "KavachDns"
        private const val ADDR = "10.111.222.1"
        const val DNS = "10.111.222.2"

        @Volatile var running = false
            private set
        @Volatile private var instance: DnsVpnService? = null

        /** Study app सामने है → shield कुछ देर के लिए रुका */
        @Volatile var paused = false
            private set

        /** Lock ख़त्म → shield बंद */
        fun shutdown() { paused = false; instance?.stopTunnel(); instance?.stopSelf() }

        fun pause() {
            if (paused) return
            paused = true
            instance?.stopTunnel()
            Log.i(TAG, "paused for study app")
        }

        fun resume() {
            if (!paused) return
            paused = false
            instance?.let { svc -> Thread { svc.startTunnel() }.start() }
            Log.i(TAG, "resumed")
        }

        /** Study apps की list बदली → tunnel नई list के साथ */
        fun reload() {
            val svc = instance ?: return
            if (paused) return
            Thread { svc.stopTunnel(); svc.startTunnel() }.start()
        }

        // CleanBrowsing Family (adult filter भी) → फिर phone का अपना DNS (ताकि internet कभी न टूटे)
        private val FAMILY = listOf("185.228.168.168", "185.228.169.168", "2a0d:2a00:1::", "2a0d:2a00:2::")
    }

    private var tun: ParcelFileDescriptor? = null
    private var reader: Thread? = null
    private val pool = Executors.newFixedThreadPool(4)
    @Volatile private var preferred = 0
    @Volatile private var blocked: Set<String> = emptySet()
    @Volatile private var blockedAt = 0L

    override fun onCreate() {
        super.onCreate()
        instance = this
        LockStore.init(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!LockStore.isActive()) {
            stopTunnel(); stopSelf()
            return START_NOT_STICKY
        }
        if (!paused) Thread { startTunnel() }.start()
        return START_STICKY
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        pool.shutdownNow()
        if (instance === this) instance = null
        super.onDestroy()
    }

    @Synchronized
    private fun startTunnel() {
        if (tun != null || paused) return
        try {
            val b = Builder()
                .setSession("Kavach network shield")
                .addAddress(ADDR, 32)
                .addDnsServer(DNS)
                .addRoute(DNS, 32)
                .setMtu(1500)
                .setBlocking(true)
            // सिर्फ DNS हमारे पास आए; बाकी IPv4/IPv6 traffic सीधा जाए
            try { b.allowFamily(OsConstants.AF_INET) } catch (_: Exception) {}
            try { b.allowFamily(OsConstants.AF_INET6) } catch (_: Exception) {}
            if (Build.VERSION.SDK_INT >= 29) b.setMetered(false)
            // Study apps को VPN दिखे ही नहीं
            for (pkg in LockStore.shieldExempt()) {
                try { b.addDisallowedApplication(pkg) } catch (_: Exception) {}
            }
            val fd = b.establish() ?: run { Log.w(TAG, "establish() = null"); return }
            tun = fd
            running = true
            reader = Thread({ readLoop(fd) }, "kavach-dns").apply { start() }
            Log.i(TAG, "shield up")
        } catch (e: Exception) {
            Log.w(TAG, "start: $e")
            stopTunnel()
        }
    }

    @Synchronized
    private fun stopTunnel() {
        running = false
        reader?.interrupt(); reader = null
        try { tun?.close() } catch (_: Exception) {}
        tun = null
    }

    private fun currentBlocked(): Set<String> {
        val now = SystemClock.elapsedRealtime()
        if (now - blockedAt > 60_000 || blocked.isEmpty()) {
            blocked = DnsFilter.domainsFor(LockStore.enabledCategories(), LockStore.customDomains())
            blockedAt = now
        }
        return blocked
    }

    private fun readLoop(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buf = ByteArray(32767)
        while (!Thread.currentThread().isInterrupted) {
            val n = try { input.read(buf) } catch (_: Exception) { break }
            if (n <= 0) { if (n < 0) break; continue }
            val q = try { DnsPacket.parse(buf, n) } catch (_: Exception) { null } ?: continue
            try { pool.execute { answer(q, output) } } catch (_: Exception) {}
        }
        Log.i(TAG, "reader stopped")
    }

    private fun answer(q: DnsPacket.Query, output: FileOutputStream) {
        val resp = try {
            if (LockStore.isActiveFast() && DnsFilter.isBlocked(q.name, currentBlocked())) DnsPacket.nxdomain(q.dns)
            else forward(q.dns) ?: DnsPacket.servfail(q.dns)
        } catch (_: Exception) { DnsPacket.servfail(q.dns) }
        try {
            val packet = DnsPacket.wrap(q, resp)
            synchronized(output) { output.write(packet) }
        } catch (_: Exception) {}
    }

    private fun upstreams(): List<String> {
        val list = ArrayList<String>(FAMILY)
        try {
            val cm = getSystemService(ConnectivityManager::class.java)
            @Suppress("DEPRECATION")
            for (net in cm.allNetworks) {
                val caps = cm.getNetworkCapabilities(net) ?: continue
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
                cm.getLinkProperties(net)?.dnsServers?.forEach { a -> a.hostAddress?.let { if (it !in list) list.add(it) } }
            }
        } catch (_: Exception) {}
        return list
    }

    private fun forward(dns: ByteArray): ByteArray? {
        val ups = upstreams()
        val order = ups.indices.sortedBy { if (it == preferred) -1 else it }
        for (i in order) {
            val r = ask(ups[i], dns)
            if (r != null) { preferred = i; return r }
        }
        return null
    }

    private fun ask(server: String, dns: ByteArray): ByteArray? = try {
        DatagramSocket().use { s ->
            protect(s)               // यह socket खुद VPN में न घूमे
            s.soTimeout = 2500
            s.send(DatagramPacket(dns, dns.size, InetAddress.getByName(server), 53))
            val rb = ByteArray(4096)
            val rp = DatagramPacket(rb, rb.size)
            var out: ByteArray? = null
            val deadline = SystemClock.elapsedRealtime() + 2500
            while (out == null && SystemClock.elapsedRealtime() < deadline) {
                s.receive(rp)
                // सही जवाब (same transaction id) ही लो
                if (rp.length >= 12 && rb[0] == dns[0] && rb[1] == dns[1]) out = rb.copyOf(rp.length)
            }
            out
        }
    } catch (_: Exception) { null }
}
