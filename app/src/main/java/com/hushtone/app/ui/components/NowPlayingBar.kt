package com.hushtone.app.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hushtone.app.R
import com.hushtone.app.ui.theme.LiquidGlassBlurredSurface
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.tvFocusAppearance

/**
 * Frosted Liquid Glass bottom dock:
 * - Phone/Tablet: Full-width rounded-top dock extending through navigation bar inset.
 * - Android TV Landscape: Single-row floating dock inside overscan-safe margins with D-Pad support.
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
    isTvLandscape: Boolean = false,
    playFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    var lastNonZeroVolume by rememberSaveable { mutableFloatStateOf(0.75f) }

    LaunchedEffect(masterVolume) {
        if (masterVolume > 0.01f) {
            lastNonZeroVolume = masterVolume
        }
    }

    val isMuted = masterVolume <= 0.01f

    val buttonColor by animateColorAsState(
        targetValue = if (isPlaying) glass.accentIndigo else glass.accentIce,
        label = "playButtonColor"
    )

    val toggleMute = {
        if (isMuted) {
            onVolumeChange(lastNonZeroVolume.coerceIn(0.15f, 1f), true)
        } else {
            lastNonZeroVolume = masterVolume
            onVolumeChange(0f, true)
        }
    }

    val dockShape = if (isTvLandscape) {
        RoundedCornerShape(22.dp)
    } else {
        RoundedCornerShape(
            topStart = 26.dp,
            topEnd = 26.dp,
            bottomStart = 0.dp,
            bottomEnd = 0.dp
        )
    }

    val outerModifier = if (isTvLandscape) {
        modifier
            .fillMaxWidth()
            .padding(start = 48.dp, end = 48.dp, bottom = 20.dp)
    } else {
        modifier.fillMaxWidth()
    }

    LiquidGlassBlurredSurface(
        backdropLayer = backdropLayer,
        rootOriginInRoot = rootOriginInRoot,
        shape = dockShape,
        isHighlighted = false,
        modifier = outerModifier
    ) {
        val speakerTint by animateColorAsState(
            targetValue = if (isMuted) glass.textMuted else glass.accentIce,
            animationSpec = tween(durationMillis = 220),
            label = "speakerIconTint"
        )

        if (isTvLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MuteSpeakerButton(
                    isMuted = isMuted,
                    speakerTint = speakerTint,
                    onClick = toggleMute
                )

                Spacer(modifier = Modifier.width(6.dp))

                MinimalVolumeBar(
                    volume = masterVolume,
                    onVolumeChange = onVolumeChange,
                    onToggleMute = toggleMute,
                    onTouchActive = onVolumeTouchActive,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 18.dp)
                        .testTag("master_volume_slider")
                )

                PlayStopDockButton(
                    isPlaying = isPlaying,
                    buttonColor = buttonColor,
                    onTogglePlayStop = onTogglePlayStop,
                    modifier = Modifier
                        .widthIn(min = 190.dp, max = 240.dp)
                        .then(
                            if (playFocusRequester != null) {
                                Modifier.focusRequester(playFocusRequester)
                            } else {
                                Modifier
                            }
                        )
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                ) {
                    // Clean Bar-Only Master Volume Control + Tap Speaker Icon to Mute/Unmute
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MuteSpeakerButton(
                            isMuted = isMuted,
                            speakerTint = speakerTint,
                            onClick = toggleMute
                        )

                        Spacer(modifier = Modifier.width(2.dp))

                        MinimalVolumeBar(
                            volume = masterVolume,
                            onVolumeChange = onVolumeChange,
                            onToggleMute = toggleMute,
                            onTouchActive = onVolumeTouchActive,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                                .testTag("master_volume_slider")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    PlayStopDockButton(
                        isPlaying = isPlaying,
                        buttonColor = buttonColor,
                        onTogglePlayStop = onTogglePlayStop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (playFocusRequester != null) {
                                    Modifier.focusRequester(playFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun MuteSpeakerButton(
    isMuted: Boolean,
    speakerTint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp, focusedScale = 1.06f)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("volume_mute_button"),
        contentAlignment = Alignment.Center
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
                contentDescription = stringResource(R.string.cd_volume_icon),
                tint = speakerTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun PlayStopDockButton(
    isPlaying: Boolean,
    buttonColor: androidx.compose.ui.graphics.Color,
    onTogglePlayStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .tvFocusAppearance(shape = shape, cornerRadius = 18.dp, focusedScale = 1.02f)
            .clip(shape)
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(buttonColor, glass.accentIndigo)
                )
            )
            .border(
                width = 1.dp,
                color = glass.glassHighlightTop,
                shape = shape
            )
            .clickable(onClick = onTogglePlayStop)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag("main_play_stop_button"),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = glass.onAccent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isPlaying) "Stop" else "Play",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = glass.onAccent
            )
        }
    }
}

@Composable
private fun MinimalVolumeBar(
    volume: Float,
    onVolumeChange: (Float, Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onTouchActive: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    var widthPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }

    val displayedVolume by animateFloatAsState(
        targetValue = volume.coerceIn(0f, 1f),
        animationSpec = if (isDragging) snap() else tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "volumeBarFillAnimation"
    )

    DisposableEffect(Unit) {
        onDispose {
            isDragging = false
            onTouchActive(false)
        }
    }

    val focusShape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .height(48.dp)
            .tvFocusAppearance(shape = focusShape, cornerRadius = 14.dp, focusedScale = 1.01f)
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                            isDragging = false
                            val next = (volume - 0.05f).coerceIn(0f, 1f)
                            onVolumeChange(next, true)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            isDragging = false
                            val next = (volume + 0.05f).coerceIn(0f, 1f)
                            onVolumeChange(next, true)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                        AndroidKeyEvent.KEYCODE_ENTER,
                        AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            onToggleMute()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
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
                    val fraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                    onVolumeChange(fraction, true)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        onTouchActive(true)
                    },
                    onDragEnd = {
                        isDragging = false
                        onTouchActive(false)
                    },
                    onDragCancel = {
                        isDragging = false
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
                .padding(horizontal = 8.dp)
        ) {
            val barHeight = 8.dp.toPx()
            val topY = (size.height - barHeight) / 2f
            val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

            // Background track
            drawRoundRect(
                color = glass.glassBorder,
                topLeft = Offset(0f, topY),
                size = Size(size.width, barHeight),
                cornerRadius = corner
            )

            // Active fill bar (animates smoothly on mute/unmute/tap/D-pad, snaps 1:1 while dragging)
            val fillWidth = (size.width * displayedVolume.coerceIn(0f, 1f)).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(glass.accentIce, glass.accentIndigo)),
                    topLeft = Offset(0f, topY),
                    size = Size(fillWidth, barHeight),
                    cornerRadius = corner
                )
            }
        }
    }
}
