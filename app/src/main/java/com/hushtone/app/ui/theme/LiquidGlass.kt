package com.hushtone.app.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.hushtone.app.model.NoiseType

/**
 * Full-bleed atmospheric backdrop:
 * Pure #000000 black in Dark Mode, and blurred ice-blue/indigo light mist in Light Mode.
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
 * Spans edge-to-edge from the top of the screen, fades smoothly through multi-stop
 * vertical transparency right before the Timer card, and moves pixel-for-pixel
 * with vertical scroll and rubber-band overscroll.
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
        NoiseType.WHITE -> lerp(Color(0xFFE6F0FF), Color(0xFF94A3B8), glass.lightProgress)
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
 * Frosted Liquid Glass card container with translucent tinted body, vertical specular highlight sheen,
 * and thin semi-transparent border adapting automatically to Dark and Light themes.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    elevated: Boolean = false,
    isHighlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val baseFill = if (elevated) glass.glassSurfaceElevated else glass.glassSurface
    val borderColor = if (isHighlighted) glass.glassBorderActive else glass.glassBorder

    Box(
        modifier = modifier
            .clip(shape)
            .background(color = baseFill, shape = shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(glass.glassHighlightTop, glass.glassHighlightBottom)
                ),
                shape = shape
            )
            .border(width = 1.dp, color = borderColor, shape = shape),
        content = content
    )
}

/**
 * Real-time GPU-blurred Liquid Glass surface for floating panels (Now Playing dock, Right Drawer,
 * Sticky User Guide header). Records live content from [backdropLayer] behind the surface's bounds
 * and applies a 24dp RenderEffect blur on Android 12+ with frosted tinting on earlier versions.
 */
@Composable
fun LiquidGlassBlurredSurface(
    backdropLayer: GraphicsLayer?,
    rootOriginInRoot: Offset,
    shape: Shape,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    blurRadius: Dp = 24.dp,
    manualOffsetInRoot: (() -> Offset)? = null,
    surfaceFillOverride: Color? = null,
    highlightTopOverride: Color? = null,
    highlightBottomOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    var measuredOffset by remember { mutableStateOf(Offset.Zero) }
    val borderColor = if (isHighlighted) glass.glassBorderActive else glass.glassBorder
    val blurBackdrop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) backdropLayer else null
    val canRealBlur = blurBackdrop != null

    val glassFill = surfaceFillOverride ?: if (canRealBlur) {
        lerp(Color(0x9410141E), Color(0x6EEDF4FF), glass.lightProgress)
    } else {
        glass.glassSurfaceElevated
    }
    val highlightTop = highlightTopOverride ?: glass.glassHighlightTop
    val highlightBottom = highlightBottomOverride ?: glass.glassHighlightBottom

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                measuredOffset = coords.positionInRoot() - rootOriginInRoot
            }
            .clip(shape)
    ) {
        if (blurBackdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    .drawBehind {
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
                        colors = listOf(highlightTop, highlightBottom)
                    ),
                    shape = shape
                )
                .border(width = 1.dp, color = borderColor, shape = shape)
        )

        Box(modifier = Modifier.fillMaxSizeIfNeeded()) {
            content()
        }
    }
}

@Composable
private fun Modifier.fillMaxSizeIfNeeded(): Modifier = this
