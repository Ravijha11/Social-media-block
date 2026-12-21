package com.ravi.kavach

import android.content.Context
import android.os.Bundle
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        LockStore.init(this)
        setContent { KavachTheme { KavachRoot() } }
    }

    override fun onResume() {
        super.onResume()
        Thread { Policy.enforce(applicationContext) }.start()
    }
}

internal fun bg(block: () -> Unit) = Thread(block).start()
internal fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

/** हर सेकंड बदलने वाली app state */
data class UiState(
    val active: Boolean = false,
    val remainingMs: Long = 0,
    val totalMs: Long = 0,
    val owner: Boolean = false,
    val secure: Boolean = false,
    val a11y: Boolean = false,
    val battery: Boolean = false,
    val categories: Set<String> = emptySet(),
    val count: Int = 0,
    val tamper: Int = 0,
    val todayBlocks: Int = 0,
    val strongDays: Long = 0,
    val focusLeftMs: Long = 0,
    val focusLenMin: Int = 50,
    val todayFocusMin: Int = 0,
    val focusStreak: Int = 0,
    val totalFocusMin: Int = 0,
    val goal: String = "",
) {
    val ready get() = owner && a11y
    val setupDone get() = listOf(owner, secure, a11y, battery).count { it }
}

fun readState(ctx: Context): UiState {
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
        goal = LockStore.goal(),
    )
}

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Shield),
    FOCUS("Focus", Icons.Rounded.HourglassBottom),
    BLOCKLIST("Blocks", Icons.Rounded.Block),
    SETUP("Setup", Icons.Rounded.Tune),
}

@Composable
fun KavachRoot() {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(readState(ctx)) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) {
        while (true) {
            state = withContext(Dispatchers.IO) { readState(ctx) }
            delay(1000)
        }
    }
    var tab by remember { mutableStateOf(if (state.ready || state.active) Tab.HOME else Tab.SETUP) }
    AppScaffold(state, tab, onTab = { tab = it }, onChanged = { refresh++ })
}

/** Screens + bottom bar (screenshot tests भी इसी को इस्तेमाल करते हैं) */
@Composable
fun AppScaffold(state: UiState, tab: Tab, onTab: (Tab) -> Unit, onChanged: () -> Unit) {
    Box(Modifier.fillMaxSize().glow()) {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { t ->
                when (t) {
                    Tab.HOME -> HomeScreen(
                        state, onGoSetup = { onTab(Tab.SETUP) }, onGoList = { onTab(Tab.BLOCKLIST) },
                        onGoFocus = { onTab(Tab.FOCUS) }, onChanged = onChanged,
                    )
                    Tab.FOCUS -> FocusScreen(state, onChanged)
                    Tab.BLOCKLIST -> BlocklistScreen(state, onChanged)
                    Tab.SETUP -> SetupScreen(state, onChanged)
                }
            }
        }
        BottomBar(tab, setupBadge = !state.ready, onTab = onTab, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/** नीचे तैरता हुआ tab bar */
@Composable
private fun BottomBar(tab: Tab, setupBadge: Boolean, onTab: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, K.Bg.copy(alpha = 0.92f), K.Bg)))
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(K.Surface)
                .border(1.dp, K.Stroke, RoundedCornerShape(28.dp)).padding(horizontal = 6.dp, vertical = 8.dp),
        ) {
            Tab.entries.forEach { t ->
                val on = t == tab
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable { onTab(t) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        Icon(t.icon, t.label, tint = if (on) K.Accent else K.Muted, modifier = Modifier.size(25.dp))
                        if (t == Tab.SETUP && setupBadge) {
                            Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp)) { StatusDot(K.Amber) }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        t.label, color = if (on) K.Accent else K.Muted, fontSize = 12.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontFamily = Inter,
                    )
                }
            }
        }
    }
}
