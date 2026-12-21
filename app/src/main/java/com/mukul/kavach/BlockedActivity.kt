package com.mukul.kavach

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Blocked app / website खोलने पर दिखने वाली screen */
class BlockedActivity : ComponentActivity() {
    companion object {
        const val EXTRA_REASON = "reason"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LockStore.init(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "ये block है"
        setContent {
            KavachTheme {
                BlockedScreen(
                    reason = reason,
                    remaining = formatDuration(LockStore.remainingMs()),
                    goal = LockStore.goal(),
                    count = LockStore.blockCount(),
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
private fun BlockedScreen(reason: String, remaining: String, goal: String, count: Int, onHome: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1E1B4B), Color(0xFF0D1020)))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(28.dp).systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(96.dp).background(Color(0x334F46E5), RoundedCornerShape(32.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Lock, null, tint = Saffron, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(reason, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text("Strict Mode चल रहा है", color = Color(0xFFB7BCD6), fontSize = 16.sp)
            Spacer(Modifier.height(28.dp))
            Surface(color = Color(0x22FFFFFF), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎯 $goal", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text("Lock खुलने में: $remaining", color = Saffron, fontSize = 15.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Text("अब तक $count बार ख़ुद को रोका", color = Color(0xFFB7BCD6), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onHome,
                colors = ButtonDefaults.buttonColors(containerColor = Saffron, contentColor = Color(0xFF1F1300)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("पढ़ाई पर वापस", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}
