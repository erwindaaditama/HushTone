package com.hushtone.app.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun isAndroidTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) {
        return true
    }
    val pm = context.packageManager
    val hasLeanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    val hasTouch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    return hasLeanback && !hasTouch
}

@Composable
fun rememberIsTvDevice(): Boolean {
    val context = LocalContext.current
    return remember(context) { isAndroidTvDevice(context) }
}

data class TvFocusTarget(
    val key: Any,
    val leftInRootPx: Float,
    val topInRootPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusPx: Float,
    val ringColorOverride: Color? = null
)

@Stable
class TvFocusHost {
    var activeTarget by mutableStateOf<TvFocusTarget?>(null)
        private set

    fun updateTarget(target: TvFocusTarget) {
        val current = activeTarget
        if (current == null ||
            current.key != target.key ||
            kotlin.math.abs(current.leftInRootPx - target.leftInRootPx) > 0.5f ||
            kotlin.math.abs(current.topInRootPx - target.topInRootPx) > 0.5f ||
            kotlin.math.abs(current.widthPx - target.widthPx) > 0.5f ||
            kotlin.math.abs(current.heightPx - target.heightPx) > 0.5f ||
            kotlin.math.abs(current.cornerRadiusPx - target.cornerRadiusPx) > 0.5f ||
            current.ringColorOverride != target.ringColorOverride
        ) {
            activeTarget = target
        }
    }

    fun clearTarget(key: Any) {
        if (activeTarget?.key == key) {
            activeTarget = null
        }
    }
}

val LocalTvFocusHost = compositionLocalOf<TvFocusHost?> { null }

/**
 * Top-level screen/overlay host rendering a single spring-gliding D-Pad focus frame across
 * all focusable controls (cards, pills, switches, top-bar buttons, and floating glass capsules)
 * without being clipped by inner surfaces or containers.
 */
@Composable
fun TvFocusHostOverlay(
    isActive: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val isTvDevice = rememberIsTvDevice()
    val inputModeManager = LocalInputModeManager.current
    val host = remember { TvFocusHost() }

    var hostOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val shouldDisplay = isActive && (isTvDevice || inputModeManager.inputMode != InputMode.Touch)
    val currentTarget = if (shouldDisplay) host.activeTarget else null

    var hasActiveOrigin by remember { mutableStateOf(false) }
    var lastColorOverride by remember { mutableStateOf<Color?>(null) }

    val focusX = remember { Animatable(0f) }
    val focusY = remember { Animatable(0f) }
    val focusW = remember { Animatable(0f) }
    val focusH = remember { Animatable(0f) }
    val focusCornerR = remember { Animatable(0f) }
    val focusAlpha = remember { Animatable(0f) }

    LaunchedEffect(currentTarget, hostOriginInRoot, shouldDisplay) {
        if (currentTarget == null || currentTarget.widthPx <= 1f || currentTarget.heightPx <= 1f) {
            // Brief grace window prevents snapping when focus moves between morphing states
            // (e.g., collapsed Volume button -> expanded Volume slider).
            if (shouldDisplay) {
                delay(48L)
            }
            hasActiveOrigin = false
            focusAlpha.animateTo(0f, animationSpec = tween(durationMillis = 150))
            return@LaunchedEffect
        }

        val targetLeft = currentTarget.leftInRootPx - hostOriginInRoot.x
        val targetTop = currentTarget.topInRootPx - hostOriginInRoot.y
        lastColorOverride = currentTarget.ringColorOverride

        if (!hasActiveOrigin) {
            hasActiveOrigin = true
            focusX.snapTo(targetLeft)
            focusY.snapTo(targetTop)
            focusW.snapTo(currentTarget.widthPx)
            focusH.snapTo(currentTarget.heightPx)
            focusCornerR.snapTo(currentTarget.cornerRadiusPx)
            focusAlpha.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
            )
        } else {
            val motionSpec = spring<Float>(
                dampingRatio = 0.80f,
                stiffness = Spring.StiffnessMediumLow
            )
            launch { focusX.animateTo(targetLeft, motionSpec) }
            launch { focusY.animateTo(targetTop, motionSpec) }
            launch { focusW.animateTo(currentTarget.widthPx, motionSpec) }
            launch { focusH.animateTo(currentTarget.heightPx, motionSpec) }
            launch { focusCornerR.animateTo(currentTarget.cornerRadiusPx, motionSpec) }
            launch { focusAlpha.animateTo(1f, tween(durationMillis = 120)) }
        }
    }

    val ringBaseColor by animateColorAsState(
        targetValue = lastColorOverride ?: if (glass.isDark) {
            Color.White.copy(alpha = 0.94f)
        } else {
            glass.accentIndigo
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.84f),
        label = "globalTvFocusRingColor"
    )
    val glowBaseColor by animateColorAsState(
        targetValue = if (lastColorOverride != null) {
            lastColorOverride!!.copy(alpha = 0.48f)
        } else {
            glass.accentIce.copy(alpha = 0.44f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.84f),
        label = "globalTvFocusGlowColor"
    )

    CompositionLocalProvider(LocalTvFocusHost provides host) {
        Box(
            modifier = modifier.onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    hostOriginInRoot = coords.positionInRoot()
                }
            }
        ) {
            content()

            Canvas(modifier = Modifier.matchParentSize()) {
                val fa = focusAlpha.value
                if (fa > 0.01f && focusW.value > 1f && focusH.value > 1f) {
                    val rPx = focusCornerR.value.coerceIn(
                        0f,
                        minOf(focusW.value, focusH.value) / 2f
                    )
                    val outerPad = 3.dp.toPx()

                    drawRoundRect(
                        color = glowBaseColor.copy(alpha = glowBaseColor.alpha * fa),
                        topLeft = Offset(focusX.value - outerPad, focusY.value - outerPad),
                        size = Size(focusW.value + outerPad * 2f, focusH.value + outerPad * 2f),
                        cornerRadius = CornerRadius(rPx + outerPad, rPx + outerPad),
                        style = Stroke(width = 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = ringBaseColor.copy(alpha = ringBaseColor.alpha * fa),
                        topLeft = Offset(focusX.value, focusY.value),
                        size = Size(focusW.value, focusH.value),
                        cornerRadius = CornerRadius(rPx, rPx),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }
            }
        }
    }
}

/**
 * Adds a high-visibility 10-foot TV / D-Pad focus ring and spring scale elevation whenever
 * the element holds focus in non-touch (TV or keyboard/D-pad) navigation mode.
 * When a [LocalTvFocusHost] is active, delegates ring drawing to the unified screen-level overlay
 * so the focus frame glides smoothly across all menus and never gets clipped by glass capsules.
 * Place directly BEFORE `.clickable(...)` or `.focusable(...)`.
 */
fun Modifier.tvFocusAppearance(
    shape: Shape,
    cornerRadius: Dp = 18.dp,
    focusedScale: Float = 1.035f,
    ringColorOverride: Color? = null,
    showRing: Boolean = true
): Modifier = composed {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    val isTvDevice = rememberIsTvDevice()
    val inputModeManager = LocalInputModeManager.current
    val focusHost = LocalTvFocusHost.current
    val focusKey = remember { Any() }

    var isFocused by remember { mutableStateOf(false) }
    var hasLayout by remember { mutableStateOf(false) }
    var layoutLeftPx by remember { mutableFloatStateOf(0f) }
    var layoutTopPx by remember { mutableFloatStateOf(0f) }
    var layoutWidthPx by remember { mutableFloatStateOf(0f) }
    var layoutHeightPx by remember { mutableFloatStateOf(0f) }

    val isFocusActive = isFocused && (isTvDevice || inputModeManager.inputMode != InputMode.Touch)
    val shouldReportToHost = focusHost != null && isFocusActive && showRing
    val drawLocalRing = focusHost == null && showRing

    val cornerRadiusPx = with(density) { cornerRadius.toPx() }

    fun publishToHostIfActive() {
        val host = focusHost ?: return
        if (isFocusActive && showRing && hasLayout && layoutWidthPx > 1f && layoutHeightPx > 1f) {
            val scaledW = layoutWidthPx * focusedScale
            val scaledH = layoutHeightPx * focusedScale
            val scaledLeft = layoutLeftPx - (scaledW - layoutWidthPx) * 0.5f
            val scaledTop = layoutTopPx - (scaledH - layoutHeightPx) * 0.5f
            host.updateTarget(
                TvFocusTarget(
                    key = focusKey,
                    leftInRootPx = scaledLeft,
                    topInRootPx = scaledTop,
                    widthPx = scaledW,
                    heightPx = scaledH,
                    cornerRadiusPx = cornerRadiusPx * focusedScale,
                    ringColorOverride = ringColorOverride
                )
            )
        } else {
            host.clearTarget(focusKey)
        }
    }

    SideEffect {
        if (focusHost != null) {
            publishToHostIfActive()
        }
    }

    DisposableEffect(focusHost, focusKey) {
        onDispose {
            focusHost?.clearTarget(focusKey)
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isFocusActive) focusedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.74f),
        label = "tvFocusScale"
    )
    val ringColor by animateColorAsState(
        targetValue = when {
            !drawLocalRing || !isFocusActive -> Color.Transparent
            ringColorOverride != null -> ringColorOverride
            glass.isDark -> Color.White.copy(alpha = 0.94f)
            else -> glass.accentIndigo
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.84f),
        label = "tvFocusRingColor"
    )
    val glowColor by animateColorAsState(
        targetValue = if (drawLocalRing && isFocusActive) glass.accentIce.copy(alpha = 0.44f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.84f),
        label = "tvFocusGlowColor"
    )

    this
        .onFocusChanged { state ->
            isFocused = state.isFocused
            if (focusHost != null) {
                if (state.isFocused && showRing && (isTvDevice || inputModeManager.inputMode != InputMode.Touch)) {
                    if (hasLayout && layoutWidthPx > 1f && layoutHeightPx > 1f) {
                        val scaledW = layoutWidthPx * focusedScale
                        val scaledH = layoutHeightPx * focusedScale
                        val scaledLeft = layoutLeftPx - (scaledW - layoutWidthPx) * 0.5f
                        val scaledTop = layoutTopPx - (scaledH - layoutHeightPx) * 0.5f
                        focusHost.updateTarget(
                            TvFocusTarget(
                                key = focusKey,
                                leftInRootPx = scaledLeft,
                                topInRootPx = scaledTop,
                                widthPx = scaledW,
                                heightPx = scaledH,
                                cornerRadiusPx = cornerRadiusPx * focusedScale,
                                ringColorOverride = ringColorOverride
                            )
                        )
                    }
                } else {
                    focusHost.clearTarget(focusKey)
                }
            }
        }
        .onGloballyPositioned { coords ->
            if (!coords.isAttached) return@onGloballyPositioned
            val pos = coords.positionInRoot()
            layoutLeftPx = pos.x
            layoutTopPx = pos.y
            layoutWidthPx = coords.size.width.toFloat()
            layoutHeightPx = coords.size.height.toFloat()
            hasLayout = true
            if (shouldReportToHost) {
                publishToHostIfActive()
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (drawLocalRing) {
                Modifier.drawWithContent {
                    drawContent()
                    if (ringColor.alpha > 0.01f) {
                        val rPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
                        val outerPad = 3.dp.toPx()
                        drawRoundRect(
                            color = glowColor,
                            topLeft = Offset(-outerPad, -outerPad),
                            size = Size(size.width + outerPad * 2f, size.height + outerPad * 2f),
                            cornerRadius = CornerRadius(rPx + outerPad, rPx + outerPad),
                            style = Stroke(width = 4.dp.toPx())
                        )
                        drawRoundRect(
                            color = ringColor,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(rPx, rPx),
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    }
                }
            } else {
                Modifier
            }
        )
}

data class SelectorItemBounds(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float
)

@Stable
class SlidingSelectorController {
    val itemBounds = mutableStateMapOf<Int, SelectorItemBounds>()
    var focusedIndex by mutableStateOf<Int?>(null)
        private set

    fun updateBounds(index: Int, leftPx: Float, topPx: Float, widthPx: Float, heightPx: Float) {
        if (widthPx <= 0f || heightPx <= 0f) return
        val current = itemBounds[index]
        if (current == null ||
            kotlin.math.abs(current.leftPx - leftPx) > 0.5f ||
            kotlin.math.abs(current.topPx - topPx) > 0.5f ||
            kotlin.math.abs(current.widthPx - widthPx) > 0.5f ||
            kotlin.math.abs(current.heightPx - heightPx) > 0.5f
        ) {
            itemBounds[index] = SelectorItemBounds(leftPx, topPx, widthPx, heightPx)
        }
    }

    fun updateFocus(index: Int, isFocused: Boolean) {
        if (isFocused) {
            focusedIndex = index
        } else if (focusedIndex == index) {
            focusedIndex = null
        }
    }
}

@Composable
fun rememberSlidingSelectorController(): SlidingSelectorController {
    return remember { SlidingSelectorController() }
}

fun Modifier.slidingSelectorItem(
    controller: SlidingSelectorController,
    index: Int
): Modifier = this
    .onGloballyPositioned { coords ->
        val pos = coords.positionInParent()
        controller.updateBounds(
            index = index,
            leftPx = pos.x,
            topPx = pos.y,
            widthPx = coords.size.width.toFloat(),
            heightPx = coords.size.height.toFloat()
        )
    }
    .onFocusChanged { state ->
        controller.updateFocus(index = index, isFocused = state.isFocused)
    }

/**
 * Container overlay that renders a smooth spring-gliding selection background pill
 * (and local D-Pad focus ring fallback when no [LocalTvFocusHost] is present) across items
 * registered via [slidingSelectorItem].
 */
@Composable
fun SlidingFocusOverlayContainer(
    controller: SlidingSelectorController,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    selectedFillColor: Color = Color.Transparent,
    selectedBorderColor: Color = Color.Transparent,
    selectedBorderWidth: Dp = 1.4.dp,
    focusRingColorOverride: Color? = null,
    showFocusRing: Boolean = LocalTvFocusHost.current == null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    val isTvDevice = rememberIsTvDevice()
    val inputModeManager = LocalInputModeManager.current
    val showFocus = showFocusRing && (isTvDevice || inputModeManager.inputMode != InputMode.Touch)

    val activeFocusIndex = if (showFocus) controller.focusedIndex else null
    val focusBounds = activeFocusIndex?.let { controller.itemBounds[it] }

    var wasFocusedInGroup by remember { mutableStateOf(false) }
    val focusX = remember { Animatable(0f) }
    val focusY = remember { Animatable(0f) }
    val focusW = remember { Animatable(0f) }
    val focusH = remember { Animatable(0f) }
    val focusAlpha = remember { Animatable(0f) }

    LaunchedEffect(activeFocusIndex, focusBounds) {
        if (focusBounds == null) {
            wasFocusedInGroup = false
            focusAlpha.animateTo(0f, animationSpec = tween(durationMillis = 150))
        } else if (!wasFocusedInGroup) {
            wasFocusedInGroup = true
            focusX.snapTo(focusBounds.leftPx)
            focusY.snapTo(focusBounds.topPx)
            focusW.snapTo(focusBounds.widthPx)
            focusH.snapTo(focusBounds.heightPx)
            focusAlpha.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
            )
        } else {
            val motionSpec = spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            launch { focusX.animateTo(focusBounds.leftPx, motionSpec) }
            launch { focusY.animateTo(focusBounds.topPx, motionSpec) }
            launch { focusW.animateTo(focusBounds.widthPx, motionSpec) }
            launch { focusH.animateTo(focusBounds.heightPx, motionSpec) }
            launch { focusAlpha.animateTo(1f, tween(durationMillis = 120)) }
        }
    }

    val selBounds = selectedIndex?.let { controller.itemBounds[it] }
    var wasSelectedInGroup by remember { mutableStateOf(false) }
    val selX = remember { Animatable(0f) }
    val selY = remember { Animatable(0f) }
    val selW = remember { Animatable(0f) }
    val selH = remember { Animatable(0f) }
    val selAlpha = remember { Animatable(0f) }

    LaunchedEffect(selectedIndex, selBounds) {
        if (selBounds == null) {
            wasSelectedInGroup = false
            selAlpha.animateTo(0f, animationSpec = tween(durationMillis = 140))
        } else if (!wasSelectedInGroup) {
            wasSelectedInGroup = true
            selX.snapTo(selBounds.leftPx)
            selY.snapTo(selBounds.topPx)
            selW.snapTo(selBounds.widthPx)
            selH.snapTo(selBounds.heightPx)
            selAlpha.animateTo(1f, animationSpec = tween(durationMillis = 180))
        } else {
            val motionSpec = spring<Float>(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
            launch { selX.animateTo(selBounds.leftPx, motionSpec) }
            launch { selY.animateTo(selBounds.topPx, motionSpec) }
            launch { selW.animateTo(selBounds.widthPx, motionSpec) }
            launch { selH.animateTo(selBounds.heightPx, motionSpec) }
            launch { selAlpha.animateTo(1f, tween(durationMillis = 140)) }
        }
    }

    val animatedSelFill by animateColorAsState(
        targetValue = selectedFillColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
        label = "slidingSelectionFill"
    )
    val animatedSelBorder by animateColorAsState(
        targetValue = selectedBorderColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
        label = "slidingSelectionBorder"
    )

    Box(modifier = modifier) {
        // Underlay: smooth spring-gliding selection capsule
        Canvas(modifier = Modifier.matchParentSize()) {
            val sa = selAlpha.value
            if (sa > 0.01f && selW.value > 1f && selH.value > 1f &&
                (animatedSelFill.alpha > 0.005f || animatedSelBorder.alpha > 0.005f)
            ) {
                val rPx = with(density) { cornerRadius.toPx() }
                    .coerceAtMost(minOf(selW.value, selH.value) / 2f)
                val tl = Offset(selX.value, selY.value)
                val sz = Size(selW.value, selH.value)
                val cr = CornerRadius(rPx, rPx)
                if (animatedSelFill.alpha > 0.005f) {
                    drawRoundRect(
                        color = animatedSelFill.copy(alpha = animatedSelFill.alpha * sa),
                        topLeft = tl,
                        size = sz,
                        cornerRadius = cr
                    )
                }
                if (animatedSelBorder.alpha > 0.005f) {
                    drawRoundRect(
                        color = animatedSelBorder.copy(alpha = animatedSelBorder.alpha * sa),
                        topLeft = tl,
                        size = sz,
                        cornerRadius = cr,
                        style = Stroke(width = selectedBorderWidth.toPx())
                    )
                }
            }
        }

        content()

        // Standalone fallback overlay: spring-gliding D-Pad focus ring when no global host exists
        if (showFocusRing) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val fa = focusAlpha.value
                if (fa > 0.01f && focusW.value > 1f && focusH.value > 1f) {
                    val rPx = with(density) { cornerRadius.toPx() }
                        .coerceAtMost(minOf(focusW.value, focusH.value) / 2f)
                    val outerPad = 3.dp.toPx()
                    val ringBase = focusRingColorOverride ?: if (glass.isDark) {
                        Color.White.copy(alpha = 0.94f)
                    } else {
                        glass.accentIndigo
                    }
                    val glowBase = glass.accentIce.copy(alpha = 0.44f)

                    drawRoundRect(
                        color = glowBase.copy(alpha = glowBase.alpha * fa),
                        topLeft = Offset(focusX.value - outerPad, focusY.value - outerPad),
                        size = Size(focusW.value + outerPad * 2f, focusH.value + outerPad * 2f),
                        cornerRadius = CornerRadius(rPx + outerPad, rPx + outerPad),
                        style = Stroke(width = 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = ringBase.copy(alpha = ringBase.alpha * fa),
                        topLeft = Offset(focusX.value, focusY.value),
                        size = Size(focusW.value, focusH.value),
                        cornerRadius = CornerRadius(rPx, rPx),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }
            }
        }
    }
}
