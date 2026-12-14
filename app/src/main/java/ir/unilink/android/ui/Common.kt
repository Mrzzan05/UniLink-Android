@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ir.unilink.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

/** Height reserved at the bottom for the floating Noir dock (and optional mini status pill). */
val LocalBarPad = compositionLocalOf { 0.dp }

val NoirCardShape = RoundedCornerShape(22.dp)
val NoirSmallShape = RoundedCornerShape(14.dp)
val NoirPillShape = RoundedCornerShape(50)

// ---------- Lightweight Custom Vector Icons (No material-icons-extended bloat!) ----------

object NoirIcons {
    private fun vec(name: String, path: String): ImageVector = ImageVector.Builder(
        name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()

    val Wifi: ImageVector by lazy {
        vec("Wifi", "M1 9l2 2c4.97-4.97 13.03-4.97 18 0l2-2C16.93 2.93 7.08 2.93 1 9zm8 8l3 3 3-3c-1.65-1.66-4.34-1.66-6 0zm-4-4l2 2c2.76-2.76 7.24-2.76 10 0l2-2C15.14 9.14 8.87 9.14 5 13z")
    }
    val WifiOff: ImageVector by lazy {
        vec("WifiOff", "M22.99 9C19.15 5.16 13.8 3.76 8.84 4.78l2.52 2.52c3.47-.17 6.99 1.05 9.63 3.7l2-2zm-4 4c-1.29-1.29-2.84-2.13-4.49-2.56l3.53 3.53.96-.97zM2 4.27l3.11 3.11C3.29 8.12 1.85 9.33 1 10.18l2 2c1.22-1.22 2.71-2.06 4.3-2.54l2.14 2.14C7.79 12.16 6.26 12.92 5 14.18l2 2c1.56-1.56 3.75-2.14 5.79-1.76l1.79 1.79c-.8-.15-1.64-.04-2.38.32l-.2.1L9 19l3 3 3-3-1.45-1.45L19.73 22 21 20.73 3.27 3 2 4.27z")
    }
    val Power: ImageVector by lazy {
        vec("Power", "M13 3h-2v10h2V3zm4.83 2.17l-1.42 1.42C17.99 7.86 19 9.81 19 12c0 3.87-3.13 7-7 7s-7-3.13-7-7c0-2.19 1.01-4.14 2.58-5.42L6.17 5.17C4.23 6.82 3 9.26 3 12c0 4.97 4.03 9 9 9s9-4.03 9-9c0-2.74-1.23-5.18-3.17-6.83z")
    }
    val Shield: ImageVector by lazy {
        vec("Shield", "M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm0 10.99h7c-.53 4.12-3.28 7.79-7 8.94V12H5V6.3l7-3.11v8.8z")
    }
    val Router: ImageVector by lazy {
        vec("Router", "M20.2 5.9l.8-.8C19.6 3.7 17.8 3 16 3s-3.6.7-5 2.1l.8.8C13 4.8 14.5 4.2 16 4.2s3 .6 4.2 1.7zm-.9.8c-.9-.9-2.1-1.4-3.3-1.4s-2.4.5-3.3 1.4l.8.8c.7-.7 1.6-1 2.5-1s1.8.3 2.5 1l.8-.8zM19 13h-2V9h-2v4H5c-1.1 0-2 .9-2 2v4c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2v-4c0-1.1-.9-2-2-2zM8 18H6v-2h2v2zm3.5 0h-2v-2h2v2zm3.5 0h-2v-2h2v2z")
    }
    val Swap: ImageVector by lazy {
        vec("Swap", "M6.99 11L3 15l3.99 4v-3H14v-2H6.99v-3zM21 9l-3.99-4v3H10v2h7.01v3L21 9z")
    }
    val Copy: ImageVector by lazy {
        vec("Copy", "M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z")
    }
    val Share: ImageVector by lazy {
        vec("Share", "M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92 1.61 0 2.92-1.31 2.92-2.92s-1.31-2.92-2.92-2.92z")
    }
    val Terminal: ImageVector by lazy {
        vec("Terminal", "M20 4H4c-1.11 0-2 .9-2 2v12c0 1.1.89 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 14H4V8h16v10zm-2-1h-6v-2h6v2zM7.5 17l-1.41-1.41L8.67 13l-2.59-2.59L7.5 9l4 4-4 4z")
    }
    val Palette: ImageVector by lazy {
        vec("Palette", "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8zm-5.5 9c-.83 0-1.5-.67-1.5-1.5S5.67 9 6.5 9 8 9.67 8 10.5 7.33 12 6.5 12zm3-4C8.67 8 8 7.33 8 6.5S8.67 5 9.5 5s1.5.67 1.5 1.5S10.33 8 9.5 8zm5 0c-.83 0-1.5-.67-1.5-1.5S13.67 5 14.5 5s1.5.67 1.5 1.5S15.33 8 14.5 8zm3 4c-.83 0-1.5-.67-1.5-1.5S16.67 9 17.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z")
    }
    val ChevronDown: ImageVector by lazy {
        vec("ChevronDown", "M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z")
    }
    val ChevronRight: ImageVector by lazy {
        vec("ChevronRight", "M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z")
    }
    val Eye: ImageVector by lazy {
        vec("Eye", "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z")
    }
    val EyeOff: ImageVector by lazy {
        vec("EyeOff", "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46C3.08 8.3 1.78 10.02 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2zm4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z")
    }
    val Battery: ImageVector by lazy {
        vec("Battery", "M15.67 4H14V2h-4v2H8.33C7.6 4 7 4.6 7 5.33v15.33C7 21.4 7.6 22 8.33 22h7.33c.74 0 1.34-.6 1.34-1.33V5.33C17 4.6 16.4 4 15.67 4z")
    }
    val Globe: ImageVector by lazy {
        vec("Globe", "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-1 17.93c-3.95-.49-7-3.85-7-7.93 0-.62.08-1.21.21-1.79L9 15v1c0 1.1.9 2 2 2v1.93zm6.9-2.54c-.26-.81-1-1.39-1.9-1.39h-1v-3c0-.55-.45-1-1-1H8v-2h2c.55 0 1-.45 1-1V7h2c1.1 0 2-.9 2-2v-.41c2.93 1.19 5 4.06 5 7.41 0 2.08-.8 3.97-2.1 5.39z")
    }
    val Trash: ImageVector by lazy {
        vec("Trash", "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z")
    }
    val Key: ImageVector by lazy {
        vec("Key", "M12.65 10C11.83 7.67 9.61 6 7 6c-3.31 0-6 2.69-6 6s2.69 6 6 6c2.61 0 4.83-1.67 5.65-4H17v4h4v-4h2v-4H12.65zM7 14c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z")
    }
    val ArrowForward: ImageVector by lazy {
        vec("ArrowForward", "M12 4l-1.41 1.41L16.17 11H4v2h12.17l-5.58 5.59L12 20l8-8z")
    }
}

// ---------- Backdrop & Ambient Top Glow ----------

/**
 * Pure Noir canvas with an optional restrained radial glow along the top edge that responds live
 * to the connection state (off when idle, subtle when connecting, luminous when connected).
 */
@Composable
fun NoirBackdrop(
    glowColor: Color,
    glowStrength: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val c = Noir.colors
    val prefs = Noir.prefs
    val targetAlpha = if (prefs.ambientGlow) glowStrength.coerceIn(0f, 1f) else 0f
    val level by animateFloatAsState(targetAlpha, tween(650), label = "noirGlowLvl")
    val tint by animateColorAsState(glowColor, tween(550), label = "noirGlowCol")

    Box(
        modifier
            .fillMaxSize()
            .background(c.ground)
            .drawBehind {
                if (level > 0.005f) {
                    val peak = if (c.dark) 0.24f else 0.14f
                    val r = size.width * 0.95f
                    val center = Offset(size.width * 0.5f, -size.width * 0.15f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to tint.copy(alpha = peak * level),
                            0.55f to tint.copy(alpha = peak * 0.35f * level),
                            1f to Color.Transparent,
                            center = center,
                            radius = r,
                        ),
                        radius = r,
                        center = center,
                    )
                }
            },
    ) {
        content()
    }
}

// ---------- Core Noir Surfaces & Typography ----------

@Composable
fun ScreenHeader(title: String, eyebrow: String? = null, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val c = Noir.colors
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (eyebrow != null) {
                Text(NoirType.caps(eyebrow), style = NoirType.eyebrow(), color = c.text3)
            }
            Text(title, style = NoirType.title(25.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), content = trailing)
        }
    }
}

@Composable
fun SectionEyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        NoirType.caps(text),
        style = NoirType.eyebrow(),
        color = Noir.colors.text3,
        modifier = modifier.padding(start = 6.dp, top = 8.dp, bottom = 4.dp),
    )
}

@Composable
fun NoirCard(
    modifier: Modifier = Modifier,
    shape: Shape = NoirCardShape,
    containerColor: Color = Noir.colors.raised,
    borderColor: Color = Noir.colors.line,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val base = modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.pressScale(src, 0.98f) else Modifier)
        .clip(shape)
        .background(containerColor)
        .border(1.dp, borderColor, shape)
        .then(
            if (onClick != null) {
                Modifier.clickable(interactionSource = src, indication = null, role = Role.Button, onClick = onClick)
            } else Modifier
        )
        .animateContentSize(softSpring())

    Column(base.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CompositionLocalProvider(LocalContentColor provides Noir.colors.text) {
            content()
        }
    }
}

/** Backwards-friendly alias so all panels share the crisp Noir card surface. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    borderColor: Color = Noir.colors.line,
    content: @Composable ColumnScope.() -> Unit,
) {
    NoirCard(modifier = modifier, borderColor = borderColor, content = content)
}

/** Unified grouped card with crisp 1dp hairline dividers between rows. */
@Composable
fun NoirStack(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Noir.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(NoirCardShape)
            .background(c.raised)
            .border(1.dp, c.line, NoirCardShape)
            .animateContentSize(softSpring()),
    ) {
        CompositionLocalProvider(LocalContentColor provides c.text) {
            content()
        }
    }
}

@Composable
fun NoirDivider(insetStart: Dp = 18.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = insetStart, end = 18.dp),
        thickness = 1.dp,
        color = Noir.colors.line,
    )
}

@Composable
fun InfoRow(label: String, value: String, mono: Boolean = false, valueColor: Color = Noir.colors.text) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Noir.colors.text2, style = NoirType.body(13.sp))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            color = valueColor,
            style = if (mono) NoirType.mono(13.sp) else NoirType.label(13.sp, FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun Tag(text: String, color: Color, leadingDot: Boolean = false) {
    val c = Noir.colors
    val bg = lerp(c.raised2, color, if (c.dark) 0.18f else 0.14f)
    Row(
        Modifier
            .clip(NoirPillShape)
            .background(bg)
            .border(1.dp, color.copy(alpha = 0.28f), NoirPillShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (leadingDot) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        }
        Text(text, color = color, style = NoirType.caption(11.sp, FontWeight.SemiBold), maxLines = 1)
    }
}

/** Pulsing live status indicator dot. */
@Composable
fun NoirLiveDot(color: Color, pulsing: Boolean, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "liveDot")
    val pulse by t.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dotAlpha",
    )
    val a = if (pulsing) pulse else 1f
    Box(modifier.size(size * 2f), contentAlignment = Alignment.Center) {
        if (pulsing) {
            Box(Modifier.size(size * 1.9f).clip(CircleShape).background(color.copy(alpha = 0.22f * a)))
        }
        Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = a)))
    }
}

// ---------- Bespoke Noir Switch ----------

@Composable
fun NoirSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val trackColor by animateColorAsState(if (checked) c.accent else c.raised3, tween(220), label = "swTrack")
    val borderColor by animateColorAsState(if (checked) c.accent else c.line2, tween(220), label = "swBorder")
    val thumbColor by animateColorAsState(if (checked) c.onAccent else c.text2, tween(220), label = "swThumb")
    val offsetX by animateDpAsState(if (checked) 20.dp else 0.dp, bouncySpring(), label = "swOffset")
    val src = remember { MutableInteractionSource() }

    Box(
        modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(NoirPillShape)
            .background(trackColor)
            .border(1.dp, borderColor, NoirPillShape)
            .clickable(interactionSource = src, indication = null, role = Role.Switch) {
                h.tick()
                onCheckedChange(!checked)
            }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = offsetX)
                .size(22.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

// ---------- Tactile Noir Buttons ----------

@Composable
fun NoirPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
    height: Dp = 48.dp,
    icon: ImageVector? = null,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val src = remember { MutableInteractionSource() }
    val bg = when {
        !enabled -> c.raised3
        accent -> c.accent
        else -> c.chalk
    }
    val fg = when {
        !enabled -> c.text3
        accent -> c.onAccent
        else -> c.onChalk
    }
    Row(
        modifier
            .height(height)
            .pressScale(src, 0.96f)
            .clip(NoirPillShape)
            .background(bg)
            .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button) {
                h.tick()
                onClick()
            }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = NoirType.label(14.sp, FontWeight.Bold), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun NoirSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    height: Dp = 46.dp,
    icon: ImageVector? = null,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val src = remember { MutableInteractionSource() }
    val border = if (danger) c.bad.copy(alpha = 0.45f) else c.line2
    val fg = when {
        !enabled -> c.text3
        danger -> c.bad
        else -> c.text
    }
    Row(
        modifier
            .height(height)
            .pressScale(src, 0.96f)
            .clip(NoirPillShape)
            .background(if (danger) c.bad.copy(alpha = 0.08f) else c.raised2)
            .border(1.dp, border, NoirPillShape)
            .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button) {
                h.tick()
                onClick()
            }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = NoirType.label(13.sp, FontWeight.SemiBold), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun NoirTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: String? = null,
) {
    val c = Noir.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = NoirType.caption(12.sp)) },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { { Text(it, style = NoirType.caption(11.sp), color = c.text3) } },
        shape = NoirSmallShape,
        modifier = modifier.fillMaxWidth(),
        textStyle = NoirType.body(14.sp).copy(color = c.text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.line2,
            focusedContainerColor = c.raised2,
            unfocusedContainerColor = c.raised2,
            focusedLabelColor = c.accent,
            unfocusedLabelColor = c.text2,
            cursorColor = c.accent,
        ),
    )
}

@Composable
fun NoirBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Noir.colors
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = c.sheet,
        contentColor = c.text,
        scrimColor = c.scrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(NoirPillShape)
                    .background(c.line2),
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

// ---------- Rolling Odometer & Mechanical Split-Flap Status Board ----------

/** Smooth vertical rolling monospace digits for live uptime & numeric readouts. */
@Composable
fun NoirOdometer(
    text: String,
    style: TextStyle = NoirType.mono(15.sp, FontWeight.SemiBold),
    color: Color = Noir.colors.text,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            text.forEachIndexed { idx, ch ->
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (slideInVertically(tween(220)) { -it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(120)))
                    },
                    label = "odo_$idx",
                ) { digit ->
                    Text(digit.toString(), style = style, color = color)
                }
            }
        }
    }
}

private const val FLAP_ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

/**
 * Editorial Split-Flap board for Latin status codes (e.g. "UUWN ONLINE", "CONNECTING", "OFFLINE").
 * Uses crisp mechanical bevel cells in JetBrains/Archivo Expanded without clipping on any screen.
 */
@Composable
fun NoirSplitFlap(
    code: String,
    tone: Color,
    modifier: Modifier = Modifier,
) {
    val c = Noir.colors
    val density = LocalDensity.current
    val normalized = remember(code) { code.uppercase(Locale.US).trim().take(12) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val gap = 4.dp
            val cells = normalized.length.coerceIn(6, 12)
            val padded = normalized.padEnd(cells, ' ')
            val maxCellW = 34.dp
            val cellW = ((maxWidth - gap * (cells - 1)) / cells).coerceAtMost(maxCellW)
            val cellH = (cellW * 1.38f).coerceIn(36.dp, 48.dp)
            val fontSp = with(density) { (cellW.toPx() * 0.58f).toSp() }

            var settled by remember { mutableStateOf(padded) }
            var tick by remember { mutableIntStateOf(-1) }
            var salt by remember { mutableIntStateOf(0) }

            LaunchedEffect(padded) {
                if (padded == settled) return@LaunchedEffect
                settled = padded
                salt = Random.nextInt(FLAP_ALPHA.length)
                val frames = 10 + cells
                for (f in 0..frames) {
                    tick = f
                    delay(34L)
                }
                tick = -1
            }

            Row(
                Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                for (i in 0 until cells) {
                    val targetChar = padded[i]
                    val shownChar = if (tick in 0 until (3 + i)) {
                        if (targetChar == ' ') ' ' else FLAP_ALPHA[(tick * 7 + i * 11 + salt) % FLAP_ALPHA.length]
                    } else targetChar
                    FlapTile(
                        ch = shownChar,
                        tone = tone,
                        width = cellW,
                        height = cellH,
                        style = NoirType.wide(fontSp),
                        surfaceTop = c.raised2,
                        surfaceBottom = c.raised,
                        lineColor = c.line,
                    )
                }
            }
        }
    }
}

@Composable
private fun FlapTile(
    ch: Char,
    tone: Color,
    width: Dp,
    height: Dp,
    style: TextStyle,
    surfaceTop: Color,
    surfaceBottom: Color,
    lineColor: Color,
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(Brush.verticalGradient(0f to surfaceTop, 0.5f to surfaceTop, 0.501f to surfaceBottom, 1f to surfaceBottom))
            .border(1.dp, lineColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (ch == ' ') "" else ch.toString(),
            style = style,
            color = tone,
            maxLines = 1,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.Black.copy(alpha = 0.45f)),
        )
    }
}

// ---------- Segmented Choice Row ----------

/** Full-width Noir segmented choice bar (for language, grounds, connect style). */
@Composable
fun ChoiceRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(NoirSmallShape)
            .background(c.raised2)
            .border(1.dp, c.line, NoirSmallShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (code, label) ->
            val on = code == selected
            val src = remember { MutableInteractionSource() }
            val bg by animateColorAsState(if (on) c.chalk else Color.Transparent, tween(200), label = "chBg")
            val fg by animateColorAsState(if (on) c.onChalk else c.text2, tween(200), label = "chFg")
            val innerShape = RoundedCornerShape(11.dp)
            Box(
                Modifier
                    .weight(1f)
                    .height(38.dp)
                    .pressScale(src, 0.96f)
                    .clip(innerShape)
                    .background(bg)
                    .clickable(interactionSource = src, indication = null) {
                        if (!on) {
                            h.tick()
                            onSelect(code)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = fg,
                    style = NoirType.caption(12.sp, if (on) FontWeight.Bold else FontWeight.Medium),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

// ---------- Thread-Safe Time & Lifecycle Utilities ----------

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

fun formatTime(ts: Long): String =
    if (ts <= 0L) "—" else Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(timeFormatter)

/** Increments every time the activity returns to the foreground; use it to re-read permissions. */
@Composable
fun rememberResumeTick(): Int {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(ctx) {
        val owner = ctx as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    return tick
}
