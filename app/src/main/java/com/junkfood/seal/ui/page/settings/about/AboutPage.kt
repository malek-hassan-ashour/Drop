package com.junkfood.seal.ui.page.settings.about

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.UpdateDisabled
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.UrlAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.packageInfo
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.AUTO_UPDATE
import com.junkfood.seal.util.DropLinks
import com.junkfood.seal.util.LAST_UPDATE_REMINDER_AT
import com.junkfood.seal.util.ManualCheckOutcome
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.updateLong
import com.junkfood.seal.util.SafeIntentUtil
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.UpdateManager
import com.junkfood.seal.util.UpdateUtil
import kotlinx.coroutines.launch

const val YtdlpRepository = DropLinks.YTDLP_REPO_URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutPage(
    onNavigateBack: () -> Unit,
    onNavigateToCreditsPage: () -> Unit,
    onNavigateToUpdatePage: () -> Unit,
) {
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
            rememberTopAppBarState(),
            canScroll = { true },
        )
    val colors = DropTheme.colors
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val versionName = UpdateUtil.getInstalledVersionName(context)
    val versionCode = UpdateUtil.getInstalledVersionCode(context)
    val versionReport = App.getVersionReport()

    val manualState by UpdateManager.manualState.collectAsStateWithLifecycle()
    val isCheckingUpdate = manualState.isChecking
    var isAutoUpdateEnabled by remember { mutableStateOf(PreferenceUtil.isAutoUpdateEnabled()) }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.bg,
        topBar = {
            LargeTopAppBar(
                title = { Text(text = stringResource(id = R.string.about)) },
                navigationIcon = { BackButton { onNavigateBack() } },
                colors =
                    TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = colors.bg,
                        scrolledContainerColor = colors.nav,
                        titleContentColor = colors.text,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().padding(paddingValues),
                contentPadding = PaddingValues(DropDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space14),
            ) {
                // Hero DROP Identity Card
                item {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.fillMaxWidth().testTag("about_hero_card"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space16),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color.White,
                                border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                modifier = Modifier.size(84.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.drop_icon_foreground),
                                    contentDescription = stringResource(R.string.drop_app_full_name),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            Text(
                                text = stringResource(R.string.drop_app_full_name),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.text,
                                textAlign = TextAlign.Center,
                            )

                            Surface(
                                shape = RoundedCornerShape(DropDimens.RadiusPill),
                                color = colors.primarySoft,
                                modifier =
                                    Modifier.clip(RoundedCornerShape(DropDimens.RadiusPill))
                                        .clickable {
                                            clipboardManager.setText(AnnotatedString(versionReport))
                                            ToastUtil.makeToast(R.string.info_copied)
                                        },
                            ) {
                                Text(
                                    text =
                                        stringResource(
                                            R.string.drop_about_installed_version,
                                            versionName,
                                            versionCode,
                                        ),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                    color = colors.onPrimarySoft,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }

                            Text(
                                text = stringResource(R.string.drop_about_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )

                            // Developer pill
                            Surface(
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                color = colors.surface2,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = colors.accentLimeDeep,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text =
                                            "${stringResource(R.string.drop_developer_label)}: ${
                                                stringResource(R.string.drop_developer_name)
                                            }",
                                        style =
                                            MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Medium
                                            ),
                                        color = colors.text,
                                    )
                                }
                            }

                            // Primary Update Action + Quick Follow Row
                            Button(
                                onClick = {
                                    if (isCheckingUpdate) return@Button
                                    LAST_UPDATE_REMINDER_AT.updateLong(System.currentTimeMillis())
                                    scope.launch {
                                        if (
                                            UpdateManager.checkManually(context) ==
                                                ManualCheckOutcome.UP_TO_DATE
                                        ) {
                                            ToastUtil.makeToast(
                                                context.getString(R.string.app_up_to_date)
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.PrimaryControlHeight)
                                        .testTag("about_check_updates_btn"),
                            ) {
                                if (isCheckingUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.drop_about_checking_updates))
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Update,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.drop_about_check_updates))
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        SafeIntentUtil.openExternalUrl(
                                            context,
                                            DropLinks.DEVELOPER_GITHUB,
                                        )
                                    },
                                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                                    border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                    modifier =
                                        Modifier.weight(1f)
                                            .height(DropDimens.SecondaryButtonHeight)
                                            .testTag("about_github_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Code,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.drop_about_github_follow),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        SafeIntentUtil.openExternalUrl(
                                            context,
                                            DropLinks.TELEGRAM_URL,
                                        )
                                    },
                                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                                    border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                    modifier =
                                        Modifier.weight(1f)
                                            .height(DropDimens.SecondaryButtonHeight)
                                            .testTag("about_telegram_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.drop_about_telegram),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Official Links, Support, Updates & Licenses Card
                item {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation =
                            CardDefaults.cardElevation(
                                defaultElevation = DropDimens.CardElevationSubtle
                            ),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AboutActionRow(
                                icon = Icons.Outlined.Language,
                                title = stringResource(R.string.drop_about_official_website),
                                subtitle = stringResource(R.string.drop_about_official_website_desc),
                                testTag = "about_official_website_row",
                                onClick = {
                                    SafeIntentUtil.openExternalUrl(
                                        context,
                                        DropLinks.OFFICIAL_WEBSITE_URL,
                                    )
                                },
                            )
                            HorizontalDivider(color = colors.border)
                            AboutActionRow(
                                icon = Icons.Outlined.Folder,
                                title = stringResource(R.string.drop_about_repo),
                                subtitle = stringResource(R.string.drop_about_repo_desc),
                                testTag = "about_repo_row",
                                onClick = {
                                    SafeIntentUtil.openExternalUrl(
                                        context,
                                        DropLinks.REPOSITORY_URL,
                                    )
                                },
                            )
                            HorizontalDivider(color = colors.border)
                            AboutActionRow(
                                icon = Icons.Outlined.Email,
                                title = stringResource(R.string.drop_about_support_email),
                                subtitle = stringResource(R.string.drop_about_support_email_desc),
                                testTag = "about_support_email_row",
                                onClick = {
                                    SafeIntentUtil.openSupportEmail(
                                        context = context,
                                        body = "\n\n---\n$versionReport",
                                    )
                                },
                            )
                            HorizontalDivider(color = colors.border)
                            AboutActionRow(
                                icon =
                                    if (isAutoUpdateEnabled) Icons.Outlined.Update
                                    else Icons.Outlined.UpdateDisabled,
                                title = stringResource(R.string.auto_update),
                                subtitle = stringResource(R.string.check_for_updates_desc),
                                testTag = "about_auto_update_row",
                                onClick = onNavigateToUpdatePage,
                            )
                            HorizontalDivider(color = colors.border)
                            AboutActionRow(
                                icon = Icons.Outlined.AutoAwesome,
                                title = stringResource(R.string.drop_about_licenses),
                                subtitle = stringResource(R.string.drop_about_licenses_desc),
                                testTag = "about_licenses_row",
                                onClick = onNavigateToCreditsPage,
                            )
                            HorizontalDivider(color = colors.border)
                            AboutActionRow(
                                icon = Icons.Outlined.Info,
                                title = stringResource(R.string.drop_about_package_label),
                                subtitle = context.packageName,
                                testTag = "about_package_row",
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(context.packageName))
                                    ToastUtil.makeToast(R.string.info_copied)
                                },
                            )
                        }
                    }
                }

                // Copyright & Intellectual Property Card
                item {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation =
                            CardDefaults.cardElevation(
                                defaultElevation = DropDimens.CardElevationSubtle
                            ),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.fillMaxWidth().testTag("about_copyright_card"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space16),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "DROP Downloader",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.text,
                            )
                            Text(
                                text = "Developed by Malek Hassan Ashour",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accentLimeDeep,
                            )
                            Text(
                                text = "Copyright © 2026 Malek Hassan Ashour. Subject to GPL-3.0 terms.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Licensed under GNU General Public License v3.0 (GPL-3.0)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = DropTheme.colors
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = DropDimens.Space16, vertical = 14.dp)
                .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier =
                Modifier.size(40.dp)
                    .clip(RoundedCornerShape(DropDimens.RadiusBadge))
                    .background(colors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentLimeDeep,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
        )
    }
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
@Composable
@Preview
fun AutoUpdateUnavailableDialog(onDismissRequest: () -> Unit = {}) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val hyperLinkText = stringResource(id = R.string.switch_to_github_builds)
    val text = stringResource(id = R.string.auto_update_disabled_msg, "F-Droid", hyperLinkText)

    val annotatedString = buildAnnotatedString {
        append(text)
        val startIndex = text.indexOf(hyperLinkText)
        if (startIndex >= 0) {
            val endIndex = startIndex + hyperLinkText.length
            addUrlAnnotation(
                UrlAnnotation(DropLinks.LATEST_RELEASE_URL),
                start = startIndex,
                end = endIndex,
            )
            addStyle(
                SpanStyle(
                    color = MaterialTheme.colorScheme.tertiary,
                    textDecoration = TextDecoration.Underline,
                ),
                start = startIndex,
                end = endIndex,
            )
        }
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            ConfirmButton(stringResource(id = R.string.got_it)) { onDismissRequest() }
        },
        icon = { Icon(Icons.Outlined.UpdateDisabled, null) },
        title = {
            Text(
                text = stringResource(id = R.string.feature_unavailable),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            ClickableText(
                text = annotatedString,
                onClick = { index ->
                    annotatedString.getUrlAnnotations(index, index).firstOrNull()?.let {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        SafeIntentUtil.openExternalUrl(context, it.item.url)
                    }
                },
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        MaterialTheme.colorScheme.onSurfaceVariant
                    ),
            )
        },
    )
}
