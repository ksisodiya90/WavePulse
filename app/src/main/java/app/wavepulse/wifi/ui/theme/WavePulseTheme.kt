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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.wavepulse.wifi.model.ThemeMode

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

val LocalWaveColors = staticCompositionLocalOf { LightExtendedColors }

// Vibrant expressive fallback palette inspired by oceanic teal, electric indigo, and mint
private val ExpressiveLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF006879),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA9EEFF),
    onPrimaryContainer = Color(0xFF003B46), // tone 30 for M3 Expressive contrast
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

val WavePulseTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 52.sp,
        lineHeight = 56.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.15.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.35.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WavePulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val useAmoled = themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> ExpressiveDarkColors
        else -> ExpressiveLightColors
    }

    val colorScheme = if (useAmoled) baseScheme.toAmoled() else baseScheme
    val extendedColors = when {
        useAmoled -> AmoledExtendedColors
        useDark -> DarkExtendedColors
        else -> LightExtendedColors
    }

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

    CompositionLocalProvider(LocalWaveColors provides extendedColors) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = WavePulseShapes,
            typography = WavePulseTypography,
            content = content
        )
    }
}
