package app.wavepulse.wifi.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.wavepulse.wifi.model.ThemeMode
import app.wavepulse.wifi.model.ThemePreset
import app.wavepulse.wifi.model.UiStyle

data class WaveStyleConfig(
    val preset: ThemePreset = ThemePreset.DEFAULT,
    val uiStyle: UiStyle = UiStyle.EXPRESSIVE,
    val scanlinesEnabled: Boolean = false,
    val neonBorderGlow: Boolean = false,
    val showLiveConsole: Boolean = false
) {
    val isCyber: Boolean get() = preset != ThemePreset.DEFAULT
    val useMono: Boolean get() = uiStyle == UiStyle.TERMINAL
    val isTactical: Boolean get() = uiStyle == UiStyle.TACTICAL
    val showHudDecor: Boolean get() = uiStyle != UiStyle.EXPRESSIVE

    fun cardRadius(base: Dp): Dp = when (uiStyle) {
        UiStyle.EXPRESSIVE -> base.coerceAtLeast(0.dp)
        UiStyle.TACTICAL -> (base * 0.25f).coerceIn(4.dp, 10.dp)
        UiStyle.TERMINAL -> 2.dp
    }

    val borderAlpha: Float
        get() = when {
            neonBorderGlow -> 0.62f
            isCyber -> 0.34f
            uiStyle != UiStyle.EXPRESSIVE -> 0.48f
            else -> 0.42f
        }

    val borderWidth: Dp
        get() = when {
            neonBorderGlow -> 1.35.dp
            uiStyle == UiStyle.TERMINAL -> 1.dp
            else -> 1.dp
        }
}

val LocalWaveStyle = staticCompositionLocalOf { WaveStyleConfig() }

data class WavePulseExtendedColors(
    val good: Color,
    val onGoodContainer: Color,
    val goodContainer: Color,
    val warn: Color,
    val warnContainer: Color,
    val bad: Color,
    val badContainer: Color,
    val chartDownload: Color,
    val chartUpload: Color,
    val chartLatency: Color,
    val floatingSurface: Color,
    val floatingBorder: Color
)

private val LightExtendedColors = WavePulseExtendedColors(
    good = Color(0xFF007A5E),
    onGoodContainer = Color(0xFF00382A),
    goodContainer = Color(0xFF9BF6D8),
    warn = Color(0xFFB35A00),
    warnContainer = Color(0xFFFFDCC2),
    bad = Color(0xFFBA1A1A),
    badContainer = Color(0xFFFFDAD6),
    chartDownload = Color(0xFF006B7D),
    chartUpload = Color(0xFF5D4EE0),
    chartLatency = Color(0xFFB85400),
    floatingSurface = Color(0xF0F5FAFC),
    floatingBorder = Color(0x22004E5F)
)

private val DarkExtendedColors = WavePulseExtendedColors(
    good = Color(0xFF58E6B9),
    onGoodContainer = Color(0xFFD0FFED),
    goodContainer = Color(0xFF004F3C),
    warn = Color(0xFFFFB870),
    warnContainer = Color(0xFF5B2F00),
    bad = Color(0xFFFFB4AB),
    badContainer = Color(0xFF730006),
    chartDownload = Color(0xFF5BE2F8),
    chartUpload = Color(0xFFBCB2FF),
    chartLatency = Color(0xFFFFB870),
    floatingSurface = Color(0xEC162024),
    floatingBorder = Color(0x337CECF9)
)

private val AmoledExtendedColors = DarkExtendedColors.copy(
    floatingSurface = Color(0xF00B1012),
    floatingBorder = Color(0x3866E3D2)
)

// Cyber / Neon Extended Colors (90/10 obsidian-to-neon balance)
private val NeonPinkExtended = WavePulseExtendedColors(
    good = Color(0xFF00FFF0),
    onGoodContainer = Color(0xFF002B28),
    goodContainer = Color(0xFF005C56),
    warn = Color(0xFFFFC400),
    warnContainer = Color(0xFF4D3800),
    bad = Color(0xFFFF406E),
    badContainer = Color(0xFF5A001F),
    chartDownload = Color(0xFF00FFF0),
    chartUpload = Color(0xFFFF2E9F),
    chartLatency = Color(0xFFB06BFF),
    floatingSurface = Color(0xF015072E),
    floatingBorder = Color(0x66FF2E9F)
)

private val DedsecExtended = WavePulseExtendedColors(
    good = Color(0xFF00E676),
    onGoodContainer = Color(0xFF00331A),
    goodContainer = Color(0xFF004D28),
    warn = Color(0xFFFFAB40),
    warnContainer = Color(0xFF4A2B00),
    bad = Color(0xFFFF3B6B),
    badContainer = Color(0xFF520B20),
    chartDownload = Color(0xFF00E5FF),
    chartUpload = Color(0xFFD8F8FF),
    chartLatency = Color(0xFFFF3B6B),
    floatingSurface = Color(0xF00C131B),
    floatingBorder = Color(0x6600E5FF)
)

private val MatrixExtended = WavePulseExtendedColors(
    good = Color(0xFF00FF41),
    onGoodContainer = Color(0xFF00290A),
    goodContainer = Color(0xFF054718),
    warn = Color(0xFFA9FF00),
    warnContainer = Color(0xFF283D00),
    bad = Color(0xFFFF5252),
    badContainer = Color(0xFF4E0E0E),
    chartDownload = Color(0xFF00FF41),
    chartUpload = Color(0xFF00C853),
    chartLatency = Color(0xFFA9FF00),
    floatingSurface = Color(0xF007120A),
    floatingBorder = Color(0x6600FF41)
)

private val AmberCrtExtended = WavePulseExtendedColors(
    good = Color(0xFFFFD060),
    onGoodContainer = Color(0xFF2A1800),
    goodContainer = Color(0xFF573600),
    warn = Color(0xFFFF8F00),
    warnContainer = Color(0xFF4A2400),
    bad = Color(0xFFFF5233),
    badContainer = Color(0xFF4F1308),
    chartDownload = Color(0xFFFFB000),
    chartUpload = Color(0xFFFFD060),
    chartLatency = Color(0xFFFF6D00),
    floatingSurface = Color(0xF0140C04),
    floatingBorder = Color(0x66FFB000)
)

private val CrimsonExtended = WavePulseExtendedColors(
    good = Color(0xFF69F0AE),
    onGoodContainer = Color(0xFF002B17),
    goodContainer = Color(0xFF084A2A),
    warn = Color(0xFFFFE600),
    warnContainer = Color(0xFF473E00),
    bad = Color(0xFFFF2A4B),
    badContainer = Color(0xFF520815),
    chartDownload = Color(0xFFFF2A4B),
    chartUpload = Color(0xFFFF8A80),
    chartLatency = Color(0xFFFFE600),
    floatingSurface = Color(0xF017090D),
    floatingBorder = Color(0x66FF2A4B)
)

private val IceGhostExtended = WavePulseExtendedColors(
    good = Color(0xFF64FFDA),
    onGoodContainer = Color(0xFF002B22),
    goodContainer = Color(0xFF004F3E),
    warn = Color(0xFFFFD180),
    warnContainer = Color(0xFF4A3200),
    bad = Color(0xFFFF5E8E),
    badContainer = Color(0xFF520F28),
    chartDownload = Color(0xFF40C4FF),
    chartUpload = Color(0xFF7C4DFF),
    chartLatency = Color(0xFF64FFDA),
    floatingSurface = Color(0xF00A1324),
    floatingBorder = Color(0x6640C4FF)
)

val LocalWaveColors = staticCompositionLocalOf { LightExtendedColors }

// Vibrant expressive fallback palette inspired by oceanic teal, electric indigo, and mint
private val ExpressiveLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF006879),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA9EEFF),
    onPrimaryContainer = Color(0xFF003B46),
    secondary = Color(0xFF4F54A6),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E0FF),
    onSecondaryContainer = Color(0xFF232770),
    tertiary = Color(0xFF006C51),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF8EF7D1),
    onTertiaryContainer = Color(0xFF003A2A),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF690005),
    background = Color(0xFFF3F8FA),
    onBackground = Color(0xFF141D20),
    surface = Color(0xFFF3F8FA),
    onSurface = Color(0xFF141D20),
    surfaceVariant = Color(0xFFD9E5E9),
    onSurfaceVariant = Color(0xFF3E4C50),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF4F7),
    surfaceContainer = Color(0xFFE6EEF1),
    surfaceContainerHigh = Color(0xFFDFEAEE),
    surfaceContainerHighest = Color(0xFFD7E4E8),
    outline = Color(0xFF6E7D82),
    outlineVariant = Color(0xFFBDCAD0)
)

private val ExpressiveDarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF66DAEE),
    onPrimary = Color(0xFF003640),
    primaryContainer = Color(0xFF004F5C),
    onPrimaryContainer = Color(0xFFA9EEFF),
    secondary = Color(0xFFC2C1FF),
    onSecondary = Color(0xFF1F2274),
    secondaryContainer = Color(0xFF373B8C),
    onSecondaryContainer = Color(0xFFE2E0FF),
    tertiary = Color(0xFF6FE0BA),
    onTertiary = Color(0xFF003828),
    tertiaryContainer = Color(0xFF00513C),
    onTertiaryContainer = Color(0xFF93F9D6),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0D1417),
    onBackground = Color(0xFFDEE7EA),
    surface = Color(0xFF0D1417),
    onSurface = Color(0xFFDEE7EA),
    surfaceVariant = Color(0xFF3A494E),
    onSurfaceVariant = Color(0xFFBBC9CE),
    surfaceContainerLowest = Color(0xFF070D0F),
    surfaceContainerLow = Color(0xFF131C20),
    surfaceContainer = Color(0xFF172226),
    surfaceContainerHigh = Color(0xFF212D32),
    surfaceContainerHighest = Color(0xFF2C393F),
    outline = Color(0xFF859499),
    outlineVariant = Color(0xFF3A494E)
)

// 1. Synthwave / Neon Pink — 3-layer midnight indigo + hot magenta + electric cyan
private val NeonPinkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF2E9F),
    onPrimary = Color(0xFF240014),
    primaryContainer = Color(0xFF4F0E3C),
    onPrimaryContainer = Color(0xFFFFB7DC),
    secondary = Color(0xFF00FFF0),
    onSecondary = Color(0xFF002926),
    secondaryContainer = Color(0xFF0B3E4B),
    onSecondaryContainer = Color(0xFF9EFFF9),
    tertiary = Color(0xFFB06BFF),
    onTertiary = Color(0xFF22004A),
    tertiaryContainer = Color(0xFF3C1470),
    onTertiaryContainer = Color(0xFFE7CEFF),
    error = Color(0xFFFF4D6D),
    onError = Color(0xFF30000B),
    errorContainer = Color(0xFF5A001E),
    onErrorContainer = Color(0xFFFFC2CE),
    background = Color(0xFF0D0221),
    onBackground = Color(0xFFF6ECFF),
    surface = Color(0xFF0D0221),
    onSurface = Color(0xFFF6ECFF),
    surfaceVariant = Color(0xFF311B59),
    onSurfaceVariant = Color(0xFFCBB6E8),
    surfaceContainerLowest = Color(0xFF070114),
    surfaceContainerLow = Color(0xFF160833),
    surfaceContainer = Color(0xFF1C0C3E),
    surfaceContainerHigh = Color(0xFF261447),
    surfaceContainerHighest = Color(0xFF341C5E),
    outline = Color(0xFF8E5CB8),
    outlineVariant = Color(0xFF4B2873)
)

// 2. Watchdog / DedSec ctOS — deep obsidian slate + ctOS cyan + alert coral
private val DedsecScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF00272E),
    primaryContainer = Color(0xFF00404F),
    onPrimaryContainer = Color(0xFFB5F6FF),
    secondary = Color(0xFFD8F8FF),
    onSecondary = Color(0xFF0C2229),
    secondaryContainer = Color(0xFF1A313E),
    onSecondaryContainer = Color(0xFFD8F8FF),
    tertiary = Color(0xFFFF3B6B),
    onTertiary = Color(0xFF2B000D),
    tertiaryContainer = Color(0xFF520E24),
    onTertiaryContainer = Color(0xFFFFC2D0),
    error = Color(0xFFFF3B6B),
    onError = Color(0xFF2B000D),
    errorContainer = Color(0xFF520E24),
    onErrorContainer = Color(0xFFFFC2D0),
    background = Color(0xFF070B10),
    onBackground = Color(0xFFE1F4FA),
    surface = Color(0xFF070B10),
    onSurface = Color(0xFFE1F4FA),
    surfaceVariant = Color(0xFF1C2A38),
    onSurfaceVariant = Color(0xFF9EB9C7),
    surfaceContainerLowest = Color(0xFF04070B),
    surfaceContainerLow = Color(0xFF0E151D),
    surfaceContainer = Color(0xFF121B25),
    surfaceContainerHigh = Color(0xFF15202C),
    surfaceContainerHighest = Color(0xFF1F2E3E),
    outline = Color(0xFF48738A),
    outlineVariant = Color(0xFF243B4D)
)

// 3. Matrix / Terminal Green — true dark forest obsidian + Erin phosphor green
private val MatrixScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF00FF41),
    onPrimary = Color(0xFF00290A),
    primaryContainer = Color(0xFF064215),
    onPrimaryContainer = Color(0xFFA8FFBE),
    secondary = Color(0xFF00C853),
    onSecondary = Color(0xFF00240E),
    secondaryContainer = Color(0xFF0A381D),
    onSecondaryContainer = Color(0xFF99F7BA),
    tertiary = Color(0xFFA9FF00),
    onTertiary = Color(0xFF1A2900),
    tertiaryContainer = Color(0xFF2A4200),
    onTertiaryContainer = Color(0xFFE0FF9E),
    error = Color(0xFFFF5252),
    onError = Color(0xFF2E0000),
    errorContainer = Color(0xFF541010),
    onErrorContainer = Color(0xFFFFC2C2),
    background = Color(0xFF040B06),
    onBackground = Color(0xFFD6FFE0),
    surface = Color(0xFF040B06),
    onSurface = Color(0xFFD6FFE0),
    surfaceVariant = Color(0xFF132E1C),
    onSurfaceVariant = Color(0xFF8CC49B),
    surfaceContainerLowest = Color(0xFF020603),
    surfaceContainerLow = Color(0xFF08140C),
    surfaceContainer = Color(0xFF0B1A10),
    surfaceContainerHigh = Color(0xFF0E2115),
    surfaceContainerHighest = Color(0xFF15301F),
    outline = Color(0xFF2D7A43),
    outlineVariant = Color(0xFF184525)
)

// 4. Amber CRT (IBM 3278 phosphor) — warm espresso obsidian + glowing amber
private val AmberCrtScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFB000),
    onPrimary = Color(0xFF291800),
    primaryContainer = Color(0xFF4D2E00),
    onPrimaryContainer = Color(0xFFFFDF99),
    secondary = Color(0xFFFFD060),
    onSecondary = Color(0xFF2B1C00),
    secondaryContainer = Color(0xFF422C06),
    onSecondaryContainer = Color(0xFFFFEAB0),
    tertiary = Color(0xFFFF6D00),
    onTertiary = Color(0xFF2E1000),
    tertiaryContainer = Color(0xFF542200),
    onTertiaryContainer = Color(0xFFFFCC9E),
    error = Color(0xFFFF5233),
    onError = Color(0xFF2E0800),
    errorContainer = Color(0xFF541408),
    onErrorContainer = Color(0xFFFFC7BA),
    background = Color(0xFF0C0702),
    onBackground = Color(0xFFFFEED0),
    surface = Color(0xFF0C0702),
    onSurface = Color(0xFFFFEED0),
    surfaceVariant = Color(0xFF2E1D0B),
    onSurfaceVariant = Color(0xFFCFA978),
    surfaceContainerLowest = Color(0xFF060301),
    surfaceContainerLow = Color(0xFF160D04),
    surfaceContainer = Color(0xFF1C1106),
    surfaceContainerHigh = Color(0xFF241608),
    surfaceContainerHighest = Color(0xFF33200D),
    outline = Color(0xFF8C5F1C),
    outlineVariant = Color(0xFF4D310D)
)

// 5. Red Alert (Crimson Breach) — volcanic charcoal + crimson laser + hazard yellow
private val CrimsonScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF2A4B),
    onPrimary = Color(0xFF2E0008),
    primaryContainer = Color(0xFF540A18),
    onPrimaryContainer = Color(0xFFFFBCC6),
    secondary = Color(0xFFFF8A80),
    onSecondary = Color(0xFF330806),
    secondaryContainer = Color(0xFF4A181B),
    onSecondaryContainer = Color(0xFFFFCECA),
    tertiary = Color(0xFFFFE600),
    onTertiary = Color(0xFF292400),
    tertiaryContainer = Color(0xFF4A4100),
    onTertiaryContainer = Color(0xFFFFF6A3),
    error = Color(0xFFFF2A4B),
    onError = Color(0xFF2E0008),
    errorContainer = Color(0xFF540A18),
    onErrorContainer = Color(0xFFFFBCC6),
    background = Color(0xFF0D0507),
    onBackground = Color(0xFFFFE8EC),
    surface = Color(0xFF0D0507),
    onSurface = Color(0xFFFFE8EC),
    surfaceVariant = Color(0xFF30161D),
    onSurfaceVariant = Color(0xFFD1A3AC),
    surfaceContainerLowest = Color(0xFF070204),
    surfaceContainerLow = Color(0xFF180A0E),
    surfaceContainer = Color(0xFF1F0D12),
    surfaceContainerHigh = Color(0xFF261016),
    surfaceContainerHighest = Color(0xFF361821),
    outline = Color(0xFF8A3848),
    outlineVariant = Color(0xFF4D1E28)
)

// 6. Ghost Blue (Arctic Netrunner) — midnight navy + ice pulse + violet + mint
private val IceGhostScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF40C4FF),
    onPrimary = Color(0xFF002436),
    primaryContainer = Color(0xFF073E5C),
    onPrimaryContainer = Color(0xFFC2EDFF),
    secondary = Color(0xFF7C4DFF),
    onSecondary = Color(0xFF160047),
    secondaryContainer = Color(0xFF2B1C5E),
    onSecondaryContainer = Color(0xFFDAD0FF),
    tertiary = Color(0xFF64FFDA),
    onTertiary = Color(0xFF002920),
    tertiaryContainer = Color(0xFF004738),
    onTertiaryContainer = Color(0xFFB5FFEC),
    error = Color(0xFFFF5E8E),
    onError = Color(0xFF2E0012),
    errorContainer = Color(0xFF520F28),
    onErrorContainer = Color(0xFFFFC7D8),
    background = Color(0xFF050A14),
    onBackground = Color(0xFFE3F0FF),
    surface = Color(0xFF050A14),
    onSurface = Color(0xFFE3F0FF),
    surfaceVariant = Color(0xFF192945),
    onSurfaceVariant = Color(0xFF9EB5D6),
    surfaceContainerLowest = Color(0xFF03060D),
    surfaceContainerLow = Color(0xFF0C1526),
    surfaceContainer = Color(0xFF101B30),
    surfaceContainerHigh = Color(0xFF14223B),
    surfaceContainerHighest = Color(0xFF1E3254),
    outline = Color(0xFF406A9E),
    outlineVariant = Color(0xFF233C5E)
)

private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF090C0E),
    surfaceContainer = Color(0xFF0F1417),
    surfaceContainerHigh = Color(0xFF161D21),
    surfaceContainerHighest = Color(0xFF1F282E)
)

val WavePulseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

private val TacticalShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

private val TerminalShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

private fun buildTypography(uiStyle: UiStyle): Typography {
    val bodyFont = if (uiStyle == UiStyle.TERMINAL) FontFamily.Monospace else FontFamily.SansSerif
    val headingFont = if (uiStyle == UiStyle.EXPRESSIVE) FontFamily.SansSerif else FontFamily.Monospace
    val labelFont = if (uiStyle == UiStyle.EXPRESSIVE) FontFamily.SansSerif else FontFamily.Monospace
    val bodyScale = if (uiStyle == UiStyle.TERMINAL) 0.92f else 1f
    val letterBoost = if (uiStyle == UiStyle.TACTICAL) 0.5f else 0f

    return Typography(
        displayLarge = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (52 * bodyScale).sp,
            lineHeight = (56 * bodyScale).sp,
            letterSpacing = if (uiStyle == UiStyle.EXPRESSIVE) (-1.0).sp else 0.sp,
            fontFeatureSettings = "tnum"
        ),
        displayMedium = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (40 * bodyScale).sp,
            lineHeight = (44 * bodyScale).sp,
            letterSpacing = if (uiStyle == UiStyle.EXPRESSIVE) (-0.6).sp else 0.sp,
            fontFeatureSettings = "tnum"
        ),
        headlineLarge = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (30 * bodyScale).sp,
            lineHeight = (36 * bodyScale).sp,
            letterSpacing = if (uiStyle == UiStyle.EXPRESSIVE) (-0.3).sp else letterBoost.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (25 * bodyScale).sp,
            lineHeight = (31 * bodyScale).sp,
            letterSpacing = if (uiStyle == UiStyle.EXPRESSIVE) (-0.15).sp else letterBoost.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (22 * bodyScale).sp,
            lineHeight = (28 * bodyScale).sp,
            letterSpacing = letterBoost.sp
        ),
        titleLarge = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (20 * bodyScale).sp,
            lineHeight = (26 * bodyScale).sp,
            letterSpacing = letterBoost.sp
        ),
        titleMedium = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = (17 * bodyScale).sp,
            lineHeight = (23 * bodyScale).sp,
            letterSpacing = (0.1f + letterBoost).sp
        ),
        titleSmall = TextStyle(
            fontFamily = labelFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15 * bodyScale).sp,
            lineHeight = (21 * bodyScale).sp,
            letterSpacing = (0.1f + letterBoost * 0.5f).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (16 * bodyScale).sp,
            lineHeight = (23 * bodyScale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (15 * bodyScale).sp,
            lineHeight = (21 * bodyScale).sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * bodyScale).sp,
            lineHeight = (19 * bodyScale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = labelFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14 * bodyScale).sp,
            lineHeight = (20 * bodyScale).sp,
            letterSpacing = (0.1f + letterBoost * 0.5f).sp
        ),
        labelMedium = TextStyle(
            fontFamily = labelFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (12.5f * bodyScale).sp,
            lineHeight = (17 * bodyScale).sp,
            letterSpacing = (0.2f + letterBoost * 0.5f).sp
        ),
        labelSmall = TextStyle(
            fontFamily = labelFont,
            fontWeight = FontWeight.Medium,
            fontSize = (12 * bodyScale).sp,
            lineHeight = (16 * bodyScale).sp,
            letterSpacing = (0.2f + letterBoost * 0.5f).sp
        )
    )
}

val WavePulseTypography = buildTypography(UiStyle.EXPRESSIVE)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WavePulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    themePreset: ThemePreset = ThemePreset.DEFAULT,
    uiStyle: UiStyle = UiStyle.EXPRESSIVE,
    scanlinesEnabled: Boolean = false,
    neonBorderGlow: Boolean = false,
    showLiveConsole: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = if (themePreset != ThemePreset.DEFAULT) {
        true
    } else {
        when (themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK, ThemeMode.AMOLED -> true
        }
    }
    val useAmoled = themePreset == ThemePreset.DEFAULT && themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val targetScheme = when (themePreset) {
        ThemePreset.NEON_PINK -> NeonPinkScheme
        ThemePreset.DEDSEC -> DedsecScheme
        ThemePreset.MATRIX -> MatrixScheme
        ThemePreset.AMBER_CRT -> AmberCrtScheme
        ThemePreset.CRIMSON -> CrimsonScheme
        ThemePreset.ICE_GHOST -> IceGhostScheme
        ThemePreset.DEFAULT -> {
            val base = when {
                dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }
                useDark -> ExpressiveDarkColors
                else -> ExpressiveLightColors
            }
            if (useAmoled) base.toAmoled() else base
        }
    }

    val targetExtended = when (themePreset) {
        ThemePreset.NEON_PINK -> NeonPinkExtended
        ThemePreset.DEDSEC -> DedsecExtended
        ThemePreset.MATRIX -> MatrixExtended
        ThemePreset.AMBER_CRT -> AmberCrtExtended
        ThemePreset.CRIMSON -> CrimsonExtended
        ThemePreset.ICE_GHOST -> IceGhostExtended
        ThemePreset.DEFAULT -> when {
            useAmoled -> AmoledExtendedColors
            useDark -> DarkExtendedColors
            else -> LightExtendedColors
        }
    }

    val styleConfig = remember(themePreset, uiStyle, scanlinesEnabled, neonBorderGlow, showLiveConsole) {
        WaveStyleConfig(
            preset = themePreset,
            uiStyle = uiStyle,
            scanlinesEnabled = scanlinesEnabled,
            neonBorderGlow = neonBorderGlow,
            showLiveConsole = showLiveConsole
        )
    }

    val shapes = when (uiStyle) {
        UiStyle.EXPRESSIVE -> WavePulseShapes
        UiStyle.TACTICAL -> TacticalShapes
        UiStyle.TERMINAL -> TerminalShapes
    }
    val typography = remember(uiStyle) { buildTypography(uiStyle) }

    val effectsSpec = MotionScheme.expressive().defaultEffectsSpec<Color>()
    val animatedScheme = animateColorScheme(targetScheme, effectsSpec)
    val animatedExtended = animateExtendedColors(targetExtended, effectsSpec)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !useDark
                isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(
        LocalWaveColors provides animatedExtended,
        LocalWaveStyle provides styleConfig
    ) {
        MaterialExpressiveTheme(
            colorScheme = animatedScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = shapes,
            typography = typography,
            content = content
        )
    }
}

@Composable
private fun animateColorScheme(
    target: ColorScheme,
    spec: androidx.compose.animation.core.FiniteAnimationSpec<Color>
): ColorScheme = target.copy(
    primary = androidx.compose.animation.animateColorAsState(target.primary, spec, label = "primary").value,
    onPrimary = androidx.compose.animation.animateColorAsState(target.onPrimary, spec, label = "onPrimary").value,
    primaryContainer = androidx.compose.animation.animateColorAsState(target.primaryContainer, spec, label = "primaryContainer").value,
    onPrimaryContainer = androidx.compose.animation.animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer").value,
    secondary = androidx.compose.animation.animateColorAsState(target.secondary, spec, label = "secondary").value,
    onSecondary = androidx.compose.animation.animateColorAsState(target.onSecondary, spec, label = "onSecondary").value,
    secondaryContainer = androidx.compose.animation.animateColorAsState(target.secondaryContainer, spec, label = "secondaryContainer").value,
    onSecondaryContainer = androidx.compose.animation.animateColorAsState(target.onSecondaryContainer, spec, label = "onSecondaryContainer").value,
    tertiary = androidx.compose.animation.animateColorAsState(target.tertiary, spec, label = "tertiary").value,
    onTertiary = androidx.compose.animation.animateColorAsState(target.onTertiary, spec, label = "onTertiary").value,
    tertiaryContainer = androidx.compose.animation.animateColorAsState(target.tertiaryContainer, spec, label = "tertiaryContainer").value,
    onTertiaryContainer = androidx.compose.animation.animateColorAsState(target.onTertiaryContainer, spec, label = "onTertiaryContainer").value,
    background = androidx.compose.animation.animateColorAsState(target.background, spec, label = "background").value,
    onBackground = androidx.compose.animation.animateColorAsState(target.onBackground, spec, label = "onBackground").value,
    surface = androidx.compose.animation.animateColorAsState(target.surface, spec, label = "surface").value,
    onSurface = androidx.compose.animation.animateColorAsState(target.onSurface, spec, label = "onSurface").value,
    surfaceVariant = androidx.compose.animation.animateColorAsState(target.surfaceVariant, spec, label = "surfaceVariant").value,
    onSurfaceVariant = androidx.compose.animation.animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVariant").value,
    surfaceContainerLowest = androidx.compose.animation.animateColorAsState(target.surfaceContainerLowest, spec, label = "surfaceLowest").value,
    surfaceContainerLow = androidx.compose.animation.animateColorAsState(target.surfaceContainerLow, spec, label = "surfaceLow").value,
    surfaceContainer = androidx.compose.animation.animateColorAsState(target.surfaceContainer, spec, label = "surfaceContainer").value,
    surfaceContainerHigh = androidx.compose.animation.animateColorAsState(target.surfaceContainerHigh, spec, label = "surfaceHigh").value,
    surfaceContainerHighest = androidx.compose.animation.animateColorAsState(target.surfaceContainerHighest, spec, label = "surfaceHighest").value,
    outline = androidx.compose.animation.animateColorAsState(target.outline, spec, label = "outline").value,
    outlineVariant = androidx.compose.animation.animateColorAsState(target.outlineVariant, spec, label = "outlineVariant").value
)

@Composable
private fun animateExtendedColors(
    target: WavePulseExtendedColors,
    spec: androidx.compose.animation.core.FiniteAnimationSpec<Color>
): WavePulseExtendedColors = WavePulseExtendedColors(
    good = androidx.compose.animation.animateColorAsState(target.good, spec, label = "good").value,
    onGoodContainer = androidx.compose.animation.animateColorAsState(target.onGoodContainer, spec, label = "onGoodContainer").value,
    goodContainer = androidx.compose.animation.animateColorAsState(target.goodContainer, spec, label = "goodContainer").value,
    warn = androidx.compose.animation.animateColorAsState(target.warn, spec, label = "warn").value,
    warnContainer = androidx.compose.animation.animateColorAsState(target.warnContainer, spec, label = "warnContainer").value,
    bad = androidx.compose.animation.animateColorAsState(target.bad, spec, label = "bad").value,
    badContainer = androidx.compose.animation.animateColorAsState(target.badContainer, spec, label = "badContainer").value,
    chartDownload = androidx.compose.animation.animateColorAsState(target.chartDownload, spec, label = "chartDownload").value,
    chartUpload = androidx.compose.animation.animateColorAsState(target.chartUpload, spec, label = "chartUpload").value,
    chartLatency = androidx.compose.animation.animateColorAsState(target.chartLatency, spec, label = "chartLatency").value,
    floatingSurface = androidx.compose.animation.animateColorAsState(target.floatingSurface, spec, label = "floatingSurface").value,
    floatingBorder = androidx.compose.animation.animateColorAsState(target.floatingBorder, spec, label = "floatingBorder").value
)
