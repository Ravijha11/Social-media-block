@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.ravi.kavach

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LockStore.init(this)
        setContent { KavachTheme { KavachRoot() } }
    }

    override fun onResume() {
        super.onResume()
        Thread { Policy.enforce(applicationContext) }.start()
    }
}

private fun bg(block: () -> Unit) = Thread(block).start()
private fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

/** हर सेकंड बदलने वाली app state */
private data class UiState(
    val active: Boolean,
    val remainingMs: Long,
    val totalMs: Long,
    val owner: Boolean,
    val secure: Boolean,
    val a11y: Boolean,
    val battery: Boolean,
    val categories: Set<String>,
    val count: Int,
    val tamper: Int,
    val todayBlocks: Int,
    val strongDays: Long,
    val focusLeftMs: Long,
    val focusLenMin: Int,
    val todayFocusMin: Int,
    val focusStreak: Int,
    val totalFocusMin: Int,
)

private fun readState(ctx: Context): UiState {
    val pm = ctx.getSystemService(PowerManager::class.java)
    return UiState(
        active = LockStore.isActive(),
        remainingMs = LockStore.remainingMs(),
        totalMs = LockStore.totalMs(),
        owner = Policy.isDeviceOwner(ctx),
        secure = Policy.hasSecureSettings(ctx),
        a11y = Policy.isAccessibilityOn(ctx),
        battery = pm.isIgnoringBatteryOptimizations(ctx.packageName),
        categories = LockStore.enabledCategories(),
        count = LockStore.blockCount(),
        tamper = LockStore.tamperCount(),
        todayBlocks = LockStore.todayBlocks(),
        strongDays = LockStore.strongDays(),
        focusLeftMs = LockStore.focusRemainingMs(),
        focusLenMin = LockStore.focusLengthMin(),
        todayFocusMin = LockStore.todayFocusMin(),
        focusStreak = LockStore.focusStreak(),
        totalFocusMin = LockStore.totalFocusMin(),
    )
}

@Composable
private fun KavachRoot() {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(readState(ctx)) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) {
        while (true) {
            state = withContext(Dispatchers.IO) { readState(ctx) }
            delay(1000)
        }
    }
    val ready = state.owner && state.a11y
    var tab by remember { mutableIntStateOf(if (ready || state.active) 0 else 3) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Kavach", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    StatusPill(state.active)
                    Spacer(Modifier.width(12.dp))
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavItem(tab == 0, Icons.Filled.Home, "होम") { tab = 0 }
                NavItem(tab == 1, Icons.Filled.PlayArrow, "Focus") { tab = 1 }
                NavItem(tab == 2, Icons.Filled.List, "Block list") { tab = 2 }
                NavItem(tab == 3, Icons.Filled.Settings, "Setup", badge = !ready) { tab = 3 }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeTab(state, onGoSetup = { tab = 3 }, onGoList = { tab = 2 }, onChanged = { refresh++ })
                1 -> FocusTab(state, onChanged = { refresh++ })
                2 -> BlockListTab(state, onChanged = { refresh++ })
                else -> SetupTab(state, onChanged = { refresh++ })
            }
        }
    }
}

@Composable
private fun RowScope.NavItem(selected: Boolean, icon: ImageVector, label: String, badge: Boolean = false, onClick: () -> Unit) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            if (badge) BadgedBox(badge = { Badge() }) { Icon(icon, null) } else Icon(icon, null)
        },
        label = { Text(label) },
    )
}

@Composable
private fun StatusPill(active: Boolean) {
    val c = if (active) Success else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(shape = RoundedCornerShape(50), color = c.copy(alpha = 0.12f)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(c, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(if (active) "Strict ON" else "OFF", color = c, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// =============================================================== HOME TAB

@Composable
private fun HomeTab(state: UiState, onGoSetup: () -> Unit, onGoList: () -> Unit, onChanged: () -> Unit) {
    var sos by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SosButton { sos = true }
        if (state.active) ActiveDashboard(state, onGoList, onChanged) else StartCard(state, onGoSetup, onChanged)
    }
    if (sos) SosDialog(state) { sos = false }
}

@Composable
private fun ActiveDashboard(state: UiState, onGoList: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var showExtend by remember { mutableStateOf(false) }
    val days = state.remainingMs / (24L * 60 * 60 * 1000)
    val progress = if (state.totalMs > 0) state.remainingMs.toFloat() / state.totalMs else 0f
    val endDate = SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("hi-IN"))
        .format(Date(System.currentTimeMillis() + state.remainingMs))

    ElevatedCard(shape = RoundedCornerShape(28.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProgressRing(
                progress = progress, size = 210.dp, stroke = 16.dp,
                track = MaterialTheme.colorScheme.surfaceVariant, color = MaterialTheme.colorScheme.primary,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$days", fontSize = 56.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    Text("दिन बाकी", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(formatDuration(state.remainingMs), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("Lock खुलेगा लगभग: $endDate", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatCard(Modifier.weight(1f), "${state.strongDays}", "दिन से strong")
        StatCard(Modifier.weight(1f), "${state.todayBlocks}", "आज रोका")
        StatCard(Modifier.weight(1f), "${state.count}", "कुल रोका")
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(20.dp)) {
        Text(
            "🎯 ${LockStore.goal()}",
            Modifier.padding(18.dp).fillMaxWidth(),
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }

    if (state.tamper > 0) {
        InfoCard(Icons.Filled.Warning, Danger, "Lock तोड़ने की कोशिश पकड़ी गई (${state.tamper} बार) — इसलिए lock फिर से ${LockStore.FALLBACK_DAYS} दिन का हो गया।")
    }
    if (!state.a11y) {
        InfoCard(Icons.Filled.Warning, Danger, "Accessibility बंद है — Setup tab में चालू करें, वरना app/website block कमज़ोर रहेगा।")
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { showExtend = true }, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp)) {
            Text("समय बढ़ाएँ")
        }
        Button(onClick = onGoList, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp)) {
            Text("और block जोड़ें")
        }
    }
    Text(
        "Strict Mode में lock घटाया या हटाया नहीं जा सकता — सिर्फ बढ़ाया जा सकता है।",
        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )

    if (showExtend) {
        var pick by remember { mutableLongStateOf(30L) }
        AlertDialog(
            onDismissRequest = { showExtend = false },
            title = { Text("Lock कितना बढ़ाएँ?") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7L, 30L, 60L, 100L).forEach { d ->
                        FilterChip(selected = pick == d, onClick = { pick = d }, label = { Text("+$d दिन") })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    LockStore.extendDays(pick)
                    toast(ctx, "Lock $pick दिन बढ़ गया")
                    showExtend = false
                    onChanged()
                }) { Text("बढ़ाएँ") }
            },
            dismissButton = { TextButton(onClick = { showExtend = false }) { Text("रहने दें") } },
        )
    }
}

@Composable
private fun StatCard(modifier: Modifier, value: String, label: String) {
    Card(modifier, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StartCard(state: UiState, onGoSetup: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var days by remember { mutableLongStateOf(200L) }
    var customText by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf(LockStore.goal()) }
    var confirm by remember { mutableStateOf(false) }
    val ready = state.owner && state.a11y

    ElevatedCard(shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.padding(22.dp)) {
            Text("Strict Mode", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "एक बार शुरू किया तो चुने हुए दिनों तक न lock हटेगा, न ढीला होगा — phone restart, date बदलना, uninstall, Safe Mode, कुछ काम नहीं करेगा।",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
            )
            Spacer(Modifier.height(18.dp))
            Text("कितने दिन?", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30L, 90L, 200L, 365L).forEach { d ->
                    FilterChip(
                        selected = days == d && customText.isEmpty(),
                        onClick = { days = d; customText = "" },
                        label = { Text("$d दिन") },
                    )
                }
            }
            OutlinedTextField(
                value = customText,
                onValueChange = { v ->
                    customText = v.filter { it.isDigit() }.take(4)
                    customText.toLongOrNull()?.let { days = it }
                },
                label = { Text("या अपने दिन लिखें") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it.take(80); LockStore.setGoal(goal) },
                label = { Text("आपका लक्ष्य (block screen पर दिखेगा)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Text("Block होगा:", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Category.entries.filter { it.id in state.categories }.forEach {
                    AssistChip(onClick = {}, label = { Text(it.title, fontSize = 12.sp) })
                }
            }
            Spacer(Modifier.height(18.dp))
            if (!ready) {
                InfoCard(Icons.Filled.Info, Saffron, "पहले Setup पूरा करें: Device Owner और Accessibility दोनों ज़रूरी हैं।")
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onGoSetup, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("Setup पर जाएँ")
                }
            } else {
                Button(
                    onClick = { confirm = true },
                    enabled = days in 1..3650,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("🔒  $days दिन का Strict Mode शुरू करें", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }

    if (confirm) {
        var typed by remember { mutableStateOf("") }
        val phrase = "मैं तैयार हूँ"
        AlertDialog(
            onDismissRequest = { confirm = false },
            icon = { Icon(Icons.Filled.Warning, null, tint = Danger) },
            title = { Text("पक्का?") },
            text = {
                Column {
                    Text("$days दिन तक ये lock किसी भी तरह नहीं हटेगा — आप ख़ुद भी नहीं हटा पाएँगे। सिर्फ समय बढ़ा सकेंगे।")
                    Spacer(Modifier.height(12.dp))
                    Text("पक्का करने के लिए लिखें:  $phrase", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = typed, onValueChange = { typed = it }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = typed.trim() == phrase || typed.trim().equals("I AM READY", true),
                    onClick = {
                        confirm = false
                        bg { Policy.startLock(ctx.applicationContext, days) }
                        toast(ctx, "Strict Mode शुरू 🔒")
                        onChanged()
                    },
                ) { Text("शुरू करें", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("रुकिए") } },
        )
    }
}

// ========================================================== BLOCK LIST TAB

@Composable
private fun BlockListTab(state: UiState, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var picker by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    val customApps = remember(version, state) { LockStore.customApps().sorted() }
    val customDomains = remember(version, state) { LockStore.customDomains().sorted() }
    val customWords = remember(version, state) { LockStore.customWords().sorted() }
    fun changed() { version++; onChanged(); bg { Policy.enforce(ctx.applicationContext) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.active) {
            InfoCard(Icons.Filled.Lock, MaterialTheme.colorScheme.primary, "Lock चल रहा है — अभी सिर्फ नई चीज़ें जोड़ सकते हैं, हटा नहीं सकते।")
        }
        SectionTitle("Categories")
        Category.entries.forEach { c ->
            val on = c.id in state.categories
            Card(shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(c.desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = on,
                        onCheckedChange = { v ->
                            if (!LockStore.setCategory(c.id, v)) toast(ctx, "Lock के दौरान बंद नहीं कर सकते")
                            changed()
                        },
                        enabled = !(state.active && on),
                    )
                }
            }
        }

        SectionTitle("और apps")
        Button(onClick = { picker = true }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Phone से app चुनें")
        }
        customApps.forEach { pkg ->
            CustomRow(appName(ctx, pkg), pkg, removable = !state.active) {
                LockStore.removeCustom("app", pkg); changed()
            }
        }

        SectionTitle("और websites")
        AddField("जैसे: example.com") { LockStore.addCustomDomain(it); changed() }
        customDomains.forEach { d -> CustomRow(d, null, !state.active) { LockStore.removeCustom("domain", d); changed() } }

        SectionTitle("और block शब्द (search में)")
        AddField("कोई शब्द") { LockStore.addCustomWord(it); changed() }
        customWords.forEach { w -> CustomRow(w, null, !state.active) { LockStore.removeCustom("word", w); changed() } }
        Spacer(Modifier.height(24.dp))
    }

    if (picker) AppPicker(onDismiss = { picker = false }) { pkg ->
        LockStore.addCustomApp(pkg); changed()
        toast(ctx, "${appName(ctx, pkg)} block list में जुड़ गया")
    }
}

@Composable
private fun SectionTitle(t: String) =
    Text(t, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))

@Composable
private fun AddField(hint: String, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            placeholder = { Text(hint) }, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        FilledIconButton(onClick = { if (text.isNotBlank()) { onAdd(text); text = "" } }) {
            Icon(Icons.Filled.Add, "जोड़ें")
        }
    }
}

@Composable
private fun CustomRow(title: String, sub: String?, removable: Boolean, onRemove: () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium)
                if (sub != null) Text(sub, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (removable) IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, "हटाएँ") }
            else Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

private data class AppItem(val pkg: String, val label: String, val icon: ImageBitmap?)

@Composable
private fun AppPicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppItem>?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .map { it.activityInfo.packageName }
                .distinct()
                .filter { it != ctx.packageName }
                .map { pkg ->
                    val info = try { pm.getApplicationInfo(pkg, 0) } catch (_: Exception) { null }
                    val icon = try { info?.loadIcon(pm)?.toBitmap(72, 72)?.asImageBitmap() } catch (_: Exception) { null }
                    AppItem(pkg, info?.loadLabel(pm)?.toString() ?: pkg, icon)
                }
                .sortedBy { it.label.lowercase() }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("App चुनें", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "बंद") }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text("खोजें") }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                val list = apps
                if (list == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    val blocked = LockStore.customApps()
                    LazyColumn {
                        items(list.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }) { app ->
                            Row(
                                Modifier.fillMaxWidth().clickable(enabled = app.pkg !in blocked) { onPick(app.pkg); onDismiss() }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (app.icon != null) Image(app.icon, null, Modifier.size(40.dp))
                                else Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(app.label, fontWeight = FontWeight.Medium)
                                    Text(app.pkg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (app.pkg in blocked || Rules.isBlockedPackage(ctx, app.pkg)) {
                                    Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun appName(ctx: Context, pkg: String): String = try {
    ctx.packageManager.getApplicationInfo(pkg, 0).loadLabel(ctx.packageManager).toString()
} catch (_: Exception) { pkg }

// =============================================================== SETUP TAB

@Composable
private fun SetupTab(state: UiState, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Setup", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "ये steps एक बार करने हैं। Step 1 और 2 के लिए laptop पर ADB चाहिए (README में पूरा तरीका है)।",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        StepCard(
            n = 1, done = state.owner, title = "Device Owner",
            body = "Phone से सारे accounts (Google, Mi/OnePlus) कुछ देर के लिए हटाएँ, Dual apps/Second space/Parallel apps बंद करें, USB debugging चालू करके laptop से ये command चलाएँ:",
            command = CMD_OWNER,
        )
        StepCard(
            n = 2, done = state.secure, title = "Extra permission",
            body = "इससे कोई Accessibility बंद करे तो Kavach उसे अपने-आप फिर चालू कर देगा:",
            command = CMD_SECURE,
        )
        StepCard(
            n = 3, done = state.a11y, title = "Accessibility",
            body = "App/website/search पहचानने के लिए ज़रूरी।",
            action = if (state.a11y) null else ("चालू करें" to {
                if (!Policy.ensureAccessibility(ctx)) {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    toast(ctx, "Kavach ढूँढकर चालू करें")
                }
                onChanged()
            }),
        )
        StepCard(
            n = 4, done = state.battery, title = "Background में चलने दें",
            body = "Xiaomi और OnePlus apps को background में बंद कर देते हैं। Battery restriction हटाएँ और Autostart चालू करें।",
            action = "Battery छूट दें" to {
                try {
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                } catch (_: Exception) {}
            },
            action2 = if (Build.MANUFACTURER.equals("Xiaomi", true) || Build.MANUFACTURER.equals("Redmi", true)) {
                "Autostart" to {
                    try {
                        ctx.startActivity(
                            Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (_: Exception) { toast(ctx, "Settings › Apps › Kavach › Autostart चालू करें") }
                }
            } else null,
        )

        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("App update", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    "Lock के दौरान APK file से install बंद रहता है, इसलिए नया version यहीं से आएगा (GitHub Release से)।",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = {
                    updateMsg = "Download हो रहा है…"
                    bg { val m = Updater.downloadAndInstall(ctx.applicationContext); updateMsg = m }
                }) { Text("Update देखें") }
                updateMsg?.let { Spacer(Modifier.height(6.dp)); Text(it, fontSize = 13.sp) }
            }
        }

        if (state.owner && !state.active) {
            Card(shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, Danger.copy(alpha = 0.4f))) {
                Column(Modifier.padding(18.dp)) {
                    Text("Device Owner हटाएँ", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Danger)
                    Text(
                        "सिर्फ तब दिखता है जब कोई lock नहीं चल रहा। इसके बाद Kavach को normal तरीके से uninstall कर सकते हैं।",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { confirmRemove = true }) { Text("हटाएँ", color = Danger) }
                }
            }
        }

        Text(
            "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} • Kavach ${BuildConfigCompat.versionName(ctx)}",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Device Owner हटाएँ?") },
            text = { Text("इसके बाद Strict Mode दोबारा शुरू करने के लिए laptop से फिर setup करना पड़ेगा।") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    toast(ctx, if (Policy.removeDeviceOwner(ctx)) "हटा दिया" else "नहीं हटा")
                    onChanged()
                }) { Text("हटाएँ", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("रहने दें") } },
        )
    }
}

private object BuildConfigCompat {
    fun versionName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    } catch (_: Exception) { "" }
}

@Composable
private fun StepCard(
    n: Int,
    done: Boolean,
    title: String,
    body: String,
    command: String? = null,
    action: Pair<String, () -> Unit>? = null,
    action2: Pair<String, () -> Unit>? = null,
) {
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(30.dp).background(if (done) Success else MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    else Text("$n", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text(if (done) "हो गया" else "बाकी", color = if (done) Success else Saffron, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            if (!done) {
                Spacer(Modifier.height(8.dp))
                Text(body, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (command != null) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().clickable {
                            clipboard.setText(AnnotatedString(command)); toast(ctx, "Command copy हो गया")
                        },
                    ) {
                        Text(command, Modifier.padding(12.dp), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                    Text("(दबाकर copy करें)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (action != null || action2 != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        action?.let { (label, fn) -> Button(onClick = fn, shape = RoundedCornerShape(12.dp)) { Text(label) } }
                        action2?.let { (label, fn) -> OutlinedButton(onClick = fn, shape = RoundedCornerShape(12.dp)) { Text(label) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(icon: ImageVector, tint: Color, text: String) {
    Surface(shape = RoundedCornerShape(16.dp), color = tint.copy(alpha = 0.10f)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint)
            Spacer(Modifier.width(10.dp))
            Text(text, fontSize = 13.sp)
        }
    }
}


// ================================================================ SOS (urge)

@Composable
private fun SosButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Danger.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, Danger.copy(alpha = 0.35f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🆘", fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("मन भटक रहा है? Urge आ रहा है?", fontWeight = FontWeight.Bold, color = Danger)
                Text("यहाँ दबाइए — 60 सेकंड, फिर वापस पढ़ाई", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SosDialog(state: UiState, onDone: () -> Unit) {
    var left by remember { mutableIntStateOf(60) }
    LaunchedEffect(Unit) {
        LockStore.incrementSos()
        while (left > 0) { delay(1000); left-- }
    }
    val breath = rememberInfiniteTransition(label = "breath")
    val scale by breath.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Reverse),
        label = "scale",
    )
    val inhale = ((60 - left) % 8) < 4
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0D1020)) {
            Column(
                Modifier.fillMaxSize().systemBarsPadding().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(220.dp * scale).background(Indigo.copy(alpha = 0.35f), CircleShape),
                    )
                    Box(
                        Modifier.size(140.dp * scale).background(Indigo.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {}
                    Text("$left", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(20.dp))
                Text(if (inhale) "धीरे-धीरे साँस अंदर…" else "धीरे-धीरे साँस बाहर…", color = Color.White, fontSize = 22.sp)
                Spacer(Modifier.height(24.dp))
                Text(
                    "ये feeling 10–15 मिनट में अपने-आप चली जाती है। इसे बस गुज़रने दीजिए।",
                    color = Color(0xFFB7BCD6), textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Surface(color = Color(0x22FFFFFF), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("🎯 ${LockStore.goal()}", color = Color.White, fontWeight = FontWeight.SemiBold)
                        if (state.active) Text("${state.strongDays} दिन से strong — ये गिनती मत तोड़िए", color = Saffron, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        listOf(
                            "उठिए, कमरे से बाहर जाइए, पानी पीजिए",
                            "Phone दूसरे कमरे में रखिए",
                            "20 push-ups या 5 मिनट तेज़ चलिए",
                            "अभी 10 Quant / Reasoning सवाल लगाइए",
                        ).forEach { Text("•  $it", color = Color(0xFFDDE0F0), fontSize = 14.sp) }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onDone,
                    enabled = left == 0,
                    colors = ButtonDefaults.buttonColors(containerColor = Saffron, contentColor = Color(0xFF1F1300)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(if (left == 0) "मैं ठीक हूँ — पढ़ाई पर वापस" else "$left सेकंड रुकिए…") }
            }
        }
    }
}

// =============================================================== FOCUS TAB

@Composable
private fun FocusTab(state: UiState, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var minutes by remember { mutableIntStateOf(50) }
    var blockYt by remember { mutableStateOf(true) }
    val running = state.focusLeftMs > 0

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ElevatedCard(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val total = (if (running) state.focusLenMin else minutes) * 60_000L
                val left = if (running) state.focusLeftMs else total
                val mm = left / 60_000
                val ss = (left / 1000) % 60
                ProgressRing(
                    progress = if (total > 0) left.toFloat() / total else 0f, size = 230.dp, stroke = 14.dp,
                    track = MaterialTheme.colorScheme.surfaceVariant,
                    color = if (running) Saffron else MaterialTheme.colorScheme.primary,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(String.format(Locale.US, "%02d:%02d", mm, ss), fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
                        Text(if (running) "Focus चल रहा है" else "Deep Focus", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (!running) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 50, 90, 120).forEach { m ->
                            FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text("$m मिनट") })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Focus में YouTube भी बंद", Modifier.weight(1f))
                        Switch(checked = blockYt, onCheckedChange = { blockYt = it })
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { LockStore.startFocus(minutes, blockYt); toast(ctx, "Focus शुरू — $minutes मिनट"); onChanged() },
                        modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                    ) { Text("▶  Focus शुरू करें", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                } else {
                    Text("Phone रख दीजिए। Timer पूरा होने पर ये session गिना जाएगा।", textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { LockStore.stopFocus(); onChanged() }, shape = RoundedCornerShape(14.dp)) {
                        Text("छोड़ दें (गिना नहीं जाएगा)")
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(Modifier.weight(1f), "${state.todayFocusMin}", "आज मिनट")
            StatCard(Modifier.weight(1f), "🔥 ${state.focusStreak}", "दिन streak")
            StatCard(Modifier.weight(1f), "${state.totalFocusMin / 60}", "कुल घंटे")
        }
        Text(
            "रोज़ कम से कम एक session पूरा करें तो streak बढ़ती है।",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}
