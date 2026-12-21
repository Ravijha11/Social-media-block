package com.ravi.kavach

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * GitHub Releases से नया Kavach डाउनलोड करके install करता है।
 * Lock के दौरान APK file से install बंद रहता है, इसलिए update का यही रास्ता है।
 * (Device Owner होने पर ये बिना पूछे install हो जाता है।)
 */
object Updater {
    const val EXTRA_IS_UPDATE = "kavach_is_update"
    const val APK_URL = "https://raw.githubusercontent.com/Ravijha11/Social-media-block/main/releases/Kavach.apk"

    /** background thread से call करें। नतीजा message के रूप में लौटाता है। */
    fun downloadAndInstall(ctx: Context): String {
        val file = File(ctx.cacheDir, "kavach-update.apk")
        try {
            var url = URL(APK_URL)
            var conn: HttpURLConnection
            var redirects = 0
            while (true) {
                conn = url.openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                val code = conn.responseCode
                if (code in 300..399 && redirects < 5) {
                    url = URL(url, conn.getHeaderField("Location"))
                    conn.disconnect()
                    redirects++
                    continue
                }
                if (code != 200) return "Download नहीं हुआ (HTTP $code)। Repo public है और releases/Kavach.apk मौजूद है?"
                break
            }
            conn.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
        } catch (e: Exception) {
            return "Download नहीं हुआ: ${e.message}"
        }

        // Lock के दौरान "unknown sources" बंद रहता है — Kavach के अपने update के लिए कुछ पल को खोलो।
        // (अगला enforce इसे फिर से लगा देता है)
        Policy.allowSelfUpdate(ctx)
        return try {
            val installer = ctx.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            if (Build.VERSION.SDK_INT >= 31) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("kavach", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pi = PendingIntent.getBroadcast(
                    ctx, 7001,
                    Intent(ctx, InstallResultReceiver::class.java).putExtra(EXTRA_IS_UPDATE, true),
                    flags,
                )
                session.commit(pi.intentSender)
            }
            "Download हो गया, install हो रहा है… App थोड़ी देर में restart होगा।"
        } catch (e: Exception) {
            "Install नहीं हुआ: ${e.message}"
        }
    }
}
