package com.platitalk.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.platitalk.app.domain.model.GlassIntensity

@Immutable
data class PlatitalkColors(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgCanvasAtmosphereTop: Color,
    val bgCanvasAtmosphereBottom: Color,
    val atmosphereLightPrimary: Color,
    val atmosphereLightSecondary: Color,
    val atmosphereLightTertiary: Color,
    val glassBase: Color,
    val glassBg: Color,
    val glassBgStrong: Color,
    val glassLensBg: Color,
    val glassSheetBg: Color,
    val glassSheetScrim: Color,
    val glassBorder: Color,
    val glassDarkRim: Color,
    val glassSpecularBright: Color,
    val glassSpecularMid: Color,
    val glassSpecularBottom: Color,
    val glassInnerSheen: Color,
    val glassInnerGlow: Color,
    val glassShadow: Color,
    val glassSolidBg: Color,
    val contentSurface: Color,
    val contentSurfaceBorder: Color,
    val embeddedTrackBg: Color,
    val scrollEdgeScrim: Color,
    val hairline: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val primaryBg: Color,
    val primaryInk: Color,
    val income: Color,
    val danger: Color,
    val chartPalette: List<Color>
)

fun porcelanaColors(
    intensity: GlassIntensity,
    reduceTransparency: Boolean = false
): PlatitalkColors {
    val s = intensity.specularStrength
    val solidSurface = Color(0xFFFDFCFA)
    val contentAlpha = if (reduceTransparency) 1f else when (intensity) {
        GlassIntensity.SUTIL -> 0.84f
        GlassIntensity.EQUILIBRADO -> 0.89f
        GlassIntensity.INTENSO -> 0.94f
    }
    return PlatitalkColors(
        isDark = false,
        bgCanvas = Color(0xFFEAE7DF),
        bgCanvasAtmosphereTop = Color(0xFFDFDDD4),
        bgCanvasAtmosphereBottom = Color(0xFFD5D1C7),
        atmosphereLightPrimary = Color(0xFFFFFFFF).copy(alpha = 0.98f),
        atmosphereLightSecondary = Color(0xFFB5C2D3).copy(alpha = 0.78f),
        atmosphereLightTertiary = Color(0xFFCCBFA8).copy(alpha = 0.74f),
        glassBase = Color(0xFFFFFFFF),
        glassBg = if (reduceTransparency) solidSurface else Color(0xFFFFFFFF).copy(alpha = intensity.lightAlpha),
        glassBgStrong = if (reduceTransparency) {
            solidSurface
        } else {
            Color(0xFFFCFCFA).copy(alpha = (intensity.lightAlpha + 0.18f).coerceAtMost(0.62f))
        },
        glassLensBg = if (reduceTransparency) {
            Color(0xFFEBE8E1)
        } else {
            Color(0xFFFFFFFF).copy(alpha = (intensity.lightAlpha + 0.14f).coerceIn(0.22f, 0.48f))
        },
        glassSheetBg = if (reduceTransparency) {
            solidSurface
        } else {
            Color(0xFFFAFAF7).copy(alpha = (intensity.lightAlpha + 0.54f).coerceIn(0.76f, 0.92f))
        },
        glassSheetScrim = Color(0xFF111214).copy(alpha = 0.22f),
        glassBorder = if (reduceTransparency) {
            Color(0xFF111214).copy(alpha = 0.20f)
        } else {
            Color(0xFFFFFFFF).copy(alpha = (0.94f * s).coerceAtMost(1f))
        },
        glassDarkRim = Color(0xFF111214).copy(alpha = if (reduceTransparency) 0.22f else 0.11f),
        glassSpecularBright = Color(0xFFFFFFFF).copy(alpha = (1.0f * s).coerceAtMost(1f)),
        glassSpecularMid = Color(0xFFFFFFFF).copy(alpha = (0.50f * s).coerceAtMost(1f)),
        glassSpecularBottom = Color(0xFFFFFFFF).copy(alpha = (0.78f * s).coerceAtMost(1f)),
        glassInnerSheen = Color(0xFFFFFFFF).copy(alpha = (0.44f * s).coerceAtMost(1f)),
        glassInnerGlow = Color(0xFFFFFFFF).copy(alpha = 0.42f),
        glassShadow = Color(0xFF111214).copy(alpha = if (reduceTransparency) 0.10f else 0.12f),
        glassSolidBg = solidSurface,
        contentSurface = Color(0xFFFBFAF7).copy(alpha = contentAlpha),
        contentSurfaceBorder = Color(0xFF111214).copy(alpha = if (reduceTransparency) 0.18f else 0.075f),
        embeddedTrackBg = Color(0xFF111214).copy(alpha = if (reduceTransparency) 0.08f else 0.055f),
        scrollEdgeScrim = Color(0xFFE5E1D8),
        hairline = Color(0xFF111214).copy(alpha = if (reduceTransparency) 0.14f else 0.085f),
        inkPrimary = Color(0xFF111214),
        inkSecondary = if (reduceTransparency) Color(0xFF454952) else Color(0xFF565A63),
        primaryBg = Color(0xFF141518),
        primaryInk = Color(0xFFF4F4F6),
        income = Color(0xFF15803D),
        danger = Color(0xFFC8372D),
        chartPalette = listOf(
            Color(0xFF1C1E24),
            Color(0xFF4A6580),
            Color(0xFF7D8590),
            Color(0xFFA68A6D),
            Color(0xFF6D7F73),
            Color(0xFFB8BEC8)
        )
    )
}

fun grafitoColors(
    intensity: GlassIntensity,
    reduceTransparency: Boolean = false
): PlatitalkColors {
    val s = intensity.specularStrength
    val solidSurface = Color(0xFF171B24)
    val contentAlpha = if (reduceTransparency) 1f else when (intensity) {
        GlassIntensity.SUTIL -> 0.86f
        GlassIntensity.EQUILIBRADO -> 0.90f
        GlassIntensity.INTENSO -> 0.95f
    }
    return PlatitalkColors(
        isDark = true,
        bgCanvas = Color(0xFF07080B),
        bgCanvasAtmosphereTop = Color(0xFF161B26),
        bgCanvasAtmosphereBottom = Color(0xFF0B0E14),
        atmosphereLightPrimary = Color(0xFF435068).copy(alpha = 0.78f),
        atmosphereLightSecondary = Color(0xFF2E3747).copy(alpha = 0.70f),
        atmosphereLightTertiary = Color(0xFF3C3429).copy(alpha = 0.58f),
        glassBase = Color(0xFF1E222C),
        glassBg = if (reduceTransparency) solidSurface else Color(0xFF1B1F29).copy(alpha = intensity.darkAlpha),
        glassBgStrong = if (reduceTransparency) {
            solidSurface
        } else {
            Color(0xFF171A23).copy(alpha = (intensity.darkAlpha + 0.20f).coerceAtMost(0.64f))
        },
        glassLensBg = if (reduceTransparency) {
            Color(0xFF2B3140)
        } else {
            Color(0xFF2B3140).copy(alpha = (intensity.darkAlpha + 0.10f).coerceIn(0.20f, 0.44f))
        },
        glassSheetBg = if (reduceTransparency) {
            solidSurface
        } else {
            Color(0xFF14171F).copy(alpha = (intensity.darkAlpha + 0.56f).coerceIn(0.78f, 0.93f))
        },
        glassSheetScrim = Color(0xFF000000).copy(alpha = 0.40f),
        glassBorder = if (reduceTransparency) {
            Color(0xFFFFFFFF).copy(alpha = 0.24f)
        } else {
            Color(0xFFFFFFFF).copy(alpha = (0.28f * s).coerceAtMost(1f))
        },
        glassDarkRim = Color(0xFF000000).copy(alpha = if (reduceTransparency) 0.52f else 0.42f),
        glassSpecularBright = Color(0xFFFFFFFF).copy(alpha = (0.56f * s).coerceAtMost(1f)),
        glassSpecularMid = Color(0xFFFFFFFF).copy(alpha = (0.18f * s).coerceAtMost(1f)),
        glassSpecularBottom = Color(0xFFFFFFFF).copy(alpha = (0.34f * s).coerceAtMost(1f)),
        glassInnerSheen = Color(0xFFFFFFFF).copy(alpha = (0.18f * s).coerceAtMost(1f)),
        glassInnerGlow = Color(0xFFFFFFFF).copy(alpha = 0.22f),
        glassShadow = Color(0xFF000000).copy(alpha = 0.46f),
        glassSolidBg = solidSurface,
        contentSurface = Color(0xFF141821).copy(alpha = contentAlpha),
        contentSurfaceBorder = Color(0xFFFFFFFF).copy(alpha = if (reduceTransparency) 0.20f else 0.095f),
        embeddedTrackBg = Color(0xFFFFFFFF).copy(alpha = if (reduceTransparency) 0.11f else 0.075f),
        scrollEdgeScrim = Color(0xFF090B10),
        hairline = Color(0xFFFFFFFF).copy(alpha = if (reduceTransparency) 0.16f else 0.095f),
        inkPrimary = Color(0xFFF4F4F6),
        inkSecondary = if (reduceTransparency) Color(0xFFB5BAC4) else Color(0xFFA2A7B0),
        primaryBg = Color(0xFFF4F4F6),
        primaryInk = Color(0xFF111214),
        income = Color(0xFF4ADE80),
        danger = Color(0xFFF87171),
        chartPalette = listOf(
            Color(0xFFE4E6EB),
            Color(0xFF8FA9C4),
            Color(0xFF9DA4B0),
            Color(0xFFC8B29B),
            Color(0xFF95AD9D),
            Color(0xFF636873)
        )
    )
}
