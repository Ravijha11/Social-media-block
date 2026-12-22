package com.ravi.kavach

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val CMD_OWNER = "adb shell dpm set-device-owner com.ravi.kavach/.AdminReceiver"
const val CMD_SECURE = "adb shell pm grant com.ravi.kavach android.permission.WRITE_SECURE_SETTINGS"
private const val DAY = 24L * 60 * 60 * 1000
private val BOTTOM_SPACE = 120.dp

// ------------------------------------------------------- category display

data class CatUi(val title: String, val desc: String, val icon: ImageVector, val color: Color)

fun Category.ui(): CatUi = when (this) {
    Category.SOCIAL -> CatUi("Social media", "Instagram + Lite & mods, every Meta app, X, Snapchat", Icons.Rounded.Groups, K.Blue)
    Category.TELEGRAM -> CatUi("Telegram", "Every Telegram app — Telegram X, Plus, Nekogram, Graph…", Icons.Rounded.Send, K.Blue)
    Category.SHORT_VIDEO -> CatUi("Short video", "ShareChat, Moj, Josh, Chingari, MX TakaTak", Icons.Rounded.SmartDisplay, K.Amber)
    Category.COMMUNITY -> CatUi("LinkedIn, Reddit, Discord", "Apps and websites", Icons.Rounded.Forum, K.Violet)
    Category.WA_BUSINESS -> CatUi("WhatsApp Business", "Normal WhatsApp keeps working", Icons.Rounded.BusinessCenter, K.Green)
    Category.DATING -> CatUi("Dating & live chat", "Tinder, Bumble, Hinge, Bigo Live, Azar", Icons.Rounded.Favorite, K.Red)
    Category.AI_COMPANION -> CatUi("AI companions", "Character.AI, Replika, Chai — ChatGPT stays", Icons.Rounded.SmartToy, K.Violet)
    Category.BYPASS_TOOLS -> CatUi("Bypass tools", "Every VPN, app cloners, APK stores, Shizuku, Termux", Icons.Rounded.GppBad, K.Amber)
    Category.OTHER_BROWSERS -> CatUi("Other browsers", "Every browser except Chrome", Icons.Rounded.Public, K.Blue)
    Category.ADULT -> CatUi("Adult content", "Family DNS, SafeSearch, explicit searches", Icons.Rounded.NoAdultContent, K.Red)
    Category.YT_SHORTS -> CatUi("YouTube Shorts", "YouTube works, Shorts don't", Icons.Rounded.Slideshow, K.Red)
}

private val APP_GROUP = listOf(
    Category.SOCIAL, Category.TELEGRAM, Category.SHORT_VIDEO, Category.COMMUNITY,
    Category.WA_BUSINESS, Category.DATING, Category.AI_COMPANION,
)
private val SAFETY_GROUP = listOf(Category.ADULT, Category.OTHER_BROWSERS, Category.BYPASS_TOOLS)

private fun endDate(msFromNow: Long, pattern: String = "d MMM yyyy"): String =
    SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(System.currentTimeMillis() + msFromNow))

/** हर category के लिए phone में installed (या छुपाए गए) blocked apps के icons */
@Suppress("DEPRECATION")
fun loadCategoryIcons(ctx: Context): Map<Category, List<ImageBitmap>> {
    val pm = ctx.packageManager
    val installed = try { pm.getInstalledPackages(0).map { it.packageName } } catch (_: Exception) { emptyList() }
    val all = (installed + LockStore.hiddenApps()).distinct()
    fun icon(pkg: String): ImageBitmap? = try {
        pm.getApplicationIcon(pm.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES))
            .toBitmap(96, 96).asImageBitmap()
    } catch (_: Exception) { null }
    val browsers = Rules.browserPackages(ctx)
    return Category.entries.associateWith { c ->
        all.filter { p ->
            p in c.packages ||
                (c == Category.TELEGRAM && Rules.isTelegramClient(ctx, p)) ||
                (c == Category.OTHER_BROWSERS && p in browsers) ||
                (c == Category.BYPASS_TOOLS && Rules.isVpnApp(ctx, p))
        }.take(3).mapNotNull { icon(it) }
    }
}

@Composable
private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 8.dp, bottom = BOTTOM_SPACE + 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** नीचे bottom-bar के ऊपर तैरता main button */
@Composable
private fun BoxScope.FloatingCta(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, K.Bg.copy(alpha = 0.9f))))
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = BOTTOM_SPACE - 8.dp),
    ) { PillCta(text, enabled = enabled, onClick = onClick) }
}

// ================================================================== HOME

@Composable
fun HomeScreen(state: UiState, onGoSetup: () -> Unit, onGoList: () -> Unit, onGoFocus: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var sos by remember { mutableStateOf(false) }
    var days by remember { mutableLongStateOf(200L) }
    var confirm by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        ScreenColumn {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(K.Accent), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Shield, null, tint = K.OnAccent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("Kavach", color = K.Text, fontSize = 22.sp, fontFamily = Serif, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                if (state.active) Chip("Locked till ${endDate(state.remainingMs, "d MMM")}", K.Accent, K.Accent.copy(alpha = 0.12f), Icons.Rounded.Lock)
                else Chip("Not protected", K.Amber, K.Amber.copy(alpha = 0.12f))
            }
            if (state.active) ActiveHome(state, onGoList, onSos = { sos = true }, onChanged = onChanged)
            else IdleHome(state, days, { days = it }, onGoSetup, onGoList, onSos = { sos = true })
        }
        if (state.active) FloatingCta("Start focus session", onClick = onGoFocus)
        else FloatingCta(
            if (state.ready) "Start $days-day Strict Mode" else "Finish setup to start",
            enabled = days in 1..3650,
        ) { if (state.ready) confirm = true else onGoSetup() }
    }
    if (sos) SosScreen(state) { sos = false }
    if (confirm) ConfirmDialog(days, onDismiss = { confirm = false }) {
        confirm = false
        bg { Policy.startLock(ctx.applicationContext, days) }
        toast(ctx, "Strict Mode started")
        onChanged()
    }
}

@Composable
private fun IdleHome(
    state: UiState, days: Long, setDays: (Long) -> Unit,
    onGoSetup: () -> Unit, onGoList: () -> Unit, onSos: () -> Unit,
) {
    val ctx = LocalContext.current
    var custom by remember { mutableStateOf(false) }
    var goal by remember { mutableStateOf(state.goal) }
    val icons by produceState(emptyMap<Category, List<ImageBitmap>>()) { value = withContext(Dispatchers.IO) { loadCategoryIcons(ctx) } }

    Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
        ShieldMeter(0f, 270.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 6.dp)) {
                if (custom) {
                    BasicTextField(
                        value = if (days == 0L) "" else days.toString(),
                        onValueChange = { v -> setDays(v.filter { it.isDigit() }.take(4).toLongOrNull() ?: 0L) },
                        textStyle = TextStyle(color = K.Text, fontSize = 64.sp, fontFamily = Serif, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        cursorBrush = SolidColor(K.Accent), singleLine = true,
                        modifier = Modifier.width(150.dp),
                    )
                } else SerifNumber("$days", 66)
                Text("day lock", color = K.Muted, fontSize = 15.sp, fontFamily = Inter)
                Spacer(Modifier.height(4.dp))
                Text("ends ${if (days > 0) endDate(days * DAY) else "—"}", color = K.Faint, fontSize = 12.5.sp, fontFamily = Inter)
            }
        }
    }
    Segmented(listOf(30L, 90L, 200L, 365L), if (custom) null else days, label = { "$it days" }) { custom = false; setDays(it) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Chip(if (custom) "Use presets" else "Custom days", K.Accent, Color.Transparent, Icons.Rounded.Edit) { custom = !custom }
    }

    KCard {
        Overline("Your goal")
        Spacer(Modifier.height(10.dp))
        BasicTextField(
            value = goal,
            onValueChange = { goal = it.take(80); LockStore.setGoal(goal) },
            textStyle = TextStyle(color = K.Text, fontSize = 22.sp, fontFamily = Serif, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(K.Accent),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (goal.isEmpty()) Text("Crack SBI PO 2027", color = K.Faint, fontSize = 22.sp, fontFamily = Serif)
                inner()
            },
        )
        Spacer(Modifier.height(6.dp))
        Text("Shown every time something gets blocked.", color = K.Faint, fontSize = 12.5.sp, fontFamily = Inter)
    }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(K.Surface).clickable(onClick = onGoList)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIconStack(APP_GROUP.flatMap { icons[it].orEmpty() }, Icons.Rounded.Block, K.Accent)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("What gets blocked", color = K.Text, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, fontFamily = Inter)
                Text("${state.categories.size} categories · apps, sites & searches", color = K.Muted, fontSize = 13.sp, fontFamily = Inter)
            }
            Chevron()
        }
        StatusStrip("Ready to block", K.Accent)
    }

    if (!state.ready) Banner(Icons.Rounded.Warning, K.Amber, "Setup needed", "Device Owner and the Guard must be on first.", onClick = onGoSetup)
    KGroup { KRow(Icons.Rounded.Spa, K.Red, "Feeling an urge?", "A 60-second reset that actually helps", onClick = onSos) }
}

@Composable
private fun ConfirmDialog(days: Long, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    val ok = typed.trim().equals("I AM READY", true) || typed.trim() == "मैं तैयार हूँ"
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = K.Surface,
        shape = RoundedCornerShape(28.dp),
        icon = { IconTile(Icons.Rounded.Lock, K.Accent, 52.dp) },
        title = { Text("Lock for $days days?", fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp, color = K.Text) },
        text = {
            Column {
                Text(
                    "Until ${endDate(days * DAY)} nothing on your list will open — not after a restart, in Safe Mode, or by changing the date. You can only extend it.",
                    color = K.Muted, fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp,
                )
                Spacer(Modifier.height(16.dp))
                Text("Type  I AM READY", color = K.Text, fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                InputBox(typed, "I AM READY") { typed = it }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = ok) {
                Text("Start lock", color = if (ok) K.Accent else K.Faint, fontFamily = Inter, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not yet", color = K.Muted, fontFamily = Inter) } },
    )
}

@Composable
private fun ActiveHome(state: UiState, onGoList: () -> Unit, onSos: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var extend by remember { mutableStateOf(false) }
    val days = state.remainingMs / DAY
    val hours = (state.remainingMs % DAY) / 3_600_000
    val mins = (state.remainingMs % 3_600_000) / 60_000
    val totalDays = (state.totalMs / DAY).coerceAtLeast(1)
    val done = if (state.totalMs > 0) 1f - state.remainingMs.toFloat() / state.totalMs else 0f
    val quote = remember { QUOTES.random() }

    Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
        ShieldMeter(done, 280.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 6.dp)) {
                SerifNumber("${countUp(days)}", 76)
                Text("days left", color = K.Text.copy(alpha = 0.8f), fontSize = 15.sp, fontFamily = Inter)
                Spacer(Modifier.height(4.dp))
                Text("${hours}h ${mins}m", color = K.Text.copy(alpha = 0.55f), fontSize = 12.5.sp, fontFamily = Inter)
            }
        }
    }

    KCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("This week", color = K.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = Inter, modifier = Modifier.weight(1f))
            Text("${state.strongDays} days strong", color = K.Accent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = Inter)
        }
        Spacer(Modifier.height(16.dp))
        WeekStrip(state.strongDays)
    }

    KCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Day ${state.strongDays + 1} of $totalDays", color = K.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = Inter, modifier = Modifier.weight(1f))
            Text("${(done * 100).toInt()}%", color = K.Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = Inter)
        }
        Spacer(Modifier.height(12.dp))
        LinearMeter(done)
        Spacer(Modifier.height(10.dp))
        Text("Unlocks on ${endDate(state.remainingMs, "EEE, d MMM yyyy")}", color = K.Muted, fontSize = 13.sp, fontFamily = Inter)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile("${countUp(state.strongDays)}", "Days strong", Modifier.weight(1f), K.Accent)
        StatTile("${countUp(state.todayBlocks.toLong())}", "Today", Modifier.weight(1f))
        StatTile("${countUp(state.count.toLong())}", "All time", Modifier.weight(1f))
    }

    KCard {
        Text("“", color = K.Accent, fontSize = 44.sp, fontFamily = Serif, lineHeight = 30.sp)
        Text(quote, color = K.Text, fontSize = 20.sp, lineHeight = 30.sp, fontFamily = QuoteFont)
        if (state.goal.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Chip("🎯  ${state.goal}", K.Text)
        }
    }

    KGroup {
        KRow(Icons.Rounded.Spa, K.Red, "Feeling an urge?", "Take a 60-second reset", onClick = onSos)
        KDivider()
        KRow(Icons.Rounded.Add, K.Accent, "Block more", "Apps, websites or keywords", onClick = onGoList)
        KDivider()
        KRow(Icons.Rounded.Schedule, K.Violet, "Extend lock", "Add days — it can never be shortened", onClick = { extend = true })
    }

    if (state.tamper > 0) Banner(Icons.Rounded.GppBad, K.Red, "Tampering caught", "Lock restarted at ${LockStore.FALLBACK_DAYS} days (${state.tamper}×).")
    if (!state.a11y) Banner(Icons.Rounded.Warning, K.Amber, "Guard is off", "Turn it on in Setup — blocking is weaker without it.")

    if (extend) {
        var pick by remember { mutableLongStateOf(30L) }
        AlertDialog(
            onDismissRequest = { extend = false },
            containerColor = K.Surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Extend lock", fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp, color = K.Text) },
            text = {
                Column {
                    Segmented(listOf(7L, 30L, 60L, 100L), pick, label = { "+$it" }, onSelect = { pick = it })
                    Spacer(Modifier.height(12.dp))
                    Text("New unlock date: ${endDate(state.remainingMs + pick * DAY)}", color = K.Muted, fontFamily = Inter, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    LockStore.extendDays(pick); toast(ctx, "Extended by $pick days"); extend = false; onChanged()
                }) { Text("Extend", color = K.Accent, fontFamily = Inter, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { extend = false }) { Text("Cancel", color = K.Muted, fontFamily = Inter) } },
        )
    }
}

// ================================================================= FOCUS

@Composable
fun FocusScreen(state: UiState, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var minutes by remember { mutableIntStateOf(50) }
    var blockYt by remember { mutableStateOf(true) }
    val running = state.focusLeftMs > 0
    val total = (if (running) state.focusLenMin else minutes) * 60_000L
    val left = if (running) state.focusLeftMs else total

    Box(Modifier.fillMaxSize()) {
        ScreenColumn {
            ScreenHeader("Focus") { Chip("🔥 ${state.focusStreak} day streak", K.Amber, K.Amber.copy(alpha = 0.12f)) }
            Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                HeroRing(if (running) left.toFloat() / total else 0f, 260.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SerifNumber(String.format(Locale.US, "%02d:%02d", left / 60_000, (left / 1000) % 60), 58)
                        Spacer(Modifier.height(6.dp))
                        Text(if (running) "Focusing — phone down" else "Deep work session", color = K.Muted, fontSize = 14.sp, fontFamily = Inter)
                    }
                }
            }
            if (!running) {
                Segmented(listOf(25, 50, 90, 120), minutes, label = { "$it min" }, onSelect = { minutes = it })
                KGroup {
                    KRow(
                        Icons.Rounded.Slideshow, K.Red, "Block YouTube too", "Until this session ends",
                        trailing = { KSwitch(blockYt) { blockYt = it } },
                    )
                }
            } else {
                SecondaryButton("End early — won't count", Modifier.fillMaxWidth(), color = K.Muted) { LockStore.stopFocus(); onChanged() }
            }
            SectionTitle("Your progress")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("${state.todayFocusMin}m", "Today", Modifier.weight(1f), K.Accent)
                StatTile("${state.focusStreak}", "Day streak", Modifier.weight(1f))
                StatTile("${state.totalFocusMin / 60}h", "All time", Modifier.weight(1f))
            }
        }
        if (!running) FloatingCta("Start $minutes-min focus") {
            LockStore.startFocus(minutes, blockYt); toast(ctx, "Focus started"); onChanged()
        }
    }
}

// ============================================================== BLOCKS

@Composable
fun BlocklistScreen(state: UiState, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var picker by remember { mutableStateOf(false) }
    var studyPicker by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    val studyApps = remember(version, state.categories) { LockStore.shieldExempt().sortedBy { appName(ctx, it).lowercase() } }
    val apps = remember(version, state.categories) { LockStore.customApps().sorted() }
    val domains = remember(version, state.categories) { LockStore.customDomains().sorted() }
    val words = remember(version, state.categories) { LockStore.customWords().sorted() }
    val icons by produceState(emptyMap<Category, List<ImageBitmap>>(), version) {
        value = withContext(Dispatchers.IO) { loadCategoryIcons(ctx) }
    }
    fun changed() { version++; onChanged(); bg { Policy.enforce(ctx.applicationContext) } }
    val until = if (state.active) "Locked till ${endDate(state.remainingMs, "EEE, d MMM")}" else null
    val toggle: (Category, Boolean) -> Unit = { c, v ->
        if (!LockStore.setCategory(c.id, v)) toast(ctx, "Can't turn off during a lock")
        changed()
    }

    ScreenColumn {
        ScreenHeader("Blocks") { Chip("Add app", K.Accent, K.Accent.copy(alpha = 0.12f), Icons.Rounded.Add) { picker = true } }

        SectionTitle("Apps & sites")
        APP_GROUP.forEach { c -> CategoryCard(c, state, icons[c].orEmpty(), until) { toggle(c, it) } }

        SectionTitle("Shorts")
        CategoryCard(Category.YT_SHORTS, state, emptyList(), until) { toggle(Category.YT_SHORTS, it) }

        SectionTitle("Safety net")
        SAFETY_GROUP.forEach { c -> CategoryCard(c, state, icons[c].orEmpty(), until) { toggle(c, it) } }

        SectionTitle("Your list")
        if (apps.isNotEmpty()) KGroup {
            apps.forEachIndexed { i, pkg ->
                if (i > 0) KDivider()
                KRow(Icons.Rounded.Apps, K.Muted, appName(ctx, pkg), pkg, trailing = { RemoveOrLock(!state.active) { LockStore.removeCustom("app", pkg); changed() } })
            }
        }
        AddInput("Block a website — example.com") { LockStore.addCustomDomain(it); changed() }
        if (domains.isNotEmpty()) KGroup {
            domains.forEachIndexed { i, d ->
                if (i > 0) KDivider()
                KRow(Icons.Rounded.Language, K.Blue, d, trailing = { RemoveOrLock(!state.active) { LockStore.removeCustom("domain", d); changed() } })
            }
        }
        AddInput("Block a search word") { LockStore.addCustomWord(it); changed() }
        if (words.isNotEmpty()) KGroup {
            words.forEachIndexed { i, w ->
                if (i > 0) KDivider()
                KRow(Icons.Rounded.TextFields, K.Violet, w, trailing = { RemoveOrLock(!state.active) { LockStore.removeCustom("word", w); changed() } })
            }
        }

        SectionTitle("Study apps")
        Text(
            "Some study apps refuse to open when they see a VPN. For these, the network shield steps aside while they're open — every app block stays on. Kavach adds them by itself when it sees a “VPN detected” message.",
            color = K.Muted, fontSize = 13.sp, lineHeight = 19.sp, fontFamily = Inter,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
        )
        KGroup {
            studyApps.forEachIndexed { i, pkg ->
                if (i > 0) KDivider()
                KRow(
                    Icons.Rounded.School, K.Blue, appName(ctx, pkg), "Shield pauses while it's open",
                    trailing = { RemoveOrLock(true) { LockStore.removeShieldExempt(pkg); DnsVpnService.reload(); changed() } },
                )
            }
            if (studyApps.isNotEmpty()) KDivider()
            KRow(Icons.Rounded.Add, K.Accent, "Add a study app", "If an app says “VPN / proxy detected”", onClick = { studyPicker = true })
        }

        SectionTitle("Strict mode protections", badge = if (state.owner) "ON" else null)
        KGroup {
            listOf(
                Triple(Icons.Rounded.DeleteForever, "Kavach can't be uninstalled", "Or force-stopped, or its data cleared"),
                Triple(Icons.Rounded.RestartAlt, "No Safe Mode, no reset", "Factory reset from Settings is blocked"),
                Triple(Icons.Rounded.InstallMobile, "No sideloaded apps", "APK installs blocked; blocked apps auto-remove"),
                Triple(Icons.Rounded.VpnLock, "DNS, VPN & date locked", "Filters can't be bypassed"),
                Triple(Icons.Rounded.Shield, "Network shield", "Blocked sites fail in every app, not just Chrome"),
            ).forEachIndexed { i, (ic, t, s) ->
                if (i > 0) KDivider()
                val shieldRow = i == 4
                val on = state.owner && state.active && (!shieldRow || DnsVpnService.running)
                KRow(
                    ic, if (state.owner) K.Accent else K.Faint, t, s,
                    trailing = {
                        Text(
                            if (on) "On" else if (state.owner && state.active) "Starting" else if (state.owner) "Ready" else "Setup",
                            color = if (on || (state.owner && !state.active)) K.Accent else K.Amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = Inter,
                        )
                    },
                )
            }
        }
    }

    if (studyPicker) AppPicker(onDismiss = { studyPicker = false }, title = "Add a study app", study = true) { pkg ->
        LockStore.addShieldExempt(pkg); DnsVpnService.reload(); changed(); toast(ctx, "${appName(ctx, pkg)} will open normally now")
    }
    if (picker) AppPicker(onDismiss = { picker = false }) { pkg ->
        LockStore.addCustomApp(pkg); changed(); toast(ctx, "${appName(ctx, pkg)} added")
    }
}

@Composable
private fun CategoryCard(c: Category, state: UiState, icons: List<ImageBitmap>, lockedUntil: String?, onToggle: (Boolean) -> Unit) {
    val u = c.ui()
    val on = c.id in state.categories
    val locked = lockedUntil != null && on
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(K.Surface)) {
        Row(Modifier.padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIconStack(icons, u.icon, u.color)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(u.title, color = K.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = Inter)
                Spacer(Modifier.height(2.dp))
                Text(u.desc, color = K.Muted, fontSize = 13.sp, lineHeight = 18.sp, fontFamily = Inter, maxLines = 2)
            }
            if (!locked) { Spacer(Modifier.width(8.dp)); KSwitch(on, onChange = onToggle) }
        }
        when {
            locked -> StatusStrip(lockedUntil ?: "", K.Accent, locked = true)
            on -> StatusStrip("Blocking", K.Accent)
            else -> StatusStrip("Turned off", K.Faint)
        }
    }
}

@Composable
private fun RemoveOrLock(removable: Boolean, onRemove: () -> Unit) {
    if (removable) IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, "Remove", tint = K.Faint) }
    else Icon(Icons.Rounded.Lock, null, tint = K.Amber, modifier = Modifier.size(18.dp))
}

@Composable
fun InputBox(value: String, hint: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = K.Text, fontSize = 15.sp, fontFamily = Inter),
        cursorBrush = SolidColor(K.Accent),
        modifier = modifier,
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(K.Surface).padding(horizontal = 20.dp, vertical = 17.dp)) {
                if (value.isEmpty()) Text(hint, color = K.Faint, fontSize = 15.sp, fontFamily = Inter)
                inner()
            }
        },
    )
}

@Composable
private fun AddInput(hint: String, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        InputBox(text, hint, Modifier.weight(1f)) { text = it }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(54.dp).clip(CircleShape).background(if (text.isBlank()) K.Surface else K.Accent)
                .clickable(enabled = text.isNotBlank()) { onAdd(text); text = "" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Add, "Add", tint = if (text.isBlank()) K.Faint else K.OnAccent) }
    }
}

private data class AppItem(val pkg: String, val label: String, val icon: ImageBitmap?)

@Composable
private fun AppPicker(onDismiss: () -> Unit, title: String = "Add an app", study: Boolean = false, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val apps by produceState<List<AppItem>?>(null) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName }.distinct().filter { it != ctx.packageName }
                .map { pkg ->
                    val info = try { pm.getApplicationInfo(pkg, 0) } catch (_: Exception) { null }
                    val icon = try { info?.loadIcon(pm)?.toBitmap(96, 96)?.asImageBitmap() } catch (_: Exception) { null }
                    AppItem(pkg, info?.loadLabel(pm)?.toString() ?: pkg, icon)
                }
                .sortedBy { it.label.lowercase() }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().glow().systemBarsPadding().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SerifTitle(title, Modifier.weight(1f), size = 30)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = K.Muted) }
            }
            Spacer(Modifier.height(12.dp))
            InputBox(query, "Search apps", Modifier.fillMaxWidth()) { query = it }
            Spacer(Modifier.height(12.dp))
            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = K.Accent) }
            } else {
                val custom = LockStore.customApps()
                val exempt = LockStore.shieldExempt()
                LazyColumn(Modifier.clip(RoundedCornerShape(24.dp)).background(K.Surface)) {
                    items(list.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }, key = { it.pkg }) { app ->
                        val added = study && app.pkg in exempt
                        val notAllowed = study && !added && !Rules.canExemptFromShield(ctx, app.pkg)
                        val blocked = if (study) added || notAllowed else app.pkg in custom || Rules.isBlockedPackage(ctx, app.pkg)
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = !blocked) { onPick(app.pkg); onDismiss() }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (app.icon != null) Image(app.icon, null, Modifier.size(42.dp).clip(CircleShape))
                            else Box(Modifier.size(42.dp).clip(CircleShape).background(K.Surface2))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, color = K.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = Inter)
                                Text(app.pkg, color = K.Faint, fontSize = 11.sp, fontFamily = Inter, maxLines = 1)
                            }
                            if (added) Chip("Added", K.Accent, K.Accent.copy(alpha = 0.12f))
                            else if (notAllowed) Chip("Not allowed", K.Faint)
                            else if (blocked) Chip("Blocking", K.Accent, K.Accent.copy(alpha = 0.12f))
                        }
                    }
                }
            }
        }
    }
}

fun appName(ctx: Context, pkg: String): String = try {
    ctx.packageManager.getApplicationInfo(pkg, 0).loadLabel(ctx.packageManager).toString()
} catch (_: Exception) { pkg }

// ================================================================= SETUP

@Composable
fun SetupScreen(state: UiState, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    val firstOpen = when { !state.owner -> 1; !state.secure -> 2; !state.a11y -> 3; !state.battery -> 4; else -> 0 }
    var open by remember(firstOpen) { mutableIntStateOf(firstOpen) }

    ScreenColumn {
        ScreenHeader("Setup") { Chip("${state.setupDone} of 4", if (state.setupDone == 4) K.Accent else K.Amber, K.Surface) }
        Text("One-time steps. About 10 minutes with a laptop and USB cable.", color = K.Muted, fontSize = 14.sp, fontFamily = Inter)
        LinearMeter(state.setupDone / 4f)
        Spacer(Modifier.height(4.dp))

        StepCard(1, state.owner, "Make Kavach Device Owner", "Blocks uninstall, Safe Mode and reset", open == 1, { open = if (open == 1) 0 else 1 }) {
            StepText("Remove every account (Google, Mi / OnePlus) for a few minutes and turn off Dual apps / Second space. Turn on USB debugging, connect the laptop and run:")
            CommandBox(CMD_OWNER)
        }
        StepCard(2, state.secure, "Self-repair permission", "Kavach turns its Guard back on by itself", open == 2, { open = if (open == 2) 0 else 2 }) {
            StepText("Run right after step 1, cable still connected:")
            CommandBox(CMD_SECURE)
        }
        StepCard(3, state.a11y, "Turn on the Guard", "Spots blocked apps, sites and searches", open == 3, { open = if (open == 3) 0 else 3 }) {
            StepText("Kavach only reads which app or page is open. Nothing leaves your phone.")
            PrimaryButton("Turn on Guard") {
                if (!Policy.ensureAccessibility(ctx)) {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    toast(ctx, "Find Kavach and turn it on")
                }
                onChanged()
            }
        }
        StepCard(4, state.battery, "Keep it running", "Xiaomi and OnePlus close background apps", open == 4, { open = if (open == 4) 0 else 4 }) {
            StepText("Allow unrestricted battery and turn on Autostart.")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Battery", Modifier.weight(1f)) {
                    try {
                        ctx.startActivity(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (_: Exception) {}
                }
                SecondaryButton("Autostart", Modifier.weight(1f)) {
                    try {
                        ctx.startActivity(
                            Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (_: Exception) { toast(ctx, "Settings › Apps › Kavach › Autostart") }
                }
            }
        }

        SectionTitle("App")
        KGroup {
            KRow(
                Icons.Rounded.SystemUpdate, K.Blue, "Check for update", updateMsg ?: "Installs the newest Kavach from GitHub",
                onClick = { updateMsg = "Downloading…"; bg { updateMsg = Updater.downloadAndInstall(ctx.applicationContext) } },
            )
            KDivider()
            KRow(
                Icons.Rounded.Info, K.Muted, "Kavach ${versionName(ctx)}",
                "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}", trailing = null,
            )
        }
        if (state.owner && !state.active) {
            SectionTitle("Danger zone")
            KGroup { KRow(Icons.Rounded.DeleteForever, K.Red, "Remove Device Owner", "Only when no lock is running", onClick = { confirmRemove = true }) }
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            containerColor = K.Surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Remove Device Owner?", fontFamily = Serif, fontWeight = FontWeight.Medium, color = K.Text) },
            text = { Text("You'll need the laptop setup again before the next lock.", color = K.Muted, fontFamily = Inter) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    toast(ctx, if (Policy.removeDeviceOwner(ctx)) "Removed" else "Couldn't remove")
                    onChanged()
                }) { Text("Remove", color = K.Red, fontFamily = Inter, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel", color = K.Muted, fontFamily = Inter) } },
        )
    }
}

private fun versionName(ctx: Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
} catch (_: Exception) { "" }

@Composable
private fun StepCard(
    n: Int, done: Boolean, title: String, subtitle: String, expanded: Boolean, onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(K.Surface)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(if (done) K.Accent else K.Surface2),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Rounded.Check, null, tint = K.OnAccent, modifier = Modifier.size(19.dp))
                else Text("$n", color = K.Text, fontWeight = FontWeight.SemiBold, fontFamily = Inter)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = K.Text, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, fontFamily = Inter)
                Text(if (done) "Done" else subtitle, color = if (done) K.Accent else K.Muted, fontSize = 13.sp, lineHeight = 18.sp, fontFamily = Inter)
            }
            Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = K.Faint)
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
    }
}

@Composable
private fun StepText(t: String) = Text(t, color = K.Muted, fontSize = 14.sp, lineHeight = 20.sp, fontFamily = Inter)

@Composable
private fun CommandBox(cmd: String) {
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(K.Bg)
            .clickable { clipboard.setText(AnnotatedString(cmd)); toast(ctx, "Copied") }
            .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(cmd, color = K.Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ContentCopy, "Copy", tint = K.Muted, modifier = Modifier.padding(8.dp).size(18.dp))
    }
}

// =================================================================== SOS

@Composable
fun SosScreen(state: UiState, onDone: () -> Unit) {
    var left by remember { mutableIntStateOf(60) }
    LaunchedEffect(Unit) {
        LockStore.incrementSos()
        while (left > 0) { delay(1000); left-- }
    }
    val t = rememberInfiniteTransition(label = "breath")
    val scale by t.animateFloat(0.6f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Reverse), label = "s")
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        SosContent(left, scale, ((60 - left) % 8) < 4, state, onDone)
    }
}

@Composable
fun SosContent(left: Int, scale: Float, inhale: Boolean, state: UiState, onDone: () -> Unit) {
    val quote = remember { QUOTES.random() }
    Column(
        Modifier.fillMaxSize().glow(strength = 0.22f).systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.6f))
        Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(230.dp * scale).clip(CircleShape).background(K.Accent.copy(alpha = 0.08f)))
            Box(Modifier.size(160.dp * scale).clip(CircleShape).background(K.Accent.copy(alpha = 0.16f)))
            SerifNumber("$left", 52)
        }
        Spacer(Modifier.height(26.dp))
        SerifTitle(if (inhale) "Breathe in…" else "Breathe out…", size = 34, align = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            "Urges peak and pass in 10–15 minutes. You don't have to act on this one.",
            color = K.Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, fontFamily = Inter,
        )
        Spacer(Modifier.weight(0.4f))
        KCard {
            Text(quote, color = K.Text, fontSize = 19.sp, lineHeight = 28.sp, fontFamily = QuoteFont)
            if (state.active) {
                Spacer(Modifier.height(10.dp))
                Text("${state.strongDays} days strong — don't reset the count.", color = K.Accent, fontSize = 13.sp, fontFamily = Inter)
            }
            Spacer(Modifier.height(16.dp))
            Overline("Do one now")
            Spacer(Modifier.height(6.dp))
            listOf(
                "Leave the room, drink a glass of water",
                "Put the phone in another room",
                "20 push-ups or a 5-minute walk",
                "Solve 10 quant or reasoning questions",
            ).forEach {
                Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(K.Accent))
                    Spacer(Modifier.width(12.dp))
                    Text(it, color = K.Text, fontSize = 14.5.sp, fontFamily = Inter)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PillCta(if (left == 0) "I'm okay — back to study" else "Stay with it · ${left}s", enabled = left == 0, onClick = onDone)
    }
}
