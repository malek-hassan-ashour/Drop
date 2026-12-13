package com.junkfood.seal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.junkfood.seal.download.ScheduledDownloadManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScheduledDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != ACTION_RUN_SCHEDULED_DOWNLOAD) return
        val scheduledId = intent.getStringExtra(EXTRA_SCHEDULED_ID)
        val pendingResult = goAsync()
        App.applicationScope.launch(Dispatchers.IO) {
            try {
                runCatching {
                    if (!scheduledId.isNullOrBlank()) {
                        ScheduledDownloadManager.coordinator.handleDueItem(scheduledId)
                    } else {
                        ScheduledDownloadManager.processDueNow()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_RUN_SCHEDULED_DOWNLOAD =
            "com.malek.dropdownloader.ACTION_RUN_SCHEDULED_DOWNLOAD"
        const val EXTRA_SCHEDULED_ID = "extra_scheduled_id"
    }
}
