package com.luxfilemanager.feature.recents

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import com.luxfilemanager.core.ui.LuxPillChip
import com.luxfilemanager.core.ui.LuxPillSearchBar
import com.luxfilemanager.core.ui.LuxSkeletonList
import com.luxfilemanager.core.ui.LuxSurfaceCard
import com.luxfilemanager.core.ui.LuxTopBar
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
)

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
    val palette = LuxTheme.palette
    val reduceMotion = LuxTheme.reduceMotion

    val filterCats = remember {
        listOf(
            FileCategory.ALL, FileCategory.IMAGES, FileCategory.VIDEOS,
            FileCategory.AUDIO, FileCategory.DOCUMENTS, FileCategory.ARCHIVES, FileCategory.APKS
        )
    }
    val filtered = remember(state.allItems, state.selectedCategory, state.query) {
        state.allItems.filter { item ->
            (state.selectedCategory == FileCategory.ALL || item.category == state.selectedCategory) &&
                (state.query.isBlank() || item.name.contains(state.query, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        LuxTopBar(
            title = "All Recents",
            subtitle = "${filtered.size} files",
            onBack = onBack,
            actions = {
                LuxIconCircleButton(
                    icon = if (state.viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                    contentDescription = "Switch layout",
                    onClick = { viewModel.toggleViewMode() },
                    size = 40.dp
                )
            }
        )

        LuxPillSearchBar(
            query = state.query,
            onQueryChange = { viewModel.updateQuery(it) },
            placeholder = "Search recent files",
            modifier = Modifier.padding(horizontal = LuxDimens.ScreenHorizontal)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = LuxDimens.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filterCats, key = { it.name }) { cat ->
                LuxPillChip(
                    label = cat.displayName,
                    selected = cat == state.selectedCategory,
                    onClick = { viewModel.selectCategory(cat) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            state.isLoading -> LuxSkeletonList(rows = 7)
            filtered.isEmpty() -> LuxEmptyState(
                icon = Icons.Rounded.Schedule,
                title = "No matching files",
                subtitle = "Try another filter or clear your search."
            )
            else -> AnimatedContent(
                targetState = state.viewMode,
                transitionSpec = {
                    val ms = if (reduceMotion) 0 else LuxMotion.CONTENT_SWITCH_MS
                    fadeIn(tween(ms, easing = LuxMotion.FluidEasing)) togetherWith
                        fadeOut(tween(ms / 2))
                },
                label = "recentsSwitch"
            ) { mode ->
                if (mode == ViewMode.LIST) {
                    val grouped = remember(filtered) {
                        filtered.groupBy { DateFormatterUtil.bucketLabel(it.lastModifiedMillis) }
                    }
                    val order = remember { listOf("Today", "Yesterday", "This Week", "This Month", "Older") }
                    LazyColumn(
                        contentPadding = PaddingValues(
                            horizontal = LuxDimens.ScreenHorizontal,
                            vertical = 6.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        order.forEach { bucket ->
                            val list = grouped[bucket].orEmpty()
                            if (list.isNotEmpty()) {
                                item(key = "hdr_$bucket") {
                                    Text(
                                        text = bucket,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.inkSecondary,
                                        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                                    )
                                }
                                item(key = "card_$bucket") {
                                    LuxSurfaceCard(cornerRadius = 22.dp) {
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
