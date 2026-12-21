package com.hushtone.app.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.view.KeyEvent as AndroidKeyEvent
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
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
    return context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}

@Composable
fun rememberIsTvDevice(): Boolean {
    val context = LocalContext.current
    return remember(context) { isAndroidTvDevice(context) }
}

@Stable
class TvFocusContainerBounds {
    var leftInRootPx by mutableFloatStateOf(0f)
    var topInRootPx by mutableFloatStateOf(0f)
    var widthPx by mutableFloatStateOf(0f)
    var heightPx by mutableFloatStateOf(0f)
}

data class TvFocusTarget(
    val key: Any,
    val containerLeftInRootPx: Float,
    val containerTopInRootPx: Float,
    val containerWidthPx: Float,
    val containerHeightPx: Float,
    val cornerRadiusPx: Float,
    val focusedScale: Float = 1f,
    val ringColorOverride: Color? = null,
    val customFocusBoundsProvider: ((containerWidthPx: Float, containerHeightPx: Float) -> TvFocusRect?)? = null,
    val liveBounds: TvFocusContainerBounds? = null
)

data class TvFocusRect(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusPx: Float? = null
)

private data class ResolvedTvFocusRect(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusPx: Float
)

private class FocusRenderSnapshot {
    var hasDrawn: Boolean = false
    var drawLeft: Float = 0f
    var drawTop: Float = 0f
    var drawWidth: Float = 0f
    var drawHeight: Float = 0f
    var drawCornerRadius: Float = 0f
}

@Stable
class TvFocusHost {
    var activeTarget by mutableStateOf<TvFocusTarget?>(null)
        private set

    fun updateTarget(target: TvFocusTarget) {
        val current = activeTarget
        val sameLiveBounds = current != null &&
            current.liveBounds != null &&
            current.liveBounds === target.liveBounds
        val scalarBoundsChanged = current == null ||
            (!sameLiveBounds && (
                kotlin.math.abs(current.containerLeftInRootPx - target.containerLeftInRootPx) > 0.5f ||
                kotlin.math.abs(current.containerTopInRootPx - target.containerTopInRootPx) > 0.5f ||
                kotlin.math.abs(current.containerWidthPx - target.containerWidthPx) > 0.5f ||
                kotlin.math.abs(current.containerHeightPx - target.containerHeightPx) > 0.5f
            ))
        if (current == null ||
            current.key != target.key ||
            current.liveBounds !== target.liveBounds ||
            scalarBoundsChanged ||
            kotlin.math.abs(current.cornerRadiusPx - target.cornerRadiusPx) > 0.5f ||
            kotlin.math.abs(current.focusedScale - target.focusedScale) > 0.005f ||
            current.ringColorOverride != target.ringColorOverride ||
            current.customFocusBoundsProvider !== target.customFocusBoundsProvider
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
val LocalTvFocusActive = compositionLocalOf<Boolean?> { null }

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun resolveTargetRectInOverlay(
    target: TvFocusTarget,
    hostOriginInRoot: Offset
): ResolvedTvFocusRect? {
    val containerLeft = target.liveBounds?.leftInRootPx ?: target.containerLeftInRootPx
    val containerTop = target.liveBounds?.topInRootPx ?: target.containerTopInRootPx
    val containerWidth = target.liveBounds?.widthPx ?: target.containerWidthPx
    val containerHeight = target.liveBounds?.heightPx ?: target.containerHeightPx
    if (containerWidth <= 1f || containerHeight <= 1f) return null
    val customRect = target.customFocusBoundsProvider?.invoke(
        containerWidth,
        containerHeight
    )
    val baseLeftInRoot = if (customRect != null) {
        containerLeft + customRect.leftPx
    } else {
        containerLeft
    }
    val baseTopInRoot = if (customRect != null) {
        containerTop + customRect.topPx
    } else {
        containerTop
    }
    val baseW = customRect?.widthPx ?: containerWidth
    val baseH = customRect?.heightPx ?: containerHeight
    val baseCornerR = customRect?.cornerRadiusPx ?: target.cornerRadiusPx
    if (baseW <= 1f || baseH <= 1f) return null

    val scaledW = baseW * target.focusedScale
    val scaledH = baseH * target.focusedScale
    val scaledLeft = (baseLeftInRoot - hostOriginInRoot.x) - (scaledW - baseW) * 0.5f
    val scaledTop = (baseTopInRoot - hostOriginInRoot.y) - (scaledH - baseH) * 0.5f
    return ResolvedTvFocusRect(
        leftPx = scaledLeft,
        topPx = scaledTop,
        widthPx = scaledW,
        heightPx = scaledH,
        cornerRadiusPx = baseCornerR * target.focusedScale
    )
}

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

    var dpadSessionActive by remember(isTvDevice) { mutableStateOf(isTvDevice) }
    LaunchedEffect(inputModeManager.inputMode) {
        if (inputModeManager.inputMode != InputMode.Touch) {
            dpadSessionActive = true
        }
    }

    var hostOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val isDpadVisualActive = isTvDevice || dpadSessionActive || inputModeManager.inputMode != InputMode.Touch
    val shouldDisplay = isActive && isDpadVisualActive
    val currentTarget = if (shouldDisplay) host.activeTarget else null
    val currentKey = currentTarget?.key

    var hasActiveOrigin by remember { mutableStateOf(false) }
    var lastColorOverride by remember { mutableStateOf<Color?>(null) }

    var startLeft by remember { mutableFloatStateOf(0f) }
    var startTop by remember { mutableFloatStateOf(0f) }
    var startWidth by remember { mutableFloatStateOf(0f) }
    var startHeight by remember { mutableFloatStateOf(0f) }
    var startCornerRadius by remember { mutableFloatStateOf(0f) }
    val transitionProgress = remember { Animatable(1f) }
    val focusAlpha = remember { Animatable(0f) }
    val lastRendered = remember { FocusRenderSnapshot() }

    if (currentTarget != null) {
        lastColorOverride = currentTarget.ringColorOverride
    }

    LaunchedEffect(currentKey, shouldDisplay) {
        val target = host.activeTarget
        val resolved = if (shouldDisplay && currentKey != null && target != null) {
            resolveTargetRectInOverlay(target, hostOriginInRoot)
        } else {
            null
        }
        if (resolved == null) {
            // Brief grace window prevents snapping when focus moves between morphing states
            // (e.g., collapsed Volume button -> expanded Volume slider).
            if (shouldDisplay) {
                delay(48L)
            }
            hasActiveOrigin = false
            lastRendered.hasDrawn = false
            focusAlpha.animateTo(0f, animationSpec = tween(durationMillis = 150))
            return@LaunchedEffect
        }

        if (!hasActiveOrigin || !lastRendered.hasDrawn) {
            hasActiveOrigin = true
            startLeft = resolved.leftPx
            startTop = resolved.topPx
            startWidth = resolved.widthPx
            startHeight = resolved.heightPx
            startCornerRadius = resolved.cornerRadiusPx
            transitionProgress.snapTo(1f)
            focusAlpha.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
            )
        } else {
            // Snapshot the exact visible frame as origin and glide along one unified vector so
            // simultaneous scroll settlements never bend a diagonal move into an L-shaped arc.
            startLeft = lastRendered.drawLeft
            startTop = lastRendered.drawTop
            startWidth = lastRendered.drawWidth
            startHeight = lastRendered.drawHeight
            startCornerRadius = lastRendered.drawCornerRadius
            transitionProgress.snapTo(0f)
            launch { focusAlpha.animateTo(1f, tween(durationMillis = 120)) }
            transitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
            )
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

    CompositionLocalProvider(
        LocalTvFocusHost provides host,
        LocalTvFocusActive provides isDpadVisualActive
    ) {
        Box(
            modifier = modifier
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            AndroidKeyEvent.KEYCODE_DPAD_UP,
                            AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                            AndroidKeyEvent.KEYCODE_DPAD_LEFT,
                            AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
                            AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                            AndroidKeyEvent.KEYCODE_ENTER,
                            AndroidKeyEvent.KEYCODE_NUMPAD_ENTER,
                            AndroidKeyEvent.KEYCODE_TAB,
                            AndroidKeyEvent.KEYCODE_PAGE_UP,
                            AndroidKeyEvent.KEYCODE_PAGE_DOWN,
                            AndroidKeyEvent.KEYCODE_MENU -> dpadSessionActive = true
                        }
                    }
                    false
                }
                .pointerInput(isTvDevice) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (!isTvDevice && event.changes.any { it.pressed && it.type == PointerType.Touch }) {
                                dpadSessionActive = false
                            }
                        }
                    }
                }
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        hostOriginInRoot = coords.positionInRoot()
                    }
                }
        ) {
            content()

            Canvas(modifier = Modifier.matchParentSize()) {
                val fa = focusAlpha.value
                val liveTarget = if (shouldDisplay) host.activeTarget else null
                val resolvedEnd = liveTarget?.let { resolveTargetRectInOverlay(it, hostOriginInRoot) }
                val t = transitionProgress.value
                val drawLeft: Float
                val drawTop: Float
                val drawW: Float
                val drawH: Float
                val drawCornerR: Float

                if (resolvedEnd != null) {
                    drawLeft = lerpFloat(startLeft, resolvedEnd.leftPx, t)
                    drawTop = lerpFloat(startTop, resolvedEnd.topPx, t)
                    drawW = lerpFloat(startWidth, resolvedEnd.widthPx, t)
                    drawH = lerpFloat(startHeight, resolvedEnd.heightPx, t)
                    drawCornerR = lerpFloat(startCornerRadius, resolvedEnd.cornerRadiusPx, t)
                    lastRendered.hasDrawn = true
                    lastRendered.drawLeft = drawLeft
                    lastRendered.drawTop = drawTop
                    lastRendered.drawWidth = drawW
                    lastRendered.drawHeight = drawH
                    lastRendered.drawCornerRadius = drawCornerR
                } else if (lastRendered.hasDrawn) {
                    drawLeft = lastRendered.drawLeft
                    drawTop = lastRendered.drawTop
                    drawW = lastRendered.drawWidth
                    drawH = lastRendered.drawHeight
                    drawCornerR = lastRendered.drawCornerRadius
                } else {
                    return@Canvas
                }

                if (fa > 0.01f && drawW > 1f && drawH > 1f) {
                    val rPx = drawCornerR.coerceIn(0f, minOf(drawW, drawH) / 2f)
                    val outerPad = 3.dp.toPx()

                    drawRoundRect(
                        color = glowBaseColor.copy(alpha = glowBaseColor.alpha * fa),
                        topLeft = Offset(drawLeft - outerPad, drawTop - outerPad),
                        size = Size(drawW + outerPad * 2f, drawH + outerPad * 2f),
                        cornerRadius = CornerRadius(rPx + outerPad, rPx + outerPad),
                        style = Stroke(width = 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = ringBaseColor.copy(alpha = ringBaseColor.alpha * fa),
                        topLeft = Offset(drawLeft, drawTop),
                        size = Size(drawW, drawH),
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
 * Optionally accepts [customFocusBoundsProvider] so sliders can target their movable thumb
 * rather than their full track container.
 * Place directly BEFORE `.clickable(...)` or `.focusable(...)`.
 */
fun Modifier.tvFocusAppearance(
    shape: Shape,
    cornerRadius: Dp = 18.dp,
    focusedScale: Float = 1.035f,
    ringColorOverride: Color? = null,
    showRing: Boolean = true,
    focusedOverride: Boolean? = null,
    customFocusBoundsProvider: ((containerWidthPx: Float, containerHeightPx: Float) -> TvFocusRect?)? = null
): Modifier = composed {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    val isTvDevice = rememberIsTvDevice()
    val inputModeManager = LocalInputModeManager.current
    val focusHost = LocalTvFocusHost.current
    val dpadVisualActive = LocalTvFocusActive.current ?: (isTvDevice || inputModeManager.inputMode != InputMode.Touch)
    val focusKey = remember { Any() }

    var internalFocused by remember { mutableStateOf(false) }
    val effectiveFocused = focusedOverride ?: internalFocused
    var hasLayout by remember { mutableStateOf(false) }
    val containerBounds = remember { TvFocusContainerBounds() }

    val isFocusActive = effectiveFocused && dpadVisualActive
    val shouldReportToHost = focusHost != null && isFocusActive && showRing
    val drawLocalRing = focusHost == null && showRing

    val cornerRadiusPx = with(density) { cornerRadius.toPx() }
    val hasCustomBounds = customFocusBoundsProvider != null
    val latestCustomBoundsProvider by rememberUpdatedState(customFocusBoundsProvider)
    val stableBoundsReader = remember {
        { widthPx: Float, heightPx: Float ->
            latestCustomBoundsProvider?.invoke(widthPx, heightPx)
        }
    }

    fun publishToHostIfActive(focused: Boolean = effectiveFocused) {
        val host = focusHost ?: return
        val focusActive = focused && dpadVisualActive
        if (focusActive && showRing && hasLayout && containerBounds.widthPx > 1f && containerBounds.heightPx > 1f) {
            host.updateTarget(
                TvFocusTarget(
                    key = focusKey,
                    containerLeftInRootPx = containerBounds.leftInRootPx,
                    containerTopInRootPx = containerBounds.topInRootPx,
                    containerWidthPx = containerBounds.widthPx,
                    containerHeightPx = containerBounds.heightPx,
                    cornerRadiusPx = cornerRadiusPx,
                    focusedScale = focusedScale,
                    ringColorOverride = ringColorOverride,
                    customFocusBoundsProvider = if (hasCustomBounds) stableBoundsReader else null,
                    liveBounds = containerBounds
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
        targetValue = if (isFocusActive && !hasCustomBounds) focusedScale else 1f,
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
            internalFocused = state.isFocused
            publishToHostIfActive(focused = focusedOverride ?: state.isFocused)
        }
        .onGloballyPositioned { coords ->
            if (!coords.isAttached) return@onGloballyPositioned
            val pos = coords.positionInRoot()
            val widthPx = coords.size.width.toFloat()
            val heightPx = coords.size.height.toFloat()
            containerBounds.leftInRootPx = pos.x
            containerBounds.topInRootPx = pos.y
            containerBounds.widthPx = widthPx
            containerBounds.heightPx = heightPx
            val wasFirstLayout = !hasLayout
            hasLayout = true
            if (shouldReportToHost && (wasFirstLayout || focusHost?.activeTarget?.key != focusKey)) {
                publishToHostIfActive()
            }
        }
        .then(
            if (hasCustomBounds) {
                Modifier
            } else {
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
            }
        )
        .then(
            if (drawLocalRing) {
                Modifier.drawWithContent {
                    drawContent()
                    if (ringColor.alpha > 0.01f) {
                        val customRect = customFocusBoundsProvider?.invoke(size.width, size.height)
                        val drawLeft = customRect?.leftPx ?: 0f
                        val drawTop = customRect?.topPx ?: 0f
                        val drawW = customRect?.widthPx ?: size.width
                        val drawH = customRect?.heightPx ?: size.height
                        val rPx = (customRect?.cornerRadiusPx ?: cornerRadius.toPx())
                            .coerceAtMost(minOf(drawW, drawH) / 2f)
                        val outerPad = 3.dp.toPx()
                        drawRoundRect(
                            color = glowColor,
                            topLeft = Offset(drawLeft - outerPad, drawTop - outerPad),
                            size = Size(drawW + outerPad * 2f, drawH + outerPad * 2f),
                            cornerRadius = CornerRadius(rPx + outerPad, rPx + outerPad),
                            style = Stroke(width = 4.dp.toPx())
                        )
                        drawRoundRect(
                            color = ringColor,
                            topLeft = Offset(drawLeft, drawTop),
                            size = Size(drawW, drawH),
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
    val dpadVisualActive = LocalTvFocusActive.current ?: (isTvDevice || inputModeManager.inputMode != InputMode.Touch)
    val showFocus = showFocusRing && dpadVisualActive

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
