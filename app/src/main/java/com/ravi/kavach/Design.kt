@file:OptIn(ExperimentalTextApi::class)

package com.ravi.kavach

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============================================================ design tokens

object K {
    val Bg = Color(0xFF0C0D0B)
    val Surface = Color(0xFF171916)
    val Surface2 = Color(0xFF21241F)
    val Stroke = Color(0xFF2B2F29)
    val Text = Color(0xFFF2F4EF)
    val Muted = Color(0xFF9CA39A)
    val Faint = Color(0xFF656C63)
    val Accent = Color(0xFF8AD95E)      // Kavach green
    val OnAccent = Color(0xFF0B1705)
    val Paper = Color(0xFFF3F5EF)       // light pill buttons
    val Ink = Color(0xFF10120E)
    val Green = Color(0xFF8AD95E)
    val Amber = Color(0xFFF5B642)
    val Red = Color(0xFFFF6B6B)
    val Blue = Color(0xFF7FA8FF)
    val Violet = Color(0xFFB49BFF)
}

private fun inter(weight: Int) = Font(
    R.font.inter, weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private fun fraunces(weight: Int) = Font(
    R.font.fraunces, weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("opsz", 72f)),
)

val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))
val Serif = FontFamily(fraunces(400), fraunces(500), fraunces(600))

/** Quotes के लिए: Hindi + English दोनों में सुंदर serif */
val QuoteFont = FontFamily(Font(R.font.tiro_hindi))

private val Num = TextStyle(fontFamily = Inter, fontFeatureSettings = "tnum")

private val KTypography = Typography().let { t ->
    fun TextStyle.i() = copy(fontFamily = Inter, letterSpacing = 0.sp)
    Typography(
        displayLarge = t.displayLarge.i(), displayMedium = t.displayMedium.i(), displaySmall = t.displaySmall.i(),
        headlineLarge = t.headlineLarge.i(), headlineMedium = t.headlineMedium.i(), headlineSmall = t.headlineSmall.i(),
        titleLarge = t.titleLarge.i(), titleMedium = t.titleMedium.i(), titleSmall = t.titleSmall.i(),
        bodyLarge = t.bodyLarge.i(), bodyMedium = t.bodyMedium.i(), bodySmall = t.bodySmall.i(),
        labelLarge = t.labelLarge.i(), labelMedium = t.labelMedium.i(), labelSmall = t.labelSmall.i(),
    )
}

private val KColors = darkColorScheme(
    primary = K.Accent, onPrimary = K.OnAccent,
    secondary = K.Violet, onSecondary = Color.Black,
    background = K.Bg, onBackground = K.Text,
    surface = K.Surface, onSurface = K.Text,
    surfaceVariant = K.Surface2, onSurfaceVariant = K.Muted,
    surfaceContainer = K.Surface, surfaceContainerHigh = K.Surface2, surfaceContainerHighest = K.Surface2,
    outline = K.Stroke, outlineVariant = K.Stroke,
    error = K.Red,
)

@Composable
fun KavachTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KColors, typography = KTypography, content = content)
}

/** ऊपर हल्की रोशनी वाला background */
fun Modifier.glow(color: Color = K.Accent, strength: Float = 0.16f): Modifier = drawBehind {
    drawRect(K.Bg)
    drawRect(
        Brush.radialGradient(
            listOf(color.copy(alpha = strength), Color.Transparent),
            center = Offset(size.width / 2f, size.height * 0.06f),
            radius = size.width * 0.95f,
        ),
    )
}

// ================================================================ text

@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = K.Faint) =
    Text(
        text.uppercase(), modifier,
        color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, fontFamily = Inter,
    )

@Composable
fun SerifTitle(text: String, modifier: Modifier = Modifier, size: Int = 34, color: Color = K.Text, align: TextAlign = TextAlign.Start) =
    Text(
        text, modifier, color = color, fontSize = size.sp, lineHeight = (size * 1.15f).sp,
        fontFamily = Serif, fontWeight = FontWeight.Medium, letterSpacing = (-0.4).sp, textAlign = align,
    )

@Composable
fun ScreenHeader(title: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SerifTitle(title, Modifier.weight(1f), size = 32)
        action?.invoke()
    }
}

@Composable
fun SectionTitle(text: String, badge: String? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = K.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, fontFamily = Inter)
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                badge, color = K.OnAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = Inter,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(K.Accent).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun BigNumber(value: String, size: Int = 64, color: Color = K.Text) =
    Text(value, style = Num, color = color, fontSize = size.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-2).sp, lineHeight = size.sp)

@Composable
fun SerifNumber(value: String, size: Int = 64, color: Color = K.Text) =
    Text(value, color = color, fontSize = size.sp, fontFamily = Serif, fontWeight = FontWeight.Medium, lineHeight = size.sp, letterSpacing = (-1).sp)

// ============================================================ surfaces

@Composable
fun KCard(
    modifier: Modifier = Modifier,
    color: Color = K.Surface,
    onClick: (() -> Unit)? = null,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(color)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun KGroup(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(K.Surface), content = content)

@Composable
fun KDivider() = HorizontalDivider(Modifier.padding(start = 72.dp), thickness = 1.dp, color = K.Stroke)

/** List row: icon + title/subtitle + trailing */
@Composable
fun KRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = { if (onClick != null) Chevron() },
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = K.Text, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, fontFamily = Inter)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = K.Muted, fontSize = 13.sp, lineHeight = 18.sp, fontFamily = Inter, maxLines = 2)
            }
        }
        if (trailing != null) { Spacer(Modifier.width(10.dp)); trailing() }
    }
}

@Composable
fun IconTile(icon: ImageVector, tint: Color, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f)) }
}

/** Phone के असली app icons, एक-दूसरे पर चढ़े हुए */
@Composable
fun AppIconStack(icons: List<ImageBitmap>, fallback: ImageVector, tint: Color, size: Dp = 40.dp) {
    if (icons.isEmpty()) { IconTile(fallback, tint, size); return }
    val shown = icons.take(3)
    Box(Modifier.width(size + (size * 0.55f) * (shown.size - 1)).height(size)) {
        shown.forEachIndexed { i, bmp ->
            Image(
                bmp, null,
                Modifier.offset(x = (size * 0.55f) * i).size(size).clip(CircleShape).border(2.dp, K.Surface, CircleShape),
            )
        }
    }
}

@Composable
fun Chevron() = Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = K.Faint)

@Composable
fun StatusDot(color: Color, size: Dp = 8.dp) = Box(Modifier.size(size).background(color, CircleShape))

@Composable
fun Chip(text: String, color: Color = K.Muted, bg: Color = K.Surface2, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = Inter)
    }
}

/** Card का नीचे वाला status strip: ● Blocking / 🔒 Locked till … */
@Composable
fun StatusStrip(text: String, color: Color, locked: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().background(K.Surface2).padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (locked) {
            Icon(Icons.Rounded.Lock, null, tint = K.Amber, modifier = Modifier.size(15.dp))
        } else {
            Box(Modifier.size(15.dp).background(color.copy(alpha = 0.25f), CircleShape), contentAlignment = Alignment.Center) {
                StatusDot(color, 8.dp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(text, color = if (locked) K.Text else K.Muted, fontSize = 13.5.sp, fontFamily = Inter)
    }
}

// ============================================================== buttons

/** सफ़ेद pill बटन जिसके दाईं ओर हरा गोल arrow — main action */
@Composable
fun PillCta(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(50))
            .background(if (enabled) K.Paper else K.Surface2)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 26.dp, end = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text, color = if (enabled) K.Ink else K.Faint, fontSize = 16.5.sp,
            fontWeight = FontWeight.SemiBold, fontFamily = Inter, modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.size(50.dp).clip(CircleShape).background(
                if (enabled) Brush.linearGradient(listOf(Color(0xFFA6EA7B), Color(0xFF5FB93A)))
                else Brush.linearGradient(listOf(K.Stroke, K.Stroke)),
            ),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = if (enabled) K.OnAccent else K.Faint) }
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = K.Paper, contentColor = K.Ink,
            disabledContainerColor = K.Surface2, disabledContentColor = K.Faint,
        ),
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = Inter) }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, color: Color = K.Text, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = K.Surface2, contentColor = color),
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = Inter) }
}

@Composable
fun <T> Segmented(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(K.Surface2).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(50))
                    .background(if (on) K.Paper else Color.Transparent)
                    .clickable { onSelect(o) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(o), color = if (on) K.Ink else K.Muted, fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontFamily = Inter,
                )
            }
        }
    }
}

@Composable
fun KSwitch(checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    Switch(
        checked = checked, onCheckedChange = onChange, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = K.OnAccent, checkedTrackColor = K.Accent, checkedBorderColor = K.Accent,
            uncheckedThumbColor = K.Muted, uncheckedTrackColor = K.Surface2, uncheckedBorderColor = K.Stroke,
        ),
    )

// ============================================================== progress

@Composable
fun LinearMeter(progress: Float, color: Color = K.Accent, height: Dp = 6.dp) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700), label = "meter")
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(K.Surface2)) {
        Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}

/** मोटा ring — hero के लिए */
@Composable
fun HeroRing(progress: Float, size: Dp, stroke: Dp = 26.dp, color: Color = K.Accent, content: @Composable () -> Unit) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val tl = Offset(w / 2, w / 2)
            val sz = Size(this.size.width - w, this.size.height - w)
            drawArc(Color.White.copy(alpha = 0.07f), -90f, 360f, false, topLeft = tl, size = sz, style = Stroke(w))
            if (p > 0f) drawArc(color, -90f, 360f * p, false, topLeft = tl, size = sz, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, color: Color = K.Text) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(K.Surface).padding(horizontal = 16.dp, vertical = 16.dp)) {
        Text(value, style = Num, color = color, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp)
        Spacer(Modifier.height(2.dp))
        Text(label, color = K.Muted, fontSize = 12.5.sp, fontFamily = Inter, maxLines = 1)
    }
}

@Composable
fun Banner(icon: ImageVector, color: Color, title: String, body: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(color.copy(alpha = 0.09f))
            .border(1.dp, color.copy(alpha = 0.20f), RoundedCornerShape(22.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, color, 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = K.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, fontFamily = Inter)
            Text(body, color = K.Muted, fontSize = 13.sp, lineHeight = 18.sp, fontFamily = Inter)
        }
        if (onClick != null) Chevron()
    }
}

@Composable
fun CenterNote(text: String) =
    Text(text, color = K.Faint, fontSize = 12.sp, textAlign = TextAlign.Center, fontFamily = Inter, modifier = Modifier.fillMaxWidth())

/** Blocked screen और SOS पर दिखने वाले quotes */
val QUOTES = listOf(
    "Career बनाने के बाद social media चला सकते हो — social media में career डुबाने के बाद career नहीं बना सकते।",
    "The feed will still be there after your exam. This chance might not.",
    "SBI PO की कुर्सी scroll करने से नहीं, सवाल लगाने से मिलती है।",
    "Discipline today. Freedom for the rest of your life.",
    "हर बार जब आप रुकते हैं, आप अपने selection के एक कदम और पास होते हैं।",
    "Nobody remembers the reels they watched. Everyone remembers the day they got selected.",
    "आज की मेहनत, कल का appointment letter।",
)
