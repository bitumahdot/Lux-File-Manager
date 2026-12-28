package com.luxfilemanager.feature.pdfviewer

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.luxfilemanager.core.theme.LuxDimens
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.LuxEmptyState
import com.luxfilemanager.core.ui.LuxIconCircleButton
import com.luxfilemanager.core.ui.LuxPillChip
import com.luxfilemanager.core.ui.LuxSkeletonList
import com.luxfilemanager.core.ui.LuxSurfaceCard
import com.luxfilemanager.core.ui.LuxTopBar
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
    val palette = LuxTheme.palette
    val context = LocalContext.current
    val file = remember(filePath) { File(filePath) }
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

    LaunchedEffect(filePath) { viewModel.load(filePath, fileItem.mimeType) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        LuxTopBar(
            title = file.name,
            subtitle = "${fileItem.extension.uppercase().ifBlank { "FILE" }}  ·  ${FileFormatter.formatBytes(file.length())}",
            onBack = onBack,
            actions = {
                LuxIconCircleButton(
                    icon = Icons.Outlined.Share,
                    contentDescription = "Share",
                    onClick = { ExternalOpener.shareFiles(context, listOf(fileItem))?.let(onShowMessage) },
                    size = 40.dp
                )
                LuxIconCircleButton(
                    icon = Icons.Outlined.OpenInNew,
                    contentDescription = "Open externally",
                    onClick = { ExternalOpener.openWithExternalApp(context, fileItem)?.let(onShowMessage) },
                    size = 40.dp
                )
            }
        )

        when {
            state.isLoading -> LuxSkeletonList(rows = 7)
            state.errorMessage != null -> LuxEmptyState(
                icon = Icons.Outlined.Description,
                title = "Preview unavailable",
                subtitle = state.errorMessage!!,
                actionLabel = "Open With External App",
                onAction = { ExternalOpener.openWithExternalApp(context, fileItem)?.let(onShowMessage) }
            )
            else -> when (val p = state.preview) {
                is DocumentPreview.PlainText -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(LuxDimens.ScreenHorizontal)
                ) {
                    if (p.truncated) TruncationPill()
                    LuxSurfaceCard(cornerRadius = 20.dp) {
                        Text(
                            text = p.content,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, lineHeight = 20.sp),
                            color = palette.inkPrimary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is DocumentPreview.Code -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(LuxDimens.ScreenHorizontal)
                ) {
                    Surface(shape = CircleShape, color = palette.accentSoft) {
                        Text(
                            "${p.language}  ·  Formatted",
                            color = palette.accent,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (p.truncated) TruncationPill()
                    Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFF141519), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = p.content,
                            color = Color(0xFFE5EAF2),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, lineHeight = 19.sp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(16.dp)
                        )
                    }
                }
                is DocumentPreview.Markdown -> LazyColumn(
                    contentPadding = PaddingValues(LuxDimens.ScreenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (p.truncated) item { TruncationPill() }
                    items(p.content.lines()) { line ->
                        val t = line.trim()
                        when {
                            t.startsWith("# ") -> Text(t.removePrefix("# "), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp))
                            t.startsWith("## ") -> Text(t.removePrefix("## "), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 6.dp))
                            t.startsWith("### ") -> Text(t.removePrefix("### "), style = MaterialTheme.typography.titleMedium)
                            t.startsWith("> ") -> Surface(shape = RoundedCornerShape(12.dp), color = palette.accentSoft) {
                                Text(t.removePrefix("> "), style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary, modifier = Modifier.padding(12.dp))
                            }
                            t.startsWith("- ") || t.startsWith("* ") -> Text("• ${t.drop(2)}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
                            t.isNotEmpty() -> Text(t.replace("**", "").replace("`", ""), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                is DocumentPreview.Csv -> Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    if (p.truncated) TruncationPill()
                    LuxDataTable(headers = p.headers, rows = p.rows)
                }
                is DocumentPreview.Html -> {
                    var showSource by remember { mutableStateOf(false) }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.padding(horizontal = LuxDimens.ScreenHorizontal, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LuxPillChip("Offline Preview", !showSource, { showSource = false })
                            LuxPillChip("Source", showSource, { showSource = true })
                        }
                        if (showSource) {
                            Text(
                                text = p.content,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(LuxDimens.ScreenHorizontal)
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
                is DocumentPreview.Docx -> LazyColumn(
                    contentPadding = PaddingValues(LuxDimens.ScreenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (p.truncated) item { TruncationPill() }
                    items(p.blocks) { block ->
                        LuxSurfaceCard(cornerRadius = 16.dp) {
                            Text(
                                text = if (block.isListItem) "• ${block.text}" else block.text,
                                style = if (block.isHeading) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.fillMaxWidth().padding(14.dp)
                            )
                        }
                    }
                }
                is DocumentPreview.Xlsx -> {
                    var sheetIdx by remember { mutableIntStateOf(0) }
                    val sheet = p.sheets.getOrNull(sheetIdx)
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(p.sheets) { idx, s ->
                                LuxPillChip(s.name, idx == sheetIdx, { sheetIdx = idx })
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (sheet != null && sheet.rows.isNotEmpty()) {
                            LuxDataTable(headers = sheet.rows.first(), rows = sheet.rows.drop(1))
                        }
                    }
                }
                is DocumentPreview.Pptx -> LazyColumn(
                    contentPadding = PaddingValues(LuxDimens.ScreenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(p.slides) { slide ->
                        LuxSurfaceCard(cornerRadius = 20.dp) {
                            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                                Text("Slide ${slide.number}", style = MaterialTheme.typography.labelLarge, color = palette.accent)
                                Spacer(modifier = Modifier.height(6.dp))
                                slide.lines.forEach { line ->
                                    Text(line, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
                is DocumentPreview.Rtf -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(LuxDimens.ScreenHorizontal)
                ) {
                    LuxSurfaceCard(cornerRadius = 20.dp) {
                        Text(p.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
                    }
                }
                is DocumentPreview.Apk -> {
                    val info = p.info
                    LazyColumn(
                        contentPadding = PaddingValues(LuxDimens.ScreenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            LuxSurfaceCard(cornerRadius = 22.dp) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Android, null, tint = palette.apksTint, modifier = Modifier.size(34.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(info.appName, style = MaterialTheme.typography.titleLarge)
                                            Text(info.packageName, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                                        }
                                    }
                                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(vertical = 6.dp))
                                    Text("Version: ${info.versionName} (${info.versionCode})")
                                    Text("SDK: min ${info.minSdk}  ·  target ${info.targetSdk}")
                                    Text("Size: ${FileFormatter.formatBytes(info.fileSizeBytes)}")
                                    Text("DEX: ${info.dexCount}  ·  Entries: ${info.entryCount}")
                                    if (info.nativeAbis.isNotEmpty()) Text("ABIs: ${info.nativeAbis.joinToString()}")
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { ExternalOpener.installApk(context, filePath)?.let(onShowMessage) },
                                        shape = CircleShape,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Install APK") }
                                }
                            }
                        }
                        if (info.permissions.isNotEmpty()) {
                            item {
                                LuxSurfaceCard(cornerRadius = 20.dp) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Permissions (${info.permissions.size})", style = MaterialTheme.typography.titleMedium)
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
                is DocumentPreview.Aab -> LazyColumn(
                    contentPadding = PaddingValues(LuxDimens.ScreenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            "App Bundle  ·  ${p.info.totalEntries} entries",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    items(p.info.modules) { mod ->
                        LuxSurfaceCard(cornerRadius = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(mod.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                    Text("${mod.entryCount} entries", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                                }
                                Text(FileFormatter.formatBytes(mod.uncompressedBytes), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                is DocumentPreview.Sqlite -> {
                    var tableIdx by remember { mutableIntStateOf(0) }
                    val table = p.tables.getOrNull(tableIdx)
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        Text(
                            "SQLite Read-Only  ·  v${p.version}  ·  ${p.tables.size} table(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                        if (p.tables.isEmpty()) {
                            LuxEmptyState(Icons.Outlined.Storage, "No user tables", "Database appears empty.")
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(p.tables) { idx, t ->
                                    LuxPillChip("${t.name} (${t.rowCount})", idx == tableIdx, { tableIdx = idx })
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            table?.let { LuxDataTable(headers = it.columns, rows = it.sampleRows) }
                        }
                    }
                }
                is DocumentPreview.Unsupported -> LuxEmptyState(
                    icon = Icons.Outlined.Code,
                    title = "${p.extension} preview unavailable",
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
private fun TruncationPill() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LuxTheme.palette.warning.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    ) {
        Text(
            "Preview truncated for low-RAM performance. Open externally to view full file.",
            style = MaterialTheme.typography.labelMedium,
            color = LuxTheme.palette.warning,
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
private fun LuxDataTable(headers: List<String>, rows: List<List<String>>) {
    val palette = LuxTheme.palette
    LuxSurfaceCard(cornerRadius = 18.dp) {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Row(modifier = Modifier.background(palette.surfaceMuted)) {
                headers.forEach { h ->
                    Text(
                        h,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkPrimary,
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
                                row.getOrNull(idx).orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkPrimary,
                                modifier = Modifier.width(136.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                }
            }
        }
    }
}
