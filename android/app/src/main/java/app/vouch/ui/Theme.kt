package app.vouch.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import app.vouch.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class Ocean(
    val isDark: Boolean,
    val base: Color,
    val surface: Color,
    val surfaceDeep: Color,
    val ink: Color,
    val inkSoft: Color,
    val line: Color,
    val accent: Color,
    val accentEnd: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val glow: Color,
    val danger: Color,
    val glass: Color,
    val glassEdge: Color,
    val sky: List<Color>,
)

private val LightOcean = Ocean(
    isDark = false,
    base = Color(0xFFF5F1EA),        // warm paper
    surface = Color(0xFFFFFDF9),
    surfaceDeep = Color(0xFFECE6DC),
    ink = Color(0xFF151413),
    inkSoft = Color(0xFF77716A),
    line = Color(0xFFE3DCD1),
    accent = Color(0xFF1C1B1A),      // buttons: near-black
    accentEnd = Color(0xFF3A3734),
    accentSoft = Color(0xFFECE6DC),
    onAccent = Color(0xFFFBF8F3),
    glow = Color(0xFFE8572E),        // ember: progress, streaks, kept
    danger = Color(0xFFB8362B),
    glass = Color(0xF2FFFDF9),
    glassEdge = Color(0xFFEAE3D8),
    sky = listOf(Color(0xFFFFFFFF), Color(0xFFF1EBE1), Color(0xFFF7E9DF), Color(0xFFF3EEE6)),
)

private val DarkOcean = Ocean(
    isDark = true,
    base = Color(0xFF0E0D0C),        // graphite
    surface = Color(0xFF1A1917),
    surfaceDeep = Color(0xFF26241F),
    ink = Color(0xFFF4EFE7),
    inkSoft = Color(0xFF9C958B),
    line = Color(0xFF2E2B27),
    accent = Color(0xFFF4EFE7),      // buttons: ivory
    accentEnd = Color(0xFFDCD4C8),
    accentSoft = Color(0xFF2A2723),
    onAccent = Color(0xFF151413),
    glow = Color(0xFFFF7046),
    danger = Color(0xFFFF8A7A),
    glass = Color(0xF21A1917),
    glassEdge = Color(0xFF2B2824),
    sky = listOf(Color(0xFF1A1714), Color(0xFF110F0E), Color(0xFF221812), Color(0xFF121110)),
)

val LocalOcean = staticCompositionLocalOf { LightOcean }

/** Camera screens are always dark, whatever the system theme. */
val CameraPalette: Ocean get() = DarkOcean

object Motion {
    fun <T> snappy() = spring<T>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
    fun <T> smooth() = spring<T>(dampingRatio = 1f, stiffness = Spring.StiffnessLow)
    fun <T> gentle() = spring<T>(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow)
}

private fun fraunces(weight: Int, opsz: Float) = Font(
    R.font.fraunces,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("opsz", opsz),
        FontVariation.Setting("SOFT", 100f),
    ),
)

private fun manrope(weight: Int) = Font(
    R.font.manrope,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Soft, warm serif for headlines. */
val Display = FontFamily(fraunces(600, 72f), fraunces(500, 36f), fraunces(700, 96f))
/** Friendly, legible sans for everything else. */
val Body = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))

private val VouchTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight(700), fontSize = 56.sp, lineHeight = 60.sp, letterSpacing = (-1).sp),
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight(600), fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight(600), fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight(500), fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 1.2.sp),
)

@Composable
fun VouchTheme(content: @Composable () -> Unit) {
    val ocean = if (isSystemInDarkTheme()) DarkOcean else LightOcean
    val scheme = if (ocean.isDark) {
        darkColorScheme(primary = ocean.accent, onPrimary = ocean.onAccent, background = ocean.base, surface = ocean.surface, onSurface = ocean.ink, onBackground = ocean.ink)
    } else {
        lightColorScheme(primary = ocean.accent, onPrimary = ocean.onAccent, background = ocean.base, surface = ocean.surface, onSurface = ocean.ink, onBackground = ocean.ink)
    }
    CompositionLocalProvider(LocalOcean provides ocean) {
        MaterialTheme(colorScheme = scheme, typography = VouchTypography, content = content)
    }
}

val oceanColors: Ocean
    @Composable get() = LocalOcean.current
