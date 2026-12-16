package com.platitalk.app.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Sibling architectural backdrop haze source for cards & in-scroll glass surfaces.
 * Keeping cards reading from a dedicated static backdrop source delivers real RenderEffect
 * glass blur while maintaining locked 120 FPS scroll performance.
 */
val LocalBackdropHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Live content haze source for floating overlays (FloatingPillDock, floating controls)
 * so scrolling lists and charts visibly refract & blur underneath in real time at 120 Hz.
 */
val LocalContentHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Renders the silent, museum-grade architectural light field behind the entire app.
 * Pure monochrome stone/alabaster (Porcelana) or titanium/slate (Grafito) — zero neon.
 * Provides real optical luminance depth so Liquid Glass cards refract smoothly.
 */
@Composable
fun LiquidGlassBackdrop(modifier: Modifier = Modifier) {
    val colors = PlatitalkTheme.colors
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.bgCanvasAtmosphereTop,
                        colors.bgCanvas,
                        colors.bgCanvasAtmosphereBottom
                    )
                )
            )
    ) {
        val w = size.width
        val h = size.height

        // Upper-right diffused architectural skylight
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightPrimary, Color.Transparent),
                center = Offset(w * 0.82f, h * 0.14f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.82f, h * 0.14f)
        )

        // Mid-left cool architectural mineral mist
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightSecondary, Color.Transparent),
                center = Offset(w * 0.12f, h * 0.48f),
                radius = w * 0.90f
            ),
            radius = w * 0.90f,
            center = Offset(w * 0.12f, h * 0.48f)
        )

        // Lower-right warm stone/obsidian bounce light (enhances FloatingPillDock refraction)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightTertiary, Color.Transparent),
                center = Offset(w * 0.78f, h * 0.86f),
                radius = w * 0.80f
            ),
            radius = w * 0.80f,
            center = Offset(w * 0.78f, h * 0.86f)
        )
    }
}

/**
 * True Apple Liquid Glass surface modifier:
 * - Real GPU RenderEffect blur (Android 12+) & optical translucent fallback (Android 8–11)
 * - Top liquid caustic sheen + subtle vertical refraction depth
 * - Diagonal 3-stop specular rim light (1.dp) + soft bottom bounce
 * - Optional neutral ambient elevation shadow
 * - Zero per-frame allocations via remember + drawWithCache for 120 Hz fluidity
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    liveContentBlur: Boolean = false,
    elevation: Dp = 0.dp,
    hazeStateOverride: HazeState? = null
): Modifier = composed {
    val colors = PlatitalkTheme.colors
    val intensity = PlatitalkTheme.glassIntensity
    val hazeState = hazeStateOverride ?: if (liveContentBlur) {
        LocalContentHazeState.current ?: LocalBackdropHazeState.current
    } else {
        LocalBackdropHazeState.current
    }

    val baseFillColor = if (strong) colors.glassBgStrong else colors.glassBg
    val fillColor = if (liveContentBlur && !strong) {
        baseFillColor.copy(alpha = (baseFillColor.alpha * 0.62f).coerceIn(0.14f, 0.34f))
    } else {
        baseFillColor
    }
    val blurRadius = if (liveContentBlur) {
        (intensity.blurDp + 4f).dp
    } else {
        intensity.blurDp.dp
    }

    val hazeStyle = remember(colors.bgCanvas, fillColor, blurRadius) {
        HazeStyle(
            backgroundColor = colors.bgCanvas,
            tint = HazeTint(color = fillColor),
            blurRadius = blurRadius,
            noiseFactor = 0.018f
        )
    }

    val elevated = if (elevation > 0.dp) {
        this.shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = colors.glassShadow,
            spotColor = colors.glassShadow
        )
    } else {
        this
    }

    val clipped = elevated.clip(shape)

    val blurred = if (hazeState != null) {
        clipped.hazeEffect(state = hazeState, style = hazeStyle)
    } else {
        clipped.background(fillColor)
    }

    blurred.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val borderWidthPx = 1.15.dp.toPx()
        val innerStrokePx = 0.65.dp.toPx()

        // Top liquid caustic sheen (light catching the upper curve of transparent crystal)
        val topSheenBrush = Brush.verticalGradient(
            0.0f to colors.glassInnerSheen,
            0.34f to colors.glassInnerSheen.copy(alpha = colors.glassInnerSheen.alpha * 0.24f),
            0.70f to Color.Transparent,
            1.0f to colors.glassBase.copy(alpha = if (colors.isDark) 0.06f else 0.16f),
            startY = 0f,
            endY = size.height
        )

        // Diagonal specular rim highlight simulating real curved glass refraction
        val rimLightBrush = Brush.linearGradient(
            0.0f to colors.glassSpecularBright,
            0.26f to colors.glassSpecularMid,
            0.60f to colors.glassBorder.copy(alpha = colors.glassBorder.alpha * 0.48f),
            1.0f to colors.glassSpecularBottom,
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )

        // Subtle dark/light micro-bevel for crisp edge separation on Porcelana & Grafito
        val outerHairlineColor = if (colors.isDark) {
            Color.Black.copy(alpha = 0.30f)
        } else {
            colors.inkPrimary.copy(alpha = 0.055f)
        }

        val clipPath = when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }

        onDrawWithContent {
            // 1. Liquid caustic surface wash beneath foreground text/icons
            drawPath(path = clipPath, brush = topSheenBrush)

            // 2. Content inside the glass
            drawContent()

            // 3. Outer subtle depth hairline + crisp diagonal specular rim light
            drawOutline(
                outline = outline,
                color = outerHairlineColor,
                style = Stroke(width = innerStrokePx)
            )
            drawOutline(
                outline = outline,
                brush = rimLightBrush,
                style = Stroke(width = borderWidthPx)
            )
        }
    }
}

/**
 * Hardware-accelerated 120 Hz elastic liquid press feedback (zero relayout, pure GPU scale).
 */
fun Modifier.liquidPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquid_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
