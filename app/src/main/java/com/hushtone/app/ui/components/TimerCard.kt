package com.hushtone.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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

private enum class CustomTimerUnit(val label: String, val maxValue: Int, val maxDigits: Int) {
    MINUTES("Minutes", 720, 4),
    HOURS("Hours", 12, 2)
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
    var showCustomPanel by rememberSaveable { mutableStateOf(false) }
    var customValueInput by rememberSaveable { mutableStateOf("") }
    var selectedUnit by rememberSaveable { mutableStateOf(CustomTimerUnit.MINUTES) }

    val parsedValue = customValueInput.toIntOrNull()
    val isOverLimit = parsedValue != null && parsedValue > selectedUnit.maxValue
    val canStartCustom = parsedValue != null && parsedValue in 1..selectedUnit.maxValue

    val previewDurationMs = if (parsedValue != null && parsedValue > 0) {
        when (selectedUnit) {
            CustomTimerUnit.MINUTES -> parsedValue * 60_000L
            CustomTimerUnit.HOURS -> parsedValue * 3_600_000L
        }
    } else {
        0L
    }
    val customDurationMs = if (canStartCustom) previewDurationMs else 0L

    val errorColor = Color(0xFFF87171)
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(isOverLimit, customValueInput, selectedUnit) {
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
            val hasCustomInput = showCustomPanel && customValueInput.isNotEmpty()
            val isCustomLivePreview = !timerState.isCounting && hasCustomInput
            val isCustomErrorPreview = isCustomLivePreview && isOverLimit
            val displayedRemainingMs = when {
                isCustomLivePreview -> previewDurationMs
                timerState.isConfigured -> timerState.remainingMs
                else -> 0L
            }
            val clockTextColor by animateColorAsState(
                targetValue = when {
                    isCustomErrorPreview -> errorColor
                    isCustomLivePreview -> if (canStartCustom) glass.textPrimary else glass.textMuted
                    timerState.isCounting -> glass.accentIce
                    timerState.isConfigured -> glass.textPrimary
                    else -> glass.textMuted
                },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "timerClockTextColor"
            )
            val clockBorderColor by animateColorAsState(
                targetValue = when {
                    isCustomErrorPreview -> errorColor
                    !isCustomLivePreview && timerState.isCounting -> glass.accentIce.copy(alpha = 0.65f)
                    else -> glass.glassBorder
                },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "timerClockBorderColor"
            )
            val clockProgress = when {
                isCustomErrorPreview -> 1f
                isCustomLivePreview -> if (canStartCustom) 1f else 0f
                timerState.isConfigured && timerState.totalDurationMs > 0L ->
                    (timerState.remainingMs.toFloat() / timerState.totalDurationMs.toFloat()).coerceIn(0f, 1f)
                else -> 0f
            }

            // Collapsible Countdown Display Box (hidden when Off, expands on active timer or Custom)
            AnimatedVisibility(
                visible = isClockVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.contentInnerWell)
                            .border(
                                width = if (isCustomErrorPreview) 1.4.dp else 1.dp,
                                color = clockBorderColor,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ScrollingCountdownText(
                                formattedTime = formatCountdownHms(displayedRemainingMs),
                                color = clockTextColor,
                                modifier = Modifier.testTag("timer_countdown_display")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            val fillColor by animateColorAsState(
                                targetValue = when {
                                    isCustomErrorPreview -> errorColor
                                    !isCustomLivePreview && timerState.isCounting -> glass.accentIce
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
                            showCustomPanel = false
                            customValueInput = ""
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
                            showCustomPanel = false
                            customValueInput = ""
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
                            showCustomPanel = false
                            customValueInput = ""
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
                            showCustomPanel = false
                            customValueInput = ""
                            onPresetTap(PRESET_1H_MS)
                        },
                        modifier = Modifier
                            .weight(0.85f)
                            .slidingSelectorItem(timerSelectorController, 3)
                            .testTag("timer_preset_1h")
                    )
                    TimerPill(
                        label = "Custom",
                        isSelected = selectedTimerIndex == 4,
                        onClick = { showCustomPanel = !showCustomPanel },
                        modifier = Modifier
                            .weight(1.25f)
                            .slidingSelectorItem(timerSelectorController, 4)
                            .testTag("timer_custom_toggle")
                    )
                }
            }

            // Separate Inner Glass Box for Custom Timer (Single Box + Sliding Unit Toggle, zero "e.g." text)
            AnimatedVisibility(
                visible = showCustomPanel,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = shakeOffset.value }
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.contentInnerWell)
                            .border(
                                width = 1.dp,
                                color = glass.contentBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(12.dp)
                            .testTag("timer_custom_box"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Sliding Toggle between Minutes and Hours
                        SlidingUnitToggle(
                            selectedUnit = selectedUnit,
                            onSelectUnit = { newUnit ->
                                selectedUnit = newUnit
                                customValueInput = customValueInput.take(newUnit.maxDigits)
                            }
                        )

                        // Single Numeric Input Box + Capsule Set Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customValueInput,
                                onValueChange = { raw ->
                                    customValueInput = raw.filter { it.isDigit() }.take(selectedUnit.maxDigits)
                                },
                                singleLine = true,
                                isError = isOverLimit,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyLarge.merge(MonoNumericStyle),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = if (isOverLimit) errorColor else glass.accentIce,
                                    unfocusedBorderColor = if (isOverLimit) errorColor else glass.contentBorder,
                                    errorBorderColor = errorColor,
                                    focusedTextColor = glass.textPrimary,
                                    unfocusedTextColor = glass.textPrimary,
                                    errorTextColor = errorColor,
                                    cursorColor = if (isOverLimit) errorColor else glass.accentIce
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFocusAppearance(shape = RoundedCornerShape(14.dp), cornerRadius = 14.dp, focusedScale = 1.01f)
                                    .testTag("timer_custom_single_input")
                            )

                            val setButtonInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .height(52.dp)
                                    .liquidGlassPressScale(interactionSource = setButtonInteraction, pressedScale = 0.95f)
                                    .tvFocusAppearance(shape = CircleShape, cornerRadius = 26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        brush = if (canStartCustom) {
                                            Brush.linearGradient(listOf(glass.accentIce, glass.accentIndigo))
                                        } else {
                                            Brush.linearGradient(listOf(glass.contentSurfaceElevated, glass.contentSurfaceElevated))
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (canStartCustom) glass.glassHighlightTop else glass.contentBorder,
                                        shape = CircleShape
                                    )
                                    .clickable(
                                        interactionSource = setButtonInteraction,
                                        indication = androidx.compose.material3.ripple(),
                                        enabled = canStartCustom
                                    ) {
                                        onStartCustomTimer(customDurationMs)
                                        showCustomPanel = false
                                        customValueInput = ""
                                    }
                                    .padding(horizontal = 20.dp)
                                    .testTag("timer_custom_start_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Set custom timer",
                                        tint = if (canStartCustom) glass.onAccent else glass.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Set",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (canStartCustom) glass.onAccent else glass.textMuted
                                    )
                                }
                            }
                        }
                    }

                    // Warning message directly below the custom box when exceeding max limit
                    AnimatedVisibility(visible = isOverLimit) {
                        val message = if (selectedUnit == CustomTimerUnit.HOURS) {
                            "Maximum limit is 12 hours"
                        } else {
                            "Maximum limit is 720 minutes"
                        }
                        Text(
                            text = message,
                            style = MaterialTheme.typography.labelMedium,
                            color = errorColor,
                            modifier = Modifier
                                .padding(top = 8.dp, start = 4.dp)
                                .testTag("timer_custom_error")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlidingUnitToggle(
    selectedUnit: CustomTimerUnit,
    onSelectUnit: (CustomTimerUnit) -> Unit
) {
    val glass = LocalLiquidGlass.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(glass.contentSurface)
            .border(1.dp, glass.contentBorder, CircleShape)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / 2f
        val indicatorOffset by animateDpAsState(
            targetValue = if (selectedUnit == CustomTimerUnit.MINUTES) 0.dp else segmentWidth,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "unitIndicatorSlide"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(glass.accentIce, glass.accentIndigo))
                )
                .border(1.dp, glass.glassHighlightTop, CircleShape)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            CustomTimerUnit.entries.forEach { unit ->
                val isSelected = unit == selectedUnit
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .tvFocusAppearance(shape = CircleShape, cornerRadius = 20.dp, focusedScale = 1.015f)
                        .clip(CircleShape)
                        .clickable { onSelectUnit(unit) }
                        .testTag("timer_unit_${unit.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = unit.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) glass.onAccent else glass.textSecondary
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
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) Color.Transparent else glass.contentInnerWell,
        animationSpec = tween(durationMillis = 180),
        label = "timerPillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) Color.Transparent else glass.contentBorder,
        animationSpec = tween(durationMillis = 180),
        label = "timerPillBorder"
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) glass.accentIce else glass.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun ScrollingCountdownText(
    formattedTime: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val digitStyle = MaterialTheme.typography.headlineMedium.merge(MonoNumericStyle).copy(
        fontSize = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp
    )

    var previousTime by remember { mutableStateOf(formattedTime) }
    val changedRanks = remember(formattedTime) {
        val changed = formattedTime.indices.filter { idx ->
            formattedTime[idx] != ':' && previousTime.getOrNull(idx) != formattedTime[idx]
        }
        changed.withIndex().associate { (rank, idx) -> idx to rank }
    }
    SideEffect {
        previousTime = formattedTime
    }

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = formattedTime
            text = AnnotatedString(formattedTime)
        },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        formattedTime.forEachIndexed { index, ch ->
            key(index) {
                if (ch == ':') {
                    Text(
                        text = ":",
                        style = digitStyle,
                        color = color,
                        maxLines = 1,
                        softWrap = false
                    )
                } else {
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
                        label = "timerDigit_$index"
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
}

fun formatCountdownHms(ms: Long): String {
    val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format("%02d:%02d:%02d", hours, minutes, seconds)
}
