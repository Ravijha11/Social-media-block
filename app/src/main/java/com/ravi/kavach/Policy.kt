package com.ravi.kavach

import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityManager
import org.json.JSONArray

/**
 * Device Owner की ताक़त से system-level lock.
 * सारे functions background thread से call करें (DNS वाला काम slow है)।
 */
object Policy {
    private const val TAG = "KavachPolicy"
    const val DNS_HOST = "family-filter-dns.cleanbrowsing.org"

    /** यही restriction "lock चल रहा है" का निशान भी है (tamper पकड़ने के लिए)। */
    private const val MARKER = UserManager.DISALLOW_SAFE_BOOT

    private fun lockRestrictions(): List<String> = buildList {
        add(UserManager.DISALLOW_SAFE_BOOT)                 // Safe mode बंद
        add(UserManager.DISALLOW_FACTORY_RESET)             // Settings से reset बंद
        add(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)   // APK file से install बंद
        add(UserManager.DISALLOW_CONFIG_VPN)                // VPN से bypass बंद
        add(UserManager.DISALLOW_DEBUGGING_FEATURES)        // ADB / Developer options बंद
        add(UserManager.DISALLOW_ADD_USER)                  // दूसरा user/guest बंद
        add(UserManager.DISALLOW_ADD_MANAGED_PROFILE)       // Work profile बंद
        if (Build.VERSION.SDK_INT >= 28) {
            add(UserManager.DISALLOW_USER_SWITCH)
            add(UserManager.DISALLOW_CONFIG_DATE_TIME)      // date/time बदलना बंद
        }
        if (Build.VERSION.SDK_INT >= 29) {
            add(UserManager.DISALLOW_CONFIG_PRIVATE_DNS)    // Private DNS बदलना बंद
            add(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY)
        }
        if (Build.VERSION.SDK_INT >= 34) add("no_add_clone_profile") // Dual apps / Second space बंद
        if (Build.VERSION.SDK_INT >= 35) add("no_add_private_profile") // Private space बंद
    }

    fun admin(ctx: Context) = ComponentName(ctx, AdminReceiver::class.java)
    private fun dpm(ctx: Context) = ctx.getSystemService(DevicePolicyManager::class.java)

    fun isDeviceOwner(ctx: Context): Boolean = dpm(ctx).isDeviceOwnerApp(ctx.packageName)

    private fun markerSet(ctx: Context): Boolean = try {
        dpm(ctx).getUserRestrictions(admin(ctx)).getBoolean(MARKER, false)
    } catch (_: Exception) { false }

    // -------------------------------------------------------------- main loop

    /** हर थोड़ी देर में चलता है: lock लागू रखो / समय पूरा हो तो हटाओ / छेड़छाड़ पकड़ो। */
    @Synchronized
    fun enforce(ctx: Context) {
        LockStore.init(ctx)
        val owner = isDeviceOwner(ctx)

        // Data clear करके lock तोड़ने की कोशिश: system में restriction है पर app का data खाली
        if (owner && LockStore.isIdle() && markerSet(ctx)) {
            Log.w(TAG, "Tamper detected → lock restart")
            LockStore.restartAfterTamper()
        }

        if (LockStore.needsLift()) {
            liftLock(ctx)
            return
        }
        if (!LockStore.isActive()) return

        ensureAccessibility(ctx)
        if (!owner) return
        applyRestrictions(ctx)
        applyChromePolicy(ctx)
        ensureShield(ctx)
        applyPrivateDns(ctx)
        scanInstalled(ctx)
        grantNotifications(ctx)
        ProtectionService.start(ctx)
    }

    private fun grantNotifications(ctx: Context) {
        if (Build.VERSION.SDK_INT < 33) return
        try {
            dpm(ctx).setPermissionGrantState(
                admin(ctx), ctx.packageName, android.Manifest.permission.POST_NOTIFICATIONS,
                DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED,
            )
        } catch (_: Exception) {}
    }

    fun startLock(ctx: Context, days: Long): Boolean {
        if (!LockStore.start(days)) return false
        enforce(ctx)
        return true
    }

    private fun applyRestrictions(ctx: Context) {
        val d = dpm(ctx); val a = admin(ctx)
        for (r in lockRestrictions()) {
            try { d.addUserRestriction(a, r) } catch (e: Exception) { Log.w(TAG, "restriction $r: $e") }
        }
        try { d.setUninstallBlocked(a, ctx.packageName, true) } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 30) {
            try { d.setAutoTimeEnabled(a, true) } catch (_: Exception) {}
        }
    }

    /** Chrome की अपनी enterprise policies: websites block, SafeSearch, Incognito बंद। */
    private fun applyChromePolicy(ctx: Context) {
        val b = Bundle().apply {
            putString("URLBlocklist", JSONArray(Rules.blockedDomains()).toString())
            putBoolean("ForceGoogleSafeSearch", true)
            putInt("IncognitoModeAvailability", 1)
            putString("DnsOverHttpsMode", "off")
            if (Rules.isOn(Category.ADULT)) putInt("SafeSitesFilterBehavior", 1)
        }
        try { dpm(ctx).setApplicationRestrictions(admin(ctx), Rules.CHROME, b) } catch (e: Exception) { Log.w(TAG, "chrome: $e") }
    }

    /**
     * Network shield (हमारा DNS-only VPN) चलता रहे — Device Owner इसे always-on बनाता है,
     * इसलिए user इसे बंद नहीं कर सकता और system खुद इसे दोबारा चालू करता है।
     */
    fun ensureShield(ctx: Context) {
        if (!isDeviceOwner(ctx) || !LockStore.isActive()) return
        val d = dpm(ctx); val a = admin(ctx)
        try {
            if (d.getAlwaysOnVpnPackage(a) != ctx.packageName) d.setAlwaysOnVpnPackage(a, ctx.packageName, false)
        } catch (e: Exception) { Log.w(TAG, "always-on vpn: $e") }
        if (!DnsVpnService.running && !DnsVpnService.paused) {
            try {
                if (android.net.VpnService.prepare(ctx) == null) ctx.startService(Intent(ctx, DnsVpnService::class.java))
            } catch (e: Exception) { Log.w(TAG, "shield start: $e") }
        }
    }

    /**
     * DNS filter:
     * - Shield चल रहा है → सारे DNS उसी से (वो अंदर से CleanBrowsing Family इस्तेमाल करता है)
     * - Shield नहीं चला → Private DNS = CleanBrowsing Family (adult filter फिर भी रहे)
     */
    fun applyPrivateDns(ctx: Context) {
        if (Build.VERSION.SDK_INT < 29 || !isDeviceOwner(ctx)) return
        val d = dpm(ctx); val a = admin(ctx)
        try {
            val mode = d.getGlobalPrivateDnsMode(a)
            if (DnsVpnService.running) {
                if (mode != DevicePolicyManager.PRIVATE_DNS_MODE_OPPORTUNISTIC) d.setGlobalPrivateDnsModeOpportunistic(a)
            } else if (Rules.isOn(Category.ADULT)) {
                val already = mode == DevicePolicyManager.PRIVATE_DNS_MODE_PROVIDER_HOSTNAME && d.getGlobalPrivateDnsHost(a) == DNS_HOST
                if (!already) d.setGlobalPrivateDnsModeSpecifiedHost(a, DNS_HOST)
            }
        } catch (e: Exception) { Log.w(TAG, "dns: $e") }
    }

    /**
     * Phone के सारे apps जाँचो:
     * - Lock से पहले के blocked apps → छुपा दो (data बचा रहता है, lock के बाद वापस)
     * - Lock के दौरान install हुए blocked apps → छुपाओ और पूरी तरह uninstall
     */
    @Suppress("DEPRECATION")
    fun scanInstalled(ctx: Context) {
        if (!isDeviceOwner(ctx) || !LockStore.isActive()) return
        val d = dpm(ctx); val a = admin(ctx)
        val pm = ctx.packageManager
        val installed = try { pm.getInstalledPackages(0) } catch (_: Exception) { emptyList() }
        val started = LockStore.startedAt()
        val hidden = LockStore.hiddenApps()
        for (p in installed) {
            val pkg = p.packageName
            if (!Rules.isBlockedPackage(ctx, pkg)) continue
            val newInstall = started > 0 && p.firstInstallTime > started && pkg !in hidden
            try { d.setApplicationHidden(a, pkg, true) } catch (_: Exception) {}
            if (newInstall) uninstallSilently(ctx, pkg) else LockStore.addHidden(pkg)
        }
    }

    /** नया app install हुआ (या blocked app खुला): blocked है तो छुपाओ; lock के बाद install हुआ हो तो हटा भी दो। */
    @Suppress("DEPRECATION")
    fun onPackageAdded(ctx: Context, pkg: String) {
        LockStore.init(ctx)
        Rules.invalidateCaches(pkg)
        if (!LockStore.isActive() || !Rules.isBlockedPackage(ctx, pkg)) return
        if (!isDeviceOwner(ctx)) return
        try { dpm(ctx).setApplicationHidden(admin(ctx), pkg, true) } catch (_: Exception) {}
        if (pkg in LockStore.hiddenApps()) return // पुराना app था — बस छुपा रहने दो
        val installedAt = try { ctx.packageManager.getPackageInfo(pkg, 0).firstInstallTime } catch (_: Exception) { Long.MAX_VALUE }
        val started = LockStore.startedAt()
        if (started > 0 && installedAt > started) uninstallSilently(ctx, pkg) else LockStore.addHidden(pkg)
    }

    fun uninstallSilently(ctx: Context, pkg: String) {
        try {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(
                ctx, pkg.hashCode(), Intent(ctx, InstallResultReceiver::class.java), flags,
            )
            ctx.packageManager.packageInstaller.uninstall(pkg, pi.intentSender)
        } catch (e: Exception) { Log.w(TAG, "uninstall $pkg: $e") }
    }

    /** समय पूरा → सब कुछ वापस normal. */
    private fun liftLock(ctx: Context) {
        if (isDeviceOwner(ctx)) {
            val d = dpm(ctx); val a = admin(ctx)
            for (r in lockRestrictions()) {
                if (r == MARKER) continue
                try { d.clearUserRestriction(a, r) } catch (_: Exception) {}
            }
            try { d.setUninstallBlocked(a, ctx.packageName, false) } catch (_: Exception) {}
            try { d.setApplicationRestrictions(a, Rules.CHROME, Bundle()) } catch (_: Exception) {}
            try { d.setAlwaysOnVpnPackage(a, null, false) } catch (_: Exception) {}
            DnsVpnService.shutdown()
            if (Build.VERSION.SDK_INT >= 29) {
                try { d.setGlobalPrivateDnsModeOpportunistic(a) } catch (_: Exception) {}
            }
            for (pkg in LockStore.hiddenApps()) {
                try { d.setApplicationHidden(a, pkg, false) } catch (_: Exception) {}
            }
            LockStore.clearHidden()
            // निशान सबसे आख़िर में हटाओ, ताकि बीच में crash हो तो दोबारा lift हो सके
            try { d.clearUserRestriction(a, MARKER) } catch (_: Exception) {}
        }
        LockStore.markIdle()
    }

    fun allowSelfUpdate(ctx: Context) {
        if (!isDeviceOwner(ctx)) return
        val d = dpm(ctx); val a = admin(ctx)
        val rs = buildList {
            add(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
            if (Build.VERSION.SDK_INT >= 29) add(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY)
        }
        for (r in rs) try { d.clearUserRestriction(a, r) } catch (_: Exception) {}
    }

    /** Lock खत्म होने के बाद ही Device Owner हटाया जा सकता है। */
    fun removeDeviceOwner(ctx: Context): Boolean {
        if (LockStore.isActive() || !isDeviceOwner(ctx)) return false
        return try {
            dpm(ctx).clearDeviceOwnerApp(ctx.packageName)
            true
        } catch (_: Exception) { false }
    }

    // ---------------------------------------------------------- accessibility

    fun isAccessibilityOn(ctx: Context): Boolean {
        val am = ctx.getSystemService(AccessibilityManager::class.java)
        return am.getEnabledAccessibilityServiceList(-1 /* FEEDBACK_ALL_MASK */)
            .any { it.resolveInfo.serviceInfo.packageName == ctx.packageName }
    }

    fun hasSecureSettings(ctx: Context): Boolean =
        ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    /** WRITE_SECURE_SETTINGS मिली हो तो accessibility अपने-आप चालू कर दो (कोई बंद करे तो फिर चालू)। */
    fun ensureAccessibility(ctx: Context): Boolean {
        if (isAccessibilityOn(ctx)) return true
        if (!hasSecureSettings(ctx)) return false
        return try {
            val me = ComponentName(ctx, GuardService::class.java).flattenToString()
            val cr = ctx.contentResolver
            val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            if (!current.split(':').contains(me)) {
                val updated = if (current.isBlank()) me else "$current:$me"
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
            }
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            true
        } catch (e: Exception) { Log.w(TAG, "a11y: $e"); false }
    }
}
