package com.junkfood.seal.ui.page

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.player.AudioPlayerController
import com.junkfood.seal.player.MediaKind
import com.junkfood.seal.player.PlaybackRepository
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.animatedComposable
import com.junkfood.seal.ui.common.animatedComposableVariant
import com.junkfood.seal.ui.common.arg
import com.junkfood.seal.ui.common.id
import com.junkfood.seal.ui.common.slideInVerticallyComposable
import com.junkfood.seal.ui.common.tabComposable
import com.junkfood.seal.ui.page.command.TaskListPage
import com.junkfood.seal.ui.page.command.TaskLogPage
import com.junkfood.seal.ui.page.downloadv2.configure.Config
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.FormatPage
import com.junkfood.seal.ui.page.downloadv2.configure.PlaylistSelectionPage
import com.junkfood.seal.ui.page.drop.DropDownloadingDetailPage
import com.junkfood.seal.ui.page.drop.DropDownloadsPage
import com.junkfood.seal.ui.page.drop.DropHomePage
import com.junkfood.seal.ui.page.drop.DropLibraryPage
import com.junkfood.seal.ui.page.drop.DropMorePage
import com.junkfood.seal.ui.page.drop.DropNavigationScaffold
import com.junkfood.seal.ui.page.drop.DropOnboardingPage
import com.junkfood.seal.ui.page.drop.DropTab
import com.junkfood.seal.ui.page.drop.EngineInfoPage
import com.junkfood.seal.ui.page.player.AudioPlayerPage
import com.junkfood.seal.ui.page.player.TaskInspectionPlayerPage
import com.junkfood.seal.ui.page.settings.about.AboutPage
import com.junkfood.seal.ui.page.settings.about.CreditsPage
import com.junkfood.seal.ui.page.settings.about.UpdatePage
import com.junkfood.seal.ui.page.settings.appearance.AppearancePreferences
import com.junkfood.seal.ui.page.settings.appearance.DarkThemePreferences
import com.junkfood.seal.ui.page.settings.appearance.LanguagePage
import com.junkfood.seal.ui.page.settings.command.TemplateEditPage
import com.junkfood.seal.ui.page.settings.command.TemplateListPage
import com.junkfood.seal.ui.page.settings.directory.DownloadDirectoryPreferences
import com.junkfood.seal.ui.page.settings.format.DownloadFormatPreferences
import com.junkfood.seal.ui.page.settings.format.SubtitlePreference
import com.junkfood.seal.ui.page.settings.general.GeneralDownloadPreferences
import com.junkfood.seal.ui.page.settings.interaction.InteractionPreferencePage
import com.junkfood.seal.ui.page.settings.network.CookieProfilePage
import com.junkfood.seal.ui.page.settings.network.CookiesViewModel
import com.junkfood.seal.ui.page.settings.network.NetworkPreferences
import com.junkfood.seal.ui.page.settings.network.WebViewPage
import com.junkfood.seal.ui.page.settings.troubleshooting.TroubleShootingPage
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.ToastUtil
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private val TopDestinations =
    setOf(Route.HOME, Route.DOWNLOAD_QUEUE, Route.DOWNLOADS, Route.SETTINGS_PAGE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppEntry(
    dialogViewModel: DownloadDialogViewModel,
    audioController: AudioPlayerController = koinInject(),
    downloader: DownloaderV2 = koinInject(),
    pendingShortcutRoute: String? = null,
    onShortcutRouteConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val cookiesViewModel: CookiesViewModel = koinViewModel()
    val audioState by audioController.state.collectAsStateWithLifecycle()
    val activeDownloadCount =
        downloader.getTaskStateMap().values.count { st ->
            st.downloadState is Running ||
                st.downloadState is FetchingInfo ||
                st.downloadState is Idle ||
                st.downloadState is ReadyWithInfo
        }

    val onNavigateBack: () -> Unit = {
        with(navController) {
            if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                popBackStack()
            }
        }
    }

    fun navigateTopTab(route: String) {
        if (navController.currentDestination?.route != route) {
            navController.navigate(route) {
                launchSingleTop = true
                restoreState = true
                popUpTo(Route.HOME) { saveState = true }
            }
        }
    }

    LaunchedEffect(pendingShortcutRoute) {
        val target = pendingShortcutRoute ?: return@LaunchedEffect
        navController.navigate(target) {
            launchSingleTop = true
            restoreState = true
            popUpTo(Route.HOME) {
                inclusive = false
                saveState = true
            }
        }
        onShortcutRouteConsumed()
    }

    fun openMedia(path: String, title: String) {
        if (!PlaybackRepository.isFileAvailable(path)) {
            ToastUtil.makeToast(R.string.drop_missing_file)
            return
        }
        when (PlaybackRepository.classifyFileExtension(path)) {
            MediaKind.VIDEO -> navController.navigate(Route.videoPlayerRoute(path, title))
            MediaKind.AUDIO -> navController.navigate(Route.audioPlayerRoute(path, title))
            else -> FileUtil.openFile(path) { ToastUtil.makeToast(R.string.file_unavailable) }
        }
    }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val showBottomNav = currentRoute in TopDestinations

    var hasRequestedRuntimePermissions by rememberSaveable { mutableStateOf(false) }
    val runtimePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { _ ->
            // App gracefully falls back to MediaStore / app-private directories if denied.
        }

    LaunchedEffect(currentRoute) {
        if (currentRoute == Route.HOME && !hasRequestedRuntimePermissions) {
            hasRequestedRuntimePermissions = true
            val missing = buildList {
                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (
                    Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE,
                        ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
            if (missing.isNotEmpty()) {
                runtimePermissionLauncher.launch(missing.toTypedArray())
            }
        }
    }

    // Download configuration sheet host
    var preferences by remember {
        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
    }
    val sheetValue by dialogViewModel.sheetValueFlow.collectAsStateWithLifecycle()
    val sheetStateData by dialogViewModel.sheetStateFlow.collectAsStateWithLifecycle()
    val selectionState by dialogViewModel.selectionStateFlow.collectAsStateWithLifecycle()

    var showDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(sheetValue) {
        if (sheetValue == DownloadDialogViewModel.SheetValue.Expanded) {
            preferences = DownloadUtil.DownloadPreferences.createFromPreferences()
            showDialog = true
        } else {
            launch { sheetState.hide() }.invokeOnCompletion { showDialog = false }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DropNavigationScaffold(
            currentRoute = currentRoute,
            showNavigationBar = showBottomNav,
            audioState = audioState,
            activeDownloadCount = activeDownloadCount,
            onSelectTab = { tab -> navigateTopTab(tab.route) },
            onOpenAudioPlayer = {
                val track = audioState.currentTrack
                navController.navigate(
                    Route.audioPlayerRoute(track?.path.orEmpty(), track?.title.orEmpty())
                )
            },
            onToggleAudioPlayPause = { audioController.togglePlayPause() },
        ) {
            val startRoute =
                remember {
                    if (PreferenceUtil.isOnboardingCompleted()) Route.HOME else Route.ONBOARDING
                }

            NavHost(
                modifier = Modifier.align(Alignment.Center).fillMaxSize(),
                navController = navController,
                startDestination = startRoute,
            ) {
                animatedComposable(Route.ONBOARDING) {
                    DropOnboardingPage(
                        onFinished = {
                            PreferenceUtil.setOnboardingCompleted(true)
                            navController.navigate(Route.HOME) {
                                popUpTo(Route.ONBOARDING) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                tabComposable(Route.HOME) {
                    DropHomePage(
                        dialogViewModel = dialogViewModel,
                        onOpenDownloadsTab = { navigateTopTab(DropTab.DOWNLOADS.route) },
                        onOpenLibraryTab = { navigateTopTab(DropTab.LIBRARY.route) },
                        onOpenSettings = { navigateTopTab(DropTab.MORE.route) },
                        onOpenEngineInfo = {
                            navController.navigate(Route.ENGINE_INFO) { launchSingleTop = true }
                        },
                        onOpenTaskDetail = { taskId ->
                            navController.navigate(Route.downloadDetailRoute(taskId)) {
                                launchSingleTop = true
                            }
                        },
                        onOpenMedia = ::openMedia,
                    )
                }

                tabComposable(Route.DOWNLOAD_QUEUE) {
                    DropDownloadsPage(
                        onOpenTaskLog = { task ->
                            navController.navigate(Route.TASK_LOG id task.hashCode())
                        },
                        onOpenTaskDetail = { taskId ->
                            navController.navigate(Route.downloadDetailRoute(taskId)) {
                                launchSingleTop = true
                            }
                        },
                        onOpenMedia = ::openMedia,
                    )
                }

                tabComposable(Route.DOWNLOADS) {
                    DropLibraryPage(
                        onOpenSettings = { navigateTopTab(DropTab.MORE.route) },
                        onOpenVideoPlayer = { path, title ->
                            navController.navigate(Route.videoPlayerRoute(path, title))
                        },
                        onOpenAudioPlayer = { path, title ->
                            navController.navigate(Route.audioPlayerRoute(path, title))
                        },
                    )
                }

                animatedComposable(Route.ENGINE_INFO) {
                    EngineInfoPage(onNavigateBack = onNavigateBack)
                }

                animatedComposable(
                    route = Route.DOWNLOAD_DETAIL_ROUTE,
                    arguments =
                        listOf(
                            navArgument(Route.TASK_ID) {
                                type = NavType.StringType
                                defaultValue = ""
                            }
                        ),
                ) { backStackEntry ->
                    val taskId = Uri.decode(backStackEntry.arguments?.getString(Route.TASK_ID).orEmpty())
                    DropDownloadingDetailPage(
                        taskId = taskId,
                        onNavigateBack = onNavigateBack,
                        onOpenTaskLog = { task ->
                            navController.navigate(Route.TASK_LOG id task.hashCode())
                        },
                        onOpenMedia = ::openMedia,
                    )
                }

                animatedComposableVariant(Route.TASK_LIST) {
                    TaskListPage(
                        onNavigateBack = onNavigateBack,
                        onNavigateToDetail = { navController.navigate(Route.TASK_LOG id it) },
                    )
                }

                slideInVerticallyComposable(
                    Route.TASK_LOG arg Route.TASK_HASHCODE,
                    arguments = listOf(navArgument(Route.TASK_HASHCODE) { type = NavType.IntType }),
                ) {
                    TaskLogPage(
                        onNavigateBack = onNavigateBack,
                        taskHashCode = it.arguments?.getInt(Route.TASK_HASHCODE) ?: -1,
                    )
                }

                slideInVerticallyComposable(
                    route = Route.VIDEO_PLAYER_ROUTE,
                    arguments =
                        listOf(
                            navArgument(Route.MEDIA_PATH) {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument(Route.MEDIA_TITLE) {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                        ),
                ) { backStackEntry ->
                    val encodedPath = backStackEntry.arguments?.getString(Route.MEDIA_PATH).orEmpty()
                    val encodedTitle = backStackEntry.arguments?.getString(Route.MEDIA_TITLE).orEmpty()
                    TaskInspectionPlayerPage(
                        initialPath = Uri.decode(encodedPath),
                        initialTitle = Uri.decode(encodedTitle),
                        onNavigateBack = onNavigateBack,
                        onOpenAudioPlayer = { track ->
                            navController.navigate(Route.audioPlayerRoute(track.path, track.title)) {
                                popUpTo(Route.VIDEO_PLAYER_ROUTE) { inclusive = true }
                            }
                        },
                    )
                }

                slideInVerticallyComposable(
                    route = Route.AUDIO_PLAYER_ROUTE,
                    arguments =
                        listOf(
                            navArgument(Route.MEDIA_PATH) {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument(Route.MEDIA_TITLE) {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                        ),
                ) { backStackEntry ->
                    val encodedPath = backStackEntry.arguments?.getString(Route.MEDIA_PATH).orEmpty()
                    val encodedTitle = backStackEntry.arguments?.getString(Route.MEDIA_TITLE).orEmpty()
                    AudioPlayerPage(
                        initialPath = Uri.decode(encodedPath).ifBlank { null },
                        initialTitle = Uri.decode(encodedTitle).ifBlank { null },
                        onNavigateBack = onNavigateBack,
                    )
                }

                settingsGraph(
                    onNavigateBack = onNavigateBack,
                    onNavigateTo = { route ->
                        navController.navigate(route = route) { launchSingleTop = true }
                    },
                    onNavigateHome = { navigateTopTab(Route.HOME) },
                    cookiesViewModel = cookiesViewModel,
                )
            }
        }

        if (showDialog) {
            DownloadDialog(
                state = sheetStateData,
                sheetState = sheetState,
                config = Config(),
                preferences = preferences,
                onPreferencesUpdate = { preferences = it },
                onActionPost = { dialogViewModel.postAction(it) },
            )
        }

        when (val sel = selectionState) {
            is DownloadDialogViewModel.SelectionState.FormatSelection ->
                FormatPage(
                    state = sel,
                    onDismissRequest = {
                        dialogViewModel.postAction(DownloadDialogViewModel.Action.Reset)
                    },
                )

            is DownloadDialogViewModel.SelectionState.PlaylistSelection ->
                PlaylistSelectionPage(
                    state = sel,
                    onDismissRequest = {
                        dialogViewModel.postAction(DownloadDialogViewModel.Action.Reset)
                    },
                )

            DownloadDialogViewModel.SelectionState.Idle -> {}
        }

        AppUpdater()
        YtdlpUpdater()
    }
}

fun NavGraphBuilder.settingsGraph(
    onNavigateBack: () -> Unit,
    onNavigateTo: (route: String) -> Unit,
    onNavigateHome: () -> Unit,
    cookiesViewModel: CookiesViewModel,
) {
    navigation(startDestination = Route.SETTINGS_PAGE, route = Route.SETTINGS) {
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences(onNavigateBack)
        }
        tabComposable(Route.SETTINGS_PAGE) {
            DropMorePage(onNavigateTo = onNavigateTo, onNavigateBack = onNavigateHome)
        }
        animatedComposable(Route.GENERAL_DOWNLOAD_PREFERENCES) {
            GeneralDownloadPreferences(onNavigateBack = { onNavigateBack() }) {
                onNavigateTo(Route.TEMPLATE)
            }
        }
        animatedComposable(Route.DOWNLOAD_FORMAT) {
            DownloadFormatPreferences(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.SUBTITLE_PREFERENCES)
            }
        }
        animatedComposable(Route.SUBTITLE_PREFERENCES) { SubtitlePreference { onNavigateBack() } }
        animatedComposable(Route.ABOUT) {
            AboutPage(
                onNavigateBack = onNavigateBack,
                onNavigateToCreditsPage = { onNavigateTo(Route.CREDITS) },
                onNavigateToUpdatePage = { onNavigateTo(Route.AUTO_UPDATE) },
            )
        }
        animatedComposable(Route.CREDITS) { CreditsPage(onNavigateBack) }
        animatedComposable(Route.AUTO_UPDATE) { UpdatePage(onNavigateBack) }
        animatedComposable(Route.APPEARANCE) {
            AppearancePreferences(onNavigateBack = onNavigateBack, onNavigateTo = onNavigateTo)
        }
        animatedComposable(Route.INTERACTION) { InteractionPreferencePage(onBack = onNavigateBack) }
        animatedComposable(Route.LANGUAGES) { LanguagePage { onNavigateBack() } }
        animatedComposable(Route.TEMPLATE) {
            TemplateListPage(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.TEMPLATE_EDIT id it)
            }
        }
        animatedComposable(
            Route.TEMPLATE_EDIT arg Route.TEMPLATE_ID,
            arguments = listOf(navArgument(Route.TEMPLATE_ID) { type = NavType.IntType }),
        ) {
            TemplateEditPage(onNavigateBack, it.arguments?.getInt(Route.TEMPLATE_ID) ?: -1)
        }
        animatedComposable(Route.DARK_THEME) { DarkThemePreferences { onNavigateBack() } }
        animatedComposable(Route.NETWORK_PREFERENCES) {
            NetworkPreferences(
                navigateToCookieProfilePage = { onNavigateTo(Route.COOKIE_PROFILE) }
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COOKIE_PROFILE) {
            CookieProfilePage(
                cookiesViewModel = cookiesViewModel,
                navigateToCookieGeneratorPage = { onNavigateTo(Route.COOKIE_GENERATOR_WEBVIEW) },
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COOKIE_GENERATOR_WEBVIEW) {
            WebViewPage(cookiesViewModel = cookiesViewModel) {
                onNavigateBack()
                CookieManager.getInstance().flush()
            }
        }
        animatedComposable(Route.TROUBLESHOOTING) {
            TroubleShootingPage(onNavigateTo = onNavigateTo, onBack = onNavigateBack)
        }
    }
}
