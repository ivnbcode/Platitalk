package com.platitalk.app.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.view.Display

data class DisplayEnvironment(
    val smallestScreenWidthDp: Int,
    val maxWindowMinSideDp: Int? = null,
    val isSamsungDex: Boolean = false,
    val isDeskUiMode: Boolean = false,
    val isInMultiWindowMode: Boolean = false,
    val isExternalDisplay: Boolean = false,
    val isPcDevice: Boolean = false
)

/**
 * Keeps Platitalk locked in portrait on standard phones while automatically allowing
 * free rotation and resizing on large screens (tablets, unfolded foldables >= 600dp),
 * Samsung DeX, external desktop displays, PCs/Chromebooks, and multi-window/freeform modes.
 */
object AdaptiveOrientationPolicy {

    const val LARGE_SCREEN_MIN_WIDTH_DP = 600

    fun shouldAllowFreeOrientation(env: DisplayEnvironment): Boolean =
        env.smallestScreenWidthDp >= LARGE_SCREEN_MIN_WIDTH_DP ||
            (env.maxWindowMinSideDp != null && env.maxWindowMinSideDp >= LARGE_SCREEN_MIN_WIDTH_DP) ||
            env.isSamsungDex ||
            env.isDeskUiMode ||
            env.isInMultiWindowMode ||
            env.isExternalDisplay ||
            env.isPcDevice

    fun resolveOrientation(env: DisplayEnvironment): Int =
        if (shouldAllowFreeOrientation(env)) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

    fun applyTo(activity: Activity, config: Configuration = activity.resources.configuration) {
        val env = detectEnvironment(activity, config)
        val targetOrientation = resolveOrientation(env)
        if (activity.requestedOrientation != targetOrientation) {
            runCatching {
                activity.requestedOrientation = targetOrientation
            }
        }
    }

    fun detectEnvironment(activity: Activity, config: Configuration): DisplayEnvironment {
        val isDeskUiMode =
            (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_DESK

        val isSamsungDex = detectSamsungDex(config)

        val currentDisplay: Display? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }
        }.getOrNull()

        val isExternalDisplay = currentDisplay != null &&
            currentDisplay.displayId != Display.DEFAULT_DISPLAY

        val maxWindowMinSideDp: Int? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val bounds = activity.windowManager.maximumWindowMetrics.bounds
                val density = activity.resources.displayMetrics.density.coerceAtLeast(1f)
                val minPx = minOf(bounds.width(), bounds.height())
                (minPx / density).toInt()
            }.getOrNull()
        } else {
            null
        }

        val isPcDevice = runCatching {
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PC)
        }.getOrDefault(false)

        return DisplayEnvironment(
            smallestScreenWidthDp = config.smallestScreenWidthDp,
            maxWindowMinSideDp = maxWindowMinSideDp,
            isSamsungDex = isSamsungDex,
            isDeskUiMode = isDeskUiMode,
            isInMultiWindowMode = activity.isInMultiWindowMode,
            isExternalDisplay = isExternalDisplay,
            isPcDevice = isPcDevice
        )
    }

    private fun detectSamsungDex(config: Configuration): Boolean {
        return runCatching {
            val clazz = config.javaClass
            val enabledConst = clazz.getField("SEM_DESKTOP_MODE_ENABLED").getInt(null)
            val currentValue = clazz.getField("semDesktopModeEnabled").getInt(config)
            currentValue == enabledConst
        }.getOrDefault(false)
    }
}
