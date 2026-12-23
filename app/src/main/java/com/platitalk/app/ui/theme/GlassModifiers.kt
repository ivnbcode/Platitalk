package com.platitalk.app.ui.theme

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.GlassIntensity
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Architectural surface role following Apple's two-layer Liquid Glass model:
 * - [CONTROL]: Floating functional controls (dock, pills, segmented controls, header buttons).
 *   Uses real SDF rim refraction, low frost (6dp default), directional specular rim, and darkened edge.
 * - [LENS]: Zero-frost magnifying optical lens (active sliding tab loupe / drag knob).
 *   Pure convex rim refraction (frost=0, high refraction, narrow bezel).
 * - [OVERLAY]: Larger floating text-bearing surfaces (banners, menus, popovers).
 *   Higher diffusion (16dp default) and stronger tint to guarantee WCAG AA text legibility.
 * - [CONTENT]: Content-layer cards (transaction lists, charts, settings groups).
 *   Clean near-opaque architectural material with zero lens distortion (no glass-on-glass).
 */
enum class GlassSurfaceRole {
    CONTROL,
    LENS,
    OVERLAY,
    CONTENT
}

/**
 * Holds a recorded Compose [GraphicsLayer] and its root coordinate origin so floating Liquid Glass
 * controls can sample and refract the exact underlying pixels in real time with zero recursion.
 */
@Stable
class LiquidLayerSource(val layer: GraphicsLayer) {
    var originInRoot by mutableStateOf(Offset.Zero)
}

/**
 * Sibling architectural backdrop source (Layer 1) for controls inside scrollable screens (Layer 2).
 */
val LocalBackdropHazeState = compositionLocalOf<HazeState?> { null }
val LocalBackdropLayerSource = compositionLocalOf<LiquidLayerSource?> { null }

/**
 * Live content source (Layer 1 + Layer 2) for floating overlays (Layer 3: FloatingPillDock,
 * active magnifying lens, floating voice orb) so scrolling transactions and charts genuinely
 * bend and refract underneath at 120 Hz.
 */
val LocalContentHazeState = compositionLocalOf<HazeState?> { null }
val LocalContentLayerSource = compositionLocalOf<LiquidLayerSource?> { null }

/**
 * Records this composable's rendered output into [source] so sibling overlay layers can refract it.
 */
fun Modifier.recordLiquidLayerSource(source: LiquidLayerSource): Modifier = this
    .onGloballyPositioned { coords ->
        source.originInRoot = coords.positionInRoot()
    }
    .drawWithContent {
        if (size.width > 0f && size.height > 0f) {
            source.layer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(source.layer)
        } else {
            drawContent()
        }
    }

/**
 * True Optical Liquid Glass AGSL Lens Shader (Android 13+ / API 33+).
 *
 * Implements physical SDF rounded-rectangle edge refraction:
 * - Flat interior stays undistorted and crisp for foreground legibility.
 * - Curved perimeter (`uBezel`) bends and magnifies underlying pixels along the inward SDF normal.
 * - Subtle RGB chromatic dispersion strictly confined to the curved rim (`uDispersion <= 0.20`).
 * - Optical vibrancy boost prevents washed-out gray translucency.
 * - Directional top/top-left specular highlight + iOS 27 darkened separation edge (Linear Burn feel).
 */
private const val LIQUID_OPTICAL_LENS_AGSL = """
    uniform shader content;
    uniform float2 uSize;
    uniform float uCornerRadius;
    uniform float uBezel;
    uniform float uRefraction;
    uniform float uDispersion;
    uniform float uSaturation;
    uniform float uIsDark;
    uniform float uLightIntensity;

    float sdRoundedRect(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 safeSize = max(uSize, float2(2.0, 2.0));
        float2 halfSize = safeSize * 0.5;
        float r = min(uCornerRadius, min(halfSize.x, halfSize.y));
        float2 p = fragCoord - halfSize;

        float dist = sdRoundedRect(p, halfSize, r);
        float inset = max(0.0, -dist);

        // Outward surface normal via SDF gradient
        float eps = 1.0;
        float nx = sdRoundedRect(p + float2(eps, 0.0), halfSize, r) -
                   sdRoundedRect(p - float2(eps, 0.0), halfSize, r);
        float ny = sdRoundedRect(p + float2(0.0, eps), halfSize, r) -
                   sdRoundedRect(p - float2(0.0, eps), halfSize, r);
        float2 normal = float2(nx, ny) / max(length(float2(nx, ny)), 0.0001);

        // Quadratic lens falloff: 1.0 at exact rim, 0.0 across flat interior
        float bezel = max(min(uBezel, min(halfSize.x, halfSize.y) * 0.90), 1.0);
        float t = clamp(1.0 - (inset / bezel), 0.0, 1.0);
        float bend = t * t;
        float2 disp = -normal * (bend * uRefraction);

        // Subtle RGB chromatic dispersion only along curved rim
        float split = uDispersion * 0.22;
        float2 maxCoord = safeSize - float2(1.0, 1.0);
        float2 uvR = clamp(fragCoord + disp * (1.0 + split), float2(1.0, 1.0), maxCoord);
        float2 uvG = clamp(fragCoord + disp, float2(1.0, 1.0), maxCoord);
        float2 uvB = clamp(fragCoord + disp * (1.0 - split), float2(1.0, 1.0), maxCoord);

        half4 colR = content.eval(uvR);
        half4 colG = content.eval(uvG);
        half4 colB = content.eval(uvB);
        half3 rgb = half3(colR.r, colG.g, colB.b);

        // Vibrancy / saturation lift so glass borrows rich surroundings
        half luma = dot(rgb, half3(0.2126, 0.7152, 0.0722));
        rgb = clamp(mix(half3(luma), rgb, half(uSaturation)), half3(0.0), half3(1.0));

        // Directional top / slight top-left skylight specular rim + subtle opposite bounce
        float2 lightDir = normalize(float2(-0.24, -0.97));
        float facingLight = clamp(dot(normal, lightDir), 0.0, 1.0);
        float oppositeLight = clamp(dot(normal, -lightDir), 0.0, 1.0);

        float rimCurve = t * t * t;
        float specTop = rimCurve * pow(max(facingLight, 0.0001), 1.35) * uLightIntensity * (uIsDark > 0.5 ? 0.56 : 0.74);
        float specBottom = rimCurve * pow(max(oppositeLight, 0.0001), 1.8) * uLightIntensity * (uIsDark > 0.5 ? 0.22 : 0.28);

        // iOS 27 darkened separation rim (Linear Burn feel) so glass reads crisply over light canvas
        float darkEdge = smoothstep(0.58, 1.0, t) * (1.0 - facingLight * 0.65) * (uIsDark > 0.5 ? 0.20 : 0.095);
        rgb = rgb * half(1.0 - darkEdge) + half3(specTop + specBottom);

        half alpha = colG.a;
        return half4(clamp(rgb, half3(0.0), half3(1.0)) * alpha, alpha);
    }
"""

/**
 * Renders the calm, architectural light field behind Platitalk.
 * Monochrome alabaster/stone (Porcelana) or titanium/slate (Grafito) — zero neon.
 * Includes gentle tonal horizons and skylight gradients so floating Liquid Glass controls
 * visibly refract light even on sparse screens, while staying still when Reduce Transparency is on.
 */
@Composable
fun LiquidGlassBackdrop(modifier: Modifier = Modifier) {
    val colors = PlatitalkTheme.colors
    val reduceTransparency = PlatitalkTheme.reduceTransparency

    val phase = if (reduceTransparency) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "liquid_backdrop_drift")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "liquid_backdrop_phase"
        )
        animated
    }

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
        if (reduceTransparency) return@Canvas

        val w = size.width
        val h = size.height
        val dx = cos(phase) * w * 0.055f
        val dy = sin(phase) * h * 0.035f

        // Upper-right diffused architectural skylight
        val c1 = Offset(w * 0.80f + dx, h * 0.14f + dy)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightPrimary, Color.Transparent),
                center = c1,
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = c1
        )

        // Mid-left cool mineral tonal field
        val c2 = Offset(w * 0.14f - dx * 0.85f, h * 0.48f - dy * 0.7f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightSecondary, Color.Transparent),
                center = c2,
                radius = w * 0.90f
            ),
            radius = w * 0.90f,
            center = c2
        )

        // Lower-right warm stone/obsidian light bounce behind FloatingPillDock
        val c3 = Offset(w * 0.76f + dy * 0.6f, h * 0.86f - dx * 0.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.atmosphereLightTertiary, Color.Transparent),
                center = c3,
                radius = w * 0.80f
            ),
            radius = w * 0.80f,
            center = c3
        )
    }
}

/**
 * Clean Content-Layer surface modifier (Apple HIG: "Don't use Liquid Glass in the content layer").
 * Designed for transaction lists, charts, tables, and dense settings cards so tabular numbers
 * and small labels maintain WCAG AA legibility with subtle architectural elevation.
 */
fun Modifier.contentSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 2.dp
): Modifier = composed {
    val colors = PlatitalkTheme.colors
    val reduceTransparency = PlatitalkTheme.reduceTransparency

    val elevated = if (elevation > 0.dp && !reduceTransparency) {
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

    elevated
        .clip(shape)
        .background(colors.contentSurface)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val strokePx = if (reduceTransparency) 1.15.dp.toPx() else 0.85.dp.toPx()
            val topHighlightPx = 0.75.dp.toPx()
            val topLightBrush = Brush.verticalGradient(
                0.0f to colors.glassSpecularBright.copy(alpha = if (colors.isDark) 0.14f else 0.55f),
                0.28f to Color.Transparent,
                startY = 0f,
                endY = size.height
            )
            onDrawWithContent {
                drawContent()
                if (!reduceTransparency) {
                    drawOutline(
                        outline = outline,
                        brush = topLightBrush,
                        style = Stroke(width = topHighlightPx)
                    )
                }
                drawOutline(
                    outline = outline,
                    color = colors.contentSurfaceBorder,
                    style = Stroke(width = strokePx)
                )
            }
        }
}

/**
 * True Optical Liquid Glass modifier for the Functional Layer (floating controls, tab bar,
 * magnifying active lens, pills, segmented controls, and floating overlays).
 *
 * Rendering tiers:
 * 1. Reduce Transparency ON -> Crisp high-contrast opaque surface (WCAG AA override).
 * 2. [GlassSurfaceRole.CONTENT] -> Delegates to clean [contentSurface] (no lens distortion).
 * 3. Android 13+ (API 33+) with recorded [LiquidLayerSource] -> Genuine GPU optical pipeline:
 *    `Blur (low frost) -> AGSL SDF Rim Refraction + Subtle RGB Dispersion + Vibrancy -> Directional Specular Rim + iOS 27 Darkened Separation Edge`.
 * 4. Android 12 (API 31–32) -> GPU Haze RenderEffect blur with iOS 27 low blur radius + directional specular rim.
 * 5. Android 8–11 (API 26–30) -> Clean translucent fallback + directional specular rim.
 *
 * When [interactionSource] is provided, pressing energizes the glass from within (inner illumination).
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    liveContentBlur: Boolean = false,
    elevation: Dp = 0.dp,
    hazeStateOverride: HazeState? = null,
    role: GlassSurfaceRole = if (strong) GlassSurfaceRole.OVERLAY else GlassSurfaceRole.CONTROL,
    interactionSource: InteractionSource? = null,
    tintColor: Color? = null
): Modifier = composed {
    if (role == GlassSurfaceRole.CONTENT) {
        return@composed this.contentSurface(shape = shape, elevation = elevation)
    }

    val colors = PlatitalkTheme.colors
    val intensity = PlatitalkTheme.glassIntensity
    val reduceTransparency = PlatitalkTheme.reduceTransparency
    val density = LocalDensity.current

    val isPressed = interactionSource?.collectIsPressedAsState()?.value ?: false
    val pressGlowAlpha by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquid_inner_press_glow"
    )

    // Tier 1: Reduce Transparency accessibility override (always wins over glass slider)
    if (reduceTransparency) {
        val solidBg = tintColor?.copy(alpha = 1f)
            ?: if (role == GlassSurfaceRole.LENS) colors.glassLensBg else colors.glassSolidBg
        return@composed this
            .clip(shape)
            .background(solidBg)
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                val borderPx = 1.25.dp.toPx()
                val clipPath = outline.toClipPath()
                onDrawWithContent {
                    drawContent()
                    if (pressGlowAlpha > 0.01f) {
                        drawPath(
                            path = clipPath,
                            color = colors.glassInnerGlow.copy(alpha = colors.glassInnerGlow.alpha * 0.45f * pressGlowAlpha)
                        )
                    }
                    drawOutline(
                        outline = outline,
                        color = colors.glassBorder,
                        style = Stroke(width = borderPx)
                    )
                }
            }
    }

    val layerSource = if (liveContentBlur) {
        LocalContentLayerSource.current ?: LocalBackdropLayerSource.current
    } else {
        LocalBackdropLayerSource.current
    }
    val hazeState = hazeStateOverride ?: if (liveContentBlur) {
        LocalContentHazeState.current ?: LocalBackdropHazeState.current
    } else {
        LocalBackdropHazeState.current
    }

    val useRealAgslLens = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && layerSource != null

    // Calibrated optical parameters per role (aligned with Apple iOS 27 reference values)
    val blurDp = when (role) {
        GlassSurfaceRole.LENS -> 0f
        GlassSurfaceRole.CONTROL -> intensity.blurDp
        GlassSurfaceRole.OVERLAY -> intensity.overlayBlurDp
        GlassSurfaceRole.CONTENT -> 0f
    }
    val refractionFactor = when (role) {
        GlassSurfaceRole.LENS -> 0.82f
        GlassSurfaceRole.CONTROL -> intensity.refractionStrength
        GlassSurfaceRole.OVERLAY -> intensity.refractionStrength * 0.55f
        GlassSurfaceRole.CONTENT -> 0f
    }
    val bezelDp = when (role) {
        GlassSurfaceRole.LENS -> 10f
        GlassSurfaceRole.CONTROL -> 22f
        GlassSurfaceRole.OVERLAY -> 26f
        GlassSurfaceRole.CONTENT -> 0f
    }
    val dispersion = when (role) {
        GlassSurfaceRole.LENS -> 0.18f
        GlassSurfaceRole.CONTROL -> intensity.dispersionStrength
        GlassSurfaceRole.OVERLAY -> intensity.dispersionStrength * 0.45f
        GlassSurfaceRole.CONTENT -> 0f
    }
    val saturation = when (role) {
        GlassSurfaceRole.LENS -> 1.48f
        GlassSurfaceRole.CONTROL -> if (colors.isDark) 1.38f else 1.32f
        GlassSurfaceRole.OVERLAY -> 1.18f
        GlassSurfaceRole.CONTENT -> 1f
    }

    // Prominent tinted glass (e.g. smoked dark mic orb in Porcelana, luminous white crystal in Grafito)
    val isTintedDark = tintColor != null && (0.2126f * tintColor.red + 0.7152f * tintColor.green + 0.0722f * tintColor.blue) < 0.5f
    val fillColor = if (tintColor != null) {
        val prominentAlpha = when (intensity) {
            GlassIntensity.SUTIL -> if (isTintedDark) 0.52f else 0.56f
            GlassIntensity.EQUILIBRADO -> if (isTintedDark) 0.62f else 0.66f
            GlassIntensity.INTENSO -> if (isTintedDark) 0.74f else 0.78f
        }
        tintColor.copy(alpha = prominentAlpha)
    } else {
        // Low-tint fill so refracted pixels stay luminous and never milky
        when (role) {
            GlassSurfaceRole.LENS -> colors.glassLensBg.copy(
                alpha = (colors.glassLensBg.alpha * if (useRealAgslLens) 0.58f else 0.92f).coerceIn(0.10f, 0.42f)
            )
            GlassSurfaceRole.OVERLAY -> colors.glassBgStrong
            GlassSurfaceRole.CONTROL -> {
                val base = if (strong) colors.glassBgStrong else colors.glassBg
                if (useRealAgslLens && !strong) {
                    base.copy(alpha = (base.alpha * 0.72f).coerceIn(0.08f, 0.30f))
                } else {
                    base
                }
            }
            GlassSurfaceRole.CONTENT -> colors.contentSurface
        }
    }

    val specularBright = when {
        tintColor == null -> colors.glassSpecularBright
        isTintedDark -> Color.White.copy(alpha = 0.72f * intensity.specularStrength)
        else -> Color.White.copy(alpha = 1.0f * intensity.specularStrength)
    }
    val specularMid = when {
        tintColor == null -> colors.glassSpecularMid
        isTintedDark -> Color.White.copy(alpha = 0.24f * intensity.specularStrength)
        else -> Color.White.copy(alpha = 0.56f * intensity.specularStrength)
    }
    val specularBottom = when {
        tintColor == null -> colors.glassSpecularBottom
        isTintedDark -> Color.White.copy(alpha = 0.44f * intensity.specularStrength)
        else -> Color.White.copy(alpha = 0.84f * intensity.specularStrength)
    }
    val darkRimColor = when {
        tintColor == null -> colors.glassDarkRim
        isTintedDark -> Color.Black.copy(alpha = 0.38f)
        else -> Color.Black.copy(alpha = 0.20f)
    }
    val sheenStart = when {
        tintColor == null -> colors.glassInnerSheen
        isTintedDark -> Color.White.copy(alpha = 0.28f * intensity.specularStrength)
        else -> Color.White.copy(alpha = 0.52f * intensity.specularStrength)
    }
    val effectiveIsDark = if (tintColor != null) isTintedDark else colors.isDark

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

    if (useRealAgslLens) {
        val capturedBackdrop = rememberGraphicsLayer()
        var positionInRoot by remember { mutableStateOf(Offset.Zero) }
        val runtimeShader = remember {
            runCatching { RuntimeShader(LIQUID_OPTICAL_LENS_AGSL) }.getOrNull()
        }

        clipped
            .onGloballyPositioned { coords ->
                positionInRoot = coords.positionInRoot()
            }
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                val clipPath = outline.toClipPath()
                val cornerRadiusPx = outline.resolveCornerRadiusPx(size)
                val blurPx = with(density) { blurDp.dp.toPx() }
                val bezelPx = with(density) { bezelDp.dp.toPx() }
                val maxDispPx = (min(bezelPx, min(size.width, size.height) * 0.42f) * 0.68f) * refractionFactor

                // Configure RenderEffect: Blur (if > 0) -> AGSL SDF Refraction Lens
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    runtimeShader != null &&
                    size.width > 2f &&
                    size.height > 2f
                ) {
                    runCatching {
                        runtimeShader.setFloatUniform("uSize", size.width, size.height)
                        runtimeShader.setFloatUniform("uCornerRadius", cornerRadiusPx)
                        runtimeShader.setFloatUniform("uBezel", bezelPx)
                        runtimeShader.setFloatUniform("uRefraction", maxDispPx)
                        runtimeShader.setFloatUniform("uDispersion", dispersion)
                        runtimeShader.setFloatUniform("uSaturation", saturation)
                        runtimeShader.setFloatUniform("uIsDark", if (effectiveIsDark) 1f else 0f)
                        runtimeShader.setFloatUniform(
                            "uLightIntensity",
                            (if (role == GlassSurfaceRole.LENS || tintColor != null) 0.42f else 0.30f) * intensity.specularStrength
                        )

                        val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(runtimeShader, "content")
                        val combined = if (blurPx >= 0.5f) {
                            val blurEffect = AndroidRenderEffect.createBlurEffect(
                                blurPx,
                                blurPx,
                                Shader.TileMode.CLAMP
                            )
                            AndroidRenderEffect.createChainEffect(lensEffect, blurEffect)
                        } else {
                            lensEffect
                        }
                        capturedBackdrop.renderEffect = combined.asComposeRenderEffect()
                    }
                } else {
                    capturedBackdrop.renderEffect = null
                }

                val rimWidthPx = 1.15.dp.toPx()
                val darkRimPx = 0.85.dp.toPx()

                val topSheenBrush = Brush.verticalGradient(
                    0.0f to sheenStart.copy(alpha = sheenStart.alpha * 0.78f),
                    0.28f to sheenStart.copy(alpha = sheenStart.alpha * 0.16f),
                    0.76f to Color.Transparent,
                    1.0f to colors.glassBase.copy(alpha = if (effectiveIsDark) 0.05f else 0.10f),
                    startY = 0f,
                    endY = size.height
                )

                // Asymmetric directional specular rim (top/top-left bright, side fading, bottom subtle bounce)
                val rimLightBrush = Brush.linearGradient(
                    0.0f to specularBright,
                    0.22f to specularMid,
                    0.56f to specularMid.copy(alpha = specularMid.alpha * 0.42f),
                    0.85f to specularBottom.copy(alpha = specularBottom.alpha * 0.65f),
                    1.0f to specularBottom,
                    start = Offset(size.width * 0.18f, 0f),
                    end = Offset(size.width * 0.82f, size.height)
                )

                onDrawWithContent {
                    val src = layerSource
                    if (src.layer.size.width > 0 && src.layer.size.height > 0) {
                        val relOffset = positionInRoot - src.originInRoot
                        capturedBackdrop.record {
                            translate(left = -relOffset.x, top = -relOffset.y) {
                                drawLayer(src.layer)
                            }
                        }
                        clipPath(clipPath) {
                            drawLayer(capturedBackdrop)
                        }
                    }

                    // Subtle tint + directional sheen beneath sharp foreground text/icons
                    drawPath(path = clipPath, color = fillColor)
                    drawPath(path = clipPath, brush = topSheenBrush)

                    // Inner illumination when pressed (Apple "illuminates from within" feedback)
                    if (pressGlowAlpha > 0.01f) {
                        val glowColor = if (tintColor != null) {
                            Color.White.copy(alpha = if (isTintedDark) 0.30f else 0.44f)
                        } else {
                            colors.glassInnerGlow
                        }
                        val glowBrush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = glowColor.alpha * pressGlowAlpha),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                            radius = maxOf(size.width, size.height) * 0.72f
                        )
                        drawPath(path = clipPath, brush = glowBrush)
                    }

                    // Razor-sharp foreground content (never distorted by lens shader)
                    drawContent()

                    // iOS 27 darkened separation rim + directional specular highlight rim
                    drawOutline(
                        outline = outline,
                        color = darkRimColor,
                        style = Stroke(width = darkRimPx)
                    )
                    drawOutline(
                        outline = outline,
                        brush = rimLightBrush,
                        style = Stroke(width = rimWidthPx)
                    )
                }
            }
    } else {
        // Tier 4 & 5: Android 12 GPU Haze blur / Android 8–11 translucent fallback
        val hazeStyle = remember(colors.bgCanvas, fillColor, blurDp) {
            HazeStyle(
                backgroundColor = colors.bgCanvas,
                tint = HazeTint(color = fillColor),
                blurRadius = blurDp.coerceAtLeast(1f).dp,
                noiseFactor = 0.008f
            )
        }

        val blurred = if (hazeState != null && blurDp > 0f) {
            clipped.hazeEffect(state = hazeState, style = hazeStyle)
        } else {
            clipped.background(fillColor)
        }

        blurred.drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clipPath = outline.toClipPath()
            val rimWidthPx = 1.15.dp.toPx()
            val darkRimPx = 0.85.dp.toPx()

            val topSheenBrush = Brush.verticalGradient(
                0.0f to sheenStart,
                0.28f to sheenStart.copy(alpha = sheenStart.alpha * 0.20f),
                0.72f to Color.Transparent,
                1.0f to colors.glassBase.copy(alpha = if (effectiveIsDark) 0.06f else 0.12f),
                startY = 0f,
                endY = size.height
            )

            val rimLightBrush = Brush.linearGradient(
                0.0f to specularBright,
                0.24f to specularMid,
                0.58f to specularMid.copy(alpha = specularMid.alpha * 0.45f),
                1.0f to specularBottom,
                start = Offset(size.width * 0.18f, 0f),
                end = Offset(size.width * 0.82f, size.height)
            )

            onDrawWithContent {
                drawPath(path = clipPath, brush = topSheenBrush)

                if (pressGlowAlpha > 0.01f) {
                    val glowColor = if (tintColor != null) {
                        Color.White.copy(alpha = if (isTintedDark) 0.30f else 0.44f)
                    } else {
                        colors.glassInnerGlow
                    }
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = glowColor.alpha * pressGlowAlpha),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.45f),
                        radius = maxOf(size.width, size.height) * 0.72f
                    )
                    drawPath(path = clipPath, brush = glowBrush)
                }

                drawContent()

                drawOutline(
                    outline = outline,
                    color = darkRimColor,
                    style = Stroke(width = darkRimPx)
                )
                drawOutline(
                    outline = outline,
                    brush = rimLightBrush,
                    style = Stroke(width = rimWidthPx)
                )
            }
        }
    }
}

private fun Outline.toClipPath(): Path = when (this) {
    is Outline.Generic -> path
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Rectangle -> Path().apply { addRect(rect) }
}

private fun Outline.resolveCornerRadiusPx(size: Size): Float = when (this) {
    is Outline.Rounded -> roundRect.topLeftCornerRadius.x
    is Outline.Rectangle -> 0f
    is Outline.Generic -> min(size.width, size.height) * 0.25f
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

/**
 * Pinned-header layout with a seamless progressive frosted-crystal top edge veil.
 *
 * - The [header] (title, Settings button, Back button) stays pinned and 100% razor-sharp
 *   ABOVE the blur layer at all times.
 * - Uses transparent Haze background + paired Offscreen DstOut/DstIn alpha feathering so
 *   scrolling content transitions imperceptibly from sharp to frosted crystal with zero
 *   horizontal seam, intensifying gradually as the user scrolls.
 * - At rest (scroll offset == 0), the frosted veil is completely inactive (alpha = 0).
 */
@Composable
fun FrostedTopBarLayout(
    listState: androidx.compose.foundation.lazy.LazyListState,
    headerHeight: Dp = 56.dp,
    modifier: Modifier = Modifier,
    header: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
    content: @Composable (topContentPadding: Dp) -> Unit
) {
    val colors = PlatitalkTheme.colors
    val intensity = PlatitalkTheme.glassIntensity
    val reduceTransparency = PlatitalkTheme.reduceTransparency
    val scrollHazeState = remember { HazeState() }
    val density = LocalDensity.current

    val statusBarTop = WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()
    val topContentPadding = statusBarTop + headerHeight + 12.dp
    // Extended feather zone so the blur-to-sharp transition is completely imperceptible
    val blurZoneHeight = statusBarTop + headerHeight + 56.dp
    val blurZoneHeightPx = with(density) { blurZoneHeight.toPx() }

    val scrollProgress by remember(listState) {
        androidx.compose.runtime.derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 120f).coerceIn(0f, 1f)
        }
    }
    val frostAlpha by animateFloatAsState(
        targetValue = scrollProgress,
        animationSpec = tween(durationMillis = 200),
        label = "frosted_top_bar_alpha"
    )

    val dynamicBlurRadius = ((intensity.blurDp + 6f) * (0.35f + 0.65f * frostAlpha)).dp
    val hazeStyle = remember(dynamicBlurRadius) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            tint = HazeTint.Unspecified,
            blurRadius = dynamicBlurRadius,
            noiseFactor = 0.012f
        )
    }
    val progressiveSpec = remember {
        dev.chrisbanes.haze.HazeProgressive.verticalGradient(
            startIntensity = 1f,
            endIntensity = 0f
        )
    }

    // Smooth S-curve feather brushes (guaranteed 0% alpha at the bottom edge -> zero seam)
    val sharpFadeOutBrush = remember(frostAlpha, blurZoneHeightPx) {
        Brush.verticalGradient(
            0.00f to Color.Black.copy(alpha = 0.96f * frostAlpha),
            0.38f to Color.Black.copy(alpha = 0.84f * frostAlpha),
            0.62f to Color.Black.copy(alpha = 0.42f * frostAlpha),
            0.82f to Color.Black.copy(alpha = 0.10f * frostAlpha),
            1.00f to Color.Transparent,
            startY = 0f,
            endY = blurZoneHeightPx
        )
    }
    val blurFadeInBrush = remember(frostAlpha, blurZoneHeightPx) {
        Brush.verticalGradient(
            0.00f to Color.Black.copy(alpha = 1.00f * frostAlpha),
            0.40f to Color.Black.copy(alpha = 0.92f * frostAlpha),
            0.65f to Color.Black.copy(alpha = 0.48f * frostAlpha),
            0.84f to Color.Black.copy(alpha = 0.12f * frostAlpha),
            1.00f to Color.Transparent,
            startY = 0f,
            endY = blurZoneHeightPx
        )
    }
    val topReadabilityScrim = remember(colors.bgCanvas, colors.scrollEdgeScrim, colors.isDark, reduceTransparency, frostAlpha) {
        if (reduceTransparency) {
            Brush.verticalGradient(
                0.00f to colors.scrollEdgeScrim.copy(alpha = 0.96f * frostAlpha),
                0.52f to colors.scrollEdgeScrim.copy(alpha = 0.70f * frostAlpha),
                0.82f to colors.scrollEdgeScrim.copy(alpha = 0.20f * frostAlpha),
                1.00f to Color.Transparent
            )
        } else {
            // Very subtle atmospheric veil only near the status bar so backdrop luminance blends seamlessly
            Brush.verticalGradient(
                0.00f to colors.bgCanvas.copy(alpha = (if (colors.isDark) 0.34f else 0.42f) * frostAlpha),
                0.45f to colors.bgCanvas.copy(alpha = (if (colors.isDark) 0.14f else 0.18f) * frostAlpha),
                0.78f to Color.Transparent,
                1.00f to Color.Transparent
            )
        }
    }

    androidx.compose.foundation.layout.Box(modifier = modifier.fillMaxSize()) {
        // Layer A: Scrollable content (inner Box captured at full opacity by Haze; outer Box softly feathers top edge)
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!reduceTransparency && frostAlpha > 0.005f) {
                        Modifier
                            .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = sharpFadeOutBrush,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width, blurZoneHeightPx),
                                    blendMode = androidx.compose.ui.graphics.BlendMode.DstOut
                                )
                            }
                    } else {
                        Modifier
                    }
                )
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!reduceTransparency) {
                            Modifier.hazeSource(state = scrollHazeState)
                        } else {
                            Modifier
                        }
                    )
            ) {
                content(topContentPadding)
            }
        }

        // Layer B: Seamless progressive frosted-crystal blur ONLY over scrolled content, BEHIND the header
        if (frostAlpha > 0.005f) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(blurZoneHeight)
                    .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        if (!reduceTransparency) {
                            drawRect(
                                brush = blurFadeInBrush,
                                topLeft = Offset.Zero,
                                size = size,
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
                            )
                        }
                    }
                    .then(
                        if (!reduceTransparency) {
                            Modifier.hazeEffect(state = scrollHazeState, style = hazeStyle) {
                                progressive = progressiveSpec
                            }
                        } else {
                            Modifier
                        }
                    )
                    .background(topReadabilityScrim)
            )
        }

        // Layer C: Pinned razor-sharp header (title + top-right/back buttons) — NEVER blurred
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.TopCenter)
                .fillMaxWidth()
                .padding(
                    top = statusBarTop + 10.dp,
                    start = 20.dp,
                    end = 20.dp
                ),
            content = header
        )
    }
}
