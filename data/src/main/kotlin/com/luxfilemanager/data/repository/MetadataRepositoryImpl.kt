package com.luxfilemanager.data.repository

import com.luxfilemanager.data.local.BookmarkDao
import com.luxfilemanager.data.local.BookmarkEntity
import com.luxfilemanager.data.local.FavoriteDao
import com.luxfilemanager.data.local.FavoriteEntity
import com.luxfilemanager.data.local.RecentSearchDao
import com.luxfilemanager.data.local.RecentSearchEntity
import com.luxfilemanager.data.local.TrashDao
import com.luxfilemanager.data.local.TrashEntity
import com.luxfilemanager.domain.model.BookmarkItem
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.RecentSearch
import com.luxfilemanager.domain.model.TrashItem
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.util.FileClassifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MetadataRepositoryImpl @Inject constructor(
    private val favoriteDao: FavoriteDao,
    private val bookmarkDao: BookmarkDao,
    private val recentSearchDao: RecentSearchDao,
    private val trashDao: TrashDao
) : MetadataRepository {

    override fun observeFavorites(): Flow<Set<String>> =
        favoriteDao.observeFavoritePaths().map { it.toSet() }

    override fun observeFavoriteItems(): Flow<List<FileItem>> =
        favoriteDao.observeAll().map { entities ->
            entities.map { entity ->
                FileItem(
                    id = entity.path,
                    name = entity.name,
                    path = entity.path,
                    uriString = entity.uriString,
                    parentPath = entity.parentPath,
                    isDirectory = entity.isDirectory,
                    sizeBytes = entity.sizeBytes,
                    lastModifiedMillis = entity.lastModifiedMillis,
                    mimeType = entity.mimeType,
                    extension = FileClassifier.extractExtension(entity.name),
                    category = FileClassifier.classifyCategory(entity.name, entity.isDirectory),
                    kind = FileClassifier.classifyKind(entity.name, entity.isDirectory),
                    isHidden = entity.name.startsWith("."),
                    isFavorite = true,
                    isSafUri = entity.isSafUri
                )
            }
        }

    override suspend fun toggleFavorite(item: FileItem): Boolean {
        return if (favoriteDao.exists(item.path)) {
            favoriteDao.deleteByPath(item.path)
            false
        } else {
            favoriteDao.insert(
                FavoriteEntity(
                    path = item.path,
                    name = item.name,
                    uriString = item.uriString,
                    parentPath = item.parentPath,
                    isDirectory = item.isDirectory,
                    sizeBytes = item.sizeBytes,
                    lastModifiedMillis = item.lastModifiedMillis,
                    mimeType = item.mimeType,
                    isSafUri = item.isSafUri,
                    addedAtMillis = System.currentTimeMillis()
                )
            )
            true
        }
    }

    override suspend fun isFavorite(path: String): Boolean = favoriteDao.exists(path)

    override fun observeBookmarks(): Flow<List<BookmarkItem>> =
        bookmarkDao.observeAll().map { list ->
            list.map {
                BookmarkItem(
                    id = it.id,
                    name = it.name,
                    path = it.path,
                    uriString = it.uriString,
                    isSafUri = it.isSafUri,
                    addedAtMillis = it.addedAtMillis
                )
            }
        }

    override suspend fun addBookmark(item: BookmarkItem) {
        if (!bookmarkDao.exists(item.path)) {
            bookmarkDao.insert(
                BookmarkEntity(
                    name = item.name,
                    path = item.path,
                    uriString = item.uriString,
                    isSafUri = item.isSafUri,
                    addedAtMillis = item.addedAtMillis
                )
            )
        }
    }

    override suspend fun removeBookmark(path: String) {
        bookmarkDao.deleteByPath(path)
    }

    override fun observeRecentSearches(limit: Int): Flow<List<RecentSearch>> =
        recentSearchDao.observeRecent(limit).map { list ->
            list.map { RecentSearch(query = it.query, timestampMillis = it.timestampMillis) }
        }

    override suspend fun saveSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            recentSearchDao.insert(RecentSearchEntity(trimmed, System.currentTimeMillis()))
        }
    }

    override suspend fun clearSearchHistory() {
        recentSearchDao.clearAll()
    }

    override fun observeTrashItems(): Flow<List<TrashItem>> =
        trashDao.observeAll().map { list ->
            list.map {
                TrashItem(
                    id = it.id,
                    originalName = it.originalName,
                    originalPath = it.originalPath,
                    trashPath = it.trashPath,
                    sizeBytes = it.sizeBytes,
                    isDirectory = it.isDirectory,
                    mimeType = it.mimeType,
                    deletedAtMillis = it.deletedAtMillis
                )
            }
        }

    override suspend fun recordTrashItem(item: TrashItem) {
        trashDao.insert(
            TrashEntity(
                originalName = item.originalName,
                originalPath = item.originalPath,
                trashPath = item.trashPath,
                sizeBytes = item.sizeBytes,
                isDirectory = item.isDirectory,
                mimeType = item.mimeType,
                deletedAtMillis = item.deletedAtMillis
            )
        )
    }

    override suspend fun removeTrashRecord(id: Long) {
        trashDao.deleteById(id)
    }

    override suspend fun clearTrashRecords() {
        trashDao.clearAll()
    }
}
