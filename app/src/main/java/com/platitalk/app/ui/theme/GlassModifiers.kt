package com.platitalk.app.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.ShaderBrush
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
 * Monochrome AGSL lens-refraction caustic shader (Android 13+ / API 33+).
 * Adds an organic curved-glass rim dispersion & internal light meniscus without neon colors.
 */
private const val LIQUID_LENS_CAUSTIC_AGSL = """
    uniform float2 uSize;
    uniform float uIsDark;
    uniform float uStrength;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(uSize, float2(1.0, 1.0));
        float2 p = uv * 2.0 - 1.0;

        // Distance from edges for curved glass meniscus refraction
        float edgeX = 1.0 - abs(p.x);
        float edgeY = 1.0 - abs(p.y);
        float edgeDist = min(edgeX, edgeY);
        float meniscus = smoothstep(0.32, 0.0, edgeDist);

        // Directional top-left skylight + subtle bottom-right bounce
        float topLeft = clamp((1.0 - uv.x * 0.72) * (1.0 - uv.y * 1.15), 0.0, 1.0);
        float bottomRight = clamp(uv.x * 0.65 * uv.y * 0.95, 0.0, 1.0);

        float alpha = (meniscus * (0.20 * topLeft + 0.11 * bottomRight) + pow(topLeft, 2.2) * 0.14) * uStrength;
        alpha *= (uIsDark > 0.5) ? 0.42 : 0.85;

        return half4(1.0, 1.0, 1.0, clamp(alpha, 0.0, 0.45));
    }
"""

/**
 * Renders the silent, museum-grade architectural light field behind the entire app.
 * Pure monochrome stone/alabaster (Porcelana) or titanium/slate (Grafito) — zero neon.
 * Subtle slow atmospheric drift makes Liquid Glass surfaces visibly refract light in real time.
 */
@Composable
fun LiquidGlassBackdrop(modifier: Modifier = Modifier) {
    val colors = PlatitalkTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "liquid_backdrop_drift")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid_backdrop_phase"
    )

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
        val dx = cos(phase) * w * 0.06f
        val dy = sin(phase) * h * 0.04f

        // Upper-right diffused architectural skylight
        val c1 = Offset(w * 0.80f + dx, h * 0.14f + dy)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightPrimary, Color.Transparent),
                center = c1,
                radius = w * 0.88f
            ),
            radius = w * 0.88f,
            center = c1
        )

        // Mid-left cool architectural mineral mist
        val c2 = Offset(w * 0.14f - dx * 0.85f, h * 0.48f - dy * 0.7f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightSecondary, Color.Transparent),
                center = c2,
                radius = w * 0.92f
            ),
            radius = w * 0.92f,
            center = c2
        )

        // Lower-right warm stone/obsidian bounce light (enhances FloatingPillDock refraction)
        val c3 = Offset(w * 0.76f + dy * 0.6f, h * 0.86f - dx * 0.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightTertiary, Color.Transparent),
                center = c3,
                radius = w * 0.82f
            ),
            radius = w * 0.82f,
            center = c3
        )
    }
}

/**
 * True Apple Liquid Glass surface modifier:
 * - Real GPU RenderEffect blur (Android 12+) & optical translucent fallback (Android 8–11)
 * - Ultra-transparent tint with top liquid caustic sheen + AGSL edge meniscus refraction (API 33+)
 * - Diagonal 4-stop specular rim light + soft inner depth bevel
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
        baseFillColor.copy(alpha = (baseFillColor.alpha * 0.55f).coerceIn(0.07f, 0.22f))
    } else {
        baseFillColor
    }
    val blurRadius = if (liveContentBlur) {
        (intensity.blurDp + 6f).dp
    } else {
        intensity.blurDp.dp
    }

    val hazeStyle = remember(colors.bgCanvas, fillColor, blurRadius) {
        HazeStyle(
            backgroundColor = colors.bgCanvas,
            tint = HazeTint(color = fillColor),
            blurRadius = blurRadius,
            noiseFactor = 0.012f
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
        val borderWidthPx = 1.25.dp.toPx()
        val innerStrokePx = 0.70.dp.toPx()

        // Top liquid caustic sheen (light catching the upper curve of transparent crystal)
        val topSheenBrush = Brush.verticalGradient(
            0.0f to colors.glassInnerSheen,
            0.28f to colors.glassInnerSheen.copy(alpha = colors.glassInnerSheen.alpha * 0.22f),
            0.72f to Color.Transparent,
            1.0f to colors.glassBase.copy(alpha = if (colors.isDark) 0.07f else 0.14f),
            startY = 0f,
            endY = size.height
        )

        // Optional AGSL curved-lens meniscus caustic on Android 13+
        val agslCausticBrush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && size.width > 0f && size.height > 0f) {
            runCatching {
                val shader = RuntimeShader(LIQUID_LENS_CAUSTIC_AGSL)
                shader.setFloatUniform("uSize", size.width, size.height)
                shader.setFloatUniform("uIsDark", if (colors.isDark) 1f else 0f)
                shader.setFloatUniform("uStrength", intensity.specularStrength)
                ShaderBrush(shader)
            }.getOrNull()
        } else {
            null
        }

        // Diagonal specular rim highlight simulating real curved glass refraction
        val rimLightBrush = Brush.linearGradient(
            0.0f to colors.glassSpecularBright,
            0.24f to colors.glassSpecularMid,
            0.58f to colors.glassBorder.copy(alpha = colors.glassBorder.alpha * 0.42f),
            1.0f to colors.glassSpecularBottom,
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )

        // Subtle dark/light micro-bevel for crisp edge separation on Porcelana & Grafito
        val outerHairlineColor = if (colors.isDark) {
            Color.Black.copy(alpha = 0.26f)
        } else {
            colors.inkPrimary.copy(alpha = 0.05f)
        }

        val clipPath = when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }

        onDrawWithContent {
            // 1. Liquid caustic surface wash + AGSL edge meniscus beneath foreground text/icons
            drawPath(path = clipPath, brush = topSheenBrush)
            if (agslCausticBrush != null) {
                drawPath(path = clipPath, brush = agslCausticBrush)
            }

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
