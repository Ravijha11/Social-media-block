package com.ravi.kavach

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Blocked app / website / search खोलने पर दिखने वाली screen */
class BlockedActivity : ComponentActivity() {
    companion object {
        const val EXTRA_REASON = "reason"
        const val EXTRA_PKG = "pkg"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        LockStore.init(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "This is blocked"
        val remaining = LockStore.remainingMs()
        val icon = intent.getStringExtra(EXTRA_PKG)?.let { pkg ->
            try {
                packageManager.getApplicationIcon(
                    packageManager.getApplicationInfo(pkg, android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES),
                ).toBitmap(160, 160).asImageBitmap()
            } catch (_: Exception) { null }
        }
        setContent {
            KavachTheme {
                BlockedContent(
                    reason = reason,
                    icon = icon,
                    daysLeft = remaining / (24L * 60 * 60 * 1000),
                    locked = remaining > 0,
                    goal = LockStore.goal(),
                    today = LockStore.todayBlocks(),
                    onHome = { goHome() },
                )
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}

@Composable
fun BlockedContent(
    reason: String, daysLeft: Long, locked: Boolean, goal: String, today: Int,
    icon: ImageBitmap? = null, onHome: () -> Unit,
) {
    val quote = androidx.compose.runtime.remember { QUOTES.random() }
    Column(
        Modifier.fillMaxSize().glow(strength = 0.20f).systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.7f))
        if (icon != null) {
            // असली app का icon, फीका किया हुआ, ऊपर ताले का बिल्ला
            Box(Modifier.size(112.dp)) {
                Image(
                    icon, null,
                    Modifier.size(100.dp).align(Alignment.Center).clip(RoundedCornerShape(28.dp)),
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                    alpha = 0.55f,
                )
                Box(
                    Modifier.size(44.dp).align(Alignment.BottomEnd).clip(CircleShape).background(K.Accent)
                        .border(3.dp, K.Bg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Lock, null, tint = K.OnAccent, modifier = Modifier.size(22.dp)) }
            }
        } else {
            ShieldMeter(1f, 120.dp) { Icon(Icons.Rounded.Lock, null, tint = K.Paper, modifier = Modifier.size(34.dp)) }
        }
        Spacer(Modifier.height(22.dp))
        Chip("Blocked by Kavach", K.Accent, K.Accent.copy(alpha = 0.12f))
        Spacer(Modifier.height(16.dp))
        SerifTitle(reason, size = 36, align = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            if (locked) "Strict Mode · $daysLeft days to go" else "Focus session running",
            color = K.Muted, fontSize = 15.sp, fontFamily = Inter,
        )
        Spacer(Modifier.weight(0.5f))
        KCard {
            Text("“", color = K.Accent, fontSize = 44.sp, fontFamily = Serif, lineHeight = 30.sp)
            Text(quote, color = K.Text, fontSize = 21.sp, lineHeight = 31.sp, fontFamily = QuoteFont)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (goal.isNotBlank()) Chip("🎯  $goal", K.Text)
                Spacer(Modifier.weight(1f))
                Text("Held back $today× today", color = K.Muted, fontSize = 12.5.sp, fontFamily = Inter)
            }
        }
        Spacer(Modifier.height(16.dp))
        PillCta("Back to study", onClick = onHome)
    }
}
