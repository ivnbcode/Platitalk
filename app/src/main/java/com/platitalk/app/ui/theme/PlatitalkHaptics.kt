package com.platitalk.app.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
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
    private val supportsLowTick: Boolean
    private val supportsTick: Boolean
    private val supportsClick: Boolean

    private var lastVoicePulseAtMs: Long = 0L

    init {
        val vib = vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vib != null) {
            supportsLowTick = runCatching {
                vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
            }.getOrDefault(false)
            supportsTick = runCatching {
                vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
            }.getOrDefault(false)
            supportsClick = runCatching {
                vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
            }.getOrDefault(false)
        } else {
            supportsLowTick = false
            supportsTick = false
            supportsClick = false
        }
    }

    /** Ultra-subtle crystalline tick for segmented controls, category chips, and chart taps. */
    open fun tick() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsLowTick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.28f)
            }
        } else {
            performViewHaptic(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    /** Clean, light tap for dock navigation, Settings button, and opening transaction rows. */
    open fun navClick() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.42f)
            }
        } else {
            performViewHaptic(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    /** Short mechanical click for switches and toggles. */
    open fun toggle() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.48f)
            }
        } else {
            performViewHaptic(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    /** Subtle ascending double-tap when the voice orb opens or the microphone starts listening. */
    open fun voiceStart() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsLowTick && supportsClick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.35f)
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.55f, 35)
            }
        } else {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.GESTURE_START
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            performViewHaptic(constant)
        }
    }

    /**
     * Organic micro-pulse fired as voice words arrive (throttled to >= 180 ms so the phone
     * feels alive without buzzing continuously).
     */
    open fun voicePulse() {
        if (!canVibrate()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastVoicePulseAtMs < VOICE_PULSE_MIN_INTERVAL_MS) return
        lastVoicePulseAtMs = now

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsLowTick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.20f)
            }
        } else {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            performViewHaptic(constant)
        }
    }

    /** Crisp iOS-style double-pulse confirmation when saving a transaction, subscription, or CSV. */
    open fun success() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClick && supportsTick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.45f)
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.72f, 55)
            }
        } else {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
            performViewHaptic(constant)
        }
    }

    /** Dry firm double-pulse when deleting a record or encountering an invalid input/error. */
    open fun warning() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClick && supportsLowTick) {
            vibrateComposition {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.60f)
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.45f, 45)
            }
        } else {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            performViewHaptic(constant)
        }
    }

    private fun canVibrate(): Boolean {
        val v = view ?: return false
        if (!enabled) return false
        return runCatching {
            Settings.System.getInt(
                v.context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) != 0
        }.getOrDefault(true)
    }

    @SuppressLint("MissingPermission")
    private inline fun vibrateComposition(block: VibrationEffect.Composition.() -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val vib = vibrator ?: return
        runCatching {
            val effect = VibrationEffect.startComposition().apply(block).compose()
            vib.vibrate(effect)
        }
    }

    private fun performViewHaptic(constant: Int) {
        runCatching {
            view?.performHapticFeedback(constant)
        }
    }

    companion object {
        private const val VOICE_PULSE_MIN_INTERVAL_MS = 180L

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
