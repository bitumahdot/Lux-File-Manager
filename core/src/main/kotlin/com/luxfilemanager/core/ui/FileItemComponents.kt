package com.luxfilemanager.core.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luxfilemanager.core.motion.luxPressScale
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.util.DateFormatterUtil
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FileKind
import com.luxfilemanager.domain.model.FileOperationProgress
import com.luxfilemanager.domain.usecase.FileFormatter
import java.io.File

private val ThumbShape = RoundedCornerShape(12.dp)
private val GridThumbShape = RoundedCornerShape(14.dp)
private val GridCardShape = RoundedCornerShape(18.dp)

@Composable
fun FileThumbnailBadge(
    item: FileItem,
    modifier: Modifier = Modifier,
    sizeDp: Int = 44
) {
    val (icon, tint) = fileKindIconAndColor(item.kind)
    val shouldLoadPreview = item.kind == FileKind.IMAGE || item.kind == FileKind.VIDEO
    val context = LocalContext.current

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(ThumbShape)
            .background(tint.copy(alpha = 0.11f)),
        contentAlignment = Alignment.Center
    ) {
        if (shouldLoadPreview) {
            val request = remember(item.uriString, item.path, sizeDp) {
                val data: Any = if (item.isSafUri || item.uriString.startsWith("content://")) {
                    item.uriString
                } else {
                    File(item.path)
                }
                ImageRequest.Builder(context)
                    .data(data)
                    .size(128)
                    .allowHardware(true)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (item.kind == FileKind.VIDEO) {
                Box(
                    modifier = Modifier
                        .size(19.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size((sizeDp * 0.50f).dp)
            )
        }
    }
}

/**
 * Ultra-fast list row with cached subtitle string, cached Coil ImageRequest,
 * zero per-row AnimatedVisibility, and GPU press scale feedback.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileListRow(
    item: FileItem,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LuxTheme.palette
    val compact = LuxTheme.compactMode
    val interaction = remember { MutableInteractionSource() }
    val subtitle = remember(item.id, item.sizeBytes, item.childCount, item.lastModifiedMillis, item.isDirectory) {
        buildString(40) {
            if (item.isDirectory) {
                append(if (item.childCount == 1) "1 item" else "${item.childCount} items")
            } else {
                append(FileFormatter.formatBytes(item.sizeBytes))
            }
            append("  ·  ")
            append(DateFormatterUtil.formatRelativeDate(item.lastModifiedMillis))
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isSelected) palette.accentSoft else Color.Transparent)
            .luxPressScale(interaction, pressedScale = 0.988f)
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(
                horizontal = 14.dp,
                vertical = if (compact) 8.dp else 11.dp
            )
            .semantics {
                contentDescription = "${item.name}, $subtitle"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) palette.accent else palette.inkTertiary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        FileThumbnailBadge(item = item, sizeDp = if (compact) 38 else 44)

        Spacer(modifier = Modifier.width(13.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        color = if (item.isHidden) palette.inkSecondary else palette.inkPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.isFavorite) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite",
                        tint = palette.warning,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!selectionMode) {
            IconButton(onClick = onMoreClick, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "Options for ${item.name}",
                    tint = palette.inkTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (item.isDirectory) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = palette.inkTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridCard(
    item: FileItem,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LuxTheme.palette
    val (icon, tint) = fileKindIconAndColor(item.kind)
    val showThumb = item.kind == FileKind.IMAGE || item.kind == FileKind.VIDEO
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val meta = remember(item.sizeBytes, item.childCount, item.isDirectory) {
        if (item.isDirectory) "${item.childCount} items" else FileFormatter.formatBytes(item.sizeBytes)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .luxPressScale(interaction, pressedScale = 0.965f)
            .clip(GridCardShape)
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = GridCardShape,
        color = if (isSelected) palette.accentSoft else palette.surface
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.04f)
                    .clip(GridThumbShape)
                    .background(tint.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                if (showThumb) {
                    val request = remember(item.uriString, item.path) {
                        val data: Any = if (item.isSafUri || item.uriString.startsWith("content://")) {
                            item.uriString
                        } else {
                            File(item.path)
                        }
                        ImageRequest.Builder(context)
                            .data(data)
                            .size(256)
                            .allowHardware(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (item.kind == FileKind.VIDEO) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(34.dp)
                    )
                }

                if (selectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) palette.accent else Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(22.dp)
                    )
                } else if (item.isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite",
                        tint = palette.warning,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(9.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun OperationProgressBanner(
    progress: FileOperationProgress,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LuxTheme.palette
    LuxSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        cornerRadius = 18.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = progress.operationLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.inkPrimary
                )
                Text(
                    text = if (progress.totalItems > 0) "${progress.completedItems}/${progress.totalItems}"
                    else "${(progress.progressFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
            }
            if (progress.currentFileName.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = progress.currentFileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.progressFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = palette.accent,
                trackColor = palette.surfaceMuted
            )
            if (onCancel != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.danger,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onCancel)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Shared, polished iOS-style file action bottom sheet used uniformly
 * across Home, Recents, Categories, and Favorites.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LuxFileActionSheet(
    item: FileItem,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRevealInFolder: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val palette = LuxTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 26.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FileThumbnailBadge(item = item, sizeDp = 46)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${if (item.isDirectory) "Folder" else FileFormatter.formatBytes(item.sizeBytes)}  ·  ${DateFormatterUtil.formatRelativeDate(item.lastModifiedMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.hairline, thickness = 0.7.dp)
            Spacer(modifier = Modifier.height(6.dp))

            SheetActionRow(Icons.Outlined.Info, if (item.isDirectory) "Open Folder" else "Open", palette.inkPrimary) {
                onDismiss(); onOpen()
            }
            if (!item.isDirectory) {
                SheetActionRow(Icons.Outlined.OpenInNew, "Open With...", palette.inkPrimary) {
                    onDismiss(); onOpenWith()
                }
                SheetActionRow(Icons.Outlined.Share, "Share", palette.inkPrimary) {
                    onDismiss(); onShare()
                }
            }
            SheetActionRow(
                if (item.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                if (item.isFavorite) "Remove from Favorites" else "Add to Favorites",
                if (item.isFavorite) palette.warning else palette.inkPrimary
            ) {
                onDismiss(); onToggleFavorite()
            }
            if (onRevealInFolder != null) {
                SheetActionRow(Icons.Outlined.OpenInNew, "Show in Folder", palette.inkPrimary) {
                    onDismiss(); onRevealInFolder()
                }
            }
            if (onDelete != null) {
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = palette.hairline, thickness = 0.7.dp)
                Spacer(modifier = Modifier.height(4.dp))
                SheetActionRow(Icons.Outlined.DeleteOutline, "Move to Trash", palette.danger) {
                    onDismiss(); onDelete()
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = tint
        )
    }
}
