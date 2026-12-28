package com.luxfilemanager.feature.categories

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.EmptyStateView
import com.luxfilemanager.core.ui.FileGridCard
import com.luxfilemanager.core.ui.FileListRow
import com.luxfilemanager.core.ui.LuxCard
import com.luxfilemanager.core.ui.LuxPillSearchBar
import com.luxfilemanager.core.ui.ShimmerBox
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
    val favoritesCount: Int = 0,
    val trashCount: Int = 0,
    val activeCategory: FileCategory? = null,
    val categoryItems: List<FileItem> = emptyList(),
    val searchQuery: String = "",
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOption: SortOption = SortOption.DATE,
    val sortDirection: SortDirection = SortDirection.DESC
) {
    val displayedItems: List<FileItem>
        get() {
            val filtered = categoryItems.filter {
                searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true)
            }
            return FileSortUseCase(filtered, sortOption, sortDirection)
        }
}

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
                _uiState.update { it.copy(favoritesCount = favs.size) }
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

private data class CategoryTileData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val color: Color,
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
    val colors = LuxTheme.colors

    val tiles = listOf(
        FileCategory.IMAGES to (Icons.Outlined.Image to colors.imagesAmber),
        FileCategory.VIDEOS to (Icons.Outlined.VideoFile to colors.videosPurple),
        FileCategory.AUDIO to (Icons.Outlined.AudioFile to colors.audioRose),
        FileCategory.DOCUMENTS to (Icons.Outlined.Description to colors.accentBlue),
        FileCategory.DOWNLOADS to (Icons.Outlined.Download to colors.downloadsGreen),
        FileCategory.APKS to (Icons.Outlined.Android to colors.apksTeal),
        FileCategory.ARCHIVES to (Icons.Outlined.FolderZip to colors.archivesSlate)
    ).map { (cat, iconColor) ->
        val stat = state.counts[cat] ?: (0 to 0L)
        CategoryTileData(
            title = cat.displayName,
            subtitle = "${stat.first} files • ${FileFormatter.formatBytes(stat.second)}",
            icon = iconColor.first,
            color = iconColor.second,
            onClick = { onOpenCategoryDetail(cat) }
        )
    } + listOf(
        CategoryTileData(
            title = "Favorites",
            subtitle = "${state.favoritesCount} pinned",
            icon = Icons.Outlined.StarOutline,
            color = colors.warningOrange,
            onClick = onOpenFavorites
        ),
        CategoryTileData(
            title = "Trash",
            subtitle = "${state.trashCount} items",
            icon = Icons.Outlined.DeleteOutline,
            color = colors.destructiveRed,
            onClick = onOpenTrash
        )
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
        contentPadding = PaddingValues(top = 14.dp, start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Organized automatically by media & file type",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryLabel
                )
            }
        }
        items(tiles.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { tile ->
                    LuxCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 22.dp,
                        onClick = tile.onClick
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tile.color.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tile.icon,
                                    contentDescription = tile.title,
                                    tint = tile.color,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryLabel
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
fun CategoryDetailScreen(
    category: FileCategory,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onFileMenuClick: (FileItem) -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LuxTheme.colors
    var sortMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(category) {
        viewModel.loadCategory(category)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = category.displayName,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(onClick = { sortMenuExpanded = true }) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                    SortOption.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (state.sortOption == opt) "${opt.displayName} (${state.sortDirection.displayName})"
                                    else opt.displayName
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
            IconButton(onClick = { viewModel.toggleViewMode() }) {
                Icon(
                    imageVector = if (state.viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                    contentDescription = "Toggle View"
                )
            }
        }

        LuxPillSearchBar(
            query = state.searchQuery,
            onQueryChange = { viewModel.updateSearch(it) },
            placeholder = "Search ${category.displayName.lowercase()}",
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        val items = state.displayedItems
        when {
            state.isLoading -> Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(6) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShimmerBox(modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.4f).height(10.dp))
                        }
                    }
                }
            }
            items.isEmpty() -> EmptyStateView(
                icon = Icons.Rounded.FolderOpen,
                title = "No ${category.displayName.lowercase()} found",
                subtitle = "Grant media access permissions in Settings if your files are not visible."
            )
            else -> AnimatedContent(targetState = state.viewMode, label = "catViewMode") { mode ->
                if (mode == ViewMode.LIST) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        item {
                            LuxCard(cornerRadius = 22.dp) {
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
                        item { Spacer(modifier = Modifier.height(100.dp)) }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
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
