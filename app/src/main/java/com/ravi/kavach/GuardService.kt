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

    private var lastWebScanAt = 0L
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

        // 1) Blocked app — बाहर भेजो और (नया install हो तो) हटा दो
        if (Rules.isBlockedPackage(this, pkg)) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || throttleOk()) {
                goHomeAndShow("${appLabel(pkg)} is blocked", pkg)
                Thread { Policy.onPackageAdded(applicationContext, pkg) }.start()
            }
            return
        }

        // 1b) दूसरे apps के अंदर का browser
        if (pkg != Rules.CHROME && pkg !in guardedSettings && pkg != "com.whatsapp" &&
            (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED || event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) &&
            isUserApp(pkg)
        ) checkInAppBrowser(pkg)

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

    // ------------------------------------------- किसी भी app के अंदर का browser

    /** असली user app (system popup / keyboard नहीं) */
    private fun isUserApp(pkg: String): Boolean = userAppCache.getOrPut(pkg) {
        try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 || pkg == Rules.GOOGLE_APP ||
                pkg.startsWith("com.google.android.")
        } catch (_: Exception) { false }
    }

    /**
     * बिना VPN के: किसी app में अंदर वाला browser (WebView) Instagram / Facebook / Telegram /
     * Snapchat या adult page खोले → उसका title पढ़कर तुरंत वापस।
     * (Chrome और Chrome Custom Tabs पहले से Chrome policy से बंद हैं।)
     */
    private fun checkInAppBrowser(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastWebScanAt < 1200) return
        lastWebScanAt = now
        val root = rootInActiveWindow ?: return
        val webs = ArrayList<AccessibilityNodeInfo>()
        findWebViews(root, webs, 0, intArrayOf(0))
        for (w in webs) {
            val titles = ArrayList<String>()
            collectTitles(w, titles, 0)
            for (t in titles) {
                val hit = Rules.blockedPageTitle(t) ?: (if (Rules.isAdultText(t)) "That page" else null) ?: continue
                if (!throttleOk()) return
                performGlobalAction(GLOBAL_ACTION_BACK)
                showBlocked("$hit is blocked")
                return
            }
        }
    }

    private fun findWebViews(n: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>, depth: Int, budget: IntArray) {
        if (depth > 30 || budget[0]++ > 500 || out.size >= 3) return
        if (n.className?.toString() == "android.webkit.WebView") { out.add(n); return }
        for (i in 0 until n.childCount) {
            val c = try { n.getChild(i) } catch (_: Exception) { null } ?: continue
            findWebViews(c, out, depth + 1, budget)
        }
    }

    /** सिर्फ WebView और उसका पहला child (page का title) — page के अंदर का text नहीं, ताकि study apps न रुकें */
    private fun collectTitles(n: AccessibilityNodeInfo, out: MutableList<String>, depth: Int) {
        if (depth > 1 || out.size > 4) return
        listOf(n.text, n.contentDescription).forEach { v -> v?.toString()?.trim()?.let { if (it.isNotEmpty() && it.length < 90) out.add(it) } }
        for (i in 0 until minOf(n.childCount, 1)) {
            val c = try { n.getChild(i) } catch (_: Exception) { null } ?: continue
            collectTitles(c, out, depth + 1)
        }
    }

    override fun onInterrupt() {}
}
