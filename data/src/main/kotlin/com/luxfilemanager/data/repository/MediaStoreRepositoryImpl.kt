package com.luxfilemanager.data.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.repository.MediaStoreRepository
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.util.FileClassifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaStoreRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metadataRepository: MetadataRepository
) : MediaStoreRepository {

    override suspend fun getRecentFiles(limit: Int): List<FileItem> = withContext(Dispatchers.IO) {
        val favorites = metadataRepository.observeFavorites().first()
        val items = mutableListOf<FileItem>()
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        val uri = MediaStore.Files.getContentUri("external")
        val selection = "${MediaStore.Files.FileColumns.SIZE} > 0 AND ${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL"
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

        runCatching {
            context.contentResolver.query(uri, projection, selection, null, sortOrder)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                while (cursor.moveToNext() && items.size < limit) {
                    val path = cursor.getString(dataIdx) ?: continue
                    val name = cursor.getString(nameIdx) ?: File(path).name
                    if (name.startsWith(".")) continue
                    val id = cursor.getLong(idIdx)
                    val contentUri = ContentUris.withAppendedId(uri, id).toString()
                    val size = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    val modified = cursor.getLong(dateIdx) * 1000L
                    val mime = FileClassifier.detectMimeType(name, cursor.getString(mimeIdx))
                    items.add(
                        FileItem(
                            id = path,
                            name = name,
                            path = path,
                            uriString = contentUri,
                            parentPath = File(path).parent ?: "/",
                            isDirectory = false,
                            sizeBytes = size,
                            lastModifiedMillis = modified,
                            mimeType = mime,
                            extension = FileClassifier.extractExtension(name),
                            category = FileClassifier.classifyCategory(name, false),
                            kind = FileClassifier.classifyKind(name, false),
                            isFavorite = path in favorites
                        )
                    )
                }
            }
        }
        items
    }

    override suspend fun getFilesByCategory(category: FileCategory, showHidden: Boolean): List<FileItem> =
        withContext(Dispatchers.IO) {
            if (category == FileCategory.DOWNLOADS) {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) return@withContext emptyList()
                val favorites = metadataRepository.observeFavorites().first()
                return@withContext downloadsDir.listFiles()
                    ?.filter { showHidden || !it.name.startsWith(".") }
                    ?.sortedByDescending { it.lastModified() }
                    ?.map { f ->
                        FileItem(
                            id = f.absolutePath,
                            name = f.name,
                            path = f.absolutePath,
                            uriString = Uri.fromFile(f).toString(),
                            parentPath = downloadsDir.absolutePath,
                            isDirectory = f.isDirectory,
                            sizeBytes = if (f.isDirectory) 0L else f.length().coerceAtLeast(0L),
                            lastModifiedMillis = f.lastModified(),
                            mimeType = if (f.isDirectory) "vnd.android.document/directory"
                            else FileClassifier.detectMimeType(f.name),
                            extension = if (f.isDirectory) "" else FileClassifier.extractExtension(f.name),
                            category = FileClassifier.classifyCategory(f.name, f.isDirectory),
                            kind = FileClassifier.classifyKind(f.name, f.isDirectory),
                            isHidden = f.name.startsWith("."),
                            childCount = if (f.isDirectory) runCatching { f.list()?.size ?: 0 }.getOrDefault(0) else 0,
                            isFavorite = f.absolutePath in favorites
                        )
                    } ?: emptyList()
            }

            val favorites = metadataRepository.observeFavorites().first()
            when (category) {
                FileCategory.IMAGES -> queryMediaTable(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Images.Media.DATE_MODIFIED,
                    favorites,
                    showHidden
                )
                FileCategory.VIDEOS -> queryMediaTable(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Video.Media.DATE_MODIFIED,
                    favorites,
                    showHidden
                )
                FileCategory.AUDIO -> queryMediaTable(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    favorites,
                    showHidden
                )
                FileCategory.ALL -> getRecentFiles(limit = 500)
                else -> {
                    getRecentFiles(limit = 1000)
                        .filter { it.category == category && (showHidden || !it.isHidden) }
                }
            }
        }

    override suspend fun getCategoryCounts(): Map<FileCategory, Pair<Int, Long>> =
        withContext(Dispatchers.IO) {
            val map = mutableMapOf<FileCategory, Pair<Int, Long>>()
            val recent = getRecentFiles(limit = 2000)
            recent.groupBy { it.category }.forEach { (cat, list) ->
                map[cat] = list.size to list.sumOf { it.sizeBytes }
            }
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (downloadsDir.exists()) {
                val files = downloadsDir.listFiles()?.filter { it.isFile } ?: emptyList()
                map[FileCategory.DOWNLOADS] = files.size to files.sumOf { it.length().coerceAtLeast(0L) }
            }
            map
        }

    private fun queryMediaTable(
        contentUri: Uri,
        sortColumn: String,
        favorites: Set<String>,
        showHidden: Boolean
    ): List<FileItem> {
        val result = mutableListOf<FileItem>()
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.DATA)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.DURATION)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                contentUri,
                projection,
                "${MediaStore.MediaColumns.SIZE} > 0",
                null,
                "$sortColumn DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val durIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
                while (cursor.moveToNext() && result.size < 1500) {
                    val path = cursor.getString(dataIdx) ?: continue
                    val name = cursor.getString(nameIdx) ?: File(path).name
                    if (!showHidden && name.startsWith(".")) continue
                    val id = cursor.getLong(idIdx)
                    val itemUri = ContentUris.withAppendedId(contentUri, id).toString()
                    result.add(
                        FileItem(
                            id = path,
                            name = name,
                            path = path,
                            uriString = itemUri,
                            parentPath = File(path).parent ?: "/",
                            isDirectory = false,
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L),
                            lastModifiedMillis = cursor.getLong(dateIdx) * 1000L,
                            mimeType = FileClassifier.detectMimeType(name, cursor.getString(mimeIdx)),
                            extension = FileClassifier.extractExtension(name),
                            category = FileClassifier.classifyCategory(name, false),
                            kind = FileClassifier.classifyKind(name, false),
                            isFavorite = path in favorites,
                            durationMillis = if (durIdx >= 0) cursor.getLong(durIdx).coerceAtLeast(0L) else 0L
                        )
                    )
                }
            }
        }
        return result
    }
}
