package com.luxfilemanager.feature.archive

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import com.luxfilemanager.core.ui.OperationProgressBanner
import com.luxfilemanager.core.util.ExternalOpener
import com.luxfilemanager.domain.model.ArchiveEntry
import com.luxfilemanager.domain.model.ArchiveFormat
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FileOperationProgress
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.repository.ArchiveRepository
import com.luxfilemanager.domain.usecase.FileFormatter
import com.luxfilemanager.domain.util.FileClassifier
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class ArchiveUiState(
    val archivePath: String = "",
    val format: ArchiveFormat = ArchiveFormat.UNKNOWN,
    val allEntries: List<ArchiveEntry> = emptyList(),
    val currentSubDir: String = "",
    val isLoading: Boolean = true,
    val progress: FileOperationProgress? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
) {
    val visibleEntries: List<ArchiveEntry>
        get() {
            val normCurrent = currentSubDir.trim('/')
            val folders = mutableSetOf<String>()
            val files = mutableListOf<ArchiveEntry>()
            for (entry in allEntries) {
                val p = entry.path.trim('/')
                if (p.isEmpty()) continue
                if (normCurrent.isNotEmpty() && !p.startsWith("$normCurrent/")) continue
                val remainder = if (normCurrent.isEmpty()) p else p.removePrefix("$normCurrent/")
                if (remainder.contains('/')) {
                    folders.add(remainder.substringBefore('/'))
                } else if (entry.isDirectory) {
                    folders.add(remainder)
                } else {
                    files.add(entry)
                }
            }
            val folderItems = folders.sorted().map { name ->
                val full = if (normCurrent.isEmpty()) name else "$normCurrent/$name"
                ArchiveEntry(name, full, normCurrent, true, 0L, 0L, 0L)
            }
            return folderItems + files.sortedBy { it.name.lowercase() }
        }
}

@HiltViewModel
class ArchiveViewModel @Inject constructor(
    private val archiveRepository: ArchiveRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArchiveUiState())
    val uiState: StateFlow<ArchiveUiState> = _uiState.asStateFlow()
    private var extractJob: Job? = null

    fun load(archivePath: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(archivePath = archivePath, isLoading = true, errorMessage = null, currentSubDir = "") }
            when (val res = archiveRepository.listEntries(archivePath)) {
                is OperationResult.Success -> _uiState.update {
                    it.copy(isLoading = false, format = res.data.first, allEntries = res.data.second)
                }
                is OperationResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun enterFolder(path: String) {
        _uiState.update { it.copy(currentSubDir = path.trim('/')) }
    }

    fun navigateUp(): Boolean {
        val current = _uiState.value.currentSubDir
        if (current.isEmpty()) return false
        val parent = current.substringBeforeLast('/', "")
        _uiState.update { it.copy(currentSubDir = parent) }
        return true
    }

    fun extractAll() {
        val archiveFile = File(_uiState.value.archivePath)
        val outDir = File(archiveFile.parentFile, archiveFile.nameWithoutExtension).absolutePath
        startExtract(outDir, null)
    }

    fun extractSingle(entry: ArchiveEntry) {
        val archiveFile = File(_uiState.value.archivePath)
        val outDir = File(archiveFile.parentFile, archiveFile.nameWithoutExtension).absolutePath
        startExtract(outDir, setOf(entry.path))
    }

    private fun startExtract(destDir: String, entryPaths: Set<String>?) {
        extractJob?.cancel()
        extractJob = viewModelScope.launch {
            archiveRepository.extractArchive(_uiState.value.archivePath, destDir, entryPaths)
                .collect { (prog, result) ->
                    _uiState.update { it.copy(progress = if (prog.isRunning) prog else null) }
                    when (result) {
                        is OperationResult.Success -> _uiState.update {
                            it.copy(
                                progress = null,
                                infoMessage = "Extracted ${result.data} file(s) to ${File(destDir).name}/"
                            )
                        }
                        is OperationResult.Error -> _uiState.update {
                            it.copy(progress = null, errorMessage = result.message)
                        }
                        null -> Unit
                    }
                }
        }
    }

    fun cancelExtract() {
        extractJob?.cancel()
        _uiState.update { it.copy(progress = null, infoMessage = "Extraction cancelled.") }
    }

    fun clearMessage() = _uiState.update { it.copy(infoMessage = null) }
}

@Composable
fun ArchiveViewerScreen(
    archivePath: String,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: ArchiveViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LuxTheme.colors
    val context = LocalContext.current
    val file = File(archivePath)

    LaunchedEffect(archivePath) { viewModel.load(archivePath) }
    LaunchedEffect(state.infoMessage) {
        state.infoMessage?.let { onShowMessage(it); viewModel.clearMessage() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (!viewModel.navigateUp()) onBack() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.format.displayName} • ${state.allEntries.size} entries • ${FileFormatter.formatBytes(file.length())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryLabel
                )
            }
            IconButton(onClick = {
                val item = FileItem(
                    id = archivePath,
                    name = file.name,
                    path = archivePath,
                    uriString = "",
                    parentPath = file.parent ?: "/",
                    isDirectory = false,
                    sizeBytes = file.length(),
                    lastModifiedMillis = file.lastModified(),
                    mimeType = FileClassifier.detectMimeType(file.name),
                    extension = file.extension,
                    category = FileClassifier.classifyCategory(file.name, false),
                    kind = FileClassifier.classifyKind(file.name, false)
                )
                ExternalOpener.openWithExternalApp(context, item)?.let(onShowMessage)
            }) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = "Open externally")
            }
        }

        if (state.errorMessage == null && !state.isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.currentSubDir.isEmpty()) "Root" else "/${state.currentSubDir}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = { viewModel.extractAll() }, shape = RoundedCornerShape(20.dp)) {
                    Icon(Icons.Outlined.Unarchive, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Extract All")
                }
            }
        }

        state.progress?.let {
            OperationProgressBanner(progress = it, onCancel = { viewModel.cancelExtract() })
        }

        when {
            state.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.errorMessage != null -> EmptyStateView(
                icon = Icons.Outlined.FolderZip,
                title = "Cannot browse archive",
                subtitle = state.errorMessage!!,
                actionLabel = "Open With External App",
                onAction = {
                    val item = FileItem(
                        id = archivePath,
                        name = file.name,
                        path = archivePath,
                        uriString = "",
                        parentPath = file.parent ?: "/",
                        isDirectory = false,
                        sizeBytes = file.length(),
                        lastModifiedMillis = file.lastModified(),
                        mimeType = FileClassifier.detectMimeType(file.name),
                        extension = file.extension,
                        category = FileClassifier.classifyCategory(file.name, false),
                        kind = FileClassifier.classifyKind(file.name, false)
                    )
                    ExternalOpener.openWithExternalApp(context, item)?.let(onShowMessage)
                }
            )
            state.visibleEntries.isEmpty() -> EmptyStateView(
                icon = Icons.Outlined.FolderZip,
                title = "Empty archive",
                subtitle = "No files were found inside this folder."
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.visibleEntries, key = { it.path }) { entry ->
                    LuxCard(
                        cornerRadius = 16.dp,
                        onClick = {
                            if (entry.isDirectory) viewModel.enterFolder(entry.path)
                            else viewModel.extractSingle(entry)
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        (if (entry.isDirectory) colors.folderBlue else colors.archivesSlate)
                                            .copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) colors.folderBlue else colors.archivesSlate,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = if (entry.isDirectory) "Folder"
                                else buildString {
                                    append(FileFormatter.formatBytes(entry.uncompressedSizeBytes))
                                    if (entry.compressedSizeBytes > 0L) {
                                        append(" • ${FileFormatter.formatBytes(entry.compressedSizeBytes)} packed")
                                    }
                                    if (entry.isEncrypted) append(" • Encrypted")
                                }
                                Text(text = meta, style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
                            }
                            if (!entry.isDirectory) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.elevatedPill,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.extractSingle(entry) }
                                ) {
                                    Text(
                                        text = "Extract",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
