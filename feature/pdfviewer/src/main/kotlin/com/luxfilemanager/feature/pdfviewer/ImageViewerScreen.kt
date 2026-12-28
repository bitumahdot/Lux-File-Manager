package com.luxfilemanager.feature.pdfviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luxfilemanager.core.util.DateFormatterUtil
import com.luxfilemanager.core.util.ExternalOpener
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.usecase.FileFormatter
import com.luxfilemanager.domain.util.FileClassifier
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageViewerScreen(
    filePath: String,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val file = File(filePath)
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showChrome by remember { mutableStateOf(true) }
    var showInfoSheet by remember { mutableStateOf(false) }

    val fileItem = remember(filePath) {
        FileItem(
            id = filePath,
            name = file.name,
            path = filePath,
            uriString = "",
            parentPath = file.parent ?: "/",
            isDirectory = false,
            sizeBytes = file.length(),
            lastModifiedMillis = file.lastModified(),
            mimeType = FileClassifier.detectMimeType(file.name),
            extension = FileClassifier.extractExtension(file.name),
            category = FileClassifier.classifyCategory(file.name, false),
            kind = FileClassifier.classifyKind(file.name, false)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { showChrome = !showChrome },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.6f
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val next = (scale * zoom).coerceIn(1f, 5f)
                    scale = next
                    offset = if (next > 1f) offset + pan else Offset.Zero
                }
            }
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(if (filePath.startsWith("content://")) filePath else file)
                .crossfade(true)
                .build(),
            contentDescription = file.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )

        if (showChrome) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    text = file.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showInfoSheet = true }) {
                    Icon(Icons.Outlined.Info, contentDescription = "Info", tint = Color.White)
                }
                IconButton(onClick = { ExternalOpener.shareFiles(context, listOf(fileItem))?.let(onShowMessage) }) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share", tint = Color.White)
                }
                IconButton(onClick = { ExternalOpener.openWithExternalApp(context, fileItem)?.let(onShowMessage) }) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = "Open with", tint = Color.White)
                }
            }
        }
    }

    if (showInfoSheet) {
        ModalBottomSheet(onDismissRequest = { showInfoSheet = false }) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Image Details", style = MaterialTheme.typography.titleLarge)
                Text("Name: ${file.name}")
                Text("Format: ${file.extension.uppercase()} (${fileItem.mimeType})")
                Text("Size: ${FileFormatter.formatBytes(file.length())}")
                Text("Modified: ${DateFormatterUtil.formatFullDate(file.lastModified())}")
                Text("Path: ${file.absolutePath}")
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
