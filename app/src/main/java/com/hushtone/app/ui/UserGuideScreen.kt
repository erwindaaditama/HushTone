package com.hushtone.app.ui

import android.os.Build
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hushtone.app.ui.components.rememberRubberBandOverscrollState
import com.hushtone.app.ui.theme.ContentSurfaceCard
import com.hushtone.app.ui.theme.LiquidGlassBackdrop
import com.hushtone.app.ui.theme.LiquidGlassBlurredSurface
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.TvFocusHostOverlay
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.tvFocusAppearance
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun UserGuideScreen(
    onBack: () -> Unit,
    isActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val isTvDevice = rememberIsTvDevice()
    val inputModeManager = LocalInputModeManager.current
    val isDpadNavigation = isTvDevice || inputModeManager.inputMode != InputMode.Touch
    val density = LocalDensity.current
    val overscrollState = rememberRubberBandOverscrollState()
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val backdropLayer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        rememberGraphicsLayer()
    } else {
        null
    }
    val backFocusRequester = remember { FocusRequester() }
    val pageFocusRequester = remember { FocusRequester() }
    var isPageFocused by remember { mutableStateOf(false) }
    var activeScrollJob by remember { mutableStateOf<Job?>(null) }
    var targetScrollPx by remember { mutableIntStateOf(0) }
    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    fun animatePageScrollBy(deltaPx: Int) {
        if (scrollState.maxValue <= 0) return
        val base = if (activeScrollJob?.isActive == true) targetScrollPx else scrollState.value
        val next = (base + deltaPx).coerceIn(0, scrollState.maxValue)
        targetScrollPx = next
        activeScrollJob?.cancel()
        activeScrollJob = coroutineScope.launch {
            scrollState.animateScrollTo(
                value = next,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        }
    }

    val guideSections = remember(isTvDevice) {
        listOf(
            GuideSectionItem(
                icon = Icons.Outlined.GraphicEq,
                title = "1. Picking Your Sound",
                bullets = listOf(
                    "White Noise: Bright and steady sound. Great for blocking out sudden street noise, voices, or distractions.",
                    "Pink Noise: Softer and calmer, similar to steady rainfall or wind in the trees. Gentle for sleeping or studying.",
                    "Brown Noise: Deep and warm rumble like a waterfall or ocean surf. Ideal for deep focus and relaxation."
                )
            ),
            GuideSectionItem(
                icon = Icons.Outlined.Timer,
                title = "2. Sleep Timer",
                bullets = listOf(
                    "Tap 15m, 30m, or 1h to choose a countdown. If sound is stopped, the timer waits and starts as soon as you press Play.",
                    "If you press Stop early, the countdown pauses until you press Play again.",
                    "Tap the same preset once to reset its countdown, or tap it a second time to cancel.",
                    "Tap Custom to enter your own time in Minutes (up to 720) or Hours (up to 12)."
                )
            ),
            GuideSectionItem(
                icon = Icons.Outlined.Tune,
                title = "3. Sound Equalizer (GEQ & PEQ)",
                bullets = listOf(
                    "Leave Equalizer off for pure natural sound, or turn it on whenever you want to adjust bass and treble.",
                    "GEQ: Slide any vertical bar up to boost or down to soften that part of the sound. Press and hold any bar or label to reset it back to 0.",
                    "PEQ: All dots (LC, 1–4, HC) sit inside the chart. Drag LC or HC left/right along the middle line to trim low rumble or high hiss, drag 1–4 anywhere, pinch with two fingers to widen or narrow, and press and hold any dot to reset it."
                )
            ),
            GuideSectionItem(
                icon = Icons.Outlined.SwipeLeft,
                title = if (isTvDevice) "4. Menu & Audio Only (TV)" else "4. Opening the Menu",
                bullets = if (isTvDevice) {
                    listOf(
                        "Select Menu in the top bar or press the Menu key on your TV remote to open the side menu.",
                        "Select Audio Only in the top bar (next to Menu) to black out the screen (#000000) while sound keeps playing. Press Back or OK on your remote to wake the screen."
                    )
                } else {
                    listOf(
                        "Swipe from right to left anywhere on the main screen to slide open the menu on the right.",
                        "Tip: Start your swipe slightly inside the screen (Android reserves the very outer edge for Back) and outside the Volume bar or PEQ chart."
                    )
                }
            ),
            GuideSectionItem(
                icon = Icons.Outlined.NotificationsActive,
                title = "5. Offline & Notification Control",
                bullets = listOf(
                    "HushTone works 100% offline with zero internet required.",
                    "Turn Notification on in the menu to see the active sound and countdown timer in your notification shade (swipe to stop anytime), or turn it off if you prefer no notification."
                )
            )
        )
    }

    LaunchedEffect(isDpadNavigation) {
        if (isDpadNavigation) {
            runCatching { backFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = true, onBack = onBack)

    val rootTapBlockerInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = rootTapBlockerInteraction,
                indication = null,
                onClick = {}
            )
            .focusProperties {
                canFocus = false
                exit = { FocusRequester.Cancel }
            }
            .focusGroup()
            .onGloballyPositioned { coords ->
                rootOriginInRoot = coords.positionInRoot()
            }
    ) {
        TvFocusHostOverlay(
            isActive = isActive,
            modifier = Modifier.fillMaxSize()
        ) {
        // Layer 1: Clean tonal content cards recorded into GraphicsLayer so scrolling cards refract under floating capsules
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = isActive }
                .then(
                    if (backdropLayer != null) {
                        Modifier.drawWithContent {
                            backdropLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(backdropLayer)
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            LiquidGlassBackdrop()

            CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = if (isTvDevice) 820.dp else 620.dp)
                        .onSizeChanged { viewportHeightPx = it.height }
                        .then(
                            if (isDpadNavigation) {
                                Modifier
                                    .focusRequester(pageFocusRequester)
                                    .focusProperties {
                                        canFocus = scrollState.maxValue > 0
                                        up = backFocusRequester
                                        down = pageFocusRequester
                                        left = pageFocusRequester
                                        right = pageFocusRequester
                                    }
                                    .onFocusChanged { isPageFocused = it.isFocused }
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.type != KeyEventType.KeyDown) {
                                            return@onPreviewKeyEvent false
                                        }
                                        val stepPx = (viewportHeightPx * 0.34f).toInt().coerceAtLeast(180)
                                        val pageStepPx = (viewportHeightPx * 0.72f).toInt().coerceAtLeast(320)
                                        val nativeCode = keyEvent.nativeKeyEvent.keyCode
                                        when {
                                            keyEvent.key == Key.DirectionDown || nativeCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                                animatePageScrollBy(stepPx)
                                                true
                                            }
                                            keyEvent.key == Key.PageDown || nativeCode == AndroidKeyEvent.KEYCODE_PAGE_DOWN -> {
                                                animatePageScrollBy(pageStepPx)
                                                true
                                            }
                                            keyEvent.key == Key.DirectionUp || nativeCode == AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                                                val currentOrTarget = if (activeScrollJob?.isActive == true) {
                                                    targetScrollPx
                                                } else {
                                                    scrollState.value
                                                }
                                                if (scrollState.value <= 2 && currentOrTarget <= 2) {
                                                    activeScrollJob?.cancel()
                                                    targetScrollPx = 0
                                                    runCatching { backFocusRequester.requestFocus() }
                                                } else {
                                                    animatePageScrollBy(-stepPx)
                                                }
                                                true
                                            }
                                            keyEvent.key == Key.PageUp || nativeCode == AndroidKeyEvent.KEYCODE_PAGE_UP -> {
                                                val currentOrTarget = if (activeScrollJob?.isActive == true) {
                                                    targetScrollPx
                                                } else {
                                                    scrollState.value
                                                }
                                                if (scrollState.value <= 2 && currentOrTarget <= 2) {
                                                    activeScrollJob?.cancel()
                                                    targetScrollPx = 0
                                                    runCatching { backFocusRequester.requestFocus() }
                                                } else {
                                                    animatePageScrollBy(-pageStepPx)
                                                }
                                                true
                                            }
                                            else -> false
                                        }
                                    }
                                    .focusable()
                            } else {
                                Modifier
                            }
                        )
                        .nestedScroll(overscrollState.connection)
                        .verticalScroll(scrollState)
                        .graphicsLayer {
                            translationY = overscrollState.offsetY.value
                        }
                        .padding(
                            start = if (isTvDevice) 48.dp else 16.dp,
                            end = if (isTvDevice) 48.dp else 16.dp,
                            top = if (headerHeightPx > 0) headerHeightDp + 10.dp else 96.dp,
                            bottom = navBottomPadding + if (isTvDevice) 36.dp else 28.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    guideSections.forEach { section ->
                        GuideSectionCard(
                            icon = section.icon,
                            title = section.title,
                            bullets = section.bullets
                        )
                    }
                }
            }
        }

        // Layer 2: Floating Liquid Glass capsule navigation controls hovering over scrolling content
        val backInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .onSizeChanged { headerHeightPx = it.height }
                .padding(
                    horizontal = if (isTvDevice) 48.dp else 16.dp,
                    vertical = if (isTvDevice) 14.dp else 10.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (isTvDevice) 820.dp else 620.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassBlurredSurface(
                    backdropLayer = backdropLayer,
                    rootOriginInRoot = rootOriginInRoot,
                    shape = CircleShape,
                    cornerRadiusHint = 24.dp,
                    refractionStrength = 8.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassPressScale(interactionSource = backInteraction, pressedScale = 0.90f)
                        .focusRequester(backFocusRequester)
                        .focusProperties {
                            up = backFocusRequester
                            left = backFocusRequester
                            right = backFocusRequester
                            down = if (isDpadNavigation && scrollState.maxValue > 0) {
                                pageFocusRequester
                            } else {
                                backFocusRequester
                            }
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            if (!isDpadNavigation || keyEvent.type != KeyEventType.KeyDown || scrollState.maxValue <= 0) {
                                return@onPreviewKeyEvent false
                            }
                            val nativeCode = keyEvent.nativeKeyEvent.keyCode
                            when {
                                keyEvent.key == Key.DirectionDown || nativeCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                    val stepPx = (viewportHeightPx * 0.34f).toInt().coerceAtLeast(180)
                                    runCatching { pageFocusRequester.requestFocus() }
                                    animatePageScrollBy(stepPx)
                                    true
                                }
                                keyEvent.key == Key.PageDown || nativeCode == AndroidKeyEvent.KEYCODE_PAGE_DOWN -> {
                                    val pageStepPx = (viewportHeightPx * 0.72f).toInt().coerceAtLeast(320)
                                    runCatching { pageFocusRequester.requestFocus() }
                                    animatePageScrollBy(pageStepPx)
                                    true
                                }
                                else -> false
                            }
                        }
                        .onFocusChanged { focusState ->
                            if (isDpadNavigation && focusState.isFocused && scrollState.value > 0) {
                                targetScrollPx = 0
                                activeScrollJob?.cancel()
                                activeScrollJob = coroutineScope.launch {
                                    scrollState.animateScrollTo(
                                        value = 0,
                                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        }
                        .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp, focusedScale = 1.06f)
                        .clickable(
                            interactionSource = backInteraction,
                            indication = androidx.compose.material3.ripple(),
                            onClick = onBack
                        )
                        .testTag("user_guide_back_button")
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = glass.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                LiquidGlassBlurredSurface(
                    backdropLayer = backdropLayer,
                    rootOriginInRoot = rootOriginInRoot,
                    shape = CircleShape,
                    cornerRadiusHint = 24.dp,
                    refractionStrength = 8.dp,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "User Guide",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = glass.textPrimary
                        )
                    }
                }
            }
        }

        if (isDpadNavigation && scrollState.maxValue > 0 && viewportHeightPx > 0) {
            val topClearance = if (headerHeightPx > 0) headerHeightDp + 10.dp else 96.dp
            val bottomClearance = navBottomPadding + 32.dp
            val thumbAlpha by animateFloatAsState(
                targetValue = if (isPageFocused || scrollState.isScrollInProgress) 0.78f else 0.42f,
                animationSpec = tween(durationMillis = 220),
                label = "tv_guide_scroll_thumb_alpha"
            )
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .padding(
                        top = topClearance,
                        bottom = bottomClearance,
                        end = 18.dp
                    )
                    .width(4.dp)
                    .clip(CircleShape)
                    .background(glass.contentBorder.copy(alpha = 0.35f))
            ) {
                val trackHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val totalContentPx = (viewportHeightPx + scrollState.maxValue).toFloat().coerceAtLeast(1f)
                val minThumbPx = with(density) { 36.dp.toPx() }.coerceAtMost(trackHeightPx)
                val thumbHeightPx = (trackHeightPx * (viewportHeightPx / totalContentPx))
                    .coerceIn(minThumbPx, trackHeightPx)
                val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
                val scrollFraction = (scrollState.value.toFloat() / scrollState.maxValue.toFloat())
                    .coerceIn(0f, 1f)
                val thumbHeightDp = with(density) { thumbHeightPx.toDp() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(x = 0, y = (maxOffsetPx * scrollFraction).roundToInt()) }
                        .fillMaxWidth()
                        .height(thumbHeightDp)
                        .clip(CircleShape)
                        .background(glass.accentIce.copy(alpha = thumbAlpha))
                )
            }
        }
        }
    }
}

private data class GuideSectionItem(
    val icon: ImageVector,
    val title: String,
    val bullets: List<String>
)

@Composable
private fun GuideSectionCard(
    icon: ImageVector,
    title: String,
    bullets: List<String>,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current

    ContentSurfaceCard(
        cornerRadius = 28.dp,
        modifier = modifier
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glass.accentIce,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glass.textPrimary
                )
            }

            bullets.forEach { item ->
                Text(
                    text = "• $item",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
            }
        }
    }
}
