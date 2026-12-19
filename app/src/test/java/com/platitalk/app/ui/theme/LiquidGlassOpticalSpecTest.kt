package com.platitalk.app.ui.theme

import com.platitalk.app.domain.model.GlassIntensity
import com.platitalk.app.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassOpticalSpecTest {

    @Test
    fun glassIntensityMatchesIos27OpticalDefaultsAndBounds() {
        val balanced = GlassIntensity.EQUILIBRADO
        assertEquals(3f, balanced.blurDp, 0.01f)
        assertEquals(12f, balanced.overlayBlurDp, 0.01f)
        assertEquals(0.72f, balanced.refractionStrength, 0.01f)

        GlassIntensity.entries.forEach { intensity ->
            assertTrue(
                "Control blur (${intensity.blurDp}) must stay lower than overlay blur (${intensity.overlayBlurDp})",
                intensity.blurDp < intensity.overlayBlurDp
            )
            assertTrue(
                "Chromatic dispersion (${intensity.dispersionStrength}) must remain subtle (<= 0.20)",
                intensity.dispersionStrength in 0f..0.20f
            )
            assertTrue(
                "Refraction (${intensity.refractionStrength}) must be in (0, 1]",
                intensity.refractionStrength > 0f && intensity.refractionStrength <= 1f
            )
        }

        // Ultraclear refracts more crisply than balanced, which refracts more than tinted
        assertTrue(GlassIntensity.SUTIL.refractionStrength > GlassIntensity.EQUILIBRADO.refractionStrength)
        assertTrue(GlassIntensity.EQUILIBRADO.refractionStrength > GlassIntensity.INTENSO.refractionStrength)
    }

    @Test
    fun contentLayerSurfacesStayHighOpacityForTabularLegibility() {
        GlassIntensity.entries.forEach { intensity ->
            val light = porcelanaColors(intensity, reduceTransparency = false)
            val dark = grafitoColors(intensity, reduceTransparency = false)

            assertTrue("Light content surface must be near-opaque", light.contentSurface.alpha >= 0.83f)
            assertTrue("Dark content surface must be near-opaque", dark.contentSurface.alpha >= 0.85f)
            assertTrue("Light functional glass must stay translucent", light.glassBg.alpha <= 0.40f)
            assertTrue("Dark functional glass must stay translucent", dark.glassBg.alpha <= 0.40f)
        }
    }

    @Test
    fun reduceTransparencyOverrideForcesOpaqueSurfacesAcrossAllIntensities() {
        assertFalse(UserPreferences().reduceTransparency)

        GlassIntensity.entries.forEach { intensity ->
            val lightOpaque = porcelanaColors(intensity, reduceTransparency = true)
            val darkOpaque = grafitoColors(intensity, reduceTransparency = true)

            assertEquals(1f, lightOpaque.glassBg.alpha, 0.001f)
            assertEquals(1f, lightOpaque.glassBgStrong.alpha, 0.001f)
            assertEquals(1f, lightOpaque.glassSheetBg.alpha, 0.001f)
            assertEquals(1f, lightOpaque.contentSurface.alpha, 0.001f)

            assertEquals(1f, darkOpaque.glassBg.alpha, 0.001f)
            assertEquals(1f, darkOpaque.glassBgStrong.alpha, 0.001f)
            assertEquals(1f, darkOpaque.glassSheetBg.alpha, 0.001f)
            assertEquals(1f, darkOpaque.contentSurface.alpha, 0.001f)
        }
    }

    @Test
    fun prominentTintPolarityInvertsBetweenPorcelanaAndGrafito() {
        val light = porcelanaColors(GlassIntensity.EQUILIBRADO)
        val dark = grafitoColors(GlassIntensity.EQUILIBRADO)

        val lightPrimaryLuma = 0.2126f * light.primaryBg.red + 0.7152f * light.primaryBg.green + 0.0722f * light.primaryBg.blue
        val darkPrimaryLuma = 0.2126f * dark.primaryBg.red + 0.7152f * dark.primaryBg.green + 0.0722f * dark.primaryBg.blue
        val lightInkLuma = 0.2126f * light.primaryInk.red + 0.7152f * light.primaryInk.green + 0.0722f * light.primaryInk.blue
        val darkInkLuma = 0.2126f * dark.primaryInk.red + 0.7152f * dark.primaryInk.green + 0.0722f * dark.primaryInk.blue

        // In Porcelana (light), prominent mic orb is dark glass with bright icon
        assertTrue("Porcelana prominent glass tint must be dark", lightPrimaryLuma < 0.2f)
        assertTrue("Porcelana prominent mic icon must be light", lightInkLuma > 0.8f)

        // In Grafito (dark), prominent mic orb is light glass with dark icon
        assertTrue("Grafito prominent glass tint must be light", darkPrimaryLuma > 0.8f)
        assertTrue("Grafito prominent mic icon must be dark", darkInkLuma < 0.2f)
    }
}
