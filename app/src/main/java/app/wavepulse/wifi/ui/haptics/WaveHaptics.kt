package app.wavepulse.wifi.ui.haptics

import android.content.Context
import android.os.Build
import android.os.CombinedVibration
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import app.wavepulse.wifi.model.HapticIntensity

/**
 * Tactile feedback engine tailored to Material 3 Expressive interactions.
 * Falls back safely on devices/emulators without vibration motors.
 */
class WaveHaptics(
    private val context: Context,
    private val view: View,
    val intensity: HapticIntensity
) {
    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private val hasMotor: Boolean
        get() = try {
            vibrator?.hasVibrator() == true
        } catch (_: Exception) {
            false
        }

    fun navSelect() {
        when (intensity) {
            HapticIntensity.OFF -> Unit
            HapticIntensity.SUBTLE -> viewTick()
            HapticIntensity.EXPRESSIVE -> {
                if (!playPredefined(VibrationEffect.EFFECT_CLICK)) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
        }
    }

    fun tap() {
        when (intensity) {
            HapticIntensity.OFF -> Unit
            HapticIntensity.SUBTLE -> viewTick()
            HapticIntensity.EXPRESSIVE -> {
                if (!playPredefined(VibrationEffect.EFFECT_TICK)) {
                    viewTick()
                }
            }
        }
    }

    fun sliderDetent() {
        when (intensity) {
            HapticIntensity.OFF -> Unit
            HapticIntensity.SUBTLE -> viewTick()
            HapticIntensity.EXPRESSIVE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMotor) {
                    runCatching {
                        val comp = VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f)
                            .compose()
                        vibrator?.vibrate(comp)
                    }.onFailure { viewTick() }
                } else {
                    viewTick()
                }
            }
        }
    }

    fun toggle(enabled: Boolean) {
        when (intensity) {
            HapticIntensity.OFF -> Unit
            HapticIntensity.SUBTLE -> viewTick()
            HapticIntensity.EXPRESSIVE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMotor) {
                    runCatching {
                        val comp = VibrationEffect.startComposition()
                            .addPrimitive(
                                if (enabled) VibrationEffect.Composition.PRIMITIVE_CLICK
                                else VibrationEffect.Composition.PRIMITIVE_TICK,
                                if (enabled) 0.75f else 0.45f
                            )
                            .compose()
                        vibrator?.vibrate(comp)
                    }.onFailure { viewTick() }
                } else {
                    playPredefined(if (enabled) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK)
                }
            }
        }
    }

    fun success() {
        when (intensity) {
            HapticIntensity.OFF -> Unit
            HapticIntensity.SUBTLE -> viewConfirm()
            HapticIntensity.EXPRESSIVE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMotor) {
                    runCatching {
                        val comp = VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.5f)
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 55)
                            .compose()
                        vibrator?.vibrate(comp)
                    }.onFailure { viewConfirm() }
                } else {
                    if (!playPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)) viewConfirm()
                }
            }
        }
    }

    fun blockOrAlert() {
        when (intensity) {
            HapticIntensity.OFF -> Unit
            HapticIntensity.SUBTLE -> viewReject()
            HapticIntensity.EXPRESSIVE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMotor) {
                    runCatching {
                        val comp = VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.85f)
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.6f, 90)
                            .compose()
                        vibrator?.vibrate(comp)
                    }.onFailure { viewReject() }
                } else {
                    if (!playPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)) viewReject()
                }
            }
        }
    }

    fun pulseWave() {
        when (intensity) {
            HapticIntensity.OFF -> Unit
            HapticIntensity.SUBTLE -> viewTick()
            HapticIntensity.EXPRESSIVE -> {
                if (hasMotor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching {
                        val timings = longArrayOf(0, 18, 45, 28, 40, 42)
                        val amps = intArrayOf(0, 90, 0, 145, 0, 220)
                        val effect = VibrationEffect.createWaveform(timings, amps, -1)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                            manager?.vibrate(CombinedVibration.createParallel(effect))
                        } else {
                            vibrator?.vibrate(effect)
                        }
                    }.onFailure { viewConfirm() }
                } else {
                    viewConfirm()
                }
            }
        }
    }

    private fun playPredefined(effectId: Int): Boolean {
        if (!hasMotor || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            vibrator?.vibrate(VibrationEffect.createPredefined(effectId))
            true
        }.getOrDefault(false)
    }

    private fun viewTick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun viewConfirm() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    private fun viewReject() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }
}

val LocalWaveHaptics = staticCompositionLocalOf<WaveHaptics> {
    error("LocalWaveHaptics not provided")
}

@Composable
fun rememberWaveHaptics(intensity: HapticIntensity): WaveHaptics {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view, intensity) {
        WaveHaptics(context, view, intensity)
    }
}
