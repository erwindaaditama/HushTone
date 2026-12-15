package com.hushtone.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.hushtone.app.model.NoiseType
import com.hushtone.app.ui.theme.ContentSurfaceCard
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.LocalTvFocusHost
import com.hushtone.app.ui.theme.SlidingFocusOverlayContainer
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberSlidingSelectorController
import com.hushtone.app.ui.theme.slidingSelectorItem
import com.hushtone.app.ui.theme.tvFocusAppearance

@Composable
fun NoiseTypeCard(
    selectedNoise: NoiseType,
    isPlaying: Boolean,
    onSelectNoise: (NoiseType) -> Unit,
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
            Text(
                text = "Noise Type",
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )

            Spacer(modifier = Modifier.height(14.dp))

            val selectorController = rememberSlidingSelectorController()
            val selectedIndex = NoiseType.entries.indexOf(selectedNoise).coerceAtLeast(0)
            val selectedAccent = when (selectedNoise) {
                NoiseType.WHITE -> glass.noiseWhite
                NoiseType.PINK -> glass.noisePink
                NoiseType.BROWN -> glass.noiseBrown
            }
            val selectedOverlayFill = if (selectedNoise == NoiseType.WHITE) {
                lerp(
                    selectedAccent.copy(alpha = 0.18f),
                    Color(0xFFE2E8F0).copy(alpha = 0.85f),
                    glass.lightProgress
                )
            } else {
                selectedAccent.copy(alpha = lerp(0.18f, 0.14f, glass.lightProgress))
            }
            val selectedOverlayBorder = if (selectedNoise == NoiseType.WHITE) {
                lerp(
                    selectedAccent.copy(alpha = 0.90f),
                    Color(0xFF475569).copy(alpha = 0.85f),
                    glass.lightProgress
                )
            } else {
                selectedAccent.copy(alpha = 0.90f)
            }

            SlidingFocusOverlayContainer(
                controller = selectorController,
                cornerRadius = 16.dp,
                selectedIndex = selectedIndex,
                selectedFillColor = selectedOverlayFill,
                selectedBorderColor = selectedOverlayBorder,
                selectedBorderWidth = 1.5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NoiseType.entries.forEachIndexed { index, type ->
                        NoiseOptionTile(
                            noiseType = type,
                            isSelected = type == selectedNoise,
                            onClick = { onSelectNoise(type) },
                            modifier = Modifier
                                .weight(1f)
                                .slidingSelectorItem(selectorController, index)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = selectedNoise,
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = 180)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = 120))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("noise_explanation_text"),
                label = "noiseExplanationText"
            ) { noise ->
                Text(
                    text = noise.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
            }
        }
    }
}

@Composable
private fun NoiseOptionTile(
    noiseType: NoiseType,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }

    val tileAccent: Color = when (noiseType) {
        NoiseType.WHITE -> glass.noiseWhite
        NoiseType.PINK -> glass.noisePink
        NoiseType.BROWN -> glass.noiseBrown
    }

    val iconTint: Color = when (noiseType) {
        NoiseType.WHITE -> Color.White
        NoiseType.PINK -> glass.noisePink
        NoiseType.BROWN -> glass.noiseBrown
    }

    val iconCircleBg: Color = if (noiseType == NoiseType.WHITE) {
        lerp(
            tileAccent.copy(alpha = if (isSelected) 0.24f else 0.12f),
            if (isSelected) Color(0xFF475569) else Color(0xFF64748B),
            glass.lightProgress
        )
    } else {
        val alpha = if (isSelected) {
            lerp(0.24f, 0.20f, glass.lightProgress)
        } else {
            lerp(0.12f, 0.10f, glass.lightProgress)
        }
        tileAccent.copy(alpha = alpha)
    }

    val targetBorder = when {
        isSelected -> Color.Transparent
        noiseType == NoiseType.WHITE -> lerp(
            tileAccent.copy(alpha = 0.28f),
            Color(0xFF475569).copy(alpha = 0.25f),
            glass.lightProgress
        )
        else -> tileAccent.copy(alpha = 0.30f)
    }

    val targetBg = when {
        isSelected -> Color.Transparent
        noiseType == NoiseType.WHITE -> lerp(
            tileAccent.copy(alpha = 0.06f),
            Color(0xFFE2E8F0).copy(alpha = 0.45f),
            glass.lightProgress
        )
        else -> tileAccent.copy(alpha = 0.06f)
    }

    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(durationMillis = 220),
        label = "noiseBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 220),
        label = "noiseBg"
    )

    val icon: ImageVector = when (noiseType) {
        NoiseType.WHITE -> Icons.Rounded.GraphicEq
        NoiseType.PINK -> Icons.Rounded.Air
        NoiseType.BROWN -> Icons.Rounded.Waves
    }

    val shortLabel = when (noiseType) {
        NoiseType.WHITE -> "White"
        NoiseType.PINK -> "Pink"
        NoiseType.BROWN -> "Brown"
    }

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.96f)
            .tvFocusAppearance(
                shape = shape,
                cornerRadius = 16.dp,
                showRing = LocalTvFocusHost.current != null
            )
            .clip(shape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag("noise_option_${noiseType.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconCircleBg)
                .border(
                    width = 1.dp,
                    color = if (noiseType == NoiseType.WHITE) Color.White.copy(alpha = 0.55f)
                    else tileAccent.copy(alpha = 0.50f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = noiseType.title,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = shortLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            color = glass.textPrimary,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

