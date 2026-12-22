package com.ravi.kavach

import android.content.Context
import android.content.pm.PackageManager

/**
 * क्या block होगा — इसकी पूरी list यहीं है।
 * नई app/website जोड़नी हो तो यहीं packages/domains में जोड़ दें।
 */
enum class Category(
    val id: String,
    val title: String,
    val desc: String,
    val packages: Set<String>,
    val domains: List<String>,
    /** सिर्फ network shield (DNS) के लिए — CDN वगैरह */
    val dnsExtra: List<String> = emptyList(),
) {
    SOCIAL(
        "social", "Social media",
        "Instagram (+Lite, Threads, Edits, हर mod), Facebook (+Lite, Messenger, हर Meta app), X, Snapchat, Pinterest…",
        setOf(
            // Instagram family
            "com.instagram.android", "com.instagram.lite", "com.instagram.barcelona", "com.instagram.basel",
            "com.instagram.boomerang", "com.instagram.layout",
            // Facebook / Meta family (WhatsApp छोड़कर)
            "com.facebook.katana", "com.facebook.lite", "com.facebook.orca", "com.facebook.mlite",
            "com.facebook.talk", "com.facebook.pages.app", "com.facebook.adsmanager", "com.facebook.work",
            "com.facebook.workchat", "com.facebook.stella", "com.oculus.twilight",
            "com.facebook.appmanager", "com.facebook.services", "com.facebook.system",
            // Facebook/Instagram चलाने वाले "wrapper" apps
            "io.friendly", "com.pitchedapps.frost", "com.creativetrends.simple.app.free", "com.creativetrends.simple.app.pro",
            // X, Snapchat, बाकी
            "com.twitter.android", "com.twitter.android.lite",
            "com.snapchat.android",
            "com.pinterest", "com.tumblr", "xyz.blueskyweb.app", "org.joinmastodon.android",
            "com.zhiliaoapp.musically", "com.zhiliaoapp.musically.go", "com.ss.android.ugc.trill",
            "com.bd.nproject",
        ),
        listOf(
            "instagram.com", "instagr.am", "ig.me", "threads.net", "threads.com",
            "facebook.com", "fb.com", "fb.me", "fb.watch", "messenger.com", "m.me", "workplace.com", "meta.ai",
            "x.com", "twitter.com", "t.co", "snapchat.com", "snap.com",
            "pinterest.com", "pin.it", "tumblr.com", "bsky.app", "tiktok.com", "lemon8-app.com", "mastodon.social",
            // बिना login Instagram/Twitter देखने वाली sites
            "picuki.com", "imginn.com", "dumpor.com", "dumpor.io", "storiesig.info", "anonyig.com", "inflact.com",
            "gramhir.com", "pixwox.com", "greatfon.com", "iganony.io", "picnob.com", "pixnoy.com", "imgsed.com",
            "instanavigation.com", "storiesdown.com", "smihub.com", "mollygram.com", "insta-stories-viewer.com",
            "nitter.net", "xcancel.com",
        ),
        dnsExtra = listOf("cdninstagram.com", "sc-cdn.net", "snapads.com", "snap-dev.net", "snapkit.com", "twimg.com"),
    ),
    TELEGRAM(
        "telegram", "Telegram (सारे apps)",
        "Telegram, Telegram X, Plus, Nekogram, Graph, iMe, Vidogram और हर Telegram-based app",
        setOf(
            "org.telegram.messenger", "org.telegram.messenger.web", "org.telegram.messenger.beta",
            "org.thunderdog.challegram", "org.telegram.plus", "tw.nekomimi.nekogram", "nekox.messenger",
            "ir.ilmili.telegraph", "com.iMe.android", "org.vidogram.messenger", "com.exteragram.messenger",
            "uz.unnarsx.cherrygram", "org.forkgram.messenger", "com.radolyn.ayugram",
        ),
        listOf(
            "telegram.org", "telegram.me", "t.me", "telegra.ph", "tdesktop.com", "telegram.dog", "telesco.pe",
            "tgstat.com", "telemetr.io",
        ),
        dnsExtra = listOf("cdn-telegram.org", "telegram-cdn.org"),
    ),
    SHORT_VIDEO(
        "short_video", "Short video apps",
        "ShareChat, Moj, Josh, Chingari, MX TakaTak, Roposo, Likee",
        setOf(
            "in.mohalla.sharechat", "in.mohalla.sharechat.lite", "in.mohalla.video",
            "com.eterno.shortvideos", "io.chingari.app", "com.next.innovation.takatak",
            "com.roposo.android", "video.like", "video.like.lite",
        ),
        listOf(
            "sharechat.com", "mojapp.in", "myjosh.in", "chingari.io", "mxtakatak.com",
            "roposo.com", "likee.video",
        ),
    ),
    COMMUNITY(
        "community", "LinkedIn, Reddit, Discord",
        "LinkedIn, LinkedIn Lite, Reddit, Discord",
        setOf("com.linkedin.android", "com.linkedin.android.lite", "com.reddit.frontpage", "com.discord"),
        listOf("linkedin.com", "lnkd.in", "reddit.com", "redd.it", "discord.com", "discord.gg", "discordapp.com"),
    ),
    WA_BUSINESS(
        "wa_business", "WhatsApp Business",
        "सिर्फ WhatsApp Business — normal WhatsApp चलता रहेगा",
        setOf("com.whatsapp.w4b"),
        listOf("business.whatsapp.com"),
    ),
    DATING(
        "dating", "Dating और live chat",
        "Tinder, Bumble, Hinge, Aisle, TrulyMadly, Bigo Live, Tango, Azar…",
        setOf(
            "com.tinder", "com.bumble.app", "co.hinge.app", "com.aisle.app",
            "com.trulymadly.android.app", "com.quackquack", "com.okcupid.okcupid",
            "sg.bigo.live", "sg.bigo.live.lite", "com.sgiggle.production", "com.hkfuliao.chamet",
            "com.azarlive.android", "com.mico",
        ),
        listOf(
            "tinder.com", "bumble.com", "hinge.co", "aisle.co", "trulymadly.com", "quackquack.in",
            "okcupid.com", "bigo.tv", "tango.me", "azarlive.com", "ome.tv", "omegle.com", "chatroulette.com",
        ),
    ),
    AI_COMPANION(
        "ai_companion", "AI girlfriend / companion apps",
        "Character.AI, Replika, Chai, Talkie, Janitor… (ChatGPT, Gemini, Claude चलते रहेंगे)",
        setOf(
            "ai.character.app", "ai.replika.app", "com.Beauchamp.Messenger.external",
            "com.weaver.app.prod", "com.talkie.ai", "ai.polybuzz", "com.linky.ai",
        ),
        listOf(
            "character.ai", "janitorai.com", "replika.com", "chai.ml", "talkie-ai.com", "crushon.ai",
            "spicychat.ai", "candy.ai", "dreamgf.ai", "nomi.ai", "kindroid.ai", "joyland.ai",
            "sakura.fm", "polybuzz.ai", "girlfriendgpt.com", "muah.ai",
        ),
    ),
    BYPASS_TOOLS(
        "bypass", "Lock तोड़ने वाले tools",
        "हर VPN app, Parallel Space / Dual Space / VMOS, APKPure / Aptoide / F-Droid, Shizuku, LADB, Termux, DNS changers",
        setOf(
            // App cloners / virtual phones
            "com.lbe.parallel.intl", "com.lbe.parallel.intl.arm64", "com.parallel.space.lite",
            "com.excelliance.dualaid", "com.ludashi.dualspace", "com.applisto.appcloner",
            "com.oasisfeng.island", "net.typeblog.shelter", "org.stoutner.insular",
            "com.polestar.multiaccount", "do.multiple.cloner", "com.vmos.pro", "com.vmos.glb",
            "com.vphonegaga.titan", "com.x8zs.sandbox", "com.excean.gspace",
            // Third-party app stores
            "com.apkpure.aegon", "cm.aptoide.pt", "com.uptodown", "com.apkmirror.helper.prod",
            "org.fdroid.fdroid", "com.aurora.store", "com.taptap.global", "com.xiaomi.mipicks",
            "com.heytap.market", "com.oppo.market", "com.sec.android.app.samsungapps",
            // ADB / root / system tools
            "moe.shizuku.privileged.api", "com.draco.ladb", "eu.sisik.hackendebug", "com.termux",
            "com.topjohnwu.magisk", "io.github.huskydg.magisk",
            // DNS changers / proxies / Tor
            "com.cloudflare.onedotonedotonedotone", "app.intra", "com.frostnerd.dnschanger",
            "com.burakgon.dnschanger", "org.torproject.android", "com.psiphon3", "com.psiphon3.subscription",
        ),
        listOf(
            "apkpure.com", "aptoide.com", "uptodown.com", "apkmirror.com", "f-droid.org",
            "apkcombo.com", "happymod.com", "an1.com", "5play.org", "modyolo.com", "liteapks.com",
            "torproject.org", "psiphon.ca", "hide.me", "hidester.com", "croxyproxy.com",
            "proxysite.com", "kproxy.com", "vpnbook.com",
        ),
    ),
    OTHER_BROWSERS(
        "browsers", "Chrome के अलावा सारे browsers",
        "Firefox, Opera, Brave, Edge, UC, Mi Browser… और हर नया browser (इनसे filter bypass होता है)",
        setOf(
            "org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix", "org.mozilla.focus",
            "org.mozilla.klar", "com.opera.browser", "com.opera.browser.beta", "com.opera.mini.native",
            "com.opera.gx", "com.brave.browser", "com.microsoft.emmx", "com.sec.android.app.sbrowser",
            "com.UCMobile.intl", "com.uc.browser.en", "com.mi.globalbrowser", "com.android.browser",
            "com.duckduckgo.mobile.android", "org.torproject.torbrowser", "com.kiwibrowser.browser",
            "com.vivaldi.browser", "com.yandex.browser", "com.heytap.browser", "com.coloros.browser",
            "com.cloudmosa.puffinFree", "mark.via.gp", "com.chimbori.hermitcrab", "com.cylonid.nativealpha", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
        ),
        emptyList(),
    ),
    ADULT(
        "adult", "Adult content",
        "सारी adult websites (Family DNS + Chrome SafeSites), Google SafeSearch, गलत search",
        emptySet(),
        listOf(
            "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "onlyfans.com", "stripchat.com",
            "chaturbate.com", "redtube.com", "youporn.com", "spankbang.com", "eporner.com", "ullu.app",
        ),
    ),
    YT_SHORTS(
        "yt_shorts", "YouTube Shorts",
        "YouTube चलेगा, पर Shorts नहीं खुलेंगे (app और website दोनों)",
        emptySet(),
        listOf("youtube.com/shorts", "m.youtube.com/shorts"),
    );

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id }
    }
}

object Rules {
    const val CHROME = "com.android.chrome"
    const val YOUTUBE = "com.google.android.youtube"
    const val PLAY_STORE = "com.android.vending"
    const val GOOGLE_APP = "com.google.android.googlequicksearchbox"

    /** ये कभी block नहीं होंगे, चाहे कुछ भी हो। */
    private val NEVER_BLOCK = setOf(
        CHROME, YOUTUBE, PLAY_STORE, GOOGLE_APP, "com.whatsapp",
        "com.android.settings", "com.android.systemui", "com.google.android.gms",
        "com.google.android.dialer", "com.android.phone", "com.android.contacts",
    )

    private val telegramCache = HashMap<String, Boolean>()

    fun isOn(c: Category) = c.id in LockStore.enabledCategories()

    fun isBlockedPackage(ctx: Context, pkg: String): Boolean {
        if (pkg == ctx.packageName || pkg in NEVER_BLOCK) return false
        if (pkg in LockStore.customApps()) return true
        val cats = LockStore.enabledCategories()
        for (c in Category.entries) {
            if (c.id in cats && pkg in c.packages) return true
        }
        if (Category.TELEGRAM.id in cats && isTelegramClient(ctx, pkg)) return true
        if (Category.SOCIAL.id in cats && isMetaOrSnapClient(ctx, pkg)) return true
        if (Category.BYPASS_TOOLS.id in cats && isVpnApp(ctx, pkg)) return true
        if (Category.OTHER_BROWSERS.id in cats && pkg in browserPackages(ctx)) return true
        return false
    }

    private val vpnCache = HashMap<String, Boolean>()

    /** जो भी app अपनी VPN service रखता है (हर VPN, proxy, DNS changer) — नाम कुछ भी हो। */
    @Suppress("DEPRECATION")
    fun isVpnApp(ctx: Context, pkg: String): Boolean {
        synchronized(vpnCache) { vpnCache[pkg]?.let { return it } }
        val result = try {
            val info = ctx.packageManager.getPackageInfo(pkg, PackageManager.GET_SERVICES)
            val system = ((info.applicationInfo?.flags ?: 0) and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            !system && info.services?.any { it.permission == "android.permission.BIND_VPN_SERVICE" } == true
        } catch (_: Exception) { false }
        synchronized(vpnCache) { vpnCache[pkg] = result }
        return result
    }

    @Volatile private var browserCache: Set<String>? = null
    @Volatile private var browserCacheAt = 0L

    /** Phone के सारे browsers (जो कोई भी website खोल सकते हैं), Chrome छोड़कर। */
    fun browserPackages(ctx: Context): Set<String> {
        val now = android.os.SystemClock.elapsedRealtime()
        browserCache?.let { if (now - browserCacheAt < 10 * 60_000) return it }
        val set = try {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("http://example.com"))
                .addCategory(android.content.Intent.CATEGORY_BROWSABLE)
            ctx.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                // system apps सिर्फ explicit list से (गलती से कोई ज़रूरी system app न छुप जाए)
                .filter { (it.activityInfo.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
                .map { it.activityInfo.packageName }
                .filter { it != CHROME && it != ctx.packageName && it !in NEVER_BLOCK }
                .toSet()
        } catch (_: Exception) { emptySet() }
        browserCache = set
        browserCacheAt = now
        return set
    }

    private val socialCache = HashMap<String, Boolean>()

    private val SOCIAL_PKG_WORDS = listOf("instagram", "facebook", "snapchat", "honista", "instander", "aeroinsta", "gbinsta", "instapro")
    private val SOCIAL_LABEL_WORDS = setOf(
        "instagram", "facebook", "snapchat", "honista", "instander", "aeroinsta", "instapro", "gbinsta",
        "instaplus", "instagold", "insta pro", "insta plus", "insta lite", "fb lite", "इंस्टाग्राम", "फेसबुक",
    )
    private val SOCIAL_EXACT_LABELS = setOf("messenger", "messenger lite", "threads", "insta", "fb")
    private val SOCIAL_ACTIVITY_PREFIXES = listOf(
        "com.instagram.", "com.facebook.katana.", "com.facebook.orca.", "com.facebook.lite.",
        "com.facebook.mlite.", "com.facebook.messaging.", "com.snapchat.android.", "com.snap.mushroom.",
    )

    /**
     * Instagram / Facebook / Snapchat के हर रूप को पकड़ो — Lite, mod (Honista, Instander, AeroInsta,
     * InstaPro…), clone, downloader, "for Facebook" वाले apps। Mods अंदर से वही Instagram code
     * (com.instagram.*) रखते हैं, इसलिए नाम/package बदल दें तब भी पकड़े जाते हैं।
     */
    @Suppress("DEPRECATION")
    fun isMetaOrSnapClient(ctx: Context, pkg: String): Boolean {
        synchronized(socialCache) { socialCache[pkg]?.let { return it } }
        val lower = pkg.lowercase()
        var result = SOCIAL_PKG_WORDS.any { lower.contains(it) } || lower.startsWith("com.snap.")
        if (!result) {
            try {
                val pm = ctx.packageManager
                val info = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
                val system = ((info.applicationInfo?.flags ?: 0) and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                val label = " " + normalize(info.applicationInfo?.loadLabel(pm)?.toString() ?: "") + " "
                result = SOCIAL_LABEL_WORDS.any { label.contains(" ${normalize(it)} ") || label.contains(" ${normalize(it)}") } ||
                    label.trim() in SOCIAL_EXACT_LABELS ||
                    (!system && info.activities?.any { a -> SOCIAL_ACTIVITY_PREFIXES.any { a.name.startsWith(it) } } == true)
            } catch (_: Exception) {}
        }
        synchronized(socialCache) { socialCache[pkg] = result }
        return result
    }

    /** Package install/remove होने पर cache साफ़ */
    fun invalidateCaches(pkg: String) {
        synchronized(socialCache) { socialCache.remove(pkg) }
        synchronized(telegramCache) { telegramCache.remove(pkg) }
        synchronized(vpnCache) { vpnCache.remove(pkg) }
        browserCacheAt = 0L
    }

    /**
     * Telegram के सारे "clients" (Graph, Plus, Nekogram, Vidogram…) Telegram के
     * open-source code पर बने हैं, उनके अंदर org.telegram.* वाली activities होती हैं।
     * इसलिए नाम कुछ भी हो, पकड़े जाते हैं।
     */
    @Suppress("DEPRECATION")
    fun isTelegramClient(ctx: Context, pkg: String): Boolean {
        synchronized(telegramCache) { telegramCache[pkg]?.let { return it } }
        val pm = ctx.packageManager
        var result = pkg in Category.TELEGRAM.packages || pkg.contains("telegram", ignoreCase = true)
        if (!result) {
            try {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
                val label = info.applicationInfo?.loadLabel(pm)?.toString() ?: ""
                result = label.contains("telegram", true) || label.contains("टेलीग्राम") ||
                    info.activities?.any { it.name.startsWith("org.telegram.") } == true
            } catch (_: Exception) {
            }
        }
        synchronized(telegramCache) { telegramCache[pkg] = result }
        return result
    }

    /** WebView page title से पहचानो: "Instagram", "Log in • Instagram", "Telegram: Contact @x"… */
    fun blockedPageTitle(title: String): String? {
        val t = " " + normalize(title) + " "
        val cats = LockStore.enabledCategories()
        if (Category.SOCIAL.id in cats) {
            for ((w, name) in listOf("instagram" to "Instagram", "facebook" to "Facebook", "snapchat" to "Snapchat")) {
                if (t.contains(" $w ")) return name
            }
            if (t.trim() == "threads" || t.endsWith(" threads ") && t.contains(" @")) return "Threads"
            if (t.trim() == "messenger" || t.contains(" messenger com ")) return "Messenger"
        }
        val raw = title.lowercase().trim()
        if (Category.TELEGRAM.id in cats && (raw.startsWith("telegram") || raw.contains("telegram web") || raw.contains("t.me/"))) return "Telegram"
        for (d in LockStore.customDomains()) {
            val n = normalize(d)
            if (n.isNotEmpty() && t.contains(" $n ")) return d
        }
        return null
    }

    /** Chrome policy + accessibility दोनों के लिए सारी blocked websites */
    fun blockedDomains(): List<String> {
        val cats = LockStore.enabledCategories()
        val list = Category.entries.filter { it.id in cats }.flatMap { it.domains }.toMutableList()
        list.addAll(LockStore.customDomains())
        return list.distinct()
    }

    private val domainRegexCache = HashMap<String, Regex>()

    /** text (URL bar वगैरह) में कोई blocked website है? */
    fun findBlockedDomain(raw: String): String? {
        val text = raw.lowercase()
        for (d in blockedDomains()) {
            if (d.contains('/')) {
                if (text.contains(d)) return d
                continue
            }
            val r = synchronized(domainRegexCache) {
                domainRegexCache.getOrPut(d) {
                    Regex("(^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*" + Regex.escape(d) + "(?=$|[/?#: ])")
                }
            }
            if (r.containsMatchIn(text)) return d
        }
        return null
    }

    // --------------------------------------------------------- adult keywords

    /** ये phrases exam/GK में आते हैं, इन्हें गलत न समझा जाए। */
    private val SAFE_PHRASES = listOf(
        "sex ratio", "sex determination", "sexual harassment", "sex selective", "sexually transmitted",
        "child sex ratio", "essex", "sussex", "middlesex",
    )

    private val BAD_WORDS = setOf(
        "sex", "sexy", "porn", "porno", "nude", "nudes", "naked", "nsfw", "xxx", "boobs", "boob",
        "milf", "hentai", "erotic", "erotica", "onlyfans", "chudai", "chut", "lund", "randi",
        "escort", "escorts", "camgirl", "camgirls", "stripchat", "chaturbate", "brazzers",
        "xvideos", "xnxx", "xhamster", "pornhub", "redtube", "youporn", "spankbang", "kamasutra",
        "nangi", "nanga", "ullu", "kooku", "hotshots",
        "सेक्स", "सेक्सी", "चुदाई", "नंगी", "पोर्न",
    )

    private val BAD_PHRASES = listOf(
        "hot video", "hot videos", "hot girl", "hot girls", "call girl", "call girls", "adult video",
        "adult videos", "desi mms", "mms leak", "viral mms", "leaked video", "hot web series",
        "web series 18", "18 plus", "18+", "hot scene", "hot scenes", "bed scene", "kissing scene",
        "romantic scene", "girls number", "girl number", "video call girl", "hot bhabhi", "desi bhabhi",
        "sexy video", "sexy dance", "hot dance", "bikini", "lingerie",
    )

    private val BAD_STEMS = listOf("porn", "xvideo", "xnxx", "xhamster", "hentai", "onlyfan", "masturbat", "nude")

    fun normalize(s: String): String =
        s.lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}+]+"), " ").trim()

    /** Search/URL में गलत (adult) शब्द है? */
    fun isAdultText(raw: String): Boolean {
        if (!isOn(Category.ADULT)) return false
        var t = " " + normalize(raw) + " "
        for (p in SAFE_PHRASES) t = t.replace(" $p ", " ")
        val tokens = t.split(' ').filter { it.isNotEmpty() }.toSet()
        if (tokens.any { it in BAD_WORDS }) return true
        if (BAD_PHRASES.any { t.contains(" ${normalize(it)} ") }) return true
        if (BAD_STEMS.any { stem -> tokens.any { it.contains(stem) } }) return true
        val custom = LockStore.customWords()
        if (custom.any { w -> w.isNotBlank() && t.contains(" ${normalize(w)} ") }) return true
        return false
    }

    /** Play Store में ये नाम search किए तो वापस भेज दो। */
    fun playStoreSearchBlocked(raw: String): Boolean {
        val t = " " + normalize(raw) + " "
        val cats = LockStore.enabledCategories()
        val words = buildList {
            if (Category.SOCIAL.id in cats) addAll(listOf("instagram", "insta", "instagram lite", "insta lite", "honista", "instander", "aeroinsta", "insta pro", "instapro", "gb insta", "facebook", "fb", "fb lite", "facebook lite", "messenger", "messenger lite", "meta business", "pages manager", "snapchat", "snap", "twitter", "threads", "pinterest", "tiktok", "tumblr", "bluesky", "story saver", "story viewer", "reels downloader", "insta downloader"))
            if (Category.TELEGRAM.id in cats) addAll(listOf("telegram", "nekogram", "plus messenger", "graph messenger", "vidogram", "teligram", "टेलीग्राम"))
            if (Category.SHORT_VIDEO.id in cats) addAll(listOf("sharechat", "moj", "josh app", "josh video", "chingari", "takatak", "roposo", "likee"))
            if (Category.COMMUNITY.id in cats) addAll(listOf("linkedin", "reddit", "discord"))
            if (Category.WA_BUSINESS.id in cats) addAll(listOf("whatsapp business", "wa business"))
            if (Category.DATING.id in cats) addAll(listOf("tinder", "bumble", "hinge", "dating", "bigo", "azar", "tango live"))
            if (Category.OTHER_BROWSERS.id in cats) addAll(listOf("firefox", "opera", "brave", "uc browser", "tor browser", "duckduckgo", "browser"))
            if (Category.AI_COMPANION.id in cats) addAll(listOf("character ai", "replika", "chai", "talkie", "janitor ai", "ai girlfriend", "ai gf", "virtual girlfriend", "polybuzz", "crushon"))
            if (Category.BYPASS_TOOLS.id in cats) addAll(listOf("vpn", "proxy", "parallel space", "dual space", "app cloner", "clone app", "vmos", "apkpure", "aptoide", "uptodown", "f droid", "fdroid", "aurora store", "shizuku", "ladb", "termux", "dns changer", "1 1 1 1", "warp", "tor", "orbot", "psiphon", "hide app", "app hider"))
        }
        return words.any { t.contains(" ${normalize(it)} ") } || isAdultText(raw)
    }

    /** Play Store app page के title जिनपर Install बटन दिखे तो वापस भेजें। */
    fun playStoreTitleBlocked(title: String): Boolean {
        val n = normalize(title)
        if (n.isEmpty() || n.length > 60) return false
        return playStoreSearchBlocked(n)
    }
}
