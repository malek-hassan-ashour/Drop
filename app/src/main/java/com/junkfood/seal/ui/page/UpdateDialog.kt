package com.junkfood.seal.ui.page

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.DropLinks
import com.junkfood.seal.util.SafeIntentUtil
import com.junkfood.seal.util.UpdateManager
import com.junkfood.seal.util.UpdateUtil

@Composable
fun DropUpdateAvailableDialog(
    installedVersion: String,
    latestVersion: String,
    releaseNotes: String,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit,
    downloadStatus: UpdateUtil.DownloadStatus = UpdateUtil.DownloadStatus.NotYet,
    onInstallReady: (() -> Unit)? = null,
    onOpenReleases: (() -> Unit)? = null,
) {
    val colors = DropTheme.colors
    val isDark = colors.isDark

    val containerBg = if (isDark) colors.darkSurface else colors.surface
    val cardBorder = if (isDark) colors.darkSurfaceBorder else colors.border
    val secondarySurface = if (isDark) colors.darkSurfaceElevated else colors.surface2
    val titleColor = if (isDark) colors.onDarkSurface else colors.text
    val bodyColor = if (isDark) colors.darkSurfaceMuted else colors.textSecondary
    val latestBadgeBg = if (isDark) colors.primary.copy(alpha = 0.18f) else colors.primarySoft
    val latestBadgeFg = if (isDark) colors.primary else colors.onPrimarySoft

    Dialog(
        onDismissRequest = onLater,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = containerBg,
            shadowElevation = 12.dp,
            tonalElevation = 4.dp,
            border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
            modifier =
                Modifier.fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 420.dp)
                    .testTag("drop_update_dialog"),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(56.dp)
                            .background(color = colors.primary, shape = RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NewReleases,
                        contentDescription = stringResource(R.string.drop_update_dialog_title),
                        tint = colors.onPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.drop_update_dialog_title),
                        style =
                            MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        color = titleColor,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.drop_update_dialog_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = bodyColor,
                        textAlign = TextAlign.Center,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = secondarySurface,
                    border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.drop_update_current_version),
                                style = MaterialTheme.typography.labelSmall,
                                color = bodyColor,
                            )
                            Text(
                                text = installedVersion,
                                style =
                                    MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                color = titleColor,
                                modifier = Modifier.testTag("update_dialog_installed_version"),
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = bodyColor,
                            modifier = Modifier.padding(horizontal = 8.dp).size(18.dp),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.drop_update_latest_version),
                                style = MaterialTheme.typography.labelSmall,
                                color = bodyColor,
                            )
                            Surface(
                                shape = RoundedCornerShape(DropDimens.RadiusPill),
                                color = latestBadgeBg,
                            ) {
                                Text(
                                    text = latestVersion,
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                    color = latestBadgeFg,
                                    modifier =
                                        Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            .testTag("update_dialog_latest_version"),
                                )
                            }
                        }
                    }
                }

                if (releaseNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = secondarySurface,
                        border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.drop_update_release_notes),
                                style =
                                    MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                color = titleColor,
                            )
                            Column(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .heightIn(max = 150.dp)
                                        .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bodyColor,
                                    modifier = Modifier.testTag("update_dialog_release_notes"),
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (downloadStatus) {
                        is UpdateUtil.DownloadStatus.Progress -> {
                            Text(
                                text =
                                    stringResource(
                                        R.string.drop_update_downloading_percent,
                                        downloadStatus.percent,
                                    ),
                                style = MaterialTheme.typography.labelLarge,
                                color = titleColor,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                            LinearProgressIndicator(
                                progress = { (downloadStatus.percent / 100f).coerceIn(0f, 1f) },
                                color = colors.primary,
                                trackColor = secondarySurface,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(DropDimens.RadiusPill))
                                        .testTag("update_download_progress"),
                            )
                            OutlinedButton(
                                onClick = onLater,
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = titleColor),
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.ActionButtonHeight)
                                        .testTag("update_later_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.drop_update_hide),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                )
                            }
                        }

                        UpdateUtil.DownloadStatus.Verifying -> {
                            Text(
                                text = stringResource(R.string.drop_update_verifying),
                                style = MaterialTheme.typography.labelLarge,
                                color = titleColor,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                            LinearProgressIndicator(
                                color = colors.primary,
                                trackColor = secondarySurface,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(DropDimens.RadiusPill))
                                        .testTag("update_download_verifying"),
                            )
                        }

                        is UpdateUtil.DownloadStatus.Finished -> {
                            Text(
                                text = stringResource(R.string.drop_update_ready_to_install),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentLimeDeep,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = { onInstallReady?.invoke() },
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = colors.ctaContainer,
                                        contentColor = colors.onCta,
                                    ),
                                border =
                                    if (colors.ctaBorder != Color.Transparent) {
                                        BorderStroke(1.25.dp, colors.ctaBorder)
                                    } else null,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.SecondaryButtonHeight)
                                        .testTag("update_install_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.drop_update_install),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                )
                            }
                            OutlinedButton(
                                onClick = onLater,
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = titleColor),
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.ActionButtonHeight)
                                        .testTag("update_later_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.drop_reminder_later),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                )
                            }
                        }

                        is UpdateUtil.DownloadStatus.Failed -> {
                            Text(
                                text = stringResource(downloadStatus.errorMessageRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().testTag("update_download_error"),
                            )
                            Button(
                                onClick = onUpdateNow,
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = colors.ctaContainer,
                                        contentColor = colors.onCta,
                                    ),
                                border =
                                    if (colors.ctaBorder != Color.Transparent) {
                                        BorderStroke(1.25.dp, colors.ctaBorder)
                                    } else null,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.SecondaryButtonHeight)
                                        .testTag("update_confirm_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.drop_retry),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                )
                            }
                            if (onOpenReleases != null) {
                                OutlinedButton(
                                    onClick = onOpenReleases,
                                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                                    border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
                                    colors =
                                        ButtonDefaults.outlinedButtonColors(
                                            contentColor = titleColor
                                        ),
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .height(DropDimens.ActionButtonHeight)
                                            .testTag("update_open_releases_button"),
                                ) {
                                    Text(text = stringResource(R.string.drop_update_open_releases))
                                }
                            }
                            OutlinedButton(
                                onClick = onLater,
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = titleColor),
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.ActionButtonHeight)
                                        .testTag("update_later_button"),
                            ) {
                                Text(text = stringResource(R.string.drop_reminder_later))
                            }
                        }

                        UpdateUtil.DownloadStatus.NotYet -> {
                            Button(
                                onClick = onUpdateNow,
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = colors.ctaContainer,
                                        contentColor = colors.onCta,
                                    ),
                                border =
                                    if (colors.ctaBorder != Color.Transparent) {
                                        BorderStroke(1.25.dp, colors.ctaBorder)
                                    } else null,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.SecondaryButtonHeight)
                                        .testTag("update_confirm_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.drop_update_now),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                )
                            }

                            OutlinedButton(
                                onClick = onLater,
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = titleColor),
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.ActionButtonHeight)
                                        .testTag("update_later_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.drop_reminder_later),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateDialog(onDismissRequest: () -> Unit, release: UpdateUtil.Release) {
    val context = LocalContext.current
    val installedVersion = UpdateUtil.getInstalledVersionName(context)
    val latestVersion = UpdateUtil.formatDisplayVersion(release.tagName ?: release.name)
    val downloadStatus by UpdateManager.downloadState.collectAsStateWithLifecycle()

    DropUpdateAvailableDialog(
        installedVersion = installedVersion,
        latestVersion = latestVersion,
        releaseNotes = release.body.orEmpty().trim(),
        downloadStatus = downloadStatus,
        onUpdateNow = {
            UpdateManager.startUpdateDownload(context, release)
        },
        onInstallReady = {
            UpdateUtil.installLatestApk(context)
        },
        onOpenReleases = {
            SafeIntentUtil.openExternalUrl(
                context,
                release.htmlUrl?.takeIf { it.isNotBlank() } ?: DropLinks.RELEASES_URL,
            )
        },
        onLater = {
            UpdateManager.onLaterClicked(release)
            onDismissRequest()
        },
    )
}

@Composable
fun DropUpdateErrorDialog(
    errorReason: UpdateUtil.UpdateErrorReason,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DropTheme.colors
    val isDark = colors.isDark
    val containerBg = if (isDark) colors.darkSurface else colors.surface
    val cardBorder = if (isDark) colors.darkSurfaceBorder else colors.border
    val titleColor = if (isDark) colors.onDarkSurface else colors.text
    val bodyColor = if (isDark) colors.darkSurfaceMuted else colors.textSecondary

    val messageRes =
        when (errorReason) {
            UpdateUtil.UpdateErrorReason.MISSING_APK_ASSET ->
                R.string.drop_update_missing_apk_msg
            UpdateUtil.UpdateErrorReason.INVALID_RESPONSE ->
                R.string.drop_update_invalid_response_msg
            UpdateUtil.UpdateErrorReason.NETWORK_ERROR,
            UpdateUtil.UpdateErrorReason.HTTP_ERROR -> R.string.drop_update_network_error_msg
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = containerBg,
            shadowElevation = 12.dp,
            tonalElevation = 4.dp,
            border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
            modifier =
                Modifier.fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 400.dp)
                    .testTag("drop_update_error_dialog"),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(52.dp)
                            .background(color = colors.errorContainer, shape = RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Update,
                        contentDescription = stringResource(R.string.drop_update_error_title),
                        tint = colors.error,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.drop_update_error_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = titleColor,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(messageRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = bodyColor,
                        textAlign = TextAlign.Center,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(DropDimens.RadiusButton),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = colors.ctaContainer,
                                contentColor = colors.onCta,
                            ),
                        border =
                            if (colors.ctaBorder != Color.Transparent) {
                                BorderStroke(1.25.dp, colors.ctaBorder)
                            } else null,
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(DropDimens.SecondaryButtonHeight)
                                .testTag("update_retry_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.drop_retry),
                            style =
                                MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                        )
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(DropDimens.RadiusButton),
                        border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = titleColor),
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(DropDimens.ActionButtonHeight)
                                .testTag("update_error_dismiss_button"),
                    ) {
                        Text(text = stringResource(R.string.dismiss))
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateReminderDialog(
    onCheckUpdates: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = DropTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        icon = { Icon(Icons.Outlined.Update, contentDescription = null, tint = colors.primary) },
        title = {
            Text(
                text = stringResource(R.string.drop_reminder_title),
                color = colors.text,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.drop_reminder_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        SafeIntentUtil.openExternalUrl(context, DropLinks.OFFICIAL_WEBSITE_URL)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("reminder_website_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.drop_about_official_website))
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        SafeIntentUtil.openExternalUrl(context, DropLinks.TELEGRAM_URL)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("reminder_telegram_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.drop_about_telegram))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onCheckUpdates,
                modifier = Modifier.testTag("reminder_check_updates_btn"),
            ) {
                Text(stringResource(R.string.drop_about_check_updates))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("reminder_later_btn"),
            ) {
                Text(stringResource(R.string.drop_reminder_later))
            }
        },
    )
}
