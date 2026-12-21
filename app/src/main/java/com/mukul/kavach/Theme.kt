package com.mukul.kavach

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

val Indigo = Color(0xFF4F46E5)
val Saffron = Color(0xFFF59E0B)
val Success = Color(0xFF16A34A)
val Danger = Color(0xFFDC2626)

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Saffron,
    onSecondary = Color(0xFF1F1300),
    secondaryContainer = Color(0xFFFFF1D6),
    onSecondaryContainer = Color(0xFF3B2600),
    background = Color(0xFFF6F7FB),
    surface = Color.White,
    surfaceVariant = Color(0xFFEEF0F7),
    onSurfaceVariant = Color(0xFF4B5068),
    error = Danger,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8B93FF),
    onPrimary = Color(0xFF14123A),
    primaryContainer = Color(0xFF2B2A6B),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF2A1A00),
    secondaryContainer = Color(0xFF4A3300),
    onSecondaryContainer = Color(0xFFFFE9B8),
    background = Color(0xFF0D1020),
    surface = Color(0xFF151A2E),
    surfaceVariant = Color(0xFF1E2440),
    onSurfaceVariant = Color(0xFFB7BCD6),
    error = Color(0xFFF87171),
)

@Composable
fun KavachTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}

/** गोल progress ring (बचा हुआ समय) */
@Composable
fun ProgressRing(
    progress: Float,
    size: Dp,
    stroke: Dp,
    track: Color,
    color: Color,
    content: @Composable () -> Unit,
) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val tl = Offset(w / 2, w / 2)
            val sz = Size(this.size.width - w, this.size.height - w)
            drawArc(track, -90f, 360f, false, topLeft = tl, size = sz, style = Stroke(w, cap = StrokeCap.Round))
            drawArc(
                color, -90f, 360f * progress.coerceIn(0f, 1f), false,
                topLeft = tl, size = sz, style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        content()
    }
}
