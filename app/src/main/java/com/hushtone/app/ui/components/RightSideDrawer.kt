package com.hushtone.app.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hushtone.app.BuildConfig
import com.hushtone.app.R
import com.hushtone.app.model.ThemePreference
import com.hushtone.app.ui.theme.LiquidGlassBlurredSurface
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.LocalTvFocusHost
import com.hushtone.app.ui.theme.SlidingFocusOverlayContainer
import com.hushtone.app.ui.theme.TvFocusHostOverlay
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.rememberSlidingSelectorController
import com.hushtone.app.ui.theme.slidingSelectorItem
import com.hushtone.app.ui.theme.tvFocusAppearance
import com.hushtone.app.update.UpdateUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs

enum class DrawerInitialFocusTarget {
    THEME_SYSTEM,
    USER_GUIDE
}

@Stable
class RightDrawerController(
    private val scope: CoroutineScope
) {
    internal var widthPx: Float = 900f
    internal val offsetPx = Animatable(900f)
    private var initialized = false

    fun updateWidth(newWidthPx: Float) {
        if (newWidthPx <= 0f) return
        val wasOpen = initialized && offsetPx.value < widthPx * 0.5f
        widthPx = newWidthPx
        if (!initialized) {
            initialized = true
            scope.launch { offsetPx.snapTo(newWidthPx) }
        } else if (!wasOpen && !offsetPx.isRunning) {
            scope.launch { offsetPx.snapTo(newWidthPx) }
        }
    }

    val openFraction: Float
        get() = if (widthPx <= 0f) 0f else (1f - (offsetPx.value / widthPx)).coerceIn(0f, 1f)

    fun open() {
        scope.launch {
            offsetPx.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    fun close() {
        scope.launch {
            offsetPx.animateTo(
                targetValue = widthPx,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    internal suspend fun snapToOffset(targetOffsetPx: Float) {
        offsetPx.snapTo(targetOffsetPx.coerceIn(0f, widthPx))
    }

    internal fun dragBy(deltaX: Float) {
        val next = (offsetPx.value + deltaX).coerceIn(0f, widthPx)
        scope.launch { offsetPx.snapTo(next) }
    }

    internal fun settleAfterDrag(lastDeltaX: Float) {
        val shouldOpen = when {
            lastDeltaX < -6f -> true
            lastDeltaX > 6f -> false
            else -> offsetPx.value < widthPx * 0.62f
        }
        if (shouldOpen) open() else close()
    }
}

@Composable
fun rememberRightDrawerController(): RightDrawerController {
    val scope = rememberCoroutineScope()
    return remember(scope) { RightDrawerController(scope) }
}

/**
 * Screen-wide right-to-left swipe detector that opens [controller] 1:1 with the user's finger.
 * Yields automatically whenever [isExcludedControlActive] is true (e.g., Volume bar or PEQ graph)
 * or when a child has already claimed/consumed the gesture.
 */
fun Modifier.rightDrawerSwipeTarget(
    controller: RightDrawerController,
    isExcludedControlActive: Boolean
): Modifier = composed {
    val viewConfig = LocalViewConfiguration.current
    val excludedState by rememberUpdatedState(isExcludedControlActive)

    pointerInput(controller) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (excludedState || controller.openFraction > 0.02f) {
                return@awaitEachGesture
            }

            val startPos = down.position
            var startedDrawerDrag = false
            var lastX = startPos.x
            var lastDeltaX = 0f

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                if (change == null || !change.pressed) {
                    if (startedDrawerDrag) {
                        controller.settleAfterDrag(lastDeltaX)
                    }
                    break
                }

                if (excludedState || change.isConsumed) {
                    if (startedDrawerDrag) {
                        controller.settleAfterDrag(lastDeltaX)
                    }
                    break
                }

                val currentPos = change.position
                val totalDx = currentPos.x - startPos.x
                val totalDy = currentPos.y - startPos.y

                if (!startedDrawerDrag) {
                    if (abs(totalDy) > viewConfig.touchSlop && abs(totalDy) >= abs(totalDx)) {
                        // Vertical scroll or vertical GEQ bar drag owns this gesture
                        break
                    }
                    if (totalDx < -viewConfig.touchSlop && abs(totalDx) > abs(totalDy) * 1.35f) {
                        startedDrawerDrag = true
                        change.consume()
                        val initialStep = currentPos.x - lastX
                        lastDeltaX = initialStep
                        controller.dragBy(initialStep)
                    }
                } else {
                    change.consume()
                    val step = currentPos.x - lastX
                    lastDeltaX = step
                    controller.dragBy(step)
                }

                lastX = currentPos.x
            }
        }
    }
}

/**
 * Interactive right-side Liquid Glass drawer tracking the user's touch position 1:1
 * with real-time blurred backdrop behind the drawer panel.
 * Menu order: Theme options (no heading) -> Notification -> Ambient -> User Guide.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RightSideDrawerOverlay(
    controller: RightDrawerController,
    backdropLayer: GraphicsLayer?,
    rootOriginInRoot: Offset,
    themePreference: ThemePreference,
    notificationsEnabled: Boolean,
    ambientEnabled: Boolean,
    updateState: UpdateUiState = UpdateUiState.Idle,
    initialFocusTarget: DrawerInitialFocusTarget = DrawerInitialFocusTarget.THEME_SYSTEM,
    onSelectTheme: (ThemePreference) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleAmbient: (Boolean) -> Unit,
    onOpenUserGuide: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    onDrawerClosed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current
    val isTvDevice = rememberIsTvDevice()
    val drawerInitialFocusRequester = remember { FocusRequester() }
    val notificationFocusRequester = remember { FocusRequester() }
    val userGuideFocusRequester = remember { FocusRequester() }
    val latestInitialFocusTarget by rememberUpdatedState(initialFocusTarget)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val rootWidthPx = with(density) { maxWidth.toPx() }
        val maxDrawerDp = minOf(maxWidth * 0.84f, 330.dp)
        val drawerWidthPx = with(density) { maxDrawerDp.toPx() }

        LaunchedEffect(drawerWidthPx) {
            controller.updateWidth(drawerWidthPx)
        }

        val fraction = controller.openFraction
        val isInteractiveOpen = fraction > 0.02f
        var wasOpen by remember { mutableStateOf(false) }

        LaunchedEffect(isInteractiveOpen) {
            if (isInteractiveOpen && !wasOpen) {
                wasOpen = true
                if (isTvDevice) {
                    withFrameNanos { }
                    val target = when (latestInitialFocusTarget) {
                        DrawerInitialFocusTarget.USER_GUIDE -> userGuideFocusRequester
                        DrawerInitialFocusTarget.THEME_SYSTEM -> drawerInitialFocusRequester
                    }
                    runCatching { target.requestFocus() }
                }
            } else if (!isInteractiveOpen && wasOpen) {
                wasOpen = false
                withFrameNanos { }
                onDrawerClosed()
            }
        }

        PredictiveBackHandler(enabled = isInteractiveOpen) { progress ->
            try {
                progress.collect { backEvent ->
                    val previewOffset = drawerWidthPx * backEvent.progress.coerceIn(0f, 1f) * 0.55f
                    controller.snapToOffset(previewOffset)
                }
                controller.close()
            } catch (e: CancellationException) {
                controller.open()
                throw e
            }
        }

        var lastDragDelta by remember { mutableFloatStateOf(0f) }

        if (fraction > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glass.scrim.copy(alpha = glass.scrim.alpha * fraction))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { controller.close() }
                    .focusProperties { canFocus = false }
                    .pointerInput(drawerWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { lastDragDelta = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                lastDragDelta = dragAmount
                                controller.dragBy(dragAmount)
                            },
                            onDragEnd = { controller.settleAfterDrag(lastDragDelta) },
                            onDragCancel = { controller.settleAfterDrag(lastDragDelta) }
                        )
                    }
            )
        }

        if (fraction > 0.001f || controller.offsetPx.isRunning) {
            val drawerShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
            val drawerFill = lerp(Color(0xE008080A), Color(0xC2C6C6D0), glass.lightProgress)
            val drawerHighlightTop = lerp(Color(0x0AFFFFFF), Color(0x78FFFFFF), glass.lightProgress)
            val drawerHighlightBottom = lerp(Color(0x02FFFFFF), Color(0x20FFFFFF), glass.lightProgress)
            LiquidGlassBlurredSurface(
                backdropLayer = backdropLayer,
                rootOriginInRoot = rootOriginInRoot,
                shape = drawerShape,
                cornerRadiusHint = 28.dp,
                refractionStrength = 10.dp,
                manualOffsetInRoot = {
                    Offset(
                        x = (rootWidthPx - drawerWidthPx) + controller.offsetPx.value,
                        y = 0f
                    )
                },
                surfaceFillOverride = drawerFill,
                highlightTopOverride = drawerHighlightTop,
                highlightBottomOverride = drawerHighlightBottom,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(maxDrawerDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = controller.offsetPx.value
                    }
                    .pointerInput(drawerWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { lastDragDelta = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                lastDragDelta = dragAmount
                                controller.dragBy(dragAmount)
                            },
                            onDragEnd = { controller.settleAfterDrag(lastDragDelta) },
                            onDragCancel = { controller.settleAfterDrag(lastDragDelta) }
                        )
                    }
                    .testTag("right_side_drawer")
            ) {
                TvFocusHostOverlay(
                    isActive = isInteractiveOpen,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusProperties {
                                exit = {
                                    if (isInteractiveOpen) FocusRequester.Cancel
                                    else FocusRequester.Default
                                }
                            }
                            .focusGroup()
                            .safeDrawingPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                    Text(
                        text = "Menu",
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.textPrimary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. Theme options directly (no Theme header)
                        ThemeSwitcherSection(
                            themePreference = themePreference,
                            onSelectTheme = onSelectTheme,
                            initialFocusRequester = drawerInitialFocusRequester,
                            upFocusRequester = FocusRequester.Cancel,
                            downFocusRequester = notificationFocusRequester
                        )

                        // 2. Notification
                        DrawerToggleRow(
                            icon = Icons.Outlined.NotificationsActive,
                            label = "Notification",
                            checked = notificationsEnabled,
                            onCheckedChange = onToggleNotifications,
                            toggleTestTag = "drawer_notification_toggle",
                            modifier = Modifier
                                .focusRequester(notificationFocusRequester)
                                .focusProperties {
                                    left = FocusRequester.Cancel
                                    right = FocusRequester.Cancel
                                }
                        )

                        // 3. Ambient
                        DrawerToggleRow(
                            icon = Icons.Outlined.Lightbulb,
                            label = "Ambient",
                            checked = ambientEnabled,
                            onCheckedChange = onToggleAmbient,
                            toggleTestTag = "drawer_ambient_toggle",
                            modifier = Modifier.focusProperties {
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                        )

                        // 4. User Guide
                        UserGuideMenuButton(
                            onClick = {
                                controller.close()
                                onOpenUserGuide()
                            },
                            modifier = Modifier
                                .focusRequester(userGuideFocusRequester)
                                .focusProperties {
                                    left = FocusRequester.Cancel
                                    right = FocusRequester.Cancel
                                }
                        )

                        // 5. Check for Updates (GitHub Releases)
                        CheckUpdatesMenuButton(
                            updateState = updateState,
                            onClick = onCheckForUpdates,
                            modifier = Modifier.focusProperties {
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                                down = FocusRequester.Cancel
                            }
                        )
                    }
                }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ThemeSwitcherSection(
    themePreference: ThemePreference,
    onSelectTheme: (ThemePreference) -> Unit,
    initialFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null
) {
    val glass = LocalLiquidGlass.current
    val themeController = rememberSlidingSelectorController()
    val selectedThemeIndex = ThemePreference.entries.indexOf(themePreference).coerceAtLeast(0)

    SlidingFocusOverlayContainer(
        controller = themeController,
        cornerRadius = 14.dp,
        selectedIndex = selectedThemeIndex,
        selectedFillColor = glass.controlAccent.copy(alpha = 0.2f),
        selectedBorderColor = glass.controlAccent,
        selectedBorderWidth = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeOptionButton(
                label = "System",
                icon = Icons.Rounded.BrightnessAuto,
                selected = themePreference == ThemePreference.SYSTEM,
                onClick = { onSelectTheme(ThemePreference.SYSTEM) },
                modifier = Modifier
                    .weight(1f)
                    .slidingSelectorItem(themeController, 0)
                    .then(
                        if (initialFocusRequester != null) {
                            Modifier.focusRequester(initialFocusRequester)
                        } else {
                            Modifier
                        }
                    )
                    .focusProperties {
                        left = FocusRequester.Cancel
                        if (upFocusRequester != null) up = upFocusRequester
                        if (downFocusRequester != null) down = downFocusRequester
                    }
                    .testTag("theme_option_system")
            )
            ThemeOptionButton(
                label = "Dark",
                icon = Icons.Outlined.DarkMode,
                selected = themePreference == ThemePreference.DARK,
                onClick = { onSelectTheme(ThemePreference.DARK) },
                modifier = Modifier
                    .weight(1f)
                    .slidingSelectorItem(themeController, 1)
                    .focusProperties {
                        if (upFocusRequester != null) up = upFocusRequester
                        if (downFocusRequester != null) down = downFocusRequester
                    }
                    .testTag("theme_option_dark")
            )
            ThemeOptionButton(
                label = "Light",
                icon = Icons.Outlined.LightMode,
                selected = themePreference == ThemePreference.LIGHT,
                onClick = { onSelectTheme(ThemePreference.LIGHT) },
                modifier = Modifier
                    .weight(1f)
                    .slidingSelectorItem(themeController, 2)
                    .focusProperties {
                        right = FocusRequester.Cancel
                        if (upFocusRequester != null) up = upFocusRequester
                        if (downFocusRequester != null) down = downFocusRequester
                    }
                    .testTag("theme_option_light")
            )
        }
    }
}

@Composable
private fun ThemeOptionButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.95f)
            .tvFocusAppearance(
                shape = shape,
                cornerRadius = 14.dp,
                showRing = LocalTvFocusHost.current != null
            )
            .clip(shape)
            .background(
                if (selected) Color.Transparent
                else lerp(Color(0xB3161618), Color(0x75E6E6EC), glass.lightProgress)
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else glass.glassBorder,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) glass.controlAccent else glass.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) glass.textPrimary else glass.textSecondary
        )
    }
}

@Composable
private fun DrawerToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    toggleTestTag: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val shape = RoundedCornerShape(20.dp)
    val drawerCardBg = lerp(Color(0xC8111113), Color(0xB8DADAE2), glass.lightProgress)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.975f)
            .tvFocusAppearance(shape = shape, cornerRadius = 20.dp)
            .clip(shape)
            .background(drawerCardBg)
            .border(1.dp, glass.glassBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple()
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = glass.controlAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = glass.onControlAccent,
                checkedTrackColor = glass.controlAccent,
                uncheckedThumbColor = glass.textSecondary,
                uncheckedTrackColor = glass.contentInnerWell,
                uncheckedBorderColor = glass.glassBorder
            ),
            modifier = Modifier
                .focusProperties { canFocus = false }
                .testTag(toggleTestTag)
        )
    }
}

@Composable
private fun UserGuideMenuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val shape = CircleShape
    val drawerCardBg = lerp(Color(0xC8111113), Color(0xB8DADAE2), glass.lightProgress)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.97f)
            .tvFocusAppearance(shape = shape, cornerRadius = 29.dp)
            .clip(shape)
            .background(drawerCardBg)
            .border(1.dp, glass.glassBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag("drawer_user_guide_button"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
            contentDescription = "User Guide",
            tint = glass.controlAccent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "User Guide",
            style = MaterialTheme.typography.titleMedium,
            color = glass.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open User Guide",
            tint = glass.textSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun CheckUpdatesMenuButton(
    updateState: UpdateUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val shape = RoundedCornerShape(20.dp)
    val drawerCardBg = lerp(Color(0xC8111113), Color(0xB8DADAE2), glass.lightProgress)
    val interactionSource = remember { MutableInteractionSource() }

    val statusBadge: String? = when (updateState) {
        UpdateUiState.Checking -> stringResource(R.string.update_status_checking)
        is UpdateUiState.UpToDate -> stringResource(R.string.update_status_up_to_date)
        is UpdateUiState.Available -> stringResource(R.string.update_status_available, updateState.release.versionName)
        is UpdateUiState.Downloading -> {
            if (updateState.totalBytes > 0L) {
                val pct = ((updateState.downloadedBytes * 100L) / updateState.totalBytes).coerceIn(0L, 100L)
                "$pct%"
            } else {
                stringResource(R.string.update_status_checking)
            }
        }
        is UpdateUiState.ReadyToInstall -> stringResource(R.string.update_ready_install_now)
        is UpdateUiState.Unconfigured -> stringResource(R.string.update_status_unconfigured)
        is UpdateUiState.Error -> stringResource(R.string.update_status_error)
        UpdateUiState.Idle -> null
    }
    val hasUpdateReady = updateState is UpdateUiState.Available ||
        updateState is UpdateUiState.Downloading ||
        updateState is UpdateUiState.ReadyToInstall

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.97f)
            .tvFocusAppearance(shape = shape, cornerRadius = 20.dp)
            .clip(shape)
            .background(drawerCardBg)
            .border(
                width = 1.dp,
                color = if (hasUpdateReady) glass.controlAccent else glass.glassBorder,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("drawer_check_updates_button"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (updateState is UpdateUiState.Checking) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = glass.controlAccent,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = stringResource(R.string.update_menu_title),
                tint = glass.controlAccent,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.update_menu_title),
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val versionSubtitle = stringResource(R.string.update_menu_version, BuildConfig.VERSION_NAME)
            Text(
                text = versionSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (statusBadge != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (hasUpdateReady) glass.controlAccent else glass.contentInnerWell)
                    .border(
                        width = 1.dp,
                        color = if (hasUpdateReady) glass.controlAccent else glass.glassBorder,
                        shape = CircleShape
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = statusBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (hasUpdateReady) glass.onControlAccent else glass.textSecondary,
                    maxLines = 1
                )
            }
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.update_menu_title),
                tint = glass.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
