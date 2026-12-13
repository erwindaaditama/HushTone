package com.hushtone.app.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun isAndroidTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) {
        return true
    }
    val pm = context.packageManager
    val hasLeanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    val hasTouch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    return hasLeanback && !hasTouch
}

@Composable
fun rememberIsTvDevice(): Boolean {
    val context = LocalContext.current
    return remember(context) { isAndroidTvDevice(context) }
}

/**
 * Adds a high-visibility 10-foot TV / D-Pad focus ring and subtle scale elevation whenever
 * the element holds focus in non-touch (TV or keyboard/D-pad) navigation mode.
 * Place directly BEFORE `.clickable(...)` or `.focusable(...)`.
 */
fun Modifier.tvFocusAppearance(
    shape: Shape,
    cornerRadius: Dp = 18.dp,
    focusedScale: Float = 1.025f,
    ringColorOverride: Color? = null
): Modifier = composed {
    val glass = LocalLiquidGlass.current
    val isTvDevice = rememberIsTvDevice()
    val inputModeManager = LocalInputModeManager.current
    var isFocused by remember { mutableStateOf(false) }

    val showFocusRing = isFocused && (isTvDevice || inputModeManager.inputMode != InputMode.Touch)

    val scale by animateFloatAsState(
        targetValue = if (showFocusRing) focusedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f),
        label = "tvFocusScale"
    )
    val ringColor by animateColorAsState(
        targetValue = when {
            !showFocusRing -> Color.Transparent
            ringColorOverride != null -> ringColorOverride
            glass.isDark -> Color.White.copy(alpha = 0.94f)
            else -> glass.accentIndigo
        },
        animationSpec = tween(durationMillis = 150),
        label = "tvFocusRingColor"
    )
    val glowColor by animateColorAsState(
        targetValue = if (showFocusRing) glass.accentIce.copy(alpha = 0.42f) else Color.Transparent,
        animationSpec = tween(durationMillis = 150),
        label = "tvFocusGlowColor"
    )

    this
        .onFocusChanged { isFocused = it.isFocused }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (ringColor.alpha > 0.01f) {
                val rPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
                val outerPad = 3.dp.toPx()
                drawRoundRect(
                    color = glowColor,
                    topLeft = Offset(-outerPad, -outerPad),
                    size = Size(size.width + outerPad * 2f, size.height + outerPad * 2f),
                    cornerRadius = CornerRadius(rPx + outerPad, rPx + outerPad),
                    style = Stroke(width = 4.dp.toPx())
                )
                drawRoundRect(
                    color = ringColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(rPx, rPx),
                    style = Stroke(width = 2.2.dp.toPx())
                )
            }
        }
}
