package com.mukul.kavach

import android.app.admin.DeviceAdminReceiver
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast

/** Device Owner / Device Admin receiver */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "Kavach: Device Owner चालू ✅", Toast.LENGTH_SHORT).show()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "Lock चल रहा है — Kavach बंद नहीं किया जा सकता।"
}

/** Phone restart / app update के बाद lock फिर से लागू करो। */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                WatchdogJob.schedule(context)
                Policy.enforce(context)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

/** Install / uninstall का नतीजा। बिना Device Owner के system confirmation माँगे तो वो screen खोलो। */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                // Lock के दौरान ये सिर्फ हमारे अपने update के लिए होता है
                if (intent.getBooleanExtra(Updater.EXTRA_IS_UPDATE, false)) {
                    confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try { context.startActivity(confirm) } catch (_: Exception) {}
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                if (intent.getBooleanExtra(Updater.EXTRA_IS_UPDATE, false)) {
                    Toast.makeText(context, "Kavach update हो गया ✅", Toast.LENGTH_LONG).show()
                }
            }
            else -> {
                if (intent.getBooleanExtra(Updater.EXTRA_IS_UPDATE, false)) {
                    val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "unknown"
                    Toast.makeText(context, "Update नहीं हुआ: $msg", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
