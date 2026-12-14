package ir.unilink.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.Phase
import ir.unilink.android.R
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PillHeight = 62.dp
private val ShrinkEase = CubicBezierEasing(0.45f, 0f, 0.25f, 1f)

/**
 * Primary Noir connection control supporting 3 user-selectable styles (Morphing Pill, Orbital Ring,
 * and Slide-to-Connect). One unified action handles Connect, Cancel, and Pause & Sign Out cleanly.
 */
@Composable
fun NoirConnectControl(
    phase: Phase,
    style: ConnectStyle,
    onConnect: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = phase == Phase.Connected || phase == Phase.Connecting || phase == Phase.WaitingRetry
    val onToggle = { if (active) onPause() else onConnect() }
    when (style) {
        ConnectStyle.Pill -> MorphingPillConnect(phase, onToggle, modifier)
        ConnectStyle.Ring -> OrbitalRingConnect(phase, onToggle, modifier)
        ConnectStyle.Slide -> SlideToConnect(phase, onToggle, modifier)
    }
}

@Composable
private fun NoirSpinner(color: Color, size: Dp = 24.dp, stroke: Dp = 2.6.dp) {
    val t = rememberInfiniteTransition(label = "noirSpin")
    val angle by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(880, easing = LinearEasing)),
        label = "spinAngle",
    )
    Canvas(Modifier.size(size)) {
        val w = stroke.toPx()
        val box = Size(this.size.width - w, this.size.height - w)
        val topLeft = Offset(w / 2f, w / 2f)
        drawArc(color.copy(alpha = 0.2f), 0f, 360f, false, topLeft, box, style = Stroke(w))
        drawArc(color, angle - 90f, 105f, false, topLeft, box, style = Stroke(w, cap = StrokeCap.Round))
    }
}

/**
 * Signature Noir Morphing Pill:
 * - Disconnected -> Full-width high-contrast Chalk pill ("Connect")
 * - Connecting   -> Morphs smoothly into a 62dp spinner circle (tap to cancel)
 * - Connected    -> Expands into a luminous Accent pill ("Pause & sign out")
 */
@Composable
private fun MorphingPillConnect(
    phase: Phase,
    onToggle: () -> Unit,
    modifier: Modifier,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val connected = phase == Phase.Connected
    val busy = phase == Phase.Connecting
    val retrying = phase == Phase.WaitingRetry
    val src = remember { MutableInteractionSource() }

    BoxWithConstraints(modifier.fillMaxWidth().height(PillHeight), contentAlignment = Alignment.Center) {
        val full = maxWidth
        val width by animateDpAsState(
            targetValue = if (busy) PillHeight else full,
            animationSpec = if (busy) {
                tween(380, easing = ShrinkEase)
            } else {
                spring(dampingRatio = 0.68f, stiffness = 320f, visibilityThreshold = Dp.VisibilityThreshold)
            },
            label = "pillWidth",
        )
        val bg by animateColorAsState(
            targetValue = when {
                connected -> c.accent
                retrying -> c.warn
                else -> c.chalk
            },
            animationSpec = tween(380),
            label = "pillBg",
        )
        val fg by animateColorAsState(
            targetValue = when {
                connected -> c.onAccent
                retrying -> Color(0xFF0A0A0A)
                else -> c.onChalk
            },
            animationSpec = tween(380),
            label = "pillFg",
        )
        val labelAlpha by animateFloatAsState(if (busy) 0f else 1f, tween(if (busy) 120 else 280), label = "pillLblA")
        val spinAlpha by animateFloatAsState(if (busy) 1f else 0f, tween(220), label = "pillSpinA")

        val label = when {
            connected -> stringResource(R.string.conn_pause)
            retrying -> stringResource(R.string.conn_pause)
            else -> stringResource(R.string.conn_connect)
        }

        Box(
            Modifier
                .width(width)
                .height(PillHeight)
                .pressScale(src, 0.96f)
                .clip(NoirPillShape)
                .background(bg)
                .clickable(interactionSource = src, indication = null, role = Role.Button) {
                    if (connected || busy || retrying) h.tick() else h.confirm()
                    onToggle()
                },
            contentAlignment = Alignment.Center,
        ) {
            if (spinAlpha > 0.02f) {
                Box(Modifier.graphicsLayer { alpha = spinAlpha }) {
                    NoirSpinner(color = fg, size = 24.dp, stroke = 2.6.dp)
                }
            }
            if (labelAlpha > 0.02f) {
                Row(
                    Modifier.graphicsLayer { alpha = labelAlpha }.padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (connected || retrying) NoirIcons.Power else NoirIcons.Wifi,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = label,
                        style = NoirType.label(15.sp, FontWeight.Bold),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Architectural Orbital Power Ring:
 * Precision concentric ring with ambient breathing halo when connected and sweeping arc while signing in.
 */
@Composable
private fun OrbitalRingConnect(
    phase: Phase,
    onToggle: () -> Unit,
    modifier: Modifier,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val connected = phase == Phase.Connected
    val busy = phase == Phase.Connecting || phase == Phase.WaitingRetry
    val src = remember { MutableInteractionSource() }

    val t = rememberInfiniteTransition(label = "ring")
    val sweep by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1250, easing = LinearEasing)), label = "ringSweep")
    val breath by t.animateFloat(0.6f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "ringBreath")

    val ringColor by animateColorAsState(
        when {
            connected -> c.accent
            phase == Phase.WaitingRetry -> c.warn
            busy -> c.info
            else -> c.line2
        },
        tween(380),
        label = "ringCol",
    )
    val coreBg by animateColorAsState(
        if (connected) c.accent else c.raised2,
        tween(380),
        label = "coreBg",
    )
    val coreFg by animateColorAsState(
        if (connected) c.onAccent else c.chalk,
        tween(380),
        label = "coreFg",
    )

    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(152.dp)
                .drawBehind {
                    if (connected) {
                        val r = size.minDimension * 0.62f
                        drawCircle(
                            Brush.radialGradient(
                                0f to ringColor.copy(alpha = 0.28f * breath),
                                1f to Color.Transparent,
                                center = center,
                                radius = r,
                            ),
                            radius = r,
                        )
                    }
                    val pad = 8.dp.toPx()
                    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val tl = Offset(pad, pad)
                    drawArc(c.line, 0f, 360f, false, tl, arcSize, style = Stroke(1.5.dp.toPx()))
                    if (busy) {
                        drawArc(
                            ringColor, sweep - 90f, 95f, false, tl, arcSize,
                            style = Stroke(2.8.dp.toPx(), cap = StrokeCap.Round),
                        )
                    } else if (connected) {
                        drawArc(
                            ringColor.copy(alpha = 0.85f), 0f, 360f, false, tl, arcSize,
                            style = Stroke(2.2.dp.toPx()),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(114.dp)
                    .pressScale(src, 0.93f)
                    .clip(CircleShape)
                    .background(coreBg)
                    .border(1.dp, if (connected) c.accent else c.line2, CircleShape)
                    .clickable(interactionSource = src, indication = null, role = Role.Button) {
                        if (connected || busy) h.tick() else h.confirm()
                        onToggle()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (connected || busy) NoirIcons.Power else NoirIcons.Wifi,
                    contentDescription = null,
                    tint = coreFg,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Text(
            text = when {
                connected -> stringResource(R.string.noir_tap_pause)
                busy -> stringResource(R.string.noir_tap_cancel)
                else -> stringResource(R.string.tap_to_connect)
            },
            style = NoirType.caption(12.sp),
            color = c.text2,
        )
    }
}

/**
 * Tactile Slide-to-Connect rail (full RTL support for Persian).
 * When connected/connecting, displays a clean tap-to-disconnect pill so pausing is effortless.
 */
@Composable
private fun SlideToConnect(
    phase: Phase,
    onToggle: () -> Unit,
    modifier: Modifier,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val connected = phase == Phase.Connected
    val busy = phase == Phase.Connecting || phase == Phase.WaitingRetry

    if (connected || busy) {
        MorphingPillConnect(phase, onToggle, modifier)
        return
    }

    val inset = 6.dp
    val knobSize = 50.dp
    val density = LocalDensity.current
    var dragPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(PillHeight)
            .clip(NoirPillShape)
            .background(c.raised2)
            .border(1.dp, c.line2, NoirPillShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxSlidePx = with(density) { (maxWidth - knobSize - inset * 2).toPx().coerceAtLeast(1f) }
        val progress = (dragPx / maxSlidePx).coerceIn(0f, 1f)

        // Subtle fill trail behind knob
        Box(
            Modifier
                .fillMaxWidth(0.18f + 0.82f * progress)
                .height(PillHeight)
                .clip(NoirPillShape)
                .background(c.accent.copy(alpha = 0.16f * progress)),
        )

        // Centered prompt that fades as user drags
        Text(
            text = stringResource(R.string.noir_slide_connect),
            style = NoirType.label(14.sp, FontWeight.SemiBold),
            color = c.text2.copy(alpha = (1f - progress * 1.4f).coerceIn(0f, 1f)),
            modifier = Modifier.align(Alignment.Center),
        )

        val dragState = rememberDraggableState { delta ->
            val signed = if (rtl) -delta else delta
            dragPx = (dragPx + signed).coerceIn(0f, maxSlidePx)
        }

        Box(
            Modifier
                .padding(horizontal = inset)
                .offset { IntOffset((if (rtl) -dragPx else dragPx).roundToInt(), 0) }
                .size(knobSize)
                .clip(CircleShape)
                .background(c.chalk)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = {
                        if (dragPx / maxSlidePx >= 0.74f) {
                            h.confirm()
                            dragPx = 0f
                            onToggle()
                        } else {
                            scope.launch {
                                animate(dragPx, 0f, animationSpec = bouncySpring()) { v, _ -> dragPx = v }
                            }
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NoirIcons.ArrowForward,
                contentDescription = null,
                tint = c.onChalk,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { scaleX = if (rtl) -1f else 1f },
            )
        }
    }
}
