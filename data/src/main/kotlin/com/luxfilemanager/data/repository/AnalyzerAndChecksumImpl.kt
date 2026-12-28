package com.luxfilemanager.data.repository

import android.net.Uri
import com.luxfilemanager.domain.model.DuplicateGroup
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FolderSizeEntry
import com.luxfilemanager.domain.model.HashResult
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.repository.AnalyzerRepository
import com.luxfilemanager.domain.repository.ChecksumRepository
import com.luxfilemanager.domain.util.FileClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChecksumRepositoryImpl @Inject constructor() : ChecksumRepository {

    override suspend fun calculateHash(
        filePath: String,
        algorithm: String,
        onProgress: (Float) -> Unit
    ): OperationResult<HashResult> = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists() || !file.isFile) {
            return@withContext OperationResult.Error("File does not exist or is a folder.")
        }
        try {
            val digest = MessageDigest.getInstance(algorithm)
            val total = file.length().coerceAtLeast(1L)
            var processed = 0L
            val buffer = ByteArray(64 * 1024)
            FileInputStream(file).use { input ->
                var read = input.read(buffer)
                while (read != -1) {
                    currentCoroutineContext().ensureActive()
                    digest.update(buffer, 0, read)
                    processed += read
                    onProgress((processed.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    read = input.read(buffer)
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            OperationResult.Success(
                HashResult(
                    algorithm = algorithm,
                    hexDigest = hex,
                    fileName = file.name,
                    fileSizeBytes = file.length()
                )
            )
        } catch (e: Exception) {
            OperationResult.Error(e.message ?: "Checksum calculation failed.", e)
        }
    }
}

@Singleton
class AnalyzerRepositoryImpl @Inject constructor(
    private val checksumRepository: ChecksumRepository
) : AnalyzerRepository {

    override suspend fun analyzeFolderSizes(rootPath: String): OperationResult<List<FolderSizeEntry>> =
        withContext(Dispatchers.IO) {
            try {
                val root = File(rootPath)
                if (!root.exists() || !root.isDirectory) {
                    return@withContext OperationResult.Error("Storage root is unavailable.")
                }
                val children = root.listFiles()
                    ?: return@withContext OperationResult.Error("Storage permission required to analyze folders.")
                val entries = mutableListOf<FolderSizeEntry>()
                for (child in children) {
                    currentCoroutineContext().ensureActive()
                    if (child.name == "Android") continue // Skip restricted app data tree
                    val (size, count) = if (child.isDirectory) measureDirectory(child) else child.length() to 1
                    entries.add(FolderSizeEntry(child.name, child.absolutePath, size, count))
                }
                val total = entries.sumOf { it.sizeBytes }.coerceAtLeast(1L)
                val sorted = entries
                    .sortedByDescending { it.sizeBytes }
                    .map { it.copy(percentageOfTotal = (it.sizeBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)) }
                OperationResult.Success(sorted)
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Storage analysis failed.", e)
            }
        }

    override suspend fun findLargeFiles(rootPath: String, minSizeBytes: Long): OperationResult<List<FileItem>> =
        withContext(Dispatchers.IO) {
            try {
                val root = File(rootPath)
                if (!root.exists()) return@withContext OperationResult.Error("Storage path not found.")
                val large = mutableListOf<FileItem>()
                walkFiles(root) { file ->
                    if (file.length() >= minSizeBytes) {
                        large.add(file.toQuickFileItem())
                    }
                }
                OperationResult.Success(large.sortedByDescending { it.sizeBytes }.take(500))
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Large file scan failed.", e)
            }
        }

    override suspend fun findDuplicateFiles(
        rootPath: String,
        minSizeBytes: Long,
        onProgress: (String) -> Unit
    ): OperationResult<List<DuplicateGroup>> = withContext(Dispatchers.IO) {
        try {
            val root = File(rootPath)
            if (!root.exists()) return@withContext OperationResult.Error("Storage path not found.")
            onProgress("Scanning file sizes...")
            val sizeMap = HashMap<Long, MutableList<File>>()
            walkFiles(root) { file ->
                val len = file.length()
                if (len >= minSizeBytes) {
                    sizeMap.getOrPut(len) { mutableListOf() }.add(file)
                }
            }
            val candidateGroups = sizeMap.values.filter { it.size >= 2 }
            val hashGroups = HashMap<String, MutableList<FileItem>>()
            candidateGroups.forEachIndexed { idx, group ->
                currentCoroutineContext().ensureActive()
                onProgress("Verifying group ${idx + 1} of ${candidateGroups.size}...")
                for (file in group) {
                    val res = checksumRepository.calculateHash(file.absolutePath, "SHA-256")
                    if (res is OperationResult.Success) {
                        hashGroups.getOrPut(res.data.hexDigest) { mutableListOf() }
                            .add(file.toQuickFileItem())
                    }
                }
            }
            val duplicates = hashGroups.entries
                .filter { it.value.size >= 2 }
                .map { (sha, files) ->
                    DuplicateGroup(
                        sha256 = sha,
                        sizeBytes = files.first().sizeBytes,
                        files = files.sortedByDescending { it.lastModifiedMillis }
                    )
                }
                .sortedByDescending { it.wastedBytes }
            OperationResult.Success(duplicates)
        } catch (e: Exception) {
            OperationResult.Error(e.message ?: "Duplicate scan failed.", e)
        }
    }

    override suspend fun findEmptyFolders(rootPath: String): OperationResult<List<FileItem>> =
        withContext(Dispatchers.IO) {
            try {
                val root = File(rootPath)
                if (!root.exists()) return@withContext OperationResult.Error("Storage path not found.")
                val empties = mutableListOf<FileItem>()
                val stack = ArrayDeque<File>()
                stack.add(root)
                while (stack.isNotEmpty() && empties.size < 500) {
                    currentCoroutineContext().ensureActive()
                    val dir = stack.removeLast()
                    if (dir.absolutePath.contains("/Android/data") || dir.absolutePath.contains("/Android/obb")) continue
                    val children = dir.listFiles() ?: continue
                    if (children.isEmpty() && dir.canonicalPath != root.canonicalPath) {
                        empties.add(dir.toQuickFileItem())
                    } else {
                        children.filter { it.isDirectory }.forEach(stack::add)
                    }
                }
                OperationResult.Success(empties.sortedBy { it.path })
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Empty folder scan failed.", e)
            }
        }

    private suspend fun measureDirectory(dir: File): Pair<Long, Int> {
        var size = 0L
        var count = 0
        walkFiles(dir) { file ->
            size += file.length().coerceAtLeast(0L)
            count++
        }
        return size to count
    }

    private suspend fun walkFiles(root: File, onFile: (File) -> Unit) {
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val current = stack.removeLast()
            val path = current.absolutePath
            if (path.contains("/Android/data") || path.contains("/Android/obb")) continue
            val list = current.listFiles() ?: continue
            for (child in list) {
                if (child.isDirectory) {
                    // Avoid symlink loops by skipping canonical mismatch on nested dirs
                    if (runCatching { child.canonicalPath == child.absolutePath }.getOrDefault(false)) {
                        stack.add(child)
                    }
                } else if (child.isFile) {
                    onFile(child)
                }
            }
        }
    }

    private fun File.toQuickFileItem(): FileItem = FileItem(
        id = absolutePath,
        name = name,
        path = absolutePath,
        uriString = Uri.fromFile(this).toString(),
        parentPath = parent ?: "/",
        isDirectory = isDirectory,
        sizeBytes = if (isDirectory) 0L else length().coerceAtLeast(0L),
        lastModifiedMillis = lastModified(),
        mimeType = if (isDirectory) "vnd.android.document/directory" else FileClassifier.detectMimeType(name),
        extension = if (isDirectory) "" else FileClassifier.extractExtension(name),
        category = FileClassifier.classifyCategory(name, isDirectory),
        kind = FileClassifier.classifyKind(name, isDirectory),
        isHidden = name.startsWith(".")
    )
}
