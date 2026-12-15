package com.hushtone.app.ui.theme

import android.os.Build
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.hushtone.app.model.NoiseType

private const val LIQUID_GLASS_LENS_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uRefractionStrength;
uniform float uIsDark;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 safeSize = max(uSize, float2(2.0, 2.0));
    float2 halfSize = safeSize * 0.5;
    float r = clamp(uCornerRadius, 0.0, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundedBox(p, halfSize, r);
    float edgeDist = max(-d, 0.0);
    float bezelWidth = max(min(halfSize.x, halfSize.y) * 0.55, 20.0);
    float bezelNorm = clamp(1.0 - (edgeDist / bezelWidth), 0.0, 1.0);
    float lensWeight = bezelNorm * bezelNorm * (3.0 - 2.0 * bezelNorm);

    float eps = 1.0;
    float nx = sdRoundedBox(p + float2(eps, 0.0), halfSize, r) - sdRoundedBox(p - float2(eps, 0.0), halfSize, r);
    float ny = sdRoundedBox(p + float2(0.0, eps), halfSize, r) - sdRoundedBox(p - float2(0.0, eps), halfSize, r);
    float2 normal = float2(nx, ny);
    float nLen = max(length(normal), 0.0001);
    normal /= nLen;

    float2 maxCoord = max(safeSize - float2(0.5, 0.5), float2(1.0, 1.0));
    float2 offset = normal * (lensWeight * uRefractionStrength);
    float2 samplePos = clamp(fragCoord - offset, float2(0.5, 0.5), maxCoord);

    float2 chromaDelta = normal * (lensWeight * uRefractionStrength * 0.16);
    float2 posR = clamp(samplePos - chromaDelta, float2(0.5, 0.5), maxCoord);
    float2 posB = clamp(samplePos + chromaDelta, float2(0.5, 0.5), maxCoord);

    half rChan = content.eval(posR).r;
    half gChan = content.eval(samplePos).g;
    half bChan = content.eval(posB).b;
    half aChan = content.eval(samplePos).a;
    half4 refracted = half4(rChan, gChan, bChan, aChan);

    float rimMask = smoothstep(6.0, 0.0, edgeDist);
    float lightDir = clamp(-normal.y * 0.72 - normal.x * 0.45 + 0.30, 0.0, 1.0);
    float bottomBounce = clamp(normal.y * 0.45 + normal.x * 0.25, 0.0, 1.0) * 0.32;
    float spec = rimMask * (lightDir + bottomBounce) * mix(0.28, 0.18, uIsDark);

    refracted.rgb = clamp(refracted.rgb + half3(spec, spec, spec), half3(0.0, 0.0, 0.0), half3(1.0, 1.0, 1.0));
    return refracted;
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object LiquidGlassShaderApi33 {
    private var cachedShader: android.graphics.RuntimeShader? = null

    @DoNotInline
    fun buildRenderEffect(
        shaderScript: String,
        size: IntSize,
        blurPx: Float,
        cornerRadiusPx: Float,
        refractionPx: Float,
        isDark: Boolean
    ): ComposeRenderEffect? {
        if (size.width <= 1 || size.height <= 1) return null
        val shader = cachedShader ?: android.graphics.RuntimeShader(shaderScript).also {
            cachedShader = it
        }
        shader.setFloatUniform("uSize", size.width.toFloat(), size.height.toFloat())
        shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(0f))
        shader.setFloatUniform("uRefractionStrength", refractionPx.coerceAtLeast(0f))
        shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)

        val blurEffect = android.graphics.RenderEffect.createBlurEffect(
            blurPx.coerceAtLeast(1f),
            blurPx.coerceAtLeast(1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        val lensEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        val chain = android.graphics.RenderEffect.createChainEffect(lensEffect, blurEffect)
        return chain.asComposeRenderEffect()
    }
}

/**
 * Tactile spring compression feedback for interactive Liquid Glass controls and pills.
 */
@Composable
fun Modifier.liquidGlassPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.965f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.56f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquidGlassPressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Full-bleed atmospheric backdrop:
 * Pure #000000 black in Dark Mode, and blurred neutral monochrome light mist in Light Mode.
 */
@Composable
fun LiquidGlassBackdrop(modifier: Modifier = Modifier) {
    val glass = LocalLiquidGlass.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (glass.lightProgress > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = glass.lightProgress }
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(LightBgTop, LightBgMid, LightBgBottom)
                        )
                    )
            ) {
                val orbModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.fillMaxSize().blur(64.dp)
                } else {
                    Modifier.fillMaxSize()
                }

                Canvas(modifier = orbModifier) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(LightOrbIce, Color.Transparent),
                            center = Offset(size.width * 0.18f, size.height * 0.16f),
                            radius = size.width * 0.68f
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.16f),
                        radius = size.width * 0.68f
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(LightOrbIndigo, Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.42f),
                            radius = size.width * 0.72f
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.42f),
                        radius = size.width * 0.72f
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(LightOrbCyan, Color.Transparent),
                            center = Offset(size.width * 0.28f, size.height * 0.84f),
                            radius = size.width * 0.62f
                        ),
                        center = Offset(size.width * 0.28f, size.height * 0.84f),
                        radius = size.width * 0.62f
                    )
                }
            }
        }
    }
}

/**
 * Full-width ambient atmospheric wash rendered directly on the backdrop layer.
 */
@Composable
fun BackdropAmbientHalo(
    noiseType: NoiseType,
    isPlaying: Boolean,
    ambientEnabled: Boolean,
    ambientHeightPx: Float,
    translationYProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current

    val targetColor = when (noiseType) {
        NoiseType.WHITE -> lerp(Color(0xFFFFFFFF), Color(0xFF71717A), glass.lightProgress)
        NoiseType.PINK -> glass.noisePink
        NoiseType.BROWN -> glass.noiseBrown
    }
    val haloColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "backdropHaloColor"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = when {
            !ambientEnabled -> 0f
            isPlaying -> lerp(0.96f, 0.88f, glass.lightProgress)
            else -> lerp(0.48f, 0.44f, glass.lightProgress)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "backdropHaloAlpha"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = translationYProvider()
            }
    ) {
        if (haloAlpha <= 0.002f) return@Canvas

        val fadeBottomY = ambientHeightPx.takeIf { it > 0f } ?: (size.height * 0.42f)
        val overscrollTopCapPx = size.height * 0.25f

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to haloColor.copy(alpha = (haloAlpha * 0.72f).coerceIn(0f, 1f)),
                    0.42f to haloColor.copy(alpha = (haloAlpha * 0.42f).coerceIn(0f, 1f)),
                    0.78f to haloColor.copy(alpha = (haloAlpha * 0.14f).coerceIn(0f, 1f)),
                    1.00f to Color.Transparent
                ),
                startY = 0f,
                endY = fadeBottomY,
                tileMode = TileMode.Clamp
            ),
            topLeft = Offset(0f, -overscrollTopCapPx),
            size = Size(size.width, fadeBottomY + overscrollTopCapPx)
        )
    }
}

/**
 * Clean tonal content card container (non-glass per Apple's Adopting Liquid Glass layering rule).
 * Keeps scrolling content sharp and high-contrast so floating Liquid Glass controls refract cleanly over it.
 */
@Composable
fun ContentSurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    elevated: Boolean = false,
    isHighlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val baseFill = if (elevated) glass.contentSurfaceElevated else glass.contentSurface
    val borderColor = if (isHighlighted) glass.contentBorderActive else glass.contentBorder

    Box(
        modifier = modifier
            .clip(shape)
            .background(color = baseFill, shape = shape)
            .border(width = 1.dp, color = borderColor, shape = shape),
        content = content
    )
}

/**
 * Real-time GPU-blurred & optically refracted Liquid Glass surface reserved strictly for
 * floating navigation and control layers (floating Now Playing capsule, floating menu pill,
 * floating User Guide header capsules, and Right Drawer).
 *
 * - Android 13+ (API 33+): Chains backdrop blur with an AGSL RuntimeShader lens + Fresnel rim.
 * - Android 12 (API 31–32): Real-time RenderEffect blur with angled specular edge gradient.
 * - Android 7–11 (API 24–30): Elevated translucent tint with angled specular edge gradient.
 */
@Composable
fun LiquidGlassBlurredSurface(
    backdropLayer: GraphicsLayer?,
    rootOriginInRoot: Offset,
    shape: Shape,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    blurRadius: Dp = 24.dp,
    cornerRadiusHint: Dp = 28.dp,
    refractionStrength: Dp = 9.dp,
    manualOffsetInRoot: (() -> Offset)? = null,
    surfaceFillOverride: Color? = null,
    highlightTopOverride: Color? = null,
    highlightBottomOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    var measuredOffset by remember { mutableStateOf(Offset.Zero) }
    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }

    val blurBackdrop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) backdropLayer else null
    val canRealBlur = blurBackdrop != null

    val blurPx = with(density) { blurRadius.toPx() }
    val cornerRadiusPx = with(density) { cornerRadiusHint.toPx() }
    val refractionPx = with(density) { refractionStrength.toPx() }

    val glassFill = if (canRealBlur) {
        surfaceFillOverride ?: lerp(Color(0x8A101012), Color(0x66FFFFFF), glass.lightProgress)
    } else {
        // Android 7–11 (API 24–30): 100% solid opaque surface to prevent messy background bleed-through
        if (surfaceFillOverride != null) {
            surfaceFillOverride.copy(alpha = 1f)
        } else {
            lerp(DarkContentSurfaceElevated, LightContentSurfaceElevated, glass.lightProgress)
        }
    }
    val highlightTop = highlightTopOverride ?: glass.glassHighlightTop
    val highlightBottom = highlightBottomOverride ?: glass.glassHighlightBottom
    val specularRimBrush = Brush.linearGradient(
        colors = listOf(
            if (isHighlighted) glass.glassBorderActive else highlightTop,
            glass.glassBorder,
            highlightBottom.copy(alpha = (highlightBottom.alpha * 1.4f).coerceIn(0f, 1f))
        )
    )

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                measuredOffset = coords.positionInRoot() - rootOriginInRoot
            }
            .onSizeChanged { surfaceSize = it }
            .clip(shape)
    ) {
        if (blurBackdrop != null) {
            val agslRenderEffect: ComposeRenderEffect? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                remember(
                    surfaceSize,
                    blurPx,
                    cornerRadiusPx,
                    refractionPx,
                    glass.isDark
                ) {
                    LiquidGlassShaderApi33.buildRenderEffect(
                        shaderScript = LIQUID_GLASS_LENS_AGSL,
                        size = surfaceSize,
                        blurPx = blurPx,
                        cornerRadiusPx = cornerRadiusPx,
                        refractionPx = refractionPx,
                        isDark = glass.isDark
                    )
                }
            } else {
                null
            }

            val backdropModifier = if (agslRenderEffect != null) {
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        clip = true
                        renderEffect = agslRenderEffect
                    }
            } else {
                Modifier
                    .matchParentSize()
                    .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            }

            Box(
                modifier = backdropModifier.drawBehind {
                    if (blurBackdrop.size.width > 0 && blurBackdrop.size.height > 0) {
                        val offset = manualOffsetInRoot?.invoke() ?: measuredOffset
                        translate(-offset.x, -offset.y) {
                            drawLayer(blurBackdrop)
                        }
                    }
                }
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(glassFill, shape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(highlightTop.copy(alpha = highlightTop.alpha * 0.45f), highlightBottom)
                    ),
                    shape = shape
                )
                .border(width = 1.dp, brush = specularRimBrush, shape = shape)
        )

        Box {
            content()
        }
    }
}
