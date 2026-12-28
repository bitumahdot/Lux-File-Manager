package com.luxfilemanager.feature.pdfviewer

import android.annotation.SuppressLint
import android.webkit.WebView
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.EmptyStateView
import com.luxfilemanager.core.ui.LuxCard
import com.luxfilemanager.core.util.ExternalOpener
import com.luxfilemanager.domain.model.DocumentPreview
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.repository.DocumentRepository
import com.luxfilemanager.domain.usecase.FileFormatter
import com.luxfilemanager.domain.util.FileClassifier
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class DocumentViewerUiState(
    val isLoading: Boolean = true,
    val preview: DocumentPreview? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class DocumentViewerViewModel @Inject constructor(
    private val documentRepository: DocumentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DocumentViewerUiState())
    val uiState: StateFlow<DocumentViewerUiState> = _uiState.asStateFlow()

    fun load(filePath: String, mimeType: String) {
        viewModelScope.launch {
            _uiState.update { DocumentViewerUiState(isLoading = true) }
            when (val res = documentRepository.loadPreview(filePath, mimeType)) {
                is OperationResult.Success -> _uiState.update {
                    DocumentViewerUiState(isLoading = false, preview = res.data)
                }
                is OperationResult.Error -> _uiState.update {
                    DocumentViewerUiState(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DocumentViewerScreen(
    filePath: String,
    mimeType: String,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: DocumentViewerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LuxTheme.colors
    val context = LocalContext.current
    val file = File(filePath)
    val fileItem = remember(filePath) {
        FileItem(
            id = filePath, name = file.name, path = filePath, uriString = "",
            parentPath = file.parent ?: "/", isDirectory = false, sizeBytes = file.length(),
            lastModifiedMillis = file.lastModified(), mimeType = mimeType.ifBlank { FileClassifier.detectMimeType(file.name) },
            extension = FileClassifier.extractExtension(file.name),
            category = FileClassifier.classifyCategory(file.name, false),
            kind = FileClassifier.classifyKind(file.name, false)
        )
    }

    LaunchedEffect(filePath) {
        viewModel.load(filePath, fileItem.mimeType)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.cardSurface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${fileItem.extension.uppercase().ifBlank { "FILE" }} • ${FileFormatter.formatBytes(file.length())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryLabel
                )
            }
            IconButton(onClick = { ExternalOpener.shareFiles(context, listOf(fileItem))?.let(onShowMessage) }) {
                Icon(Icons.Outlined.Share, contentDescription = "Share")
            }
            IconButton(onClick = { ExternalOpener.openWithExternalApp(context, fileItem)?.let(onShowMessage) }) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = "Open with")
            }
        }

        when {
            state.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.errorMessage != null -> EmptyStateView(
                icon = Icons.Outlined.Description,
                title = "Preview unavailable",
                subtitle = state.errorMessage!!,
                actionLabel = "Open With External App",
                onAction = { ExternalOpener.openWithExternalApp(context, fileItem)?.let(onShowMessage) }
            )
            else -> when (val p = state.preview) {
                is DocumentPreview.PlainText -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        if (p.truncated) TruncationBanner()
                        LuxCard(cornerRadius = 18.dp) {
                            Text(
                                text = p.content,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 20.sp
                                ),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is DocumentPreview.Code -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        Surface(shape = RoundedCornerShape(12.dp), color = colors.accentIndigo.copy(alpha = 0.14f)) {
                            Text(
                                text = "${p.language} • Formatted View",
                                color = colors.accentIndigo,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (p.truncated) TruncationBanner()
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF14161A),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = p.content,
                                color = Color(0xFFE5EAF2),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 19.sp
                                ),
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(16.dp)
                            )
                        }
                    }
                }
                is DocumentPreview.Markdown -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (p.truncated) item { TruncationBanner() }
                        items(p.content.lines()) { line ->
                            val trimmed = line.trim()
                            when {
                                trimmed.startsWith("# ") -> Text(
                                    trimmed.removePrefix("# "),
                                    style = MaterialTheme.typography.headlineMedium,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                trimmed.startsWith("## ") -> Text(
                                    trimmed.removePrefix("## "),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                                trimmed.startsWith("### ") -> Text(
                                    trimmed.removePrefix("### "),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                trimmed.startsWith("> ") -> Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                ) {
                                    Text(
                                        trimmed.removePrefix("> "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.secondaryLabel,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> Text(
                                    "• ${trimmed.drop(2)}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                                trimmed.isNotEmpty() -> Text(
                                    trimmed.replace("**", "").replace("`", ""),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
                is DocumentPreview.Csv -> {
                    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        if (p.truncated) TruncationBanner()
                        TableGrid(headers = p.headers, rows = p.rows)
                    }
                }
                is DocumentPreview.Html -> {
                    var showSource by remember { mutableStateOf(false) }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (!showSource) MaterialTheme.colorScheme.primary else colors.cardSurface,
                                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { showSource = false }
                            ) {
                                Text(
                                    "Offline Preview",
                                    color = if (!showSource) Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (showSource) MaterialTheme.colorScheme.primary else colors.cardSurface,
                                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { showSource = true }
                            ) {
                                Text(
                                    "Source",
                                    color = if (showSource) Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                        if (showSource) {
                            Text(
                                text = p.content,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp)
                            )
                        } else {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = false
                                        settings.allowFileAccess = false
                                        settings.blockNetworkLoads = true
                                        loadDataWithBaseURL(null, p.content, "text/html", "UTF-8", null)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                is DocumentPreview.Docx -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (p.truncated) item { TruncationBanner() }
                        items(p.blocks) { block ->
                            LuxCard(cornerRadius = 14.dp) {
                                Text(
                                    text = if (block.isListItem) "• ${block.text}" else block.text,
                                    style = if (block.isHeading) MaterialTheme.typography.titleLarge
                                    else MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.fillMaxWidth().padding(14.dp)
                                )
                            }
                        }
                    }
                }
                is DocumentPreview.Xlsx -> {
                    var sheetIdx by remember { mutableIntStateOf(0) }
                    val sheet = p.sheets.getOrNull(sheetIdx)
                    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(p.sheets) { idx, s ->
                                val selected = idx == sheetIdx
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else colors.cardSurface,
                                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { sheetIdx = idx }
                                ) {
                                    Text(
                                        s.name,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (sheet != null && sheet.rows.isNotEmpty()) {
                            TableGrid(headers = sheet.rows.first(), rows = sheet.rows.drop(1))
                        }
                    }
                }
                is DocumentPreview.Pptx -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(p.slides) { slide ->
                            LuxCard(cornerRadius = 20.dp) {
                                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                                    Text(
                                        "Slide ${slide.number}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    slide.lines.forEach { line ->
                                        Text(line, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 2.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                is DocumentPreview.Rtf -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        LuxCard(cornerRadius = 18.dp) {
                            Text(p.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
                is DocumentPreview.Apk -> {
                    val info = p.info
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            LuxCard(cornerRadius = 22.dp) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Android, null, tint = colors.apksTeal, modifier = Modifier.size(36.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(info.appName, style = MaterialTheme.typography.titleLarge)
                                            Text(info.packageName, style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
                                        }
                                    }
                                    HorizontalDivider(color = colors.subtleDivider, modifier = Modifier.padding(vertical = 6.dp))
                                    Text("Version: ${info.versionName} (${info.versionCode})")
                                    Text("SDK: min ${info.minSdk} • target ${info.targetSdk}")
                                    Text("Size: ${FileFormatter.formatBytes(info.fileSizeBytes)}")
                                    Text("DEX files: ${info.dexCount} • Entries: ${info.entryCount}")
                                    if (info.nativeAbis.isNotEmpty()) {
                                        Text("ABIs: ${info.nativeAbis.joinToString()}")
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { ExternalOpener.installApk(context, filePath)?.let(onShowMessage) },
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Install APK") }
                                }
                            }
                        }
                        if (info.permissions.isNotEmpty()) {
                            item {
                                LuxCard(cornerRadius = 20.dp) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Declared Permissions (${info.permissions.size})", style = MaterialTheme.typography.titleMedium)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        info.permissions.forEach { perm ->
                                            Text(
                                                perm.substringAfterLast('.'),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                modifier = Modifier.padding(vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is DocumentPreview.Aab -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                "Android App Bundle • ${p.info.totalEntries} entries",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        items(p.info.modules) { mod ->
                            LuxCard(cornerRadius = 16.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(mod.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                        Text("${mod.entryCount} entries", style = MaterialTheme.typography.bodySmall, color = colors.secondaryLabel)
                                    }
                                    Text(FileFormatter.formatBytes(mod.uncompressedBytes), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
                is DocumentPreview.Sqlite -> {
                    var tableIdx by remember { mutableIntStateOf(0) }
                    val table = p.tables.getOrNull(tableIdx)
                    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        Text(
                            "SQLite Read-Only • v${p.version} • Page ${p.pageSize} B • ${p.tables.size} table(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryLabel,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                        if (p.tables.isEmpty()) {
                            EmptyStateView(Icons.Outlined.Storage, "No user tables", "Database appears empty.")
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(p.tables) { idx, t ->
                                    val selected = idx == tableIdx
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else colors.cardSurface,
                                        modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { tableIdx = idx }
                                    ) {
                                        Text(
                                            "${t.name} (${t.rowCount})",
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            table?.let { TableGrid(headers = it.columns, rows = it.sampleRows) }
                        }
                    }
                }
                is DocumentPreview.Unsupported -> EmptyStateView(
                    icon = Icons.Outlined.Code,
                    title = "${p.extension} preview unsupported",
                    subtitle = p.reason,
                    actionLabel = "Open With External App",
                    onAction = { ExternalOpener.openWithExternalApp(context, fileItem)?.let(onShowMessage) }
                )
                null -> Unit
            }
        }
    }
}

@Composable
private fun TruncationBanner() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LuxTheme.colors.warningOrange.copy(alpha = 0.14f),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    ) {
        Text(
            "Preview truncated to keep memory usage low on all devices. Open externally to view full file.",
            style = MaterialTheme.typography.labelMedium,
            color = LuxTheme.colors.warningOrange,
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
private fun TableGrid(headers: List<String>, rows: List<List<String>>) {
    val colors = LuxTheme.colors
    LuxCard(cornerRadius = 16.dp) {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Row(modifier = Modifier.background(colors.elevatedPill)) {
                headers.forEach { h ->
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(136.dp).padding(10.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            LazyColumn {
                items(rows) { row ->
                    Row {
                        headers.indices.forEach { idx ->
                            Text(
                                text = row.getOrNull(idx).orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(136.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(color = colors.subtleDivider, thickness = 0.5.dp)
                }
            }
        }
    }
}
