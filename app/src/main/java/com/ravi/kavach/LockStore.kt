package com.ravi.kavach

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings

/**
 * Strict lock का पूरा data.
 *
 * Time "बचा हुआ समय" (remaining ms) की तरह गिना जाता है, phone की घड़ी से नहीं:
 * - Phone चालू है → elapsedRealtime से असली बीता समय घटता है (date/time बदलने का असर नहीं)।
 * - Phone restart हुआ → बंद रहने का समय wall-clock से घटता है, पर ज़्यादा से ज़्यादा
 *   MAX_OFFLINE_CREDIT तक। Clock से छेड़छाड़ करके lock जल्दी नहीं खोला जा सकता।
 *
 * Lock चलते समय settings सिर्फ "और सख़्त" की जा सकती हैं (apps/समय जोड़ना), ढीली नहीं।
 */
object LockStore {
    const val FALLBACK_DAYS = 200L
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val MAX_OFFLINE_CREDIT = 12L * 60 * 60 * 1000

    private const val PREFS = "kavach_lock"
    private const val K_STATE = "state"                 // "idle" | "active"
    private const val K_REMAINING = "remaining_ms"
    private const val K_TOTAL = "total_ms"
    private const val K_ELAPSED = "last_elapsed"
    private const val K_WALL = "last_wall"
    private const val K_BOOT = "last_boot"
    private const val K_CATEGORIES = "categories"
    private const val K_CUSTOM_APPS = "custom_apps"
    private const val K_SHIELD_EXEMPT = "shield_exempt"
    private const val K_CUSTOM_DOMAINS = "custom_domains"
    private const val K_CUSTOM_WORDS = "custom_words"
    private const val K_HIDDEN = "hidden_apps"
    private const val K_COUNT = "block_count"
    private const val K_GOAL = "goal"
    private const val K_TAMPER = "tamper_count"
    private const val K_DAY = "day_key"
    private const val K_TODAY_BLOCKS = "today_blocks"
    private const val K_TODAY_FOCUS = "today_focus_min"
    private const val K_TOTAL_FOCUS = "total_focus_min"
    private const val K_STREAK = "focus_streak"
    private const val K_LAST_FOCUS_DAY = "last_focus_day"
    private const val K_FOCUS_UNTIL = "focus_until"
    private const val K_FOCUS_LEN = "focus_len"
    private const val K_FOCUS_YT = "focus_yt"
    private const val K_SOS = "sos_count"
    private const val K_STARTED_WALL = "started_wall"

    private lateinit var prefs: SharedPreferences
    private lateinit var appContext: Context

    @Volatile private var cachedActive = false
    @Volatile private var cachedAt = 0L

    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            appContext = context.applicationContext
            prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    private fun bootCount(): Int =
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)

    // ------------------------------------------------------------------ timer

    @Synchronized
    fun remainingMs(): Long {
        if (prefs.getString(K_STATE, "idle") != "active") return 0L
        var remaining = prefs.getLong(K_REMAINING, 0L)
        if (remaining <= 0L) return 0L

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val boot = bootCount()
        val lastElapsed = prefs.getLong(K_ELAPSED, nowElapsed)
        val lastWall = prefs.getLong(K_WALL, nowWall)
        val lastBoot = prefs.getInt(K_BOOT, boot)

        val spent = if (boot == lastBoot && nowElapsed >= lastElapsed) {
            nowElapsed - lastElapsed
        } else {
            (nowWall - lastWall).coerceIn(0L, MAX_OFFLINE_CREDIT)
        }
        remaining = (remaining - spent).coerceAtLeast(0L)
        saveTimer(remaining, nowElapsed, nowWall, boot)
        return remaining
    }

    /** Lock अभी चल रहा है? (state active और समय बाकी) */
    fun isActive(): Boolean {
        val a = remainingMs() > 0L
        cachedActive = a
        cachedAt = SystemClock.elapsedRealtime()
        return a
    }

    /** Accessibility service के लिए हल्का version: हर event पर disk write न हो। */
    fun isActiveFast(): Boolean {
        if (SystemClock.elapsedRealtime() - cachedAt > 5_000) return isActive()
        return cachedActive
    }

    /** state "active" है पर समय खत्म → restrictions हटानी हैं। */
    fun needsLift(): Boolean =
        prefs.getString(K_STATE, "idle") == "active" && remainingMs() <= 0L

    fun isIdle(): Boolean = prefs.getString(K_STATE, "idle") != "active"

    fun totalMs(): Long = prefs.getLong(K_TOTAL, 0L)

    /** Lock कब शुरू हुआ (wall clock) — उसके बाद install हुए blocked apps हटा दिए जाते हैं */
    fun startedAt(): Long = prefs.getLong(K_STARTED_WALL, 0L)

    @Synchronized
    fun start(days: Long): Boolean {
        if (isActive() || days <= 0L) return false
        val ms = days * DAY_MS
        prefs.edit().putString(K_STATE, "active").putLong(K_TOTAL, ms)
            .putLong(K_STARTED_WALL, System.currentTimeMillis()).apply()
        saveTimer(ms, SystemClock.elapsedRealtime(), System.currentTimeMillis(), bootCount())
        cachedAt = 0L
        return true
    }

    @Synchronized
    fun extendDays(days: Long) {
        val current = remainingMs()
        if (current <= 0L || days <= 0L) return
        val extra = days * DAY_MS
        prefs.edit().putLong(K_TOTAL, totalMs() + extra).apply()
        saveTimer(current + extra, SystemClock.elapsedRealtime(), System.currentTimeMillis(), bootCount())
    }

    @Synchronized
    fun markIdle() {
        prefs.edit().putString(K_STATE, "idle").putLong(K_REMAINING, 0L).apply()
        cachedAt = 0L
    }

    /** Data clear करके lock तोड़ने की कोशिश पकड़ी गई → फिर से पूरा lock। */
    @Synchronized
    fun restartAfterTamper() {
        prefs.edit().putInt(K_TAMPER, prefs.getInt(K_TAMPER, 0) + 1).apply()
        start(FALLBACK_DAYS)
    }

    private fun saveTimer(remaining: Long, elapsed: Long, wall: Long, boot: Int) {
        prefs.edit()
            .putLong(K_REMAINING, remaining)
            .putLong(K_ELAPSED, elapsed)
            .putLong(K_WALL, wall)
            .putInt(K_BOOT, boot)
            .apply()
    }

    // ----------------------------------------------------------------- config

    fun enabledCategories(): Set<String> =
        prefs.getStringSet(K_CATEGORIES, null)?.toSet() ?: Category.entries.map { it.id }.toSet()

    /** false लौटाता है अगर lock के दौरान कोई category बंद करने की कोशिश हो। */
    @Synchronized
    fun setCategory(id: String, on: Boolean): Boolean {
        if (!on && isActive()) return false
        val set = enabledCategories().toMutableSet()
        if (on) set.add(id) else set.remove(id)
        prefs.edit().putStringSet(K_CATEGORIES, set).apply()
        return true
    }

    fun customApps(): Set<String> = prefs.getStringSet(K_CUSTOM_APPS, emptySet())!!.toSet()
    fun customDomains(): Set<String> = prefs.getStringSet(K_CUSTOM_DOMAINS, emptySet())!!.toSet()
    fun customWords(): Set<String> = prefs.getStringSet(K_CUSTOM_WORDS, emptySet())!!.toSet()

    fun addCustomApp(pkg: String) = addTo(K_CUSTOM_APPS, pkg)
    fun addCustomDomain(d: String) = addTo(K_CUSTOM_DOMAINS, d.trim().lowercase()
        .removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/'))
    fun addCustomWord(w: String) = addTo(K_CUSTOM_WORDS, w.trim().lowercase())

    /** Lock के दौरान हटाना मना है। */
    fun removeCustom(kind: String, value: String): Boolean {
        if (isActive()) return false
        val key = when (kind) { "app" -> K_CUSTOM_APPS; "domain" -> K_CUSTOM_DOMAINS; else -> K_CUSTOM_WORDS }
        val set = prefs.getStringSet(key, emptySet())!!.toMutableSet()
        set.remove(value)
        prefs.edit().putStringSet(key, set).apply()
        return true
    }

    /** Study apps जो VPN देखकर नहीं चलते — इनके सामने network shield रुक जाता है */
    fun shieldExempt(): Set<String> = prefs.getStringSet(K_SHIELD_EXEMPT, emptySet())!!.toSet()
    fun addShieldExempt(pkg: String) = addTo(K_SHIELD_EXEMPT, pkg)
    fun removeShieldExempt(pkg: String) {
        val set = prefs.getStringSet(K_SHIELD_EXEMPT, emptySet())!!.toMutableSet()
        set.remove(pkg)
        prefs.edit().putStringSet(K_SHIELD_EXEMPT, set).apply()
    }

    private fun addTo(key: String, value: String) {
        if (value.isBlank()) return
        val set = prefs.getStringSet(key, emptySet())!!.toMutableSet()
        set.add(value)
        prefs.edit().putStringSet(key, set).apply()
    }

    // ------------------------------------------------------------ hidden apps

    fun hiddenApps(): Set<String> = prefs.getStringSet(K_HIDDEN, emptySet())!!.toSet()
    fun addHidden(pkg: String) = addTo(K_HIDDEN, pkg)
    fun clearHidden() = prefs.edit().remove(K_HIDDEN).apply()

    // ------------------------------------------------------------------ stats

    private fun dayKey(offsetDays: Int = 0): String =
        java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
            .format(java.util.Date(System.currentTimeMillis() + offsetDays * DAY_MS))

    /** नया दिन शुरू हुआ तो "आज" वाले counters reset */
    @Synchronized
    private fun rollDay() {
        val today = dayKey()
        if (prefs.getString(K_DAY, "") != today) {
            prefs.edit().putString(K_DAY, today).putInt(K_TODAY_BLOCKS, 0).putInt(K_TODAY_FOCUS, 0).apply()
        }
    }

    fun blockCount(): Int = prefs.getInt(K_COUNT, 0)
    fun todayBlocks(): Int { rollDay(); return prefs.getInt(K_TODAY_BLOCKS, 0) }

    @Synchronized
    fun incrementBlockCount() {
        rollDay()
        prefs.edit()
            .putInt(K_COUNT, blockCount() + 1)
            .putInt(K_TODAY_BLOCKS, prefs.getInt(K_TODAY_BLOCKS, 0) + 1)
            .apply()
    }

    /** Lock शुरू हुए कितने दिन हो गए (= कितने दिन से strong) */
    fun strongDays(): Long =
        if (isActive()) ((totalMs() - remainingMs()) / DAY_MS).coerceAtLeast(0L) else 0L

    // ------------------------------------------------------------ focus timer

    fun startFocus(minutes: Int, blockYoutube: Boolean) {
        prefs.edit()
            .putLong(K_FOCUS_UNTIL, System.currentTimeMillis() + minutes * 60_000L)
            .putInt(K_FOCUS_LEN, minutes)
            .putBoolean(K_FOCUS_YT, blockYoutube)
            .apply()
    }

    fun stopFocus() = prefs.edit().putLong(K_FOCUS_UNTIL, 0L).apply()

    fun focusLengthMin(): Int = prefs.getInt(K_FOCUS_LEN, 25)

    /** Focus में कितना समय बाकी। पूरा हुआ तो minutes और streak में जोड़ देता है। */
    @Synchronized
    fun focusRemainingMs(): Long {
        val until = prefs.getLong(K_FOCUS_UNTIL, 0L)
        if (until <= 0L) return 0L
        val left = until - System.currentTimeMillis()
        if (left > 0L) {
            // घड़ी पीछे करके focus लंबा/छोटा करने से बचाव: कभी भी तय लंबाई से ज़्यादा नहीं
            return left.coerceAtMost(focusLengthMin() * 60_000L)
        }
        completeFocus()
        return 0L
    }

    private fun completeFocus() {
        rollDay()
        val mins = focusLengthMin()
        val today = dayKey()
        val last = prefs.getString(K_LAST_FOCUS_DAY, "")
        val streak = when (last) {
            today -> prefs.getInt(K_STREAK, 1)
            dayKey(-1) -> prefs.getInt(K_STREAK, 0) + 1
            else -> 1
        }
        prefs.edit()
            .putLong(K_FOCUS_UNTIL, 0L)
            .putInt(K_TODAY_FOCUS, prefs.getInt(K_TODAY_FOCUS, 0) + mins)
            .putInt(K_TOTAL_FOCUS, prefs.getInt(K_TOTAL_FOCUS, 0) + mins)
            .putInt(K_STREAK, streak)
            .putString(K_LAST_FOCUS_DAY, today)
            .apply()
    }

    fun focusBlocksYoutube(): Boolean = prefs.getBoolean(K_FOCUS_YT, true) && focusRemainingMs() > 0L
    fun todayFocusMin(): Int { rollDay(); return prefs.getInt(K_TODAY_FOCUS, 0) }
    fun totalFocusMin(): Int = prefs.getInt(K_TOTAL_FOCUS, 0)

    /** लगातार कितने दिन focus session पूरा किया (आज या कल तक का) */
    fun focusStreak(): Int {
        val last = prefs.getString(K_LAST_FOCUS_DAY, "")
        return if (last == dayKey() || last == dayKey(-1)) prefs.getInt(K_STREAK, 0) else 0
    }

    fun sosCount(): Int = prefs.getInt(K_SOS, 0)
    fun incrementSos() = prefs.edit().putInt(K_SOS, sosCount() + 1).apply()
    fun tamperCount(): Int = prefs.getInt(K_TAMPER, 0)

    fun goal(): String = prefs.getString(K_GOAL, "Banking Exam crack करना है") ?: ""
    fun setGoal(g: String) = prefs.edit().putString(K_GOAL, g).apply()
}

/** "1 दिन 4 घंटे 12 मिनट" जैसा text */
fun formatDuration(ms: Long): String {
    val totalMin = ms / 60_000
    val days = totalMin / (60 * 24)
    val hours = (totalMin % (60 * 24)) / 60
    val mins = totalMin % 60
    return buildString {
        if (days > 0) append("$days दिन ")
        if (hours > 0 || days > 0) append("$hours घंटे ")
        append("$mins मिनट")
    }.trim()
}
