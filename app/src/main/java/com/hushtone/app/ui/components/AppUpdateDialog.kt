package com.hushtone.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hushtone.app.BuildConfig
import com.hushtone.app.R
import com.hushtone.app.ui.theme.LiquidGlassBlurredSurface
import com.hushtone.app.ui.theme.LocalLiquidGlass
import com.hushtone.app.ui.theme.MonoNumericStyle
import com.hushtone.app.ui.theme.TvFocusHostOverlay
import com.hushtone.app.ui.theme.liquidGlassPressScale
import com.hushtone.app.ui.theme.rememberIsTvDevice
import com.hushtone.app.ui.theme.tvFocusAppearance
import com.hushtone.app.update.UpdateErrorType
import com.hushtone.app.update.UpdateUiState
import java.util.Locale

@Composable
fun AppUpdateDialog(
    updateState: UpdateUiState,
    backdropLayer: GraphicsLayer?,
    rootOriginInRoot: Offset,
    onConfirmUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismissPrompt: () -> Unit,
    onInstallOrPermission: () -> Unit,
    onOpenReleasePage: () -> Unit,
    onRetryCheck: () -> Unit
) {
    val shouldShow = when (updateState) {
        is UpdateUiState.Available -> updateState.showPrompt
        is UpdateUiState.Downloading -> true
        is UpdateUiState.ReadyToInstall -> updateState.showPrompt
        is UpdateUiState.Unconfigured -> updateState.showPrompt
        is UpdateUiState.Error -> updateState.showPrompt
        else -> false
    }
    if (!shouldShow) return

    val glass = LocalLiquidGlass.current
    val isTvDevice = rememberIsTvDevice()
    val primaryFocusRequester = remember { FocusRequester() }
    val isDownloading = updateState is UpdateUiState.Downloading

    BackHandler(enabled = true) {
        if (!isDownloading) {
            onDismissPrompt()
        }
    }

    LaunchedEffect(updateState::class, isTvDevice) {
        if (isTvDevice) {
            runCatching { primaryFocusRequester.requestFocus() }
        }
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape(26.dp)
    val dialogFill = lerp(Color(0xC9141418), Color(0xB8DEDEE6), glass.lightProgress)
    val dialogHighlightTop = lerp(Color(0x2EFFFFFF), Color(0x90FFFFFF), glass.lightProgress)
    val dialogHighlightBottom = lerp(Color(0x06FFFFFF), Color(0x24FFFFFF), glass.lightProgress)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.scrim)
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = scrimInteraction,
                indication = null
            ) {
                if (!isDownloading) onDismissPrompt()
            },
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassBlurredSurface(
            backdropLayer = backdropLayer,
            rootOriginInRoot = rootOriginInRoot,
            shape = cardShape,
            cornerRadiusHint = 26.dp,
            refractionStrength = 10.dp,
            blurRadius = 26.dp,
            isHighlighted = true,
            surfaceFillOverride = dialogFill,
            highlightTopOverride = dialogHighlightTop,
            highlightBottomOverride = dialogHighlightBottom,
            modifier = Modifier
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {}
                )
                .testTag("app_update_dialog")
        ) {
            TvFocusHostOverlay(isActive = true) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (updateState) {
                is UpdateUiState.Available -> {
                    val release = updateState.release
                    DialogHeaderRow(
                        icon = Icons.Outlined.SystemUpdate,
                        title = stringResource(R.string.update_dialog_title),
                        subtitle = release.title
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(glass.contentInnerWell)
                                .border(1.dp, glass.glassBorder, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.update_dialog_version_badge,
                                    BuildConfig.VERSION_NAME,
                                    release.versionName
                                ),
                                style = MonoNumericStyle.merge(MaterialTheme.typography.labelMedium),
                                fontWeight = FontWeight.SemiBold,
                                color = glass.textPrimary
                            )
                        }

                        if (release.apkSizeBytes > 0L) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(glass.contentInnerWell)
                                    .border(1.dp, glass.glassBorder, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = formatMegabytes(release.apkSizeBytes),
                                    style = MonoNumericStyle.merge(MaterialTheme.typography.labelMedium),
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.update_dialog_notes_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp, max = 164.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.contentInnerWell)
                            .border(1.dp, glass.glassBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = release.releaseNotes.ifBlank {
                                stringResource(R.string.update_dialog_no_notes)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DialogSecondaryButton(
                            label = stringResource(R.string.update_dialog_later),
                            onClick = onDismissPrompt,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("update_later_button")
                        )
                        DialogPrimaryButton(
                            label = if (!release.apkDownloadUrl.isNullOrBlank()) {
                                stringResource(R.string.update_dialog_update_now)
                            } else {
                                stringResource(R.string.update_dialog_open_release)
                            },
                            onClick = onConfirmUpdate,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(primaryFocusRequester)
                                .testTag("update_confirm_button")
                        )
                    }
                }

                is UpdateUiState.Downloading -> {
                    val total = updateState.totalBytes
                    val downloaded = updateState.downloadedBytes
                    val rawProgress = if (total > 0L) {
                        (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val animatedProgress by animateFloatAsState(
                        targetValue = rawProgress,
                        animationSpec = tween(durationMillis = 150),
                        label = "apkDownloadProgress"
                    )

                    DialogHeaderRow(
                        icon = Icons.Outlined.DownloadForOffline,
                        title = stringResource(R.string.update_downloading_title),
                        subtitle = updateState.release.title
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(glass.contentInnerWell)
                                .border(1.dp, glass.glassBorder, CircleShape)
                        ) {
                            if (total > 0L) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(glass.accentIce)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.35f)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(glass.accentIce.copy(alpha = 0.7f))
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val sizeText = if (total > 0L) {
                                "${formatMegabytes(downloaded)} / ${formatMegabytes(total)}"
                            } else {
                                formatMegabytes(downloaded)
                            }
                            Text(
                                text = sizeText,
                                style = MonoNumericStyle.merge(MaterialTheme.typography.labelMedium),
                                color = glass.textSecondary
                            )
                            if (total > 0L) {
                                Text(
                                    text = "${(animatedProgress * 100f).toInt()}%",
                                    style = MonoNumericStyle.merge(MaterialTheme.typography.labelMedium),
                                    fontWeight = FontWeight.Bold,
                                    color = glass.textPrimary
                                )
                            }
                        }
                    }

                    DialogSecondaryButton(
                        label = stringResource(R.string.update_downloading_cancel),
                        onClick = onCancelDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(primaryFocusRequester)
                            .testTag("update_cancel_button")
                    )
                }

                is UpdateUiState.ReadyToInstall -> {
                    DialogHeaderRow(
                        icon = Icons.Outlined.InstallMobile,
                        title = stringResource(R.string.update_ready_title),
                        subtitle = updateState.release.title
                    )

                    Text(
                        text = if (updateState.requiresUnknownSourcesPermission) {
                            stringResource(R.string.update_permission_needed)
                        } else {
                            updateState.release.apkFileName ?: "HushTone v${updateState.release.versionName}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DialogSecondaryButton(
                            label = stringResource(R.string.update_dialog_later),
                            onClick = onDismissPrompt,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("update_ready_later_button")
                        )
                        DialogPrimaryButton(
                            label = if (updateState.requiresUnknownSourcesPermission) {
                                stringResource(R.string.update_permission_button)
                            } else {
                                stringResource(R.string.update_ready_install_now)
                            },
                            onClick = onInstallOrPermission,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(primaryFocusRequester)
                                .testTag(
                                    if (updateState.requiresUnknownSourcesPermission) {
                                        "update_permission_button"
                                    } else {
                                        "update_install_button"
                                    }
                                )
                        )
                    }
                }

                is UpdateUiState.Unconfigured -> {
                    DialogHeaderRow(
                        icon = Icons.Outlined.SystemUpdate,
                        title = stringResource(R.string.update_error_title),
                        subtitle = stringResource(R.string.update_status_unconfigured)
                    )
                    Text(
                        text = stringResource(R.string.update_error_unconfigured),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                    DialogPrimaryButton(
                        label = stringResource(R.string.update_close),
                        onClick = onDismissPrompt,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(primaryFocusRequester)
                            .testTag("update_close_button")
                    )
                }

                is UpdateUiState.Error -> {
                    val isDownloadError = updateState.errorType == UpdateErrorType.DOWNLOAD
                    DialogHeaderRow(
                        icon = Icons.Outlined.CloudOff,
                        title = stringResource(R.string.update_error_title),
                        subtitle = updateState.release?.title ?: stringResource(R.string.update_status_error)
                    )
                    Text(
                        text = stringResource(
                            if (isDownloadError) R.string.update_error_download else R.string.update_error_network
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                    if (!updateState.errorDetail.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.contentInnerWell)
                                .border(1.dp, glass.glassBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.update_error_detail, updateState.errorDetail),
                                style = MonoNumericStyle.merge(MaterialTheme.typography.bodySmall),
                                color = glass.textMuted,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isDownloadError && updateState.release != null) {
                            DialogSecondaryButton(
                                label = stringResource(R.string.update_dialog_open_release),
                                onClick = onOpenReleasePage,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("update_open_release_button")
                            )
                            DialogPrimaryButton(
                                label = stringResource(R.string.update_retry),
                                onClick = onConfirmUpdate,
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(primaryFocusRequester)
                                    .testTag("update_retry_button")
                            )
                        } else {
                            DialogSecondaryButton(
                                label = stringResource(R.string.update_close),
                                onClick = onDismissPrompt,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("update_close_button")
                            )
                            DialogPrimaryButton(
                                label = stringResource(R.string.update_retry),
                                onClick = onRetryCheck,
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(primaryFocusRequester)
                                    .testTag("update_retry_button")
                            )
                        }
                    }
                }

                else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogHeaderRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val glass = LocalLiquidGlass.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(glass.contentInnerWell)
                .border(1.dp, glass.glassBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glass.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DialogPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.96f)
            .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp, focusedScale = 1.03f)
            .clip(CircleShape)
            .background(glass.accentIce)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = glass.onAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DialogSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .liquidGlassPressScale(interactionSource = interactionSource, pressedScale = 0.96f)
            .tvFocusAppearance(shape = CircleShape, cornerRadius = 24.dp, focusedScale = 1.03f)
            .clip(CircleShape)
            .background(glass.contentInnerWell)
            .border(1.dp, glass.glassBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatMegabytes(bytes: Long): String {
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
