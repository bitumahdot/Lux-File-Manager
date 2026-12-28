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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.luxfilemanager.core.ui.LuxCard
import com.luxfilemanager.core.util.DateFormatterUtil
import com.luxfilemanager.domain.model.BookmarkItem
import com.luxfilemanager.domain.model.DuplicateGroup
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FolderSizeEntry
import com.luxfilemanager.domain.model.HashResult
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.model.TrashItem
import com.luxfilemanager.domain.repository.AnalyzerRepository
import com.luxfilemanager.domain.repository.ChecksumRepository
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
    private val metadataRepository: MetadataRepository,
    private val checksumRepository: ChecksumRepository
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
            _uiState.update {
                it.copy(isScanning = true, largeThresholdMb = thresholdMb, statusText = "Finding files > ${thresholdMb} MB...")
            }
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
                is OperationResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            emptyFolders = state.emptyFolders.filterNot { it.path == item.path },
                            infoMessage = "Removed empty folder '${item.name}'."
                        )
                    }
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

    fun hashUri(context: android.content.Context, uri: Uri, displayName: String, sizeBytes: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, checksumProgress = 0f, checksumResult = null) }
            val alg = _uiState.value.checksumAlgorithm
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val digest = MessageDigest.getInstance(alg)
                    var processed = 0L
                    val total = sizeBytes.coerceAtLeast(1L)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val buf = ByteArray(64 * 1024)
                        var read = input.read(buf)
                        while (read != -1) {
                            digest.update(buf, 0, read)
                            processed += read
                            _uiState.update { it.copy(checksumProgress = (processed.toFloat() / total).coerceIn(0f, 1f)) }
                            read = input.read(buf)
                        }
                    } ?: error("Unable to open selected file stream.")
                    HashResult(alg, digest.digest().joinToString("") { "%02x".format(it) }, displayName, sizeBytes)
                }
            }
            res.onSuccess { hash ->
                _uiState.update { it.copy(isScanning = false, checksumResult = hash, checksumProgress = 1f) }
            }.onFailure { e ->
                _uiState.update { it.copy(isScanning = false, errorMessage = e.message ?: "Checksum failed.") }
            }
        }
    }

    fun hashLocalFile(path: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, checksumProgress = 0f, checksumResult = null) }
            when (val res = checksumRepository.calculateHash(path, _uiState.value.checksumAlgorithm) { p ->
                _uiState.update { it.copy(checksumProgress = p) }
            }) {
                is OperationResult.Success -> _uiState.update { it.copy(isScanning = false, checksumResult = res.data) }
                is OperationResult.Error -> _uiState.update { it.copy(isScanning = false, errorMessage = res.message) }
            }
        }
    }

    fun clearMessages() = _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
}

private data class ToolCardSpec(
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
    val colors = LuxTheme.colors
    val context = LocalContext.current

    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var expectedHash by remember { mutableStateOf("") }

    androidx.compose.runtime.LaunchedEffect(initialTool) {
        if (initialTool != ActiveTool.HUB) viewModel.openTool(initialTool)
    }
    androidx.compose.runtime.LaunchedEffect(state.errorMessage, state.infoMessage) {
        state.errorMessage?.let { onShowMessage(it); viewModel.clearMessages() }
        state.infoMessage?.let { onShowMessage(it); viewModel.clearMessages() }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val file = uri.lastPathSegment ?: "Selected file"
            viewModel.hashUri(context, uri, file, 1L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        if (state.activeTool != ActiveTool.HUB) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.openTool(ActiveTool.HUB) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(state.activeTool.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                if (state.activeTool == ActiveTool.TRASH && trashItems.isNotEmpty()) {
                    TextButton(onClick = { showEmptyTrashConfirm = true }) {
                        Text("Empty", color = colors.destructiveRed)
                    }
                }
            }
        }

        when (state.activeTool) {
            ActiveTool.HUB -> {
                val cards = listOf(
                    ToolCardSpec(ActiveTool.ANALYZER, "Storage Analyzer", "Inspect largest folders & usage share", Icons.Outlined.Analytics, colors.accentBlue),
                    ToolCardSpec(ActiveTool.LARGE_FILES, "Large Files", "Find big videos, APKs & downloads", Icons.Outlined.Storage, colors.imagesAmber),
                    ToolCardSpec(ActiveTool.DUPLICATES, "Duplicate Finder", "SHA-256 verified copies — manual cleanup only", Icons.Outlined.FileCopy, colors.videosPurple),
                    ToolCardSpec(ActiveTool.EMPTY_FOLDERS, "Empty Folders", "Clean leftover empty directories safely", Icons.Outlined.FolderOff, colors.archivesSlate),
                    ToolCardSpec(ActiveTool.TRASH, "Recently Deleted", "${trashItems.size} item(s) waiting in Trash", Icons.Outlined.DeleteSweep, colors.destructiveRed),
                    ToolCardSpec(ActiveTool.CHECKSUM, "Checksum Verifier", "Calculate & compare SHA-256, MD5, SHA-1", Icons.Outlined.Fingerprint, colors.apksTeal),
                    ToolCardSpec(ActiveTool.BOOKMARKS, "Bookmarks", "${bookmarks.size} saved folder shortcut(s)", Icons.Outlined.BookmarkBorder, colors.downloadsGreen)
                )
                LazyColumn(
                    contentPadding = PaddingValues(top = 14.dp, start = 16.dp, end = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                            Text("Tools", style = MaterialTheme.typography.displaySmall)
                            Text(
                                "Diagnostics, safe cleanup & verification utilities",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryLabel
                            )
                        }
                    }
                    items(cards) { card ->
                        LuxCard(cornerRadius = 22.dp, onClick = { viewModel.openTool(card.tool) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(card.tint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(card.icon, null, tint = card.tint, modifier = Modifier.size(24.dp))
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(card.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(card.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
                                }
                                Icon(Icons.Rounded.ChevronRight, null, tint = colors.tertiaryLabel)
                            }
                        }
                    }
                }
            }

            ActiveTool.ANALYZER -> {
                if (state.isScanning) LoadingBanner(state.statusText)
                else if (state.folderSizes.isEmpty()) EmptyStateView(Icons.Outlined.Analytics, "No data", "Grant storage access to analyze folder sizes.")
                else LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.folderSizes, key = { it.path }) { entry ->
                        LuxCard(cornerRadius = 18.dp, onClick = { if (File(entry.path).isDirectory) onOpenFolder(entry.path) }) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(entry.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(FileFormatter.formatBytes(entry.sizeBytes), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { entry.percentageOfTotal },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = colors.elevatedPill
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "${entry.fileCount} files • ${(entry.percentageOfTotal * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryLabel
                                )
                            }
                        }
                    }
                }
            }

            ActiveTool.LARGE_FILES -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf(10L, 50L, 100L, 250L, 500L)) { mb ->
                            val selected = state.largeThresholdMb == mb
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else colors.cardSurface,
                                modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable { viewModel.scanLargeFiles(mb) }
                            ) {
                                Text(
                                    "> ${mb} MB",
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    if (state.isScanning) LoadingBanner(state.statusText)
                    else if (state.largeFiles.isEmpty()) EmptyStateView(Icons.Outlined.Storage, "No large files", "No files exceed ${state.largeThresholdMb} MB.")
                    else LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.largeFiles, key = { it.path }) { file ->
                            LuxCard(cornerRadius = 16.dp, onClick = { onOpenFile(file) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${FileFormatter.formatBytes(file.sizeBytes)} • ${file.parentPath}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { viewModel.moveFileToTrash(file) { viewModel.scanLargeFiles(state.largeThresholdMb) } }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Move to Trash", tint = colors.destructiveRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.DUPLICATES -> {
                if (state.isScanning) LoadingBanner(state.statusText)
                else if (state.duplicateGroups.isEmpty()) EmptyStateView(
                    Icons.Outlined.FileCopy,
                    "No duplicates found",
                    "Every scanned file has a unique SHA-256 checksum."
                )
                else LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        val wasted = state.duplicateGroups.sumOf { it.wastedBytes }
                        Text(
                            "${state.duplicateGroups.size} group(s) • ${FileFormatter.formatBytes(wasted)} reclaimable. Review manually before deleting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryLabel,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    items(state.duplicateGroups, key = { it.sha256 }) { group ->
                        LuxCard(cornerRadius = 20.dp) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "${group.files.size} identical copies • ${FileFormatter.formatBytes(group.sizeBytes)} each",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "SHA-256: ${group.sha256.take(18)}…",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = colors.secondaryLabel
                                )
                                group.files.forEachIndexed { idx, file ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                if (idx == 0) "${file.name} (Newest)" else file.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(file.parentPath, style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { viewModel.moveFileToTrash(file) { viewModel.scanDuplicates() } }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Move copy to Trash", tint = colors.destructiveRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.EMPTY_FOLDERS -> {
                if (state.isScanning) LoadingBanner(state.statusText)
                else if (state.emptyFolders.isEmpty()) EmptyStateView(Icons.Outlined.FolderOff, "Clean!", "No empty folders detected.")
                else LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.emptyFolders, key = { it.path }) { folder ->
                        LuxCard(cornerRadius = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                                    Text(folder.path, style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { viewModel.deleteEmptyFolder(folder) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove empty folder", tint = colors.destructiveRed)
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.TRASH -> {
                if (trashItems.isEmpty()) EmptyStateView(
                    Icons.Outlined.DeleteSweep,
                    "Trash is empty",
                    "Deleted files appear here so you can restore them anytime."
                ) else LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(trashItems, key = { it.id }) { item ->
                        LuxCard(cornerRadius = 18.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.originalName, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${FileFormatter.formatBytes(item.sizeBytes)} • Deleted ${DateFormatterUtil.formatRelativeDate(item.deletedAtMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryLabel
                                    )
                                }
                                IconButton(onClick = { viewModel.restoreTrash(item) }) {
                                    Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = colors.successGreen)
                                }
                                IconButton(onClick = { viewModel.deleteTrashForever(item) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete permanently", tint = colors.destructiveRed)
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.CHECKSUM -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SHA-256", "SHA-1", "MD5").forEach { alg ->
                            val active = state.checksumAlgorithm == alg
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (active) MaterialTheme.colorScheme.primary else colors.cardSurface,
                                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { viewModel.setChecksumAlgorithm(alg) }
                            ) {
                                Text(
                                    alg,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Pick File to Verify") }

                    if (state.isScanning) {
                        LinearProgressIndicator(
                            progress = { state.checksumProgress },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }

                    state.checksumResult?.let { hash ->
                        LuxCard(cornerRadius = 18.dp) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${hash.algorithm} • ${hash.fileName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    hash.hexDigest,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.elevatedPill)
                                        .padding(12.dp)
                                )
                                OutlinedTextField(
                                    value = expectedHash,
                                    onValueChange = { expectedHash = it },
                                    label = { Text("Paste expected checksum to compare") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (expectedHash.isNotBlank()) {
                                    val matches = expectedHash.trim().equals(hash.hexDigest, ignoreCase = true)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            if (matches) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            null,
                                            tint = if (matches) colors.successGreen else colors.destructiveRed
                                        )
                                        Text(
                                            if (matches) "Checksums match!" else "Mismatch — file differs from expected hash.",
                                            color = if (matches) colors.successGreen else colors.destructiveRed,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ActiveTool.BOOKMARKS -> {
                if (bookmarks.isEmpty()) EmptyStateView(
                    Icons.Outlined.BookmarkBorder,
                    "No bookmarks yet",
                    "Open any folder in Browse → More → Bookmark folder."
                ) else LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(bookmarks, key = { it.path }) { bm ->
                        LuxCard(cornerRadius = 18.dp, onClick = { onOpenFolder(bm.path) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.name, style = MaterialTheme.typography.titleMedium)
                                    Text(bm.path, style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { viewModel.removeBookmark(bm.path) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove bookmark", tint = colors.destructiveRed)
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
            title = { Text("Empty Trash?") },
            text = { Text("All ${trashItems.size} item(s) in Trash will be permanently deleted. This cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.emptyTrash()
                    showEmptyTrashConfirm = false
                }) { Text("Empty Trash") }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LoadingBanner(status: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator()
        Text(status.ifBlank { "Scanning..." }, style = MaterialTheme.typography.bodyMedium, color = LuxTheme.colors.secondaryLabel)
    }
}
