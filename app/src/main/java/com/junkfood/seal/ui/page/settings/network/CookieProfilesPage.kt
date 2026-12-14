package com.junkfood.seal.ui.page.settings.network

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CookieProfile
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.booleanState
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSwitchItem
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.DropDialog
import com.junkfood.seal.ui.component.HelpDialog
import com.junkfood.seal.ui.component.PasteFromClipBoardButton
import com.junkfood.seal.ui.component.PreferenceSwitchWithContainer
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.ui.theme.generateLabelColor
import com.junkfood.seal.util.COOKIES
import com.junkfood.seal.util.CookieProfileMeta
import com.junkfood.seal.util.CookieSource
import com.junkfood.seal.util.NetscapeCookieParser
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.USER_AGENT
import com.junkfood.seal.util.matchUrlFromClipboard
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookieProfilePage(
    cookiesViewModel: CookiesViewModel,
    navigateToCookieGeneratorPage: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
) {
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
            rememberTopAppBarState(),
            canScroll = { true },
        )
    val cookies by cookiesViewModel.cookiesFlow.collectAsStateWithLifecycle(emptyList())
    val vaultMeta by cookiesViewModel.vaultMetaFlow.collectAsStateWithLifecycle()
    val feedback by cookiesViewModel.feedbackFlow.collectAsStateWithLifecycle()
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val view = LocalView.current
    val colors = DropTheme.colors

    var showClearCookieDialog by remember { mutableStateOf(false) }
    var isCookieEnabled by remember { mutableStateOf(COOKIES.getBoolean()) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showBrowserUrlDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(cookies, vaultMeta) {
        if (cookies.isEmpty() && isCookieEnabled) {
            isCookieEnabled = false
            COOKIES.updateBoolean(false)
        } else {
            isCookieEnabled = COOKIES.getBoolean()
        }
    }

    val importLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                cookiesViewModel.importCookiesFromUri(context.contentResolver, uri)
            } else {
                cookiesViewModel.setReplaceTargetProfileId(null)
            }
        }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(text = stringResource(id = R.string.drop_cookies_settings_title)) },
                navigationIcon = { BackButton { onNavigateBack() } },
                actions = {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { showHelpDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.HelpOutline,
                            contentDescription = stringResource(R.string.how_does_it_work),
                        )
                    }
                    IconButton(onClick = { expanded = true }) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.show_more_actions),
                        )
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        var userAgent by USER_AGENT.booleanState
                        fun toggleUserAgent(boolean: Boolean = !userAgent) {
                            expanded = false
                            userAgent = boolean
                            USER_AGENT.updateBoolean(boolean)
                        }
                        DropdownMenuItem(
                            modifier =
                                Modifier.toggleable(
                                    value = userAgent,
                                    onValueChange = ::toggleUserAgent,
                                ),
                            leadingIcon = {
                                Checkbox(
                                    checked = userAgent,
                                    onCheckedChange = null,
                                    modifier = Modifier.clearAndSetSemantics {},
                                )
                            },
                            text = { Text(stringResource(id = R.string.ua_header)) },
                            onClick = ::toggleUserAgent,
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.FileOpen, null) },
                            text = { Text(stringResource(id = R.string.drop_cookies_method_import)) },
                            onClick = {
                                expanded = false
                                cookiesViewModel.setReplaceTargetProfileId(null)
                                importLauncher.launch(
                                    arrayOf("text/plain", "text/*", "application/octet-stream")
                                )
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.DeleteForever, null) },
                            text = { Text(stringResource(id = R.string.clear_all_cookies)) },
                            onClick = {
                                expanded = false
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                showClearCookieDialog = true
                            },
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = paddingValues.calculateTopPadding(),
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                PreferenceSwitchWithContainer(
                    title = stringResource(R.string.use_cookies),
                    icon = null,
                    isChecked = isCookieEnabled,
                    onClick = {
                        val hasUsableSession =
                            cookies.isNotEmpty() &&
                                vaultMeta.values.any { it.cookieCount > 0 && !it.keyResetRequired }
                        if (isCookieEnabled) {
                            isCookieEnabled = false
                            COOKIES.updateBoolean(false)
                        } else if (!hasUsableSession) {
                            showHelpDialog = true
                        } else {
                            isCookieEnabled = true
                            COOKIES.updateBoolean(true)
                        }
                    },
                )
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.drop_cookies_security_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (feedback !is CookieActionFeedback.Idle) {
                item {
                    CookieFeedbackBanner(
                        feedback = feedback,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            cookiesViewModel.setEditingProfile()
                            showBrowserUrlDialog = true
                        },
                        modifier =
                            Modifier.fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("cookies_method_browser_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = colors.ctaContainer,
                                contentColor = colors.onCta,
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.drop_cookies_method_browser),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            cookiesViewModel.setReplaceTargetProfileId(null)
                            importLauncher.launch(
                                arrayOf("text/plain", "text/*", "application/octet-stream")
                            )
                        },
                        modifier =
                            Modifier.fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("cookies_method_import_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.drop_cookies_method_import),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            items(items = cookies, key = { it.id }) { item ->
                val meta = vaultMeta[item.id]
                CookieProfileSessionCard(
                    profile = item,
                    meta = meta,
                    onSignIn = {
                        cookiesViewModel.setEditingProfile(item)
                        navigateToCookieGeneratorPage()
                    },
                    onReplaceFile = {
                        cookiesViewModel.setReplaceTargetProfileId(item.id)
                        importLauncher.launch(
                            arrayOf("text/plain", "text/*", "application/octet-stream")
                        )
                    },
                    onDelete = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        cookiesViewModel.setEditingProfile(item)
                        showDeleteDialog = true
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }

            item {
                val totalCookies = vaultMeta.values.sumOf { it.cookieCount }
                val siteCount =
                    vaultMeta.values.flatMap { it.domains }.distinct().size.coerceAtLeast(cookies.size)
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                Text(
                    text = stringResource(R.string.cookies_in_database, totalCookies, siteCount),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showBrowserUrlDialog) {
        CookieGeneratorDialog(
            cookiesViewModel = cookiesViewModel,
            navigateToCookieGeneratorPage = navigateToCookieGeneratorPage,
        ) {
            showBrowserUrlDialog = false
        }
    }

    if (showDeleteDialog) {
        DeleteCookieDialog(cookiesViewModel) { showDeleteDialog = false }
    }

    if (showHelpDialog) {
        HelpDialog(
            text = stringResource(id = R.string.cookies_usage_msg),
            onDismissRequest = { showHelpDialog = false },
        )
    }

    if (showClearCookieDialog) {
        ClearCookiesDialog(onDismissRequest = { showClearCookieDialog = false }) {
            view.slightHapticFeedback()
            cookiesViewModel.clearAllCookies()
        }
    }
}

@Composable
private fun CookieFeedbackBanner(
    feedback: CookieActionFeedback,
    modifier: Modifier = Modifier,
) {
    val isError = feedback is CookieActionFeedback.Error
    val containerColor =
        when (feedback) {
            is CookieActionFeedback.Error -> MaterialTheme.colorScheme.errorContainer
            is CookieActionFeedback.Working -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> DropTheme.colors.primarySoft
        }
    val contentColor =
        when (feedback) {
            is CookieActionFeedback.Error -> MaterialTheme.colorScheme.onErrorContainer
            is CookieActionFeedback.Working -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurface
        }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (feedback) {
                is CookieActionFeedback.Working -> {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                is CookieActionFeedback.Error -> {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            val text =
                when (feedback) {
                    CookieActionFeedback.Idle -> ""
                    CookieActionFeedback.Working -> stringResource(R.string.drop_cookies_saving)
                    is CookieActionFeedback.BrowserSaved ->
                        stringResource(
                            R.string.drop_cookies_saved_success,
                            feedback.count,
                            feedback.domain,
                        )
                    is CookieActionFeedback.Imported ->
                        stringResource(
                            R.string.drop_cookies_import_success,
                            feedback.count,
                            feedback.domain,
                        )
                    is CookieActionFeedback.Error ->
                        if (feedback.isBrowserEmpty) {
                            stringResource(R.string.drop_cookies_browser_empty)
                        } else {
                            stringResource(R.string.drop_cookies_import_invalid, feedback.detail)
                        }
                }
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun CookieProfileSessionCard(
    profile: CookieProfile,
    meta: CookieProfileMeta?,
    onSignIn: () -> Unit,
    onReplaceFile: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    val domainLabel =
        NetscapeCookieParser.normalizeHost(profile.url)
            ?: meta?.domains?.firstOrNull()
            ?: profile.url

    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val updatedText =
        if (meta != null && meta.updatedAtMillis > 0L) {
            dateFormatter.format(Date(meta.updatedAtMillis))
        } else {
            "—"
        }

    val statusText =
        when {
            meta == null || meta.cookieCount == 0 -> stringResource(R.string.drop_cookies_status_key_reset)
            meta.keyResetRequired -> stringResource(R.string.drop_cookies_status_key_reset)
            meta.allExpired -> stringResource(R.string.drop_cookies_status_expired)
            else -> stringResource(R.string.drop_cookies_status_ready)
        }
    val statusIsWarning = meta == null || meta.cookieCount == 0 || meta.keyResetRequired || meta.allExpired

    Surface(
        modifier = modifier.testTag("cookie_profile_card_${profile.id}"),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(12.dp)
                            .clip(CircleShape)
                            .background(profile.url.hashCode().generateLabelColor())
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = domainLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.drop_cookies_count_meta,
                                meta?.cookieCount ?: 0,
                                updatedText,
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("cookie_profile_delete_${profile.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.remove),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val sourceRes =
                    when (meta?.source) {
                        CookieSource.IMPORTED -> R.string.drop_cookies_source_imported
                        else -> R.string.drop_cookies_source_browser
                    }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = stringResource(sourceRes),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color =
                        if (statusIsWarning) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            colors.primarySoft
                        },
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (statusIsWarning) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onSignIn,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = stringResource(R.string.drop_cookies_relogin), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onReplaceFile,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = stringResource(R.string.drop_cookies_replace), maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun CookieGeneratorDialog(
    cookiesViewModel: CookiesViewModel,
    navigateToCookieGeneratorPage: () -> Unit = {},
    onDismissRequest: () -> Unit,
) {
    val state by cookiesViewModel.stateFlow.collectAsStateWithLifecycle()
    val url = state.editingCookieProfile.url
    val quickSites = remember {
        listOf(
            "youtube.com" to "https://www.youtube.com",
            "instagram.com" to "https://www.instagram.com",
            "tiktok.com" to "https://www.tiktok.com",
            "x.com" to "https://x.com",
        )
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        icon = { Icon(Icons.Outlined.Cookie, null) },
        title = { Text(stringResource(R.string.drop_cookies_method_browser)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("cookie_browser_url_input"),
                    value = url,
                    label = { Text("URL") },
                    onValueChange = { cookiesViewModel.updateUrl(it) },
                    trailingIcon = {
                        PasteFromClipBoardButton {
                            cookiesViewModel.updateUrl(matchUrlFromClipboard(it))
                        }
                    },
                    maxLines = 1,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickSites.forEach { (label, siteUrl) ->
                        FilterChip(
                            selected = url.equals(siteUrl, ignoreCase = true),
                            onClick = { cookiesViewModel.updateUrl(siteUrl) },
                            label = { Text(label) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.drop_cookies_browser_compat_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton(enabled = url.isNotBlank() && url != "https://") {
                cookiesViewModel.prepareProfileForBrowser(url) {
                    onDismissRequest()
                    navigateToCookieGeneratorPage()
                }
            }
        },
    )
}

@Composable
fun DeleteCookieDialog(cookiesViewModel: CookiesViewModel, onDismissRequest: () -> Unit = {}) {
    val state by cookiesViewModel.stateFlow.collectAsState()
    val domain =
        NetscapeCookieParser.normalizeHost(state.editingCookieProfile.url)
            ?: state.editingCookieProfile.url
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.remove)) },
        text = {
            Text(
                stringResource(R.string.drop_cookies_delete_confirm_desc, domain),
                style = LocalTextStyle.current.copy(lineBreak = LineBreak.Paragraph),
            )
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                cookiesViewModel.deleteCookieProfile()
                onDismissRequest()
            }
        },
        icon = { Icon(Icons.Outlined.Delete, null) },
    )
}

@Composable
fun ClearCookiesDialog(onDismissRequest: () -> Unit = {}, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.clear_all_cookies)) },
        text = {
            Text(
                stringResource(R.string.drop_cookies_clear_all_desc),
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                onConfirm()
                onDismissRequest()
            }
        },
        icon = { Icon(Icons.Outlined.DeleteForever, null) },
    )
}

@Composable
fun CookiesQuickSettingsDialog(
    onDismissRequest: () -> Unit = {},
    onConfirm: () -> Unit = {},
    cookieProfiles: List<CookieProfile> = emptyList(),
    onCookieProfileClicked: (CookieProfile) -> Unit = {},
    isCookiesEnabled: Boolean = false,
    onCookiesToggled: (Boolean) -> Unit = {},
    targetUrl: String = "",
    selectedProfileId: Int? = null,
    onProfileSelected: ((Int?) -> Unit)? = null,
    vaultMeta: Map<Int, CookieProfileMeta> = emptyMap(),
) {
    val targetHost = NetscapeCookieParser.normalizeHost(targetUrl)
    val allowedHosts =
        remember(targetUrl) {
            if (targetUrl.isNotBlank()) NetscapeCookieParser.allowedDomainsForTargetUrl(targetUrl)
            else emptySet()
        }

    DropDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            ConfirmButton(
                text = stringResource(id = androidx.appcompat.R.string.abc_action_mode_done)
            ) {
                onDismissRequest()
                onConfirm()
            }
        },
        icon = { Icon(imageVector = Icons.Outlined.Cookie, contentDescription = null) },
        title = {
            Text(text = stringResource(id = R.string.cookies), textAlign = TextAlign.Center)
        },
        text = {
            Column {
                val matchingProfiles =
                    remember(cookieProfiles, targetUrl, vaultMeta) {
                        if (targetHost == null) {
                            cookieProfiles
                        } else {
                            cookieProfiles.filter { p ->
                                val meta = vaultMeta[p.id]
                                val hosts =
                                    (meta?.domains.orEmpty() +
                                            listOfNotNull(NetscapeCookieParser.normalizeHost(p.url)))
                                        .distinct()
                                hosts.any { h ->
                                    allowedHosts.any { allowed ->
                                        NetscapeCookieParser.isSameOrSubdomain(h, allowed) ||
                                            NetscapeCookieParser.isSameOrSubdomain(allowed, h)
                                    }
                                }
                            }
                        }
                    }

                if (targetHost != null) {
                    val statusMsg =
                        when {
                            selectedProfileId != null -> {
                                val sel = cookieProfiles.firstOrNull { it.id == selectedProfileId }
                                val host = sel?.let { NetscapeCookieParser.normalizeHost(it.url) } ?: targetHost
                                stringResource(R.string.drop_cookies_scope_selected, host)
                            }
                            matchingProfiles.isNotEmpty() -> {
                                stringResource(R.string.drop_cookies_scope_auto, targetHost)
                            }
                            else -> stringResource(R.string.drop_cookies_scope_none, targetHost)
                        }
                    Text(
                        text = statusMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                } else {
                    Text(
                        text = stringResource(id = R.string.refresh_cookies_desc),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
                Spacer(modifier = Modifier.height(4.dp))
                LazyColumn {
                    items(items = cookieProfiles, key = { it.id }) { profile ->
                        val meta = vaultMeta[profile.id]
                        val profileHost =
                            NetscapeCookieParser.normalizeHost(profile.url) ?: profile.url
                        val matchesTarget =
                            targetHost == null || matchingProfiles.any { it.id == profile.id }
                        val isSelected = selectedProfileId == profile.id
                        val isExpiredOrInvalid = meta?.allExpired == true || meta?.keyResetRequired == true

                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        if (onProfileSelected != null && matchesTarget) {
                                            onProfileSelected(if (isSelected) null else profile.id)
                                        } else {
                                            onCookieProfileClicked(profile)
                                        }
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier =
                                    Modifier.padding(end = 12.dp)
                                        .size(14.dp)
                                        .background(
                                            color = profile.url.hashCode().generateLabelColor(),
                                            shape = CircleShape,
                                        )
                                        .clearAndSetSemantics {}
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profileHost,
                                    color =
                                        if (matchesTarget) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        },
                                )
                                if (isExpiredOrInvalid) {
                                    Text(
                                        text = stringResource(R.string.drop_cookies_profile_expired_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else if (!matchesTarget && targetHost != null) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
                DialogSwitchItem(
                    text = stringResource(id = R.string.use_cookies),
                    value = isCookiesEnabled,
                    onValueChange = onCookiesToggled,
                )
            }
        },
    )
}

@Preview
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CookiesQuickSettingsDialogPreview() {
    DropTheme {
        var isCookiesEnabled by remember { mutableStateOf(false) }
        CookiesQuickSettingsDialog(
            cookieProfiles =
                mutableListOf<CookieProfile>().apply {
                    repeat(4) {
                        add(
                            CookieProfile(id = it, url = "https://www.example$it.com", content = "")
                        )
                    }
                },
            isCookiesEnabled = isCookiesEnabled,
            onCookiesToggled = { isCookiesEnabled = it },
        )
    }
}
