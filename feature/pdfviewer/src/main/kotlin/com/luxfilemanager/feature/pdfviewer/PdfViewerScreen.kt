package com.luxfilemanager.feature.pdfviewer

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.LuxEmptyState
import com.luxfilemanager.core.ui.LuxIconCircleButton
import com.luxfilemanager.core.ui.LuxTopBar
import com.luxfilemanager.core.util.ExternalOpener
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.util.FileClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfViewerScreen(
    filePath: String,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LuxTheme.palette
    val file = remember(filePath) { File(filePath) }
    val fileItem = remember(filePath) {
        FileItem(
            id = filePath, name = file.name, path = filePath, uriString = "",
            parentPath = file.parent ?: "/", isDirectory = false, sizeBytes = file.length(),
            lastModifiedMillis = file.lastModified(), mimeType = "application/pdf",
            extension = "pdf", category = FileClassifier.classifyCategory(file.name, false),
            kind = FileClassifier.classifyKind(file.name, false)
        )
    }

    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(0) }
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val rendererHolder = remember(filePath) {
        runCatching {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            fd to PdfRenderer(fd)
        }.onFailure { errorMsg = it.message ?: "Unable to open PDF (it may be password-protected or corrupted)." }
            .getOrNull()
    }

    val bitmapCache = remember(filePath) { LruCache<Int, Bitmap>(3) }

    DisposableEffect(rendererHolder) {
        pageCount = rendererHolder?.second?.pageCount ?: 0
        onDispose {
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
            bitmapCache.evictAll()
        }
    }

    LaunchedEffect(currentPage, rendererHolder) {
        val renderer = rendererHolder?.second ?: run { isLoading = false; return@LaunchedEffect }
        if (currentPage !in 0 until renderer.pageCount) return@LaunchedEffect
        scale = 1f
        offset = Offset.Zero
        bitmapCache.get(currentPage)?.let {
            currentBitmap = it
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        val bmp = withContext(Dispatchers.IO) {
            synchronized(renderer) {
                runCatching {
                    renderer.openPage(currentPage).use { page ->
                        val maxWidth = 1440
                        val ratio = maxWidth.toFloat() / page.width.coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(
                            maxWidth,
                            (page.height * ratio).toInt().coerceIn(200, 2800),
                            Bitmap.Config.ARGB_8888
                        )
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }.getOrNull()
            }
        }
        if (bmp != null) {
            bitmapCache.put(currentPage, bmp)
            currentBitmap = bmp
        } else {
            errorMsg = "Failed to render page ${currentPage + 1}."
        }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        LuxTopBar(
            title = file.name,
            subtitle = if (pageCount > 0) "Page ${currentPage + 1} of $pageCount" else "PDF Document",
            onBack = onBack,
            actions = {
                LuxIconCircleButton(
                    icon = Icons.Outlined.Share,
                    contentDescription = "Share PDF",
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

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF1F1F23))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                errorMsg != null -> LuxEmptyState(
                    icon = Icons.Outlined.PictureAsPdf,
                    title = "Cannot display PDF",
                    subtitle = errorMsg!!,
                    actionLabel = "Open Externally",
                    onAction = { ExternalOpener.openWithExternalApp(context, fileItem)?.let(onShowMessage) }
                )
                isLoading && currentBitmap == null -> CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                currentBitmap != null -> Image(
                    bitmap = currentBitmap!!.asImageBitmap(),
                    contentDescription = "PDF Page ${currentPage + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
        }

        if (pageCount > 1) {
            Surface(color = palette.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(enabled = currentPage > 0, onClick = { currentPage-- }) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous page")
                    }
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { currentPage = it.toInt().coerceIn(0, pageCount - 1) },
                        valueRange = 0f..(pageCount - 1).toFloat(),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(enabled = currentPage < pageCount - 1, onClick = { currentPage++ }) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next page")
                    }
                    Surface(shape = CircleShape, color = palette.surfaceMuted) {
                        Text(
                            "${currentPage + 1}/$pageCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
