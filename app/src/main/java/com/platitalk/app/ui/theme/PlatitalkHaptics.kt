package com.platitalk.app.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

/**
 * Taptic-style tactile haptic feedback controller for Platitalk.
 *
 * Uses Android 11+ (API 30+) linear resonant actuator (LRA) primitives via
 * [VibrationEffect.Composition] for ultra-crisp micro-ticks when supported,
 * and gracefully falls back to [View.performHapticFeedback] on all devices.
 * Always respects both Platitalk's Settings toggle and Android's system touch-vibration setting.
 */
open class PlatitalkHaptics private constructor(
    private val view: View?,
    private val enabled: Boolean
) {
    private val vibrator: Vibrator? = view?.context?.let { resolveVibrator(it) }
    private val hasAmplitudeControl: Boolean
    private val supportsTick: Boolean
    private val supportsClick: Boolean

    private var lastVoicePulseAtMs: Long = 0L

    init {
        val vib = vibrator
        hasAmplitudeControl = vib?.let {
            runCatching { it.hasAmplitudeControl() }.getOrDefault(false)
        } ?: false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vib != null) {
            supportsTick = runCatching {
                vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
            }.getOrDefault(false)
            supportsClick = runCatching {
                vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
            }.getOrDefault(false)
        } else {
            supportsTick = false
            supportsClick = false
        }
    }

    /** Crisp subtle tick for segmented controls, category chips, month navigation, and chart taps. */
    open fun tick() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.58f)
            }
        } else {
            vibrateFallback(
                durationMs = 12L,
                amplitude = 140,
                predefined = VibrationEffect.EFFECT_TICK,
                viewConstant = HapticFeedbackConstants.CLOCK_TICK
            )
        }
    }

    /** Clean, perceptible tap for dock navigation, Settings button, and opening transaction rows. */
    open fun navClick() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.62f)
            }
        } else {
            vibrateFallback(
                durationMs = 15L,
                amplitude = 165,
                predefined = VibrationEffect.EFFECT_CLICK,
                viewConstant = HapticFeedbackConstants.CONTEXT_CLICK
            )
        }
    }

    /** Short mechanical click for switches and toggles. */
    open fun toggle() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f)
            }
        } else {
            vibrateFallback(
                durationMs = 18L,
                amplitude = 185,
                predefined = VibrationEffect.EFFECT_CLICK,
                viewConstant = HapticFeedbackConstants.CONTEXT_CLICK
            )
        }
    }

    /** Ascending double-tap when the voice orb opens or the microphone starts listening. */
    open fun voiceStart() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTick && supportsClick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.55f)
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.82f, 38)
            }
        } else {
            vibrateWaveformFallback(
                timings = longArrayOf(0L, 12L, 38L, 20L),
                amplitudes = intArrayOf(0, 140, 0, 200),
                viewConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.GESTURE_START
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
            )
        }
    }

    /**
     * Organic micro-pulse fired as voice words arrive (throttled to >= 135 ms so the phone
     * feels alive and responsive without buzzing continuously).
     */
    open fun voicePulse() {
        if (!canVibrate()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastVoicePulseAtMs < VOICE_PULSE_MIN_INTERVAL_MS) return
        lastVoicePulseAtMs = now

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.42f)
            }
        } else {
            vibrateFallback(
                durationMs = 10L,
                amplitude = 120,
                predefined = VibrationEffect.EFFECT_TICK,
                viewConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    HapticFeedbackConstants.TEXT_HANDLE_MOVE
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
            )
        }
    }

    /** Crisp iOS-style double-pulse confirmation when saving a transaction, subscription, or CSV. */
    open fun success() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f)
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.95f, 60)
            }
        } else {
            vibrateWaveformFallback(
                timings = longArrayOf(0L, 16L, 60L, 24L),
                amplitudes = intArrayOf(0, 175, 0, 225),
                viewConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.CONTEXT_CLICK
                }
            )
        }
    }

    /** Dry firm double-pulse when deleting a record or encountering an invalid input/error. */
    open fun warning() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClick && supportsTick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.88f)
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.70f, 55)
            }
        } else {
            vibrateWaveformFallback(
                timings = longArrayOf(0L, 22L, 55L, 18L),
                amplitudes = intArrayOf(0, 215, 0, 170),
                viewConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
            )
        }
    }

    private fun canVibrate(): Boolean = enabled && (vibrator != null || view != null)

    @SuppressLint("MissingPermission")
    private inline fun vibrateComposition(block: VibrationEffect.Composition.() -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val vib = vibrator ?: return
        runCatching {
            val effect = VibrationEffect.startComposition().apply(block).compose()
            vib.vibrate(effect)
        }
    }

    @SuppressLint("MissingPermission")
    private fun vibrateFallback(
        durationMs: Long,
        amplitude: Int,
        predefined: Int,
        viewConstant: Int
    ) {
        val vib = vibrator
        if (vib != null) {
            val dispatched = runCatching {
                val effect = when {
                    hasAmplitudeControl -> VibrationEffect.createOneShot(durationMs, amplitude)
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> VibrationEffect.createPredefined(predefined)
                    else -> VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vib.vibrate(effect)
                true
            }.getOrDefault(false)
            if (dispatched) return
        }
        performViewHaptic(viewConstant)
    }

    @SuppressLint("MissingPermission")
    private fun vibrateWaveformFallback(
        timings: LongArray,
        amplitudes: IntArray,
        viewConstant: Int
    ) {
        val vib = vibrator
        if (vib != null) {
            val dispatched = runCatching {
                val effect = if (hasAmplitudeControl) {
                    VibrationEffect.createWaveform(timings, amplitudes, -1)
                } else {
                    VibrationEffect.createWaveform(timings, -1)
                }
                vib.vibrate(effect)
                true
            }.getOrDefault(false)
            if (dispatched) return
        }
        performViewHaptic(viewConstant)
    }

    private fun performViewHaptic(constant: Int) {
        runCatching {
            view?.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
        }
    }

    companion object {
        private const val VOICE_PULSE_MIN_INTERVAL_MS = 135L

        val NoOp: PlatitalkHaptics = PlatitalkHaptics(view = null, enabled = false)

        fun create(view: View, enabled: Boolean): PlatitalkHaptics =
            PlatitalkHaptics(view = view, enabled = enabled)

        private fun resolveVibrator(context: Context): Vibrator? = runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vib?.takeIf { it.hasVibrator() }
        }.getOrNull()
    }
}

val LocalPlatitalkHaptics = staticCompositionLocalOf<PlatitalkHaptics> { PlatitalkHaptics.NoOp }

@Composable
fun rememberPlatitalkHaptics(enabled: Boolean): PlatitalkHaptics {
    val view = LocalView.current
    return remember(view, enabled) { PlatitalkHaptics.create(view = view, enabled = enabled) }
}
