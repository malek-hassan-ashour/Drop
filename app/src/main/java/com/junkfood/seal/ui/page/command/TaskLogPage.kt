package com.junkfood.seal.ui.page.command

import android.util.Log
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ElevatedAssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.Downloader
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.formatTechnicalErrorDetails
import com.junkfood.seal.ui.component.ButtonChip
import com.junkfood.seal.util.ToastUtil
import androidx.compose.ui.text.AnnotatedString
import org.koin.compose.koinInject

private const val TAG = "TaskLogPage"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskLogPage(
    onNavigateBack: () -> Unit,
    taskHashCode: Int,
    downloader: DownloaderV2 = koinInject(),
) {
    Log.d(TAG, "TaskLogPage: $taskHashCode")
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val customTask = Downloader.mutableTaskList.values.find { it.hashCode() == taskHashCode }
    val v2Entry =
        downloader.getTaskStateMap().entries.find { it.key.hashCode() == taskHashCode }
    val v2LogText by downloader.getTaskLog(taskHashCode).collectAsStateWithLifecycle()
    val clipboardManager = LocalClipboardManager.current
    var expandLog by remember { mutableStateOf(false) }

    if (customTask == null && v2Entry == null && v2LogText.isBlank()) {
        onNavigateBack()
        return
    }

    val v2Task = v2Entry?.key
    val v2State = v2Entry?.value
    val v2DownloadState = v2State?.downloadState
    val v2ErrorReport =
        (v2DownloadState as? Task.DownloadState.Error)?.let { errState ->
            com.junkfood.seal.download.classifyDownloadError(errState).technicalDetails
        }
    val logContent =
        when {
            customTask != null -> com.junkfood.seal.util.SecretRedactor.redact(customTask.output)
            v2LogText.isNotBlank() && !v2ErrorReport.isNullOrBlank() && !v2LogText.contains(v2ErrorReport.take(80)) ->
                com.junkfood.seal.util.SecretRedactor.redact("$v2LogText\n\n$v2ErrorReport")
            v2LogText.isNotBlank() -> com.junkfood.seal.util.SecretRedactor.redact(v2LogText)
            !v2ErrorReport.isNullOrBlank() -> com.junkfood.seal.util.SecretRedactor.redact(v2ErrorReport)
            v2Task != null -> "URL: ${com.junkfood.seal.util.SecretRedactor.redact(v2Task.url)}"
            else -> ""
        }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.logs),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack() }) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.close))
                    }
                },
                actions = {},
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.Center,
            ) {
                Divider(modifier = Modifier.fillMaxWidth())
                Row(
                    Modifier.fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    if (customTask != null) {
                        customTask.run {
                            ButtonChip(
                                icon = Icons.Outlined.ContentCopy,
                                label = stringResource(id = R.string.copy_log),
                            ) {
                                onCopyLog(clipboardManager)
                            }
                            if (state is Downloader.CustomCommandTask.State.Error)
                                ButtonChip(
                                    icon = Icons.Outlined.ErrorOutline,
                                    label = stringResource(id = R.string.copy_error_report),
                                    iconColor = MaterialTheme.colorScheme.error,
                                ) {
                                    onCopyError(clipboardManager)
                                }
                            if (state is Downloader.CustomCommandTask.State.Running)
                                ButtonChip(
                                    icon = Icons.Outlined.Cancel,
                                    label = stringResource(id = R.string.cancel),
                                    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ) {
                                    onCancel()
                                }
                            if (
                                state is Downloader.CustomCommandTask.State.Canceled ||
                                    state is Downloader.CustomCommandTask.State.Error
                            )
                                ButtonChip(
                                    icon = Icons.Outlined.RestartAlt,
                                    label = stringResource(id = R.string.restart),
                                ) {
                                    onRestart()
                                }
                        }
                    } else if (v2Task != null) {
                        ButtonChip(
                            icon = Icons.Outlined.ContentCopy,
                            label = stringResource(id = R.string.copy_log),
                        ) {
                            clipboardManager.setText(AnnotatedString(logContent))
                        }
                        if (v2DownloadState is Task.DownloadState.Error && !v2ErrorReport.isNullOrBlank()) {
                            ButtonChip(
                                icon = Icons.Outlined.ErrorOutline,
                                label = stringResource(id = R.string.copy_error_report),
                                iconColor = MaterialTheme.colorScheme.error,
                            ) {
                                clipboardManager.setText(AnnotatedString(v2ErrorReport))
                                ToastUtil.makeToast(R.string.error_copied)
                            }
                        }
                        if (v2DownloadState is Task.DownloadState.Cancelable) {
                            ButtonChip(
                                icon = Icons.Outlined.Cancel,
                                label = stringResource(id = R.string.cancel),
                                iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ) {
                                downloader.cancel(v2Task)
                            }
                        }
                        if (v2DownloadState is Task.DownloadState.Restartable) {
                            ButtonChip(
                                icon = Icons.Outlined.RestartAlt,
                                label = stringResource(id = R.string.restart),
                            ) {
                                downloader.restart(v2Task)
                            }
                        }
                    }
                    if (!expandLog) {
                        ElevatedAssistChip(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            onClick = { expandLog = true },
                            label = { Text(stringResource(id = R.string.expand)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.UnfoldMore,
                                    null,
                                    modifier =
                                        Modifier.size(AssistChipDefaults.IconSize).rotate(90f),
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { paddings ->
        val scrollState = rememberScrollState()
        LaunchedEffect(key1 = scrollState.maxValue) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }

        Column(modifier = Modifier.padding(paddings).fillMaxSize().verticalScroll(scrollState)) {
            SelectionContainer() {
                Text(
                    modifier =
                        Modifier.run {
                                if (expandLog) horizontalScroll(rememberScrollState()) else this
                            }
                            .padding(top = 12.dp)
                            .padding(horizontal = 20.dp),
                    text = logContent,
                    style =
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
    }
}
