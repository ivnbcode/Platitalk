package com.platitalk.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Applies the Apple Liquid Glass minimalist surface using Haze real-time RenderEffect blur
 * (Android 12+) and smooth translucent fallback (Android 8–11), framed by a 1.dp specular border.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    hazeStateOverride: HazeState? = null
): Modifier = composed {
    val colors = PlatitalkTheme.colors
    val intensity = PlatitalkTheme.glassIntensity
    val hazeState = hazeStateOverride ?: LocalHazeState.current

    val fillColor = if (strong) colors.glassBgStrong else colors.glassBg
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            colors.glassSpecularTop,
            colors.glassBorder,
            colors.glassBorder.copy(alpha = colors.glassBorder.alpha * 0.65f)
        )
    )

    val baseModifier = this.clip(shape)

    val glassModifier = if (hazeState != null) {
        val style = HazeStyle(
            backgroundColor = colors.bgCanvas,
            tint = HazeTint(color = fillColor),
            blurRadius = intensity.blurDp.dp,
            noiseFactor = 0.015f
        )
        baseModifier
            .hazeEffect(state = hazeState, style = style)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.glassBase.copy(alpha = if (colors.isDark) 0.08f else 0.22f),
                        Color.Transparent
                    )
                )
            )
    } else {
        baseModifier.background(fillColor)
    }

    glassModifier.border(
        width = 1.dp,
        brush = borderBrush,
        shape = shape
    )
}
