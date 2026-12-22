package com.ravi.kavach

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Lock के दौरान हमेशा चलने वाली service (छोटी-सी notification के साथ)।
 * - नया app install होते ही पकड़ती है (Xiaomi/OnePlus background में भी)
 * - हर 30 सेकंड phone जाँचती है: blocked app दिखे तो छुपाओ/हटाओ, Guard बंद हो तो चालू करो
 */
class ProtectionService : Service() {

    @Volatile private var running = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pkg = intent.data?.schemeSpecificPart ?: return
            Thread { Policy.onPackageAdded(applicationContext, pkg) }.start()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        LockStore.init(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        try {
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), type)
        } catch (_: Exception) {
            stopSelf(); return START_NOT_STICKY
        }
        if (!running) {
            running = true
            Thread {
                var lastText = ""
                while (running) {
                    try {
                        if (!LockStore.isActive()) {
                            Policy.enforce(applicationContext) // समय पूरा → lift
                            running = false
                            break
                        }
                        Policy.scanInstalled(applicationContext)
                    Policy.ensureShield(applicationContext)
                    Policy.applyPrivateDns(applicationContext)
                        Policy.ensureAccessibility(applicationContext)
                        val text = notifText()
                        if (text != lastText) {
                            lastText = text
                            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
                        }
                    } catch (_: Exception) {}
                    try { Thread.sleep(20_000) } catch (_: InterruptedException) { break }
                }
                stopSelf()
            }.start()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        try { unregisterReceiver(packageReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun notifText(): String {
        val days = LockStore.remainingMs() / (24L * 60 * 60 * 1000)
        return "Strict Mode · $days days left"
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Kavach protection", NotificationManager.IMPORTANCE_MIN).apply {
                    setShowBadge(false)
                    description = "Shows while Strict Mode is protecting this device"
                },
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Kavach is protecting you")
            .setContentText(notifText())
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(open)
            .build()
    }

    companion object {
        private const val CHANNEL = "protection"
        private const val NOTIF_ID = 77

        fun start(ctx: Context) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, ProtectionService::class.java))
            } catch (_: Exception) {}
        }
    }
}
