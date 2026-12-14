package ir.unilink.android.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

val NoirRiseEase = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)
val NoirExitEase = CubicBezierEasing(0.5f, 0f, 0.75f, 0f)

/** Shared spring used for size/position changes so everything moves with consistent weight. */
fun <T> softSpring() = spring<T>(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)

/** Expressive spring for indicators, pills and tactile releases. */
fun <T> bouncySpring() = spring<T>(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium)

/** Snappy spring for press-down feedback. */
fun <T> snappySpring() = spring<T>(dampingRatio = 0.86f, stiffness = 850f)

/** Tactile scale-down while pressed, springing back on release. */
@Composable
fun Modifier.pressScale(source: InteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) snappySpring() else bouncySpring(),
        label = "noirPressScale",
    )
    return graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

/** Smooth staggered entrance animation played once per composition. */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, tween(durationMillis = 480, delayMillis = index * 40, easing = NoirRiseEase))
    }
    return graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f)
        translationY = (1f - p.value) * 20.dp.toPx()
    }
}

/** Native Android haptic vocabulary (tick, confirm, reject, heavy) that works cleanly on API 26+. */
class NoirHaptics(private val view: View) {
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm() {
        val code = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
        view.performHapticFeedback(code)
    }

    fun reject() {
        val code = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        view.performHapticFeedback(code)
    }

    fun heavy() {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

@Composable
fun rememberNoirHaptics(): NoirHaptics {
    val view = LocalView.current
    return remember(view) { NoirHaptics(view) }
}

@Composable
fun rememberTick(): () -> Unit {
    val h = rememberNoirHaptics()
    return remember(h) { { h.tick() } }
}
