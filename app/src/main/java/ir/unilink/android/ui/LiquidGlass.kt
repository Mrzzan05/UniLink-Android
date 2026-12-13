package ir.unilink.android.ui

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/**
 * Liquid glass (blur + refraction of whatever is behind) built on the Kyant0 "Backdrop" library.
 * Needs Android 13 (API 33) for the lens effect; older phones keep the frosted look from [GlassSurface].
 * Everything that touches the library lives in this file so it can be swapped or removed in one place.
 */
val LocalBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun liquidGlassAvailable(): Boolean = Build.VERSION.SDK_INT >= 33 && LocalBackdrop.current != null

@Composable
fun Modifier.liquidGlass(shape: RoundedCornerShape, tint: Color): Modifier {
    val backdrop = LocalBackdrop.current
    if (Build.VERSION.SDK_INT < 33 || backdrop == null) return this
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(6.dp.toPx())
            lens(12.dp.toPx(), 24.dp.toPx())
        },
        onDrawSurface = { drawRect(tint) },
    )
}
