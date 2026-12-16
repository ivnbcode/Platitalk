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
    val glassSpecularBright: Color,
    val glassSpecularMid: Color,
    val glassSpecularBottom: Color,
    val glassInnerSheen: Color,
    val glassShadow: Color,
    val hairline: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val primaryBg: Color,
    val primaryInk: Color,
    val income: Color,
    val danger: Color,
    val chartPalette: List<Color>
)

fun porcelanaColors(intensity: GlassIntensity): PlatitalkColors {
    val s = intensity.specularStrength
    return PlatitalkColors(
        isDark = false,
        bgCanvas = Color(0xFFECEAE3),
        bgCanvasAtmosphereTop = Color(0xFFE3E2DA),
        bgCanvasAtmosphereBottom = Color(0xFFDCD9D0),
        atmosphereLightPrimary = Color(0xFFFFFFFF).copy(alpha = 0.94f),
        atmosphereLightSecondary = Color(0xFFC2CBD8).copy(alpha = 0.72f),
        atmosphereLightTertiary = Color(0xFFD5CBB8).copy(alpha = 0.66f),
        glassBase = Color(0xFFFFFFFF),
        glassBg = Color(0xFFFFFFFF).copy(alpha = intensity.lightAlpha),
        glassBgStrong = Color(0xFFFCFCFA).copy(alpha = (intensity.lightAlpha + 0.22f).coerceAtMost(0.72f)),
        glassLensBg = Color(0xFFFFFFFF).copy(alpha = (intensity.lightAlpha + 0.24f).coerceIn(0.42f, 0.66f)),
        glassSheetBg = Color(0xFFFAFAF7).copy(alpha = (intensity.lightAlpha + 0.44f).coerceIn(0.64f, 0.84f)),
        glassSheetScrim = Color(0xFF111214).copy(alpha = 0.22f),
        glassBorder = Color(0xFFFFFFFF).copy(alpha = (0.88f * s).coerceAtMost(1f)),
        glassSpecularBright = Color(0xFFFFFFFF).copy(alpha = (1.0f * s).coerceAtMost(1f)),
        glassSpecularMid = Color(0xFFFFFFFF).copy(alpha = (0.48f * s).coerceAtMost(1f)),
        glassSpecularBottom = Color(0xFFFFFFFF).copy(alpha = (0.82f * s).coerceAtMost(1f)),
        glassInnerSheen = Color(0xFFFFFFFF).copy(alpha = (0.44f * s).coerceAtMost(1f)),
        glassShadow = Color(0xFF111214).copy(alpha = 0.09f),
        hairline = Color(0xFF111214).copy(alpha = 0.085f),
        inkPrimary = Color(0xFF111214),
        inkSecondary = Color(0xFF5D616A),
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

fun grafitoColors(intensity: GlassIntensity): PlatitalkColors {
    val s = intensity.specularStrength
    return PlatitalkColors(
        isDark = true,
        bgCanvas = Color(0xFF08090C),
        bgCanvasAtmosphereTop = Color(0xFF131720),
        bgCanvasAtmosphereBottom = Color(0xFF0C0E13),
        atmosphereLightPrimary = Color(0xFF364054).copy(alpha = 0.70f),
        atmosphereLightSecondary = Color(0xFF282E3B).copy(alpha = 0.62f),
        atmosphereLightTertiary = Color(0xFF312B23).copy(alpha = 0.50f),
        glassBase = Color(0xFF1E222C),
        glassBg = Color(0xFF1B1F29).copy(alpha = intensity.darkAlpha),
        glassBgStrong = Color(0xFF171A23).copy(alpha = (intensity.darkAlpha + 0.24f).coerceAtMost(0.74f)),
        glassLensBg = Color(0xFF282D3A).copy(alpha = (intensity.darkAlpha + 0.14f).coerceIn(0.32f, 0.56f)),
        glassSheetBg = Color(0xFF14171F).copy(alpha = (intensity.darkAlpha + 0.48f).coerceIn(0.68f, 0.86f)),
        glassSheetScrim = Color(0xFF000000).copy(alpha = 0.42f),
        glassBorder = Color(0xFFFFFFFF).copy(alpha = (0.20f * s).coerceAtMost(1f)),
        glassSpecularBright = Color(0xFFFFFFFF).copy(alpha = (0.42f * s).coerceAtMost(1f)),
        glassSpecularMid = Color(0xFFFFFFFF).copy(alpha = (0.12f * s).coerceAtMost(1f)),
        glassSpecularBottom = Color(0xFFFFFFFF).copy(alpha = (0.24f * s).coerceAtMost(1f)),
        glassInnerSheen = Color(0xFFFFFFFF).copy(alpha = (0.15f * s).coerceAtMost(1f)),
        glassShadow = Color(0xFF000000).copy(alpha = 0.46f),
        hairline = Color(0xFFFFFFFF).copy(alpha = 0.095f),
        inkPrimary = Color(0xFFF4F4F6),
        inkSecondary = Color(0xFF9EA3AC),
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
