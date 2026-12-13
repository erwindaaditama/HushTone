package com.hushtone.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hushtone.app.ui.components.rememberRubberBandOverscrollState
import com.hushtone.app.ui.theme.LiquidGlassBackdrop
import com.hushtone.app.ui.theme.LiquidGlassBlurredSurface
import com.hushtone.app.ui.theme.LiquidGlassCard
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.tvFocusAppearance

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
    val backdropLayer = rememberGraphicsLayer()
    val backFocusRequester = remember { FocusRequester() }
    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    androidx.compose.runtime.LaunchedEffect(isTvDevice) {
        if (isTvDevice) {
            runCatching { backFocusRequester.requestFocus() }
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOriginInRoot = coords.positionInRoot()
            }
    ) {
        // Layer 1: Recorded into GraphicsLayer so scrolling guide cards blur under the sticky top box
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = if (isTvDevice) 820.dp else 620.dp)
                        .nestedScroll(overscrollState.connection)
                        .graphicsLayer {
                            translationY = overscrollState.offsetY.value
                        },
                    contentPadding = PaddingValues(
                        start = if (isTvDevice) 48.dp else 16.dp,
                        end = if (isTvDevice) 48.dp else 16.dp,
                        top = (if (headerHeightPx > 0) headerHeightDp + 14.dp else 96.dp),
                        bottom = navBottomPadding + if (isTvDevice) 36.dp else 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "guide_sounds") {
                        GuideSectionCard(
                            icon = Icons.Outlined.GraphicEq,
                            title = "1. Picking Your Sound",
                            bullets = listOf(
                                "White Noise: Bright and steady sound. Great for blocking out sudden street noise, voices, or distractions.",
                                "Pink Noise: Softer and calmer, similar to steady rainfall or wind in the trees. Gentle for sleeping or studying.",
                                "Brown Noise: Deep and warm rumble like a waterfall or ocean surf. Ideal for deep focus and relaxation."
                            )
                        )
                    }

                    item(key = "guide_timer") {
                        GuideSectionCard(
                            icon = Icons.Outlined.Timer,
                            title = "2. Sleep Timer",
                            bullets = listOf(
                                "Tap 15m, 30m, or 1h to choose a countdown. If sound is stopped, the timer waits and starts as soon as you press Play.",
                                "If you press Stop early, the countdown pauses until you press Play again.",
                                "Tap the same preset once to reset its countdown, or tap it a second time to cancel.",
                                "Tap Custom to enter your own time in Minutes (up to 720) or Hours (up to 12)."
                            )
                        )
                    }

                    item(key = "guide_eq") {
                        GuideSectionCard(
                            icon = Icons.Outlined.Tune,
                            title = "3. Sound Equalizer (GEQ & PEQ)",
                            bullets = listOf(
                                "Leave Equalizer off for pure natural sound, or turn it on whenever you want to adjust bass and treble.",
                                "GEQ: Slide any vertical bar up to boost or down to soften that part of the sound. Press and hold any bar or label to reset it back to 0.",
                                "PEQ: All dots (LC, 1–4, HC) sit inside the chart. Drag LC or HC left/right along the middle line to trim low rumble or high hiss, drag 1–4 anywhere, pinch with two fingers to widen or narrow, and press and hold any dot to reset it."
                            )
                        )
                    }

                    item(key = "guide_menu") {
                        GuideSectionCard(
                            icon = Icons.Outlined.SwipeLeft,
                            title = "4. Opening the Menu",
                            bullets = listOf(
                                "Swipe from right to left anywhere on the main screen to slide open the menu on the right.",
                                "Tip: Start your swipe slightly inside the screen (Android reserves the very outer edge for Back) and outside the Volume bar or PEQ chart."
                            )
                        )
                    }

                    item(key = "guide_notif") {
                        GuideSectionCard(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "5. Offline & Notification Control",
                            bullets = listOf(
                                "HushTone works 100% offline with zero internet required.",
                                "Turn Notification on in the menu to see the active sound and countdown timer in your notification shade (swipe to stop anytime), or turn it off if you prefer no notification."
                            )
                        )
                    }
                }
            }
        }

        // Layer 2: Sticky Frosted Liquid Glass Header Box pinned at top, blurring content passing behind it
        val headerShape = RoundedCornerShape(
            topStart = 0.dp,
            topEnd = 0.dp,
            bottomStart = 24.dp,
            bottomEnd = 24.dp
        )
        LiquidGlassBlurredSurface(
            backdropLayer = backdropLayer,
            rootOriginInRoot = rootOriginInRoot,
            shape = headerShape,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { headerHeightPx = it.height }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        horizontal = if (isTvDevice) 48.dp else 16.dp,
                        vertical = if (isTvDevice) 16.dp else 12.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isTvDevice) 820.dp else 620.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .focusRequester(backFocusRequester)
                            .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp, focusedScale = 1.06f)
                            .clip(CircleShape)
                            .background(glass.glassInnerCard)
                            .border(1.dp, glass.glassBorder, CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("user_guide_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = glass.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Text(
                        text = "User Guide",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = glass.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideSectionCard(
    icon: ImageVector,
    title: String,
    bullets: List<String>
) {
    val glass = LocalLiquidGlass.current

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusAppearance(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, focusedScale = 1.01f)
            .focusable()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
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
