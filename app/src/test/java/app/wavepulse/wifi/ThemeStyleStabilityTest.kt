package app.wavepulse.wifi

import app.wavepulse.wifi.model.AppPreferences
import app.wavepulse.wifi.model.ThemeMode
import app.wavepulse.wifi.model.ThemePreset
import app.wavepulse.wifi.model.UiStyle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.math.sqrt

class ThemeStyleStabilityTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun allThemeAndUiStyleCombinationsRoundTripSafely() {
        for (preset in ThemePreset.entries) {
            for (style in UiStyle.entries) {
                for (fx in listOf(false, true)) {
                    val original = AppPreferences(
                        themeMode = ThemeMode.DARK,
                        dynamicColor = false,
                        themePreset = preset,
                        uiStyle = style,
                        scanlinesEnabled = fx,
                        neonBorderGlow = fx,
                        showLiveConsole = fx
                    )
                    val encoded = json.encodeToString(original)
                    val decoded = json.decodeFromString<AppPreferences>(encoded)
                    assertEquals(original, decoded)
                }
            }
        }
    }

    @Test
    fun legacyPreferencesJsonDecodesWithSafeDefaults() {
        val legacyJson = """{"themeMode":"AMOLED","dynamicColor":false}"""
        val decoded = json.decodeFromString<AppPreferences>(legacyJson)
        assertEquals(ThemeMode.AMOLED, decoded.themeMode)
        assertEquals(ThemePreset.DEFAULT, decoded.themePreset)
        assertEquals(UiStyle.EXPRESSIVE, decoded.uiStyle)
        assertEquals(false, decoded.scanlinesEnabled)
        assertEquals(false, decoded.neonBorderGlow)
        assertEquals(false, decoded.showLiveConsole)
    }

    @Test
    fun allThemePresetHexColorsAreOpaque() {
        val alphaMask = 0xFF000000L
        ThemePreset.entries.forEach { preset ->
            assertEquals("${preset.name} swatchHex alpha", alphaMask, preset.swatchHex and alphaMask)
            assertEquals("${preset.name} accentHex alpha", alphaMask, preset.accentHex and alphaMask)
            assertEquals("${preset.name} bgHex alpha", alphaMask, preset.bgHex and alphaMask)
        }
    }

    @Test
    fun criticallyDampedCornerSpringNeverGoesNegative() {
        val w0 = sqrt(1500.0) // Spring.StiffnessMedium
        val transitions = listOf(
            30.0 to 2.0,
            26.0 to 2.0,
            24.0 to 0.0,
            26.0 to 7.0,
            22.0 to 3.0,
            22.0 to 0.0,
            18.0 to 4.5,
            14.0 to 0.0
        )
        for ((start, target) in transitions) {
            val x0 = start - target
            for (step in 0..500) {
                val t = step * 0.001
                val x = target + (x0 + w0 * x0 * t) * exp(-w0 * t)
                assertTrue("Corner went negative ($x) for $start -> $target at t=$t", x >= -1e-9)
            }
        }
    }
}
