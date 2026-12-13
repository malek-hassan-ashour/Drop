package com.junkfood.seal.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App
import com.junkfood.seal.Downloader
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.util.DEFAULT_INTERVAL
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.YT_DLP_AUTO_UPDATE
import com.junkfood.seal.util.YT_DLP_UPDATE_INTERVAL
import com.junkfood.seal.util.YT_DLP_UPDATE_TIME
import com.junkfood.seal.util.YT_DLP_VERSION
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@Composable
fun YtdlpUpdater(downloaderV2: DownloaderV2 = koinInject()) {

    val downloaderState by Downloader.downloaderState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (downloaderState !is Downloader.State.Idle) return@LaunchedEffect

        val hasActiveV2Tasks =
            downloaderV2.getTaskStateMap().values.any { state ->
                state.downloadState is Running ||
                    state.downloadState is FetchingInfo ||
                    state.downloadState is Idle ||
                    state.downloadState is ReadyWithInfo
            }
        if (hasActiveV2Tasks) return@LaunchedEffect

        if (!YT_DLP_AUTO_UPDATE.getBoolean() && YT_DLP_VERSION.getString().isNotEmpty())
            return@LaunchedEffect

        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            return@LaunchedEffect
        }

        val configuredInterval =
            YT_DLP_UPDATE_INTERVAL.getLong().let { if (it <= 0L) DEFAULT_INTERVAL else it }
        val lastUpdateTime = YT_DLP_UPDATE_TIME.getLong()
        val currentTime = System.currentTimeMillis()

        if (currentTime < lastUpdateTime + configuredInterval) {
            return@LaunchedEffect
        }

        try {
            App.ensureEngineInitialized()
            Downloader.updateState(state = Downloader.State.Updating)
            withContext(Dispatchers.IO) { UpdateUtil.updateYtDlp() }
        } catch (th: Throwable) {
            th.printStackTrace()
        } finally {
            if (Downloader.downloaderState.value is Downloader.State.Updating) {
                Downloader.updateState(state = Downloader.State.Idle)
            }
        }
    }
}

