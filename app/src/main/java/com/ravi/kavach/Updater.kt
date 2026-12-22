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

    /** Jio वगैरह raw.githubusercontent.com रोकते हैं — इसलिए कई रास्ते */
    private val MIRRORS = listOf(
        APK_URL,
        "https://cdn.jsdelivr.net/gh/Ravijha11/Social-media-block@main/releases/Kavach.apk",
        "https://fastly.jsdelivr.net/gh/Ravijha11/Social-media-block@main/releases/Kavach.apk",
        "https://gcore.jsdelivr.net/gh/Ravijha11/Social-media-block@main/releases/Kavach.apk",
        "https://github.com/Ravijha11/Social-media-block/raw/refs/heads/main/releases/Kavach.apk",
    )

    private fun fetch(src: String, file: File): String? {
        try {
            var url = URL(src)
            var conn: HttpURLConnection
            var redirects = 0
            while (true) {
                conn = url.openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                conn.setRequestProperty("Cache-Control", "no-cache")
                val code = conn.responseCode
                if (code in 300..399 && redirects < 5) {
                    url = URL(url, conn.getHeaderField("Location"))
                    conn.disconnect()
                    redirects++
                    continue
                }
                if (code != 200) return "HTTP $code"
                break
            }
            conn.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
            return null
        } catch (e: Exception) {
            return e.message ?: e.javaClass.simpleName
        }
    }

    /** background thread से call करें। नतीजा message के रूप में लौटाता है। */
    fun downloadAndInstall(ctx: Context): String {
        val file = File(ctx.cacheDir, "kavach-update.apk")
        val current = try {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() }
        } catch (_: Exception) { 0L }
        var lastError = "कोई रास्ता नहीं मिला"
        var found = false
        var sawSame = false
        for (src in MIRRORS) {
            val err = fetch(src, file)
            if (err != null) { lastError = err; continue }
            // सही file है? (हमारा package, और नया version)
            @Suppress("DEPRECATION")
            val info = ctx.packageManager.getPackageArchiveInfo(file.path, 0)
            val code = info?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() } ?: -1L
            if (info?.packageName != ctx.packageName) { lastError = "खराब file"; continue }
            if (code <= current) { sawSame = true; continue }
            found = true
            break
        }
        if (!found) {
            return if (sawSame) "आपके पास पहले से नया version है ✓" else "Download नहीं हुआ: $lastError। Internet / दूसरा network आज़माएँ।"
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
