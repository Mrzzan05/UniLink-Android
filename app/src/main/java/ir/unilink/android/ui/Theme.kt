package ir.unilink.android.ui

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import ir.unilink.android.R

/** Surface grounds supported by UniLink Noir (3 signature darks + Editorial Light + System). */
enum class NoirGround(val key: String) {
    System("system"),
    Black("black"),
    Carbon("carbon"),
    Ink("ink"),
    Light("light");

    companion object {
        fun fromKey(k: String?): NoirGround = when (k) {
            "system" -> System
            "light" -> Light
            "dark", "carbon" -> Carbon
            "midnight", "black" -> Black
            "ink" -> Ink
            else -> Black
        }
    }
}

/** Curated high-contrast Noir accents (with automatic WCAG-tuned variants for Editorial Light). */
enum class NoirAccent(val key: String, val darkColor: Color, val lightColor: Color) {
    Lime("lime", Color(0xFFC7F24E), Color(0xFF4F7300)),
    Ice("ice", Color(0xFF8FD3FF), Color(0xFF0E68A8)),
    Mint("mint", Color(0xFF7EF0C6), Color(0xFF0B8057)),
    Chalk("chalk", Color(0xFFF2F2EF), Color(0xFF141413)),
    Ember("ember", Color(0xFFFF9A62), Color(0xFFC75214)),
    Violet("violet", Color(0xFFB9A6FF), Color(0xFF5D42C7)),
    Gold("gold", Color(0xFFF5D25C), Color(0xFF9A7300)),
    Rose("rose", Color(0xFFFF8FB4), Color(0xFFB52E5B));

    companion object {
        fun fromKey(k: String?): NoirAccent = entries.firstOrNull { it.key == k } ?: Lime
    }
}

/** Primary Connect control style on the Connection Command Deck. */
enum class ConnectStyle(val key: String) {
    Pill("pill"),
    Ring("ring"),
    Slide("slide");

    companion object {
        fun fromKey(k: String?): ConnectStyle = entries.firstOrNull { it.key == k } ?: Pill
    }
}

@Immutable
data class NoirPrefs(
    val ground: NoirGround = NoirGround.Black,
    val accent: NoirAccent = NoirAccent.Lime,
    val connectStyle: ConnectStyle = ConnectStyle.Pill,
    val dockLabels: Boolean = false,
    val miniStatusPill: Boolean = true,
    val ambientGlow: Boolean = true,
)

/** Persistent Noir visual preferences stored in plain SharedPreferences for zero-flash startup. */
object NoirPrefsStore {
    private const val FILE = "ui_prefs"
    private const val KEY_GROUND = "noir_ground"
    private const val KEY_LEGACY_THEME = "theme"
    private const val KEY_ACCENT = "noir_accent"
    private const val KEY_CONNECT = "noir_connect"
    private const val KEY_DOCK_LABELS = "noir_dock_labels"
    private const val KEY_MINI_PILL = "noir_mini_pill"
    private const val KEY_GLOW = "noir_glow"

    var prefs by mutableStateOf(NoirPrefs())
        private set

    fun load(ctx: Context) {
        val sp = runCatching { ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE) }.getOrNull() ?: return
        val groundKey = sp.getString(KEY_GROUND, null) ?: sp.getString(KEY_LEGACY_THEME, null)
        prefs = NoirPrefs(
            ground = NoirGround.fromKey(groundKey),
            accent = NoirAccent.fromKey(sp.getString(KEY_ACCENT, null)),
            connectStyle = ConnectStyle.fromKey(sp.getString(KEY_CONNECT, null)),
            dockLabels = sp.getBoolean(KEY_DOCK_LABELS, false),
            miniStatusPill = sp.getBoolean(KEY_MINI_PILL, true),
            ambientGlow = sp.getBoolean(KEY_GLOW, true),
        )
    }

    fun update(ctx: Context, block: (NoirPrefs) -> NoirPrefs) {
        val next = block(prefs)
        if (next == prefs) return
        prefs = next
        runCatching {
            ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putString(KEY_GROUND, next.ground.key)
                .putString(KEY_ACCENT, next.accent.key)
                .putString(KEY_CONNECT, next.connectStyle.key)
                .putBoolean(KEY_DOCK_LABELS, next.dockLabels)
                .putBoolean(KEY_MINI_PILL, next.miniStatusPill)
                .putBoolean(KEY_GLOW, next.ambientGlow)
                .apply()
        }
    }
}

@Immutable
data class NoirPalette(
    val dark: Boolean,
    val ground: Color,
    val raised: Color,
    val raised2: Color,
    val raised3: Color,
    val line: Color,
    val line2: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val accent: Color,
    val onAccent: Color,
    val chalk: Color,
    val onChalk: Color,
    val good: Color,
    val warn: Color,
    val bad: Color,
    val info: Color,
    val idle: Color,
    val sheet: Color,
    val scrim: Color,
)

private fun contrastOn(c: Color): Color = if (c.luminance() > 0.38f) Color(0xFF0A0A0A) else Color(0xFFF6F6F2)

private fun buildNoirPalette(ground: NoirGround, accent: NoirAccent, systemDark: Boolean): NoirPalette {
    val resolved = if (ground == NoirGround.System) {
        if (systemDark) NoirGround.Black else NoirGround.Light
    } else ground

    return when (resolved) {
        NoirGround.Light -> {
            val acc = accent.lightColor
            NoirPalette(
                dark = false,
                ground = Color(0xFFF4F4EE),
                raised = Color(0xFFFFFFFF),
                raised2 = Color(0xFFEBEBE4),
                raised3 = Color(0xFFE0E0D8),
                line = Color(0xFFE1E1D9),
                line2 = Color(0xFFCACAC0),
                text = Color(0xFF0F0F0E),
                text2 = Color(0xFF5C5C56),
                text3 = Color(0xFF8C8C84),
                accent = acc,
                onAccent = contrastOn(acc),
                chalk = Color(0xFF111110),
                onChalk = Color(0xFFF6F6F2),
                good = Color(0xFF128A48),
                warn = Color(0xFFB86E00),
                bad = Color(0xFFD23535),
                info = Color(0xFF0E68A8),
                idle = Color(0xFF86867E),
                sheet = Color(0xFFFAFAFA),
                scrim = Color.Black.copy(alpha = 0.42f),
            )
        }
        NoirGround.Carbon -> {
            val acc = accent.darkColor
            NoirPalette(
                dark = true,
                ground = Color(0xFF0A0A0A),
                raised = Color(0xFF121212),
                raised2 = Color(0xFF1B1B1B),
                raised3 = Color(0xFF252525),
                line = Color(0xFF21211F),
                line2 = Color(0xFF32322E),
                text = Color(0xFFF4F4F0),
                text2 = Color(0xFF9A9A95),
                text3 = Color(0xFF5F5F5A),
                accent = acc,
                onAccent = contrastOn(acc),
                chalk = Color(0xFFF4F4F0),
                onChalk = Color(0xFF0A0A0A),
                good = Color(0xFF7BE382),
                warn = Color(0xFFF2B84B),
                bad = Color(0xFFFF6B5E),
                info = Color(0xFF8FD3FF),
                idle = Color(0xFF76766E),
                sheet = Color(0xFF111111),
                scrim = Color.Black.copy(alpha = 0.66f),
            )
        }
        NoirGround.Ink -> {
            val acc = accent.darkColor
            NoirPalette(
                dark = true,
                ground = Color(0xFF06080E),
                raised = Color(0xFF0D1119),
                raised2 = Color(0xFF151C28),
                raised3 = Color(0xFF1E2738),
                line = Color(0xFF1B2332),
                line2 = Color(0xFF2B354A),
                text = Color(0xFFEFF2F7),
                text2 = Color(0xFF94A0B6),
                text3 = Color(0xFF5B677E),
                accent = acc,
                onAccent = contrastOn(acc),
                chalk = Color(0xFFEFF2F7),
                onChalk = Color(0xFF07090F),
                good = Color(0xFF7BE382),
                warn = Color(0xFFF2B84B),
                bad = Color(0xFFFF6B5E),
                info = Color(0xFF8FD3FF),
                idle = Color(0xFF6E7A90),
                sheet = Color(0xFF0B0F17),
                scrim = Color.Black.copy(alpha = 0.68f),
            )
        }
        else -> { // Pure AMOLED Black
            val acc = accent.darkColor
            NoirPalette(
                dark = true,
                ground = Color(0xFF000000),
                raised = Color(0xFF0C0C0C),
                raised2 = Color(0xFF151515),
                raised3 = Color(0xFF1F1F1F),
                line = Color(0xFF1B1B1B),
                line2 = Color(0xFF2C2C2A),
                text = Color(0xFFF4F4F0),
                text2 = Color(0xFF9A9A95),
                text3 = Color(0xFF5D5D58),
                accent = acc,
                onAccent = contrastOn(acc),
                chalk = Color(0xFFF4F4F0),
                onChalk = Color(0xFF050505),
                good = Color(0xFF7BE382),
                warn = Color(0xFFF2B84B),
                bad = Color(0xFFFF6B5E),
                info = Color(0xFF8FD3FF),
                idle = Color(0xFF75756E),
                sheet = Color(0xFF0B0B0B),
                scrim = Color.Black.copy(alpha = 0.72f),
            )
        }
    }
}

// ---------- Bundled OFL Fonts ----------

private val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_bold, FontWeight.ExtraBold),
)

private val ArchivoFamily = FontFamily(
    Font(R.font.archivo_regular, FontWeight.Normal),
    Font(R.font.archivo_medium, FontWeight.Medium),
    Font(R.font.archivo_semibold, FontWeight.SemiBold),
    Font(R.font.archivo_bold, FontWeight.Bold),
    Font(R.font.archivo_extrabold, FontWeight.ExtraBold),
)

private val ArchivoExpandedFamily = FontFamily(
    Font(R.font.archivo_expanded_bold, FontWeight.Bold),
    Font(R.font.archivo_expanded_bold, FontWeight.ExtraBold),
)

private val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrainsmono_regular, FontWeight.Normal),
    Font(R.font.jetbrainsmono_medium, FontWeight.Medium),
    Font(R.font.jetbrainsmono_semibold, FontWeight.SemiBold),
    Font(R.font.jetbrainsmono_semibold, FontWeight.Bold),
)

@Immutable
data class NoirFonts(
    val display: FontFamily,
    val wide: FontFamily,
    val body: FontFamily,
    val mono: FontFamily,
    val isRtl: Boolean,
)

@Immutable
data class NoirLook(
    val colors: NoirPalette,
    val prefs: NoirPrefs,
    val fonts: NoirFonts,
)

val LocalNoirLook = staticCompositionLocalOf {
    NoirLook(
        colors = buildNoirPalette(NoirGround.Black, NoirAccent.Lime, true),
        prefs = NoirPrefs(),
        fonts = NoirFonts(ArchivoFamily, ArchivoExpandedFamily, ArchivoFamily, JetBrainsMonoFamily, false),
    )
}

object Noir {
    val colors: NoirPalette
        @Composable @ReadOnlyComposable get() = LocalNoirLook.current.colors
    val prefs: NoirPrefs
        @Composable @ReadOnlyComposable get() = LocalNoirLook.current.prefs
    val fonts: NoirFonts
        @Composable @ReadOnlyComposable get() = LocalNoirLook.current.fonts
    val isRtl: Boolean
        @Composable @ReadOnlyComposable get() = LocalNoirLook.current.fonts.isRtl
}

/** Semantic status shortcuts mapped cleanly to the active Noir palette. */
val StatusGreen: Color @Composable @ReadOnlyComposable get() = Noir.colors.good
val StatusAmber: Color @Composable @ReadOnlyComposable get() = Noir.colors.warn
val StatusRed: Color @Composable @ReadOnlyComposable get() = Noir.colors.bad
val StatusGrey: Color @Composable @ReadOnlyComposable get() = Noir.colors.idle
val AccentBlue: Color @Composable @ReadOnlyComposable get() = Noir.colors.accent

/** Editorial bilingual typography scale tuned separately for Persian (Vazirmatn) and Latin (Archivo). */
object NoirType {
    private val centered = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

    @Composable @ReadOnlyComposable
    private fun lh(latin: Double, fa: Double): TextUnit = if (Noir.isRtl) fa.em else latin.em

    @Composable @ReadOnlyComposable
    private fun track(latin: TextUnit): TextUnit = if (Noir.isRtl) 0.sp else latin

    @Composable @ReadOnlyComposable
    fun hero(size: TextUnit = 34.sp) = TextStyle(
        fontFamily = Noir.fonts.display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = size,
        lineHeight = lh(1.08, 1.45),
        letterSpacing = track((-0.035).em),
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun title(size: TextUnit = 24.sp) = TextStyle(
        fontFamily = Noir.fonts.display,
        fontWeight = FontWeight.Bold,
        fontSize = size,
        lineHeight = lh(1.16, 1.48),
        letterSpacing = track((-0.02).em),
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun section(size: TextUnit = 16.sp) = TextStyle(
        fontFamily = Noir.fonts.body,
        fontWeight = FontWeight.Bold,
        fontSize = size,
        lineHeight = lh(1.25, 1.52),
        letterSpacing = track((-0.01).em),
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun body(size: TextUnit = 14.sp, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontFamily = Noir.fonts.body,
        fontWeight = weight,
        fontSize = size,
        lineHeight = lh(1.42, 1.68),
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun label(size: TextUnit = 13.sp, weight: FontWeight = FontWeight.SemiBold) = TextStyle(
        fontFamily = Noir.fonts.body,
        fontWeight = weight,
        fontSize = size,
        lineHeight = lh(1.25, 1.52),
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun caption(size: TextUnit = 12.sp, weight: FontWeight = FontWeight.Medium) = TextStyle(
        fontFamily = Noir.fonts.body,
        fontWeight = weight,
        fontSize = size,
        lineHeight = lh(1.32, 1.58),
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun eyebrow(size: TextUnit = 11.sp) = TextStyle(
        fontFamily = Noir.fonts.body,
        fontWeight = FontWeight.SemiBold,
        fontSize = size,
        lineHeight = lh(1.3, 1.55),
        letterSpacing = track(0.11.em),
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun mono(size: TextUnit = 13.sp, weight: FontWeight = FontWeight.Medium) = TextStyle(
        fontFamily = Noir.fonts.mono,
        fontWeight = weight,
        fontSize = size,
        lineHeight = 1.25.em,
        fontFeatureSettings = "tnum",
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun wide(size: TextUnit = 22.sp) = TextStyle(
        fontFamily = Noir.fonts.wide,
        fontWeight = FontWeight.ExtraBold,
        fontSize = size,
        lineHeight = 1.05.em,
        letterSpacing = 0.03.em,
        lineHeightStyle = centered,
    )

    @Composable @ReadOnlyComposable
    fun caps(s: String): String = if (Noir.isRtl) s else s.uppercase()
}

private fun materialTypography(f: NoirFonts): Typography {
    val lhScale = if (f.isRtl) 1.55 else 1.3
    return Typography(
        headlineLarge = TextStyle(fontFamily = f.display, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = (28 * lhScale).sp),
        headlineSmall = TextStyle(fontFamily = f.display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = (22 * lhScale).sp),
        titleLarge = TextStyle(fontFamily = f.display, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = (19 * lhScale).sp),
        titleMedium = TextStyle(fontFamily = f.body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = (16 * lhScale).sp),
        titleSmall = TextStyle(fontFamily = f.body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = (14 * lhScale).sp),
        bodyLarge = TextStyle(fontFamily = f.body, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = (15 * lhScale).sp),
        bodyMedium = TextStyle(fontFamily = f.body, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = (14 * lhScale).sp),
        bodySmall = TextStyle(fontFamily = f.body, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = (12 * lhScale).sp),
        labelLarge = TextStyle(fontFamily = f.body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = (14 * lhScale).sp),
        labelMedium = TextStyle(fontFamily = f.body, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = (12 * lhScale).sp),
        labelSmall = TextStyle(fontFamily = f.body, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = (11 * lhScale).sp),
    )
}

@Composable
fun UniLinkTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val prefs = NoirPrefsStore.prefs
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val palette = remember(prefs.ground, prefs.accent, systemDark) {
        buildNoirPalette(prefs.ground, prefs.accent, systemDark)
    }
    val fonts = remember(isRtl) {
        if (isRtl) {
            NoirFonts(VazirmatnFamily, ArchivoExpandedFamily, VazirmatnFamily, JetBrainsMonoFamily, true)
        } else {
            NoirFonts(ArchivoFamily, ArchivoExpandedFamily, ArchivoFamily, JetBrainsMonoFamily, false)
        }
    }
    val look = remember(palette, prefs, fonts) { NoirLook(palette, prefs, fonts) }

    val colorScheme = remember(palette) {
        if (palette.dark) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = lerp(palette.raised2, palette.accent, 0.24f),
                onPrimaryContainer = palette.text,
                secondary = palette.chalk,
                onSecondary = palette.onChalk,
                secondaryContainer = palette.raised3,
                onSecondaryContainer = palette.text,
                background = palette.ground,
                onBackground = palette.text,
                surface = palette.ground,
                onSurface = palette.text,
                surfaceVariant = palette.raised2,
                onSurfaceVariant = palette.text2,
                surfaceContainerLowest = palette.ground,
                surfaceContainerLow = palette.raised,
                surfaceContainer = palette.raised,
                surfaceContainerHigh = palette.raised2,
                surfaceContainerHighest = palette.raised3,
                outline = palette.line2,
                outlineVariant = palette.line,
                error = palette.bad,
                onError = Color.Black,
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = lerp(palette.raised2, palette.accent, 0.18f),
                onPrimaryContainer = palette.text,
                secondary = palette.chalk,
                onSecondary = palette.onChalk,
                secondaryContainer = palette.raised2,
                onSecondaryContainer = palette.text,
                background = palette.ground,
                onBackground = palette.text,
                surface = palette.ground,
                onSurface = palette.text,
                surfaceVariant = palette.raised2,
                onSurfaceVariant = palette.text2,
                surfaceContainerLowest = palette.ground,
                surfaceContainerLow = palette.raised,
                surfaceContainer = palette.raised,
                surfaceContainerHigh = palette.raised2,
                surfaceContainerHighest = palette.raised3,
                outline = palette.line2,
                outlineVariant = palette.line,
                error = palette.bad,
                onError = Color.White,
            )
        }
    }
    val typo = remember(fonts) { materialTypography(fonts) }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val c = WindowCompat.getInsetsController(window, view)
        c.isAppearanceLightStatusBars = !palette.dark
        c.isAppearanceLightNavigationBars = !palette.dark
    }

    CompositionLocalProvider(LocalNoirLook provides look) {
        MaterialTheme(colorScheme = colorScheme, typography = typo, content = content)
    }
}
