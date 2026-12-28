package com.luxfilemanager.feature.tools

import android.net.Uri
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.luxfilemanager.core.theme.LuxDimens
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.LuxEmptyState
import com.luxfilemanager.core.ui.LuxPillChip
import com.luxfilemanager.core.ui.LuxSurfaceCard
import com.luxfilemanager.core.ui.LuxTopBar
import com.luxfilemanager.core.util.DateFormatterUtil
import com.luxfilemanager.domain.model.BookmarkItem
import com.luxfilemanager.domain.model.DuplicateGroup
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FolderSizeEntry
import com.luxfilemanager.domain.model.HashResult
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.model.TrashItem
import com.luxfilemanager.domain.repository.AnalyzerRepository
import com.luxfilemanager.domain.repository.FileRepository
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.usecase.FileFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject

enum class ActiveTool(val title: String) {
    HUB("Tools"),
    ANALYZER("Storage Analyzer"),
    LARGE_FILES("Large Files"),
    DUPLICATES("Duplicate Finder"),
    EMPTY_FOLDERS("Empty Folders"),
    TRASH("Recently Deleted"),
    CHECKSUM("Checksum Verifier"),
    BOOKMARKS("Bookmarks")
}

data class ToolsUiState(
    val activeTool: ActiveTool = ActiveTool.HUB,
    val isScanning: Boolean = false,
    val statusText: String = "",
    val folderSizes: List<FolderSizeEntry> = emptyList(),
    val largeFiles: List<FileItem> = emptyList(),
    val largeThresholdMb: Long = 50L,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val emptyFolders: List<FileItem> = emptyList(),
    val checksumResult: HashResult? = null,
    val checksumAlgorithm: String = "SHA-256",
    val checksumProgress: Float = 0f,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

@HiltViewModel
class ToolsViewModel @Inject constructor(
    private val analyzerRepository: AnalyzerRepository,
    private val fileRepository: FileRepository,
    private val metadataRepository: MetadataRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ToolsUiState())
    val uiState: StateFlow<ToolsUiState> = _uiState.asStateFlow()

    val trashItems: StateFlow<List<TrashItem>> = metadataRepository.observeTrashItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkItem>> = metadataRepository.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val rootPath: String
        get() = Environment.getExternalStorageDirectory().absolutePath

    fun openTool(tool: ActiveTool) {
        _uiState.update { it.copy(activeTool = tool, errorMessage = null) }
        when (tool) {
            ActiveTool.ANALYZER -> scanFolderSizes()
            ActiveTool.LARGE_FILES -> scanLargeFiles(_uiState.value.largeThresholdMb)
            ActiveTool.DUPLICATES -> scanDuplicates()
            ActiveTool.EMPTY_FOLDERS -> scanEmptyFolders()
            else -> Unit
        }
    }

    fun scanFolderSizes() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, statusText = "Analyzing folders...") }
            when (val res = analyzerRepository.analyzeFolderSizes(rootPath)) {
                is OperationResult.Success -> _uiState.update { it.copy(isScanning = false, folderSizes = res.data) }
                is OperationResult.Error -> _uiState.update { it.copy(isScanning = false, errorMessage = res.message) }
            }
        }
    }

    fun scanLargeFiles(thresholdMb: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, largeThresholdMb = thresholdMb, statusText = "Finding files > ${thresholdMb} MB...") }
            when (val res = analyzerRepository.findLargeFiles(rootPath, thresholdMb * 1024L * 1024L)) {
                is OperationResult.Success -> _uiState.update { it.copy(isScanning = false, largeFiles = res.data) }
                is OperationResult.Error -> _uiState.update { it.copy(isScanning = false, errorMessage = res.message) }
            }
        }
    }

    fun scanDuplicates() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, statusText = "Scanning file sizes...") }
            val res = analyzerRepository.findDuplicateFiles(rootPath, minSizeBytes = 1024L) { status ->
                _uiState.update { it.copy(statusText = status) }
            }
            when (res) {
                is OperationResult.Success -> _uiState.update { it.copy(isScanning = false, duplicateGroups = res.data) }
                is OperationResult.Error -> _uiState.update { it.copy(isScanning = false, errorMessage = res.message) }
            }
        }
    }

    fun scanEmptyFolders() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, statusText = "Finding empty folders...") }
            when (val res = analyzerRepository.findEmptyFolders(rootPath)) {
                is OperationResult.Success -> _uiState.update { it.copy(isScanning = false, emptyFolders = res.data) }
                is OperationResult.Error -> _uiState.update { it.copy(isScanning = false, errorMessage = res.message) }
            }
        }
    }

    fun moveFileToTrash(item: FileItem, onAfter: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = fileRepository.moveToTrash(listOf(item))) {
                is OperationResult.Success -> {
                    _uiState.update { it.copy(infoMessage = "Moved '${item.name}' to Trash.") }
                    onAfter()
                }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun deleteEmptyFolder(item: FileItem) {
        viewModelScope.launch {
            when (val res = fileRepository.deletePermanently(listOf(item))) {
                is OperationResult.Success -> _uiState.update { state ->
                    state.copy(
                        emptyFolders = state.emptyFolders.filterNot { it.path == item.path },
                        infoMessage = "Removed '${item.name}'."
                    )
                }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun restoreTrash(item: TrashItem) {
        viewModelScope.launch {
            when (val res = fileRepository.restoreFromTrash(item)) {
                is OperationResult.Success -> _uiState.update { it.copy(infoMessage = "Restored '${res.data.name}'.") }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun deleteTrashForever(item: TrashItem) {
        viewModelScope.launch {
            when (val res = fileRepository.deleteTrashItemPermanently(item)) {
                is OperationResult.Success -> _uiState.update { it.copy(infoMessage = "Deleted permanently.") }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            when (val res = fileRepository.emptyTrash()) {
                is OperationResult.Success -> _uiState.update { it.copy(infoMessage = "Emptied ${res.data} item(s).") }
                is OperationResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun removeBookmark(path: String) {
        viewModelScope.launch { metadataRepository.removeBookmark(path) }
    }

    fun setChecksumAlgorithm(alg: String) = _uiState.update { it.copy(checksumAlgorithm = alg) }

    fun hashUri(context: android.content.Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, checksumProgress = 0f, checksumResult = null) }
            val alg = _uiState.value.checksumAlgorithm
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val digest = MessageDigest.getInstance(alg)
                    var processed = 0L
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val buf = ByteArray(64 * 1024)
                        var read = input.read(buf)
                        while (read != -1) {
                            digest.update(buf, 0, read)
                            processed += read
                            read = input.read(buf)
                        }
                    } ?: error("Unable to read selected file.")
                    HashResult(alg, digest.digest().joinToString("") { "%02x".format(it) }, displayName, processed)
                }
            }
            res.onSuccess { hash ->
                _uiState.update { it.copy(isScanning = false, checksumResult = hash, checksumProgress = 1f) }
            }.onFailure { e ->
                _uiState.update { it.copy(isScanning = false, errorMessage = e.message ?: "Checksum failed.") }
            }
        }
    }

    fun clearMessages() = _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
}

private data class ToolEntrySpec(
    val tool: ActiveTool,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
fun ToolsScreen(
    initialTool: ActiveTool = ActiveTool.HUB,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: ToolsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val trashItems by viewModel.trashItems.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val palette = LuxTheme.palette
    val context = LocalContext.current

    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var expectedHash by remember { mutableStateOf("") }

    LaunchedEffect(initialTool) {
        if (initialTool != ActiveTool.HUB) viewModel.openTool(initialTool)
    }
    LaunchedEffect(state.errorMessage, state.infoMessage) {
        state.errorMessage?.let { onShowMessage(it); viewModel.clearMessages() }
        state.infoMessage?.let { onShowMessage(it); viewModel.clearMessages() }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.hashUri(context, uri, uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        if (state.activeTool != ActiveTool.HUB) {
            LuxTopBar(
                title = state.activeTool.title,
                onBack = { viewModel.openTool(ActiveTool.HUB) },
                actions = {
                    if (state.activeTool == ActiveTool.TRASH && trashItems.isNotEmpty()) {
                        TextButton(onClick = { showEmptyTrashConfirm = true }) {
                            Text("Empty", color = palette.danger)
                        }
                    }
                }
            )
        }

        when (state.activeTool) {
            ActiveTool.HUB -> {
                val cleanup = listOf(
                    ToolEntrySpec(ActiveTool.ANALYZER, "Storage Analyzer", "Largest folders & space share", Icons.Outlined.Analytics, palette.accent),
                    ToolEntrySpec(ActiveTool.LARGE_FILES, "Large Files", "Find big videos, APKs & downloads", Icons.Outlined.Storage, palette.imagesTint),
                    ToolEntrySpec(ActiveTool.DUPLICATES, "Duplicate Finder", "SHA-256 verified · manual cleanup", Icons.Outlined.FileCopy, palette.videosTint),
                    ToolEntrySpec(ActiveTool.EMPTY_FOLDERS, "Empty Folders", "Safely inspect & clear unused folders", Icons.Outlined.FolderOff, palette.archivesTint)
                )
                val utilities = listOf(
                    ToolEntrySpec(ActiveTool.TRASH, "Recently Deleted", "${trashItems.size} item(s) recoverable", Icons.Outlined.DeleteSweep, palette.danger),
                    ToolEntrySpec(ActiveTool.CHECKSUM, "Checksum Verifier", "SHA-256, SHA-1 & MD5 comparison", Icons.Outlined.Fingerprint, palette.apksTint),
                    ToolEntrySpec(ActiveTool.BOOKMARKS, "Bookmarks", "${bookmarks.size} saved shortcut(s)", Icons.Outlined.BookmarkBorder, palette.downloadsTint)
                )
                LazyColumn(
                    contentPadding = PaddingValues(
                        top = 16.dp,
                        start = LuxDimens.ScreenHorizontal,
                        end = LuxDimens.ScreenHorizontal,
                        bottom = LuxDimens.BottomNavClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                            Text(
                                "Tools",
                                style = MaterialTheme.typography.displaySmall,
                                color = palette.inkPrimary,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                "Diagnostics, safe cleanup & verification",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                    item {
                        Text(
                            "CLEANUP & INSIGHTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
                        )
                        GroupedToolCard(cleanup) { viewModel.openTool(it) }
                    }
                    item {
                        Text(
                            "UTILITIES",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
                        )
                        GroupedToolCard(utilities) { viewModel.openTool(it) }
                    }
                }
            }

            ActiveTool.ANALYZER -> {
                if (state.isScanning) ToolLoadingView(state.statusText)
                else if (state.folderSizes.isEmpty()) LuxEmptyState(
                    Icons.Outlined.Analytics,
                    "No storage data",
                    "Grant storage access in Settings to analyze folders."
                ) else LazyColumn(
                    contentPadding = PaddingValues(
                        start = LuxDimens.ScreenHorizontal,
                        end = LuxDimens.ScreenHorizontal,
                        bottom = LuxDimens.BottomNavClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.folderSizes, key = { it.path }) { entry ->
                        LuxSurfaceCard(cornerRadius = 18.dp, onClick = { if (File(entry.path).isDirectory) onOpenFolder(entry.path) }) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(entry.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(FileFormatter.formatBytes(entry.sizeBytes), style = MaterialTheme.typography.titleSmall, color = palette.accent)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { entry.percentageOfTotal },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                    color = palette.accent,
                                    trackColor = palette.surfaceMuted
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    "${entry.fileCount} files  ·  ${(entry.percentageOfTotal * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            ActiveTool.LARGE_FILES -> Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = LuxDimens.ScreenHorizontal, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(listOf(10L, 50L, 100L, 250L, 500L)) { mb ->
                        LuxPillChip("> $mb MB", state.largeThresholdMb == mb, { viewModel.scanLargeFiles(mb) })
                    }
                }
                if (state.isScanning) ToolLoadingView(state.statusText)
                else if (state.largeFiles.isEmpty()) LuxEmptyState(
                    Icons.Outlined.Storage,
                    "No large files",
                    "Nothing exceeds ${state.largeThresholdMb} MB."
                ) else LazyColumn(
                    contentPadding = PaddingValues(
                        start = LuxDimens.ScreenHorizontal,
                        end = LuxDimens.ScreenHorizontal,
                        top = 6.dp,
                        bottom = LuxDimens.BottomNavClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.largeFiles, key = { it.path }) { file ->
                        LuxSurfaceCard(cornerRadius = 18.dp, onClick = { onOpenFile(file) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${FileFormatter.formatBytes(file.sizeBytes)}  ·  ${file.parentPath}", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { viewModel.moveFileToTrash(file) { viewModel.scanLargeFiles(state.largeThresholdMb) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Move to Trash", tint = palette.danger)
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.DUPLICATES -> {
                if (state.isScanning) ToolLoadingView(state.statusText)
                else if (state.duplicateGroups.isEmpty()) LuxEmptyState(
                    Icons.Outlined.FileCopy,
                    "No duplicates found",
                    "Every scanned file has a unique SHA-256 hash."
                ) else LazyColumn(
                    contentPadding = PaddingValues(
                        start = LuxDimens.ScreenHorizontal,
                        end = LuxDimens.ScreenHorizontal,
                        bottom = LuxDimens.BottomNavClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        val wasted = state.duplicateGroups.sumOf { it.wastedBytes }
                        Text(
                            "${state.duplicateGroups.size} group(s)  ·  ${FileFormatter.formatBytes(wasted)} reclaimable. Files are never deleted automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    items(state.duplicateGroups, key = { it.sha256 }) { group ->
                        LuxSurfaceCard(cornerRadius = 20.dp) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "${group.files.size} copies  ·  ${FileFormatter.formatBytes(group.sizeBytes)} each",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.accent
                                )
                                Text(
                                    "SHA-256: ${group.sha256.take(18)}…",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = palette.inkSecondary
                                )
                                group.files.forEachIndexed { idx, file ->
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(if (idx == 0) "${file.name} (Newest)" else file.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(file.parentPath, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { viewModel.moveFileToTrash(file) { viewModel.scanDuplicates() } }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Move copy to Trash", tint = palette.danger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.EMPTY_FOLDERS -> {
                if (state.isScanning) ToolLoadingView(state.statusText)
                else if (state.emptyFolders.isEmpty()) LuxEmptyState(Icons.Outlined.FolderOff, "All clean", "No empty folders found.")
                else LazyColumn(
                    contentPadding = PaddingValues(
                        start = LuxDimens.ScreenHorizontal,
                        end = LuxDimens.ScreenHorizontal,
                        bottom = LuxDimens.BottomNavClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.emptyFolders, key = { it.path }) { folder ->
                        LuxSurfaceCard(cornerRadius = 18.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                                    Text(folder.path, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { viewModel.deleteEmptyFolder(folder) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete empty folder", tint = palette.danger)
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.TRASH -> {
                if (trashItems.isEmpty()) LuxEmptyState(
                    Icons.Outlined.DeleteSweep,
                    "Trash is empty",
                    "Items moved to Trash remain here until restored or emptied."
                ) else LazyColumn(
                    contentPadding = PaddingValues(
                        start = LuxDimens.ScreenHorizontal,
                        end = LuxDimens.ScreenHorizontal,
                        bottom = LuxDimens.BottomNavClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(trashItems, key = { it.id }) { item ->
                        LuxSurfaceCard(cornerRadius = 18.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.originalName, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${FileFormatter.formatBytes(item.sizeBytes)}  ·  ${DateFormatterUtil.formatRelativeDate(item.deletedAtMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                IconButton(onClick = { viewModel.restoreTrash(item) }) {
                                    Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = palette.success)
                                }
                                IconButton(onClick = { viewModel.deleteTrashForever(item) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete forever", tint = palette.danger)
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.CHECKSUM -> Column(
                modifier = Modifier.fillMaxSize().padding(LuxDimens.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SHA-256", "SHA-1", "MD5").forEach { alg ->
                        LuxPillChip(alg, state.checksumAlgorithm == alg, { viewModel.setChecksumAlgorithm(alg) })
                    }
                }
                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Pick File to Verify") }

                if (state.isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape))
                }

                state.checksumResult?.let { hash ->
                    LuxSurfaceCard(cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${hash.algorithm}  ·  ${hash.fileName}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                hash.hexDigest,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surfaceMuted)
                                    .padding(12.dp)
                            )
                            OutlinedTextField(
                                value = expectedHash,
                                onValueChange = { expectedHash = it },
                                label = { Text("Compare expected hash") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (expectedHash.isNotBlank()) {
                                val matches = expectedHash.trim().equals(hash.hexDigest, ignoreCase = true)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        if (matches) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                        null,
                                        tint = if (matches) palette.success else palette.danger
                                    )
                                    Text(
                                        if (matches) "Checksums match" else "Mismatch — file differs",
                                        color = if (matches) palette.success else palette.danger,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.BOOKMARKS -> {
                if (bookmarks.isEmpty()) LuxEmptyState(
                    Icons.Outlined.BookmarkBorder,
                    "No bookmarks yet",
                    "Open a folder in Browse → Options → Bookmark folder."
                ) else LazyColumn(
                    contentPadding = PaddingValues(
                        start = LuxDimens.ScreenHorizontal,
                        end = LuxDimens.ScreenHorizontal,
                        bottom = LuxDimens.BottomNavClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(bookmarks, key = { it.path }) { bm ->
                        LuxSurfaceCard(cornerRadius = 18.dp, onClick = { onOpenFolder(bm.path) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.name, style = MaterialTheme.typography.titleMedium)
                                    Text(bm.path, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { viewModel.removeBookmark(bm.path) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove bookmark", tint = palette.danger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmptyTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirm = false },
            containerColor = palette.surface,
            title = { Text("Empty Trash?") },
            text = { Text("All ${trashItems.size} item(s) will be permanently deleted.") },
            confirmButton = {
                Button(shape = CircleShape, onClick = { viewModel.emptyTrash(); showEmptyTrashConfirm = false }) {
                    Text("Empty Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GroupedToolCard(items: List<ToolEntrySpec>, onOpen: (ActiveTool) -> Unit) {
    val palette = LuxTheme.palette
    LuxSurfaceCard(cornerRadius = 22.dp) {
        Column {
            items.forEachIndexed { idx, card ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(card.tool) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(card.tint.copy(alpha = 0.11f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(card.icon, contentDescription = null, tint = card.tint, modifier = Modifier.size(21.dp))
                    }
                    Spacer(modifier = Modifier.width(13.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(card.title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        Text(card.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.inkTertiary, modifier = Modifier.size(18.dp))
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 69.dp, end = 16.dp),
                        thickness = 0.55.dp,
                        color = palette.hairline
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolLoadingView(status: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(38.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(strokeWidth = 2.5.dp, color = LuxTheme.palette.accent)
        Text(status.ifBlank { "Scanning..." }, style = MaterialTheme.typography.bodyMedium, color = LuxTheme.palette.inkSecondary)
    }
}
