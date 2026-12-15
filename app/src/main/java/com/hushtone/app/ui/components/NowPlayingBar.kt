package com.hushtone.app.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hushtone.app.R
import com.hushtone.app.ui.theme.LiquidGlassBlurredSurface
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.tvFocusAppearance
import kotlinx.coroutines.delay

/**
 * Adaptive floating Liquid Glass playback & volume controls:
 * - Portrait: Bottom-left compact Volume circle that morphs rightward into a horizontal slider
 *   (3s auto-collapse) + bottom-right Play/Stop Liquid Glass capsule.
 * - Landscape (Phone, Tablet & Android TV): Anchored in the bottom-right safe corner as a vertical
 *   stack with Volume directly above Play/Stop, morphing upward into a vertical slider pill
 *   (mute icon at bottom, 3s auto-collapse).
 */
@Composable
fun NowPlayingBar(
    isPlaying: Boolean,
    masterVolume: Float,
    backdropLayer: GraphicsLayer?,
    rootOriginInRoot: Offset,
    onVolumeChange: (Float, Boolean) -> Unit,
    onTogglePlayStop: () -> Unit,
    onVolumeTouchActive: (Boolean) -> Unit = {},
    isLandscape: Boolean = false,
    isTvLandscape: Boolean = false,
    maxAvailableHeight: Dp = 640.dp,
    playFocusRequester: FocusRequester? = null,
    onRestingHeightChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    val isTvDevice = rememberIsTvDevice()
    var lastNonZeroVolume by rememberSaveable { mutableFloatStateOf(0.75f) }
    var isVolumeExpanded by rememberSaveable { mutableStateOf(false) }
    var wasVolumeExpanded by remember { mutableStateOf(false) }
    var isExpandedVolumeFocused by remember { mutableStateOf(false) }
    var shouldRestoreCollapsedFocus by remember { mutableStateOf(false) }
    var isSliderDragging by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }

    val collapsedVolumeFocusRequester = remember { FocusRequester() }
    val sliderFocusRequester = remember { FocusRequester() }

    LaunchedEffect(masterVolume) {
        if (masterVolume > 0.01f) {
            lastNonZeroVolume = masterVolume
        }
    }

    val collapseVolume: () -> Unit = {
        shouldRestoreCollapsedFocus = isExpandedVolumeFocused
        isVolumeExpanded = false
    }

    // Auto-collapse expanded volume capsule 3 seconds after the last touch/key interaction
    LaunchedEffect(isVolumeExpanded, isSliderDragging, interactionTick) {
        if (isVolumeExpanded && !isSliderDragging) {
            delay(3000L)
            collapseVolume()
        }
    }

    LaunchedEffect(isVolumeExpanded) {
        if (!isVolumeExpanded) {
            onVolumeTouchActive(false)
        }
    }

    BackHandler(enabled = isVolumeExpanded) {
        collapseVolume()
    }

    val isMuted = masterVolume <= 0.01f

    val toggleMute = {
        interactionTick++
        if (isMuted) {
            onVolumeChange(lastNonZeroVolume.coerceIn(0.15f, 1f), true)
        } else {
            lastNonZeroVolume = masterVolume
            onVolumeChange(0f, true)
        }
    }

    val speakerTint by animateColorAsState(
        targetValue = if (isMuted) glass.textMuted else glass.textPrimary,
        animationSpec = tween(durationMillis = 220),
        label = "speakerIconTint"
    )

    if (isLandscape) {
        // Landscape (Phone, Tablet & TV): Bottom-right corner stack (Volume above Play/Stop)
        val stackContainerModifier = if (isTvLandscape) {
            modifier.padding(end = 48.dp, bottom = 20.dp)
        } else {
            modifier
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Bottom)
                )
                .padding(end = 16.dp, bottom = 10.dp)
        }

        val collapsedSize = 54.dp
        val safeTopReserve = if (isTvLandscape) 104.dp else 40.dp
        val restingPlayReserve = collapsedSize + 10.dp + if (isTvLandscape) 20.dp else 36.dp
        val expandedVerticalHeight = (maxAvailableHeight - safeTopReserve - restingPlayReserve)
            .coerceIn(140.dp, 224.dp)

        val capsuleHeight by animateDpAsState(
            targetValue = if (isVolumeExpanded) expandedVerticalHeight else collapsedSize,
            animationSpec = spring(
                dampingRatio = 0.84f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "volumeVerticalCapsuleHeight"
        )

        Column(
            modifier = stackContainerModifier,
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val expandInteraction = remember { MutableInteractionSource() }

            // Top of stack: Liquid Glass Volume capsule expanding upward
            LiquidGlassBlurredSurface(
                backdropLayer = backdropLayer,
                rootOriginInRoot = rootOriginInRoot,
                shape = CircleShape,
                cornerRadiusHint = 27.dp,
                refractionStrength = 10.dp,
                isHighlighted = isVolumeExpanded,
                modifier = Modifier
                    .width(collapsedSize)
                    .height(capsuleHeight)
                    .then(
                        if (!isVolumeExpanded) {
                            Modifier
                                .liquidGlassPressScale(
                                    interactionSource = expandInteraction,
                                    pressedScale = 0.92f
                                )
                                .focusRequester(collapsedVolumeFocusRequester)
                                .then(
                                    if (playFocusRequester != null) {
                                        Modifier.focusProperties { down = playFocusRequester }
                                    } else {
                                        Modifier
                                    }
                                )
                                .tvFocusAppearance(
                                    shape = CircleShape,
                                    cornerRadius = 27.dp,
                                    focusedScale = 1.05f
                                )
                                .clickable(
                                    interactionSource = expandInteraction,
                                    indication = androidx.compose.material3.ripple()
                                ) {
                                    interactionTick++
                                    isVolumeExpanded = true
                                }
                                .testTag("volume_expand_button")
                        } else {
                            Modifier
                        }
                    )
            ) {
                AnimatedContent(
                    targetState = isVolumeExpanded,
                    transitionSpec = {
                        fadeIn(tween(durationMillis = 200)) togetherWith
                            fadeOut(tween(durationMillis = 140))
                    },
                    label = "volumeVerticalCapsuleContent"
                ) { expanded ->
                    if (!expanded) {
                        LaunchedEffect(wasVolumeExpanded, isTvDevice) {
                            if (wasVolumeExpanded) {
                                wasVolumeExpanded = false
                                isExpandedVolumeFocused = false
                                if (isTvDevice && shouldRestoreCollapsedFocus) {
                                    shouldRestoreCollapsedFocus = false
                                    runCatching { collapsedVolumeFocusRequester.requestFocus() }
                                } else {
                                    shouldRestoreCollapsedFocus = false
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            SpeakerIconGlyph(
                                isMuted = isMuted,
                                tint = speakerTint,
                                contentDescription = stringResource(R.string.cd_volume_expand)
                            )
                        }
                    } else {
                        LaunchedEffect(isTvDevice) {
                            wasVolumeExpanded = true
                            if (isTvDevice) {
                                runCatching { sliderFocusRequester.requestFocus() }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .onFocusChanged { isExpandedVolumeFocused = it.hasFocus }
                                .padding(top = 10.dp, bottom = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            MinimalVerticalVolumeBar(
                                volume = masterVolume,
                                onVolumeChange = { value, commit ->
                                    interactionTick++
                                    onVolumeChange(value, commit)
                                },
                                onToggleMute = toggleMute,
                                onCollapse = collapseVolume,
                                onTouchActive = onVolumeTouchActive,
                                onDraggingChanged = { dragging ->
                                    isSliderDragging = dragging
                                    if (!dragging) {
                                        interactionTick++
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .focusRequester(sliderFocusRequester)
                                    .testTag("master_volume_slider")
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            // Mute/unmute speaker sits at the bottom of the upward capsule
                            MuteSpeakerButton(
                                isMuted = isMuted,
                                speakerTint = speakerTint,
                                onClick = toggleMute
                            )
                        }
                    }
                }
            }

            // Bottom of stack: Liquid Glass Play/Stop capsule anchored in bottom-right corner
            val tvExtraStackReservePx = with(density) {
                (if (isTvLandscape) 84.dp else 18.dp).roundToPx()
            }
            PlayStopGlassCapsule(
                isPlaying = isPlaying,
                backdropLayer = backdropLayer,
                rootOriginInRoot = rootOriginInRoot,
                isTvLandscape = isTvLandscape,
                onTogglePlayStop = onTogglePlayStop,
                modifier = Modifier
                    .onSizeChanged { size ->
                        onRestingHeightChanged(size.height + tvExtraStackReservePx)
                    }
                    .then(
                        if (playFocusRequester != null) {
                            Modifier
                                .focusRequester(playFocusRequester)
                                .focusProperties {
                                    up = if (isVolumeExpanded) sliderFocusRequester else collapsedVolumeFocusRequester
                                }
                        } else {
                            Modifier
                        }
                    )
            )
        }
    } else {
        // Portrait: Bottom-left morphing Volume capsule (expands rightward) + bottom-right Play/Stop
        val rowModifier = modifier
            .onSizeChanged { onRestingHeightChanged(it.height) }
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
            .widthIn(max = 600.dp)
            .fillMaxWidth()

        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val collapsedSize = 54.dp
                val expandedTargetWidth = minOf(maxWidth, 340.dp).coerceAtLeast(collapsedSize)

                val capsuleWidth by animateDpAsState(
                    targetValue = if (isVolumeExpanded) expandedTargetWidth else collapsedSize,
                    animationSpec = spring(
                        dampingRatio = 0.84f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "volumeCapsuleWidth"
                )

                val expandInteraction = remember { MutableInteractionSource() }

                LiquidGlassBlurredSurface(
                    backdropLayer = backdropLayer,
                    rootOriginInRoot = rootOriginInRoot,
                    shape = CircleShape,
                    cornerRadiusHint = 27.dp,
                    refractionStrength = 10.dp,
                    isHighlighted = isVolumeExpanded,
                    modifier = Modifier
                        .width(capsuleWidth)
                        .height(collapsedSize)
                        .then(
                            if (!isVolumeExpanded) {
                                Modifier
                                    .liquidGlassPressScale(
                                        interactionSource = expandInteraction,
                                        pressedScale = 0.92f
                                    )
                                    .focusRequester(collapsedVolumeFocusRequester)
                                    .tvFocusAppearance(
                                        shape = CircleShape,
                                        cornerRadius = 27.dp,
                                        focusedScale = 1.05f
                                    )
                                    .clickable(
                                        interactionSource = expandInteraction,
                                        indication = androidx.compose.material3.ripple()
                                    ) {
                                        interactionTick++
                                        isVolumeExpanded = true
                                    }
                                    .testTag("volume_expand_button")
                            } else {
                                Modifier
                            }
                        )
                ) {
                    AnimatedContent(
                        targetState = isVolumeExpanded,
                        transitionSpec = {
                            fadeIn(tween(durationMillis = 200)) togetherWith
                                fadeOut(tween(durationMillis = 140))
                        },
                        label = "volumeCapsuleContent"
                    ) { expanded ->
                        if (!expanded) {
                            LaunchedEffect(wasVolumeExpanded, isTvDevice) {
                                if (wasVolumeExpanded) {
                                    wasVolumeExpanded = false
                                    isExpandedVolumeFocused = false
                                    if (isTvDevice && shouldRestoreCollapsedFocus) {
                                        shouldRestoreCollapsedFocus = false
                                        runCatching { collapsedVolumeFocusRequester.requestFocus() }
                                    } else {
                                        shouldRestoreCollapsedFocus = false
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                SpeakerIconGlyph(
                                    isMuted = isMuted,
                                    tint = speakerTint,
                                    contentDescription = stringResource(R.string.cd_volume_expand)
                                )
                            }
                        } else {
                            LaunchedEffect(isTvDevice) {
                                wasVolumeExpanded = true
                                if (isTvDevice) {
                                    runCatching { sliderFocusRequester.requestFocus() }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onFocusChanged { isExpandedVolumeFocused = it.hasFocus }
                                    .padding(start = 4.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MuteSpeakerButton(
                                    isMuted = isMuted,
                                    speakerTint = speakerTint,
                                    onClick = toggleMute
                                )

                                Spacer(modifier = Modifier.width(2.dp))

                                MinimalHorizontalVolumeBar(
                                    volume = masterVolume,
                                    onVolumeChange = { value, commit ->
                                        interactionTick++
                                        onVolumeChange(value, commit)
                                    },
                                    onToggleMute = toggleMute,
                                    onCollapse = collapseVolume,
                                    onTouchActive = onVolumeTouchActive,
                                    onDraggingChanged = { dragging ->
                                        isSliderDragging = dragging
                                        if (!dragging) {
                                            interactionTick++
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(sliderFocusRequester)
                                        .testTag("master_volume_slider")
                                )
                            }
                        }
                    }
                }
            }

            PlayStopGlassCapsule(
                isPlaying = isPlaying,
                backdropLayer = backdropLayer,
                rootOriginInRoot = rootOriginInRoot,
                isTvLandscape = false,
                onTogglePlayStop = onTogglePlayStop,
                modifier = if (playFocusRequester != null) {
                    Modifier.focusRequester(playFocusRequester)
                } else {
                    Modifier
                }
            )
        }
    }
}

@Composable
private fun SpeakerIconGlyph(
    isMuted: Boolean,
    tint: Color,
    contentDescription: String
) {
    AnimatedContent(
        targetState = isMuted,
        contentAlignment = Alignment.Center,
        transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(initialScale = 0.78f, animationSpec = tween(200))) togetherWith
                (fadeOut(tween(140)) + scaleOut(targetScale = 0.78f, animationSpec = tween(140)))
        },
        label = "speakerMuteIconTransition"
    ) { muted ->
        Icon(
            imageVector = if (muted) {
                Icons.AutoMirrored.Rounded.VolumeOff
            } else {
                Icons.AutoMirrored.Rounded.VolumeUp
            },
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun MuteSpeakerButton(
    isMuted: Boolean,
    speakerTint: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(46.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.90f)
            .tvFocusAppearance(shape = CircleShape, cornerRadius = 23.dp, focusedScale = 1.06f)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag("volume_mute_button"),
        contentAlignment = Alignment.Center
    ) {
        SpeakerIconGlyph(
            isMuted = isMuted,
            tint = speakerTint,
            contentDescription = stringResource(R.string.cd_volume_icon)
        )
    }
}

@Composable
private fun PlayStopGlassCapsule(
    isPlaying: Boolean,
    backdropLayer: GraphicsLayer?,
    rootOriginInRoot: Offset,
    isTvLandscape: Boolean,
    onTogglePlayStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val activeGlassFill = if (isPlaying) {
        lerp(Color(0x9E202026), Color(0x8AFFFFFF), glass.lightProgress)
    } else {
        null
    }

    LiquidGlassBlurredSurface(
        backdropLayer = backdropLayer,
        rootOriginInRoot = rootOriginInRoot,
        shape = CircleShape,
        cornerRadiusHint = 27.dp,
        refractionStrength = 10.dp,
        isHighlighted = isPlaying,
        surfaceFillOverride = activeGlassFill,
        modifier = modifier
            .heightIn(min = 54.dp)
            .widthIn(min = if (isTvLandscape) 136.dp else 116.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.955f)
            .tvFocusAppearance(shape = CircleShape, cornerRadius = 27.dp, focusedScale = 1.04f)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onTogglePlayStop
            )
            .testTag("main_play_stop_button")
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 54.dp)
                .padding(horizontal = 22.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = glass.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPlaying) "Stop" else "Play",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glass.textPrimary
                )
            }
        }
    }
}

@Composable
private fun MinimalVerticalVolumeBar(
    volume: Float,
    onVolumeChange: (Float, Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onCollapse: () -> Unit,
    onTouchActive: (Boolean) -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val isTvDevice = rememberIsTvDevice()
    var heightPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var isSliderFocused by remember { mutableStateOf(false) }

    val displayedVolume by animateFloatAsState(
        targetValue = volume.coerceIn(0f, 1f),
        animationSpec = if (isDragging) snap() else tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "verticalVolumeFillAnimation"
    )
    val thumbScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.24f
            isSliderFocused && isTvDevice -> 1.12f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "verticalVolumeThumbScale"
    )

    DisposableEffect(Unit) {
        onDispose {
            isDragging = false
            onDraggingChanged(false)
            onTouchActive(false)
        }
    }

    Box(
        modifier = modifier
            .width(48.dp)
            .onFocusChanged { isSliderFocused = it.isFocused }
            .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp, focusedScale = 1.025f)
            .onKeyEvent { event ->
                when (event.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        if (event.type == KeyEventType.KeyDown) {
                            isDragging = false
                            val next = (volume + 0.05f).coerceIn(0f, 1f)
                            onVolumeChange(next, true)
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (event.type == KeyEventType.KeyDown) {
                            isDragging = false
                            val next = (volume - 0.05f).coerceIn(0f, 1f)
                            onVolumeChange(next, true)
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        if (event.type == KeyEventType.KeyDown) {
                            onToggleMute()
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_BACK -> {
                        if (event.type == KeyEventType.KeyUp) {
                            onCollapse()
                        }
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val anyPressed = event.changes.any { it.pressed }
                            onTouchActive(anyPressed)
                        }
                    } finally {
                        onTouchActive(false)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    isDragging = false
                    onDraggingChanged(false)
                    val fraction = (1f - (offset.y / heightPx.toFloat())).coerceIn(0f, 1f)
                    onVolumeChange(fraction, true)
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        isDragging = true
                        onDraggingChanged(true)
                        onTouchActive(true)
                    },
                    onDragEnd = {
                        isDragging = false
                        onDraggingChanged(false)
                        onTouchActive(false)
                    },
                    onDragCancel = {
                        isDragging = false
                        onDraggingChanged(false)
                        onTouchActive(false)
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val fraction = (1f - (change.position.y / heightPx.toFloat())).coerceIn(0f, 1f)
                        onVolumeChange(fraction, false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            val barWidth = 7.dp.toPx()
            val leftX = (size.width - barWidth) / 2f
            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

            drawRoundRect(
                color = glass.glassBorder.copy(alpha = 0.45f),
                topLeft = Offset(leftX, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = corner
            )

            val fraction = displayedVolume.coerceIn(0f, 1f)
            val fillHeight = (size.height * fraction).coerceAtLeast(0f)
            if (fillHeight > 0f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(glass.accentIce, glass.accentIndigo)),
                    topLeft = Offset(leftX, size.height - fillHeight),
                    size = Size(barWidth, fillHeight),
                    cornerRadius = corner
                )
            }

            // Interactive Liquid Glass capsule thumb
            val thumbWidth = 22.dp.toPx() * thumbScale
            val thumbHeight = 14.dp.toPx() * thumbScale
            val centerY = (size.height * (1f - fraction)).coerceIn(
                thumbHeight / 2f,
                (size.height - thumbHeight / 2f).coerceAtLeast(thumbHeight / 2f)
            )
            val thumbTopLeft = Offset((size.width - thumbWidth) / 2f, centerY - thumbHeight / 2f)
            val thumbCorner = CornerRadius(thumbHeight / 2f, thumbHeight / 2f)

            drawRoundRect(
                color = if (isDragging) Color.White else Color.White.copy(alpha = if (glass.isDark) 0.96f else 0.98f),
                topLeft = thumbTopLeft,
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = thumbCorner
            )
            drawRoundRect(
                color = when {
                    isDragging && glass.isDark -> Color(0xB3000000)
                    isDragging -> glass.accentIce
                    else -> Color(0x4D000000)
                },
                topLeft = thumbTopLeft,
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = thumbCorner,
                style = Stroke(width = if (isDragging) 1.6.dp.toPx() else 1.2.dp.toPx())
            )
        }
    }
}

@Composable
private fun MinimalHorizontalVolumeBar(
    volume: Float,
    onVolumeChange: (Float, Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onCollapse: () -> Unit,
    onTouchActive: (Boolean) -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val isTvDevice = rememberIsTvDevice()
    var widthPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var isSliderFocused by remember { mutableStateOf(false) }

    val displayedVolume by animateFloatAsState(
        targetValue = volume.coerceIn(0f, 1f),
        animationSpec = if (isDragging) snap() else tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "volumeBarFillAnimation"
    )
    val thumbScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.24f
            isSliderFocused && isTvDevice -> 1.12f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "volumeThumbScale"
    )

    DisposableEffect(Unit) {
        onDispose {
            isDragging = false
            onDraggingChanged(false)
            onTouchActive(false)
        }
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { isSliderFocused = it.isFocused }
            .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp, focusedScale = 1.025f)
            .onKeyEvent { event ->
                when (event.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (event.type == KeyEventType.KeyDown) {
                            isDragging = false
                            val next = (volume - 0.05f).coerceIn(0f, 1f)
                            onVolumeChange(next, true)
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (event.type == KeyEventType.KeyDown) {
                            isDragging = false
                            val next = (volume + 0.05f).coerceIn(0f, 1f)
                            onVolumeChange(next, true)
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        if (event.type == KeyEventType.KeyDown) {
                            onToggleMute()
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_BACK -> {
                        if (event.type == KeyEventType.KeyUp) {
                            onCollapse()
                        }
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val anyPressed = event.changes.any { it.pressed }
                            onTouchActive(anyPressed)
                        }
                    } finally {
                        onTouchActive(false)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    isDragging = false
                    onDraggingChanged(false)
                    val fraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                    onVolumeChange(fraction, true)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        onDraggingChanged(true)
                        onTouchActive(true)
                    },
                    onDragEnd = {
                        isDragging = false
                        onDraggingChanged(false)
                        onTouchActive(false)
                    },
                    onDragCancel = {
                        isDragging = false
                        onDraggingChanged(false)
                        onTouchActive(false)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        onVolumeChange(fraction, false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp)
        ) {
            val barHeight = 7.dp.toPx()
            val topY = (size.height - barHeight) / 2f
            val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

            drawRoundRect(
                color = glass.glassBorder.copy(alpha = 0.45f),
                topLeft = Offset(0f, topY),
                size = Size(size.width, barHeight),
                cornerRadius = corner
            )

            val fraction = displayedVolume.coerceIn(0f, 1f)
            val fillWidth = (size.width * fraction).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(glass.accentIce, glass.accentIndigo)),
                    topLeft = Offset(0f, topY),
                    size = Size(fillWidth, barHeight),
                    cornerRadius = corner
                )
            }

            // Interactive Liquid Glass capsule thumb
            val thumbWidth = 22.dp.toPx() * thumbScale
            val thumbHeight = 14.dp.toPx() * thumbScale
            val centerX = (size.width * fraction).coerceIn(
                thumbWidth / 2f,
                (size.width - thumbWidth / 2f).coerceAtLeast(thumbWidth / 2f)
            )
            val thumbTopLeft = Offset(centerX - thumbWidth / 2f, (size.height - thumbHeight) / 2f)
            val thumbCorner = CornerRadius(thumbHeight / 2f, thumbHeight / 2f)

            drawRoundRect(
                color = if (isDragging) Color.White else Color.White.copy(alpha = if (glass.isDark) 0.96f else 0.98f),
                topLeft = thumbTopLeft,
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = thumbCorner
            )
            drawRoundRect(
                color = when {
                    isDragging && glass.isDark -> Color(0xB3000000)
                    isDragging -> glass.accentIce
                    else -> Color(0x4D000000)
                },
                topLeft = thumbTopLeft,
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = thumbCorner,
                style = Stroke(width = if (isDragging) 1.6.dp.toPx() else 1.2.dp.toPx())
            )
        }
    }
}
