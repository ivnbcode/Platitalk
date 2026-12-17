package com.platitalk.app.ui

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveOrientationPolicyTest {

    @Test
    fun locksPortraitOnStandardPhone() {
        val phoneEnv = DisplayEnvironment(
            smallestScreenWidthDp = 392,
            maxWindowMinSideDp = 392,
            isSamsungDex = false,
            isDeskUiMode = false,
            isInMultiWindowMode = false,
            isExternalDisplay = false,
            isPcDevice = false
        )
        assertFalse(AdaptiveOrientationPolicy.shouldAllowFreeOrientation(phoneEnv))
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            AdaptiveOrientationPolicy.resolveOrientation(phoneEnv)
        )
    }

    @Test
    fun allowsFreeOrientationOnLargeScreenTabletOrUnfoldedFoldable() {
        val tabletEnv = DisplayEnvironment(smallestScreenWidthDp = 600)
        assertTrue(AdaptiveOrientationPolicy.shouldAllowFreeOrientation(tabletEnv))
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            AdaptiveOrientationPolicy.resolveOrientation(tabletEnv)
        )

        val unfoldedFoldableEnv = DisplayEnvironment(
            smallestScreenWidthDp = 412,
            maxWindowMinSideDp = 674
        )
        assertTrue(AdaptiveOrientationPolicy.shouldAllowFreeOrientation(unfoldedFoldableEnv))
    }

    @Test
    fun allowsFreeOrientationInSamsungDexDeskModeExternalDisplayAndMultiWindow() {
        assertTrue(
            AdaptiveOrientationPolicy.shouldAllowFreeOrientation(
                DisplayEnvironment(smallestScreenWidthDp = 390, isSamsungDex = true)
            )
        )
        assertTrue(
            AdaptiveOrientationPolicy.shouldAllowFreeOrientation(
                DisplayEnvironment(smallestScreenWidthDp = 390, isDeskUiMode = true)
            )
        )
        assertTrue(
            AdaptiveOrientationPolicy.shouldAllowFreeOrientation(
                DisplayEnvironment(smallestScreenWidthDp = 390, isExternalDisplay = true)
            )
        )
        assertTrue(
            AdaptiveOrientationPolicy.shouldAllowFreeOrientation(
                DisplayEnvironment(smallestScreenWidthDp = 390, isInMultiWindowMode = true)
            )
        )
        assertTrue(
            AdaptiveOrientationPolicy.shouldAllowFreeOrientation(
                DisplayEnvironment(smallestScreenWidthDp = 390, isPcDevice = true)
            )
        )
    }
}
