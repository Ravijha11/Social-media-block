package com.ravi.kavach

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat

/**
 * असली पहरेदार (guard).
 * 1. Blocked app सामने आए → Home + "Blocked" screen
 * 2. Chrome / Google / YouTube / Play Store में गलत search या blocked website → text साफ़ + वापस
 * 3. YouTube Shorts → वापस
 * 4. Play Store में blocked app का page / search → वापस
 * 5. Settings की वो screens जहाँ से Kavach बंद हो सकता है → वापस
 */
class GuardService : AccessibilityService() {

    private val guardedSettings = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.miui.securitycenter",       // Xiaomi / Redmi / Poco
        "com.miui.securityadd",
        "com.coloros.safecenter",        // Oppo / Realme / OnePlus
        "com.oplus.safecenter",
        "com.oneplus.security",
        "com.samsung.android.lool",
    )

    private val searchSurfaces = setOf(
        Rules.CHROME, Rules.GOOGLE_APP, Rules.YOUTUBE, Rules.PLAY_STORE,
    )

    private val shortsIds = listOf(
        "com.google.android.youtube:id/reel_recycler",
        "com.google.android.youtube:id/reel_player_page_container",
        "com.google.android.youtube:id/reel_watch_player",
        "com.google.android.youtube:id/shorts_container",
    )

    // ---- network shield ↔ study apps
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val resumeLater = Runnable { DnsVpnService.resume() }
    private var fgPkg = ""
    private var fgSince = 0L
    private var lastScanAt = 0L
    @Volatile private var launchers: Set<String>? = null
    private val userAppCache = HashMap<String, Boolean>()

    private var lastActionAt = 0L
    private var lastEnforceAt = 0L

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pkg = intent.data?.schemeSpecificPart ?: return
            Thread { Policy.onPackageAdded(applicationContext, pkg) }.start()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        LockStore.init(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        Thread { Policy.enforce(applicationContext) }.start()
    }

    override fun onDestroy() {
        try { unregisterReceiver(packageReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        // Focus session: YouTube भी बंद (Strict Mode चले या न चले)
        if (pkg == Rules.YOUTUBE && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            LockStore.focusBlocksYoutube()
        ) {
            goHomeAndShow("YouTube is paused while you focus")
            return
        }

        if (!LockStore.isActiveFast()) return

        // हर 10 मिनट में policies दोबारा लागू
        val now = SystemClock.elapsedRealtime()
        if (now - lastEnforceAt > 10 * 60_000) {
            lastEnforceAt = now
            Thread { Policy.enforce(applicationContext) }.start()
        }

        shieldFollow(event, pkg)
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED && pkg !in guardedSettings) return

        // 1) Blocked app — बाहर भेजो और (नया install हो तो) हटा दो
        if (Rules.isBlockedPackage(this, pkg)) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || throttleOk()) {
                goHomeAndShow("${appLabel(pkg)} is blocked", pkg)
                Thread { Policy.onPackageAdded(applicationContext, pkg) }.start()
            }
            return
        }

        // 2) Search box में typing
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED && pkg in searchSurfaces) {
            val typed = event.text?.joinToString(" ") ?: ""
            val bad = if (pkg == Rules.PLAY_STORE) Rules.playStoreSearchBlocked(typed) else Rules.isAdultText(typed)
            if (bad || (pkg == Rules.CHROME && Rules.findBlockedDomain(typed) != null)) {
                event.source?.let { clearText(it) }
                if (throttleOk()) showBlocked(if (pkg == Rules.PLAY_STORE) "This app is locked" else "That search is blocked")
            }
            return
        }

        when (pkg) {
            Rules.CHROME -> checkChrome()
            Rules.YOUTUBE -> if (Rules.isOn(Category.YT_SHORTS)) checkShorts()
            Rules.PLAY_STORE -> checkPlayStore()
            Rules.GOOGLE_APP -> checkEditableTexts { Rules.isAdultText(it) }
            in guardedSettings -> checkSettings()
        }
    }

    // ----------------------------------------------------------------- checks

    private fun checkChrome() {
        val root = rootInActiveWindow ?: return
        val bars = root.findAccessibilityNodeInfosByViewId("com.android.chrome:id/url_bar")
        for (bar in bars) {
            val text = bar.text?.toString() ?: continue
            val domain = Rules.findBlockedDomain(text)
            if (domain != null || Rules.isAdultText(text)) {
                if (!throttleOk()) return
                if (bar.isFocused) clearText(bar)
                performGlobalAction(GLOBAL_ACTION_BACK)
                showBlocked(if (domain != null) "$domain is blocked" else "That page is blocked")
                return
            }
        }
    }

    private fun checkShorts() {
        val root = rootInActiveWindow ?: return
        for (id in shortsIds) {
            if (root.findAccessibilityNodeInfosByViewId(id).isNotEmpty()) {
                if (throttleOk()) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    LockStore.incrementBlockCount()
                }
                return
            }
        }
    }

    private val installWords = setOf("install", "update", "open", "get", "इंस्टॉल करें", "इंस्टॉल", "अपडेट करें", "खोलें")

    /**
     * Play Store: हर Install/Open बटन के आस-पास (उसी card/row में) app का नाम देखो।
     * Phone, tablet (दो-pane layout) और search results — सब में काम करता है।
     */
    private fun checkPlayStore() {
        val root = rootInActiveWindow ?: return
        if (checkEditableTexts(root) { Rules.playStoreSearchBlocked(it) }) return
        val buttons = ArrayList<AccessibilityNodeInfo>()
        collectInstallButtons(root, buttons, 0)
        for (b in buttons) {
            var container: AccessibilityNodeInfo? = b
            repeat(4) { container = container?.parent ?: container }
            val texts = ArrayList<String>()
            container?.let { collectTexts(it, texts, 0, limit = 80) }
            if (texts.any { Rules.playStoreTitleBlocked(it) }) {
                if (throttleOk()) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    showBlocked("This app can't be installed")
                }
                return
            }
        }
    }

    private fun collectInstallButtons(node: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (depth > 35 || out.size > 40) return
        val t = (node.text ?: node.contentDescription)?.toString()?.trim()?.lowercase()
        if (t != null && (t in installWords || t.startsWith("install "))) out.add(node)
        for (i in 0 until node.childCount) node.getChild(i)?.let { collectInstallButtons(it, out, depth + 1) }
    }

    private fun checkSettings() {
        val root = rootInActiveWindow ?: return
        val label = getString(R.string.app_name)
        if (root.findAccessibilityNodeInfosByText(label).isNotEmpty()) {
            if (throttleOk()) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                performGlobalAction(GLOBAL_ACTION_HOME)
                showBlocked("Kavach settings are locked")
            }
        }
    }

    /** जो भी editable box दिख रहा है, उसका text जाँचो; गलत हो तो साफ़ करो। */
    private fun checkEditableTexts(root: AccessibilityNodeInfo? = rootInActiveWindow, bad: (String) -> Boolean): Boolean {
        root ?: return false
        val editables = ArrayList<AccessibilityNodeInfo>()
        collectEditables(root, editables, 0)
        for (n in editables) {
            val t = n.text?.toString() ?: continue
            if (t.isNotBlank() && bad(t)) {
                clearText(n)
                if (throttleOk()) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    showBlocked("That search is blocked")
                }
                return true
            }
        }
        return false
    }

    // ---------------------------------------------------------------- helpers

    private fun collectEditables(node: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (depth > 25 || out.size > 10) return
        if (node.isEditable) out.add(node)
        for (i in 0 until node.childCount) node.getChild(i)?.let { collectEditables(it, out, depth + 1) }
    }

    private fun collectTexts(node: AccessibilityNodeInfo, out: MutableList<String>, depth: Int, limit: Int = 300) {
        if (depth > 30 || out.size > limit) return
        node.text?.toString()?.let { if (it.isNotBlank()) out.add(it) }
        node.contentDescription?.toString()?.let { if (it.isNotBlank() && it.length < 60) out.add(it) }
        for (i in 0 until node.childCount) node.getChild(i)?.let { collectTexts(it, out, depth + 1, limit) }
    }

    private fun clearText(node: AccessibilityNodeInfo) {
        try {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
            }
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } catch (_: Exception) {}
    }

    private fun throttleOk(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastActionAt < 800) return false
        lastActionAt = now
        return true
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationInfo(pkg, 0).loadLabel(packageManager).toString()
    } catch (_: Exception) { "This app" }

    private fun goHomeAndShow(reason: String, pkg: String? = null) {
        lastActionAt = SystemClock.elapsedRealtime()
        performGlobalAction(GLOBAL_ACTION_HOME)
        showBlocked(reason, pkg)
    }

    private fun showBlocked(reason: String, pkg: String? = null) {
        LockStore.incrementBlockCount()
        val intent = Intent(this, BlockedActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(BlockedActivity.EXTRA_REASON, reason)
            if (pkg != null) putExtra(BlockedActivity.EXTRA_PKG, pkg)
        }
        try { startActivity(intent) } catch (_: Exception) {}
    }

    // ------------------------------------------------- shield ↔ study apps

    private fun launcherPackages(): Set<String> = launchers ?: try {
        packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet().also { launchers = it }
    } catch (_: Exception) { emptySet() }

    /** असली app (launcher से खुलने वाला), keyboard/system popup नहीं */
    private fun isUserFacingApp(pkg: String): Boolean = userAppCache.getOrPut(pkg) {
        try {
            val imes = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                .inputMethodList.map { it.packageName }
            packageManager.getLaunchIntentForPackage(pkg) != null && pkg !in imes
        } catch (_: Exception) { false }
    }

    private fun labelOf(pkg: String): String = try {
        packageManager.getApplicationInfo(pkg, 0).loadLabel(packageManager).toString()
    } catch (_: Exception) { "" }

    /**
     * Study app (जो VPN देखकर नहीं चलता) सामने आए → shield रोको।
     * कोई और app खुले → shield वापस। Home screen पर 45 सेकंड बाद वापस (ताकि app दोबारा खोल सकें)।
     */
    private fun shieldFollow(event: AccessibilityEvent, pkg: String) {
        val now = SystemClock.elapsedRealtime()
        val exempt = LockStore.shieldExempt()
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                // Home screen पर study app के icon पर tap — app खुलने से पहले ही shield हटा दो
                if (exempt.isNotEmpty() && pkg in launcherPackages()) {
                    val t = ((event.text?.joinToString(" ") ?: "") + " " + (event.contentDescription ?: "")).lowercase().trim()
                    if (t.isNotEmpty() && exempt.any { val l = labelOf(it).lowercase(); l.isNotEmpty() && t.contains(l) }) {
                        handler.removeCallbacks(resumeLater)
                        DnsVpnService.pause()
                    }
                }
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                when {
                    pkg in exempt -> {
                        handler.removeCallbacks(resumeLater)
                        DnsVpnService.pause()
                        if (pkg != fgPkg) { fgPkg = pkg; fgSince = now }
                    }
                    pkg in launcherPackages() -> {
                        fgPkg = pkg; fgSince = now
                        if (DnsVpnService.paused) {
                            handler.removeCallbacks(resumeLater)
                            handler.postDelayed(resumeLater, 45_000)
                        }
                    }
                    isUserFacingApp(pkg) -> {
                        if (pkg != fgPkg) { fgPkg = pkg; fgSince = now }
                        handler.removeCallbacks(resumeLater)
                        DnsVpnService.resume()
                    }
                }
            }
        }

        // "VPN detected" वाला message दिखा? → वो app अपने-आप study app बन जाए
        val scanType = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        if (scanType && DnsVpnService.running && pkg == fgPkg && pkg !in exempt &&
            now - fgSince < 30_000 && now - lastScanAt > 700
        ) {
            lastScanAt = now
            if (looksLikeVpnWarning() && Rules.canExemptFromShield(this, pkg)) {
                LockStore.addShieldExempt(pkg)
                DnsVpnService.pause()
                val name = labelOf(pkg).ifEmpty { "This app" }
                handler.post {
                    android.widget.Toast.makeText(
                        this, "Kavach: $name अब बिना VPN के चलेगा — app बंद करके दोबारा खोलें", android.widget.Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    private fun looksLikeVpnWarning(): Boolean {
        val root = rootInActiveWindow ?: return false
        val hints = listOf(
            "detect", "turn off", "switch off", "disable", "not allowed", "not supported", "remove",
            "close", "off", "using", "बंद", "हटा",
        )
        for (key in listOf("VPN", "Proxy", "प्रॉक्सी")) {
            val nodes = try { root.findAccessibilityNodeInfosByText(key) } catch (_: Exception) { emptyList() }
            for (n in nodes) {
                val t = (n.text ?: n.contentDescription ?: "").toString().lowercase()
                if (t.isEmpty() || t.length > 400) continue
                if (hints.any { t.contains(it) }) return true
            }
        }
        return false
    }

    override fun onInterrupt() {}
}
