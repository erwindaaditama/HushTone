package com.hushtone.app.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hushtone.app.R
import com.hushtone.app.model.SLEEP_TIMER_MAX_SECONDS
import com.hushtone.app.model.SLEEP_TIMER_PRESET_15M_MS
import com.hushtone.app.model.SLEEP_TIMER_PRESET_1H_MS
import com.hushtone.app.model.SLEEP_TIMER_PRESET_2H_MS
import com.hushtone.app.model.SLEEP_TIMER_PRESET_30M_MS
import com.hushtone.app.model.SLEEP_TIMER_SLIDER_STOPS_MS
import com.hushtone.app.model.TimerState
import com.hushtone.app.model.buildSleepTimerCountdownScaleLabels
import com.hushtone.app.model.formatCompactSleepTimerDuration
import com.hushtone.app.model.sleepTimerDurationToFraction
import com.hushtone.app.model.sleepTimerFractionToStopIndex
import com.hushtone.app.ui.theme.ContentSurfaceCard
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.LocalTvFocusHost
import com.hushtone.app.ui.theme.MonoNumericStyle
import com.hushtone.app.ui.theme.SlidingFocusOverlayContainer
import com.hushtone.app.ui.theme.TvFocusRect
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.rememberSlidingSelectorController
import com.hushtone.app.ui.theme.slidingSelectorItem
import com.hushtone.app.ui.theme.tvFocusAppearance
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class InlineEditField {
    HOURS,
    MINUTES
}

private val MAJOR_SLIDER_STOP_LABELS = listOf(
    0 to "0",
    3 to "15m",
    6 to "1h",
    9 to "5h",
    12 to "12h"
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TimerCard(
    timerState: TimerState,
    onPresetTap: (Long) -> Unit,
    onStartCustomTimer: (Long) -> Unit,
    onCancelTimer: () -> Unit,
    onSliderTouchActive: (Boolean) -> Unit = {},
    lastPresetFocusRequester: FocusRequester? = null,
    externalSliderFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isTvDevice = rememberIsTvDevice()
    val coroutineScope = rememberCoroutineScope()

    var isScrubbing by remember { mutableStateOf(false) }
    var isDpadScrubbing by remember { mutableStateOf(false) }
    var scrubStopIndex by remember { mutableIntStateOf(0) }
    var dpadSettleJob by remember { mutableStateOf<Job?>(null) }

    var isInlineEditing by rememberSaveable { mutableStateOf(false) }
    var hoursInput by rememberSaveable { mutableStateOf("") }
    var minutesInput by rememberSaveable { mutableStateOf("") }
    var shakeTriggerToken by remember { mutableIntStateOf(0) }
    var pendingFocusField by remember { mutableStateOf<InlineEditField?>(null) }

    val hoursFocusRequester = remember { FocusRequester() }
    val minutesFocusRequester = remember { FocusRequester() }
    val cancelFocusRequester = remember { FocusRequester() }
    val editTriggerFocusRequester = remember { FocusRequester() }
    val internalSliderFocusRequester = remember { FocusRequester() }
    val sliderFocusRequester = externalSliderFocusRequester ?: internalSliderFocusRequester
    val shakeOffset = remember { Animatable(0f) }
    var wasInlineEditing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            dpadSettleJob?.cancel()
            dpadSettleJob = null
        }
    }

    val parsedHours = hoursInput.toLongOrNull() ?: 0L
    val parsedMinutes = minutesInput.toLongOrNull() ?: 0L
    val editedTotalMinutes = parsedHours * 60L + parsedMinutes
    val isOverLimit = isInlineEditing && editedTotalMinutes > (12L * 60L)
    val isInlineError = isOverLimit
    val errorColor = Color(0xFFF87171)

    LaunchedEffect(isOverLimit) {
        if (isOverLimit) {
            shakeTriggerToken++
        }
    }

    LaunchedEffect(shakeTriggerToken) {
        if (shakeTriggerToken > 0) {
            shakeOffset.snapTo(0f)
            val deltas = listOf(-12f, 12f, -8f, 8f, -5f, 5f, 0f)
            deltas.forEach { target ->
                shakeOffset.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 36)
                )
            }
        }
    }

    LaunchedEffect(isInlineEditing, pendingFocusField, isTvDevice) {
        if (isInlineEditing) {
            wasInlineEditing = true
            val target = pendingFocusField
            if (target != null) {
                withFrameNanos { }
                val requester = when (target) {
                    InlineEditField.HOURS -> hoursFocusRequester
                    InlineEditField.MINUTES -> minutesFocusRequester
                }
                runCatching { requester.requestFocus() }
                if (!isTvDevice) {
                    keyboardController?.show()
                }
                pendingFocusField = null
            }
        } else if (wasInlineEditing) {
            wasInlineEditing = false
            if (isTvDevice) {
                withFrameNanos { }
                runCatching { editTriggerFocusRequester.requestFocus() }
            }
        }
    }

    fun exitInlineEditing() {
        isInlineEditing = false
        shakeTriggerToken = 0
        pendingFocusField = null
        keyboardController?.hide()
    }

    fun enterInlineEditing(initialField: InlineEditField = InlineEditField.HOURS) {
        shakeTriggerToken = 0
        if (timerState.isConfigured && timerState.remainingMs > 0L) {
            val totalMins = ((timerState.remainingMs + 59_999L) / 60_000L)
                .coerceIn(1L, 12L * 60L)
            val hrs = totalMins / 60L
            val mins = totalMins % 60L
            hoursInput = if (hrs > 0L) hrs.toString() else ""
            minutesInput = if (mins > 0L) mins.toString() else ""
        } else {
            hoursInput = ""
            minutesInput = ""
        }
        isInlineEditing = true
        pendingFocusField = initialField
    }

    fun submitInlineEditing() {
        when {
            editedTotalMinutes > (12L * 60L) -> {
                shakeTriggerToken++
            }
            editedTotalMinutes <= 0L -> {
                exitInlineEditing()
            }
            else -> {
                val targetMs = editedTotalMinutes * 60_000L
                exitInlineEditing()
                onStartCustomTimer(targetMs)
            }
        }
    }

    BackHandler(enabled = isInlineEditing) {
        exitInlineEditing()
    }

    val isCountdownScale = !isScrubbing &&
        !isDpadScrubbing &&
        timerState.isConfigured &&
        timerState.totalDurationMs > 0L

    val scaleLabels = remember(isCountdownScale, timerState.totalDurationMs) {
        if (isCountdownScale) {
            buildSleepTimerCountdownScaleLabels(timerState.totalDurationMs)
        } else {
            MAJOR_SLIDER_STOP_LABELS
        }
    }

    val isActivelyAdjusting = isScrubbing || isDpadScrubbing
    val scrubMs = SLEEP_TIMER_SLIDER_STOPS_MS.getOrElse(scrubStopIndex) { 0L }
    val displayedDurationMs = if (isScrubbing) {
        scrubMs
    } else if (timerState.isConfigured) {
        timerState.remainingMs
    } else {
        0L
    }

    val isDisplayedActive = if (isScrubbing) {
        scrubMs > 0L
    } else {
        timerState.isConfigured && timerState.remainingMs > 0L
    }

    val isCountingAccentActive = !isActivelyAdjusting && timerState.isCounting && isDisplayedActive

    val displayedText = formatCompactSleepTimerDuration(displayedDurationMs)

    val durationTextColor by animateColorAsState(
        targetValue = when {
            isCountingAccentActive -> glass.controlAccent
            isDisplayedActive -> glass.textPrimary
            else -> glass.textMuted
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "sleepTimerReadoutColor"
    )

    val sliderFraction = when {
        isActivelyAdjusting ->
            (scrubStopIndex.toFloat() / SLEEP_TIMER_SLIDER_STOPS_MS.lastIndex.toFloat()).coerceIn(0f, 1f)
        isCountdownScale ->
            (timerState.remainingMs.toFloat() / timerState.totalDurationMs.toFloat()).coerceIn(0f, 1f)
        timerState.isConfigured ->
            sleepTimerDurationToFraction(timerState.remainingMs)
        else -> 0f
    }

    val selectedPresetIndex: Int? = if (isScrubbing || isDpadScrubbing) {
        val refMs = if (isScrubbing) scrubMs else timerState.remainingMs
        when (refMs) {
            0L -> 0
            SLEEP_TIMER_PRESET_15M_MS -> 1
            SLEEP_TIMER_PRESET_30M_MS -> 2
            SLEEP_TIMER_PRESET_1H_MS -> 3
            SLEEP_TIMER_PRESET_2H_MS -> 4
            else -> null
        }
    } else {
        when {
            !timerState.isConfigured -> 0
            timerState.activePresetMs == SLEEP_TIMER_PRESET_15M_MS -> 1
            timerState.activePresetMs == SLEEP_TIMER_PRESET_30M_MS -> 2
            timerState.activePresetMs == SLEEP_TIMER_PRESET_1H_MS -> 3
            timerState.activePresetMs == SLEEP_TIMER_PRESET_2H_MS -> 4
            else -> null
        }
    }

    ContentSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .focusProperties {
                enter = {
                    if (!timerState.isConfigured && !isInlineEditing) {
                        sliderFocusRequester
                    } else {
                        FocusRequester.Default
                    }
                }
            }
            .focusGroup(),
        cornerRadius = 28.dp,
        isHighlighted = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Text(
                text = stringResource(R.string.sleep_timer_title),
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Top-left active duration readout OR direct inline Jam & Menit inputs
            AnimatedContent(
                targetState = isInlineEditing,
                transitionSpec = {
                    fadeIn(animationSpec = tween(160, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(animationSpec = tween(120, easing = FastOutSlowInEasing)) using
                        SizeTransform(clip = false)
                },
                label = "sleepTimerHeaderMode"
            ) { editing ->
                if (editing) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = shakeOffset.value }
                            .testTag("timer_inline_editor"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InlineDurationUnitField(
                                value = hoursInput,
                                unitSuffix = "h",
                                contentDesc = stringResource(R.string.custom_timer_hours_label),
                                isError = isInlineError,
                                errorColor = errorColor,
                                focusRequester = hoursFocusRequester,
                                rightFocusRequester = minutesFocusRequester,
                                downFocusRequester = sliderFocusRequester,
                                imeAction = ImeAction.Done,
                                testTag = "timer_inline_hours_input",
                                onValueChange = { raw ->
                                    hoursInput = raw.filter { it.isDigit() }.take(2)
                                },
                                onImeAction = {
                                    submitInlineEditing()
                                },
                                onConfirmKey = {
                                    if (editedTotalMinutes > 0L) {
                                        submitInlineEditing()
                                    } else {
                                        keyboardController?.show()
                                    }
                                },
                                onTap = {
                                    pendingFocusField = InlineEditField.HOURS
                                }
                            )

                            InlineDurationUnitField(
                                value = minutesInput,
                                unitSuffix = "m",
                                contentDesc = stringResource(R.string.custom_timer_minutes_label),
                                isError = isInlineError,
                                errorColor = errorColor,
                                focusRequester = minutesFocusRequester,
                                leftFocusRequester = hoursFocusRequester,
                                rightFocusRequester = cancelFocusRequester,
                                downFocusRequester = sliderFocusRequester,
                                imeAction = ImeAction.Done,
                                testTag = "timer_inline_minutes_input",
                                onValueChange = { raw ->
                                    minutesInput = raw.filter { it.isDigit() }.take(2)
                                },
                                onImeAction = {
                                    submitInlineEditing()
                                },
                                onConfirmKey = {
                                    if (editedTotalMinutes > 0L) {
                                        submitInlineEditing()
                                    } else {
                                        keyboardController?.show()
                                    }
                                },
                                onTap = {
                                    pendingFocusField = InlineEditField.MINUTES
                                }
                            )
                        }

                        val closeInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .focusRequester(cancelFocusRequester)
                                .focusProperties {
                                    left = minutesFocusRequester
                                    down = sliderFocusRequester
                                    right = FocusRequester.Cancel
                                }
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        when (event.nativeKeyEvent.keyCode) {
                                            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                                runCatching { minutesFocusRequester.requestFocus() }
                                                true
                                            }
                                            AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                                runCatching { sliderFocusRequester.requestFocus() }
                                                true
                                            }
                                            else -> false
                                        }
                                    } else {
                                        false
                                    }
                                }
                                .liquidGlassPressScale(interactionSource = closeInteraction, pressedScale = 0.90f)
                                .tvFocusAppearance(shape = CircleShape, cornerRadius = 16.dp)
                                .clip(CircleShape)
                                .background(glass.contentInnerWell)
                                .border(1.dp, glass.glassBorder, CircleShape)
                                .clickable(
                                    interactionSource = closeInteraction,
                                    indication = null
                                ) {
                                    exitInlineEditing()
                                }
                                .testTag("timer_inline_cancel_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.update_close),
                                tint = glass.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    val editInteraction = remember { MutableInteractionSource() }
                    val editContentDesc = stringResource(R.string.sleep_timer_edit_cd)
                    val latestDisplayedText by rememberUpdatedState(displayedText)
                    var readoutTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

                    val defaultFieldForText: (String) -> InlineEditField = { text ->
                        if (text.contains('h')) InlineEditField.HOURS else InlineEditField.MINUTES
                    }

                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .focusRequester(editTriggerFocusRequester)
                            .liquidGlassPressScale(interactionSource = editInteraction, pressedScale = 0.97f)
                            .tvFocusAppearance(shape = RoundedCornerShape(14.dp), cornerRadius = 14.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = { offset ->
                                        val press = PressInteraction.Press(offset)
                                        editInteraction.emit(press)
                                        val released = tryAwaitRelease()
                                        editInteraction.emit(
                                            if (released) PressInteraction.Release(press)
                                            else PressInteraction.Cancel(press)
                                        )
                                    },
                                    onTap = { offset ->
                                        val text = latestDisplayedText
                                        val hIndex = text.indexOf('h')
                                        val targetField = if (hIndex >= 0) {
                                            val layout = readoutTextLayout
                                            if (layout != null && hIndex + 2 < text.length) {
                                                val hEnd = layout.getBoundingBox(hIndex).right
                                                val mStart = layout.getBoundingBox(hIndex + 2).left
                                                val splitX = (hEnd + mStart) * 0.5f
                                                if (offset.x <= splitX) InlineEditField.HOURS else InlineEditField.MINUTES
                                            } else if (layout != null && hIndex < text.length) {
                                                val hEnd = layout.getBoundingBox(hIndex).right
                                                if (offset.x <= hEnd) InlineEditField.HOURS else InlineEditField.MINUTES
                                            } else {
                                                InlineEditField.HOURS
                                            }
                                        } else {
                                            InlineEditField.MINUTES
                                        }
                                        enterInlineEditing(targetField)
                                    }
                                )
                            }
                            .onKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown &&
                                    (event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                                        event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
                                        event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER)
                                ) {
                                    enterInlineEditing(defaultFieldForText(latestDisplayedText))
                                    true
                                } else {
                                    false
                                }
                            }
                            .focusable(interactionSource = editInteraction)
                            .semantics {
                                contentDescription = "$editContentDesc: $displayedText"
                                onClick(label = editContentDesc) {
                                    enterInlineEditing(defaultFieldForText(latestDisplayedText))
                                    true
                                }
                            }
                            .padding(end = 8.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("timer_edit_trigger"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = displayedText,
                            style = MaterialTheme.typography.headlineLarge.merge(MonoNumericStyle).copy(
                                fontSize = 32.sp,
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = durationTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { readoutTextLayout = it },
                            modifier = Modifier.testTag("timer_duration_display")
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isInlineError,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
            ) {
                Text(
                    text = stringResource(R.string.custom_timer_error_max),
                    style = MaterialTheme.typography.labelMedium,
                    color = errorColor,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .testTag("timer_inline_error_text")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 13-Stop Horizontal Scrub Slider (Countdown full-right <-> 0-12h picker while adjusting)
            SleepTimerScrubSlider(
                fraction = sliderFraction,
                isActive = isDisplayedActive,
                isScrubbing = isActivelyAdjusting,
                isCountingAccentActive = isCountingAccentActive,
                scaleLabels = scaleLabels,
                onScrubStart = { startStopIdx ->
                    dpadSettleJob?.cancel()
                    isDpadScrubbing = false
                    if (isInlineEditing) exitInlineEditing()
                    isScrubbing = true
                    scrubStopIndex = startStopIdx
                    val targetMs = SLEEP_TIMER_SLIDER_STOPS_MS.getOrElse(startStopIdx) { 0L }
                    if (targetMs <= 0L) {
                        onCancelTimer()
                    } else {
                        onStartCustomTimer(targetMs)
                    }
                },
                onScrubChange = { nextStopIdx ->
                    scrubStopIndex = nextStopIdx
                    val targetMs = SLEEP_TIMER_SLIDER_STOPS_MS.getOrElse(nextStopIdx) { 0L }
                    if (targetMs <= 0L) {
                        onCancelTimer()
                    } else {
                        onStartCustomTimer(targetMs)
                    }
                },
                onScrubEnd = { finalStopIdx ->
                    isScrubbing = false
                    val targetMs = SLEEP_TIMER_SLIDER_STOPS_MS.getOrElse(finalStopIdx) { 0L }
                    if (targetMs <= 0L) {
                        onCancelTimer()
                    } else {
                        onStartCustomTimer(targetMs)
                    }
                },
                onDiscreteSeekMs = { targetMs ->
                    dpadSettleJob?.cancel()
                    isDpadScrubbing = false
                    if (isInlineEditing) exitInlineEditing()
                    if (targetMs <= 0L) {
                        onCancelTimer()
                    } else {
                        onStartCustomTimer(targetMs)
                    }
                },
                onDpadStep = { delta ->
                    if (isInlineEditing) exitInlineEditing()
                    val baseIndex = if (isDpadScrubbing) {
                        scrubStopIndex
                    } else if (timerState.isConfigured && timerState.remainingMs > 0L) {
                        sleepTimerFractionToStopIndex(sleepTimerDurationToFraction(timerState.remainingMs))
                    } else {
                        0
                    }
                    val nextIndex = (baseIndex + delta).coerceIn(0, SLEEP_TIMER_SLIDER_STOPS_MS.lastIndex)
                    val shouldApply = !isDpadScrubbing || nextIndex != baseIndex
                    isDpadScrubbing = true
                    scrubStopIndex = nextIndex
                    if (shouldApply) {
                        val targetMs = SLEEP_TIMER_SLIDER_STOPS_MS.getOrElse(nextIndex) { 0L }
                        if (targetMs <= 0L) {
                            onCancelTimer()
                        } else {
                            onStartCustomTimer(targetMs)
                        }
                    }
                    dpadSettleJob?.cancel()
                    dpadSettleJob = coroutineScope.launch {
                        delay(1200L)
                        isDpadScrubbing = false
                    }
                    nextIndex != baseIndex || !isDpadScrubbing
                },
                onFinishDpadScrub = {
                    dpadSettleJob?.cancel()
                    dpadSettleJob = null
                    isDpadScrubbing = false
                },
                onSliderTouchActive = onSliderTouchActive,
                sliderFocusRequester = sliderFocusRequester
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Preset Chips: Off | 15m | 30m | 1h | 2h
            val timerSelectorController = rememberSlidingSelectorController()
            SlidingFocusOverlayContainer(
                controller = timerSelectorController,
                cornerRadius = 24.dp,
                selectedIndex = selectedPresetIndex,
                selectedFillColor = glass.controlAccent.copy(alpha = 0.18f),
                selectedBorderColor = glass.controlAccent,
                selectedBorderWidth = 1.4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimerPresetChip(
                        label = stringResource(R.string.sleep_timer_off),
                        isSelected = selectedPresetIndex == 0,
                        onClick = {
                            if (isInlineEditing) exitInlineEditing()
                            dpadSettleJob?.cancel()
                            isScrubbing = false
                            isDpadScrubbing = false
                            onCancelTimer()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .slidingSelectorItem(timerSelectorController, 0)
                            .testTag("timer_off_button")
                    )
                    TimerPresetChip(
                        label = "15m",
                        isSelected = selectedPresetIndex == 1,
                        onClick = {
                            if (isInlineEditing) exitInlineEditing()
                            dpadSettleJob?.cancel()
                            isScrubbing = false
                            isDpadScrubbing = false
                            onPresetTap(SLEEP_TIMER_PRESET_15M_MS)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .slidingSelectorItem(timerSelectorController, 1)
                            .testTag("timer_preset_15m")
                    )
                    TimerPresetChip(
                        label = "30m",
                        isSelected = selectedPresetIndex == 2,
                        onClick = {
                            if (isInlineEditing) exitInlineEditing()
                            dpadSettleJob?.cancel()
                            isScrubbing = false
                            isDpadScrubbing = false
                            onPresetTap(SLEEP_TIMER_PRESET_30M_MS)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .slidingSelectorItem(timerSelectorController, 2)
                            .testTag("timer_preset_30m")
                    )
                    TimerPresetChip(
                        label = "1h",
                        isSelected = selectedPresetIndex == 3,
                        onClick = {
                            if (isInlineEditing) exitInlineEditing()
                            dpadSettleJob?.cancel()
                            isScrubbing = false
                            isDpadScrubbing = false
                            onPresetTap(SLEEP_TIMER_PRESET_1H_MS)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .slidingSelectorItem(timerSelectorController, 3)
                            .testTag("timer_preset_1h")
                    )
                    TimerPresetChip(
                        label = "2h",
                        isSelected = selectedPresetIndex == 4,
                        onClick = {
                            if (isInlineEditing) exitInlineEditing()
                            dpadSettleJob?.cancel()
                            isScrubbing = false
                            isDpadScrubbing = false
                            onPresetTap(SLEEP_TIMER_PRESET_2H_MS)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (lastPresetFocusRequester != null) {
                                    Modifier.focusRequester(lastPresetFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .slidingSelectorItem(timerSelectorController, 4)
                            .testTag("timer_preset_2h")
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineDurationUnitField(
    value: String,
    unitSuffix: String,
    contentDesc: String,
    isError: Boolean,
    errorColor: Color,
    focusRequester: FocusRequester,
    leftFocusRequester: FocusRequester? = null,
    rightFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    imeAction: ImeAction,
    testTag: String,
    onValueChange: (String) -> Unit,
    onImeAction: () -> Unit,
    onConfirmKey: () -> Unit = onImeAction,
    onTap: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    var isFocused by remember { mutableStateOf(false) }

    val digitStyle = MaterialTheme.typography.headlineLarge.merge(MonoNumericStyle).copy(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = when {
            isError -> errorColor
            isFocused -> glass.controlAccent
            value.isNotEmpty() -> glass.textPrimary
            else -> glass.textMuted
        }
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 48.dp, max = 58.dp)
                .heightIn(min = 48.dp)
                .tvFocusAppearance(
                    shape = RoundedCornerShape(12.dp),
                    cornerRadius = 12.dp,
                    focusedScale = 1.04f,
                    focusedOverride = isFocused
                )
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isFocused) glass.controlAccent.copy(alpha = 0.10f)
                    else Color.Transparent
                )
                .border(
                    width = 1.dp,
                    color = when {
                        isError -> errorColor.copy(alpha = 0.75f)
                        isFocused -> glass.controlAccent.copy(alpha = 0.65f)
                        else -> glass.glassBorder.copy(alpha = 0.40f)
                    },
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = digitStyle,
                cursorBrush = SolidColor(if (isError) errorColor else glass.controlAccent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = imeAction
                ),
                keyboardActions = KeyboardActions(
                    onNext = { onImeAction() },
                    onDone = { onImeAction() }
                ),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = "00",
                                style = digitStyle,
                                color = glass.textMuted.copy(alpha = 0.40f)
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .focusProperties {
                        if (leftFocusRequester != null) left = leftFocusRequester
                        if (rightFocusRequester != null) right = rightFocusRequester
                        if (downFocusRequester != null) down = downFocusRequester
                    }
                    .onFocusChanged { isFocused = it.isFocused }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.nativeKeyEvent.keyCode) {
                            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                if (leftFocusRequester != null) {
                                    runCatching { leftFocusRequester.requestFocus() }
                                    true
                                } else {
                                    false
                                }
                            }
                            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (rightFocusRequester != null) {
                                    runCatching { rightFocusRequester.requestFocus() }
                                    true
                                } else {
                                    false
                                }
                            }
                            AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                if (downFocusRequester != null) {
                                    runCatching { downFocusRequester.requestFocus() }
                                    true
                                } else {
                                    false
                                }
                            }
                            AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                            AndroidKeyEvent.KEYCODE_ENTER,
                            AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                onConfirmKey()
                                true
                            }
                            else -> false
                        }
                    }
                    .pointerInput(onTap) {
                        detectTapGestures(onTap = {
                            onTap()
                            runCatching { focusRequester.requestFocus() }
                        })
                    }
                    .semantics { contentDescription = contentDesc }
                    .testTag(testTag)
            )
        }

        Text(
            text = unitSuffix,
            style = MaterialTheme.typography.titleMedium.merge(MonoNumericStyle).copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (isError) errorColor else glass.textSecondary
        )
    }
}

@Composable
private fun SleepTimerScrubSlider(
    fraction: Float,
    isActive: Boolean,
    isScrubbing: Boolean,
    isCountingAccentActive: Boolean,
    scaleLabels: List<Pair<Int, String>>,
    onScrubStart: (Int) -> Unit,
    onScrubChange: (Int) -> Unit,
    onScrubEnd: (Int) -> Unit,
    onDiscreteSeekMs: (Long) -> Unit,
    onDpadStep: (Int) -> Boolean,
    onFinishDpadScrub: () -> Unit,
    onSliderTouchActive: (Boolean) -> Unit,
    sliderFocusRequester: FocusRequester? = null
) {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    var isFocused by remember { mutableStateOf(false) }

    val latestOnScrubStart by rememberUpdatedState(onScrubStart)
    val latestOnScrubChange by rememberUpdatedState(onScrubChange)
    val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)
    val latestOnDiscreteSeekMs by rememberUpdatedState(onDiscreteSeekMs)
    val latestOnDpadStep by rememberUpdatedState(onDpadStep)
    val latestOnFinishDpadScrub by rememberUpdatedState(onFinishDpadScrub)
    val latestOnTouchActive by rememberUpdatedState(onSliderTouchActive)

    DisposableEffect(Unit) {
        onDispose {
            latestOnTouchActive(false)
            latestOnFinishDpadScrub()
        }
    }

    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (isScrubbing) {
            spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            tween(durationMillis = 220, easing = FastOutSlowInEasing)
        },
        label = "sleepTimerSliderFraction"
    )

    val thumbScale by animateFloatAsState(
        targetValue = when {
            isScrubbing -> 1.18f
            isFocused -> 1.08f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "sleepTimerThumbScale"
    )

    val sliderDesc = stringResource(R.string.sleep_timer_slider_cd)
    val thumbWidthDp = 28.dp
    val thumbHeightDp = 18.dp
    val trackPaddingDp = 15.dp
    val trackPaddingPx = with(density) { trackPaddingDp.toPx() }
    val thumbBaseWPx = with(density) { thumbWidthDp.toPx() }
    val thumbBaseHPx = with(density) { thumbHeightDp.toPx() }
    val trackOffsetYPx = with(density) { 6.dp.toPx() }
    val neutralPendingTrackGray = if (glass.isDark) Color(0xFF94A3B8) else Color(0xFF788292)
    val animatedTrackFillBase by animateColorAsState(
        targetValue = if (isCountingAccentActive) glass.controlAccent else neutralPendingTrackGray,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "sleepTimerTrackFillColor"
    )
    val majorStopIndices = remember(scaleLabels) { scaleLabels.map { it.first }.toSet() }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(
                    if (sliderFocusRequester != null) {
                        Modifier.focusRequester(sliderFocusRequester)
                    } else {
                        Modifier
                    }
                )
                .onFocusChanged { state ->
                    isFocused = state.isFocused
                    if (!state.isFocused) {
                        latestOnFinishDpadScrub()
                    }
                }
                .tvFocusAppearance(
                    shape = CircleShape,
                    cornerRadius = 11.dp,
                    focusedScale = 1.15f,
                    customFocusBoundsProvider = { containerWidthPx, containerHeightPx ->
                        val usableW = (containerWidthPx - trackPaddingPx * 2f).coerceAtLeast(1f)
                        val thumbCenterX = trackPaddingPx + usableW * animatedFraction
                        val trackCenterY = containerHeightPx * 0.5f - trackOffsetYPx
                        val scaledW = thumbBaseWPx * thumbScale
                        val scaledH = thumbBaseHPx * thumbScale
                        TvFocusRect(
                            leftPx = thumbCenterX - scaledW * 0.5f,
                            topPx = trackCenterY - scaledH * 0.5f,
                            widthPx = scaledW,
                            heightPx = scaledH,
                            cornerRadiusPx = scaledH * 0.5f
                        )
                    }
                )
                .clip(RoundedCornerShape(16.dp))
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnDpadStep(-1)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnDpadStep(1)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                        AndroidKeyEvent.KEYCODE_ENTER,
                        AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            if (isScrubbing) {
                                latestOnFinishDpadScrub()
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                }
                .focusable()
                .semantics { contentDescription = sliderDesc }
                .testTag("timer_scrub_slider"),
            contentAlignment = Alignment.Center
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val usableWidthPx = (totalWidthPx - trackPaddingPx * 2f).coerceAtLeast(1f)

            fun xToStopIndex(xPx: Float): Int {
                val rawFraction = ((xPx - trackPaddingPx) / usableWidthPx).coerceIn(0f, 1f)
                return sleepTimerFractionToStopIndex(rawFraction)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .pointerInput(totalWidthPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            latestOnTouchActive(true)
                            val startX = down.position.x
                            val startY = down.position.y
                            var hasMovedPastSlop = false
                            var lockedHorizontal = false
                            var activeStopIndex = xToStopIndex(startX)
                            var tappedPositionX = startX

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()

                                    if (change == null || !change.pressed) {
                                        if (!lockedHorizontal && !hasMovedPastSlop && change?.isConsumed != true) {
                                            val tappedStopIndex = xToStopIndex(tappedPositionX)
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnDiscreteSeekMs(
                                                SLEEP_TIMER_SLIDER_STOPS_MS.getOrElse(tappedStopIndex) { 0L }
                                            )
                                        }
                                        break
                                    }

                                    tappedPositionX = change.position.x

                                    if (!hasMovedPastSlop) {
                                        val dx = change.position.x - startX
                                        val dy = change.position.y - startY
                                        if (hypot(dx, dy) > viewConfig.touchSlop) {
                                            hasMovedPastSlop = true
                                            if (abs(dx) >= abs(dy) * 0.85f) {
                                                lockedHorizontal = true
                                                change.consume()
                                                activeStopIndex = xToStopIndex(change.position.x)
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                latestOnScrubStart(activeStopIndex)
                                            } else {
                                                // Yield cleanly to vertical page scroll
                                                break
                                            }
                                        }
                                    } else if (lockedHorizontal) {
                                        change.consume()
                                        val nextStopIndex = xToStopIndex(change.position.x)
                                        if (nextStopIndex != activeStopIndex) {
                                            activeStopIndex = nextStopIndex
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnScrubChange(nextStopIndex)
                                        }
                                    }
                                }
                            } finally {
                                if (lockedHorizontal) {
                                    latestOnScrubEnd(activeStopIndex)
                                }
                                latestOnTouchActive(false)
                            }
                        }
                    }
            ) {
                val usableW = (size.width - trackPaddingPx * 2f).coerceAtLeast(1f)
                val trackHeightPx = 10.dp.toPx()
                val trackTopPx = (size.height - trackHeightPx) / 2f - 6.dp.toPx()
                val trackCenterYPx = trackTopPx + trackHeightPx / 2f
                val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

                // Track well matching MinimalHorizontalVolumeBar
                drawRoundRect(
                    color = glass.glassBorder.copy(alpha = 0.45f),
                    topLeft = Offset(trackPaddingPx, trackTopPx),
                    size = Size(usableW, trackHeightPx),
                    cornerRadius = corner
                )

                val thumbCenterX = trackPaddingPx + usableW * animatedFraction

                // Active track fill (neutral gray while sliding/scrubbing, active noise color on release)
                val fillW = (thumbCenterX - trackPaddingPx).coerceIn(0f, usableW)
                if (fillW > 1f) {
                    val fillBrush = Brush.horizontalGradient(
                        colors = listOf(
                            animatedTrackFillBase.copy(alpha = if (isActive || isScrubbing) 1f else 0.42f),
                            animatedTrackFillBase.copy(alpha = if (isActive || isScrubbing) 0.85f else 0.34f)
                        ),
                        startX = trackPaddingPx,
                        endX = trackPaddingPx + usableW
                    )
                    drawRoundRect(
                        brush = fillBrush,
                        topLeft = Offset(trackPaddingPx, trackTopPx),
                        size = Size(fillW, trackHeightPx),
                        cornerRadius = corner
                    )
                }

                // Tick marks at all 13 discrete stops (major ticks taller at labeled stops)
                val tickTopY = trackCenterYPx + 13.dp.toPx()
                val lastStopIndex = SLEEP_TIMER_SLIDER_STOPS_MS.lastIndex
                for (index in 0..lastStopIndex) {
                    val tickFrac = index.toFloat() / lastStopIndex.toFloat()
                    val tickX = trackPaddingPx + usableW * tickFrac
                    val isMajor = index in majorStopIndices
                    val tickLen = if (isMajor) 7.dp.toPx() else 4.dp.toPx()
                    val isCovered = (isActive || isScrubbing) && tickFrac <= animatedFraction + 0.002f
                    val tickColor = when {
                        isCovered -> animatedTrackFillBase.copy(alpha = if (isMajor) 0.90f else 0.62f)
                        isMajor -> glass.textSecondary.copy(alpha = 0.60f)
                        else -> glass.textMuted.copy(alpha = 0.38f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(tickX, tickTopY),
                        end = Offset(tickX, tickTopY + tickLen),
                        strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Soft halo behind thumb during drag or TV focus
                if (isScrubbing || isFocused) {
                    drawCircle(
                        color = animatedTrackFillBase.copy(alpha = 0.20f),
                        radius = 20.dp.toPx() * thumbScale,
                        center = Offset(thumbCenterX, trackCenterYPx)
                    )
                }

                // Horizontal Liquid Glass capsule thumb matching MinimalHorizontalVolumeBar
                val scaledThumbW = thumbWidthDp.toPx() * thumbScale
                val scaledThumbH = thumbHeightDp.toPx() * thumbScale
                val thumbTopLeft = Offset(
                    x = thumbCenterX - scaledThumbW / 2f,
                    y = trackCenterYPx - scaledThumbH / 2f
                )
                val thumbCorner = CornerRadius(scaledThumbH / 2f, scaledThumbH / 2f)

                drawRoundRect(
                    color = if (isScrubbing) {
                        Color.White
                    } else {
                        Color.White.copy(alpha = if (glass.isDark) 0.96f else 0.98f)
                    },
                    topLeft = thumbTopLeft,
                    size = Size(scaledThumbW, scaledThumbH),
                    cornerRadius = thumbCorner
                )
                drawRoundRect(
                    color = when {
                        isScrubbing && glass.isDark -> Color(0xB3000000)
                        isScrubbing || isFocused -> animatedTrackFillBase
                        else -> Color(0x4D000000)
                    },
                    topLeft = thumbTopLeft,
                    size = Size(scaledThumbW, scaledThumbH),
                    cornerRadius = thumbCorner,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = if (isScrubbing) 1.6.dp.toPx() else 1.2.dp.toPx()
                    )
                )
            }
        }

        // Major scale labels aligned under stops 0, 3, 6, 9, 12 (dynamic during active countdown, 0..12h while idle/scrubbing)
        SteppedSliderScaleLabelsRow(
            stopLabels = scaleLabels,
            totalIntervals = SLEEP_TIMER_SLIDER_STOPS_MS.lastIndex,
            trackInsetPx = trackPaddingPx,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 1.dp)
        )
    }
}

@Composable
private fun SteppedSliderScaleLabelsRow(
    stopLabels: List<Pair<Int, String>>,
    totalIntervals: Int,
    trackInsetPx: Float,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current

    Layout(
        modifier = modifier,
        content = {
            stopLabels.forEach { (_, label) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.merge(MonoNumericStyle).copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = glass.textMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val maxH = placeables.maxOfOrNull { it.height } ?: 0
        val totalW = constraints.maxWidth
        val usableW = (totalW - trackInsetPx * 2f).coerceAtLeast(1f)
        val denom = totalIntervals.coerceAtLeast(1).toFloat()

        layout(totalW, maxH) {
            placeables.forEachIndexed { idx, placeable ->
                val stopIndex = stopLabels[idx].first
                val tickX = (trackInsetPx + (stopIndex.toFloat() / denom) * usableW).roundToInt()
                val desiredX = (tickX - placeable.width / 2)
                    .coerceIn(0, (totalW - placeable.width).coerceAtLeast(0))
                placeable.placeRelative(x = desiredX, y = 0)
            }
        }
    }
}

@Composable
private fun TimerPresetChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val interactionSource = remember { MutableInteractionSource() }

    val textColor by animateColorAsState(
        targetValue = if (isSelected) glass.textPrimary else glass.textSecondary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "timerPresetChipTextColor"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) Color.Transparent else glass.contentInnerWell,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "timerPresetChipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) Color.Transparent else glass.contentBorder,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "timerPresetChipBorder"
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.94f)
            .tvFocusAppearance(
                shape = CircleShape,
                cornerRadius = 24.dp,
                focusedScale = 1.04f,
                showRing = LocalTvFocusHost.current != null
            )
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.merge(MonoNumericStyle).copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}
