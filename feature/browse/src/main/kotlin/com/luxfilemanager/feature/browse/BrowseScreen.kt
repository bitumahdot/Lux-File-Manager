package com.luxfilemanager.feature.browse

import android.content.Intent
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.material.icons.rounded.MoreVert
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
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.EmptyStateView
import com.luxfilemanager.core.ui.FileGridCard
import com.luxfilemanager.core.ui.FileListRow
import com.luxfilemanager.core.ui.LuxCard
import com.luxfilemanager.core.ui.LuxPillSearchBar
import com.luxfilemanager.core.ui.OperationProgressBanner
import com.luxfilemanager.core.ui.ShimmerBox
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
    val displayedItems: List<FileItem>
        get() {
            val base = searchResults ?: rawItems
            return FileSortUseCase(base, sortOption, sortDirection, foldersFirst = true)
        }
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
            kotlinx.coroutines.delay(220)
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
        viewModelScope.launch {
            preferencesRepository.update { it.copy(showHiddenFiles = next) }
        }
        refresh()
    }

    fun toggleViewMode() {
        val next = if (_uiState.value.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
        _uiState.update { it.copy(viewMode = next) }
        viewModelScope.launch {
            preferencesRepository.update { it.copy(defaultViewMode = next) }
        }
    }

    fun updateSort(option: SortOption, direction: SortDirection) {
        _uiState.update { it.copy(sortOption = option, sortDirection = direction) }
        viewModelScope.launch {
            preferencesRepository.update {
                it.copy(defaultSortOption = option, defaultSortDirection = direction)
            }
        }
    }

    fun toggleSelect(item: FileItem) {
        _uiState.update { state ->
            val next = if (item.id in state.selectedIds) state.selectedIds - item.id else state.selectedIds + item.id
            state.copy(selectedIds = next)
        }
    }

    fun selectAll() {
        _uiState.update { state ->
            state.copy(selectedIds = state.displayedItems.map { it.id }.toSet())
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun selectedItems(): List<FileItem> {
        val ids = _uiState.value.selectedIds
        return _uiState.value.displayedItems.filter { it.id in ids }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            val res = if (_uiState.value.isSafMode) {
                fileRepository.createSafFolder(_uiState.value.currentPath, name)
            } else {
                fileRepository.createFolder(_uiState.value.currentPath, name)
            }
            when (res) {
                is OperationResult.Success -> {
                    _uiState.update { it.copy(infoMessage = "Folder '${res.data.name}' created.") }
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
                infoMessage = "${items.size} item(s) ready to ${if (action == ClipboardAction.COPY) "copy" else "move"}. Navigate to destination and tap Paste."
            )
        }
    }

    fun clearClipboard() {
        _uiState.update { it.copy(clipboard = ClipboardState()) }
    }

    fun pasteHere() {
        val clip = _uiState.value.clipboard
        if (clip.isEmpty || _uiState.value.isSafMode) {
            if (_uiState.value.isSafMode) {
                _uiState.update { it.copy(errorMessage = "Direct paste is currently supported on internal/local folders.") }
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
                    is OperationResult.Error -> {
                        _uiState.update { it.copy(activeProgress = null, errorMessage = result.message) }
                    }
                    null -> Unit
                }
            }
        }
    }

    fun cancelActiveOperation() {
        operationJob?.cancel()
        _uiState.update { it.copy(activeProgress = null, infoMessage = "Operation cancelled.") }
    }

    fun moveToTrash(items: List<FileItem>) {
        viewModelScope.launch {
            when (val res = fileRepository.moveToTrash(items)) {
                is OperationResult.Success -> {
                    _uiState.update {
                        it.copy(
                            selectedIds = emptySet(),
                            infoMessage = "Moved ${res.data} item(s) to Trash."
                        )
                    }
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
                    _uiState.update {
                        it.copy(selectedIds = emptySet(), infoMessage = "Deleted ${res.data} item(s) permanently.")
                    }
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
                            it.copy(
                                selectedIds = emptySet(),
                                activeProgress = null,
                                infoMessage = "Created archive '$fullName'."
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
        val name = if (state.isSafMode) "SAF Drive" else File(state.currentPath).name.ifBlank { "Storage" }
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
            it.copy(
                propertiesItem = item,
                propertiesHash = null,
                propertiesHashLoading = false,
                propertiesHashProgress = 0f
            )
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
    val colors = LuxTheme.colors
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
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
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
        state.errorMessage?.let {
            onShowMessage(it)
            viewModel.clearMessages()
        }
        state.infoMessage?.let {
            onShowMessage(it)
            viewModel.clearMessages()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.groupedBackground)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar or Selection Bar
            if (state.selectionMode) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                        Text(
                            text = "${state.selectedIds.size} selected",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.selectAll() }) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val folderTitle = if (state.isSafMode) "External Drive"
                    else File(state.currentPath).name.ifBlank { "Storage" }
                    if (state.pathHistory.isNotEmpty() || state.currentPath != Environment.getExternalStorageDirectory().absolutePath) {
                        IconButton(onClick = { viewModel.navigateUp() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Text(
                        text = folderTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.toggleSearch(!state.isSearchExpanded) }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                    IconButton(onClick = { viewModel.toggleViewMode() }) {
                        Icon(
                            imageVector = if (state.viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                            contentDescription = "Switch view"
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Sort by...") },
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
                                text = { Text("Open SD / USB via SAF") },
                                leadingIcon = { Icon(Icons.Rounded.Usb, null) },
                                onClick = { showOverflowMenu = false; safLauncher.launch(null) }
                            )
                        }
                    }
                }
            }

            // Animated Search Bar
            AnimatedVisibility(
                visible = state.isSearchExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    LuxPillSearchBar(
                        query = state.searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        placeholder = "Search files & folders here"
                    )
                    if (state.searchQuery.isBlank() && state.recentSearches.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            items(state.recentSearches) { recent ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.cardSurface,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { viewModel.updateSearchQuery(recent.query) }
                                ) {
                                    Text(
                                        text = recent.query,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.secondaryLabel,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Storage Volumes Pill Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.volumes, key = { it.id }) { vol ->
                    val isActive = !state.isSafMode && state.currentPath.startsWith(vol.path)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primary else colors.cardSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { viewModel.openPath(vol.path, isSaf = false) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when (vol.volumeType) {
                                    StorageVolumeType.SD_CARD -> Icons.Rounded.SdStorage
                                    StorageVolumeType.USB_OTG -> Icons.Rounded.Usb
                                    else -> Icons.Rounded.Storage
                                },
                                contentDescription = null,
                                tint = if (isActive) Color.White else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = vol.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { safLauncher.launch(null) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                            Text("SD / USB", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Breadcrumbs
            if (!state.isSafMode) {
                val rootPath = Environment.getExternalStorageDirectory().absolutePath
                val relative = state.currentPath.removePrefix(rootPath).trim('/')
                val crumbs = if (relative.isEmpty()) emptyList() else relative.split('/')
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Internal",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (crumbs.isEmpty()) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (crumbs.isEmpty()) MaterialTheme.colorScheme.primary else colors.secondaryLabel,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.openPath(rootPath) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    var running = rootPath
                    crumbs.forEachIndexed { idx, seg ->
                        running = "$running/$seg"
                        val targetPath = running
                        Icon(Icons.Rounded.ChevronRight, null, tint = colors.tertiaryLabel, modifier = Modifier.size(16.dp))
                        Text(
                            text = seg,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (idx == crumbs.lastIndex) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (idx == crumbs.lastIndex) MaterialTheme.colorScheme.primary else colors.secondaryLabel,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.openPath(targetPath) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Active Progress Banner
            state.activeProgress?.let { progress ->
                OperationProgressBanner(
                    progress = progress,
                    onCancel = { viewModel.cancelActiveOperation() }
                )
            }

            // Multi-select Batch Action Bar
            AnimatedVisibility(visible = state.selectionMode) {
                LuxCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 18.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        val picked = viewModel.selectedItems()
                        IconButton(onClick = { viewModel.stageClipboard(picked, ClipboardAction.COPY) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy")
                        }
                        IconButton(onClick = { viewModel.stageClipboard(picked, ClipboardAction.MOVE) }) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move")
                        }
                        IconButton(onClick = { compressTargets = picked }) {
                            Icon(Icons.Outlined.FolderZip, contentDescription = "Compress")
                        }
                        IconButton(onClick = {
                            ExternalOpener.shareFiles(context, picked)?.let(viewModel::setError)
                        }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share")
                        }
                        IconButton(onClick = { deleteConfirmTargets = picked }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = colors.destructiveRed)
                        }
                    }
                }
            }

            // Paste Floating Banner
            AnimatedVisibility(visible = !state.clipboard.isEmpty) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.ContentPaste, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${state.clipboard.items.size} to ${if (state.clipboard.action == ClipboardAction.COPY) "copy" else "move"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearClipboard() }) {
                            Text("Cancel", color = Color.White.copy(alpha = 0.85f))
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { viewModel.pasteHere() }
                        ) {
                            Text(
                                text = "Paste Here",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Directory Contents
            val items = state.displayedItems
            when {
                state.isLoading -> Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(7) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ShimmerBox(modifier = Modifier.size(46.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                ShimmerBox(modifier = Modifier.fillMaxWidth(0.72f).height(14.dp))
                                ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(10.dp))
                            }
                        }
                    }
                }
                items.isEmpty() -> EmptyStateView(
                    icon = Icons.Rounded.FolderOpen,
                    title = if (state.searchQuery.isNotBlank()) "No matches" else "This folder is empty",
                    subtitle = if (state.searchQuery.isNotBlank()) "Try a different keyword."
                    else "Create a new folder or paste files here."
                )
                else -> AnimatedContent(targetState = state.viewMode, label = "browseViewMode") { mode ->
                    if (mode == ViewMode.LIST) {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(items, key = { it.id }) { item ->
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        when (value) {
                                            SwipeToDismissBoxValue.StartToEnd -> {
                                                viewModel.toggleFavorite(item)
                                                false
                                            }
                                            SwipeToDismissBoxValue.EndToStart -> {
                                                deleteConfirmTargets = listOf(item)
                                                false
                                            }
                                            SwipeToDismissBoxValue.Settled -> false
                                        }
                                    }
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = !state.selectionMode,
                                    enableDismissFromEndToStart = !state.selectionMode,
                                    backgroundContent = {
                                        val isFavSwipe = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (isFavSwipe) colors.warningOrange.copy(alpha = 0.2f)
                                                    else colors.destructiveRed.copy(alpha = 0.16f)
                                                )
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = if (isFavSwipe) Alignment.CenterStart else Alignment.CenterEnd
                                        ) {
                                            Icon(
                                                imageVector = if (isFavSwipe) Icons.Outlined.Star else Icons.Outlined.DeleteOutline,
                                                contentDescription = null,
                                                tint = if (isFavSwipe) colors.warningOrange else colors.destructiveRed
                                            )
                                        }
                                    }
                                ) {
                                    Surface(
                                        color = colors.cardSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        FileListRow(
                                            item = item,
                                            isSelected = item.id in state.selectedIds,
                                            selectionMode = state.selectionMode,
                                            onClick = {
                                                if (state.selectionMode) {
                                                    viewModel.toggleSelect(item)
                                                } else if (item.isDirectory) {
                                                    viewModel.openPath(item.path, isSaf = item.isSafUri)
                                                } else {
                                                    onOpenFile(item)
                                                }
                                            },
                                            onLongClick = {
                                                if (hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                                viewModel.toggleSelect(item)
                                            },
                                            onMoreClick = { menuItem = item }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 148.dp),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 140.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(items, key = { it.id }) { item ->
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

        // Create Folder FAB floating cleanly above bottom nav pill
        if (!state.selectionMode) {
            FloatingActionButton(
                onClick = { showCreateFolderDialog = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 104.dp)
            ) {
                Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Create folder")
            }
        }
    }

    // File Context Menu Bottom Sheet
    menuItem?.let { target ->
        ModalBottomSheet(onDismissRequest = { menuItem = null }) {
            Column(modifier = Modifier.padding(bottom = 28.dp)) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                HorizontalDivider(color = colors.subtleDivider)
                if (!target.isDirectory) {
                    ListItem(
                        headlineContent = { Text("Open with...") },
                        leadingContent = { Icon(Icons.Outlined.OpenInNew, null) },
                        modifier = Modifier.clickable {
                            menuItem = null
                            ExternalOpener.openWithExternalApp(context, target)?.let(viewModel::setError)
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Share") },
                        leadingContent = { Icon(Icons.Outlined.Share, null) },
                        modifier = Modifier.clickable {
                            menuItem = null
                            ExternalOpener.shareFiles(context, listOf(target))?.let(viewModel::setError)
                        }
                    )
                }
                ListItem(
                    headlineContent = { Text(if (target.isFavorite) "Remove from Favorites" else "Add to Favorites") },
                    leadingContent = { Icon(if (target.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline, null) },
                    modifier = Modifier.clickable { menuItem = null; viewModel.toggleFavorite(target) }
                )
                ListItem(
                    headlineContent = { Text("Rename") },
                    leadingContent = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                    modifier = Modifier.clickable { menuItem = null; renameTarget = target }
                )
                ListItem(
                    headlineContent = { Text("Copy") },
                    leadingContent = { Icon(Icons.Outlined.ContentCopy, null) },
                    modifier = Modifier.clickable { menuItem = null; viewModel.stageClipboard(listOf(target), ClipboardAction.COPY) }
                )
                ListItem(
                    headlineContent = { Text("Move") },
                    leadingContent = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) },
                    modifier = Modifier.clickable { menuItem = null; viewModel.stageClipboard(listOf(target), ClipboardAction.MOVE) }
                )
                if (!target.isSafUri) {
                    ListItem(
                        headlineContent = { Text("Compress...") },
                        leadingContent = { Icon(Icons.Outlined.FolderZip, null) },
                        modifier = Modifier.clickable { menuItem = null; compressTargets = listOf(target) }
                    )
                }
                ListItem(
                    headlineContent = { Text("Properties & SHA-256") },
                    leadingContent = { Icon(Icons.Outlined.Info, null) },
                    modifier = Modifier.clickable { menuItem = null; viewModel.showProperties(target) }
                )
                ListItem(
                    headlineContent = { Text("Delete / Move to Trash", color = colors.destructiveRed) },
                    leadingContent = { Icon(Icons.Outlined.DeleteOutline, null, tint = colors.destructiveRed) },
                    modifier = Modifier.clickable { menuItem = null; deleteConfirmTargets = listOf(target) }
                )
            }
        }
    }

    // Create Folder Dialog
    if (showCreateFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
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
                Button(onClick = {
                    viewModel.createFolder(name)
                    showCreateFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Rename Dialog
    renameTarget?.let { target ->
        var name by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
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
                Button(onClick = {
                    viewModel.renameItem(target, name)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Delete / Trash Confirm Dialog
    deleteConfirmTargets?.let { targets ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTargets = null },
            title = { Text("Delete ${targets.size} item(s)?") },
            text = { Text("You can move items to Trash to restore them later, or delete them permanently.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.moveToTrash(targets)
                    deleteConfirmTargets = null
                }) { Text("Move to Trash") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.deletePermanently(targets)
                        deleteConfirmTargets = null
                    }) { Text("Delete Forever", color = colors.destructiveRed) }
                    TextButton(onClick = { deleteConfirmTargets = null }) { Text("Cancel") }
                }
            }
        )
    }

    // Compress Archive Dialog
    compressTargets?.let { targets ->
        var archiveName by remember { mutableStateOf(if (targets.size == 1) targets.first().name.substringBeforeLast('.') else "Archive") }
        var selectedFormat by remember { mutableStateOf(ArchiveFormat.ZIP) }
        AlertDialog(
            onDismissRequest = { compressTargets = null },
            title = { Text("Compress ${targets.size} item(s)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Button(onClick = {
                    viewModel.compressItems(targets, archiveName, selectedFormat)
                    compressTargets = null
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { compressTargets = null }) { Text("Cancel") }
            }
        )
    }

    // Sort Sheet
    if (showSortSheet) {
        ModalBottomSheet(onDismissRequest = { showSortSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Sort Items", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))
                SortOption.entries.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.updateSort(opt, state.sortDirection) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = state.sortOption == opt, onClick = { viewModel.updateSort(opt, state.sortDirection) })
                        Text(opt.displayName, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = colors.subtleDivider)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SortDirection.entries.forEach { dir ->
                        val selected = state.sortDirection == dir
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else colors.elevatedPill,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    viewModel.updateSort(state.sortOption, dir)
                                    showSortSheet = false
                                }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = dir.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Properties & Checksum Sheet
    state.propertiesItem?.let { item ->
        ModalBottomSheet(onDismissRequest = { viewModel.dismissProperties() }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Properties", style = MaterialTheme.typography.titleLarge)
                PropertyRow("Name", item.name)
                PropertyRow("Path", item.path)
                PropertyRow("Type", if (item.isDirectory) "Folder" else item.mimeType)
                if (!item.isDirectory) {
                    PropertyRow("Extension", item.extension.uppercase().ifBlank { "None" })
                    PropertyRow("Size", "${FileFormatter.formatBytes(item.sizeBytes)} (${item.sizeBytes} bytes)")
                }
                PropertyRow("Modified", DateFormatterUtil.formatFullDate(item.lastModifiedMillis))
                if (!item.isDirectory && !item.isSafUri) {
                    HorizontalDivider(color = colors.subtleDivider, modifier = Modifier.padding(vertical = 4.dp))
                    Text("SHA-256 Checksum", style = MaterialTheme.typography.titleSmall, color = colors.secondaryLabel)
                    when {
                        state.propertiesHashLoading -> LinearProgressIndicator(
                            progress = { state.propertiesHashProgress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                        state.propertiesHash != null -> {
                            val digest = state.propertiesHash!!.hexDigest
                            Text(
                                text = digest,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.elevatedPill)
                                    .clickable {
                                        clipboardManager.setText(AnnotatedString(digest))
                                        onShowMessage("SHA-256 copied to clipboard.")
                                    }
                                    .padding(10.dp)
                            )
                        }
                        else -> Button(onClick = { viewModel.computeSha256(item) }) {
                            Text("Calculate SHA-256")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    val colors = LuxTheme.colors
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.secondaryLabel)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
