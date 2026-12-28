package com.luxfilemanager.feature.recents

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.luxfilemanager.core.util.DateFormatterUtil
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.ViewMode
import com.luxfilemanager.domain.repository.MediaStoreRepository
import com.luxfilemanager.domain.repository.MetadataRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RecentsUiState(
    val isLoading: Boolean = true,
    val allItems: List<FileItem> = emptyList(),
    val selectedCategory: FileCategory = FileCategory.ALL,
    val query: String = "",
    val viewMode: ViewMode = ViewMode.LIST
) {
    val filtered: List<FileItem>
        get() = allItems.filter { item ->
            val catOk = selectedCategory == FileCategory.ALL || item.category == selectedCategory
            val qOk = query.isBlank() || item.name.contains(query, ignoreCase = true)
            catOk && qOk
        }
}

@HiltViewModel
class RecentsViewModel @Inject constructor(
    private val mediaStoreRepository: MediaStoreRepository,
    private val metadataRepository: MetadataRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecentsUiState())
    val uiState: StateFlow<RecentsUiState> = _uiState.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            metadataRepository.observeFavorites().collectLatest { favs ->
                _uiState.update { state ->
                    state.copy(allItems = state.allItems.map { it.copy(isFavorite = it.path in favs) })
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val items = mediaStoreRepository.getRecentFiles(limit = 300)
            _uiState.update { it.copy(isLoading = false, allItems = items) }
        }
    }

    fun selectCategory(cat: FileCategory) = _uiState.update { it.copy(selectedCategory = cat) }
    fun updateQuery(q: String) = _uiState.update { it.copy(query = q) }
    fun toggleViewMode() = _uiState.update {
        it.copy(viewMode = if (it.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
    }
}

@Composable
fun RecentsTimelineScreen(
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onFileMenuClick: (FileItem) -> Unit,
    viewModel: RecentsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LuxTheme.colors
    val filterCats = listOf(
        FileCategory.ALL, FileCategory.IMAGES, FileCategory.VIDEOS,
        FileCategory.AUDIO, FileCategory.DOCUMENTS, FileCategory.ARCHIVES, FileCategory.APKS
    )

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
                text = "All Recent Files",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
            Surface(shape = CircleShape, color = colors.cardSurface, modifier = Modifier.size(40.dp)) {
                IconButton(onClick = { viewModel.toggleViewMode() }) {
                    Icon(
                        imageVector = if (state.viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                        contentDescription = "Toggle view",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        LuxPillSearchBar(
            query = state.query,
            onQueryChange = { viewModel.updateQuery(it) },
            placeholder = "Search recent files",
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filterCats) { cat ->
                val selected = cat == state.selectedCategory
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else colors.cardSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { viewModel.selectCategory(cat) }
                ) {
                    Text(
                        text = cat.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val filtered = state.filtered
        if (filtered.isEmpty() && !state.isLoading) {
            EmptyStateView(
                icon = Icons.Rounded.Schedule,
                title = "No matching files",
                subtitle = "Try clearing your filter or search term."
            )
        } else {
            AnimatedContent(targetState = state.viewMode, label = "recentsMode") { mode ->
                if (mode == ViewMode.LIST) {
                    val grouped = filtered.groupBy { DateFormatterUtil.bucketLabel(it.lastModifiedMillis) }
                    val order = listOf("Today", "Yesterday", "This Week", "This Month", "Older")
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        order.forEach { bucket ->
                            val list = grouped[bucket].orEmpty()
                            if (list.isNotEmpty()) {
                                item(key = "hdr_$bucket") {
                                    Text(
                                        text = bucket,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.secondaryLabel,
                                        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                                    )
                                }
                                item(key = "card_$bucket") {
                                    LuxCard(cornerRadius = 20.dp) {
                                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                            list.forEachIndexed { idx, file ->
                                                FileListRow(
                                                    item = file,
                                                    isSelected = false,
                                                    selectionMode = false,
                                                    onClick = { onOpenFile(file) },
                                                    onLongClick = { onFileMenuClick(file) },
                                                    onMoreClick = { onFileMenuClick(file) }
                                                )
                                                if (idx < list.lastIndex) {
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
                        item { Spacer(modifier = Modifier.height(100.dp)) }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { file ->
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
