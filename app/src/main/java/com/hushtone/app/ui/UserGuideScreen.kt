package com.hushtone.app.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hushtone.app.ui.components.rememberRubberBandOverscrollState
import com.hushtone.app.ui.theme.ContentSurfaceCard
import com.hushtone.app.ui.theme.LiquidGlassBackdrop
import com.hushtone.app.ui.theme.LiquidGlassBlurredSurface
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.tvFocusAppearance
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UserGuideScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val isTvDevice = rememberIsTvDevice()
    val density = LocalDensity.current
    val overscrollState = rememberRubberBandOverscrollState()
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val backdropLayer = rememberGraphicsLayer()
    val backFocusRequester = remember { FocusRequester() }
    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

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

    val cardFocusRequesters = remember(guideSections.size) {
        List(guideSections.size) { FocusRequester() }
    }
    val cardTopsPx = remember(guideSections.size) { FloatArray(guideSections.size) }
    val cardHeightsPx = remember(guideSections.size) { FloatArray(guideSections.size) }

    LaunchedEffect(isTvDevice) {
        if (isTvDevice) {
            runCatching { backFocusRequester.requestFocus() }
        }
    }

    val backProgress = remember { Animatable(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    PredictiveBackHandler(enabled = true) { progress ->
        try {
            progress.collect { backEvent ->
                backSwipeEdge = backEvent.swipeEdge
                backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
            }
            onBack()
        } catch (e: CancellationException) {
            backProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMedium
                )
            )
            throw e
        }
    }

    val predictiveP = backProgress.value
    val shiftDirection = if (backSwipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
    val predictiveScale = 1f - (0.09f * predictiveP)
    val predictiveShiftX = with(density) { 44.dp.toPx() * predictiveP * shiftDirection }
    val predictiveAlpha = 1f - (0.14f * predictiveP)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = predictiveScale
                scaleY = predictiveScale
                translationX = predictiveShiftX
                alpha = predictiveAlpha
            }
            .onGloballyPositioned { coords ->
                rootOriginInRoot = coords.positionInRoot()
            }
    ) {
        // Layer 1: Clean tonal content cards recorded into GraphicsLayer so scrolling cards refract under floating capsules
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    backdropLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(backdropLayer)
                },
            contentAlignment = Alignment.TopCenter
        ) {
            LiquidGlassBackdrop()

            CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = if (isTvDevice) 820.dp else 620.dp)
                        .onSizeChanged { viewportHeightPx = it.height }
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
                    guideSections.forEachIndexed { index, section ->
                        GuideSectionCard(
                            icon = section.icon,
                            title = section.title,
                            bullets = section.bullets,
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    cardTopsPx[index] = coords.positionInParent().y
                                    cardHeightsPx[index] = coords.size.height.toFloat()
                                }
                                .focusRequester(cardFocusRequesters[index])
                                .focusProperties {
                                    up = if (index == 0) backFocusRequester else cardFocusRequesters[index - 1]
                                    if (index < guideSections.lastIndex) {
                                        down = cardFocusRequesters[index + 1]
                                    }
                                }
                                .onFocusChanged { focusState ->
                                    if (isTvDevice && focusState.isFocused) {
                                        coroutineScope.launch {
                                            val extraMarginPx = with(density) { 14.dp.toPx() }
                                            val fallbackHeaderPx = with(density) { 86.dp.toPx() }
                                            val topClearancePx =
                                                (if (headerHeightPx > 0) headerHeightPx.toFloat() else fallbackHeaderPx) +
                                                    extraMarginPx
                                            val bottomMarginPx = with(density) { 28.dp.toPx() }
                                            val bottomClearancePx = viewportHeightPx.toFloat() - bottomMarginPx

                                            val targetScroll = when {
                                                index == 0 -> 0
                                                index == guideSections.lastIndex -> scrollState.maxValue
                                                else -> {
                                                    val cardTop = cardTopsPx[index]
                                                    val cardBottom = cardTop + cardHeightsPx[index]
                                                    val currentScroll = scrollState.value.toFloat()
                                                    when {
                                                        cardTop - currentScroll < topClearancePx ->
                                                            (cardTop - topClearancePx).toInt()
                                                                .coerceIn(0, scrollState.maxValue)
                                                        bottomClearancePx > topClearancePx &&
                                                            cardBottom - currentScroll > bottomClearancePx ->
                                                            minOf(
                                                                (cardBottom - bottomClearancePx).toInt(),
                                                                (cardTop - topClearancePx).toInt()
                                                            ).coerceIn(0, scrollState.maxValue)
                                                        else -> scrollState.value
                                                    }
                                                }
                                            }
                                            if (targetScroll != scrollState.value) {
                                                scrollState.animateScrollTo(
                                                    value = targetScroll,
                                                    animationSpec = tween(durationMillis = 260)
                                                )
                                            }
                                        }
                                    }
                                }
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
                            down = cardFocusRequesters.first()
                        }
                        .onFocusChanged { focusState ->
                            if (isTvDevice && focusState.isFocused && scrollState.value > 0) {
                                coroutineScope.launch {
                                    scrollState.animateScrollTo(
                                        value = 0,
                                        animationSpec = tween(durationMillis = 260)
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
            .tvFocusAppearance(shape = RoundedCornerShape(28.dp), cornerRadius = 28.dp, focusedScale = 1.01f)
            .focusable()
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
