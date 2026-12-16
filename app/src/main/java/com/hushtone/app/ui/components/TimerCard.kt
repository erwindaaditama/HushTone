package com.hushtone.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hushtone.app.model.TimerState
import com.hushtone.app.ui.theme.ContentSurfaceCard
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.LocalTvFocusHost
import com.hushtone.app.ui.theme.MonoNumericStyle
import com.hushtone.app.ui.theme.SlidingFocusOverlayContainer
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberSlidingSelectorController
import com.hushtone.app.ui.theme.slidingSelectorItem
import com.hushtone.app.ui.theme.tvFocusAppearance

private const val PRESET_15M_MS = 15L * 60_000L
private const val PRESET_30M_MS = 30L * 60_000L
private const val PRESET_1H_MS = 60L * 60_000L
private const val MAX_CUSTOM_MINUTES = 720L

private enum class TimerInputColumn {
    HOURS,
    MINUTES
}

@Composable
fun TimerCard(
    timerState: TimerState,
    onPresetTap: (Long) -> Unit,
    onStartCustomTimer: (Long) -> Unit,
    onCancelTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var showCustomPanel by rememberSaveable { mutableStateOf(false) }
    var hourInput by rememberSaveable { mutableStateOf("") }
    var minuteInput by rememberSaveable { mutableStateOf("") }
    var activeColumn by rememberSaveable { mutableStateOf(TimerInputColumn.MINUTES) }
    var pendingFocusColumn by remember { mutableStateOf<TimerInputColumn?>(null) }

    var transitionHmsOverride by remember { mutableStateOf<String?>(null) }
    var setTransitionToken by remember { mutableIntStateOf(0) }
    var clearAnimHours by remember { mutableStateOf<String?>(null) }
    var clearAnimMinutes by remember { mutableStateOf<String?>(null) }
    var clearTransitionToken by remember { mutableIntStateOf(0) }

    val hoursFocusRequester = remember { FocusRequester() }
    val minutesFocusRequester = remember { FocusRequester() }

    val parsedHours = hourInput.toLongOrNull() ?: 0L
    val parsedMinutes = minuteInput.toLongOrNull() ?: 0L
    val totalMinutesRaw = parsedHours * 60L + parsedMinutes
    val isOverLimit = showCustomPanel && totalMinutesRaw > MAX_CUSTOM_MINUTES
    val canStartCustom = showCustomPanel && totalMinutesRaw in 1L..MAX_CUSTOM_MINUTES

    val errorColor = Color(0xFFF87171)
    val shakeOffset = remember { Animatable(0f) }

    fun cancelClearRoll() {
        clearAnimHours = null
        clearAnimMinutes = null
    }

    fun enterInlineEdit(targetColumn: TimerInputColumn, prefillFromActiveTimer: Boolean) {
        cancelClearRoll()
        transitionHmsOverride = null
        if (!showCustomPanel) {
            if (prefillFromActiveTimer && timerState.isConfigured && timerState.remainingMs > 0L) {
                val totalMins = ((timerState.remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                val hrs = (totalMins / 60L).coerceAtMost(99L)
                val mins = totalMins % 60L
                hourInput = if (hrs > 0L) hrs.toString() else ""
                minuteInput = mins.toString()
            } else {
                hourInput = ""
                minuteInput = ""
            }
        }
        activeColumn = targetColumn
        showCustomPanel = true
        pendingFocusColumn = targetColumn
    }

    fun submitCustomTimer() {
        if (canStartCustom) {
            cancelClearRoll()
            val convertedMs = totalMinutesRaw * 60_000L
            val preHours = (hourInput.toIntOrNull() ?: 0).toString().padStart(2, '0')
            val preMinutes = (minuteInput.toIntOrNull() ?: 0).toString().padStart(2, '0')
            val preFormatted = "$preHours:$preMinutes:00"
            val convertedFormatted = formatCountdownHms(convertedMs)
            transitionHmsOverride = if (preFormatted != convertedFormatted) preFormatted else "00:00:00"
            setTransitionToken++

            keyboardController?.hide()
            onStartCustomTimer(convertedMs)
            showCustomPanel = false
            hourInput = ""
            minuteInput = ""
            pendingFocusColumn = null
        }
    }

    LaunchedEffect(setTransitionToken) {
        if (setTransitionToken > 0) {
            withFrameNanos { }
            transitionHmsOverride = null
        }
    }

    LaunchedEffect(clearTransitionToken) {
        if (clearTransitionToken > 0) {
            withFrameNanos { }
            clearAnimHours = "00"
            clearAnimMinutes = "00"
            delay(360L)
            clearAnimHours = null
            clearAnimMinutes = null
            pendingFocusColumn = activeColumn
        }
    }

    LaunchedEffect(showCustomPanel, pendingFocusColumn) {
        val target = pendingFocusColumn
        if (showCustomPanel && target != null) {
            runCatching {
                when (target) {
                    TimerInputColumn.HOURS -> hoursFocusRequester.requestFocus()
                    TimerInputColumn.MINUTES -> minutesFocusRequester.requestFocus()
                }
            }
            keyboardController?.show()
            pendingFocusColumn = null
        }
    }

    LaunchedEffect(isOverLimit, hourInput, minuteInput) {
        if (isOverLimit) {
            shakeOffset.snapTo(0f)
            val deltas = listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f)
            deltas.forEach { target ->
                shakeOffset.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 42)
                )
            }
        }
    }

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
            Text(
                text = "Sleep Timer",
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )

            Spacer(modifier = Modifier.height(14.dp))

            val isClockVisible = timerState.isConfigured || showCustomPanel
            val isCustomEditing = showCustomPanel
            val isCustomError = isCustomEditing && isOverLimit
            val clockTextColor by animateColorAsState(
                targetValue = when {
                    isCustomError -> errorColor
                    isCustomEditing -> if (canStartCustom) glass.textPrimary else glass.textMuted
                    timerState.isCounting -> glass.accentIce
                    timerState.isConfigured -> glass.textPrimary
                    else -> glass.textMuted
                },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "timerClockTextColor"
            )
            val clockBorderColor by animateColorAsState(
                targetValue = when {
                    isCustomError -> errorColor
                    !isCustomEditing && timerState.isCounting -> glass.accentIce.copy(alpha = 0.65f)
                    isCustomEditing -> glass.glassBorderActive.copy(alpha = 0.55f)
                    else -> glass.glassBorder
                },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "timerClockBorderColor"
            )
            val clockProgress = when {
                isCustomError -> 1f
                isCustomEditing -> if (canStartCustom) 1f else 0f
                timerState.isConfigured && timerState.totalDurationMs > 0L ->
                    (timerState.remainingMs.toFloat() / timerState.totalDurationMs.toFloat()).coerceIn(0f, 1f)
                else -> 0f
            }

            // Unified Countdown Display + Direct Inline Hour/Minute Edit Box
            AnimatedVisibility(
                visible = isClockVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = shakeOffset.value }
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.contentInnerWell)
                            .border(
                                width = if (isCustomError) 1.4.dp else 1.dp,
                                color = clockBorderColor,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("timer_display_box"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (isCustomEditing) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    InlineHourMinuteEditor(
                                        hourInput = hourInput,
                                        minuteInput = minuteInput,
                                        clearAnimHours = clearAnimHours,
                                        clearAnimMinutes = clearAnimMinutes,
                                        activeColumn = activeColumn,
                                        isError = isCustomError,
                                        errorColor = errorColor,
                                        hoursFocusRequester = hoursFocusRequester,
                                        minutesFocusRequester = minutesFocusRequester,
                                        onSelectColumn = { column ->
                                            cancelClearRoll()
                                            activeColumn = column
                                            pendingFocusColumn = column
                                        },
                                        onFocusColumnChanged = { column ->
                                            activeColumn = column
                                        },
                                        onHourChange = { raw ->
                                            cancelClearRoll()
                                            hourInput = raw.filter { it.isDigit() }.take(2)
                                        },
                                        onMinuteChange = { raw ->
                                            cancelClearRoll()
                                            minuteInput = raw.filter { it.isDigit() }.take(3)
                                        },
                                        onSubmit = { submitCustomTimer() },
                                        modifier = Modifier.align(Alignment.Center)
                                    )

                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = hourInput.isNotEmpty() || minuteInput.isNotEmpty(),
                                        enter = fadeIn(animationSpec = tween(160)) + scaleIn(initialScale = 0.8f),
                                        exit = fadeOut(animationSpec = tween(140)) + scaleOut(targetScale = 0.8f),
                                        modifier = Modifier.align(Alignment.CenterEnd)
                                    ) {
                                        val clearInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(28.dp)
                                                .liquidGlassPressScale(interactionSource = clearInteraction, pressedScale = 0.88f)
                                                .tvFocusAppearance(shape = CircleShape, cornerRadius = 14.dp, focusedScale = 1.08f)
                                                .clip(CircleShape)
                                                .background(glass.contentSurface.copy(alpha = 0.72f))
                                                .border(1.dp, glass.glassBorder, CircleShape)
                                                .clickable(
                                                    interactionSource = clearInteraction,
                                                    indication = androidx.compose.material3.ripple()
                                                ) {
                                                    val prevH = hourInput.ifEmpty { "00" }.padStart(2, '0')
                                                    val prevM = minuteInput.ifEmpty { "00" }.padStart(2, '0')
                                                    hourInput = ""
                                                    minuteInput = ""
                                                    if (prevH != "00" || prevM != "00") {
                                                        clearAnimHours = prevH
                                                        clearAnimMinutes = prevM
                                                        clearTransitionToken++
                                                    } else {
                                                        pendingFocusColumn = activeColumn
                                                    }
                                                }
                                                .testTag("timer_clear_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear custom timer",
                                                tint = glass.textSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                TapToEditCountdownDisplay(
                                    formattedTime = transitionHmsOverride ?: formatCountdownHms(timerState.remainingMs),
                                    color = clockTextColor,
                                    onTapHours = { enterInlineEdit(TimerInputColumn.HOURS, prefillFromActiveTimer = true) },
                                    onTapMinutes = { enterInlineEdit(TimerInputColumn.MINUTES, prefillFromActiveTimer = true) }
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val fillColor by animateColorAsState(
                                targetValue = when {
                                    isCustomError -> errorColor
                                    !isCustomEditing && timerState.isCounting -> glass.accentIce
                                    else -> glass.textSecondary
                                },
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                label = "timerProgressFillColor"
                            )
                            val trackColor = glass.glassBorder
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                            ) {
                                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset.Zero,
                                    size = size,
                                    cornerRadius = corner
                                )
                                val fillWidth = (size.width * clockProgress).coerceIn(0f, size.width)
                                if (fillWidth > 0f) {
                                    drawRoundRect(
                                        color = fillColor,
                                        topLeft = Offset.Zero,
                                        size = Size(fillWidth, size.height),
                                        cornerRadius = corner
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Single Row: Off | 15m | 30m | 1h | Custom
            val timerSelectorController = rememberSlidingSelectorController()
            val selectedTimerIndex = when {
                showCustomPanel || (timerState.isConfigured && timerState.activePresetMs == null) -> 4
                !timerState.isConfigured -> 0
                timerState.activePresetMs == PRESET_15M_MS -> 1
                timerState.activePresetMs == PRESET_30M_MS -> 2
                timerState.activePresetMs == PRESET_1H_MS -> 3
                else -> 0
            }

            SlidingFocusOverlayContainer(
                controller = timerSelectorController,
                cornerRadius = 24.dp,
                selectedIndex = selectedTimerIndex,
                selectedFillColor = glass.accentIce.copy(alpha = 0.18f),
                selectedBorderColor = glass.accentIce,
                selectedBorderWidth = 1.4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimerPill(
                        label = "Off",
                        isSelected = selectedTimerIndex == 0,
                        onClick = {
                            keyboardController?.hide()
                            cancelClearRoll()
                            transitionHmsOverride = null
                            showCustomPanel = false
                            hourInput = ""
                            minuteInput = ""
                            pendingFocusColumn = null
                            onCancelTimer()
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .slidingSelectorItem(timerSelectorController, 0)
                            .testTag("timer_off_button")
                    )
                    TimerPill(
                        label = "15m",
                        isSelected = selectedTimerIndex == 1,
                        onClick = {
                            keyboardController?.hide()
                            cancelClearRoll()
                            transitionHmsOverride = null
                            showCustomPanel = false
                            hourInput = ""
                            minuteInput = ""
                            pendingFocusColumn = null
                            onPresetTap(PRESET_15M_MS)
                        },
                        modifier = Modifier
                            .weight(0.95f)
                            .slidingSelectorItem(timerSelectorController, 1)
                            .testTag("timer_preset_15m")
                    )
                    TimerPill(
                        label = "30m",
                        isSelected = selectedTimerIndex == 2,
                        onClick = {
                            keyboardController?.hide()
                            cancelClearRoll()
                            transitionHmsOverride = null
                            showCustomPanel = false
                            hourInput = ""
                            minuteInput = ""
                            pendingFocusColumn = null
                            onPresetTap(PRESET_30M_MS)
                        },
                        modifier = Modifier
                            .weight(0.95f)
                            .slidingSelectorItem(timerSelectorController, 2)
                            .testTag("timer_preset_30m")
                    )
                    TimerPill(
                        label = "1h",
                        isSelected = selectedTimerIndex == 3,
                        onClick = {
                            keyboardController?.hide()
                            cancelClearRoll()
                            transitionHmsOverride = null
                            showCustomPanel = false
                            hourInput = ""
                            minuteInput = ""
                            pendingFocusColumn = null
                            onPresetTap(PRESET_1H_MS)
                        },
                        modifier = Modifier
                            .weight(0.85f)
                            .slidingSelectorItem(timerSelectorController, 3)
                            .testTag("timer_preset_1h")
                    )
                    val showSetOnPill = showCustomPanel && canStartCustom
                    TimerPill(
                        label = if (showSetOnPill) "Set" else "Custom",
                        isSelected = selectedTimerIndex == 4,
                        highlightAsAction = showSetOnPill,
                        onClick = {
                            when {
                                showSetOnPill -> submitCustomTimer()
                                showCustomPanel && !isOverLimit -> {
                                    keyboardController?.hide()
                                    cancelClearRoll()
                                    showCustomPanel = false
                                    pendingFocusColumn = null
                                }
                                showCustomPanel && isOverLimit -> {
                                    // Keep edit open while over 720-minute limit
                                }
                                else -> enterInlineEdit(TimerInputColumn.MINUTES, prefillFromActiveTimer = false)
                            }
                        },
                        modifier = Modifier
                            .weight(1.25f)
                            .slidingSelectorItem(timerSelectorController, 4)
                            .testTag("timer_custom_toggle")
                    )
                }
            }

            AnimatedVisibility(
                visible = isCustomError,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
            ) {
                Text(
                    text = "Maximum limit is 12 hours (720 minutes)",
                    style = MaterialTheme.typography.labelMedium,
                    color = errorColor,
                    modifier = Modifier
                        .padding(top = 10.dp, start = 4.dp)
                        .testTag("timer_custom_error")
                )
            }
        }
    }
}

@Composable
private fun InlineHourMinuteEditor(
    hourInput: String,
    minuteInput: String,
    clearAnimHours: String?,
    clearAnimMinutes: String?,
    activeColumn: TimerInputColumn,
    isError: Boolean,
    errorColor: Color,
    hoursFocusRequester: FocusRequester,
    minutesFocusRequester: FocusRequester,
    onSelectColumn: (TimerInputColumn) -> Unit,
    onFocusColumnChanged: (TimerInputColumn) -> Unit,
    onHourChange: (String) -> Unit,
    onMinuteChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val digitStyle = MaterialTheme.typography.headlineMedium.merge(MonoNumericStyle).copy(
        fontSize = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp,
        textAlign = TextAlign.Center
    )

    Row(
        modifier = modifier.testTag("timer_inline_editor"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (clearAnimHours != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .widthIn(min = 56.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectColumn(TimerInputColumn.HOURS) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                ScrollingDigitsGroup(
                    digits = clearAnimHours,
                    color = if (activeColumn == TimerInputColumn.HOURS) {
                        glass.accentIce.copy(alpha = 0.65f)
                    } else {
                        glass.textMuted.copy(alpha = 0.75f)
                    },
                    digitStyle = digitStyle,
                    keyPrefix = "clear_hh"
                )
            }
        } else {
            TimerDigitFieldSlot(
                value = hourInput,
                placeholder = "00",
                isSelected = activeColumn == TimerInputColumn.HOURS,
                isError = isError,
                errorColor = errorColor,
                digitStyle = digitStyle,
                focusRequester = hoursFocusRequester,
                imeAction = ImeAction.Next,
                contentDescriptionText = "Edit timer hours",
                tagName = "timer_hours_input",
                onValueChange = onHourChange,
                onFocused = { onFocusColumnChanged(TimerInputColumn.HOURS) },
                onClick = { onSelectColumn(TimerInputColumn.HOURS) },
                onImeAction = { onSelectColumn(TimerInputColumn.MINUTES) }
            )
        }

        Text(
            text = ":",
            style = digitStyle,
            color = if (isError) errorColor else glass.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        if (clearAnimMinutes != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .widthIn(min = 56.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectColumn(TimerInputColumn.MINUTES) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                ScrollingDigitsGroup(
                    digits = clearAnimMinutes,
                    color = if (activeColumn == TimerInputColumn.MINUTES) {
                        glass.accentIce.copy(alpha = 0.65f)
                    } else {
                        glass.textMuted.copy(alpha = 0.75f)
                    },
                    digitStyle = digitStyle,
                    keyPrefix = "clear_mm"
                )
            }
        } else {
            TimerDigitFieldSlot(
                value = minuteInput,
                placeholder = "00",
                isSelected = activeColumn == TimerInputColumn.MINUTES,
                isError = isError,
                errorColor = errorColor,
                digitStyle = digitStyle,
                focusRequester = minutesFocusRequester,
                imeAction = ImeAction.Done,
                contentDescriptionText = "Edit timer minutes",
                tagName = "timer_minutes_input",
                onValueChange = onMinuteChange,
                onFocused = { onFocusColumnChanged(TimerInputColumn.MINUTES) },
                onClick = { onSelectColumn(TimerInputColumn.MINUTES) },
                onImeAction = onSubmit
            )
        }

        Text(
            text = ":",
            style = digitStyle,
            color = glass.textMuted.copy(alpha = 0.65f),
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        // Locked seconds column (:00) - non-editable, no box
        Box(
            modifier = Modifier
                .widthIn(min = 52.dp)
                .heightIn(min = 48.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("timer_seconds_locked"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "00",
                style = digitStyle,
                color = glass.textMuted.copy(alpha = 0.65f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun TimerDigitFieldSlot(
    value: String,
    placeholder: String,
    isSelected: Boolean,
    isError: Boolean,
    errorColor: Color,
    digitStyle: androidx.compose.ui.text.TextStyle,
    focusRequester: FocusRequester,
    imeAction: ImeAction,
    contentDescriptionText: String,
    tagName: String,
    onValueChange: (String) -> Unit,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onImeAction: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val activeDigitColor = when {
        isError -> errorColor
        isSelected -> glass.accentIce
        else -> glass.textPrimary
    }

    var fieldSelection by remember { mutableStateOf(TextRange(value.length)) }
    SideEffect {
        val clampedEnd = fieldSelection.end.coerceIn(0, value.length)
        val clampedStart = fieldSelection.start.coerceIn(0, value.length)
        if (clampedStart != fieldSelection.start || clampedEnd != fieldSelection.end) {
            fieldSelection = TextRange(clampedStart, clampedEnd)
        }
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = 56.dp)
            .heightIn(min = 48.dp)
            .tvFocusAppearance(shape = RoundedCornerShape(10.dp), cornerRadius = 10.dp, focusedScale = 1.03f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .semantics {
                contentDescription = contentDescriptionText
            },
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = TextFieldValue(
                text = value,
                selection = TextRange(
                    fieldSelection.start.coerceIn(0, value.length),
                    fieldSelection.end.coerceIn(0, value.length)
                )
            ),
            onValueChange = { updated ->
                val filtered = updated.text.filter { it.isDigit() }
                fieldSelection = if (filtered.length == updated.text.length) {
                    updated.selection
                } else {
                    TextRange(filtered.length)
                }
                onValueChange(filtered)
            },
            singleLine = true,
            textStyle = digitStyle.copy(color = activeDigitColor),
            cursorBrush = SolidColor(if (isError) errorColor else glass.accentIce),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = imeAction
            ),
            keyboardActions = KeyboardActions(
                onNext = { onImeAction() },
                onDone = { onImeAction() }
            ),
            modifier = Modifier
                .width(IntrinsicSize.Min)
                .widthIn(min = 42.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        onFocused()
                    }
                }
                .testTag(tagName),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.Center) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = digitStyle,
                            color = if (isError) {
                                errorColor.copy(alpha = 0.55f)
                            } else if (isSelected) {
                                glass.accentIce.copy(alpha = 0.55f)
                            } else {
                                glass.textMuted.copy(alpha = 0.7f)
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
private fun TapToEditCountdownDisplay(
    formattedTime: String,
    color: Color,
    onTapHours: () -> Unit,
    onTapMinutes: () -> Unit
) {
    val parts = remember(formattedTime) { formattedTime.split(":") }
    val hoursText = parts.getOrNull(0) ?: "00"
    val minutesText = parts.getOrNull(1) ?: "00"
    val secondsText = parts.getOrNull(2) ?: "00"

    val digitStyle = MaterialTheme.typography.headlineMedium.merge(MonoNumericStyle).copy(
        fontSize = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp
    )
    val glass = LocalLiquidGlass.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = formattedTime
                text = AnnotatedString(formattedTime)
            }
            .testTag("timer_countdown_display"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val hoursInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .widthIn(min = 56.dp)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = hoursInteraction,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onTapHours
                )
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .semantics { contentDescription = "Tap to edit timer hours" }
                .testTag("timer_display_hours_tap"),
            contentAlignment = Alignment.Center
        ) {
            ScrollingDigitsGroup(
                digits = hoursText,
                color = color,
                digitStyle = digitStyle,
                keyPrefix = "hh"
            )
        }

        Text(
            text = ":",
            style = digitStyle,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        val minutesInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .widthIn(min = 56.dp)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = minutesInteraction,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onTapMinutes
                )
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .semantics { contentDescription = "Tap to edit timer minutes" }
                .testTag("timer_display_minutes_tap"),
            contentAlignment = Alignment.Center
        ) {
            ScrollingDigitsGroup(
                digits = minutesText,
                color = color,
                digitStyle = digitStyle,
                keyPrefix = "mm"
            )
        }

        Text(
            text = ":",
            style = digitStyle,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        Box(
            modifier = Modifier
                .widthIn(min = 52.dp)
                .heightIn(min = 48.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            ScrollingDigitsGroup(
                digits = secondsText,
                color = color.copy(alpha = if (color == glass.textMuted) 0.7f else 0.88f),
                digitStyle = digitStyle,
                keyPrefix = "ss"
            )
        }
    }
}

@Composable
private fun ScrollingDigitsGroup(
    digits: String,
    color: Color,
    digitStyle: androidx.compose.ui.text.TextStyle,
    keyPrefix: String
) {
    var previousDigits by remember { mutableStateOf(digits) }
    val changedRanks = remember(digits) {
        val changed = digits.indices.filter { idx ->
            previousDigits.getOrNull(idx) != digits[idx]
        }
        changed.withIndex().associate { (rank, idx) -> idx to rank }
    }
    SideEffect {
        previousDigits = digits
    }

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        digits.forEachIndexed { index, ch ->
            key("${keyPrefix}_$index") {
                val staggerDelayMs = (changedRanks[index] ?: 0) * 55
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        if (targetState == initialState) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (slideInVertically(
                                animationSpec = tween(
                                    durationMillis = 250,
                                    delayMillis = staggerDelayMs,
                                    easing = FastOutSlowInEasing
                                )
                            ) { height -> height } + fadeIn(
                                animationSpec = tween(
                                    durationMillis = 200,
                                    delayMillis = staggerDelayMs
                                )
                            )) togetherWith (slideOutVertically(
                                animationSpec = tween(
                                    durationMillis = 250,
                                    delayMillis = staggerDelayMs,
                                    easing = FastOutSlowInEasing
                                )
                            ) { height -> -height } + fadeOut(
                                animationSpec = tween(
                                    durationMillis = 170,
                                    delayMillis = staggerDelayMs
                                )
                            )) using SizeTransform(clip = true)
                        }
                    },
                    modifier = Modifier.clipToBounds(),
                    label = "timerDigit_${keyPrefix}_$index"
                ) { digit ->
                    Text(
                        text = digit.toString(),
                        style = digitStyle,
                        color = color,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightAsAction: Boolean = false
) {
    val glass = LocalLiquidGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = when {
            highlightAsAction -> glass.accentIce
            isSelected -> Color.Transparent
            else -> glass.contentInnerWell
        },
        animationSpec = tween(durationMillis = 180),
        label = "timerPillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            highlightAsAction -> glass.accentIce
            isSelected -> Color.Transparent
            else -> glass.contentBorder
        },
        animationSpec = tween(durationMillis = 180),
        label = "timerPillBorder"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            highlightAsAction -> glass.onAccent
            isSelected -> glass.accentIce
            else -> glass.textPrimary
        },
        animationSpec = tween(durationMillis = 180),
        label = "timerPillText"
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.95f)
            .tvFocusAppearance(
                shape = CircleShape,
                cornerRadius = 24.dp,
                showRing = LocalTvFocusHost.current != null
            )
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                (fadeIn(animationSpec = tween(160)) + scaleIn(initialScale = 0.92f)) togetherWith
                    (fadeOut(animationSpec = tween(120)) + scaleOut(targetScale = 0.92f))
            },
            label = "timerPillLabel"
        ) { currentLabel ->
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected || highlightAsAction) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

fun formatCountdownHms(ms: Long): String {
    val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format("%02d:%02d:%02d", hours, minutes, seconds)
}
