package com.junkfood.seal.ui.page.drop

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.download.ScheduleCreateOutcome
import com.junkfood.seal.download.ScheduledDownload
import com.junkfood.seal.download.ScheduledDownloadManager
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.ClipboardHistoryManager
import com.junkfood.seal.util.FavoritesManager
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.SOUND_MODE_CUSTOM
import com.junkfood.seal.util.SOUND_MODE_DEFAULT
import com.junkfood.seal.util.SOUND_MODE_MUTED
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.normalizeInputUrls
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun FavoritesDialog(
    onDismiss: () -> Unit,
    onDownloadUrl: (String) -> Unit,
) {
    val colors = DropTheme.colors
    val clipboardManager = LocalClipboardManager.current
    val favorites by FavoritesManager.favoritesFlow.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.primarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarBorder,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.drop_favorites_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                    )
                    Text(
                        text = stringResource(R.string.drop_favorites_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
        },
        text = {
            if (favorites.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarBorder,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = stringResource(R.string.drop_favorites_empty),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                    )
                    Text(
                        text = stringResource(R.string.drop_favorites_empty_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(favorites, key = { it.url }) { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface2,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth().testTag("favorite_item_card"),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (item.title.isNotBlank()) {
                                    Text(
                                        text = item.title,
                                        style =
                                            MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = item.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onDownloadUrl(item.url)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors =
                                            ButtonDefaults.buttonColors(
                                                containerColor = colors.ctaContainer,
                                                contentColor = colors.onCta,
                                            ),
                                        border =
                                            if (colors.ctaBorder != Color.Transparent) {
                                                BorderStroke(1.dp, colors.ctaBorder)
                                            } else null,
                                        contentPadding =
                                            PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier =
                                            Modifier.height(36.dp)
                                                .testTag("favorite_download_btn"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Download,
                                            null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.drop_send_to_download),
                                            style =
                                                MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(item.url))
                                            ToastUtil.makeToast(R.string.drop_clipboard_copied)
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.ContentCopy,
                                            contentDescription = stringResource(R.string.copy_link),
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { FavoritesManager.removeFavorite(item.url) },
                                        modifier =
                                            Modifier.size(36.dp).testTag("favorite_delete_btn"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.delete),
                                            tint = colors.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close), color = colors.accentLimeDeep)
            }
        },
    )
}

@Composable
fun ClipboardHistoryDialog(
    onDismiss: () -> Unit,
    onSendToDownload: (String) -> Unit,
) {
    val colors = DropTheme.colors
    val clipboardManager = LocalClipboardManager.current
    val entries by ClipboardHistoryManager.historyFlow.collectAsStateWithLifecycle()
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.primarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.drop_clipboard_history_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text,
                )
            }
        },
        text = {
            if (entries.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = stringResource(R.string.drop_clipboard_history_empty),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                    )
                    Text(
                        text = stringResource(R.string.drop_clipboard_history_empty_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(entries, key = { it.url }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface2,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth().testTag("clipboard_history_item"),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = entry.url,
                                    style =
                                        MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                    color = colors.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatter.format(Date(entry.copiedAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onSendToDownload(entry.url)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors =
                                            ButtonDefaults.buttonColors(
                                                containerColor = colors.ctaContainer,
                                                contentColor = colors.onCta,
                                            ),
                                        border =
                                            if (colors.ctaBorder != Color.Transparent) {
                                                BorderStroke(1.dp, colors.ctaBorder)
                                            } else null,
                                        contentPadding =
                                            PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier =
                                            Modifier.height(36.dp)
                                                .testTag("clipboard_history_download_btn"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Download,
                                            null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.drop_send_to_download),
                                            style =
                                                MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(entry.url))
                                            ToastUtil.makeToast(R.string.drop_clipboard_copied)
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.ContentCopy,
                                            contentDescription = stringResource(R.string.copy_link),
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { ClipboardHistoryManager.removeEntry(entry.url) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.remove),
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (entries.isNotEmpty()) {
                TextButton(
                    onClick = {
                        ClipboardHistoryManager.clearHistory()
                        ToastUtil.makeToast(R.string.drop_clipboard_cleared)
                    },
                    modifier = Modifier.testTag("clipboard_clear_all_btn"),
                ) {
                    Text(stringResource(R.string.drop_clipboard_clear_all), color = colors.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close), color = colors.accentLimeDeep)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleDownloadDialog(
    initialUrl: String = "",
    initialTitle: String = "",
    initialExtractAudio: Boolean = false,
    editingItem: ScheduledDownload? = null,
    onDismiss: () -> Unit,
    onScheduled: () -> Unit = {},
) {
    val colors = DropTheme.colors
    val isEditing = editingItem != null
    var urlInput by remember(initialUrl, editingItem?.id) {
        mutableStateOf(editingItem?.url ?: initialUrl.trim())
    }
    var extractAudio by remember(initialExtractAudio, editingItem?.id) {
        mutableStateOf(editingItem?.extractAudio ?: initialExtractAudio)
    }
    var selectedTimeMillis by remember(editingItem?.id) {
        mutableLongStateOf(
            editingItem?.scheduledAtMillis?.takeIf { it > System.currentTimeMillis() + 60_000L }
                ?: (System.currentTimeMillis() + 15L * 60_000L)
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pickedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val dateTimeFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }

    fun nextTimeAtHour(hour24: Int, forceNextDay: Boolean = false): Long {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, hour24)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (forceNextDay || cal.timeInMillis <= now + 60_000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.primarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text =
                        stringResource(
                            if (isEditing) R.string.drop_schedule_edit
                            else R.string.drop_schedule_title
                        ),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { if (!isEditing) urlInput = it },
                    enabled = !isEditing,
                    singleLine = true,
                    label = { Text(stringResource(R.string.drop_schedule_url_label)) },
                    placeholder = { Text(stringResource(R.string.drop_url_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("schedule_url_input"),
                )

                // Video vs Audio toggle pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !extractAudio,
                        onClick = { extractAudio = false },
                        label = { Text(stringResource(R.string.drop_schedule_type_video)) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Videocam, null, modifier = Modifier.size(16.dp))
                        },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.primarySoft,
                                selectedLabelColor = colors.onPrimarySoft,
                            ),
                    )
                    FilterChip(
                        selected = extractAudio,
                        onClick = { extractAudio = true },
                        label = { Text(stringResource(R.string.drop_schedule_type_audio)) },
                        leadingIcon = {
                            Icon(Icons.Outlined.MusicNote, null, modifier = Modifier.size(16.dp))
                        },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.primarySoft,
                                selectedLabelColor = colors.onPrimarySoft,
                            ),
                    )
                }

                Text(
                    text = stringResource(R.string.drop_schedule_when),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SuggestionPresetChip(
                        text = stringResource(R.string.drop_schedule_in_15m),
                        onClick = { selectedTimeMillis = System.currentTimeMillis() + 15L * 60_000L },
                    )
                    SuggestionPresetChip(
                        text = stringResource(R.string.drop_schedule_in_1h),
                        onClick = { selectedTimeMillis = System.currentTimeMillis() + 60L * 60_000L },
                    )
                    SuggestionPresetChip(
                        text = stringResource(R.string.drop_schedule_tonight),
                        onClick = { selectedTimeMillis = nextTimeAtHour(22) },
                    )
                    SuggestionPresetChip(
                        text = stringResource(R.string.drop_schedule_tomorrow),
                        onClick = { selectedTimeMillis = nextTimeAtHour(8, forceNextDay = true) },
                    )
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth().testTag("schedule_custom_picker_btn"),
                ) {
                    Icon(Icons.Outlined.Schedule, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.drop_schedule_custom_time))
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.primarySoft,
                    border = BorderStroke(1.dp, colors.limeStroke.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Schedule,
                            null,
                            tint = colors.accentLimeDeep,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = dateTimeFormatter.format(Date(selectedTimeMillis)),
                            style =
                                MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                            color = colors.onPrimarySoft,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.drop_schedule_background_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = colors.textSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetEditing = editingItem
                    if (targetEditing != null) {
                        val updated =
                            ScheduledDownloadManager.reschedule(
                                id = targetEditing.id,
                                newScheduledAtMillis = selectedTimeMillis,
                                extractAudio = extractAudio,
                            )
                        if (updated) {
                            ToastUtil.makeToast(R.string.drop_schedule_updated)
                            onScheduled()
                            onDismiss()
                        }
                    } else {
                        val normalized =
                            normalizeInputUrls(urlInput).firstOrNull() ?: urlInput.trim()
                        when (
                            ScheduledDownloadManager.scheduleWithOutcome(
                                url = normalized,
                                scheduledAtMillis = selectedTimeMillis,
                                title = if (normalized == initialUrl.trim()) initialTitle else "",
                                extractAudio = extractAudio,
                            )
                        ) {
                            is ScheduleCreateOutcome.Created -> {
                                ToastUtil.makeToast(R.string.drop_schedule_saved)
                                onScheduled()
                                onDismiss()
                            }
                            is ScheduleCreateOutcome.Duplicate -> {
                                ToastUtil.makeToast(R.string.drop_schedule_duplicate)
                            }
                            ScheduleCreateOutcome.InvalidUrl -> {
                                ToastUtil.makeToast(R.string.drop_schedule_invalid_url)
                            }
                        }
                    }
                },
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colors.ctaContainer,
                        contentColor = colors.onCta,
                    ),
                border =
                    if (colors.ctaBorder != Color.Transparent) {
                        BorderStroke(1.25.dp, colors.ctaBorder)
                    } else null,
                modifier = Modifier.testTag("schedule_save_btn"),
            ) {
                Text(
                    text = stringResource(R.string.drop_schedule_save),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedTimeMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickedDateMillis =
                            datePickerState.selectedDateMillis ?: System.currentTimeMillis()
                        showDatePicker = false
                        showTimePicker = true
                    }
                ) {
                    Text(stringResource(R.string.drop_next))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val calNow = remember(selectedTimeMillis) {
            Calendar.getInstance().apply { timeInMillis = selectedTimeMillis }
        }
        val timeState =
            rememberTimePickerState(
                initialHour = calNow.get(Calendar.HOUR_OF_DAY),
                initialMinute = calNow.get(Calendar.MINUTE),
            )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.drop_schedule_pick_time)) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val utcDate = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = pickedDateMillis
                        }
                        val combined =
                            Calendar.getInstance().apply {
                                set(Calendar.YEAR, utcDate.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcDate.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcDate.get(Calendar.DAY_OF_MONTH))
                                set(Calendar.HOUR_OF_DAY, timeState.hour)
                                set(Calendar.MINUTE, timeState.minute)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                        selectedTimeMillis =
                            maxOf(combined.timeInMillis, System.currentTimeMillis() + 60_000L)
                        showTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SuggestionPresetChip(text: String, onClick: () -> Unit) {
    val colors = DropTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surface2,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = colors.text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun NotificationSoundDialog(
    onDismiss: () -> Unit,
    onPreferenceChanged: () -> Unit = {},
) {
    val colors = DropTheme.colors
    val context = LocalContext.current
    var soundMode by remember { mutableIntStateOf(NotificationUtil.getCompletionSoundMode()) }
    var customUri by remember { mutableStateOf(NotificationUtil.getCompletionSoundUriString()) }
    var customName by remember { mutableStateOf(NotificationUtil.getCompletionSoundName()) }

    val ringtonePickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val pickedUri: Uri? =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        result.data?.getParcelableExtra(
                            RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                            Uri::class.java,
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
                    }
                if (pickedUri != null) {
                    val uriStr = pickedUri.toString()
                    val title =
                        runCatching {
                            RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)
                        }.getOrNull().orEmpty().ifBlank { context.getString(R.string.drop_notif_sound_custom) }
                    soundMode = SOUND_MODE_CUSTOM
                    customUri = uriStr
                    customName = title
                    NotificationUtil.updateCompletionSoundPreference(
                        mode = SOUND_MODE_CUSTOM,
                        customUri = uriStr,
                        customName = title,
                    )
                    onPreferenceChanged()
                }
            }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.primarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector =
                            if (soundMode == SOUND_MODE_MUTED) Icons.Outlined.NotificationsOff
                            else Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.drop_notif_sound_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.drop_notif_sound_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                HorizontalDivider(color = colors.border)

                SoundOptionRow(
                    title = stringResource(R.string.drop_notif_sound_default),
                    selected = soundMode == SOUND_MODE_DEFAULT,
                    onClick = {
                        soundMode = SOUND_MODE_DEFAULT
                        NotificationUtil.updateCompletionSoundPreference(SOUND_MODE_DEFAULT)
                        onPreferenceChanged()
                    },
                    modifier = Modifier.testTag("notif_sound_default_option"),
                )
                SoundOptionRow(
                    title = stringResource(R.string.drop_notif_sound_muted),
                    selected = soundMode == SOUND_MODE_MUTED,
                    onClick = {
                        soundMode = SOUND_MODE_MUTED
                        NotificationUtil.updateCompletionSoundPreference(SOUND_MODE_MUTED)
                        onPreferenceChanged()
                    },
                    modifier = Modifier.testTag("notif_sound_muted_option"),
                )
                SoundOptionRow(
                    title =
                        if (soundMode == SOUND_MODE_CUSTOM && customName.isNotBlank()) {
                            stringResource(R.string.drop_notif_sound_custom_active, customName)
                        } else {
                            stringResource(R.string.drop_notif_sound_custom)
                        },
                    selected = soundMode == SOUND_MODE_CUSTOM,
                    onClick = {
                        val existing =
                            customUri
                                .takeIf { it.isNotBlank() }
                                ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                                ?: Settings.System.DEFAULT_NOTIFICATION_URI
                        val pickerIntent =
                            Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(
                                    RingtoneManager.EXTRA_RINGTONE_TYPE,
                                    RingtoneManager.TYPE_NOTIFICATION,
                                )
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                putExtra(
                                    RingtoneManager.EXTRA_RINGTONE_TITLE,
                                    context.getString(R.string.drop_notif_sound_title),
                                )
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
                            }
                        runCatching { ringtonePickerLauncher.launch(pickerIntent) }
                            .onFailure {
                                ToastUtil.makeToast(R.string.drop_notif_sound_picker_unavailable)
                            }
                    },
                    modifier = Modifier.testTag("notif_sound_custom_option"),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close), color = colors.accentLimeDeep)
            }
        },
    )
}

@Composable
private fun SoundOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.primarySoft else colors.surface2,
        border = BorderStroke(1.dp, if (selected) colors.limeStroke else colors.border),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioButton(selected = selected, onClick = null)
            Text(
                text = title,
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                color = if (selected) colors.onPrimarySoft else colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun rememberCompletionSoundSummary(refreshKey: Int = 0): String {
    val mode = remember(refreshKey) { NotificationUtil.getCompletionSoundMode() }
    val customName = remember(refreshKey) { NotificationUtil.getCompletionSoundName() }
    return when (mode) {
        SOUND_MODE_MUTED -> stringResource(R.string.drop_notif_sound_muted)
        SOUND_MODE_CUSTOM ->
            if (customName.isNotBlank()) {
                stringResource(R.string.drop_notif_sound_custom_active, customName)
            } else {
                stringResource(R.string.drop_notif_sound_custom)
            }
        else -> stringResource(R.string.drop_notif_sound_default)
    }
}
