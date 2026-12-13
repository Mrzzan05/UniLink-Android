package ir.unilink.android.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Liquid glass (real blur + refraction) is parked: the Backdrop library pulls in Compose 1.10, which needs a newer
 * Android Gradle Plugin, Kotlin and compileSdk than this project uses. Until the toolchain is upgraded these are no-ops
 * and [GlassSurface] keeps its frosted look.
 */
val LocalBackdrop = staticCompositionLocalOf<Any?> { null }

@Composable
fun liquidGlassAvailable(): Boolean = false

@Composable
@Suppress("UNUSED_PARAMETER")
fun Modifier.liquidGlass(shape: RoundedCornerShape, tint: Color): Modifier = this
