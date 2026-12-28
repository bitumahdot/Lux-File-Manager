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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.luxfilemanager.core.theme.LuxDimens
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.LuxEmptyState
import com.luxfilemanager.core.ui.LuxIconCircleButton
import com.luxfilemanager.core.ui.LuxSkeletonList
import com.luxfilemanager.core.ui.LuxSurfaceCard
import com.luxfilemanager.core.ui.LuxTopBar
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
)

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

    fun enterFolder(path: String) = _uiState.update { it.copy(currentSubDir = path.trim('/')) }

    fun navigateUp(): Boolean {
        val current = _uiState.value.currentSubDir
        if (current.isEmpty()) return false
        _uiState.update { it.copy(currentSubDir = current.substringBeforeLast('/', "")) }
        return true
    }

    fun extractAll() {
        val f = File(_uiState.value.archivePath)
        startExtract(File(f.parentFile, f.nameWithoutExtension).absolutePath, null)
    }

    fun extractSingle(entry: ArchiveEntry) {
        val f = File(_uiState.value.archivePath)
        startExtract(File(f.parentFile, f.nameWithoutExtension).absolutePath, setOf(entry.path))
    }

    private fun startExtract(destDir: String, entryPaths: Set<String>?) {
        extractJob?.cancel()
        extractJob = viewModelScope.launch {
            archiveRepository.extractArchive(_uiState.value.archivePath, destDir, entryPaths)
                .collect { (prog, result) ->
                    _uiState.update { it.copy(progress = if (prog.isRunning) prog else null) }
                    when (result) {
                        is OperationResult.Success -> _uiState.update {
                            it.copy(progress = null, infoMessage = "Extracted ${result.data} file(s) to ${File(destDir).name}/")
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
    val palette = LuxTheme.palette
    val context = LocalContext.current
    val file = remember(archivePath) { File(archivePath) }
    val externalItem = remember(archivePath) {
        FileItem(
            id = archivePath, name = file.name, path = archivePath, uriString = "",
            parentPath = file.parent ?: "/", isDirectory = false, sizeBytes = file.length(),
            lastModifiedMillis = file.lastModified(), mimeType = FileClassifier.detectMimeType(file.name),
            extension = file.extension, category = FileClassifier.classifyCategory(file.name, false),
            kind = FileClassifier.classifyKind(file.name, false)
        )
    }

    LaunchedEffect(archivePath) { viewModel.load(archivePath) }
    LaunchedEffect(state.infoMessage) {
        state.infoMessage?.let { onShowMessage(it); viewModel.clearMessage() }
    }

    val visibleEntries = remember(state.allEntries, state.currentSubDir) {
        val normCurrent = state.currentSubDir.trim('/')
        val folders = sortedSetOf<String>()
        val files = mutableListOf<ArchiveEntry>()
        for (entry in state.allEntries) {
            val p = entry.path.trim('/')
            if (p.isEmpty()) continue
            if (normCurrent.isNotEmpty() && !p.startsWith("$normCurrent/")) continue
            val remainder = if (normCurrent.isEmpty()) p else p.removePrefix("$normCurrent/")
            if (remainder.contains('/')) folders.add(remainder.substringBefore('/'))
            else if (entry.isDirectory) folders.add(remainder)
            else files.add(entry)
        }
        folders.map { name ->
            val full = if (normCurrent.isEmpty()) name else "$normCurrent/$name"
            ArchiveEntry(name, full, normCurrent, true, 0L, 0L, 0L)
        } + files.sortedBy { it.name.lowercase() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        LuxTopBar(
            title = file.name,
            subtitle = "${state.format.displayName}  ·  ${state.allEntries.size} entries  ·  ${FileFormatter.formatBytes(file.length())}",
            onBack = { if (!viewModel.navigateUp()) onBack() },
            actions = {
                LuxIconCircleButton(
                    icon = Icons.Outlined.OpenInNew,
                    contentDescription = "Open externally",
                    onClick = { ExternalOpener.openWithExternalApp(context, externalItem)?.let(onShowMessage) },
                    size = 40.dp
                )
            }
        )

        if (state.errorMessage == null && !state.isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LuxDimens.ScreenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.currentSubDir.isEmpty()) "Archive Root" else "/${state.currentSubDir}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = { viewModel.extractAll() }, shape = CircleShape) {
                    Icon(Icons.Outlined.Unarchive, null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Extract All")
                }
            }
        }

        state.progress?.let {
            OperationProgressBanner(progress = it, onCancel = { viewModel.cancelExtract() })
        }

        when {
            state.isLoading -> LuxSkeletonList(rows = 7)
            state.errorMessage != null -> LuxEmptyState(
                icon = Icons.Outlined.FolderZip,
                title = "Cannot browse archive",
                subtitle = state.errorMessage!!,
                actionLabel = "Open With External App",
                onAction = { ExternalOpener.openWithExternalApp(context, externalItem)?.let(onShowMessage) }
            )
            visibleEntries.isEmpty() -> LuxEmptyState(
                icon = Icons.Outlined.FolderZip,
                title = "Empty archive folder",
                subtitle = "No files inside this directory."
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = LuxDimens.ScreenHorizontal, vertical = 8.dp)
            ) {
                item {
                    LuxSurfaceCard(cornerRadius = 22.dp) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            visibleEntries.forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (entry.isDirectory) viewModel.enterFolder(entry.path)
                                            else viewModel.extractSingle(entry)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(
                                                (if (entry.isDirectory) palette.folderTint else palette.archivesTint)
                                                    .copy(alpha = 0.11f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (entry.isDirectory) Icons.Outlined.Folder
                                            else Icons.AutoMirrored.Outlined.InsertDriveFile,
                                            contentDescription = null,
                                            tint = if (entry.isDirectory) palette.folderTint else palette.archivesTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            entry.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (entry.isDirectory) "Folder"
                                            else buildString {
                                                append(FileFormatter.formatBytes(entry.uncompressedSizeBytes))
                                                if (entry.compressedSizeBytes > 0L) append("  ·  ${FileFormatter.formatBytes(entry.compressedSizeBytes)} packed")
                                                if (entry.isEncrypted) append("  ·  Encrypted")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    if (!entry.isDirectory) {
                                        Surface(
                                            shape = CircleShape,
                                            color = palette.accentSoft,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { viewModel.extractSingle(entry) }
                                        ) {
                                            Text(
                                                "Extract",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accent,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                                if (idx < visibleEntries.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                        thickness = 0.55.dp,
                                        color = palette.hairline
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
