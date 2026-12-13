package com.hushtone.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Provides iOS-style elastic rubber-band overscroll bounce when scrolling past the top or bottom
 * boundaries of the vertical card list, springing smoothly back to rest on release.
 */
@Stable
class RubberBandOverscrollState(
    private val scope: CoroutineScope,
    private val maxStretchPx: Float
) {
    val offsetY = Animatable(0f)

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val current = offsetY.value
            if (source == NestedScrollSource.UserInput && current != 0f) {
                // If user drags back toward rest, unwind overscroll before scrolling list content
                if ((current > 0f && available.y < 0f) || (current < 0f && available.y > 0f)) {
                    val newOffset = if (current > 0f) {
                        (current + available.y).coerceAtLeast(0f)
                    } else {
                        (current + available.y).coerceAtMost(0f)
                    }
                    val consumedY = newOffset - current
                    scope.launch { offsetY.snapTo(newOffset) }
                    return Offset(0f, consumedY)
                }
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            if (source == NestedScrollSource.UserInput && available.y != 0f) {
                val current = offsetY.value
                // Progressive rubber-band damping factor
                val normalized = (abs(current) / maxStretchPx).coerceIn(0f, 1f)
                val resistance = 0.48f * (1f - normalized * 0.72f)
                val next = (current + available.y * resistance).coerceIn(-maxStretchPx, maxStretchPx)
                scope.launch { offsetY.snapTo(next) }
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (offsetY.value != 0f) {
                springBack()
            }
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (offsetY.value != 0f) {
                springBack()
            }
            return Velocity.Zero
        }
    }

    private fun springBack() {
        scope.launch {
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }
}

@Composable
fun rememberRubberBandOverscrollState(
    maxStretch: Dp = 110.dp
): RubberBandOverscrollState {
    val scope = rememberCoroutineScope()
    val maxStretchPx = with(LocalDensity.current) { maxStretch.toPx() }
    return remember(scope, maxStretchPx) {
        RubberBandOverscrollState(scope = scope, maxStretchPx = maxStretchPx)
    }
}
