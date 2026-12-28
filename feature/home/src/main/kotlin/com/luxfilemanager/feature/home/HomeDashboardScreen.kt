package com.luxfilemanager.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Usb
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.AnimatedStorageRing
import com.luxfilemanager.core.ui.FileListRow
import com.luxfilemanager.core.ui.LuxCard
import com.luxfilemanager.core.ui.ShimmerBox
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.StorageBreakdown
import com.luxfilemanager.domain.model.StorageVolume
import com.luxfilemanager.domain.model.StorageVolumeType
import com.luxfilemanager.domain.repository.MediaStoreRepository
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.repository.StorageRepository
import com.luxfilemanager.domain.usecase.FileFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val volumes: List<StorageVolume> = emptyList(),
    val selectedVolumeIndex: Int = 0,
    val breakdown: StorageBreakdown = StorageBreakdown(),
    val quickFolders: List<FileItem> = emptyList(),
    val recentFiles: List<FileItem> = emptyList(),
    val favorites: List<FileItem> = emptyList(),
    val errorMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val storageRepository: StorageRepository,
    private val mediaStoreRepository: MediaStoreRepository,
    private val metadataRepository: MetadataRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            metadataRepository.observeFavoriteItems().collectLatest { favs ->
                _uiState.update { it.copy(favorites = favs) }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val volumes = storageRepository.getStorageVolumes()
                val idx = _uiState.value.selectedVolumeIndex.coerceIn(0, (volumes.size - 1).coerceAtLeast(0))
                val primaryPath = volumes.getOrNull(idx)?.path ?: "/storage/emulated/0"
                val breakdown = storageRepository.getStorageBreakdown(primaryPath)
                val quick = storageRepository.getQuickAccessFolders()
                val recents = mediaStoreRepository.getRecentFiles(limit = 16)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        volumes = volumes,
                        selectedVolumeIndex = idx,
                        breakdown = breakdown,
                        quickFolders = quick,
                        recentFiles = recents
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.message ?: "Unable to load dashboard.")
                }
            }
        }
    }

    fun selectVolume(index: Int) {
        val vol = _uiState.value.volumes.getOrNull(index) ?: return
        _uiState.update { it.copy(selectedVolumeIndex = index) }
        viewModelScope.launch {
            val breakdown = storageRepository.getStorageBreakdown(vol.path)
            _uiState.update { it.copy(breakdown = breakdown) }
        }
    }

    fun toggleFavorite(item: FileItem) {
        viewModelScope.launch {
            metadataRepository.toggleFavorite(item)
            val updatedRecents = _uiState.value.recentFiles.map {
                if (it.path == item.path) it.copy(isFavorite = !it.isFavorite) else it
            }
            _uiState.update { it.copy(recentFiles = updatedRecents) }
        }
    }
}

@Composable
fun HomeDashboardScreen(
    onOpenFolder: (String) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onSeeAllRecents: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStorageAnalyzer: () -> Unit,
    onFileMenuClick: (FileItem) -> Unit,
    refreshTrigger: Int = 0,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LuxTheme.colors

    LaunchedEffect(refreshTrigger) {
        if (refreshTrigger > 0) viewModel.refresh()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Lux Files",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Local-first storage & media workspace",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryLabel
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = colors.cardSurface,
                        modifier = Modifier.size(40.dp)
                    ) {
                        IconButton(onClick = { viewModel.refresh() }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = colors.cardSurface,
                        modifier = Modifier.size(40.dp)
                    ) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Storage Volume Pills (when SD / OTG detected)
        if (state.volumes.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.volumes.size) { index ->
                        val vol = state.volumes[index]
                        val selected = index == state.selectedVolumeIndex
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else colors.cardSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { viewModel.selectVolume(index) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when (vol.volumeType) {
                                        StorageVolumeType.SD_CARD -> Icons.Rounded.SdStorage
                                        StorageVolumeType.USB_OTG -> Icons.Rounded.Usb
                                        else -> Icons.Rounded.Storage
                                    },
                                    contentDescription = null,
                                    tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = vol.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Storage Overview Card
        item {
            val activeVolume = state.volumes.getOrNull(state.selectedVolumeIndex)
            LuxCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 24.dp,
                onClick = onOpenStorageAnalyzer
            ) {
                if (state.isLoading && state.breakdown.totalBytes == 0L) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShimmerBox(modifier = Modifier.size(92.dp), cornerRadius = 46.dp)
                        Spacer(modifier = Modifier.width(18.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f).height(20.dp))
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f).height(14.dp))
                            ShimmerBox(modifier = Modifier.fillMaxWidth().height(10.dp))
                        }
                    }
                } else {
                    val breakdown = state.breakdown
                    val pct = (breakdown.usedFraction * 100).toInt()
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedStorageRing(
                                usedFraction = breakdown.usedFraction,
                                size = 94.dp,
                                strokeWidth = 10.dp,
                                label = "$pct%",
                                subLabel = "used"
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = activeVolume?.label ?: "Internal Storage",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Analyze",
                                        tint = colors.tertiaryLabel,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${FileFormatter.formatBytes(breakdown.usedBytes)} of ${FileFormatter.formatBytes(breakdown.totalBytes)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${FileFormatter.formatBytes(breakdown.freeBytes)} available",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryLabel
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                // Segmented breakdown bar
                                StorageSegmentedBar(breakdown = breakdown)
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LegendDot("Images", colors.imagesAmber, breakdown.statFor(FileCategory.IMAGES).sizeBytes)
                            LegendDot("Videos", colors.videosPurple, breakdown.statFor(FileCategory.VIDEOS).sizeBytes)
                            LegendDot("Audio", colors.audioRose, breakdown.statFor(FileCategory.AUDIO).sizeBytes)
                            LegendDot("Docs", colors.accentBlue, breakdown.statFor(FileCategory.DOCUMENTS).sizeBytes)
                        }
                    }
                }
            }
        }

        // Category Quick Chips Grid
        item {
            SectionTitle(title = "Categories", modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(modifier = Modifier.height(10.dp))
            val categoryItems = listOf(
                Triple(FileCategory.IMAGES, Icons.Outlined.Image, colors.imagesAmber),
                Triple(FileCategory.VIDEOS, Icons.Outlined.VideoFile, colors.videosPurple),
                Triple(FileCategory.AUDIO, Icons.Outlined.AudioFile, colors.audioRose),
                Triple(FileCategory.DOCUMENTS, Icons.Outlined.Description, colors.accentBlue),
                Triple(FileCategory.DOWNLOADS, Icons.Outlined.Download, colors.downloadsGreen),
                Triple(FileCategory.APKS, Icons.Outlined.Android, colors.apksTeal),
                Triple(FileCategory.ARCHIVES, Icons.Outlined.FolderZip, colors.archivesSlate)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(categoryItems) { (category, icon, tint) ->
                    val stat = state.breakdown.statFor(category)
                    CategoryDashboardPill(
                        label = category.displayName,
                        subtitle = "${stat.count} • ${FileFormatter.formatBytes(stat.sizeBytes)}",
                        icon = icon,
                        tint = tint,
                        onClick = { onOpenCategory(category) }
                    )
                }
            }
        }

        // Quick Access Folders
        if (state.quickFolders.isNotEmpty()) {
            item {
                SectionTitle(title = "Quick Access", modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.quickFolders.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { folder ->
                                LuxCard(
                                    modifier = Modifier.weight(1f),
                                    cornerRadius = 18.dp,
                                    onClick = { onOpenFolder(folder.path) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(colors.folderBlue.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Folder,
                                                contentDescription = null,
                                                tint = colors.folderBlue,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${folder.childCount} items",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryLabel
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Favorites Row
        item {
            AnimatedVisibility(visible = state.favorites.isNotEmpty()) {
                Column {
                    SectionTitle(
                        title = "Favorites",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.favorites.take(12), key = { it.path }) { fav ->
                            LuxCard(
                                modifier = Modifier.width(156.dp),
                                cornerRadius = 18.dp,
                                onClick = { if (fav.isDirectory) onOpenFolder(fav.path) else onOpenFile(fav) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = colors.warningOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = fav.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Files Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle(title = "Recent Files")
                Text(
                    text = "See All",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSeeAllRecents)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        item {
            LuxCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 22.dp
            ) {
                if (state.isLoading && state.recentFiles.isEmpty()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        repeat(4) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ShimmerBox(modifier = Modifier.size(46.dp), cornerRadius = 12.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f).height(14.dp))
                                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.4f).height(10.dp))
                                }
                            }
                        }
                    }
                } else if (state.recentFiles.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.errorMessage ?: "No recent files indexed yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryLabel
                        )
                    }
                } else {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        state.recentFiles.take(8).forEachIndexed { idx, file ->
                            FileListRow(
                                item = file,
                                isSelected = false,
                                selectionMode = false,
                                onClick = { onOpenFile(file) },
                                onLongClick = { onFileMenuClick(file) },
                                onMoreClick = { onFileMenuClick(file) }
                            )
                            if (idx < minOf(state.recentFiles.size, 8) - 1) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 70.dp, end = 16.dp)
                                        .height(0.6.dp)
                                        .background(colors.subtleDivider)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageSegmentedBar(breakdown: StorageBreakdown) {
    val colors = LuxTheme.colors
    val reduceMotion = LuxTheme.reduceMotion
    val total = breakdown.totalBytes.coerceAtLeast(1L).toFloat()
    val segments = listOf(
        colors.imagesAmber to (breakdown.statFor(FileCategory.IMAGES).sizeBytes / total),
        colors.videosPurple to (breakdown.statFor(FileCategory.VIDEOS).sizeBytes / total),
        colors.audioRose to (breakdown.statFor(FileCategory.AUDIO).sizeBytes / total),
        colors.accentBlue to (breakdown.statFor(FileCategory.DOCUMENTS).sizeBytes / total)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(colors.elevatedPill)
    ) {
        segments.forEach { (color, rawFrac) ->
            val animFrac by animateFloatAsState(
                targetValue = rawFrac.coerceIn(0f, 1f),
                animationSpec = tween(if (reduceMotion) 0 else 750, easing = FastOutSlowInEasing),
                label = "segBar"
            )
            if (animFrac > 0.004f) {
                Box(
                    modifier = Modifier
                        .weight(animFrac)
                        .height(8.dp)
                        .background(color)
                )
            }
        }
        val used = segments.sumOf { it.second.toDouble() }.toFloat().coerceIn(0f, 1f)
        val remainder = (1f - used).coerceAtLeast(0.01f)
        Spacer(modifier = Modifier.weight(remainder))
    }
}

@Composable
private fun LegendDot(label: String, color: Color, sizeBytes: Long) {
    val colors = LuxTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Column {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.secondaryLabel)
            Text(
                text = FileFormatter.formatBytes(sizeBytes),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CategoryDashboardPill(
    label: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = LuxTheme.colors
    LuxCard(
        modifier = Modifier.width(126.dp),
        cornerRadius = 20.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
    )
}
