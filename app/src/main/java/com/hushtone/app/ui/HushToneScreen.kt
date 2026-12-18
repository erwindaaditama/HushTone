package com.hushtone.app.ui

import android.os.Build
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hushtone.app.R
import com.hushtone.app.dsp.AudioDspEngine
import com.hushtone.app.model.AudioUiState
import com.hushtone.app.model.EqualizerMode
import com.hushtone.app.model.HighCutConfig
import com.hushtone.app.model.LowCutConfig
import com.hushtone.app.model.NoiseType
import com.hushtone.app.model.ParametricBandConfig
import com.hushtone.app.model.ThemePreference
import com.hushtone.app.ui.components.AppUpdateDialog
import com.hushtone.app.ui.components.AudioOnlyBlackoutOverlay
import com.hushtone.app.ui.components.DrawerInitialFocusTarget
import com.hushtone.app.ui.components.EqualizerCard
import com.hushtone.app.ui.components.NoiseTypeCard
import com.hushtone.app.ui.components.NowPlayingBar
import com.hushtone.app.ui.components.RightSideDrawerOverlay
import com.hushtone.app.ui.components.TimerCard
import com.hushtone.app.ui.components.rememberRightDrawerController
import com.hushtone.app.ui.components.rememberRubberBandOverscrollState
import com.hushtone.app.ui.components.rightDrawerSwipeTarget
import com.hushtone.app.ui.theme.BackdropAmbientHalo
import com.hushtone.app.ui.theme.LiquidGlassBackdrop
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.TvFocusHostOverlay
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.tvFocusAppearance
import com.hushtone.app.update.UpdateUiState

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun HushToneScreen(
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
    updateState: UpdateUiState = UpdateUiState.Idle,
    onCheckForUpdates: () -> Unit = {},
    onConfirmUpdate: () -> Unit = {},
    onCancelUpdateDownload: () -> Unit = {},
    onDismissUpdatePrompt: () -> Unit = {},
    onInstallOrPermission: () -> Unit = {},
    onOpenReleasePage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showUserGuide by rememberSaveable { mutableStateOf(false) }
    var wasUserGuideOpen by remember { mutableStateOf(false) }
    var reopenDrawerAfterUserGuide by rememberSaveable { mutableStateOf(false) }
    var drawerInitialFocusTarget by remember { mutableStateOf(DrawerInitialFocusTarget.THEME_SYSTEM) }
    val userGuideTransitionState = remember { MutableTransitionState(false) }
    userGuideTransitionState.targetState = showUserGuide

    val isTvDevice = rememberIsTvDevice()
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val overscrollState = rememberRubberBandOverscrollState()
    val drawerController = rememberRightDrawerController()
    val backdropLayer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        rememberGraphicsLayer()
    } else {
        null
    }
    val playFocusRequester = remember { FocusRequester() }
    val tvAudioOnlyFocusRequester = remember { FocusRequester() }
    val tvMenuFocusRequester = remember { FocusRequester() }
    val tvTimerSliderFocusRequester = remember { FocusRequester() }
    val tvTimerPresetEndFocusRequester = remember { FocusRequester() }
    val tvEqMasterFocusRequester = remember { FocusRequester() }
    val tvEqBottomFocusRequester = remember { FocusRequester() }

    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var topSectionHeightPx by remember { mutableFloatStateOf(0f) }
    // 10.dp outer Column top padding + 12.dp inside the 16.dp gap = fades cleanly just before TimerCard
    val extraBelowCardPx = with(density) { 22.dp.toPx() }
    var dockHeightPx by remember { mutableIntStateOf(0) }
    val dockHeightDp = with(density) { dockHeightPx.toDp() }
    val navBottomFallback = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var isVolumeTouchActive by remember { mutableStateOf(false) }
    var isParametricGraphTouchActive by remember { mutableStateOf(false) }
    var isTimerSliderTouchActive by remember { mutableStateOf(false) }
    val isExcludedHorizontalControl =
        isVolumeTouchActive || isParametricGraphTouchActive || isTimerSliderTouchActive
    var isAudioOnlyActive by rememberSaveable { mutableStateOf(false) }
    var wasAudioOnlyActive by remember { mutableStateOf(false) }

    LaunchedEffect(isTvDevice) {
        if (isTvDevice) {
            runCatching { playFocusRequester.requestFocus() }
        }
    }

    val isUpdateDialogVisible = when (updateState) {
        is UpdateUiState.Available -> updateState.showPrompt
        is UpdateUiState.Downloading -> true
        is UpdateUiState.ReadyToInstall -> updateState.showPrompt
        is UpdateUiState.Unconfigured -> updateState.showPrompt
        is UpdateUiState.Error -> updateState.showPrompt
        else -> false
    }
    LaunchedEffect(isUpdateDialogVisible) {
        if (isUpdateDialogVisible && drawerController.openFraction > 0.02f) {
            drawerController.close()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    rootOriginInRoot = coords.positionInRoot()
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (!showUserGuide &&
                        !isAudioOnlyActive &&
                        !isUpdateDialogVisible &&
                        keyEvent.type == KeyEventType.KeyDown &&
                        keyEvent.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_MENU
                    ) {
                        if (drawerController.openFraction > 0.02f) {
                            drawerController.close()
                        } else {
                            drawerController.open()
                        }
                        true
                    } else {
                        false
                    }
                }
                .then(
                    if (!isTvDevice && !showUserGuide) {
                        Modifier.rightDrawerSwipeTarget(
                            controller = drawerController,
                            isExcludedControlActive = isExcludedHorizontalControl
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            val availableMaxHeight = maxHeight
            val isLandscape = maxWidth > maxHeight
            val isTvLandscape = isTvDevice && maxWidth >= 700.dp

            val isUserGuideVisibleOrClosing = showUserGuide ||
                userGuideTransitionState.currentState ||
                userGuideTransitionState.targetState
            val isMainFocusHostActive = drawerController.openFraction <= 0.02f &&
                !isUserGuideVisibleOrClosing &&
                !isAudioOnlyActive &&
                !isUpdateDialogVisible &&
                !reopenDrawerAfterUserGuide
            val isDrawerVisible = drawerController.openFraction > 0.001f || drawerController.offsetPx.isRunning
            var isMainHostFocused by remember { mutableStateOf(false) }
            var wasDrawerOpen by remember { mutableStateOf(false) }
            var wasUpdateDialogOpen by remember { mutableStateOf(false) }

            LaunchedEffect(
                drawerController.openFraction,
                isMainFocusHostActive,
                isDrawerVisible,
                isUserGuideVisibleOrClosing,
                reopenDrawerAfterUserGuide,
                isTvDevice,
                isTvLandscape
            ) {
                if (drawerController.openFraction > 0.02f) {
                    wasDrawerOpen = true
                } else if (wasDrawerOpen && !isDrawerVisible) {
                    wasDrawerOpen = false
                    if (!isUserGuideVisibleOrClosing && !reopenDrawerAfterUserGuide && isMainFocusHostActive) {
                        drawerInitialFocusTarget = DrawerInitialFocusTarget.THEME_SYSTEM
                        if (isTvDevice) {
                            withFrameNanos { }
                            if (!isMainHostFocused) {
                                val target = if (isTvLandscape) tvMenuFocusRequester else playFocusRequester
                                runCatching { target.requestFocus() }
                            }
                        }
                    }
                }
            }

            LaunchedEffect(
                showUserGuide,
                userGuideTransitionState.currentState,
                userGuideTransitionState.targetState,
                isTvDevice,
                isTvLandscape
            ) {
                if (showUserGuide) {
                    wasUserGuideOpen = true
                } else if (wasUserGuideOpen &&
                    !userGuideTransitionState.currentState &&
                    !userGuideTransitionState.targetState
                ) {
                    wasUserGuideOpen = false
                    if (reopenDrawerAfterUserGuide) {
                        drawerInitialFocusTarget = DrawerInitialFocusTarget.USER_GUIDE
                        drawerController.open()
                        withFrameNanos { }
                        reopenDrawerAfterUserGuide = false
                    } else if (isTvDevice) {
                        withFrameNanos { }
                        val target = if (isTvLandscape) tvMenuFocusRequester else playFocusRequester
                        runCatching { target.requestFocus() }
                    }
                }
            }

            LaunchedEffect(isAudioOnlyActive, isTvLandscape) {
                if (isAudioOnlyActive) {
                    wasAudioOnlyActive = true
                } else if (wasAudioOnlyActive) {
                    wasAudioOnlyActive = false
                    if (isTvDevice) {
                        withFrameNanos { }
                        val target = if (isTvLandscape) tvAudioOnlyFocusRequester else playFocusRequester
                        runCatching { target.requestFocus() }
                    }
                }
            }

            LaunchedEffect(isUpdateDialogVisible, isTvDevice, isTvLandscape) {
                if (isUpdateDialogVisible) {
                    wasUpdateDialogOpen = true
                } else if (wasUpdateDialogOpen) {
                    wasUpdateDialogOpen = false
                    if (isTvDevice) {
                        withFrameNanos { }
                        val target = if (isTvLandscape) tvMenuFocusRequester else playFocusRequester
                        runCatching { target.requestFocus() }
                    }
                }
            }

            TvFocusHostOverlay(
                isActive = isMainFocusHostActive,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onFocusChanged { isMainHostFocused = it.hasFocus }
                        .focusProperties {
                            canFocus = isMainFocusHostActive
                            enter = {
                                if (isMainFocusHostActive) FocusRequester.Default
                                else FocusRequester.Cancel
                            }
                        }
                ) {
                // Layer 1 (Recorded): Atmospheric backdrop + Scroll-locked Ambient Halo + Cards
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusGroup()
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

                    // Full-width top-to-bottom ambient wash
                    BackdropAmbientHalo(
                        noiseType = uiState.noiseType,
                        isPlaying = uiState.isPlaying,
                        ambientEnabled = uiState.ambientEnabled,
                        ambientHeightPx = if (isTvLandscape) {
                            0f
                        } else if (topSectionHeightPx > 0f) {
                            topSectionHeightPx + extraBelowCardPx
                        } else {
                            0f
                        },
                        translationYProvider = {
                            if (isTvLandscape) 0f
                            else -scrollState.value.toFloat() + overscrollState.offsetY.value
                        }
                    )

                    if (isTvLandscape) {
                        val leftScroll = rememberScrollState()
                        val rightScroll = rememberScrollState()
                        val rightScrollBottomClearance = if (dockHeightPx > 0) {
                            (dockHeightDp - 16.dp).coerceAtLeast(88.dp)
                        } else {
                            108.dp
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 48.dp, end = 48.dp, top = 27.dp, bottom = 27.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // TV Top Bar: Title + Live Status + D-Pad Menu Button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = glass.textPrimary
                                    )
                                    val statusLabel = if (uiState.isPlaying) {
                                        "Playing • ${uiState.noiseType.title}"
                                    } else {
                                        "Ready • ${uiState.noiseType.title}"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(glass.contentSurfaceElevated)
                                            .border(1.dp, glass.contentBorder, CircleShape)
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (uiState.isPlaying) glass.accentIce else glass.textSecondary
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val tvAudioOnlyInteraction = remember { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .liquidGlassPressScale(interactionSource = tvAudioOnlyInteraction, pressedScale = 0.95f)
                                            .focusRequester(tvAudioOnlyFocusRequester)
                                            .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp)
                                            .clip(CircleShape)
                                            .background(glass.contentSurfaceElevated)
                                            .border(1.dp, glass.contentBorder, CircleShape)
                                            .clickable(
                                                interactionSource = tvAudioOnlyInteraction,
                                                indication = androidx.compose.material3.ripple()
                                            ) { isAudioOnlyActive = true }
                                            .padding(horizontal = 18.dp, vertical = 10.dp)
                                            .testTag("tv_audio_only_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VisibilityOff,
                                            contentDescription = stringResource(R.string.cd_audio_only),
                                            tint = glass.accentIce,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.audio_only_title),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = glass.textPrimary
                                        )
                                    }

                                    val tvMenuInteraction = remember { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .liquidGlassPressScale(interactionSource = tvMenuInteraction, pressedScale = 0.95f)
                                            .focusRequester(tvMenuFocusRequester)
                                            .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp)
                                            .clip(CircleShape)
                                            .background(glass.contentSurfaceElevated)
                                            .border(1.dp, glass.contentBorder, CircleShape)
                                            .clickable(
                                                interactionSource = tvMenuInteraction,
                                                indication = androidx.compose.material3.ripple()
                                            ) { drawerController.open() }
                                            .padding(horizontal = 18.dp, vertical = 10.dp)
                                            .testTag("tv_menu_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Menu,
                                            contentDescription = stringResource(R.string.cd_open_menu),
                                            tint = glass.accentIce,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.tv_menu_button),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = glass.textPrimary
                                        )
                                    }
                                }
                            }

                            // 2-Column Landscape TV Workspace
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                // Left Column: Noise Selector + Sleep Timer
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .verticalScroll(leftScroll),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    NoiseTypeCard(
                                        selectedNoise = uiState.noiseType,
                                        onSelectNoise = onSelectNoiseType
                                    )

                                    TimerCard(
                                        timerState = uiState.timer,
                                        onPresetTap = onPresetTimerTap,
                                        onStartCustomTimer = onStartCustomTimer,
                                        onCancelTimer = onCancelTimer,
                                        onSliderTouchActive = { active ->
                                            isTimerSliderTouchActive = active
                                        },
                                        lastPresetFocusRequester = tvTimerPresetEndFocusRequester,
                                        externalSliderFocusRequester = tvTimerSliderFocusRequester
                                    )
                                }

                                // Right Column: Sound Equalizer (GEQ / PEQ)
                                Column(
                                    modifier = Modifier
                                        .weight(1.08f)
                                        .fillMaxHeight()
                                        .verticalScroll(rightScroll),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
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
                                        },
                                        masterToggleFocusRequester = tvEqMasterFocusRequester,
                                        bottomAnchorFocusRequester = tvEqBottomFocusRequester
                                    )

                                    Spacer(
                                        modifier = Modifier.height(
                                            (rightScrollBottomClearance - 16.dp).coerceAtLeast(72.dp)
                                        )
                                    )
                                }
                            }
                        }
                    } else {
                        // Phone / Tablet 1-Column Scroll Layout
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
                                        bottom = if (dockHeightPx > 0) dockHeightDp + 18.dp else navBottomFallback + 160.dp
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
                                        onSelectNoise = onSelectNoiseType
                                    )
                                }

                                // Card 2: Timer
                                TimerCard(
                                    timerState = uiState.timer,
                                    onPresetTap = onPresetTimerTap,
                                    onStartCustomTimer = onStartCustomTimer,
                                    onCancelTimer = onCancelTimer,
                                    onSliderTouchActive = { active ->
                                        isTimerSliderTouchActive = active
                                    }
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
                }

                // Layer 2: Floating Liquid Glass bottom Now Playing capsule dock
                NowPlayingBar(
                    isPlaying = uiState.isPlaying,
                    masterVolume = uiState.masterVolume,
                    backdropLayer = backdropLayer,
                    rootOriginInRoot = rootOriginInRoot,
                    onVolumeChange = onVolumeChange,
                    onTogglePlayStop = onTogglePlayStop,
                    onVolumeTouchActive = { active -> isVolumeTouchActive = active },
                    isLandscape = isLandscape,
                    isTvLandscape = isTvLandscape,
                    maxAvailableHeight = availableMaxHeight,
                    playFocusRequester = if (isTvDevice) playFocusRequester else null,
                    tvLeftFocusRequester = if (isTvDevice && isTvLandscape) {
                        if (uiState.timer.isConfigured) tvTimerPresetEndFocusRequester else tvTimerSliderFocusRequester
                    } else null,
                    tvUpFocusRequester = if (isTvDevice && isTvLandscape) {
                        if (uiState.equalizer.isEnabled) tvEqBottomFocusRequester else tvEqMasterFocusRequester
                    } else null,
                    tvFallbackTopFocusRequester = if (isTvDevice && isTvLandscape) tvEqMasterFocusRequester else null,
                    onRestingHeightChanged = { dockHeightPx = it },
                    modifier = Modifier.align(
                        if (isLandscape) Alignment.BottomEnd else Alignment.BottomCenter
                    )
                )
                }
            }

                // Layer 3: Right Side Drawer (Swipe on phone, Menu button / remote Menu key on TV)
                RightSideDrawerOverlay(
                    controller = drawerController,
                    backdropLayer = backdropLayer,
                    rootOriginInRoot = rootOriginInRoot,
                    themePreference = uiState.themePreference,
                    notificationsEnabled = uiState.notificationsEnabled,
                    ambientEnabled = uiState.ambientEnabled,
                    updateState = updateState,
                    initialFocusTarget = drawerInitialFocusTarget,
                    onSelectTheme = onSelectTheme,
                    onToggleNotifications = onToggleNotifications,
                    onToggleAmbient = onToggleAmbient,
                    onOpenUserGuide = {
                        reopenDrawerAfterUserGuide = true
                        showUserGuide = true
                    },
                    onCheckForUpdates = onCheckForUpdates,
                    onDrawerClosed = {
                        if (!showUserGuide && !reopenDrawerAfterUserGuide) {
                            drawerInitialFocusTarget = DrawerInitialFocusTarget.THEME_SYSTEM
                        }
                        if (isTvDevice && !isAudioOnlyActive && !showUserGuide && !reopenDrawerAfterUserGuide && !isUpdateDialogVisible) {
                            val target = if (isTvLandscape) tvMenuFocusRequester else playFocusRequester
                            runCatching { target.requestFocus() }
                        }
                    }
                )

                // Layer 4: GitHub Releases update prompt / download dialog
                AppUpdateDialog(
                    updateState = updateState,
                    backdropLayer = backdropLayer,
                    rootOriginInRoot = rootOriginInRoot,
                    onConfirmUpdate = onConfirmUpdate,
                    onCancelDownload = onCancelUpdateDownload,
                    onDismissPrompt = onDismissUpdatePrompt,
                    onInstallOrPermission = onInstallOrPermission,
                    onOpenReleasePage = onOpenReleasePage,
                    onRetryCheck = onCheckForUpdates
                )

                // Layer 5: Android TV Audio Only pure #000000 blackout overlay
                AudioOnlyBlackoutOverlay(
                    visible = isAudioOnlyActive,
                    isPlaying = uiState.isPlaying,
                    onExit = { isAudioOnlyActive = false }
                )
        }

        AnimatedVisibility(
            visibleState = userGuideTransitionState,
            enter = scaleIn(
                initialScale = 0.93f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            ) { fullWidth -> fullWidth },
            label = "user_guide_overlay"
        ) {
            UserGuideScreen(
                onBack = { showUserGuide = false },
                isActive = showUserGuide
            )
        }
    }
}
