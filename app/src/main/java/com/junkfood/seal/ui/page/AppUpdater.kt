package com.junkfood.seal.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.util.DropLinks
import com.junkfood.seal.util.ManualCheckOutcome
import com.junkfood.seal.util.SafeIntentUtil
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.UpdateManager
import kotlinx.coroutines.launch

@Composable
fun AppUpdater() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val promptState by UpdateManager.promptState.collectAsStateWithLifecycle()
    val manualState by UpdateManager.manualState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        UpdateManager.checkOnAppLaunch(context)
    }

    if (promptState.isVisible) {
        DropUpdateAvailableDialog(
            installedVersion = promptState.installedVersion,
            latestVersion = promptState.latestVersion,
            releaseNotes = promptState.releaseNotes,
            onUpdateNow = {
                UpdateManager.onUpdateNowClicked()
                SafeIntentUtil.openExternalUrl(context, DropLinks.OFFICIAL_WEBSITE_URL)
            },
            onLater = {
                UpdateManager.onLaterClicked()
            },
        )
    }

    manualState.errorReason?.let { reason ->
        DropUpdateErrorDialog(
            errorReason = reason,
            onRetry = {
                UpdateManager.dismissManualError()
                scope.launch {
                    if (UpdateManager.checkManually(context) == ManualCheckOutcome.UP_TO_DATE) {
                        ToastUtil.makeToast(context.getString(R.string.app_up_to_date))
                    }
                }
            },
            onDismiss = { UpdateManager.dismissManualError() },
        )
    }
}
