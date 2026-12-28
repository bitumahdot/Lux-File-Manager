package com.luxfilemanager.feature.categories

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.luxfilemanager.core.motion.LuxMotion
import com.luxfilemanager.core.theme.LuxDimens
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.FileGridCard
import com.luxfilemanager.core.ui.FileListRow
import com.luxfilemanager.core.ui.LuxEmptyState
import com.luxfilemanager.core.ui.LuxIconCircleButton
import com.luxfilemanager.core.ui.LuxPillSearchBar
import com.luxfilemanager.core.ui.LuxSkeletonList
import com.luxfilemanager.core.ui.LuxSurfaceCard
import com.luxfilemanager.core.ui.LuxTopBar
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.SortDirection
import com.luxfilemanager.domain.model.SortOption
import com.luxfilemanager.domain.model.ViewMode
import com.luxfilemanager.domain.repository.MediaStoreRepository
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.usecase.FileFormatter
import com.luxfilemanager.domain.usecase.FileSortUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoriesUiState(
    val isLoading: Boolean = true,
    val counts: Map<FileCategory, Pair<Int, Long>> = emptyMap(),
    val favoriteItems: List<FileItem> = emptyList(),
    val trashCount: Int = 0,
    val activeCategory: FileCategory? = null,
    val categoryItems: List<FileItem> = emptyList(),
    val searchQuery: String = "",
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOption: SortOption = SortOption.DATE,
    val sortDirection: SortDirection = SortDirection.DESC
)

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val mediaStoreRepository: MediaStoreRepository,
    private val metadataRepository: MetadataRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoriesUiState())
    val uiState: StateFlow<CategoriesUiState> = _uiState.asStateFlow()

    init {
        refreshCounts()
        viewModelScope.launch {
            metadataRepository.observeFavoriteItems().collectLatest { favs ->
                val favPaths = favs.mapTo(HashSet(favs.size)) { it.path }
                _uiState.update { state ->
                    state.copy(
                        favoriteItems = favs,
                        categoryItems = state.categoryItems.map { it.copy(isFavorite = it.path in favPaths) }
                    )
                }
            }
        }
        viewModelScope.launch {
            metadataRepository.observeTrashItems().collectLatest { trash ->
                _uiState.update { it.copy(trashCount = trash.size) }
            }
        }
    }

    fun refreshCounts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val counts = mediaStoreRepository.getCategoryCounts()
            _uiState.update { it.copy(isLoading = false, counts = counts) }
        }
    }

    fun loadCategory(category: FileCategory, showHidden: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    activeCategory = category,
                    searchQuery = "",
                    viewMode = if (category == FileCategory.IMAGES || category == FileCategory.VIDEOS) ViewMode.GRID else ViewMode.LIST
                )
            }
            val items = mediaStoreRepository.getFilesByCategory(category, showHidden)
            _uiState.update { it.copy(isLoading = false, categoryItems = items) }
        }
    }

    fun updateSearch(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun toggleViewMode() = _uiState.update {
        it.copy(viewMode = if (it.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
    }

    fun setSort(option: SortOption) {
        _uiState.update { state ->
            val newDir = if (state.sortOption == option) {
                if (state.sortDirection == SortDirection.ASC) SortDirection.DESC else SortDirection.ASC
            } else SortDirection.DESC
            state.copy(sortOption = option, sortDirection = newDir)
        }
    }
}

private data class CategoryTileSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit
)

@Composable
fun CategoriesScreen(
    onOpenCategoryDetail: (FileCategory) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenTrash: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LuxTheme.palette

    val tiles = listOf(
        FileCategory.IMAGES to (Icons.Outlined.Image to palette.imagesTint),
        FileCategory.VIDEOS to (Icons.Outlined.VideoFile to palette.videosTint),
        FileCategory.AUDIO to (Icons.Outlined.AudioFile to palette.audioTint),
        FileCategory.DOCUMENTS to (Icons.Outlined.Description to palette.docsTint),
        FileCategory.DOWNLOADS to (Icons.Outlined.Download to palette.downloadsTint),
        FileCategory.APKS to (Icons.Outlined.Android to palette.apksTint),
        FileCategory.ARCHIVES to (Icons.Outlined.FolderZip to palette.archivesTint)
    ).map { (cat, iconColor) ->
        val stat = state.counts[cat] ?: (0 to 0L)
        CategoryTileSpec(
            title = cat.displayName,
            subtitle = "${stat.first}  ·  ${FileFormatter.formatBytes(stat.second)}",
            icon = iconColor.first,
            tint = iconColor.second,
            onClick = { onOpenCategoryDetail(cat) }
        )
    } + listOf(
        CategoryTileSpec(
            title = "Favorites",
            subtitle = "${state.favoriteItems.size} pinned",
            icon = Icons.Outlined.StarOutline,
            tint = palette.warning,
            onClick = onOpenFavorites
        ),
        CategoryTileSpec(
            title = "Trash",
            subtitle = "${state.trashCount} items",
            icon = Icons.Outlined.DeleteOutline,
            tint = palette.danger,
            onClick = onOpenTrash
        )
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
        contentPadding = PaddingValues(
            top = 16.dp,
            start = LuxDimens.ScreenHorizontal,
            end = LuxDimens.ScreenHorizontal,
            bottom = LuxDimens.BottomNavClearance
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)) {
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.inkPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Organized automatically by file type",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        }
        items(tiles.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { tile ->
                    LuxSurfaceCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 22.dp,
                        onClick = tile.onClick
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tile.tint.copy(alpha = 0.11f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tile.icon,
                                    contentDescription = null,
                                    tint = tile.tint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onFileMenuClick: (FileItem) -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LuxTheme.palette

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        LuxTopBar(
            title = "Favorites",
            subtitle = "${state.favoriteItems.size} pinned",
            onBack = onBack
        )
        if (state.favoriteItems.isEmpty()) {
            LuxEmptyState(
                icon = Icons.Rounded.StarOutline,
                title = "No favorites yet",
                subtitle = "Star important files or folders from any menu to pin them here."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = LuxDimens.ScreenHorizontal,
                    vertical = 8.dp
                )
            ) {
                item {
                    LuxSurfaceCard(cornerRadius = 22.dp) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            state.favoriteItems.forEachIndexed { idx, item ->
                                FileListRow(
                                    item = item,
                                    isSelected = false,
                                    selectionMode = false,
                                    onClick = { onOpenFile(item) },
                                    onLongClick = { onFileMenuClick(item) },
                                    onMoreClick = { onFileMenuClick(item) }
                                )
                                if (idx < state.favoriteItems.lastIndex) {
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
                item { Spacer(modifier = Modifier.height(LuxDimens.BottomNavClearance)) }
            }
        }
    }
}

@Composable
fun CategoryDetailScreen(
    category: FileCategory,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onFileMenuClick: (FileItem) -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LuxTheme.palette
    val reduceMotion = LuxTheme.reduceMotion
    var sortMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(category) {
        viewModel.loadCategory(category)
    }

    val items = remember(state.categoryItems, state.searchQuery, state.sortOption, state.sortDirection) {
        val filtered = state.categoryItems.filter {
            state.searchQuery.isBlank() || it.name.contains(state.searchQuery, ignoreCase = true)
        }
        FileSortUseCase(filtered, state.sortOption, state.sortDirection)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        LuxTopBar(
            title = category.displayName,
            subtitle = "${items.size} items",
            onBack = onBack,
            actions = {
                Box {
                    LuxIconCircleButton(
                        icon = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Sort",
                        onClick = { sortMenuExpanded = true },
                        size = 40.dp
                    )
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        SortOption.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (state.sortOption == opt) "${opt.displayName} (${state.sortDirection.displayName})"
                                        else opt.displayName,
                                        fontWeight = if (state.sortOption == opt) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    viewModel.setSort(opt)
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                LuxIconCircleButton(
                    icon = if (state.viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                    contentDescription = "Toggle layout",
                    onClick = { viewModel.toggleViewMode() },
                    size = 40.dp
                )
            }
        )

        LuxPillSearchBar(
            query = state.searchQuery,
            onQueryChange = { viewModel.updateSearch(it) },
            placeholder = "Search ${category.displayName.lowercase()}",
            modifier = Modifier.padding(horizontal = LuxDimens.ScreenHorizontal)
        )

        Spacer(modifier = Modifier.height(10.dp))

        when {
            state.isLoading -> LuxSkeletonList(rows = 7)
            items.isEmpty() -> LuxEmptyState(
                icon = Icons.Rounded.FolderOpen,
                title = "No ${category.displayName.lowercase()} found",
                subtitle = "Grant media access permissions in Settings if your files are hidden."
            )
            else -> AnimatedContent(
                targetState = state.viewMode,
                transitionSpec = {
                    val ms = if (reduceMotion) 0 else LuxMotion.CONTENT_SWITCH_MS
                    fadeIn(tween(ms, easing = LuxMotion.FluidEasing)) togetherWith fadeOut(tween(ms / 2))
                },
                label = "catViewSwitch"
            ) { mode ->
                if (mode == ViewMode.LIST) {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            horizontal = LuxDimens.ScreenHorizontal,
                            vertical = 6.dp
                        )
                    ) {
                        item {
                            LuxSurfaceCard(cornerRadius = 22.dp) {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    items.forEachIndexed { idx, file ->
                                        FileListRow(
                                            item = file,
                                            isSelected = false,
                                            selectionMode = false,
                                            onClick = { onOpenFile(file) },
                                            onLongClick = { onFileMenuClick(file) },
                                            onMoreClick = { onFileMenuClick(file) }
                                        )
                                        if (idx < items.lastIndex) {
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
                        item { Spacer(modifier = Modifier.height(LuxDimens.BottomNavClearance)) }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        contentPadding = PaddingValues(
                            start = LuxDimens.ScreenHorizontal,
                            end = LuxDimens.ScreenHorizontal,
                            top = 6.dp,
                            bottom = LuxDimens.BottomNavClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items, key = { it.id }) { file ->
                            FileGridCard(
                                item = file,
                                isSelected = false,
                                selectionMode = false,
                                onClick = { onOpenFile(file) },
                                onLongClick = { onFileMenuClick(file) }
                            )
                        }
                    }
                }
            }
        }
    }
}
