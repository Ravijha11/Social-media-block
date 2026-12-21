package com.mukul.kavach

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
) {
    SOCIAL(
        "social", "Social media",
        "Instagram, Threads, Facebook, Messenger, X (Twitter), Snapchat, Pinterest, TikTok…",
        setOf(
            "com.instagram.android", "com.instagram.lite", "com.instagram.barcelona",
            "com.facebook.katana", "com.facebook.lite", "com.facebook.orca", "com.facebook.mlite",
            "com.facebook.pages.app", "com.facebook.appmanager", "com.facebook.services", "com.facebook.system",
            "com.twitter.android", "com.twitter.android.lite",
            "com.snapchat.android",
            "com.pinterest", "com.tumblr", "xyz.blueskyweb.app", "org.joinmastodon.android",
            "com.zhiliaoapp.musically", "com.zhiliaoapp.musically.go", "com.ss.android.ugc.trill",
            "com.bd.nproject",
        ),
        listOf(
            "instagram.com", "threads.net", "threads.com", "facebook.com", "fb.com", "fb.me",
            "messenger.com", "m.me", "x.com", "twitter.com", "t.co", "snapchat.com",
            "pinterest.com", "pin.it", "tumblr.com", "bsky.app", "tiktok.com", "lemon8-app.com",
            "mastodon.social",
        ),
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
        listOf("telegram.org", "telegram.me", "t.me", "telegra.ph", "tdesktop.com"),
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
    OTHER_BROWSERS(
        "browsers", "Chrome के अलावा सारे browsers",
        "Firefox, Opera, Brave, Edge, UC, Mi Browser… (इनसे filter bypass होता है)",
        setOf(
            "org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix", "org.mozilla.focus",
            "org.mozilla.klar", "com.opera.browser", "com.opera.browser.beta", "com.opera.mini.native",
            "com.opera.gx", "com.brave.browser", "com.microsoft.emmx", "com.sec.android.app.sbrowser",
            "com.UCMobile.intl", "com.uc.browser.en", "com.mi.globalbrowser", "com.android.browser",
            "com.duckduckgo.mobile.android", "org.torproject.torbrowser", "com.kiwibrowser.browser",
            "com.vivaldi.browser", "com.yandex.browser", "com.heytap.browser", "com.coloros.browser",
            "com.cloudmosa.puffinFree", "mark.via.gp", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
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
        return false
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
            if (Category.SOCIAL.id in cats) addAll(listOf("instagram", "insta", "facebook", "snapchat", "twitter", "threads", "pinterest", "tiktok", "messenger", "tumblr", "bluesky"))
            if (Category.TELEGRAM.id in cats) addAll(listOf("telegram", "nekogram", "plus messenger", "graph messenger", "vidogram", "teligram", "टेलीग्राम"))
            if (Category.SHORT_VIDEO.id in cats) addAll(listOf("sharechat", "moj", "josh app", "josh video", "chingari", "takatak", "roposo", "likee"))
            if (Category.COMMUNITY.id in cats) addAll(listOf("linkedin", "reddit", "discord"))
            if (Category.WA_BUSINESS.id in cats) addAll(listOf("whatsapp business", "wa business"))
            if (Category.DATING.id in cats) addAll(listOf("tinder", "bumble", "hinge", "dating", "bigo", "azar", "tango live"))
            if (Category.OTHER_BROWSERS.id in cats) addAll(listOf("firefox", "opera", "brave", "uc browser", "tor browser", "duckduckgo", "vpn browser"))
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
