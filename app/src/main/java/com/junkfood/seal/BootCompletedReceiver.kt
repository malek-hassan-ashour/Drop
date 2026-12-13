package com.junkfood.seal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.junkfood.seal.download.ScheduledDownloadManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val action = intent?.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
                action != ACTION_QUICKBOOT_POWERON &&
                action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val pendingResult = goAsync()
        App.applicationScope.launch(Dispatchers.IO) {
            try {
                ScheduledDownloadManager.restoreAfterBoot()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}
