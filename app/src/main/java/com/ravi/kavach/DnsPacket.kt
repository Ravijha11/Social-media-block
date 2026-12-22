package com.ravi.kavach

/**
 * Network shield के लिए छोटा DNS/IPv4/UDP parser — कोई Android API नहीं, ताकि JVM पर test हो सके।
 * सिर्फ वही packets जो हमारे नकली DNS server (10.111.222.2:53) पर आते हैं।
 */
object DnsPacket {

    class Query(
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        val dns: ByteArray,
        val name: String,
    )

    private fun u16(b: ByteArray, o: Int) = ((b[o].toInt() and 0xFF) shl 8) or (b[o + 1].toInt() and 0xFF)
    private fun put16(b: ByteArray, o: Int, v: Int) { b[o] = (v ushr 8).toByte(); b[o + 1] = v.toByte() }

    /** tun से आया IPv4 UDP:53 packet → Query; कुछ और हो तो null */
    fun parse(buf: ByteArray, len: Int): Query? {
        if (len < 28) return null
        if ((buf[0].toInt() ushr 4) and 0xF != 4) return null
        val ihl = (buf[0].toInt() and 0xF) * 4
        if (ihl < 20 || len < ihl + 8) return null
        if (buf[9].toInt() and 0xFF != 17) return null                  // UDP नहीं
        if (u16(buf, 6) and 0x3FFF != 0) return null                    // fragment
        val total = minOf(u16(buf, 2), len)
        val dstPort = u16(buf, ihl + 2)
        if (dstPort != 53) return null
        val udpLen = u16(buf, ihl + 4)
        val dnsLen = minOf(udpLen - 8, total - ihl - 8)
        if (dnsLen < 17) return null
        val dns = buf.copyOfRange(ihl + 8, ihl + 8 + dnsLen)
        if (dns[2].toInt() and 0x80 != 0) return null                   // यह response है, query नहीं
        if (u16(dns, 4) < 1) return null
        val name = readName(dns) ?: return null
        return Query(
            srcIp = buf.copyOfRange(12, 16), dstIp = buf.copyOfRange(16, 20),
            srcPort = u16(buf, ihl), dstPort = dstPort, dns = dns, name = name,
        )
    }

    /** पहले question का नाम (lowercase, बिना आख़िरी dot) */
    fun readName(dns: ByteArray): String? {
        val sb = StringBuilder()
        var o = 12
        var guard = 0
        while (o < dns.size && guard++ < 64) {
            val l = dns[o].toInt() and 0xFF
            if (l == 0) return sb.toString().lowercase()
            if (l and 0xC0 != 0 || o + 1 + l > dns.size) return null      // queries में compression नहीं होता
            if (sb.isNotEmpty()) sb.append('.')
            for (i in 1..l) sb.append((dns[o + i].toInt() and 0xFF).toChar())
            o += 1 + l
        }
        return null
    }

    /** question section ख़त्म कहाँ होता है */
    private fun questionEnd(dns: ByteArray): Int {
        var o = 12
        while (o < dns.size) {
            val l = dns[o].toInt() and 0xFF
            if (l == 0) return minOf(o + 1 + 4, dns.size)
            o += 1 + l
        }
        return dns.size
    }

    private fun reply(dns: ByteArray, rcode: Int): ByteArray {
        val r = dns.copyOfRange(0, questionEnd(dns))
        r[2] = (0x80 or (dns[2].toInt() and 0x79)).toByte()  // QR + opcode + RD
        r[3] = (0x80 or rcode).toByte()                      // RA + rcode
        put16(r, 4, 1); put16(r, 6, 0); put16(r, 8, 0); put16(r, 10, 0)
        return r
    }

    /** "यह website है ही नहीं" */
    fun nxdomain(dns: ByteArray) = reply(dns, 3)

    /** upstream न मिले तो */
    fun servfail(dns: ByteArray) = reply(dns, 2)

    /** DNS answer को वापस IPv4/UDP packet में लपेटो (src/dst उल्टे) */
    fun wrap(q: Query, dnsResp: ByteArray): ByteArray {
        val total = 20 + 8 + dnsResp.size
        val p = ByteArray(total)
        p[0] = 0x45
        put16(p, 2, total)
        put16(p, 4, (System.nanoTime() and 0xFFFF).toInt())
        put16(p, 6, 0x4000)
        p[8] = 64
        p[9] = 17
        System.arraycopy(q.dstIp, 0, p, 12, 4)
        System.arraycopy(q.srcIp, 0, p, 16, 4)
        put16(p, 10, checksum(p, 0, 20, 0))
        put16(p, 20, q.dstPort)
        put16(p, 22, q.srcPort)
        put16(p, 24, 8 + dnsResp.size)
        System.arraycopy(dnsResp, 0, p, 28, dnsResp.size)
        // UDP checksum (pseudo header के साथ)
        var pseudo = 0L
        for (i in 12 until 20 step 2) pseudo += u16(p, i)
        pseudo += 17 + (8 + dnsResp.size)
        var c = checksum(p, 20, 8 + dnsResp.size, pseudo)
        if (c == 0) c = 0xFFFF
        put16(p, 26, c)
        return p
    }

    fun checksum(b: ByteArray, off: Int, len: Int, initial: Long): Int {
        var sum = initial
        var i = off
        while (i + 1 < off + len) { sum += u16(b, i); i += 2 }
        if (i < off + len) sum += (b[i].toInt() and 0xFF) shl 8
        while (sum ushr 16 != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
        return (sum.inv() and 0xFFFF).toInt()
    }
}

/** कौन सा नाम DNS पर बंद होगा — pure logic (test होती है) */
object DnsFilter {
    /** ये कभी नहीं रुकेंगे (WhatsApp वगैरह इनका इस्तेमाल करते हैं) */
    val ALLOW = setOf("graph.facebook.com", "whatsapp.com", "whatsapp.net")

    /** DNS से बंद होने वाले domains: categories + custom, बिना path वाले */
    fun domainsFor(cats: Set<String>, custom: Collection<String>): Set<String> {
        val skip = setOf(Category.WA_BUSINESS.id, Category.YT_SHORTS.id, Category.OTHER_BROWSERS.id)
        val out = HashSet<String>()
        for (c in Category.entries) {
            if (c.id !in cats || c.id in skip) continue
            for (d in c.domains + c.dnsExtra) if (!d.contains('/')) out.add(d.lowercase())
        }
        for (d in custom) {
            val clean = d.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trim('/', ' ')
            if (clean.isNotEmpty() && !clean.contains('/') && clean.contains('.')) out.add(clean)
        }
        return out
    }

    private fun matches(name: String, set: Set<String>): Boolean {
        var n = name.trimEnd('.')
        while (true) {
            if (n in set) return true
            val dot = n.indexOf('.')
            if (dot < 0) return false
            n = n.substring(dot + 1)
        }
    }

    fun isBlocked(name: String, blocked: Set<String>): Boolean {
        val n = name.lowercase().trimEnd('.')
        if (n.isEmpty() || matches(n, ALLOW)) return false
        return matches(n, blocked)
    }
}
