package com.luxfilemanager.feature.browse

import android.content.Intent
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.luxfilemanager.core.motion.LuxMotion
import com.luxfilemanager.core.motion.luxPressScale
import com.luxfilemanager.core.theme.LuxDimens
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.FileGridCard
import com.luxfilemanager.core.ui.FileListRow
import com.luxfilemanager.core.ui.FileThumbnailBadge
import com.luxfilemanager.core.ui.LuxEmptyState
import com.luxfilemanager.core.ui.LuxIconCircleButton
import com.luxfilemanager.core.ui.LuxPillChip
import com.luxfilemanager.core.ui.LuxPillSearchBar
import com.luxfilemanager.core.ui.LuxSkeletonList
import com.luxfilemanager.core.ui.LuxSurfaceCard
import com.luxfilemanager.core.ui.LuxTopBar
import com.luxfilemanager.core.ui.OperationProgressBanner
import com.luxfilemanager.core.util.DateFormatterUtil
import com.luxfilemanager.core.util.ExternalOpener
import com.luxfilemanager.domain.model.ArchiveFormat
import com.luxfilemanager.domain.model.BookmarkItem
import com.luxfilemanager.domain.model.ClipboardAction
import com.luxfilemanager.domain.model.ClipboardState
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FileOperationProgress
import com.luxfilemanager.domain.model.HashResult
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.model.RecentSearch
import com.luxfilemanager.domain.model.SortDirection
import com.luxfilemanager.domain.model.SortOption
import com.luxfilemanager.domain.model.StorageVolume
import com.luxfilemanager.domain.model.StorageVolumeType
import com.luxfilemanager.domain.model.ViewMode
import com.luxfilemanager.domain.repository.ArchiveRepository
import com.luxfilemanager.domain.repository.ChecksumRepository
import com.luxfilemanager.domain.repository.FileRepository
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.repository.PreferencesRepository
import com.luxfilemanager.domain.repository.StorageRepository
import com.luxfilemanager.domain.usecase.FileFormatter
import com.luxfilemanager.domain.usecase.FileSortUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class BrowseUiState(
    val currentPath: String = Environment.getExternalStorageDirectory().absolutePath,
    val isSafMode: Boolean = false,
    val pathHistory: List<String> = emptyList(),
    val volumes: List<StorageVolume> = emptyList(),
    val rawItems: List<FileItem> = emptyList(),
    val searchResults: List<FileItem>? = null,
    val recentSearches: List<RecentSearch> = emptyList(),
    val isLoading: Boolean = true,
    val isSearchExpanded: Boolean = false,
    val searchQuery: String = "",
    val showHidden: Boolean = false,
    val sortOption: SortOption = SortOption.NAME,
    val sortDirection: SortDirection = SortDirection.ASC,
    val viewMode: ViewMode = ViewMode.LIST,
    val selectedIds: Set<String> = emptySet(),
    val clipboard: ClipboardState = ClipboardState(),
    val activeProgress: FileOperationProgress? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val propertiesItem: FileItem? = null,
    val propertiesHash: HashResult? = null,
    val propertiesHashLoading: Boolean = false,
    val propertiesHashProgress: Float = 0f
) {
    val selectionMode: Boolean get() = selectedIds.isNotEmpty()
}

@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val fileRepository: FileRepository,
    private val storageRepository: StorageRepository,
    private val metadataRepository: MetadataRepository,
    private val archiveRepository: ArchiveRepository,
    private val checksumRepository: ChecksumRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    private var operationJob: Job? = null
    private var searchJob: Job? = null
    private var hashJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            _uiState.update {
                it.copy(
                    showHidden = prefs.showHiddenFiles,
                    sortOption = prefs.defaultSortOption,
                    sortDirection = prefs.defaultSortDirection,
                    viewMode = prefs.defaultViewMode
                )
            }
            val volumes = storageRepository.getStorageVolumes()
            _uiState.update { it.copy(volumes = volumes) }
            loadDirectory(_uiState.value.currentPath, isSaf = false, pushHistory = false)
        }
        viewModelScope.launch {
            metadataRepository.observeRecentSearches(8).collectLatest { list ->
                _uiState.update { it.copy(recentSearches = list) }
            }
        }
        viewModelScope.launch {
            metadataRepository.observeFavorites().collectLatest { favs ->
                _uiState.update { state ->
                    state.copy(
                        rawItems = state.rawItems.map { it.copy(isFavorite = it.path in favs) },
                        searchResults = state.searchResults?.map { it.copy(isFavorite = it.path in favs) }
                    )
                }
            }
        }
    }

    fun openPath(path: String, isSaf: Boolean = false) {
        loadDirectory(path, isSaf = isSaf, pushHistory = true)
    }

    fun navigateUp(): Boolean {
        val state = _uiState.value
        if (state.selectionMode) {
            clearSelection()
            return true
        }
        if (state.isSearchExpanded) {
            toggleSearch(false)
            return true
        }
        if (state.pathHistory.isNotEmpty()) {
            val prev = state.pathHistory.last()
            val prevIsSaf = prev.startsWith("content://")
            _uiState.update { it.copy(pathHistory = it.pathHistory.dropLast(1)) }
            loadDirectory(prev, isSaf = prevIsSaf, pushHistory = false)
            return true
        }
        if (!state.isSafMode) {
            val root = Environment.getExternalStorageDirectory().absolutePath
            val parent = File(state.currentPath).parentFile?.absolutePath
            if (parent != null && state.currentPath != root && state.currentPath != "/") {
                loadDirectory(parent, isSaf = false, pushHistory = false)
                return true
            }
        }
        return false
    }

    fun loadDirectory(path: String, isSaf: Boolean, pushHistory: Boolean = false) {
        viewModelScope.launch {
            val prevPath = _uiState.value.currentPath
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    selectedIds = emptySet(),
                    searchResults = null,
                    isSearchExpanded = false,
                    searchQuery = "",
                    currentPath = path,
                    isSafMode = isSaf,
                    pathHistory = if (pushHistory && prevPath != path) it.pathHistory + prevPath else it.pathHistory
                )
            }
            val result = if (isSaf) {
                fileRepository.listSafDirectory(path, _uiState.value.showHidden)
            } else {
                fileRepository.listDirectory(path, _uiState.value.showHidden)
            }
            when (result) {
                is OperationResult.Success -> _uiState.update {
                    it.copy(isLoading = false, rawItems = result.data, errorMessage = null)
                }
                is OperationResult.Error -> _uiState.update {
                    it.copy(isLoading = false, rawItems = emptyList(), errorMessage = result.message)
                }
            }
        }
    }

    fun refresh() {
        val s = _uiState.value
        loadDirectory(s.currentPath, s.isSafMode, pushHistory = false)
    }

    fun toggleSearch(expanded: Boolean) {
        _uiState.update {
            it.copy(
                isSearchExpanded = expanded,
                searchQuery = if (!expanded) "" else it.searchQuery,
                searchResults = if (!expanded) null else it.searchResults
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = null) }
            return
        }
        if (_uiState.value.isSafMode) {
            val filtered = _uiState.value.rawItems.filter { it.name.contains(query, ignoreCase = true) }
            _uiState.update { it.copy(searchResults = filtered) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(200)
            metadataRepository.saveSearchQuery(query)
            when (val res = fileRepository.search(_uiState.value.currentPath, query, _uiState.value.showHidden)) {
                is OperationResult.Success -> _uiState.update { it.copy(searchResults = res.data) }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun toggleShowHidden() {
        val next = !_uiState.value.showHidden
        _uiState.update { it.copy(showHidden = next) }
        viewModelScope.launch { preferencesRepository.update { it.copy(showHiddenFiles = next) } }
        refresh()
    }

    fun toggleViewMode() {
        val next = if (_uiState.value.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
        _uiState.update { it.copy(viewMode = next) }
        viewModelScope.launch { preferencesRepository.update { it.copy(defaultViewMode = next) } }
    }

    fun updateSort(option: SortOption, direction: SortDirection) {
        _uiState.update { it.copy(sortOption = option, sortDirection = direction) }
        viewModelScope.launch {
            preferencesRepository.update { it.copy(defaultSortOption = option, defaultSortDirection = direction) }
        }
    }

    fun toggleSelect(item: FileItem) {
        _uiState.update { state ->
            val next = if (item.id in state.selectedIds) state.selectedIds - item.id else state.selectedIds + item.id
            state.copy(selectedIds = next)
        }
    }

    fun selectAll(currentList: List<FileItem>) {
        _uiState.update { it.copy(selectedIds = currentList.map { f -> f.id }.toSet()) }
    }

    fun clearSelection() = _uiState.update { it.copy(selectedIds = emptySet()) }

    fun createFolder(name: String) {
        viewModelScope.launch {
            val res = if (_uiState.value.isSafMode) {
                fileRepository.createSafFolder(_uiState.value.currentPath, name)
            } else {
                fileRepository.createFolder(_uiState.value.currentPath, name)
            }
            when (res) {
                is OperationResult.Success -> {
                    _uiState.update { it.copy(infoMessage = "Created '${res.data.name}'.") }
                    refresh()
                }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        viewModelScope.launch {
            when (val res = fileRepository.rename(item, newName)) {
                is OperationResult.Success -> {
                    _uiState.update { it.copy(infoMessage = "Renamed to '${res.data.name}'.") }
                    refresh()
                }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun stageClipboard(items: List<FileItem>, action: ClipboardAction) {
        _uiState.update {
            it.copy(
                clipboard = ClipboardState(items = items, action = action, sourcePath = it.currentPath),
                selectedIds = emptySet(),
                infoMessage = "${items.size} item(s) staged. Navigate to destination and tap Paste."
            )
        }
    }

    fun clearClipboard() = _uiState.update { it.copy(clipboard = ClipboardState()) }

    fun pasteHere() {
        val clip = _uiState.value.clipboard
        if (clip.isEmpty || _uiState.value.isSafMode) {
            if (_uiState.value.isSafMode) {
                _uiState.update { it.copy(errorMessage = "Direct paste is supported on internal/local storage folders.") }
            }
            return
        }
        val dest = _uiState.value.currentPath
        operationJob?.cancel()
        operationJob = viewModelScope.launch {
            val flow = if (clip.action == ClipboardAction.COPY) {
                fileRepository.copyItems(clip.items, dest)
            } else {
                fileRepository.moveItems(clip.items, dest)
            }
            flow.collect { (progress, result) ->
                _uiState.update { it.copy(activeProgress = if (progress.isRunning) progress else null) }
                when (result) {
                    is OperationResult.Success -> {
                        _uiState.update {
                            it.copy(
                                clipboard = ClipboardState(),
                                activeProgress = null,
                                infoMessage = "${result.data} item(s) ${if (clip.action == ClipboardAction.COPY) "copied" else "moved"}."
                            )
                        }
                        refresh()
                    }
                    is OperationResult.Error -> _uiState.update {
                        it.copy(activeProgress = null, errorMessage = result.message)
                    }
                    null -> Unit
                }
            }
        }
    }

    fun cancelActiveOperation() {
        operationJob?.cancel()
        _uiState.update { it.copy(activeProgress = null, infoMessage = "Cancelled.") }
    }

    fun moveToTrash(items: List<FileItem>) {
        viewModelScope.launch {
            when (val res = fileRepository.moveToTrash(items)) {
                is OperationResult.Success -> {
                    _uiState.update { it.copy(selectedIds = emptySet(), infoMessage = "Moved ${res.data} item(s) to Trash.") }
                    refresh()
                }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun deletePermanently(items: List<FileItem>) {
        viewModelScope.launch {
            when (val res = fileRepository.deletePermanently(items)) {
                is OperationResult.Success -> {
                    _uiState.update { it.copy(selectedIds = emptySet(), infoMessage = "Deleted ${res.data} item(s) permanently.") }
                    refresh()
                }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun compressItems(items: List<FileItem>, archiveName: String, format: ArchiveFormat) {
        if (items.isEmpty() || _uiState.value.isSafMode) return
        val cleanName = archiveName.trim().ifBlank { "Archive" }
        val fullName = if (cleanName.endsWith(".${format.extension}", ignoreCase = true)) cleanName
        else "$cleanName.${format.extension}"
        val outPath = File(_uiState.value.currentPath, fullName).absolutePath
        operationJob?.cancel()
        operationJob = viewModelScope.launch {
            archiveRepository.compressFiles(items.map { it.path }, outPath, format).collect { (progress, result) ->
                _uiState.update { it.copy(activeProgress = if (progress.isRunning) progress else null) }
                when (result) {
                    is OperationResult.Success -> {
                        _uiState.update {
                            it.copy(selectedIds = emptySet(), activeProgress = null, infoMessage = "Created '$fullName'.")
                        }
                        refresh()
                    }
                    is OperationResult.Error -> _uiState.update {
                        it.copy(activeProgress = null, errorMessage = result.message)
                    }
                    null -> Unit
                }
            }
        }
    }

    fun toggleFavorite(item: FileItem) {
        viewModelScope.launch {
            val isFav = metadataRepository.toggleFavorite(item)
            _uiState.update {
                it.copy(infoMessage = if (isFav) "Added '${item.name}' to Favorites." else "Removed from Favorites.")
            }
        }
    }

    fun bookmarkCurrentFolder() {
        val state = _uiState.value
        val name = if (state.isSafMode) "External Drive" else File(state.currentPath).name.ifBlank { "Storage" }
        viewModelScope.launch {
            metadataRepository.addBookmark(
                BookmarkItem(
                    name = name,
                    path = state.currentPath,
                    uriString = state.currentPath,
                    isSafUri = state.isSafMode,
                    addedAtMillis = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(infoMessage = "Bookmarked '$name'.") }
        }
    }

    fun showProperties(item: FileItem) {
        hashJob?.cancel()
        _uiState.update {
            it.copy(propertiesItem = item, propertiesHash = null, propertiesHashLoading = false, propertiesHashProgress = 0f)
        }
    }

    fun dismissProperties() {
        hashJob?.cancel()
        _uiState.update { it.copy(propertiesItem = null, propertiesHash = null, propertiesHashLoading = false) }
    }

    fun computeSha256(item: FileItem) {
        if (item.isDirectory || item.isSafUri) return
        hashJob?.cancel()
        _uiState.update { it.copy(propertiesHashLoading = true, propertiesHashProgress = 0f) }
        hashJob = viewModelScope.launch {
            val res = checksumRepository.calculateHash(item.path, "SHA-256") { p ->
                _uiState.update { it.copy(propertiesHashProgress = p) }
            }
            when (res) {
                is OperationResult.Success -> _uiState.update {
                    it.copy(propertiesHashLoading = false, propertiesHash = res.data)
                }
                is OperationResult.Error -> _uiState.update {
                    it.copy(propertiesHashLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun clearMessages() = _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    fun setError(message: String) = _uiState.update { it.copy(errorMessage = message) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    initialPath: String? = null,
    onOpenFile: (FileItem) -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: BrowseViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LuxTheme.palette
    val reduceMotion = LuxTheme.reduceMotion
    val hapticsEnabled = LuxTheme.hapticsEnabled
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current

    var menuItem by remember { mutableStateOf<FileItem?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var deleteConfirmTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var compressTargets by remember { mutableStateOf<List<FileItem>?>(null) }

    val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.openPath(uri.toString(), isSaf = true)
        }
    }

    LaunchedEffect(initialPath) {
        if (!initialPath.isNullOrBlank()) {
            viewModel.openPath(initialPath, isSaf = initialPath.startsWith("content://"))
        }
    }

    LaunchedEffect(state.errorMessage, state.infoMessage) {
        state.errorMessage?.let { onShowMessage(it); viewModel.clearMessages() }
        state.infoMessage?.let { onShowMessage(it); viewModel.clearMessages() }
    }

    val displayedItems = remember(state.rawItems, state.searchResults, state.sortOption, state.sortDirection) {
        val base = state.searchResults ?: state.rawItems
        FileSortUseCase(base, state.sortOption, state.sortDirection, foldersFirst = true)
    }
    val selectedList = remember(displayedItems, state.selectedIds) {
        if (state.selectedIds.isEmpty()) emptyList()
        else displayedItems.filter { it.id in state.selectedIds }
    }

    val rootPath = remember { Environment.getExternalStorageDirectory().absolutePath }
    val canGoBack = state.pathHistory.isNotEmpty() || (!state.isSafMode && state.currentPath != rootPath)
    val folderTitle = remember(state.currentPath, state.isSafMode) {
        if (state.isSafMode) "External Drive"
        else File(state.currentPath).name.ifBlank { "Storage" }
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar or Selection Bar
            if (state.selectionMode) {
                Surface(
                    color = palette.accentSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = palette.accent)
                        }
                        Text(
                            text = "${state.selectedIds.size} selected",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.selectAll(displayedItems) }) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all", tint = palette.accent)
                        }
                    }
                }
            } else {
                LuxTopBar(
                    title = if (canGoBack) folderTitle else "Browse",
                    subtitle = if (canGoBack) "${displayedItems.size} items" else "On-device & external storage",
                    onBack = if (canGoBack) ({ viewModel.navigateUp() }) else null,
                    actions = {
                        LuxIconCircleButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = "Search",
                            onClick = { viewModel.toggleSearch(!state.isSearchExpanded) },
                            size = 40.dp
                        )
                        LuxIconCircleButton(
                            icon = if (state.viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                            contentDescription = "Switch layout",
                            onClick = { viewModel.toggleViewMode() },
                            size = 40.dp
                        )
                        Box {
                            LuxIconCircleButton(
                                icon = Icons.Rounded.MoreHoriz,
                                contentDescription = "Folder options",
                                onClick = { showOverflowMenu = true },
                                size = 40.dp
                            )
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Sort items") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Sort, null) },
                                    onClick = { showOverflowMenu = false; showSortSheet = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (state.showHidden) "Hide hidden files" else "Show hidden files") },
                                    leadingIcon = {
                                        Icon(
                                            if (state.showHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            null
                                        )
                                    },
                                    onClick = { showOverflowMenu = false; viewModel.toggleShowHidden() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Bookmark folder") },
                                    leadingIcon = { Icon(Icons.Outlined.BookmarkAdd, null) },
                                    onClick = { showOverflowMenu = false; viewModel.bookmarkCurrentFolder() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Connect SD / USB") },
                                    leadingIcon = { Icon(Icons.Rounded.Usb, null) },
                                    onClick = { showOverflowMenu = false; safLauncher.launch(null) }
                                )
                            }
                        }
                    }
                )
            }

            // Fluid Search Expansion
            AnimatedVisibility(
                visible = state.isSearchExpanded,
                enter = expandVertically(tween(if (reduceMotion) 0 else 200, easing = LuxMotion.FluidEasing)) +
                    fadeIn(tween(if (reduceMotion) 0 else 160)),
                exit = shrinkVertically(tween(if (reduceMotion) 0 else 160)) +
                    fadeOut(tween(if (reduceMotion) 0 else 120))
            ) {
                Column(modifier = Modifier.padding(horizontal = LuxDimens.ScreenHorizontal, vertical = 4.dp)) {
                    LuxPillSearchBar(
                        query = state.searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        placeholder = "Search files and folders here"
                    )
                    if (state.searchQuery.isBlank() && state.recentSearches.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 4.dp)
                        ) {
                            items(state.recentSearches, key = { it.query }) { recent ->
                                LuxPillChip(
                                    label = recent.query,
                                    selected = false,
                                    onClick = { viewModel.updateSearchQuery(recent.query) }
                                )
                            }
                        }
                    }
                }
            }

            // Volumes Pill Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = LuxDimens.ScreenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.volumes, key = { it.id }) { vol ->
                    val isActive = !state.isSafMode && state.currentPath.startsWith(vol.path)
                    LuxPillChip(
                        label = vol.label,
                        selected = isActive,
                        leadingIcon = when (vol.volumeType) {
                            StorageVolumeType.SD_CARD -> Icons.Rounded.SdStorage
                            StorageVolumeType.USB_OTG -> Icons.Rounded.Usb
                            else -> Icons.Rounded.Storage
                        },
                        onClick = { viewModel.openPath(vol.path, isSaf = false) }
                    )
                }
                item(key = "add_saf") {
                    LuxPillChip(
                        label = "SD / USB",
                        selected = state.isSafMode,
                        leadingIcon = Icons.Rounded.Add,
                        onClick = { safLauncher.launch(null) }
                    )
                }
            }

            // Breadcrumbs
            if (!state.isSafMode) {
                val relative = state.currentPath.removePrefix(rootPath).trim('/')
                val crumbs = if (relative.isEmpty()) emptyList() else relative.split('/')
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = LuxDimens.ScreenHorizontal, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Internal",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (crumbs.isEmpty()) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (crumbs.isEmpty()) palette.accent else palette.inkSecondary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { viewModel.openPath(rootPath) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    var running = rootPath
                    crumbs.forEachIndexed { idx, seg ->
                        running = "$running/$seg"
                        val targetPath = running
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = palette.inkTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = seg,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (idx == crumbs.lastIndex) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (idx == crumbs.lastIndex) palette.accent else palette.inkSecondary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { viewModel.openPath(targetPath) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Operation Progress Banner
            state.activeProgress?.let { progress ->
                OperationProgressBanner(
                    progress = progress,
                    onCancel = { viewModel.cancelActiveOperation() }
                )
            }

            // Batch Selection Action Pill Bar
            AnimatedVisibility(visible = state.selectionMode) {
                LuxSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LuxDimens.ScreenHorizontal, vertical = 6.dp),
                    cornerRadius = 20.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = { viewModel.stageClipboard(selectedList, ClipboardAction.COPY) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = palette.inkPrimary)
                        }
                        IconButton(onClick = { viewModel.stageClipboard(selectedList, ClipboardAction.MOVE) }) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move", tint = palette.inkPrimary)
                        }
                        IconButton(onClick = { compressTargets = selectedList }) {
                            Icon(Icons.Outlined.FolderZip, contentDescription = "Compress", tint = palette.inkPrimary)
                        }
                        IconButton(onClick = {
                            ExternalOpener.shareFiles(context, selectedList)?.let(viewModel::setError)
                        }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share", tint = palette.inkPrimary)
                        }
                        IconButton(onClick = { deleteConfirmTargets = selectedList }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = palette.danger)
                        }
                    }
                }
            }

            // Clipboard Paste Banner
            AnimatedVisibility(visible = !state.clipboard.isEmpty) {
                Surface(
                    shape = CircleShape,
                    color = palette.inkPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LuxDimens.ScreenHorizontal, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.ContentPaste, null, tint = palette.surface, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${state.clipboard.items.size} to ${if (state.clipboard.action == ClipboardAction.COPY) "copy" else "move"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.surface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearClipboard() }) {
                            Text("Cancel", color = palette.surface.copy(alpha = 0.75f))
                        }
                        Surface(
                            shape = CircleShape,
                            color = palette.accent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { viewModel.pasteHere() }
                        ) {
                            Text(
                                text = "Paste Here",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accentOn,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Main Directory List / Grid (NO SwipeToDismissBox per row = silky 90/120 FPS scrolling!)
            when {
                state.isLoading -> LuxSkeletonList(rows = 8)
                displayedItems.isEmpty() -> LuxEmptyState(
                    icon = Icons.Rounded.FolderOpen,
                    title = if (state.searchQuery.isNotBlank()) "No matches" else "Empty folder",
                    subtitle = if (state.searchQuery.isNotBlank()) "Try a different search keyword."
                    else "Create a folder or paste items here.",
                    actionLabel = if (state.searchQuery.isBlank()) "New Folder" else null,
                    onAction = if (state.searchQuery.isBlank()) ({ showCreateFolderDialog = true }) else null
                )
                else -> AnimatedContent(
                    targetState = state.viewMode,
                    transitionSpec = {
                        val ms = if (reduceMotion) 0 else LuxMotion.CONTENT_SWITCH_MS
                        fadeIn(tween(ms, easing = LuxMotion.FluidEasing)) togetherWith fadeOut(tween(ms / 2))
                    },
                    label = "browseSwitch"
                ) { mode ->
                    if (mode == ViewMode.LIST) {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = LuxDimens.ScreenHorizontal,
                                end = LuxDimens.ScreenHorizontal,
                                top = 6.dp,
                                bottom = 148.dp
                            )
                        ) {
                            item(key = "top_spacer") {
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                        .background(palette.surface)
                                )
                            }
                            itemsIndexed(displayedItems, key = { _, it -> it.id }) { idx, item ->
                                Column(modifier = Modifier.background(palette.surface)) {
                                    FileListRow(
                                        item = item,
                                        isSelected = item.id in state.selectedIds,
                                        selectionMode = state.selectionMode,
                                        onClick = {
                                            if (state.selectionMode) viewModel.toggleSelect(item)
                                            else if (item.isDirectory) viewModel.openPath(item.path, isSaf = item.isSafUri)
                                            else onOpenFile(item)
                                        },
                                        onLongClick = {
                                            if (hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            viewModel.toggleSelect(item)
                                        },
                                        onMoreClick = { menuItem = item }
                                    )
                                    if (idx < displayedItems.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 71.dp, end = 16.dp),
                                            thickness = 0.55.dp,
                                            color = palette.hairline
                                        )
                                    }
                                }
                            }
                            item(key = "bottom_cap") {
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                                        .background(palette.surface)
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 148.dp),
                            contentPadding = PaddingValues(
                                start = LuxDimens.ScreenHorizontal,
                                end = LuxDimens.ScreenHorizontal,
                                top = 6.dp,
                                bottom = 148.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(displayedItems, key = { it.id }) { item ->
                                FileGridCard(
                                    item = item,
                                    isSelected = item.id in state.selectedIds,
                                    selectionMode = state.selectionMode,
                                    onClick = {
                                        if (state.selectionMode) viewModel.toggleSelect(item)
                                        else if (item.isDirectory) viewModel.openPath(item.path, isSaf = item.isSafUri)
                                        else onOpenFile(item)
                                    },
                                    onLongClick = {
                                        if (hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        viewModel.toggleSelect(item)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sleek pill CTA floating cleanly above the bottom nav bar
        if (!state.selectionMode && displayedItems.isNotEmpty()) {
            val interaction = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = palette.accent,
                shadowElevation = if (palette.isDark) 0.dp else 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 98.dp)
                    .height(48.dp)
                    .luxPressScale(interaction, pressedScale = 0.94f)
                    .clip(CircleShape)
                    .clickable(interactionSource = interaction, indication = null) {
                        showCreateFolderDialog = true
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Outlined.CreateNewFolder,
                        contentDescription = "New Folder",
                        tint = palette.accentOn,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "New Folder",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accentOn
                    )
                }
            }
        }
    }

    // Polished Context Menu Sheet
    menuItem?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { menuItem = null },
            containerColor = palette.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 26.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FileThumbnailBadge(item = target, sizeDp = 44)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            target.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (target.isDirectory) "${target.childCount} items"
                            else "${FileFormatter.formatBytes(target.sizeBytes)}  ·  ${DateFormatterUtil.formatRelativeDate(target.lastModifiedMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.hairline, thickness = 0.7.dp)
                Spacer(modifier = Modifier.height(4.dp))
                if (!target.isDirectory) {
                    BrowseSheetItem(Icons.Outlined.OpenInNew, "Open With...", palette.inkPrimary) {
                        menuItem = null
                        ExternalOpener.openWithExternalApp(context, target)?.let(viewModel::setError)
                    }
                    BrowseSheetItem(Icons.Outlined.Share, "Share", palette.inkPrimary) {
                        menuItem = null
                        ExternalOpener.shareFiles(context, listOf(target))?.let(viewModel::setError)
                    }
                }
                BrowseSheetItem(
                    if (target.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                    if (target.isFavorite) "Remove from Favorites" else "Add to Favorites",
                    if (target.isFavorite) palette.warning else palette.inkPrimary
                ) { menuItem = null; viewModel.toggleFavorite(target) }
                BrowseSheetItem(Icons.Outlined.DriveFileRenameOutline, "Rename", palette.inkPrimary) {
                    menuItem = null; renameTarget = target
                }
                BrowseSheetItem(Icons.Outlined.ContentCopy, "Copy", palette.inkPrimary) {
                    menuItem = null; viewModel.stageClipboard(listOf(target), ClipboardAction.COPY)
                }
                BrowseSheetItem(Icons.AutoMirrored.Rounded.DriveFileMove, "Move", palette.inkPrimary) {
                    menuItem = null; viewModel.stageClipboard(listOf(target), ClipboardAction.MOVE)
                }
                if (!target.isSafUri) {
                    BrowseSheetItem(Icons.Outlined.FolderZip, "Compress...", palette.inkPrimary) {
                        menuItem = null; compressTargets = listOf(target)
                    }
                }
                BrowseSheetItem(Icons.Outlined.Info, "Details & SHA-256", palette.inkPrimary) {
                    menuItem = null; viewModel.showProperties(target)
                }
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = palette.hairline, thickness = 0.7.dp)
                Spacer(modifier = Modifier.height(4.dp))
                BrowseSheetItem(Icons.Outlined.DeleteOutline, "Move to Trash", palette.danger) {
                    menuItem = null; deleteConfirmTargets = listOf(target)
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = palette.surface,
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Folder name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(shape = CircleShape, onClick = {
                    viewModel.createFolder(name)
                    showCreateFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { target ->
        var name by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = palette.surface,
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("New name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(shape = CircleShape, onClick = {
                    viewModel.renameItem(target, name)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteConfirmTargets?.let { targets ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTargets = null },
            containerColor = palette.surface,
            title = { Text("Delete ${targets.size} item(s)?") },
            text = { Text("Move to Trash to restore later, or delete permanently.") },
            confirmButton = {
                Button(shape = CircleShape, onClick = {
                    viewModel.moveToTrash(targets)
                    deleteConfirmTargets = null
                }) { Text("Move to Trash") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.deletePermanently(targets)
                        deleteConfirmTargets = null
                    }) { Text("Delete Forever", color = palette.danger) }
                    TextButton(onClick = { deleteConfirmTargets = null }) { Text("Cancel") }
                }
            }
        )
    }

    compressTargets?.let { targets ->
        var archiveName by remember {
            mutableStateOf(if (targets.size == 1) targets.first().name.substringBeforeLast('.') else "Archive")
        }
        var selectedFormat by remember { mutableStateOf(ArchiveFormat.ZIP) }
        AlertDialog(
            onDismissRequest = { compressTargets = null },
            containerColor = palette.surface,
            title = { Text("Compress ${targets.size} item(s)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = archiveName,
                        onValueChange = { archiveName = it },
                        singleLine = true,
                        label = { Text("Archive name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    listOf(ArchiveFormat.ZIP, ArchiveFormat.SEVEN_Z, ArchiveFormat.TAR, ArchiveFormat.GZIP).forEach { fmt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedFormat = fmt }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedFormat == fmt, onClick = { selectedFormat = fmt })
                            Text(fmt.displayName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(shape = CircleShape, onClick = {
                    viewModel.compressItems(targets, archiveName, selectedFormat)
                    compressTargets = null
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { compressTargets = null }) { Text("Cancel") }
            }
        )
    }

    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            containerColor = palette.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Sort Items", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))
                SortOption.entries.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.updateSort(opt, state.sortDirection) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.sortOption == opt,
                            onClick = { viewModel.updateSort(opt, state.sortDirection) }
                        )
                        Text(opt.displayName, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(palette.surfaceMuted)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SortDirection.entries.forEach { dir ->
                        val selected = state.sortDirection == dir
                        Surface(
                            shape = CircleShape,
                            color = if (selected) palette.surface else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.updateSort(state.sortOption, dir)
                                    showSortSheet = false
                                }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = dir.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.inkPrimary else palette.inkSecondary
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(26.dp))
            }
        }
    }

    state.propertiesItem?.let { item ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissProperties() },
            containerColor = palette.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Details", style = MaterialTheme.typography.titleLarge)
                DetailRow("Name", item.name)
                DetailRow("Location", item.path)
                DetailRow("Type", if (item.isDirectory) "Folder" else item.mimeType)
                if (!item.isDirectory) {
                    DetailRow("Format", item.extension.uppercase().ifBlank { "None" })
                    DetailRow("Size", "${FileFormatter.formatBytes(item.sizeBytes)} (${item.sizeBytes} bytes)")
                }
                DetailRow("Modified", DateFormatterUtil.formatFullDate(item.lastModifiedMillis))
                if (!item.isDirectory && !item.isSafUri) {
                    HorizontalDivider(color = palette.hairline)
                    Text("SHA-256 Checksum", style = MaterialTheme.typography.titleSmall, color = palette.inkSecondary)
                    when {
                        state.propertiesHashLoading -> LinearProgressIndicator(
                            progress = { state.propertiesHashProgress },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            color = palette.accent,
                            trackColor = palette.surfaceMuted
                        )
                        state.propertiesHash != null -> {
                            val digest = state.propertiesHash!!.hexDigest
                            Text(
                                text = digest,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = palette.inkPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surfaceMuted)
                                    .clickable {
                                        clipboardManager.setText(AnnotatedString(digest))
                                        onShowMessage("SHA-256 copied.")
                                    }
                                    .padding(12.dp)
                            )
                        }
                        else -> Button(
                            shape = CircleShape,
                            onClick = { viewModel.computeSha256(item) }
                        ) { Text("Calculate SHA-256") }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }
        }
    }
}

@Composable
private fun BrowseSheetItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = tint)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val palette = LuxTheme.palette
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
    }
}
