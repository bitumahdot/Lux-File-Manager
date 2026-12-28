package com.luxfilemanager.data.repository

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FileOperationProgress
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.model.TrashItem
import com.luxfilemanager.domain.repository.FileRepository
import com.luxfilemanager.domain.repository.MetadataRepository
import com.luxfilemanager.domain.usecase.FileNameValidator
import com.luxfilemanager.domain.util.FileClassifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FileRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metadataRepository: MetadataRepository
) : FileRepository {

    private val trashRootDir: File
        get() = (context.getExternalFilesDir("lux_trash") ?: File(context.filesDir, "lux_trash")).apply {
            if (!exists()) mkdirs()
        }

    override suspend fun listDirectory(path: String, showHidden: Boolean): OperationResult<List<FileItem>> =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(path)
                if (!dir.exists()) return@withContext OperationResult.Error("Folder does not exist: $path")
                if (!dir.isDirectory) return@withContext OperationResult.Error("Selected path is not a folder.")
                val children = dir.listFiles()
                    ?: return@withContext OperationResult.Error(
                        "Cannot read folder contents. Grant storage access permission or open via Storage Access Framework."
                    )
                val favorites = metadataRepository.observeFavorites().first()
                val mapped = children
                    .filter { showHidden || !it.name.startsWith(".") }
                    .map { it.toFileItem(favorites) }
                OperationResult.Success(mapped)
            } catch (e: SecurityException) {
                OperationResult.Error("Permission denied while accessing $path.", e)
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Failed to read folder.", e)
            }
        }

    override suspend fun listSafDirectory(
        treeUriString: String,
        showHidden: Boolean
    ): OperationResult<List<FileItem>> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(treeUriString)
            val docDir = DocumentFile.fromTreeUri(context, uri)
                ?: DocumentFile.fromSingleUri(context, uri)
                ?: return@withContext OperationResult.Error("Unable to access selected SAF storage location.")
            val favorites = metadataRepository.observeFavorites().first()
            val items = docDir.listFiles()
                .mapNotNull { doc ->
                    val name = doc.name ?: return@mapNotNull null
                    if (!showHidden && name.startsWith(".")) return@mapNotNull null
                    val isDir = doc.isDirectory
                    val docUri = doc.uri.toString()
                    FileItem(
                        id = docUri,
                        name = name,
                        path = docUri,
                        uriString = docUri,
                        parentPath = treeUriString,
                        isDirectory = isDir,
                        sizeBytes = if (isDir) 0L else doc.length().coerceAtLeast(0L),
                        lastModifiedMillis = doc.lastModified(),
                        mimeType = if (isDir) "vnd.android.document/directory"
                        else FileClassifier.detectMimeType(name, doc.type),
                        extension = if (isDir) "" else FileClassifier.extractExtension(name),
                        category = FileClassifier.classifyCategory(name, isDir),
                        kind = FileClassifier.classifyKind(name, isDir),
                        isHidden = name.startsWith("."),
                        childCount = 0,
                        isFavorite = docUri in favorites,
                        isSafUri = true
                    )
                }
            OperationResult.Success(items)
        } catch (e: Exception) {
            OperationResult.Error(e.message ?: "Failed to open SAF folder.", e)
        }
    }

    override suspend fun createFolder(parentPath: String, name: String): OperationResult<FileItem> =
        withContext(Dispatchers.IO) {
            val validationError = FileNameValidator.validate(name)
            if (validationError != null) return@withContext OperationResult.Error(validationError)
            try {
                val parent = File(parentPath)
                if (!parent.exists() || !parent.isDirectory) {
                    return@withContext OperationResult.Error("Parent folder does not exist.")
                }
                val target = File(parent, name.trim())
                if (target.exists()) {
                    return@withContext OperationResult.Error("A file or folder named '${name.trim()}' already exists.")
                }
                if (!target.mkdir()) {
                    return@withContext OperationResult.Error("Could not create folder. Check storage permissions and free space.")
                }
                OperationResult.Success(target.toFileItem(emptySet()))
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Failed to create folder.", e)
            }
        }

    override suspend fun createSafFolder(parentTreeUri: String, name: String): OperationResult<FileItem> =
        withContext(Dispatchers.IO) {
            val validationError = FileNameValidator.validate(name)
            if (validationError != null) return@withContext OperationResult.Error(validationError)
            try {
                val parentDoc = DocumentFile.fromTreeUri(context, Uri.parse(parentTreeUri))
                    ?: return@withContext OperationResult.Error("Cannot access SAF parent folder.")
                val created = parentDoc.createDirectory(name.trim())
                    ?: return@withContext OperationResult.Error("Failed to create folder in SAF location.")
                val uriStr = created.uri.toString()
                OperationResult.Success(
                    FileItem(
                        id = uriStr,
                        name = created.name ?: name.trim(),
                        path = uriStr,
                        uriString = uriStr,
                        parentPath = parentTreeUri,
                        isDirectory = true,
                        sizeBytes = 0L,
                        lastModifiedMillis = created.lastModified(),
                        mimeType = "vnd.android.document/directory",
                        extension = "",
                        category = FileClassifier.classifyCategory(name, true),
                        kind = FileClassifier.classifyKind(name, true),
                        isSafUri = true
                    )
                )
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Failed to create SAF folder.", e)
            }
        }

    override suspend fun rename(item: FileItem, newName: String): OperationResult<FileItem> =
        withContext(Dispatchers.IO) {
            val validationError = FileNameValidator.validate(newName)
            if (validationError != null) return@withContext OperationResult.Error(validationError)
            val trimmed = newName.trim()
            try {
                if (item.isSafUri) {
                    val doc = DocumentFile.fromSingleUri(context, Uri.parse(item.uriString))
                        ?: return@withContext OperationResult.Error("SAF item not found.")
                    if (!doc.renameTo(trimmed)) {
                        return@withContext OperationResult.Error("Rename failed in SAF storage.")
                    }
                    val updatedUri = doc.uri.toString()
                    return@withContext OperationResult.Success(
                        item.copy(
                            id = updatedUri,
                            name = trimmed,
                            uriString = updatedUri,
                            path = updatedUri,
                            extension = if (item.isDirectory) "" else FileClassifier.extractExtension(trimmed),
                            mimeType = if (item.isDirectory) item.mimeType else FileClassifier.detectMimeType(trimmed),
                            category = FileClassifier.classifyCategory(trimmed, item.isDirectory),
                            kind = FileClassifier.classifyKind(trimmed, item.isDirectory)
                        )
                    )
                }
                val source = File(item.path)
                if (!source.exists()) return@withContext OperationResult.Error("Item no longer exists.")
                val target = File(source.parentFile, trimmed)
                if (target.exists()) {
                    return@withContext OperationResult.Error("An item named '$trimmed' already exists.")
                }
                if (!source.renameTo(target)) {
                    return@withContext OperationResult.Error("Rename failed. Ensure you have write permission.")
                }
                OperationResult.Success(target.toFileItem(if (item.isFavorite) setOf(target.absolutePath) else emptySet()))
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Failed to rename item.", e)
            }
        }

    override fun copyItems(
        items: List<FileItem>,
        destinationPath: String
    ): Flow<Pair<FileOperationProgress, OperationResult<Int>?>> = flow {
        val destDir = File(destinationPath)
        if (!destDir.exists() || !destDir.isDirectory) {
            emit(
                FileOperationProgress("Copy failed", isRunning = false) to
                    OperationResult.Error("Destination folder does not exist.")
            )
            return@flow
        }
        val totalBytes = items.sumOf { computeSize(File(it.path)) }
        var bytesCopied = 0L
        var completed = 0
        try {
            val existingNames = destDir.list()?.toMutableSet() ?: mutableSetOf()
            for (item in items) {
                currentCoroutineContext().ensureActive()
                val source = File(item.path)
                if (!source.exists()) continue
                val targetName = FileNameValidator.generateConflictSafeName(source.name, existingNames)
                existingNames.add(targetName)
                val target = File(destDir, targetName)
                if (isSubdirectory(source, target)) {
                    emit(
                        FileOperationProgress("Copy failed", isRunning = false) to
                            OperationResult.Error("Cannot copy a folder into itself.")
                    )
                    return@flow
                }
                copyRecursive(source, target) { fileName, delta ->
                    bytesCopied += delta
                    emit(
                        FileOperationProgress(
                            operationLabel = "Copying files",
                            currentFileName = fileName,
                            completedItems = completed,
                            totalItems = items.size,
                            bytesProcessed = bytesCopied,
                            totalBytes = totalBytes
                        ) to null
                    )
                }
                completed++
            }
            emit(
                FileOperationProgress(
                    operationLabel = "Copy complete",
                    completedItems = completed,
                    totalItems = items.size,
                    bytesProcessed = totalBytes,
                    totalBytes = totalBytes,
                    isRunning = false
                ) to OperationResult.Success(completed)
            )
        } catch (e: Exception) {
            emit(
                FileOperationProgress("Copy interrupted", isRunning = false) to
                    OperationResult.Error(e.message ?: "Copy operation failed.", e)
            )
        }
    }.flowOn(Dispatchers.IO)

    override fun moveItems(
        items: List<FileItem>,
        destinationPath: String
    ): Flow<Pair<FileOperationProgress, OperationResult<Int>?>> = flow {
        val destDir = File(destinationPath)
        if (!destDir.exists() || !destDir.isDirectory) {
            emit(
                FileOperationProgress("Move failed", isRunning = false) to
                    OperationResult.Error("Destination folder does not exist.")
            )
            return@flow
        }
        val totalBytes = items.sumOf { computeSize(File(it.path)) }
        var bytesMoved = 0L
        var completed = 0
        try {
            val existingNames = destDir.list()?.toMutableSet() ?: mutableSetOf()
            for (item in items) {
                currentCoroutineContext().ensureActive()
                val source = File(item.path)
                if (!source.exists()) continue
                val targetName = FileNameValidator.generateConflictSafeName(source.name, existingNames)
                existingNames.add(targetName)
                val target = File(destDir, targetName)
                if (source.canonicalPath == target.canonicalPath || isSubdirectory(source, target)) {
                    emit(
                        FileOperationProgress("Move failed", isRunning = false) to
                            OperationResult.Error("Cannot move a folder into itself.")
                    )
                    return@flow
                }
                emit(
                    FileOperationProgress(
                        operationLabel = "Moving files",
                        currentFileName = source.name,
                        completedItems = completed,
                        totalItems = items.size,
                        bytesProcessed = bytesMoved,
                        totalBytes = totalBytes
                    ) to null
                )
                if (!source.renameTo(target)) {
                    val itemSize = computeSize(source)
                    copyRecursive(source, target) { fileName, delta ->
                        bytesMoved += delta
                        emit(
                            FileOperationProgress(
                                operationLabel = "Moving files",
                                currentFileName = fileName,
                                completedItems = completed,
                                totalItems = items.size,
                                bytesProcessed = bytesMoved,
                                totalBytes = totalBytes
                            ) to null
                        )
                    }
                    if (!source.deleteRecursively()) {
                        throw IllegalStateException("Copied '${source.name}' but failed to remove original.")
                    }
                    if (bytesMoved < itemSize) bytesMoved = itemSize
                } else {
                    bytesMoved += computeSize(target)
                }
                completed++
            }
            emit(
                FileOperationProgress(
                    operationLabel = "Move complete",
                    completedItems = completed,
                    totalItems = items.size,
                    bytesProcessed = totalBytes,
                    totalBytes = totalBytes,
                    isRunning = false
                ) to OperationResult.Success(completed)
            )
        } catch (e: Exception) {
            emit(
                FileOperationProgress("Move interrupted", isRunning = false) to
                    OperationResult.Error(e.message ?: "Move operation failed.", e)
            )
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun moveToTrash(items: List<FileItem>): OperationResult<Int> =
        withContext(Dispatchers.IO) {
            try {
                var moved = 0
                val errors = mutableListOf<String>()
                for (item in items) {
                    if (item.isSafUri) {
                        val doc = DocumentFile.fromSingleUri(context, Uri.parse(item.uriString))
                        if (doc != null && doc.delete()) moved++
                        else errors.add(item.name)
                        continue
                    }
                    val source = File(item.path)
                    if (!source.exists()) continue
                    val token = UUID.randomUUID().toString().take(8)
                    val trashDest = File(trashRootDir, "${token}_${source.name}")
                    val size = computeSize(source)
                    val relocated = source.renameTo(trashDest) || run {
                        copyRecursiveNoProgress(source, trashDest)
                        source.deleteRecursively()
                    }
                    if (relocated) {
                        metadataRepository.recordTrashItem(
                            TrashItem(
                                originalName = source.name,
                                originalPath = source.absolutePath,
                                trashPath = trashDest.absolutePath,
                                sizeBytes = size,
                                isDirectory = source.isDirectory || trashDest.isDirectory,
                                mimeType = item.mimeType,
                                deletedAtMillis = System.currentTimeMillis()
                            )
                        )
                        moved++
                    } else {
                        errors.add(item.name)
                    }
                }
                if (errors.isNotEmpty() && moved == 0) {
                    OperationResult.Error("Could not move to Trash: ${errors.joinToString()}")
                } else {
                    OperationResult.Success(moved)
                }
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Failed to move items to Trash.", e)
            }
        }

    override suspend fun deletePermanently(items: List<FileItem>): OperationResult<Int> =
        withContext(Dispatchers.IO) {
            try {
                var deleted = 0
                val failed = mutableListOf<String>()
                for (item in items) {
                    val ok = if (item.isSafUri) {
                        DocumentFile.fromSingleUri(context, Uri.parse(item.uriString))?.delete() ?: false
                    } else {
                        File(item.path).deleteRecursively()
                    }
                    if (ok) deleted++ else failed.add(item.name)
                }
                if (failed.isNotEmpty() && deleted == 0) {
                    OperationResult.Error("Could not delete: ${failed.joinToString()}")
                } else {
                    OperationResult.Success(deleted)
                }
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Delete failed.", e)
            }
        }

    override suspend fun restoreFromTrash(trashItem: TrashItem): OperationResult<FileItem> =
        withContext(Dispatchers.IO) {
            try {
                val trashed = File(trashItem.trashPath)
                if (!trashed.exists()) {
                    metadataRepository.removeTrashRecord(trashItem.id)
                    return@withContext OperationResult.Error("Trash file no longer exists on disk.")
                }
                val originalFile = File(trashItem.originalPath)
                val parent = originalFile.parentFile?.apply { if (!exists()) mkdirs() }
                    ?: return@withContext OperationResult.Error("Original parent directory is unavailable.")
                val existing = parent.list()?.toSet() ?: emptySet()
                val restoreName = FileNameValidator.generateConflictSafeName(trashItem.originalName, existing)
                val target = File(parent, restoreName)
                val restored = trashed.renameTo(target) || run {
                    copyRecursiveNoProgress(trashed, target)
                    trashed.deleteRecursively()
                }
                if (!restored) {
                    return@withContext OperationResult.Error("Failed to restore '${trashItem.originalName}'.")
                }
                metadataRepository.removeTrashRecord(trashItem.id)
                OperationResult.Success(target.toFileItem(emptySet()))
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Restore failed.", e)
            }
        }

    override suspend fun deleteTrashItemPermanently(trashItem: TrashItem): OperationResult<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val file = File(trashItem.trashPath)
                if (file.exists() && !file.deleteRecursively()) {
                    return@withContext OperationResult.Error("Failed to remove '${trashItem.originalName}' permanently.")
                }
                metadataRepository.removeTrashRecord(trashItem.id)
                OperationResult.Success(Unit)
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Failed to delete trash item.", e)
            }
        }

    override suspend fun emptyTrash(): OperationResult<Int> = withContext(Dispatchers.IO) {
        try {
            val items = metadataRepository.observeTrashItems().first()
            var count = 0
            for (item in items) {
                val file = File(item.trashPath)
                if (!file.exists() || file.deleteRecursively()) {
                    count++
                }
            }
            trashRootDir.listFiles()?.forEach { it.deleteRecursively() }
            metadataRepository.clearTrashRecords()
            OperationResult.Success(count)
        } catch (e: Exception) {
            OperationResult.Error(e.message ?: "Failed to empty Trash.", e)
        }
    }

    override suspend fun search(
        rootPath: String,
        query: String,
        showHidden: Boolean,
        maxResults: Int
    ): OperationResult<List<FileItem>> = withContext(Dispatchers.IO) {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return@withContext OperationResult.Success(emptyList())
        try {
            val root = File(rootPath)
            if (!root.exists()) return@withContext OperationResult.Error("Search root folder not found.")
            val favorites = metadataRepository.observeFavorites().first()
            val results = mutableListOf<FileItem>()
            val queue = ArrayDeque<File>()
            queue.add(root)
            while (queue.isNotEmpty() && results.size < maxResults) {
                currentCoroutineContext().ensureActive()
                val dir = queue.removeFirst()
                val children = dir.listFiles() ?: continue
                for (child in children) {
                    if (!showHidden && child.name.startsWith(".")) continue
                    if (child.name.lowercase().contains(needle)) {
                        results.add(child.toFileItem(favorites))
                        if (results.size >= maxResults) break
                    }
                    if (child.isDirectory && !child.absolutePath.contains("/Android/data")) {
                        queue.add(child)
                    }
                }
            }
            OperationResult.Success(results)
        } catch (e: Exception) {
            OperationResult.Error(e.message ?: "Search failed.", e)
        }
    }

    override suspend fun getFileInfo(path: String): OperationResult<FileItem> = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists()) OperationResult.Error("File not found: $path")
        else OperationResult.Success(file.toFileItem(metadataRepository.observeFavorites().first()))
    }

    private fun File.toFileItem(favorites: Set<String>): FileItem {
        val isDir = isDirectory
        val count = if (isDir) {
            runCatching { list()?.size ?: 0 }.getOrDefault(0)
        } else 0
        return FileItem(
            id = absolutePath,
            name = name.ifEmpty { "/" },
            path = absolutePath,
            uriString = Uri.fromFile(this).toString(),
            parentPath = parent ?: "/",
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else length().coerceAtLeast(0L),
            lastModifiedMillis = lastModified(),
            mimeType = if (isDir) "vnd.android.document/directory" else FileClassifier.detectMimeType(name),
            extension = if (isDir) "" else FileClassifier.extractExtension(name),
            category = FileClassifier.classifyCategory(name, isDir),
            kind = FileClassifier.classifyKind(name, isDir),
            isHidden = name.startsWith("."),
            childCount = count,
            isFavorite = absolutePath in favorites,
            isSafUri = false
        )
    }

    private fun computeSize(file: File): Long {
        if (!file.exists()) return 0L
        if (!file.isDirectory) return file.length().coerceAtLeast(0L)
        var total = 0L
        file.walkTopDown().maxDepth(20).forEach { if (it.isFile) total += it.length().coerceAtLeast(0L) }
        return total
    }

    private fun isSubdirectory(parent: File, child: File): Boolean {
        return try {
            val p = parent.canonicalPath
            val c = child.canonicalPath
            c == p || c.startsWith(if (p.endsWith("/")) p else "$p/")
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun copyRecursive(
        source: File,
        target: File,
        onChunk: suspend (String, Long) -> Unit
    ) {
        if (source.isDirectory) {
            target.mkdirs()
            source.listFiles()?.forEach { child ->
                copyRecursive(child, File(target, child.name), onChunk)
            }
        } else {
            val buffer = ByteArray(64 * 1024)
            var sinceEmit = 0L
            FileInputStream(source).use { input ->
                FileOutputStream(target).use { output ->
                    var read = input.read(buffer)
                    while (read != -1) {
                        currentCoroutineContext().ensureActive()
                        output.write(buffer, 0, read)
                        sinceEmit += read
                        if (sinceEmit >= 256 * 1024) {
                            onChunk(source.name, sinceEmit)
                            sinceEmit = 0L
                        }
                        read = input.read(buffer)
                    }
                }
            }
            if (sinceEmit > 0L) onChunk(source.name, sinceEmit)
        }
    }

    private fun copyRecursiveNoProgress(source: File, target: File) {
        if (source.isDirectory) {
            target.mkdirs()
            source.listFiles()?.forEach { copyRecursiveNoProgress(it, File(target, it.name)) }
        } else {
            source.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            }
        }
    }
}
