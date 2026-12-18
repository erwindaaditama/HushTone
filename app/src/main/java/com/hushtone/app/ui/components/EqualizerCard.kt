package com.hushtone.app.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hushtone.app.dsp.AudioDspEngine
import com.hushtone.app.model.EqualizerMode
import com.hushtone.app.model.EqualizerSettings
import com.hushtone.app.model.GRAPHIC_EQ_FREQUENCIES_HZ
import com.hushtone.app.model.HighCutConfig
import com.hushtone.app.model.LowCutConfig
import com.hushtone.app.model.ParametricBandConfig
import com.hushtone.app.model.defaultParametricBands
import com.hushtone.app.model.formatFrequencyCompact
import com.hushtone.app.model.formatFrequencyLabel
import com.hushtone.app.model.hasGraphicChanges
import com.hushtone.app.model.hasParametricChanges
import com.hushtone.app.ui.theme.ContentSurfaceCard
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.LocalTvFocusActive
import com.hushtone.app.ui.theme.LocalTvFocusHost
import com.hushtone.app.ui.theme.MonoNumericStyle
import com.hushtone.app.ui.theme.SlidingFocusOverlayContainer
import com.hushtone.app.ui.theme.TvFocusRect
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.rememberSlidingSelectorController
import com.hushtone.app.ui.theme.slidingSelectorItem
import com.hushtone.app.ui.theme.tvFocusAppearance
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.roundToInt

private enum class ParametricNodeTarget(
    val shortLabel: String,
    val bandIndex: Int? = null
) {
    LOW_CUT("LC"),
    BAND_1("1", 0),
    BAND_2("2", 1),
    BAND_3("3", 2),
    BAND_4("4", 3),
    HIGH_CUT("HC")
}

@Composable
fun EqualizerCard(
    eqSettings: EqualizerSettings,
    dspEngine: AudioDspEngine,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectMode: (EqualizerMode) -> Unit,
    onGraphicBandChange: (Int, Float) -> Unit,
    onResetGraphic: () -> Unit,
    onUpdateLowCut: (LowCutConfig) -> Unit,
    onUpdateHighCut: (HighCutConfig) -> Unit,
    onSelectParametricBand: (Int) -> Unit,
    onUpdateParametricBand: (ParametricBandConfig) -> Unit,
    onResetParametric: () -> Unit,
    onParametricGraphTouchActive: (Boolean) -> Unit = {},
    masterToggleFocusRequester: FocusRequester? = null,
    bottomAnchorFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current

    ContentSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
        isHighlighted = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Equalizer",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )

                val switchInteraction = remember { MutableInteractionSource() }
                var isSwitchFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .then(
                            if (masterToggleFocusRequester != null) {
                                Modifier.focusRequester(masterToggleFocusRequester)
                            } else {
                                Modifier
                            }
                        )
                        .onFocusChanged { isSwitchFocused = it.isFocused }
                        .toggleable(
                            value = eqSettings.isEnabled,
                            interactionSource = switchInteraction,
                            indication = null,
                            role = Role.Switch,
                            onValueChange = onToggleEnabled
                        )
                        .testTag("eq_master_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 52.dp, height = 32.dp)
                            .tvFocusAppearance(
                                shape = CircleShape,
                                cornerRadius = 16.dp,
                                focusedScale = 1.06f,
                                focusedOverride = isSwitchFocused
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Switch(
                            checked = eqSettings.isEnabled,
                            onCheckedChange = null,
                            interactionSource = switchInteraction,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = glass.onControlAccent,
                                checkedTrackColor = glass.controlAccent,
                                uncheckedThumbColor = glass.textSecondary,
                                uncheckedTrackColor = glass.contentInnerWell,
                                uncheckedBorderColor = glass.contentBorder
                            ),
                            modifier = Modifier.focusProperties { canFocus = false }
                        )
                    }
                }
            }

            // Hidden by default when Off; revealed smoothly when toggled On
            AnimatedVisibility(
                visible = eqSettings.isEnabled,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                ) {
                    // Mode Tabs: GEQ | PEQ (Spring-Gliding Capsule Track & Focus)
                    val modeTabController = rememberSlidingSelectorController()
                    val selectedModeIdx = EqualizerMode.entries.indexOf(eqSettings.mode).coerceAtLeast(0)
                    SlidingFocusOverlayContainer(
                        controller = modeTabController,
                        cornerRadius = 22.dp,
                        selectedIndex = selectedModeIdx,
                        selectedFillColor = glass.controlAccent,
                        selectedBorderColor = glass.glassHighlightTop,
                        selectedBorderWidth = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(glass.contentInnerWell)
                            .border(1.dp, glass.contentBorder, CircleShape)
                            .padding(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EqualizerMode.entries.forEachIndexed { index, mode ->
                                val selected = mode == eqSettings.mode
                                val tabInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .slidingSelectorItem(modeTabController, index)
                                        .liquidGlassPressScale(interactionSource = tabInteraction, pressedScale = 0.96f)
                                        .tvFocusAppearance(
                                            shape = CircleShape,
                                            cornerRadius = 22.dp,
                                            showRing = LocalTvFocusHost.current != null
                                        )
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = tabInteraction,
                                            indication = androidx.compose.material3.ripple()
                                        ) { onSelectMode(mode) }
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                        .testTag(
                                            if (mode == EqualizerMode.GRAPHIC_11_BAND) "eq_tab_graphic"
                                             else "eq_tab_parametric"
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) glass.onControlAccent else glass.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    when (eqSettings.mode) {
                        EqualizerMode.GRAPHIC_11_BAND -> {
                            Graphic11BandPanel(
                                eqSettings = eqSettings,
                                onBandChange = onGraphicBandChange,
                                onReset = onResetGraphic,
                                bottomAnchorFocusRequester = bottomAnchorFocusRequester
                            )
                        }

                        EqualizerMode.PARAMETRIC -> {
                            PureGraphParametricPanel(
                                eqSettings = eqSettings,
                                dspEngine = dspEngine,
                                onUpdateLowCut = onUpdateLowCut,
                                onUpdateHighCut = onUpdateHighCut,
                                onSelectBand = onSelectParametricBand,
                                onUpdateBand = onUpdateParametricBand,
                                onReset = onResetParametric,
                                onGraphTouchActive = onParametricGraphTouchActive,
                                bottomAnchorFocusRequester = bottomAnchorFocusRequester
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 11-Band Graphic EQ (GEQ) fitting all 11 slim vertical bars across the card width with zero horizontal scroll.
 * Conditional Reset button expands smoothly below the EQ box so the bars never jump.
 */
@Composable
private fun Graphic11BandPanel(
    eqSettings: EqualizerSettings,
    onBandChange: (Int, Float) -> Unit,
    onReset: () -> Unit,
    bottomAnchorFocusRequester: FocusRequester? = null
) {
    val glass = LocalLiquidGlass.current
    val hasChanges = eqSettings.hasGraphicChanges()

    Column(modifier = Modifier.fillMaxWidth()) {
        val geqFocusController = rememberSlidingSelectorController()
        SlidingFocusOverlayContainer(
            controller = geqFocusController,
            cornerRadius = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(glass.contentInnerWell)
                .border(1.dp, glass.contentBorder, RoundedCornerShape(16.dp))
                .padding(vertical = 12.dp, horizontal = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                GRAPHIC_EQ_FREQUENCIES_HZ.forEachIndexed { index, freqHz ->
                    val gain = eqSettings.graphicBandsDb.getOrElse(index) { 0f }
                    val isRightmostBand = index == GRAPHIC_EQ_FREQUENCIES_HZ.lastIndex
                    SlimVerticalMixerBar(
                        freqLabel = formatFrequencyCompact(freqHz),
                        gainDb = gain,
                        onGainChange = { newGain -> onBandChange(index, newGain) },
                        onResetBand = { onBandChange(index, 0f) },
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (isRightmostBand && bottomAnchorFocusRequester != null) {
                                    Modifier.focusRequester(bottomAnchorFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .slidingSelectorItem(geqFocusController, index)
                            .testTag("eq_graphic_band_$index")
                    )
                }
            }
        }

        // Smoothly expands below the EQ box so the bars remain completely stationary
        AnimatedVisibility(
            visible = hasChanges,
            enter = expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = spring(
                    dampingRatio = 0.9f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ResetPillButton(
                    label = "Reset EQ",
                    onClick = onReset,
                    modifier = Modifier.testTag("eq_graphic_reset")
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SlimVerticalMixerBar(
    freqLabel: String,
    gainDb: Float,
    onGainChange: (Float) -> Unit,
    onResetBand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var trackHeightPx by remember { mutableIntStateOf(1) }
    var columnTopInRootPx by remember { mutableFloatStateOf(0f) }
    var trackTopInRootPx by remember { mutableFloatStateOf(0f) }
    var hasTrackLayout by remember { mutableStateOf(false) }
    var isDraggingTouch by remember { mutableStateOf(false) }
    var currentValue by remember(gainDb) { mutableFloatStateOf(gainDb) }
    var isEditing by remember { mutableStateOf(false) }
    var okHoldJob by remember { mutableStateOf<Job?>(null) }
    var okLongPressFired by remember { mutableStateOf(false) }
    val latestGainDb by rememberUpdatedState(gainDb)
    val latestOnResetBand by rememberUpdatedState(onResetBand)

    val animatedGainDb by animateFloatAsState(
        targetValue = gainDb.coerceIn(-12f, 12f),
        animationSpec = if (isDraggingTouch) snap() else spring(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "geqThumbGainAnimation"
    )

    DisposableEffect(Unit) {
        onDispose {
            okHoldJob?.cancel()
            okHoldJob = null
        }
    }

    val compactDb = remember(gainDb) {
        val rounded = (gainDb * 10f).roundToInt() / 10f
        when {
            rounded > -0.05f && rounded < 0.05f -> "0"
            rounded % 1f == 0f -> {
                val intVal = rounded.roundToInt()
                if (intVal > 0) "+$intVal" else "$intVal"
            }
            rounded > 0f -> String.format("+%.1f", rounded)
            else -> String.format("%.1f", rounded)
        }
    }

    val bandShape = RoundedCornerShape(10.dp)
    val padYPx = with(LocalDensity.current) { 10.dp.toPx() }
    val thumbFocusBaseW = with(LocalDensity.current) { 16.dp.toPx() }
    val thumbFocusBaseH = with(LocalDensity.current) { 11.dp.toPx() }

    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    columnTopInRootPx = coords.positionInRoot().y
                }
            }
            .onFocusChanged {
                if (!it.isFocused) {
                    isEditing = false
                    okHoldJob?.cancel()
                    okHoldJob = null
                    okLongPressFired = false
                }
            }
            .tvFocusAppearance(
                shape = CircleShape,
                cornerRadius = 8.dp,
                focusedScale = if (isEditing) 1.24f else 1.18f,
                ringColorOverride = if (isEditing) glass.controlAccent else null,
                showRing = isEditing || LocalTvFocusHost.current != null,
                customFocusBoundsProvider = { containerWidthPx, _ ->
                    if (!hasTrackLayout || trackHeightPx <= 1) {
                        null
                    } else {
                        val trackTopOffset = (trackTopInRootPx - columnTopInRootPx).coerceAtLeast(0f)
                        val usableHeight = (trackHeightPx.toFloat() - padYPx * 2f).coerceAtLeast(1f)
                        val normalized = ((animatedGainDb + 12f) / 24f).coerceIn(0f, 1f)
                        val thumbYInTrack = padYPx + usableHeight * (1f - normalized)
                        val thumbCenterX = containerWidthPx * 0.5f
                        val thumbCenterY = trackTopOffset + thumbYInTrack
                        TvFocusRect(
                            leftPx = thumbCenterX - thumbFocusBaseW * 0.5f,
                            topPx = thumbCenterY - thumbFocusBaseH * 0.5f,
                            widthPx = thumbFocusBaseW,
                            heightPx = thumbFocusBaseH,
                            cornerRadiusPx = thumbFocusBaseH * 0.5f
                        )
                    }
                }
            )
            .clip(bandShape)
            .onKeyEvent { event ->
                when (event.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (event.nativeKeyEvent.repeatCount == 0) {
                                    okLongPressFired = false
                                    okHoldJob?.cancel()
                                    okHoldJob = scope.launch {
                                        delay(450L)
                                        okLongPressFired = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentValue = 0f
                                        latestOnResetBand()
                                        isEditing = false
                                    }
                                } else if (!okLongPressFired &&
                                    (event.nativeKeyEvent.isLongPress || event.nativeKeyEvent.repeatCount >= 6)
                                ) {
                                    okHoldJob?.cancel()
                                    okHoldJob = null
                                    okLongPressFired = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentValue = 0f
                                    latestOnResetBand()
                                    isEditing = false
                                }
                                true
                            }
                            KeyEventType.KeyUp -> {
                                okHoldJob?.cancel()
                                okHoldJob = null
                                if (!okLongPressFired) {
                                    isEditing = !isEditing
                                }
                                okLongPressFired = false
                                true
                            }
                            else -> false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_BACK,
                    AndroidKeyEvent.KEYCODE_ESCAPE -> {
                        if (event.type == KeyEventType.KeyDown && isEditing) {
                            isEditing = false
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        if (event.type == KeyEventType.KeyDown && isEditing) {
                            val next = (((latestGainDb + 0.5f) * 2f).roundToInt() / 2f).coerceIn(-12f, 12f)
                            currentValue = next
                            onGainChange(next)
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (event.type == KeyEventType.KeyDown && isEditing) {
                            val next = (((latestGainDb - 0.5f) * 2f).roundToInt() / 2f).coerceIn(-12f, 12f)
                            currentValue = next
                            onGainChange(next)
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT,
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        event.type == KeyEventType.KeyDown && isEditing
                    }
                    AndroidKeyEvent.KEYCODE_DEL,
                    AndroidKeyEvent.KEYCODE_FORWARD_DEL -> {
                        if (event.type == KeyEventType.KeyDown) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentValue = 0f
                            latestOnResetBand()
                            isEditing = false
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .focusable()
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = compactDb,
            style = MonoNumericStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
            color = if (gainDb > 0.05f || gainDb < -0.05f) glass.controlAccent else glass.textSecondary,
            maxLines = 1,
            softWrap = false
        )

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        trackTopInRootPx = coords.positionInRoot().y
                        hasTrackLayout = true
                    }
                }
                .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            currentValue = 0f
                            onResetBand()
                        },
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentValue = 0f
                            onResetBand()
                        },
                        onTap = { offset ->
                            val frac = 1f - (offset.y / trackHeightPx.toFloat()).coerceIn(0f, 1f)
                            val mapped = ((frac * 24f) - 12f).coerceIn(-12f, 12f)
                            val snapped = (mapped * 2f).roundToInt() / 2f
                            currentValue = snapped
                            onGainChange(snapped)
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            isDraggingTouch = true
                            currentValue = gainDb
                        },
                        onDragEnd = { isDraggingTouch = false },
                        onDragCancel = { isDraggingTouch = false },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val deltaDb = -(dragAmount / trackHeightPx.toFloat()) * 24f
                            currentValue = (currentValue + deltaDb).coerceIn(-12f, 12f)
                            val snapped = (currentValue * 10f).roundToInt() / 10f
                            onGainChange(snapped)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackWidth = 4.dp.toPx()
                val centerX = size.width / 2f
                val padY = 10.dp.toPx()
                val usableHeight = (size.height - padY * 2f).coerceAtLeast(1f)
                val centerY = padY + usableHeight / 2f

                drawRoundRect(
                    color = glass.glassBorder,
                    topLeft = Offset(centerX - trackWidth / 2f, padY),
                    size = Size(trackWidth, usableHeight),
                    cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
                )

                drawLine(
                    color = glass.textMuted.copy(alpha = 0.65f),
                    start = Offset(centerX - 7.dp.toPx(), centerY),
                    end = Offset(centerX + 7.dp.toPx(), centerY),
                    strokeWidth = 1.dp.toPx()
                )

                val normalized = ((animatedGainDb + 12f) / 24f).coerceIn(0f, 1f)
                val thumbY = padY + usableHeight * (1f - normalized)

                val fillTop = minOf(centerY, thumbY)
                val fillHeight = kotlin.math.abs(centerY - thumbY)
                if (fillHeight > 1f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(glass.controlAccent, glass.controlAccent.copy(alpha = 0.70f))),
                        topLeft = Offset(centerX - trackWidth / 2f, fillTop),
                        size = Size(trackWidth, fillHeight),
                        cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
                    )
                }

                if (isEditing) {
                    drawCircle(
                        color = glass.controlAccent.copy(alpha = 0.24f),
                        radius = 14.dp.toPx(),
                        center = Offset(centerX, thumbY)
                    )
                }

                val thumbScaleFactor = if (isEditing) 1.12f else 1f
                val thumbW = 14.dp.toPx() * thumbScaleFactor
                val thumbH = 9.dp.toPx() * thumbScaleFactor
                val thumbTopLeft = Offset(centerX - thumbW / 2f, thumbY - thumbH / 2f)
                val thumbCorner = CornerRadius(thumbH / 2f, thumbH / 2f)
                drawRoundRect(
                    color = if (isEditing) glass.controlAccent else glass.textPrimary,
                    topLeft = thumbTopLeft,
                    size = Size(thumbW, thumbH),
                    cornerRadius = thumbCorner
                )
                drawRoundRect(
                    color = glass.onControlAccent.copy(alpha = if (isEditing) 0.9f else 0.72f),
                    topLeft = thumbTopLeft,
                    size = Size(thumbW, thumbH),
                    cornerRadius = thumbCorner,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .combinedClickable(
                    onClick = {},
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentValue = 0f
                        onResetBand()
                    }
                )
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = freqLabel,
                style = MonoNumericStyle.copy(fontSize = 9.sp),
                color = glass.textSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Pure-graph Parametric EQ (PEQ) with zero node selector buttons above the graph:
 * - All 6 nodes (LC, 1, 2, 3, 4, HC) sit directly inside the graph, starting along the 0 dB center line
 * - LC and HC stay on the 0 dB center line and move horizontally for cutoff frequency; pinch adjusts Q
 * - Bands 1-4 drag in 2D (Frequency X, Gain dB Y); pinch adjusts Q
 * - Long-press any node directly on the graph to reset that node
 * - Conditional Reset button expands smoothly below the graph box
 */
@Composable
private fun PureGraphParametricPanel(
    eqSettings: EqualizerSettings,
    dspEngine: AudioDspEngine,
    onUpdateLowCut: (LowCutConfig) -> Unit,
    onUpdateHighCut: (HighCutConfig) -> Unit,
    onSelectBand: (Int) -> Unit,
    onUpdateBand: (ParametricBandConfig) -> Unit,
    onReset: () -> Unit,
    onGraphTouchActive: (Boolean) -> Unit,
    bottomAnchorFocusRequester: FocusRequester? = null
) {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    DisposableEffect(Unit) {
        onDispose { onGraphTouchActive(false) }
    }

    var activeNode by remember {
        mutableStateOf(
            when (eqSettings.selectedParametricBand.coerceIn(0, 3)) {
                0 -> ParametricNodeTarget.BAND_1
                1 -> ParametricNodeTarget.BAND_2
                2 -> ParametricNodeTarget.BAND_3
                else -> ParametricNodeTarget.BAND_4
            }
        )
    }

    val latestSettings by rememberUpdatedState(eqSettings)
    val latestNode by rememberUpdatedState(activeNode)
    val hasChanges = eqSettings.hasParametricChanges()

    val selectedEnabled = when (activeNode) {
        ParametricNodeTarget.LOW_CUT -> eqSettings.lowCut.enabled
        ParametricNodeTarget.HIGH_CUT -> eqSettings.highCut.enabled
        ParametricNodeTarget.BAND_1 -> eqSettings.parametricBands[0].enabled
        ParametricNodeTarget.BAND_2 -> eqSettings.parametricBands[1].enabled
        ParametricNodeTarget.BAND_3 -> eqSettings.parametricBands[2].enabled
        ParametricNodeTarget.BAND_4 -> eqSettings.parametricBands[3].enabled
    }

    val selectedSummary = when (activeNode) {
        ParametricNodeTarget.LOW_CUT -> {
            "LC • ${formatFrequencyLabel(eqSettings.lowCut.frequencyHz)} • Q ${String.format("%.2f", eqSettings.lowCut.qFactor)}"
        }
        ParametricNodeTarget.HIGH_CUT -> {
            "HC • ${formatFrequencyLabel(eqSettings.highCut.frequencyHz)} • Q ${String.format("%.2f", eqSettings.highCut.qFactor)}"
        }
        else -> {
            val idx = activeNode.bandIndex ?: 0
            val band = eqSettings.parametricBands[idx]
            "B${idx + 1} • ${formatFrequencyLabel(band.frequencyHz)} • ${String.format("%+.1f dB", band.gainDb)} • Q ${String.format("%.2f", band.qFactor)}"
        }
    }

    fun resetSingleNode(node: ParametricNodeTarget) {
        when (node) {
            ParametricNodeTarget.LOW_CUT -> onUpdateLowCut(LowCutConfig())
            ParametricNodeTarget.HIGH_CUT -> onUpdateHighCut(HighCutConfig())
            else -> {
                val idx = node.bandIndex ?: return
                val defaults = defaultParametricBands()
                onUpdateBand(defaults[idx])
            }
        }
    }

    val toggleFocusRequester = remember { FocusRequester() }
    val nodeFocusRequesters = remember {
        ParametricNodeTarget.entries.associateWith { FocusRequester() }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact Readout + Active Node On/Bypass Toggle (zero node buttons above graph)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedSummary,
                style = MaterialTheme.typography.labelMedium.merge(MonoNumericStyle),
                color = if (selectedEnabled) glass.controlAccent else glass.textMuted,
                modifier = Modifier.weight(1f)
            )

            val toggleInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .focusRequester(toggleFocusRequester)
                    .focusProperties {
                        down = nodeFocusRequesters[activeNode] ?: FocusRequester.Default
                    }
                    .onKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN
                        ) {
                            val targetRequester = nodeFocusRequesters[activeNode]
                                ?: nodeFocusRequesters[ParametricNodeTarget.BAND_1]
                            if (targetRequester != null) {
                                runCatching { targetRequester.requestFocus() }
                                true
                            } else {
                                false
                            }
                        } else {
                            false
                        }
                    }
                    .liquidGlassPressScale(interactionSource = toggleInteraction, pressedScale = 0.95f)
                    .tvFocusAppearance(shape = RoundedCornerShape(50), cornerRadius = 18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (selectedEnabled) glass.controlAccent.copy(alpha = 0.2f)
                        else glass.contentInnerWell
                    )
                    .border(
                        1.dp,
                        if (selectedEnabled) glass.controlAccent else glass.contentBorder,
                        RoundedCornerShape(50)
                    )
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = androidx.compose.material3.ripple()
                    ) {
                        when (activeNode) {
                            ParametricNodeTarget.LOW_CUT ->
                                onUpdateLowCut(eqSettings.lowCut.copy(enabled = !eqSettings.lowCut.enabled))
                            ParametricNodeTarget.HIGH_CUT ->
                                onUpdateHighCut(eqSettings.highCut.copy(enabled = !eqSettings.highCut.enabled))
                            else -> {
                                val idx = activeNode.bandIndex ?: return@clickable
                                val b = eqSettings.parametricBands[idx]
                                onUpdateBand(b.copy(enabled = !b.enabled))
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("param_selected_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedEnabled) "On" else "Bypass",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedEnabled) glass.controlAccent else glass.textSecondary
                )
            }
        }

        // D-Pad Node Selector & Adjustment Strip (shown on Android TV / keyboard navigation)
        val isTvDevice = rememberIsTvDevice()
        val inputModeManager = LocalInputModeManager.current
        val isDpadStripVisible = LocalTvFocusActive.current
            ?: (isTvDevice || inputModeManager.inputMode != InputMode.Touch)
        if (isDpadStripVisible) {
            val peqNodeController = rememberSlidingSelectorController()
            SlidingFocusOverlayContainer(
                controller = peqNodeController,
                cornerRadius = 20.dp,
                selectedIndex = activeNode.ordinal,
                selectedFillColor = glass.controlAccent.copy(alpha = 0.22f),
                selectedBorderColor = glass.controlAccent,
                selectedBorderWidth = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ParametricNodeTarget.entries.forEach { target ->
                        val isSelected = target == activeNode
                        var isAdjustingNode by remember(target) { mutableStateOf(false) }
                        var okHoldJob by remember(target) { mutableStateOf<Job?>(null) }
                        var okLongPressFired by remember(target) { mutableStateOf(false) }
                        val pillShape = CircleShape

                        DisposableEffect(target) {
                            onDispose {
                                okHoldJob?.cancel()
                                okHoldJob = null
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .slidingSelectorItem(peqNodeController, target.ordinal)
                                .focusRequester(nodeFocusRequesters.getValue(target))
                                .then(
                                    if (target == ParametricNodeTarget.HIGH_CUT && bottomAnchorFocusRequester != null) {
                                        Modifier.focusRequester(bottomAnchorFocusRequester)
                                    } else {
                                        Modifier
                                    }
                                )
                                .focusProperties {
                                    if (!isAdjustingNode) {
                                        up = toggleFocusRequester
                                    }
                                }
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        activeNode = target
                                        target.bandIndex?.let { onSelectBand(it) }
                                    } else {
                                        isAdjustingNode = false
                                        okHoldJob?.cancel()
                                        okHoldJob = null
                                        okLongPressFired = false
                                    }
                                }
                                .tvFocusAppearance(
                                    shape = pillShape,
                                    cornerRadius = 20.dp,
                                    ringColorOverride = if (isAdjustingNode) glass.controlAccent else null,
                                    showRing = isAdjustingNode || LocalTvFocusHost.current != null
                                )
                                .clip(pillShape)
                                .background(
                                    when {
                                        isAdjustingNode -> glass.controlAccent.copy(alpha = 0.28f)
                                        isSelected -> Color.Transparent
                                        else -> glass.contentInnerWell
                                    }
                                )
                                .border(
                                    1.dp,
                                    when {
                                        isAdjustingNode -> glass.controlAccent
                                        isSelected -> Color.Transparent
                                        else -> glass.contentBorder
                                    },
                                    pillShape
                                )
                                .onKeyEvent { event ->
                                    val settings = latestSettings
                                    when (event.nativeKeyEvent.keyCode) {
                                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                                        AndroidKeyEvent.KEYCODE_ENTER,
                                        AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                            when (event.type) {
                                                KeyEventType.KeyDown -> {
                                                    if (event.nativeKeyEvent.repeatCount == 0) {
                                                        okLongPressFired = false
                                                        okHoldJob?.cancel()
                                                        okHoldJob = scope.launch {
                                                            delay(450L)
                                                            okLongPressFired = true
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            resetSingleNode(target)
                                                            isAdjustingNode = false
                                                        }
                                                    } else if (!okLongPressFired &&
                                                        (event.nativeKeyEvent.isLongPress || event.nativeKeyEvent.repeatCount >= 6)
                                                    ) {
                                                        okHoldJob?.cancel()
                                                        okHoldJob = null
                                                        okLongPressFired = true
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        resetSingleNode(target)
                                                        isAdjustingNode = false
                                                    }
                                                    true
                                                }
                                                KeyEventType.KeyUp -> {
                                                    okHoldJob?.cancel()
                                                    okHoldJob = null
                                                    if (!okLongPressFired) {
                                                        isAdjustingNode = !isAdjustingNode
                                                    }
                                                    okLongPressFired = false
                                                    true
                                                }
                                                else -> false
                                            }
                                        }
                                        AndroidKeyEvent.KEYCODE_BACK,
                                        AndroidKeyEvent.KEYCODE_ESCAPE -> {
                                            if (event.type == KeyEventType.KeyDown && isAdjustingNode) {
                                                isAdjustingNode = false
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        AndroidKeyEvent.KEYCODE_DEL,
                                        AndroidKeyEvent.KEYCODE_FORWARD_DEL -> {
                                            if (event.type == KeyEventType.KeyDown) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                resetSingleNode(target)
                                                isAdjustingNode = false
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_LEFT,
                                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                            if (event.type != KeyEventType.KeyDown || !isAdjustingNode) {
                                                return@onKeyEvent false
                                            }
                                            val stepFactor = if (event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT) 1.08f else 1f / 1.08f
                                            when (target) {
                                                ParametricNodeTarget.LOW_CUT -> {
                                                    val nextFreq = (settings.lowCut.frequencyHz * stepFactor).coerceIn(20f, 500f)
                                                    onUpdateLowCut(settings.lowCut.copy(enabled = true, frequencyHz = nextFreq.roundToInt().toFloat()))
                                                }
                                                ParametricNodeTarget.HIGH_CUT -> {
                                                    val nextFreq = (settings.highCut.frequencyHz * stepFactor).coerceIn(1000f, 20000f)
                                                    onUpdateHighCut(settings.highCut.copy(enabled = true, frequencyHz = nextFreq.roundToInt().toFloat()))
                                                }
                                                else -> {
                                                    val idx = target.bandIndex ?: return@onKeyEvent false
                                                    val band = settings.parametricBands[idx]
                                                    val nextFreq = (band.frequencyHz * stepFactor).coerceIn(20f, 20000f)
                                                    onUpdateBand(band.copy(enabled = true, frequencyHz = nextFreq.roundToInt().toFloat()))
                                                }
                                            }
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                                            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                                            if (!isAdjustingNode) {
                                                runCatching { toggleFocusRequester.requestFocus() }
                                                return@onKeyEvent true
                                            }
                                            when (target) {
                                                ParametricNodeTarget.LOW_CUT -> {
                                                    val nextQ = (settings.lowCut.qFactor + 0.1f).coerceIn(0.5f, 4.0f)
                                                    onUpdateLowCut(settings.lowCut.copy(enabled = true, qFactor = (nextQ * 100f).roundToInt() / 100f))
                                                }
                                                ParametricNodeTarget.HIGH_CUT -> {
                                                    val nextQ = (settings.highCut.qFactor + 0.1f).coerceIn(0.5f, 4.0f)
                                                    onUpdateHighCut(settings.highCut.copy(enabled = true, qFactor = (nextQ * 100f).roundToInt() / 100f))
                                                }
                                                else -> {
                                                    val idx = target.bandIndex ?: return@onKeyEvent false
                                                    val band = settings.parametricBands[idx]
                                                    val nextGain = (((band.gainDb + 0.5f) * 2f).roundToInt() / 2f).coerceIn(-12f, 12f)
                                                    onUpdateBand(band.copy(enabled = true, gainDb = nextGain))
                                                }
                                            }
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                            if (event.type != KeyEventType.KeyDown || !isAdjustingNode) {
                                                return@onKeyEvent false
                                            }
                                            when (target) {
                                                ParametricNodeTarget.LOW_CUT -> {
                                                    val nextQ = (settings.lowCut.qFactor - 0.1f).coerceIn(0.5f, 4.0f)
                                                    onUpdateLowCut(settings.lowCut.copy(enabled = true, qFactor = (nextQ * 100f).roundToInt() / 100f))
                                                }
                                                ParametricNodeTarget.HIGH_CUT -> {
                                                    val nextQ = (settings.highCut.qFactor - 0.1f).coerceIn(0.5f, 4.0f)
                                                    onUpdateHighCut(settings.highCut.copy(enabled = true, qFactor = (nextQ * 100f).roundToInt() / 100f))
                                                }
                                                else -> {
                                                    val idx = target.bandIndex ?: return@onKeyEvent false
                                                    val band = settings.parametricBands[idx]
                                                    val nextGain = (((band.gainDb - 0.5f) * 2f).roundToInt() / 2f).coerceIn(-12f, 12f)
                                                    onUpdateBand(band.copy(enabled = true, gainDb = nextGain))
                                                }
                                            }
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                .focusable()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = target.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected || isAdjustingNode) glass.controlAccent else glass.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Interactive Frequency Response Graph (LC, 1, 2, 3, 4, HC on 0 dB center line)
        var canvasSize by remember { mutableStateOf(Size(1f, 1f)) }
        val hitRadiusPx = with(density) { 36.dp.toPx() }
        val edgePadPx = with(density) { 18.dp.toPx() }
        val minLog = remember { ln(20.0) }
        val maxLog = remember { ln(20000.0) }

        fun freqToX(freqHz: Float, width: Float): Float {
            val usableW = (width - edgePadPx * 2f).coerceAtLeast(1f)
            val frac = ((ln(freqHz.coerceIn(20f, 20000f).toDouble()) - minLog) / (maxLog - minLog)).toFloat()
            return (edgePadPx + frac * usableW).coerceIn(edgePadPx, (width - edgePadPx).coerceAtLeast(edgePadPx))
        }

        fun xToFreq(x: Float, width: Float): Float {
            val usableW = (width - edgePadPx * 2f).coerceAtLeast(1f)
            val frac = ((x - edgePadPx) / usableW).coerceIn(0f, 1f)
            return exp(minLog + frac * (maxLog - minLog)).toFloat()
        }

        fun dbToY(db: Float, height: Float): Float {
            val clamped = db.coerceIn(-15f, 15f)
            return ((0.5f - clamped / 30f) * height).coerceIn(0f, height)
        }

        fun yToDb(y: Float, height: Float): Float {
            val norm = (0.5f - (y / height.coerceAtLeast(1f))) * 30f
            return norm.coerceIn(-12f, 12f)
        }

        // LC and HC are anchored directly along the 0 dB horizontal center line alongside bands 1..4
        fun nodePosition(target: ParametricNodeTarget, settings: EqualizerSettings, size: Size): Offset {
            val centerY = dbToY(0f, size.height)
            return when (target) {
                ParametricNodeTarget.LOW_CUT -> Offset(
                    x = freqToX(settings.lowCut.frequencyHz, size.width),
                    y = centerY
                )
                ParametricNodeTarget.HIGH_CUT -> Offset(
                    x = freqToX(settings.highCut.frequencyHz, size.width),
                    y = centerY
                )
                else -> {
                    val idx = target.bandIndex ?: 0
                    val band = settings.parametricBands[idx]
                    Offset(
                        x = freqToX(band.frequencyHz, size.width),
                        y = dbToY(band.gainDb, size.height)
                    )
                }
            }
        }

        val curveSampleFreqs = remember {
            FloatArray(PEQ_CURVE_STEPS + 1) { i ->
                val frac = i / PEQ_CURVE_STEPS.toFloat()
                exp(minLog + frac * (maxLog - minLog)).toFloat()
            }
        }
        val curveSampleDb = remember(eqSettings, dspEngine) {
            FloatArray(PEQ_CURVE_STEPS + 1) { i ->
                dspEngine.computeCombinedResponseDb(curveSampleFreqs[i].toDouble(), eqSettings).toFloat()
            }
        }
        val curvePath = remember { Path() }
        val fillPath = remember { Path() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(256.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(glass.contentInnerWell)
                .border(1.dp, glass.contentBorder, RoundedCornerShape(16.dp))
                .onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var prevPinchDist: Float? = null
                        var downOrigin: Offset? = null
                        var longPressJob: Job? = null
                        var longPressFired = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    onGraphTouchActive(false)
                                    longPressJob?.cancel()
                                    longPressJob = null
                                    prevPinchDist = null
                                    downOrigin = null
                                    longPressFired = false
                                    continue
                                }

                                onGraphTouchActive(true)

                                if (pressed.size >= 2) {
                                    longPressJob?.cancel()
                                    longPressJob = null
                                    downOrigin = null
                                    val p0 = pressed[0].position
                                    val p1 = pressed[1].position
                                    val dist = hypot(p0.x - p1.x, p0.y - p1.y).coerceAtLeast(10f)
                                    val lastDist = prevPinchDist
                                    if (lastDist != null && lastDist > 10f) {
                                        val ratio = (dist / lastDist).coerceIn(0.85f, 1.18f)
                                        val settings = latestSettings
                                        when (val node = latestNode) {
                                            ParametricNodeTarget.LOW_CUT -> {
                                                val nextQ = (settings.lowCut.qFactor / ratio).coerceIn(0.5f, 4.0f)
                                                onUpdateLowCut(
                                                    settings.lowCut.copy(
                                                        enabled = true,
                                                        qFactor = (nextQ * 100f).roundToInt() / 100f
                                                    )
                                                )
                                            }
                                            ParametricNodeTarget.HIGH_CUT -> {
                                                val nextQ = (settings.highCut.qFactor / ratio).coerceIn(0.5f, 4.0f)
                                                onUpdateHighCut(
                                                    settings.highCut.copy(
                                                        enabled = true,
                                                        qFactor = (nextQ * 100f).roundToInt() / 100f
                                                    )
                                                )
                                            }
                                            else -> {
                                                node.bandIndex?.let { idx ->
                                                    val band = settings.parametricBands[idx]
                                                    val nextQ = (band.qFactor / ratio).coerceIn(0.3f, 10.0f)
                                                    onUpdateBand(
                                                        band.copy(
                                                            enabled = true,
                                                            qFactor = (nextQ * 100f).roundToInt() / 100f
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    prevPinchDist = dist
                                    pressed.forEach { it.consume() }
                                } else {
                                    prevPinchDist = null
                                    val change = pressed[0]
                                    val settings = latestSettings

                                    if (!change.previousPressed && change.pressed) {
                                        longPressFired = false
                                        downOrigin = change.position

                                        var hitNode: ParametricNodeTarget? = null
                                        var minDist = Float.MAX_VALUE
                                        ParametricNodeTarget.entries.forEach { target ->
                                            val nodePos = nodePosition(target, settings, canvasSize)
                                            val d = hypot(change.position.x - nodePos.x, change.position.y - nodePos.y)
                                            if (d < hitRadiusPx && d < minDist) {
                                                minDist = d
                                                hitNode = target
                                            }
                                        }

                                        hitNode?.let { matched ->
                                            activeNode = matched
                                            matched.bandIndex?.let { onSelectBand(it) }

                                            longPressJob?.cancel()
                                            longPressJob = scope.launch {
                                                delay(viewConfig.longPressTimeoutMillis)
                                                longPressFired = true
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                resetSingleNode(matched)
                                            }
                                        }
                                    }

                                    val origin = downOrigin
                                    val movedDist = if (origin != null) {
                                        hypot(change.position.x - origin.x, change.position.y - origin.y)
                                    } else {
                                        0f
                                    }

                                    if (movedDist > viewConfig.touchSlop) {
                                        longPressJob?.cancel()
                                        longPressJob = null
                                    }

                                    if (!longPressFired && change.position != change.previousPosition && movedDist > 1f) {
                                        val pos = change.position
                                        when (val node = latestNode) {
                                            // LC & HC move horizontally only along the 0 dB center line
                                            ParametricNodeTarget.LOW_CUT -> {
                                                val freq = xToFreq(pos.x, canvasSize.width).coerceIn(20f, 500f)
                                                onUpdateLowCut(
                                                    settings.lowCut.copy(
                                                        enabled = true,
                                                        frequencyHz = freq.roundToInt().toFloat()
                                                    )
                                                )
                                            }
                                            ParametricNodeTarget.HIGH_CUT -> {
                                                val freq = xToFreq(pos.x, canvasSize.width).coerceIn(1000f, 20000f)
                                                onUpdateHighCut(
                                                    settings.highCut.copy(
                                                        enabled = true,
                                                        frequencyHz = freq.roundToInt().toFloat()
                                                    )
                                                )
                                            }
                                            else -> {
                                                node.bandIndex?.let { idx ->
                                                    val band = settings.parametricBands[idx]
                                                    val freq = xToFreq(pos.x, canvasSize.width).coerceIn(20f, 20000f)
                                                    val gain = yToDb(pos.y, canvasSize.height)
                                                    onUpdateBand(
                                                        band.copy(
                                                            enabled = true,
                                                            frequencyHz = freq.roundToInt().toFloat(),
                                                            gainDb = (gain * 10f).roundToInt() / 10f
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    change.consume()
                                }
                            }
                        } finally {
                            longPressJob?.cancel()
                            onGraphTouchActive(false)
                        }
                    }
                }
                .testTag("parametric_interactive_graph")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val midY = h / 2f

                // Horizontal dB Grid Lines (+12, +6, 0, -6, -12)
                for (dbLine in PEQ_DB_GRID_LINES) {
                    val y = dbToY(dbLine, h)
                    drawLine(
                        color = if (dbLine == 0f) glass.glassBorder.copy(alpha = 0.85f)
                        else glass.glassBorder.copy(alpha = 0.4f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (dbLine == 0f) 1.3.dp.toPx() else 0.8.dp.toPx()
                    )
                }

                // Vertical Log Frequency Grid Lines (100 Hz, 1 kHz, 10 kHz)
                for ((hz, label) in PEQ_FREQ_GRID_LINES) {
                    val x = freqToX(hz, w)
                    drawLine(
                        color = glass.glassBorder.copy(alpha = 0.4f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    drawFreqLabel(
                        textMeasurer = textMeasurer,
                        text = label,
                        x = x + 3.dp.toPx(),
                        y = h - 16.dp.toPx(),
                        color = glass.textMuted
                    )
                }

                // Combined Frequency Response Curve (reusing Paths & cached response samples)
                curvePath.reset()
                fillPath.reset()

                for (i in 0..PEQ_CURVE_STEPS) {
                    val x = when (i) {
                        0 -> 0f
                        PEQ_CURVE_STEPS -> w
                        else -> freqToX(curveSampleFreqs[i], w)
                    }
                    val y = dbToY(curveSampleDb[i], h)
                    if (i == 0) {
                        curvePath.moveTo(x, y)
                        fillPath.moveTo(x, midY)
                        fillPath.lineTo(x, y)
                    } else {
                        curvePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, midY)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            glass.controlAccent.copy(alpha = 0.28f),
                            glass.controlAccent.copy(alpha = 0.04f)
                        )
                    )
                )
                drawPath(
                    path = curvePath,
                    brush = Brush.horizontalGradient(listOf(glass.controlAccent, glass.controlAccent.copy(alpha = 0.85f))),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Draw All 6 Interactive Control Nodes Directly on Canvas (LC, 1..4, HC)
                ParametricNodeTarget.entries.forEach { target ->
                    val pos = nodePosition(target, eqSettings, size)
                    val isSelected = target == activeNode
                    val isNodeEnabled = when (target) {
                        ParametricNodeTarget.LOW_CUT -> eqSettings.lowCut.enabled
                        ParametricNodeTarget.HIGH_CUT -> eqSettings.highCut.enabled
                        else -> eqSettings.parametricBands[target.bandIndex ?: 0].enabled
                    }

                    val nodeRadius = if (isSelected) 13.dp.toPx() else 10.dp.toPx()
                    val nodeColor = when {
                        isSelected -> glass.controlAccent
                        isNodeEnabled -> glass.controlAccent.copy(alpha = 0.90f)
                        else -> glass.textMuted
                    }

                    if (isSelected) {
                        drawCircle(
                            color = glass.controlAccent.copy(alpha = 0.25f),
                            radius = 22.dp.toPx(),
                            center = pos
                        )
                    }

                    drawCircle(
                        color = if (isNodeEnabled) nodeColor else glass.glassSurfaceElevated,
                        radius = nodeRadius,
                        center = pos
                    )
                    drawCircle(
                        color = if (isSelected) glass.textPrimary else nodeColor,
                        radius = nodeRadius,
                        center = pos,
                        style = Stroke(width = if (isSelected) 2.dp.toPx() else 1.2.dp.toPx())
                    )

                    val layout = textMeasurer.measure(
                        text = target.shortLabel,
                        style = TextStyle(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isNodeEnabled) glass.onControlAccent else glass.textSecondary
                        )
                    )
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(
                            pos.x - layout.size.width / 2f,
                            pos.y - layout.size.height / 2f
                        )
                    )
                }
            }
        }

        // Smoothly expands below the graph box so the graph never jumps
        AnimatedVisibility(
            visible = hasChanges,
            enter = expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = spring(
                    dampingRatio = 0.9f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeOut()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ResetPillButton(
                    label = "Reset EQ",
                    onClick = onReset,
                    modifier = Modifier.testTag("eq_parametric_reset")
                )
            }
        }
    }
}

private const val PEQ_CURVE_STEPS = 84
private val PEQ_DB_GRID_LINES = floatArrayOf(-12f, -6f, 0f, 6f, 12f)
private val PEQ_FREQ_GRID_LINES = listOf(100f to "100", 1000f to "1k", 10000f to "10k")

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFreqLabel(
    textMeasurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    color: Color
) {
    val result = textMeasurer.measure(
        text = text,
        style = MonoNumericStyle.copy(fontSize = 9.sp, color = color)
    )
    drawText(
        textLayoutResult = result,
        topLeft = Offset(
            x.coerceAtMost(size.width - result.size.width - 4f),
            y.coerceAtLeast(2f)
        )
    )
}

@Composable
private fun ResetPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.95f)
            .tvFocusAppearance(shape = CircleShape, cornerRadius = 18.dp)
            .clip(CircleShape)
            .background(glass.contentInnerWell)
            .border(1.dp, glass.contentBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = label,
                tint = glass.controlAccent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = glass.textPrimary
            )
        }
    }
}
