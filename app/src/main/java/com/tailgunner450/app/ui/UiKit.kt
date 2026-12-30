package com.tailgunner450.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tailgunner450.app.DashTheme
import com.tailgunner450.app.DashThemes
import com.tailgunner450.app.HorizonStyle
import com.tailgunner450.app.SkyPattern

// ---------------------------------------------------------------- palette

/**
 * Theme-derived phone palette. Every palette gets its own tinted glass, border, ink, date ink,
 * two light pools, horizon pair and sky texture, so switching themes changes the whole app and
 * not just the button colour. Contrast floors are guarded by ThemesTest.
 */
@Immutable
data class UiPalette(
    val backdropTop: Color,
    val backdropMid: Color,
    val backdropBottom: Color,
    val glass: Color,
    val panel: Color,
    val panelStrong: Color,
    val surfaceElevated: Color,
    val line: Color,
    val inkText: Color,
    val muted: Color,
    val accent: Color,
    val accent2: Color,
    val subInk: Color,
    val onAccent: Color,
    val glow: Color,
    val glow2: Color?,
    val horizon: Color,
    val horizon2: Color?,
    val scrim: Color,
    val keyX: Float,
    val keyY: Float,
    val keyR: Float,
    val poolX: Float,
    val poolY: Float,
    val poolR: Float,
    val pattern: SkyPattern,
    val horizonStyle: HorizonStyle
) {
    companion object {
        fun from(theme: DashTheme): UiPalette {
            val ink = theme.ink
            return UiPalette(
                backdropTop = Color(theme.bgTop),
                backdropMid = Color(theme.bgMid ?: theme.bgBottom),
                backdropBottom = Color(theme.bgBottom),
                glass = Color(theme.glass),
                panel = Color(theme.panel),
                panelStrong = Color(theme.panelStrong),
                surfaceElevated = Color(mixArgb(theme.bgTop, ink, 0.075f)),
                line = Color(withAlphaArgb(theme.hairline ?: 0x33FFFFFF, 0x46)),
                inkText = Color(ink),
                muted = Color(theme.muted),
                accent = Color(theme.accent),
                accent2 = Color(theme.accent2),
                subInk = Color(theme.subInk ?: theme.accent2),
                onAccent = Color(theme.bgBottom),
                glow = Color(theme.glow),
                glow2 = theme.glow2?.let { Color(it) },
                horizon = Color(theme.horizon ?: theme.accent),
                horizon2 = theme.horizon2?.let { Color(it) },
                scrim = Color(theme.scrim),
                keyX = theme.keyX,
                keyY = theme.keyY,
                keyR = theme.keyR,
                poolX = theme.poolX,
                poolY = theme.poolY,
                poolR = theme.poolR,
                pattern = theme.pattern,
                horizonStyle = theme.horizonStyle
            )
        }
    }
}

internal fun withAlphaArgb(color: Int, alpha: Int): Int = ((alpha and 0xFF) shl 24) or (color and 0xFFFFFF)

internal fun mixArgb(a: Int, b: Int, t: Float): Int {
    fun mix(shift: Int): Int {
        val av = (a shr shift) and 0xFF
        val bv = (b shr shift) and 0xFF
        return (av + (bv - av) * t + 0.5f).toInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
}

val LocalUiPalette = staticCompositionLocalOf { UiPalette.from(DashThemes.all.first()) }

// Semantic colours. These are composable getters backed by the active theme, so existing call
// sites keep working while every surface follows the palette the rider picked.
val Ink: Color
    @Composable @ReadOnlyComposable get() = LocalUiPalette.current.backdropBottom
val Surface1: Color
    @Composable @ReadOnlyComposable get() = LocalUiPalette.current.glass
val Surface2: Color
    @Composable @ReadOnlyComposable get() = LocalUiPalette.current.surfaceElevated
val Hairline: Color
    @Composable @ReadOnlyComposable get() = LocalUiPalette.current.line
val InkText: Color
    @Composable @ReadOnlyComposable get() = LocalUiPalette.current.inkText
val Muted: Color
    @Composable @ReadOnlyComposable get() = LocalUiPalette.current.muted

// Status colours keep their meaning on every dark palette.
val Good = Color(0xFF9BD77C)
val Bad = Color(0xFFFF6B5E)
val Sky = Color(0xFF6FB6FF)

/**
 * One phone-app type system for every theme: Roboto Sans in a restrained weight ladder with
 * tuned tracking. Theme palettes change colour and artwork only; they never swap the app's
 * font family, so spacing, wrapping and card rhythm stay identical across all 16 themes.
 * (The per-theme [ThemeFace] still drives the dash renderer's clock on the Tripper stream.)
 */
internal val PhoneTypography: Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black,
        fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.7).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black,
        fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.45).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 23.sp, letterSpacing = (-0.15).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.05).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.05.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp, lineHeight = 19.sp, letterSpacing = 0.08.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 1.2.sp
    )
)

/** Builds the Material scheme and composition-local palette from the rider's dash theme. */
@Composable
fun TailGunnerTheme(theme: DashTheme, content: @Composable () -> Unit) {
    val palette = remember(theme) { UiPalette.from(theme) }
    CompositionLocalProvider(LocalUiPalette provides palette) {
        ProvideReduceMotion {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = palette.accent,
                    onPrimary = palette.onAccent,
                    secondary = palette.accent2,
                    onSecondary = palette.onAccent,
                    background = palette.backdropBottom,
                    onBackground = palette.inkText,
                    surface = palette.panel,
                    onSurface = palette.inkText,
                    surfaceVariant = palette.surfaceElevated,
                    onSurfaceVariant = palette.muted,
                    outline = palette.line,
                    error = Bad,
                    onError = Color.White
                ),
                typography = PhoneTypography,
                content = content
            )
        }
    }
}

// ---------------------------------------------------------------- building blocks

@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = Muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun CardBox(
    modifier: Modifier = Modifier,
    padding: Int = 18,
    content: @Composable ColumnScope.() -> Unit
) {
    val pal = LocalUiPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.055f), pal.glass, pal.panel)))
            .border(1.dp, pal.line, shape)
            // 1 px inner top highlight: the third material layer without an extra composable.
            .drawWithCache {
                val h = 1.dp.toPx()
                val highlight = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.18f),
                        Color.White.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    startX = size.width * 0.06f,
                    endX = size.width * 0.94f
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(
                        brush = highlight,
                        topLeft = Offset(size.width * 0.06f, 0.8f),
                        size = Size(size.width * 0.88f, h)
                    )
                }
            }
            .padding(padding.dp),
        content = content
    )
}

/** Segmented progress ring + ratio for readiness gates (Shizuku, notifications, battery). */
@Composable
fun ReadinessMeter(ready: Int, total: Int, modifier: Modifier = Modifier) {
    val safeTotal = total.coerceAtLeast(1)
    val lit = ready.coerceIn(0, safeTotal)
    val done = lit >= safeTotal
    val tint = if (done) Good else MaterialTheme.colorScheme.primary
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(16.dp)) {
            val stroke = 2.dp.toPx()
            val r = (size.minDimension - stroke) / 2f
            val arcSize = Size(r * 2f, r * 2f)
            val topLeft = Offset(center.x - r, center.y - r)
            val step = 360f / safeTotal
            val gap = if (safeTotal >= 3) 24f else 14f
            val sweep = (step - gap).coerceAtLeast(2f)
            for (i in 0 until safeTotal) {
                drawArc(
                    color = if (i < lit) tint else Color.White.copy(alpha = 0.16f),
                    startAngle = -90f + i * step + gap / 2f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
            if (done) drawCircle(tint, radius = 2.dp.toPx(), center = center)
        }
        Spacer(Modifier.width(6.dp))
        Text(
            if (done) "$safeTotal/$safeTotal READY" else "$lit OF $safeTotal",
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Press feedback shared by tappable cards and buttons; snaps to rest when motion is reduced. */
@Composable
private fun rememberPressScale(
    interaction: MutableInteractionSource,
    scale: Float,
    label: String,
    enabled: Boolean = true
): State<Float> {
    val pressed by interaction.collectIsPressedAsState()
    val reduce = LocalReduceMotion.current
    return animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) scale else 1f,
        animationSpec = tween(if (reduce) 0 else GdMotion.PRESS_MS),
        label = label
    )
}

/** Small rounded line-icon action used beside a primary button in place of a second text button. */
@Composable
fun SquareIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val pal = LocalUiPalette.current
    val view = LocalView.current
    val shape = RoundedCornerShape(18.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(interaction, 0.94f, label = "squarePress")
    Box(
        modifier = modifier
            .scale(pressScale)
            .size(54.dp)
            .clip(shape)
            .background(pal.surfaceElevated.copy(alpha = 0.62f))
            .border(1.dp, pal.line, shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun SectionHead(title: String, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = InkText)
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun Pill(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.28f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, softWrap = false)
    }
}

@Composable
fun StatusPill(ok: Boolean, okText: String = "Ready", offText: String = "Needed") {
    Pill(
        text = if (ok) okText else offText,
        color = if (ok) Good else MaterialTheme.colorScheme.primary
    )
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, hint: String = "") {
    val pal = LocalUiPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(pal.surfaceElevated.copy(alpha = 0.82f))
            .border(1.dp, pal.line, shape)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Muted)
        Spacer(Modifier.height(5.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = InkText, maxLines = 1)
        if (hint.isNotBlank()) {
            Spacer(Modifier.height(1.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1)
        }
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val pal = LocalUiPalette.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (enabled) InkText else Muted)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Spacer(Modifier.width(14.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = Muted,
                uncheckedTrackColor = pal.surfaceElevated,
                uncheckedBorderColor = pal.line,
                disabledCheckedThumbColor = Muted,
                disabledUncheckedThumbColor = Muted.copy(alpha = 0.4f)
            )
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val pal = LocalUiPalette.current
    val shape = RoundedCornerShape(18.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(interaction, 0.975f, label = "primaryPress", enabled = enabled)
    val view = LocalView.current
    Button(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        },
        modifier = modifier
            .scale(pressScale)
            .height(54.dp)
            .shadow(7.dp, shape, clip = false, ambientColor = accent.copy(alpha = 0.55f), spotColor = accent.copy(alpha = 0.65f)),
        enabled = enabled,
        shape = shape,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.16f else 0.04f)),
        interactionSource = interaction,
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            contentColor = pal.onAccent,
            disabledContainerColor = pal.surfaceElevated,
            disabledContentColor = Muted
        )
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = InkText,
    enabled: Boolean = true
) {
    val pal = LocalUiPalette.current
    val shape = RoundedCornerShape(16.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(interaction, 0.975f, label = "ghostPress", enabled = enabled)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .scale(pressScale)
            .height(52.dp),
        shape = shape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        border = BorderStroke(1.dp, if (enabled) pal.line else pal.line.copy(alpha = 0.45f)),
        interactionSource = interaction,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = pal.surfaceElevated.copy(alpha = 0.62f),
            contentColor = contentColor,
            disabledContainerColor = pal.surfaceElevated.copy(alpha = 0.30f),
            disabledContentColor = Muted.copy(alpha = 0.55f)
        )
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

@Composable
fun SettingField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val pal = LocalUiPalette.current
    Column {
        Label(label)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(placeholder, color = Muted, style = MaterialTheme.typography.bodyMedium) },
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = pal.line,
                focusedContainerColor = pal.surfaceElevated,
                unfocusedContainerColor = pal.surfaceElevated,
                focusedTextColor = InkText,
                unfocusedTextColor = InkText,
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
fun InfoRow(icon: @Composable () -> Unit, title: String, detail: String, trailing: (@Composable () -> Unit)? = null) {
    val pal = LocalUiPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(pal.surfaceElevated)
                .border(1.dp, pal.line, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) { icon() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = InkText)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun Dot(color: Color, size: Int = 7) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun DividerLine() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = Hairline)
}

@Composable
fun Bullet(text: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(Muted)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val pal = LocalUiPalette.current
    val shape = RoundedCornerShape(14.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(interaction, 0.96f, label = "chipPress", enabled = enabled)
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val stateMs = if (reduce) 0 else GdMotion.STATE_MS
    val primary = MaterialTheme.colorScheme.primary
    val selectedAccent = primary.copy(alpha = if (enabled) 1f else 0.5f)
    val bg by animateColorAsState(
        when {
            selected -> selectedAccent
            enabled -> pal.surfaceElevated.copy(alpha = 0.72f)
            else -> pal.surfaceElevated.copy(alpha = 0.4f)
        },
        animationSpec = tween(stateMs), label = "chipBg"
    )
    val border by animateColorAsState(
        if (selected) selectedAccent else pal.line,
        animationSpec = tween(stateMs), label = "chipBorder"
    )
    val fg by animateColorAsState(
        when {
            selected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = if (enabled) 1f else 0.6f)
            enabled -> pal.muted
            else -> pal.muted.copy(alpha = 0.55f)
        },
        animationSpec = tween(stateMs), label = "chipFg"
    )
    Box(
        modifier = modifier
            .scale(pressScale)
            .heightIn(min = 42.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                role = Role.Button
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun KeyValueRow(key: String, value: String, valueColor: Color = InkText) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(key, style = MaterialTheme.typography.bodyMedium, color = Muted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, maxLines = 1)
    }
}

/** Small accent capsule used as a theme-coloured rule above headings and cards. */
@Composable
fun AccentRule(width: Int = 26, toAccent2: Boolean = true, palette: UiPalette? = null) {
    val pal = palette ?: LocalUiPalette.current
    Box(
        Modifier
            .width(width.dp)
            .height(3.dp)
            .clip(CircleShape)
            .background(
                if (toAccent2) Brush.horizontalGradient(listOf(pal.accent, pal.accent2))
                else SolidColor(pal.accent)
            )
    )
}

/** Soft radial glow as a Compose Brush, shared by the backdrop and theme artwork. */
internal fun glowBrush(color: Color, center: Offset, radius: Float, alpha: Float = 1f): Brush =
    Brush.radialGradient(
        colors = listOf(color.copy(alpha = alpha), Color.Transparent),
        center = center,
        radius = radius.coerceAtLeast(1f)
    )
