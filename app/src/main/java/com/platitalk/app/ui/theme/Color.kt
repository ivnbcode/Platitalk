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
        bgCanvas = Color(0xFFEFEEE9),
        bgCanvasAtmosphereTop = Color(0xFFE7E6DF),
        bgCanvasAtmosphereBottom = Color(0xFFE2E0D8),
        atmosphereLightPrimary = Color(0xFFFFFFFF).copy(alpha = 0.85f),
        atmosphereLightSecondary = Color(0xFFCFD6E0).copy(alpha = 0.62f),
        atmosphereLightTertiary = Color(0xFFDDD5C7).copy(alpha = 0.56f),
        glassBase = Color(0xFFFFFFFF),
        glassBg = Color(0xFFFFFFFF).copy(alpha = intensity.lightAlpha),
        glassBgStrong = Color(0xFFFCFCFA).copy(alpha = (intensity.lightAlpha + 0.34f).coerceAtMost(0.88f)),
        glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.85f * s),
        glassSpecularBright = Color(0xFFFFFFFF).copy(alpha = 0.98f * s),
        glassSpecularMid = Color(0xFFFFFFFF).copy(alpha = 0.42f * s),
        glassSpecularBottom = Color(0xFFFFFFFF).copy(alpha = 0.78f * s),
        glassInnerSheen = Color(0xFFFFFFFF).copy(alpha = 0.38f * s),
        glassShadow = Color(0xFF111214).copy(alpha = 0.08f),
        hairline = Color(0xFF111214).copy(alpha = 0.085f),
        inkPrimary = Color(0xFF111214),
        inkSecondary = Color(0xFF636770),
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
        bgCanvas = Color(0xFF0A0B0D),
        bgCanvasAtmosphereTop = Color(0xFF121419),
        bgCanvasAtmosphereBottom = Color(0xFF0D0E12),
        atmosphereLightPrimary = Color(0xFF2B3240).copy(alpha = 0.58f),
        atmosphereLightSecondary = Color(0xFF232730).copy(alpha = 0.50f),
        atmosphereLightTertiary = Color(0xFF292520).copy(alpha = 0.40f),
        glassBase = Color(0xFF1E2028),
        glassBg = Color(0xFF1C1F27).copy(alpha = intensity.darkAlpha),
        glassBgStrong = Color(0xFF171920).copy(alpha = (intensity.darkAlpha + 0.36f).coerceAtMost(0.88f)),
        glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.16f * s),
        glassSpecularBright = Color(0xFFFFFFFF).copy(alpha = 0.34f * s),
        glassSpecularMid = Color(0xFFFFFFFF).copy(alpha = 0.09f * s),
        glassSpecularBottom = Color(0xFFFFFFFF).copy(alpha = 0.18f * s),
        glassInnerSheen = Color(0xFFFFFFFF).copy(alpha = 0.11f * s),
        glassShadow = Color(0xFF000000).copy(alpha = 0.42f),
        hairline = Color(0xFFFFFFFF).copy(alpha = 0.09f),
        inkPrimary = Color(0xFFF4F4F6),
        inkSecondary = Color(0xFF9A9FA8),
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
