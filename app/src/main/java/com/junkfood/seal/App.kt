/*
 * Copyright © 2026 Malek Hassan Ashour.
 * Part of the DROP Downloader project.
 * Licensed under GNU GPL-3.0.
 */

package com.junkfood.seal

import android.annotation.SuppressLint
import android.app.Application
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.content.getSystemService
import com.google.android.material.color.DynamicColors
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.DownloaderV2Impl
import com.junkfood.seal.download.ScheduledDownloadManager
import com.junkfood.seal.player.AudioPlayerController
import com.junkfood.seal.ui.page.download.HomePageViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.settings.directory.Directory
import com.junkfood.seal.ui.page.settings.network.CookiesViewModel
import com.junkfood.seal.ui.page.videolist.VideoListViewModel
import com.junkfood.seal.util.AUDIO_DIRECTORY
import com.junkfood.seal.util.COMMAND_DIRECTORY
import com.junkfood.seal.util.CookieVault
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.FileUtil.createEmptyFile
import com.junkfood.seal.util.FileUtil.getCookiesFile
import com.junkfood.seal.util.FileUtil.getExternalDownloadDirectory
import com.junkfood.seal.util.FileUtil.getExternalPrivateDownloadDirectory
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.SDCARD_URI
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.VIDEO_DIRECTORY
import com.junkfood.seal.util.YT_DLP_VERSION
import com.tencent.mmkv.MMKV
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        context = applicationContext
        packageInfo =
            packageManager.run {
                if (Build.VERSION.SDK_INT >= 33)
                    getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
                else getPackageInfo(packageName, 0)
            }
        applicationScope = CoroutineScope(SupervisorJob())
        clipboard = getSystemService()!!
        connectivityManager = getSystemService()!!
        Thread.setDefaultUncaughtExceptionHandler { _, e -> startCrashReportActivity(e) }

        MMKV.initialize(this)
        PreferenceUtil.ensureDailyEngineUpdateDefault()

        startKoin {
            androidLogger()
            androidContext(this@App)
            modules(
                module {
                    single<DownloaderV2> { DownloaderV2Impl(androidContext()) }
                    single { AudioPlayerController(androidContext()) }
                    viewModel { DownloadDialogViewModel(downloader = get()) }
                    viewModel { HomePageViewModel() }
                    viewModel { CookiesViewModel() }
                    viewModel { VideoListViewModel() }
                }
            )
        }

        DynamicColors.applyToActivitiesIfAvailable(this)

        applicationScope.launch(Dispatchers.IO) {
            runCatching {
                ensureEngineInitializedBlocking()
                runCatching {
                    val legacyCookiesFile = getCookiesFile()
                    if (legacyCookiesFile.exists()) {
                        legacyCookiesFile.delete()
                    }
                    CookieVault.purgeStaleTempFiles()
                    CookieVault.migrateLegacyProfiles()
                }
                runCatching { UpdateUtil.deleteOutdatedApk() }
            }.onFailure { th ->
                android.util.Log.e("App", "Deferred engine pre-warm failed; will retry on demand", th)
            }
        }

        videoDownloadDir = VIDEO_DIRECTORY.getString(getExternalDownloadDirectory().absolutePath)

        audioDownloadDir = AUDIO_DIRECTORY.getString(File(videoDownloadDir, "Audio").absolutePath)
        runCatching {
            File(videoDownloadDir).mkdirs()
            File(audioDownloadDir).mkdirs()
        }
        if (!PreferenceUtil.containsKey(COMMAND_DIRECTORY)) {
            COMMAND_DIRECTORY.updateString(videoDownloadDir)
        }
        if (Build.VERSION.SDK_INT >= 26) NotificationUtil.createNotificationChannel()
        ScheduledDownloadManager.start(applicationScope)
        UpdateUtil.scheduleDailyEngineUpdateWork(this)
    }

    private fun startCrashReportActivity(th: Throwable) {
        th.printStackTrace()
        startActivity(
            Intent(this, CrashReportActivity::class.java)
                .setAction("$packageName.error_report")
                .apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    putExtra("error_report", getVersionReport() + "\n" + th.stackTraceToString())
                }
        )
    }

    companion object {
        lateinit var clipboard: ClipboardManager
        lateinit var videoDownloadDir: String
        lateinit var audioDownloadDir: String
        lateinit var applicationScope: CoroutineScope
        lateinit var connectivityManager: ConnectivityManager
        lateinit var packageInfo: PackageInfo

        @Volatile var isEngineInitialized = false
            private set

        @Volatile private var ytDlpInitialized = false
        @Volatile private var ffmpegInitialized = false
        @Volatile private var aria2cInitialized = false
        private val engineInitLock = Any()

        fun ensureEngineInitializedBlocking() {
            if (isEngineInitialized) return
            synchronized(engineInitLock) {
                if (isEngineInitialized) return
                val appCtx = context.applicationContext
                if (!ytDlpInitialized) {
                    YoutubeDL.init(appCtx)
                    ytDlpInitialized = true
                }
                if (!ffmpegInitialized) {
                    FFmpeg.init(appCtx)
                    ffmpegInitialized = true
                }
                if (!aria2cInitialized) {
                    runCatching {
                            Aria2c.init(appCtx)
                            aria2cInitialized = true
                        }
                        .onFailure { it.printStackTrace() }
                }
                if (YT_DLP_VERSION.getString().isBlank()) {
                    runCatching { YoutubeDL.getInstance().version(appCtx) }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { bundledVer -> PreferenceUtil.encodeString(YT_DLP_VERSION, bundledVer) }
                }
                isEngineInitialized = ytDlpInitialized && ffmpegInitialized
            }
        }

        suspend fun ensureEngineInitialized() {
            if (isEngineInitialized) return
            withContext(Dispatchers.IO) { ensureEngineInitializedBlocking() }
        }

        @Volatile var isServiceRunning = false
        @Volatile private var isServiceBindingRequested = false
        private val serviceLock = Any()

        private val connection =
            object : ServiceConnection {
                override fun onServiceConnected(className: ComponentName, service: IBinder) {
                    synchronized(serviceLock) { isServiceRunning = true }
                }

                override fun onServiceDisconnected(arg0: ComponentName) {
                    synchronized(serviceLock) {
                        isServiceRunning = false
                        isServiceBindingRequested = false
                    }
                }

                override fun onBindingDied(name: ComponentName?) {
                    synchronized(serviceLock) {
                        isServiceRunning = false
                        isServiceBindingRequested = false
                    }
                }
            }

        fun onServiceDestroyed() {
            synchronized(serviceLock) {
                isServiceRunning = false
                isServiceBindingRequested = false
            }
        }

        fun startService() {
            synchronized(serviceLock) {
                if (isServiceRunning || isServiceBindingRequested) return
                isServiceBindingRequested = true
            }
            val appCtx = context.applicationContext
            runCatching {
                Intent(appCtx, DownloadService::class.java).apply {
                    action = DownloadService.ACTION_START_SERVICE
                }.also { intent ->
                    runCatching {
                        androidx.core.content.ContextCompat.startForegroundService(appCtx, intent)
                    }.onFailure { fgsErr ->
                        android.util.Log.w(
                            "App",
                            "startForegroundService not permitted in current state; falling back to bindService",
                            fgsErr,
                        )
                    }
                    val bound =
                        appCtx.bindService(
                            intent,
                            connection,
                            Context.BIND_AUTO_CREATE,
                        )
                    if (!bound) {
                        synchronized(serviceLock) { isServiceBindingRequested = false }
                    }
                }
            }.onFailure {
                synchronized(serviceLock) { isServiceBindingRequested = false }
                it.printStackTrace()
            }
        }

        fun stopService() {
            val shouldUnbind =
                synchronized(serviceLock) {
                    if (!isServiceRunning && !isServiceBindingRequested) return
                    isServiceRunning = false
                    isServiceBindingRequested = false
                    true
                }
            if (shouldUnbind) {
                val appCtx = context.applicationContext
                runCatching { appCtx.unbindService(connection) }
                    .onFailure { it.printStackTrace() }
                runCatching {
                    appCtx.stopService(Intent(appCtx, DownloadService::class.java))
                }
            }
        }

        val privateDownloadDir: String
            get() =
                getExternalPrivateDownloadDirectory().run {
                    createEmptyFile(".nomedia")
                    absolutePath
                }

        fun updateDownloadDir(uri: Uri, directoryType: Directory) {
            when (directoryType) {
                Directory.AUDIO -> {
                    val path = FileUtil.getRealPath(uri)
                    audioDownloadDir = path
                    PreferenceUtil.encodeString(AUDIO_DIRECTORY, path)
                }

                Directory.VIDEO -> {
                    val path = FileUtil.getRealPath(uri)
                    videoDownloadDir = path
                    PreferenceUtil.encodeString(VIDEO_DIRECTORY, path)
                }

                Directory.CUSTOM_COMMAND -> {
                    val path = FileUtil.getRealPath(uri)
                }

                Directory.SDCARD -> {
                    context.contentResolver?.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                    PreferenceUtil.encodeString(SDCARD_URI, uri.toString())
                }
            }
        }

        fun getVersionReport(): String {
            val versionName = packageInfo.versionName
            val page = packageInfo
            val versionCode =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    packageInfo.longVersionCode
                } else {
                    packageInfo.versionCode.toLong()
                }
            val release =
                if (Build.VERSION.SDK_INT >= 30) {
                    Build.VERSION.RELEASE_OR_CODENAME
                } else {
                    Build.VERSION.RELEASE
                }
            return StringBuilder()
                .append("App version: $versionName ($versionCode)\n")
                .append("Device information: Android $release (API ${Build.VERSION.SDK_INT})\n")
                .append("Supported ABIs: ${Build.SUPPORTED_ABIS.contentToString()}\n")
                .append("Engine version: ${YT_DLP_VERSION.getString()}\n")
                .toString()
        }

        fun isFDroidBuild(): Boolean = false

        fun isDebugBuild(): Boolean = BuildConfig.DEBUG

        @SuppressLint("StaticFieldLeak") lateinit var context: Context
    }
}
