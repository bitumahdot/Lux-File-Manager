package com.luxfilemanager.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxfilemanager.core.motion.LuxMotion
import com.luxfilemanager.core.motion.luxPressScale
import com.luxfilemanager.core.theme.LuxDimens
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.domain.model.FileKind

@Immutable
data class BottomNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

/**
 * High-refresh-rate (60/90/120 Hz) Floating Pill Bottom Navigation Bar.
 * Uses onSizeChanged + graphicsLayer translation (ZERO BoxWithConstraints subcomposition,
 * ZERO layout pass per frame, ZERO heavy shadow overdraw).
 */
@Composable
fun FloatingPillBottomBar(
    destinations: List<BottomNavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LuxTheme.palette
    val reduceMotion = LuxTheme.reduceMotion
    val hapticsEnabled = LuxTheme.hapticsEnabled
    val haptics = LocalHapticFeedback.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val count = destinations.size.coerceAtLeast(1)

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (reduceMotion) tween(0) else LuxMotion.PillSpring,
        label = "pillSlideIndex"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 12.dp)
            .height(60.dp)
            .border(0.5.dp, palette.navHairline, CircleShape),
        shape = CircleShape,
        color = palette.navSurface,
        shadowElevation = if (palette.isDark) 0.dp else 6.dp,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(4.dp)
                .onSizeChanged { trackWidthPx = it.width }
                .drawBehind {
                    val width = trackWidthPx.toFloat().takeIf { it > 0f } ?: size.width
                    val pillW = width / count
                    val x = pillW * animatedIndex
                    drawRoundRect(
                        color = palette.navIndicator,
                        topLeft = Offset(x, 0f),
                        size = Size(pillW, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEachIndexed { index, dest ->
                    val isSelected = index == selectedIndex
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) palette.accent else palette.inkSecondary,
                        animationSpec = tween(if (reduceMotion) 0 else LuxMotion.TAB_FADE_MS),
                        label = "navItemTint"
                    )
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .luxPressScale(interaction, pressedScale = 0.93f)
                            .semantics {
                                role = Role.Tab
                                selected = isSelected
                                contentDescription = dest.label
                            }
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) {
                                if (!isSelected && hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelect(index)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            color = tint,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean Aura Minimal flat-tonal surface card.
 * Zero borders and zero offscreen shadow passes inside scrolling lists for silky 90/120 FPS.
 */
@Composable
fun LuxSurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LuxDimens.CardRadius,
    containerColor: Color = LuxTheme.palette.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val interaction = remember { MutableInteractionSource() }
    val clickableMod = if (onClick != null) {
        Modifier
            .luxPressScale(interaction, pressedScale = 0.982f)
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick
            )
    } else Modifier

    Surface(
        modifier = modifier.then(clickableMod),
        shape = shape,
        color = containerColor,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        content()
    }
}

/** Compact circular icon button pill for consistent top headers. */
@Composable
fun LuxIconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LuxTheme.palette.inkPrimary,
    containerColor: Color = LuxTheme.palette.surface,
    size: Dp = 42.dp
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .size(size)
            .luxPressScale(interaction, pressedScale = 0.91f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick
            ),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Standardized push-screen top bar with clean back button and editorial title. */
@Composable
fun LuxTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    val palette = LuxTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            LuxIconCircleButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                size = 40.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            actions()
        }
    }
}

/** Quiet editorial section label. */
@Composable
fun LuxSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LuxTheme.palette
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = palette.inkPrimary,
            modifier = Modifier.semantics { heading() }
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun LuxPillSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search files and folders",
    modifier: Modifier = Modifier,
    onClear: () -> Unit = { onQueryChange("") }
) {
    val palette = LuxTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(palette.surfaceMuted)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = palette.inkSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = palette.inkSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.inkPrimary),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = onClear, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

/**
 * Clean solid-stroke storage ring (zero Brush allocation per animation frame).
 */
@Composable
fun LuxStorageRing(
    usedFraction: Float,
    label: String,
    subLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    strokeWidth: Dp = 8.dp
) {
    val palette = LuxTheme.palette
    val reduceMotion = LuxTheme.reduceMotion
    val animatedSweep by animateFloatAsState(
        targetValue = usedFraction.coerceIn(0f, 1f) * 360f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 650,
            easing = FastOutSlowInEasing
        ),
        label = "ringSweep"
    )
    val trackColor = palette.surfaceMuted
    val arcColor = when {
        usedFraction >= 0.90f -> palette.danger
        usedFraction >= 0.78f -> palette.warning
        else -> palette.accent
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = stroke
            )
            if (animatedSweep > 0.5f) {
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = stroke
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.inkPrimary
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary
            )
        }
    }
}

/**
 * Lightweight GPU-alpha pulsing skeleton block (zero shader/Brush allocation per frame).
 */
@Composable
fun LuxSkeleton(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp
) {
    val palette = LuxTheme.palette
    val reduceMotion = LuxTheme.reduceMotion
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    if (reduceMotion) {
        Box(modifier = modifier.clip(shape).background(palette.skeleton))
        return
    }
    val transition = rememberInfiniteTransition(label = "skeletonAlpha")
    val alpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    Box(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(palette.skeleton)
    )
}

@Composable
fun LuxSkeletonList(rows: Int = 5, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(rows) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LuxSkeleton(modifier = Modifier.size(44.dp), cornerRadius = 12.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    LuxSkeleton(modifier = Modifier.fillMaxWidth(0.62f).height(13.dp), cornerRadius = 6.dp)
                    LuxSkeleton(modifier = Modifier.fillMaxWidth(0.38f).height(10.dp), cornerRadius = 5.dp)
                }
            }
        }
    }
}

@Composable
fun fileKindIconAndColor(kind: FileKind): Pair<ImageVector, Color> {
    val p = LuxTheme.palette
    return when (kind) {
        FileKind.FOLDER -> Icons.Outlined.Folder to p.folderTint
        FileKind.IMAGE -> Icons.Outlined.Image to p.imagesTint
        FileKind.VIDEO -> Icons.Outlined.VideoFile to p.videosTint
        FileKind.AUDIO -> Icons.Outlined.AudioFile to p.audioTint
        FileKind.PDF -> Icons.Outlined.PictureAsPdf to p.danger
        FileKind.DOCX, FileKind.RTF, FileKind.TEXT, FileKind.MARKDOWN, FileKind.LOG ->
            Icons.Outlined.Description to p.docsTint
        FileKind.XLSX, FileKind.CSV -> Icons.Outlined.TableChart to p.downloadsTint
        FileKind.PPTX -> Icons.Outlined.Slideshow to p.warning
        FileKind.HTML, FileKind.XML, FileKind.JSON, FileKind.SQL ->
            Icons.Outlined.Code to p.videosTint
        FileKind.ARCHIVE, FileKind.JAR -> Icons.Outlined.FolderZip to p.archivesTint
        FileKind.APK, FileKind.AAB -> Icons.Outlined.Android to p.apksTint
        FileKind.DATABASE -> Icons.Outlined.Storage to p.accent
        FileKind.UNKNOWN -> Icons.AutoMirrored.Outlined.InsertDriveFile to p.inkSecondary
    }
}

@Composable
fun LuxEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LuxTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 52.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(palette.surfaceMuted),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.inkSecondary,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.inkPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            val interaction = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = palette.accent,
                modifier = Modifier
                    .luxPressScale(interaction)
                    .clip(CircleShape)
                    .clickable(interactionSource = interaction, indication = null, onClick = onAction)
            ) {
                Text(
                    text = actionLabel,
                    color = palette.accentOn,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
fun LuxPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val palette = LuxTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.surface,
        animationSpec = tween(if (LuxTheme.reduceMotion) 0 else 150),
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) palette.accentOn else palette.inkPrimary,
        animationSpec = tween(if (LuxTheme.reduceMotion) 0 else 150),
        label = "chipFg"
    )
    Surface(
        modifier = modifier
            .height(36.dp)
            .luxPressScale(interaction, pressedScale = 0.94f)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = CircleShape,
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) fg else palette.accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}
