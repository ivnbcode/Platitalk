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
    val glassBase: Color,
    val glassBg: Color,
    val glassBgStrong: Color,
    val glassBorder: Color,
    val glassSpecularTop: Color,
    val hairline: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val primaryBg: Color,
    val primaryInk: Color,
    val income: Color,
    val danger: Color,
    val chartPalette: List<Color>
)

fun porcelanaColors(intensity: GlassIntensity): PlatitalkColors = PlatitalkColors(
    isDark = false,
    bgCanvas = Color(0xFFF3F2EE),
    bgCanvasAtmosphereTop = Color(0xFFECEAE3),
    bgCanvasAtmosphereBottom = Color(0xFFE6E4DD),
    glassBase = Color(0xFFFFFFFF),
    glassBg = Color(0xFFFFFFFF).copy(alpha = intensity.lightAlpha),
    glassBgStrong = Color(0xFFFAFAF8).copy(alpha = 0.84f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.85f),
    glassSpecularTop = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    hairline = Color(0xFF111214).copy(alpha = 0.08f),
    inkPrimary = Color(0xFF111214),
    inkSecondary = Color(0xFF666A73),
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

fun grafitoColors(intensity: GlassIntensity): PlatitalkColors = PlatitalkColors(
    isDark = true,
    bgCanvas = Color(0xFF0B0C0E),
    bgCanvasAtmosphereTop = Color(0xFF14161A),
    bgCanvasAtmosphereBottom = Color(0xFF0E1014),
    glassBase = Color(0xFF1C1E24),
    glassBg = Color(0xFF1C1E24).copy(alpha = intensity.darkAlpha),
    glassBgStrong = Color(0xFF16181D).copy(alpha = 0.88f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.11f),
    glassSpecularTop = Color(0xFFFFFFFF).copy(alpha = 0.18f),
    hairline = Color(0xFFFFFFFF).copy(alpha = 0.085f),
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
