package com.luxfilemanager.feature.home

import androidx.compose.foundation.background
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.luxfilemanager.core.theme.LuxDimens
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.FileListRow
import com.luxfilemanager.core.ui.LuxIconCircleButton
import com.luxfilemanager.core.ui.LuxPillChip
import com.luxfilemanager.core.ui.LuxSectionLabel
import com.luxfilemanager.core.ui.LuxSkeleton
import com.luxfilemanager.core.ui.LuxSkeletonList
import com.luxfilemanager.core.ui.LuxStorageRing
import com.luxfilemanager.core.ui.LuxSurfaceCard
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
                val favPaths = favs.mapTo(HashSet(favs.size)) { it.path }
                _uiState.update { state ->
                    state.copy(
                        favorites = favs,
                        recentFiles = state.recentFiles.map { it.copy(isFavorite = it.path in favPaths) }
                    )
                }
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
                val recents = mediaStoreRepository.getRecentFiles(limit = 12)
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
                    it.copy(isLoading = false, errorMessage = e.message ?: "Unable to load storage summary.")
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
    val palette = LuxTheme.palette

    LaunchedEffect(refreshTrigger) {
        if (refreshTrigger > 0) viewModel.refresh()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
        contentPadding = PaddingValues(top = 12.dp, bottom = LuxDimens.BottomNavClearance),
        verticalArrangement = Arrangement.spacedBy(LuxDimens.SectionGap)
    ) {
        // Editorial Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LuxDimens.ScreenHorizontal, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Lux Files",
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.inkPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Private on-device storage",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LuxIconCircleButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Refresh storage",
                        onClick = { viewModel.refresh() }
                    )
                    LuxIconCircleButton(
                        icon = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings
                    )
                }
            }
        }

        // Volume Switcher (only shown if multiple volumes exist)
        if (state.volumes.size > 1) {
            item(key = "volumes") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = LuxDimens.ScreenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(state.volumes, key = { _, v -> v.id }) { idx, vol ->
                        LuxPillChip(
                            label = vol.label,
                            selected = idx == state.selectedVolumeIndex,
                            leadingIcon = when (vol.volumeType) {
                                StorageVolumeType.SD_CARD -> Icons.Rounded.SdStorage
                                StorageVolumeType.USB_OTG -> Icons.Rounded.Usb
                                else -> Icons.Rounded.Storage
                            },
                            onClick = { viewModel.selectVolume(idx) }
                        )
                    }
                }
            }
        }

        // Hero Storage Card
        item(key = "storage_card") {
            val activeVolume = state.volumes.getOrNull(state.selectedVolumeIndex)
            LuxSurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LuxDimens.ScreenHorizontal),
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
                        LuxSkeleton(modifier = Modifier.size(84.dp), cornerRadius = 42.dp)
                        Spacer(modifier = Modifier.width(18.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            LuxSkeleton(modifier = Modifier.fillMaxWidth(0.6f).height(18.dp))
                            LuxSkeleton(modifier = Modifier.fillMaxWidth(0.45f).height(12.dp))
                            LuxSkeleton(modifier = Modifier.fillMaxWidth().height(6.dp))
                        }
                    }
                } else {
                    val bd = state.breakdown
                    val pct = (bd.usedFraction * 100).toInt()
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LuxStorageRing(
                                usedFraction = bd.usedFraction,
                                label = "$pct%",
                                subLabel = "used",
                                size = 84.dp,
                                strokeWidth = 8.dp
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
                                        color = palette.inkPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Open storage analyzer",
                                        tint = palette.inkTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${FileFormatter.formatBytes(bd.usedBytes)} of ${FileFormatter.formatBytes(bd.totalBytes)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${FileFormatter.formatBytes(bd.freeBytes)} available",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                CleanSegmentedUsageBar(breakdown = bd)
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = palette.hairline, thickness = 0.6.dp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StorageStatItem("Images", palette.imagesTint, bd.statFor(FileCategory.IMAGES).sizeBytes)
                            StorageStatItem("Videos", palette.videosTint, bd.statFor(FileCategory.VIDEOS).sizeBytes)
                            StorageStatItem("Audio", palette.audioTint, bd.statFor(FileCategory.AUDIO).sizeBytes)
                            StorageStatItem("Docs", palette.docsTint, bd.statFor(FileCategory.DOCUMENTS).sizeBytes)
                        }
                    }
                }
            }
        }

        // Category Horizontal Pills
        item(key = "categories_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxSectionLabel(
                    text = "Library",
                    modifier = Modifier.padding(horizontal = LuxDimens.ScreenHorizontal)
                )
                val entries = remember(palette) {
                    listOf(
                        Triple(FileCategory.IMAGES, Icons.Outlined.Image, palette.imagesTint),
                        Triple(FileCategory.VIDEOS, Icons.Outlined.VideoFile, palette.videosTint),
                        Triple(FileCategory.AUDIO, Icons.Outlined.AudioFile, palette.audioTint),
                        Triple(FileCategory.DOCUMENTS, Icons.Outlined.Description, palette.docsTint),
                        Triple(FileCategory.DOWNLOADS, Icons.Outlined.Download, palette.downloadsTint),
                        Triple(FileCategory.APKS, Icons.Outlined.Android, palette.apksTint),
                        Triple(FileCategory.ARCHIVES, Icons.Outlined.FolderZip, palette.archivesTint)
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = LuxDimens.ScreenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(entries, key = { it.first.name }) { (category, icon, tint) ->
                        val stat = state.breakdown.statFor(category)
                        LibraryTileCard(
                            label = category.displayName,
                            countText = "${stat.count} items",
                            icon = icon,
                            tint = tint,
                            onClick = { onOpenCategory(category) }
                        )
                    }
                }
            }
        }

        // Quick Access 2-Column Grid
        if (state.quickFolders.isNotEmpty()) {
            item(key = "quick_access") {
                Column(
                    modifier = Modifier.padding(horizontal = LuxDimens.ScreenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuxSectionLabel(text = "Quick Access")
                    state.quickFolders.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { folder ->
                                LuxSurfaceCard(
                                    modifier = Modifier.weight(1f),
                                    cornerRadius = 18.dp,
                                    onClick = { onOpenFolder(folder.path) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(palette.accentSoft),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Folder,
                                                contentDescription = null,
                                                tint = palette.folderTint,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${folder.childCount} items",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.inkSecondary
                                            )
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Favorites Strip
        if (state.favorites.isNotEmpty()) {
            item(key = "favorites") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LuxSectionLabel(
                        text = "Favorites",
                        modifier = Modifier.padding(horizontal = LuxDimens.ScreenHorizontal)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = LuxDimens.ScreenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.favorites.take(12), key = { it.path }) { fav ->
                            LuxSurfaceCard(
                                modifier = Modifier.width(154.dp),
                                cornerRadius = 18.dp,
                                onClick = { if (fav.isDirectory) onOpenFolder(fav.path) else onOpenFile(fav) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = palette.warning,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = fav.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.inkPrimary,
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

        // Recent Files Grouped Card
        item(key = "recents") {
            Column(
                modifier = Modifier.padding(horizontal = LuxDimens.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LuxSectionLabel(
                    text = "Recents",
                    actionLabel = "See All",
                    onAction = onSeeAllRecents
                )
                LuxSurfaceCard(cornerRadius = 22.dp) {
                    when {
                        state.isLoading && state.recentFiles.isEmpty() -> LuxSkeletonList(rows = 4)
                        state.recentFiles.isEmpty() -> Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = state.errorMessage ?: "No recent files indexed yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                        else -> {
                            val shown = state.recentFiles.take(8)
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                shown.forEachIndexed { idx, file ->
                                    FileListRow(
                                        item = file,
                                        isSelected = false,
                                        selectionMode = false,
                                        onClick = { onOpenFile(file) },
                                        onLongClick = { onFileMenuClick(file) },
                                        onMoreClick = { onFileMenuClick(file) }
                                    )
                                    if (idx < shown.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 71.dp, end = 16.dp),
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
}

@Composable
private fun CleanSegmentedUsageBar(breakdown: StorageBreakdown) {
    val palette = LuxTheme.palette
    val total = breakdown.totalBytes.coerceAtLeast(1L).toFloat()
    val imgF = (breakdown.statFor(FileCategory.IMAGES).sizeBytes / total).coerceIn(0f, 1f)
    val vidF = (breakdown.statFor(FileCategory.VIDEOS).sizeBytes / total).coerceIn(0f, 1f)
    val audF = (breakdown.statFor(FileCategory.AUDIO).sizeBytes / total).coerceIn(0f, 1f)
    val docF = (breakdown.statFor(FileCategory.DOCUMENTS).sizeBytes / total).coerceIn(0f, 1f)
    val restF = (1f - (imgF + vidF + audF + docF)).coerceAtLeast(0.01f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(palette.surfaceMuted),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (imgF > 0.005f) Box(Modifier.weight(imgF).height(6.dp).background(palette.imagesTint))
        if (vidF > 0.005f) Box(Modifier.weight(vidF).height(6.dp).background(palette.videosTint))
        if (audF > 0.005f) Box(Modifier.weight(audF).height(6.dp).background(palette.audioTint))
        if (docF > 0.005f) Box(Modifier.weight(docF).height(6.dp).background(palette.docsTint))
        Spacer(Modifier.weight(restF))
    }
}

@Composable
private fun StorageStatItem(label: String, dotColor: Color, sizeBytes: Long) {
    val palette = LuxTheme.palette
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
        Column {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
            Text(
                text = FileFormatter.formatBytes(sizeBytes),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary
            )
        }
    }
}

@Composable
private fun LibraryTileCard(
    label: String,
    countText: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val palette = LuxTheme.palette
    LuxSurfaceCard(
        modifier = Modifier.width(114.dp),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(23.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary,
                maxLines = 1
            )
            Text(
                text = countText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1
            )
        }
    }
}
