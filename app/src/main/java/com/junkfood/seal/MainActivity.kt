/*
 * Copyright © 2026 Malek Hassan Ashour.
 * Part of the DROP Downloader project.
 * Licensed under GNU GPL-3.0.
 */

package com.junkfood.seal

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.player.PlaybackActivityTracker
import com.junkfood.seal.ui.common.LocalDropThemeStyle
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.SettingsProvider
import com.junkfood.seal.ui.page.AppEntry
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.ClipboardHistoryManager
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.matchUrlFromSharedText
import com.junkfood.seal.util.setLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.compose.KoinContext

class MainActivity : AppCompatActivity() {
    private val dialogViewModel: DownloadDialogViewModel by viewModel()
    private val pendingShortcutRoute = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT < 33) {
            runBlocking { setLanguage(PreferenceUtil.getLocaleFromPreference()) }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )

        context = this.baseContext
        handleIncomingIntent(intent)
        setContent {
            KoinContext {
                val windowSizeClass = calculateWindowSizeClass(this)
                val shortcutRoute = pendingShortcutRoute.collectAsStateWithLifecycle().value
                SettingsProvider(windowWidthSizeClass = windowSizeClass.widthSizeClass) {
                    DropTheme(
                        darkTheme = false,
                        isHighContrastModeEnabled = false,
                        themeStyle = LocalDropThemeStyle.current,
                    ) {
                        AppEntry(
                            dialogViewModel = dialogViewModel,
                            pendingShortcutRoute = shortcutRoute,
                            onShortcutRouteConsumed = { pendingShortcutRoute.value = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PlaybackActivityTracker.setInPipMode(isInPictureInPictureMode)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            runCatching {
                val clipText =
                    App.clipboard.primaryClip
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)
                        ?.coerceToText(this)
                        ?.toString()
                ClipboardHistoryManager.recordFromRawText(clipText)
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        resolveShortcutRoute(intent)?.let { route ->
            pendingShortcutRoute.value = route
        }
        intent?.getSharedURL()?.let { url ->
            ClipboardHistoryManager.recordUrl(url)
            dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(listOf(url)))
        }
    }

    private fun Intent.getSharedURL(): String? {
        val intent = this

        return when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.dataString
            }

            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedContent ->
                    intent.removeExtra(Intent.EXTRA_TEXT)
                    matchUrlFromSharedText(sharedContent).also { matchedUrl ->
                        if (sharedUrlCached != matchedUrl) {
                            sharedUrlCached = matchedUrl
                        }
                    }
                }
            }

            else -> {
                null
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private var sharedUrlCached = ""
        const val ACTION_OPEN_DOWNLOADS = "com.malek.dropdownloader.ACTION_OPEN_DOWNLOADS"
        const val ACTION_OPEN_LIBRARY = "com.malek.dropdownloader.ACTION_OPEN_LIBRARY"
        const val ACTION_OPEN_AUDIO_PLAYER = "com.malek.dropdownloader.ACTION_OPEN_AUDIO_PLAYER"

        fun resolveShortcutRoute(intent: Intent?): String? =
            resolveShortcutRoute(intent?.action)

        fun resolveShortcutRoute(action: String?): String? =
            when (action) {
                ACTION_OPEN_DOWNLOADS -> Route.DOWNLOAD_QUEUE
                ACTION_OPEN_LIBRARY -> Route.DOWNLOADS
                ACTION_OPEN_AUDIO_PLAYER -> Route.audioPlayerRoute()
                else -> null
            }
    }
}
