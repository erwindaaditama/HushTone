package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.dsp.AudioDspEngine
import com.example.model.AudioUiState
import com.example.model.EqualizerMode
import com.example.model.HighCutConfig
import com.example.model.LowCutConfig
import com.example.model.NoiseType
import com.example.model.ParametricBandConfig
import com.example.model.ThemePreference
import com.example.ui.components.EqualizerCard
import com.example.ui.components.NoiseTypeCard
import com.example.ui.components.NowPlayingBar
import com.example.ui.components.RightSideDrawerOverlay
import com.example.ui.components.TimerCard
import com.example.ui.components.rememberRightDrawerController
import com.example.ui.components.rememberRubberBandOverscrollState
import com.example.ui.components.rightDrawerSwipeTarget
import com.example.ui.theme.BackdropAmbientHalo
import com.example.ui.theme.LiquidGlassBackdrop

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LuminaNoiseScreen(
    uiState: AudioUiState,
    dspEngine: AudioDspEngine,
    onTogglePlayStop: () -> Unit,
    onSelectNoiseType: (NoiseType) -> Unit,
    onVolumeChange: (Float, Boolean) -> Unit,
    onPresetTimerTap: (Long) -> Unit,
    onStartCustomTimer: (Long) -> Unit,
    onCancelTimer: () -> Unit,
    onToggleEqEnabled: (Boolean) -> Unit,
    onSelectEqMode: (EqualizerMode) -> Unit,
    onGraphicBandChange: (Int, Float) -> Unit,
    onResetGraphicEq: () -> Unit,
    onUpdateLowCut: (LowCutConfig) -> Unit,
    onUpdateHighCut: (HighCutConfig) -> Unit,
    onSelectParametricBand: (Int) -> Unit,
    onUpdateParametricBand: (ParametricBandConfig) -> Unit,
    onResetParametricEq: () -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleAmbient: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showUserGuide by rememberSaveable { mutableStateOf(false) }

    AnimatedContent(
        targetState = showUserGuide,
        transitionSpec = {
            if (targetState) {
                (slideInHorizontally(animationSpec = tween(260)) { it / 4 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(animationSpec = tween(260)) { -it / 6 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(animationSpec = tween(260)) { -it / 6 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(animationSpec = tween(260)) { it / 4 } + fadeOut(tween(180)))
            }
        },
        label = "screenTransition",
        modifier = modifier.fillMaxSize()
    ) { isGuideOpen ->
        if (isGuideOpen) {
            UserGuideScreen(
                onBack = { showUserGuide = false }
            )
        } else {
            val density = LocalDensity.current
            val scrollState = rememberScrollState()
            val overscrollState = rememberRubberBandOverscrollState()
            val drawerController = rememberRightDrawerController()
            val backdropLayer = rememberGraphicsLayer()

            var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
            var topSectionHeightPx by remember { mutableFloatStateOf(0f) }
            // 10.dp outer Column top padding + 12.dp inside the 16.dp gap = fades cleanly just before TimerCard
            val extraBelowCardPx = with(density) { 22.dp.toPx() }
            var dockHeightPx by remember { mutableIntStateOf(0) }
            val dockHeightDp = with(density) { dockHeightPx.toDp() }
            val navBottomFallback = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

            var isVolumeTouchActive by remember { mutableStateOf(false) }
            var isParametricGraphTouchActive by remember { mutableStateOf(false) }
            val isExcludedHorizontalControl = isVolumeTouchActive || isParametricGraphTouchActive

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        rootOriginInRoot = coords.positionInRoot()
                    }
                    .rightDrawerSwipeTarget(
                        controller = drawerController,
                        isExcludedControlActive = isExcludedHorizontalControl
                    )
            ) {
                // Layer 1 (Recorded): Atmospheric backdrop + Scroll-locked Ambient Halo + Scrollable Cards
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

                    // Full-width top-to-bottom ambient wash fading cleanly before TimerCard,
                    // moving upward pixel-for-pixel in lockstep with ScrollState & overscroll bounce.
                    BackdropAmbientHalo(
                        noiseType = uiState.noiseType,
                        isPlaying = uiState.isPlaying,
                        ambientEnabled = uiState.ambientEnabled,
                        ambientHeightPx = if (topSectionHeightPx > 0f) {
                            topSectionHeightPx + extraBelowCardPx
                        } else {
                            0f
                        },
                        translationYProvider = {
                            -scrollState.value.toFloat() + overscrollState.offsetY.value
                        }
                    )

                    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 620.dp)
                                .nestedScroll(overscrollState.connection)
                                .verticalScroll(scrollState)
                                .graphicsLayer {
                                    translationY = overscrollState.offsetY.value
                                }
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 10.dp,
                                    bottom = if (dockHeightPx > 0) dockHeightDp + 20.dp else navBottomFallback + 150.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Top spacer + NoiseTypeCard measured as static vertical span for ambient halo
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { size ->
                                        topSectionHeightPx = size.height.toFloat()
                                    }
                            ) {
                                Spacer(modifier = Modifier.statusBarsPadding())
                                Spacer(modifier = Modifier.height(8.dp))
                                NoiseTypeCard(
                                    selectedNoise = uiState.noiseType,
                                    isPlaying = uiState.isPlaying,
                                    onSelectNoise = onSelectNoiseType
                                )
                            }

                            // Card 2: Timer
                            TimerCard(
                                timerState = uiState.timer,
                                onPresetTap = onPresetTimerTap,
                                onStartCustomTimer = onStartCustomTimer,
                                onCancelTimer = onCancelTimer
                            )

                            // Card 3: Equalizer (Hidden by default when Off)
                            EqualizerCard(
                                eqSettings = uiState.equalizer,
                                dspEngine = dspEngine,
                                onToggleEnabled = onToggleEqEnabled,
                                onSelectMode = onSelectEqMode,
                                onGraphicBandChange = onGraphicBandChange,
                                onResetGraphic = onResetGraphicEq,
                                onUpdateLowCut = onUpdateLowCut,
                                onUpdateHighCut = onUpdateHighCut,
                                onSelectParametricBand = onSelectParametricBand,
                                onUpdateParametricBand = onUpdateParametricBand,
                                onResetParametric = onResetParametricEq,
                                onParametricGraphTouchActive = { active ->
                                    isParametricGraphTouchActive = active
                                }
                            )
                        }
                    }
                }

                // Layer 2: Full-width Liquid Glass bottom Now Playing dock (real-time backdrop blur)
                NowPlayingBar(
                    isPlaying = uiState.isPlaying,
                    masterVolume = uiState.masterVolume,
                    backdropLayer = backdropLayer,
                    rootOriginInRoot = rootOriginInRoot,
                    onVolumeChange = onVolumeChange,
                    onTogglePlayStop = onTogglePlayStop,
                    onVolumeTouchActive = { active -> isVolumeTouchActive = active },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { dockHeightPx = it.height }
                )

                // Layer 3: Finger-following Right Side Drawer (Theme -> Notification -> Ambient -> User Guide)
                RightSideDrawerOverlay(
                    controller = drawerController,
                    backdropLayer = backdropLayer,
                    rootOriginInRoot = rootOriginInRoot,
                    themePreference = uiState.themePreference,
                    notificationsEnabled = uiState.notificationsEnabled,
                    ambientEnabled = uiState.ambientEnabled,
                    onSelectTheme = onSelectTheme,
                    onToggleNotifications = onToggleNotifications,
                    onToggleAmbient = onToggleAmbient,
                    onOpenUserGuide = { showUserGuide = true }
                )
            }
        }
    }
}
