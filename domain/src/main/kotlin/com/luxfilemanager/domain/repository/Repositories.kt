package com.luxfilemanager.domain.repository

import com.luxfilemanager.domain.model.ArchiveEntry
import com.luxfilemanager.domain.model.ArchiveFormat
import com.luxfilemanager.domain.model.BookmarkItem
import com.luxfilemanager.domain.model.DocumentPreview
import com.luxfilemanager.domain.model.DuplicateGroup
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FileOperationProgress
import com.luxfilemanager.domain.model.FolderSizeEntry
import com.luxfilemanager.domain.model.HashResult
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.model.RecentSearch
import com.luxfilemanager.domain.model.StorageBreakdown
import com.luxfilemanager.domain.model.StorageVolume
import com.luxfilemanager.domain.model.TrashItem
import com.luxfilemanager.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface FileRepository {
    suspend fun listDirectory(path: String, showHidden: Boolean): OperationResult<List<FileItem>>
    suspend fun listSafDirectory(treeUriString: String, showHidden: Boolean): OperationResult<List<FileItem>>
    suspend fun createFolder(parentPath: String, name: String): OperationResult<FileItem>
    suspend fun createSafFolder(parentTreeUri: String, name: String): OperationResult<FileItem>
    suspend fun rename(item: FileItem, newName: String): OperationResult<FileItem>
    fun copyItems(
        items: List<FileItem>,
        destinationPath: String
    ): Flow<Pair<FileOperationProgress, OperationResult<Int>?>>
    fun moveItems(
        items: List<FileItem>,
        destinationPath: String
    ): Flow<Pair<FileOperationProgress, OperationResult<Int>?>>
    suspend fun moveToTrash(items: List<FileItem>): OperationResult<Int>
    suspend fun deletePermanently(items: List<FileItem>): OperationResult<Int>
    suspend fun restoreFromTrash(trashItem: TrashItem): OperationResult<FileItem>
    suspend fun deleteTrashItemPermanently(trashItem: TrashItem): OperationResult<Unit>
    suspend fun emptyTrash(): OperationResult<Int>
    suspend fun search(
        rootPath: String,
        query: String,
        showHidden: Boolean,
        maxResults: Int = 500
    ): OperationResult<List<FileItem>>
    suspend fun getFileInfo(path: String): OperationResult<FileItem>
}

interface StorageRepository {
    suspend fun getStorageVolumes(): List<StorageVolume>
    suspend fun getStorageBreakdown(rootPath: String): StorageBreakdown
    suspend fun getQuickAccessFolders(): List<FileItem>
}

interface MediaStoreRepository {
    suspend fun getRecentFiles(limit: Int = 100): List<FileItem>
    suspend fun getFilesByCategory(category: FileCategory, showHidden: Boolean = false): List<FileItem>
    suspend fun getCategoryCounts(): Map<FileCategory, Pair<Int, Long>>
}

interface MetadataRepository {
    fun observeFavorites(): Flow<Set<String>>
    fun observeFavoriteItems(): Flow<List<FileItem>>
    suspend fun toggleFavorite(item: FileItem): Boolean
    suspend fun isFavorite(path: String): Boolean

    fun observeBookmarks(): Flow<List<BookmarkItem>>
    suspend fun addBookmark(item: BookmarkItem)
    suspend fun removeBookmark(path: String)

    fun observeRecentSearches(limit: Int = 12): Flow<List<RecentSearch>>
    suspend fun saveSearchQuery(query: String)
    suspend fun clearSearchHistory()

    fun observeTrashItems(): Flow<List<TrashItem>>
    suspend fun recordTrashItem(item: TrashItem)
    suspend fun removeTrashRecord(id: Long)
    suspend fun clearTrashRecords()
}

interface ArchiveRepository {
    suspend fun listEntries(archivePath: String): OperationResult<Pair<ArchiveFormat, List<ArchiveEntry>>>
    fun extractArchive(
        archivePath: String,
        destinationDir: String,
        entryPaths: Set<String>? = null
    ): Flow<Pair<FileOperationProgress, OperationResult<Int>?>>
    fun compressFiles(
        sourcePaths: List<String>,
        outputArchivePath: String,
        format: ArchiveFormat
    ): Flow<Pair<FileOperationProgress, OperationResult<String>?>>
}

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun update(transform: (UserPreferences) -> UserPreferences)
}

interface AnalyzerRepository {
    suspend fun analyzeFolderSizes(rootPath: String): OperationResult<List<FolderSizeEntry>>
    suspend fun findLargeFiles(rootPath: String, minSizeBytes: Long): OperationResult<List<FileItem>>
    suspend fun findDuplicateFiles(
        rootPath: String,
        minSizeBytes: Long = 1024L,
        onProgress: (String) -> Unit = {}
    ): OperationResult<List<DuplicateGroup>>
    suspend fun findEmptyFolders(rootPath: String): OperationResult<List<FileItem>>
}

interface ChecksumRepository {
    suspend fun calculateHash(
        filePath: String,
        algorithm: String = "SHA-256",
        onProgress: (Float) -> Unit = {}
    ): OperationResult<HashResult>
}

interface DocumentRepository {
    suspend fun loadPreview(filePath: String, mimeType: String): OperationResult<DocumentPreview>
}
