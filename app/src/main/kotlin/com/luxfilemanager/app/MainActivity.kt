package com.luxfilemanager.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.luxfilemanager.core.theme.LuxFileManagerTheme
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.BottomNavDestination
import com.luxfilemanager.core.ui.FloatingPillBottomBar
import com.luxfilemanager.core.util.ExternalOpener
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FileKind
import com.luxfilemanager.domain.model.MediaQueueItem
import com.luxfilemanager.domain.model.UserPreferences
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.repository.PreferencesRepository
import com.luxfilemanager.domain.util.FileClassifier
import com.luxfilemanager.feature.archive.ArchiveViewerScreen
import com.luxfilemanager.feature.browse.BrowseScreen
import com.luxfilemanager.feature.categories.CategoriesScreen
import com.luxfilemanager.feature.categories.CategoryDetailScreen
import com.luxfilemanager.feature.home.HomeDashboardScreen
import com.luxfilemanager.feature.pdfviewer.DocumentViewerScreen
import com.luxfilemanager.feature.pdfviewer.ImageViewerScreen
import com.luxfilemanager.feature.pdfviewer.PdfViewerScreen
import com.luxfilemanager.feature.player.AudioPlayerController
import com.luxfilemanager.feature.player.AudioPlayerScreen
import com.luxfilemanager.feature.player.MiniAudioPlayerBar
import com.luxfilemanager.feature.player.VideoPlayerScreen
import com.luxfilemanager.feature.recents.RecentsTimelineScreen
import com.luxfilemanager.feature.settings.SettingsScreen
import com.luxfilemanager.feature.tools.ActiveTool
import com.luxfilemanager.feature.tools.ToolsScreen
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private object Routes {
    const val RECENTS = "tab_recents"
    const val BROWSE = "tab_browse"
    const val CATEGORIES = "tab_categories"
    const val TOOLS = "tab_tools"

    const val RECENTS_ALL = "recents_all"
    const val CATEGORY_DETAIL = "category_detail"
    const val SETTINGS = "settings"
    const val IMAGE_VIEWER = "image_viewer"
    const val PDF_VIEWER = "pdf_viewer"
    const val DOC_VIEWER = "doc_viewer"
    const val ARCHIVE_VIEWER = "archive_viewer"
    const val VIDEO_PLAYER = "video_player"
    const val AUDIO_PLAYER = "audio_player"
}

@HiltViewModel
class LuxShellViewModel @Inject constructor(
    preferencesRepository: PreferencesRepository,
    private val metadataRepository: MetadataRepository,
    val audioController: AudioPlayerController
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    var pendingBrowsePath by mutableStateOf<String?>(null)
    var pendingCategory by mutableStateOf(FileCategory.IMAGES)
    var pendingTool by mutableStateOf(ActiveTool.HUB)
    var pendingViewerItem by mutableStateOf<FileItem?>(null)

    fun toggleFavorite(item: FileItem, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val fav = metadataRepository.toggleFavorite(item)
            onResult(fav)
        }
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val shellViewModel: LuxShellViewModel = hiltViewModel()
            val prefs by shellViewModel.preferences.collectAsStateWithLifecycle()

            LuxFileManagerTheme(
                themeMode = prefs.themeMode,
                reduceAnimationsPreference = prefs.reduceAnimations,
                hapticsEnabled = prefs.hapticFeedbackEnabled,
                compactMode = prefs.compactMode
            ) {
                LuxAppShell(shellViewModel)
            }
        }
    }
}

@Composable
private fun LuxAppShell(shellViewModel: LuxShellViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val audioState by shellViewModel.audioController.state.collectAsStateWithLifecycle()
    val reduceMotion = LuxTheme.reduceMotion
    var homeRefreshTrigger by remember { mutableIntStateOf(0) }

    val showMessage: (String) -> Unit = remember {
        { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
        }
    }

    // Request scoped runtime media permissions on first launch cleanly
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) {
            homeRefreshTrigger++
        }
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    val openFile: (FileItem) -> Unit = remember(navController) {
        { item ->
            shellViewModel.pendingViewerItem = item
            when {
                item.isDirectory -> {
                    shellViewModel.pendingBrowsePath = item.path
                    navController.navigate(Routes.BROWSE) {
                        popUpTo(Routes.RECENTS) { saveState = true }
                        launchSingleTop = true
                    }
                }
                item.kind == FileKind.IMAGE -> navController.navigate(Routes.IMAGE_VIEWER)
                item.kind == FileKind.VIDEO -> navController.navigate(Routes.VIDEO_PLAYER)
                item.kind == FileKind.AUDIO -> {
                    val queueItem = MediaQueueItem(
                        uriString = item.uriString,
                        path = item.path,
                        title = item.name,
                        subtitle = item.parentPath.substringAfterLast('/'),
                        mimeType = item.mimeType,
                        durationMillis = item.durationMillis,
                        isVideo = false
                    )
                    shellViewModel.audioController.playQueue(listOf(queueItem), 0)
                    navController.navigate(Routes.AUDIO_PLAYER)
                }
                item.kind == FileKind.PDF -> navController.navigate(Routes.PDF_VIEWER)
                FileClassifier.isInspectableArchive(item.name) && !item.isSafUri ->
                    navController.navigate(Routes.ARCHIVE_VIEWER)
                item.isSafUri -> ExternalOpener.openWithExternalApp(context, item)?.let(showMessage)
                else -> navController.navigate(Routes.DOC_VIEWER)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.RECENTS

    val bottomTabs = remember {
        listOf(
            BottomNavDestination(Routes.RECENTS, "Recents", Icons.Outlined.Schedule, Icons.Rounded.Schedule),
            BottomNavDestination(Routes.BROWSE, "Browse", Icons.Outlined.Folder, Icons.Rounded.Folder),
            BottomNavDestination(Routes.CATEGORIES, "Categories", Icons.Outlined.GridView, Icons.Rounded.GridView),
            BottomNavDestination(Routes.TOOLS, "Tools", Icons.Outlined.Build, Icons.Rounded.Build)
        )
    }
    val selectedTabIndex = bottomTabs.indexOfFirst { it.route == currentRoute }
    val showBottomChrome = selectedTabIndex >= 0
    val isFullScreenMedia = currentRoute == Routes.VIDEO_PLAYER ||
        currentRoute == Routes.IMAGE_VIEWER ||
        currentRoute == Routes.AUDIO_PLAYER

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (showBottomChrome) 96.dp else 12.dp)
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .let { if (isFullScreenMedia) it else it.statusBarsPadding() }
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.RECENTS,
                enterTransition = {
                    if (reduceMotion) fadeIn(tween(0))
                    else slideInHorizontally(tween(240)) { it / 8 } + fadeIn(tween(200))
                },
                exitTransition = {
                    if (reduceMotion) fadeOut(tween(0))
                    else slideOutHorizontally(tween(220)) { -it / 10 } + fadeOut(tween(180))
                },
                popEnterTransition = {
                    if (reduceMotion) fadeIn(tween(0))
                    else slideInHorizontally(tween(220)) { -it / 10 } + fadeIn(tween(180))
                },
                popExitTransition = {
                    if (reduceMotion) fadeOut(tween(0))
                    else slideOutHorizontally(tween(220)) { it / 8 } + fadeOut(tween(180))
                }
            ) {
                composable(Routes.RECENTS) {
                    HomeDashboardScreen(
                        onOpenFolder = { path ->
                            shellViewModel.pendingBrowsePath = path
                            navController.navigate(Routes.BROWSE) {
                                popUpTo(Routes.RECENTS) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        onOpenCategory = { cat ->
                            shellViewModel.pendingCategory = cat
                            navController.navigate(Routes.CATEGORY_DETAIL)
                        },
                        onOpenFile = openFile,
                        onSeeAllRecents = { navController.navigate(Routes.RECENTS_ALL) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenStorageAnalyzer = {
                            shellViewModel.pendingTool = ActiveTool.ANALYZER
                            navController.navigate(Routes.TOOLS) {
                                popUpTo(Routes.RECENTS) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        onFileMenuClick = { item ->
                            shellViewModel.toggleFavorite(item) { isFav ->
                                showMessage(if (isFav) "Added '${item.name}' to Favorites." else "Removed from Favorites.")
                            }
                        },
                        refreshTrigger = homeRefreshTrigger
                    )
                }

                composable(Routes.BROWSE) {
                    val pathToOpen = shellViewModel.pendingBrowsePath
                    LaunchedEffect(pathToOpen) {
                        if (pathToOpen != null) shellViewModel.pendingBrowsePath = null
                    }
                    BrowseScreen(
                        initialPath = pathToOpen,
                        onOpenFile = openFile,
                        onShowMessage = showMessage
                    )
                }

                composable(Routes.CATEGORIES) {
                    CategoriesScreen(
                        onOpenCategoryDetail = { cat ->
                            shellViewModel.pendingCategory = cat
                            navController.navigate(Routes.CATEGORY_DETAIL)
                        },
                        onOpenFavorites = {
                            shellViewModel.pendingTool = ActiveTool.BOOKMARKS
                            navController.navigate(Routes.TOOLS) {
                                popUpTo(Routes.RECENTS) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        onOpenTrash = {
                            shellViewModel.pendingTool = ActiveTool.TRASH
                            navController.navigate(Routes.TOOLS) {
                                popUpTo(Routes.RECENTS) { saveState = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(Routes.TOOLS) {
                    val tool = shellViewModel.pendingTool
                    LaunchedEffect(tool) {
                        if (tool != ActiveTool.HUB) shellViewModel.pendingTool = ActiveTool.HUB
                    }
                    ToolsScreen(
                        initialTool = tool,
                        onOpenFolder = { path ->
                            shellViewModel.pendingBrowsePath = path
                            navController.navigate(Routes.BROWSE) {
                                popUpTo(Routes.RECENTS) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        onOpenFile = openFile,
                        onShowMessage = showMessage
                    )
                }

                composable(Routes.RECENTS_ALL) {
                    RecentsTimelineScreen(
                        onBack = { navController.popBackStack() },
                        onOpenFile = openFile,
                        onFileMenuClick = { item ->
                            ExternalOpener.shareFiles(context, listOf(item))?.let(showMessage)
                        }
                    )
                }

                composable(Routes.CATEGORY_DETAIL) {
                    CategoryDetailScreen(
                        category = shellViewModel.pendingCategory,
                        onBack = { navController.popBackStack() },
                        onOpenFile = openFile,
                        onFileMenuClick = { item ->
                            ExternalOpener.openWithExternalApp(context, item)?.let(showMessage)
                        }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onShowMessage = showMessage
                    )
                }

                composable(Routes.IMAGE_VIEWER) {
                    val item = shellViewModel.pendingViewerItem
                    if (item != null) {
                        ImageViewerScreen(
                            filePath = item.path,
                            onBack = { navController.popBackStack() },
                            onShowMessage = showMessage
                        )
                    }
                }

                composable(Routes.PDF_VIEWER) {
                    val item = shellViewModel.pendingViewerItem
                    if (item != null) {
                        PdfViewerScreen(
                            filePath = item.path,
                            onBack = { navController.popBackStack() },
                            onShowMessage = showMessage
                        )
                    }
                }

                composable(Routes.DOC_VIEWER) {
                    val item = shellViewModel.pendingViewerItem
                    if (item != null) {
                        DocumentViewerScreen(
                            filePath = item.path,
                            mimeType = item.mimeType,
                            onBack = { navController.popBackStack() },
                            onShowMessage = showMessage
                        )
                    }
                }

                composable(Routes.ARCHIVE_VIEWER) {
                    val item = shellViewModel.pendingViewerItem
                    if (item != null) {
                        ArchiveViewerScreen(
                            archivePath = item.path,
                            onBack = { navController.popBackStack() },
                            onShowMessage = showMessage
                        )
                    }
                }

                composable(Routes.VIDEO_PLAYER) {
                    val item = shellViewModel.pendingViewerItem
                    if (item != null) {
                        VideoPlayerScreen(
                            videoPath = if (item.isSafUri) item.uriString else item.path,
                            videoTitle = item.name,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                composable(Routes.AUDIO_PLAYER) {
                    AudioPlayerScreen(
                        state = audioState,
                        onDismiss = { navController.popBackStack() },
                        onTogglePlay = { shellViewModel.audioController.togglePlayPause() },
                        onSeekTo = { shellViewModel.audioController.seekTo(it) },
                        onSkipNext = { shellViewModel.audioController.skipNext() },
                        onSkipPrevious = { shellViewModel.audioController.skipPrevious() },
                        onCycleRepeat = { shellViewModel.audioController.cycleRepeatMode() },
                        onToggleShuffle = { shellViewModel.audioController.toggleShuffle() },
                        onSetSpeed = { shellViewModel.audioController.setSpeed(it) },
                        onSelectQueueIndex = { shellViewModel.audioController.skipToIndex(it) }
                    )
                }
            }

            // Floating Mini-Player + Pill Bottom Navigation Bar
            if (showBottomChrome) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedVisibility(visible = audioState.hasActiveTrack) {
                        MiniAudioPlayerBar(
                            state = audioState,
                            onOpenFullPlayer = { navController.navigate(Routes.AUDIO_PLAYER) },
                            onTogglePlay = { shellViewModel.audioController.togglePlayPause() },
                            onSkipNext = { shellViewModel.audioController.skipNext() },
                            onClose = { shellViewModel.audioController.stopAndDismiss() }
                        )
                    }
                    FloatingPillBottomBar(
                        destinations = bottomTabs,
                        selectedIndex = selectedTabIndex.coerceAtLeast(0),
                        onSelect = { idx ->
                            val target = bottomTabs[idx].route
                            if (target != currentRoute) {
                                navController.navigate(target) {
                                    popUpTo(Routes.RECENTS) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
