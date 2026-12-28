package com.luxfilemanager.data.repository

import com.github.junrar.Archive
import com.github.junrar.exception.UnsupportedRarV5Exception
import com.luxfilemanager.domain.model.ArchiveEntry
import com.luxfilemanager.domain.model.ArchiveFormat
import com.luxfilemanager.domain.model.FileOperationProgress
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.repository.ArchiveRepository
import com.luxfilemanager.domain.util.FileClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.ArchiveInputStream
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArchiveRepositoryImpl @Inject constructor() : ArchiveRepository {

    override suspend fun listEntries(archivePath: String): OperationResult<Pair<ArchiveFormat, List<ArchiveEntry>>> =
        withContext(Dispatchers.IO) {
            val file = File(archivePath)
            if (!file.exists()) return@withContext OperationResult.Error("Archive file not found.")
            val format = FileClassifier.detectArchiveFormat(file.name)
            try {
                val entries = when (format) {
                    ArchiveFormat.ZIP -> listZipEntries(file)
                    ArchiveFormat.SEVEN_Z -> listSevenZEntries(file)
                    ArchiveFormat.RAR -> listRarEntries(file)
                    ArchiveFormat.TAR, ArchiveFormat.GZIP, ArchiveFormat.BZIP2, ArchiveFormat.XZ ->
                        listCompressedOrTarEntries(file, format)
                    ArchiveFormat.UNKNOWN -> return@withContext OperationResult.Error(
                        "Unsupported archive format: ${file.extension.uppercase()}."
                    )
                }
                OperationResult.Success(format to entries)
            } catch (_: UnsupportedRarV5Exception) {
                OperationResult.Error(
                    "RAR5 archives are not supported by the built-in decoder. Use 'Open With' to extract with an external archive app."
                )
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Failed to inspect archive.", e)
            }
        }

    override fun extractArchive(
        archivePath: String,
        destinationDir: String,
        entryPaths: Set<String>?
    ): Flow<Pair<FileOperationProgress, OperationResult<Int>?>> = flow {
        val archiveFile = File(archivePath)
        val destRoot = File(destinationDir).apply { mkdirs() }
        val canonicalRoot = destRoot.canonicalPath
        val format = FileClassifier.detectArchiveFormat(archiveFile.name)
        var count = 0
        try {
            when (format) {
                ArchiveFormat.ZIP -> {
                    ZipFile(archiveFile).use { zip ->
                        val all = zip.entries().toList()
                        val filtered = all.filter { entryPaths == null || it.name in entryPaths }
                        filtered.forEachIndexed { idx, entry ->
                            currentCoroutineContext().ensureActive()
                            val outFile = safeResolve(destRoot, canonicalRoot, entry.name)
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                zip.getInputStream(entry).use { input ->
                                    FileOutputStream(outFile).use { output -> input.copyTo(output, 32 * 1024) }
                                }
                                count++
                            }
                            emit(
                                FileOperationProgress(
                                    operationLabel = "Extracting ZIP",
                                    currentFileName = entry.name,
                                    completedItems = idx + 1,
                                    totalItems = filtered.size
                                ) to null
                            )
                        }
                    }
                }
                ArchiveFormat.SEVEN_Z -> {
                    SevenZFile.Builder().setFile(archiveFile).get().use { sevenZ ->
                        var entry = sevenZ.nextEntry
                        while (entry != null) {
                            currentCoroutineContext().ensureActive()
                            if (entryPaths == null || entry.name in entryPaths) {
                                val outFile = safeResolve(destRoot, canonicalRoot, entry.name)
                                if (entry.isDirectory) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { out ->
                                        val buf = ByteArray(32 * 1024)
                                        var read = sevenZ.read(buf)
                                        while (read > 0) {
                                            out.write(buf, 0, read)
                                            read = sevenZ.read(buf)
                                        }
                                    }
                                    count++
                                }
                                emit(
                                    FileOperationProgress(
                                        operationLabel = "Extracting 7Z",
                                        currentFileName = entry.name,
                                        completedItems = count
                                    ) to null
                                )
                            }
                            entry = sevenZ.nextEntry
                        }
                    }
                }
                ArchiveFormat.RAR -> {
                    Archive(archiveFile).use { rar ->
                        if (rar.isEncrypted) {
                            emit(
                                FileOperationProgress("Extraction failed", isRunning = false) to
                                    OperationResult.Error("Encrypted RAR archives are not supported.")
                            )
                            return@flow
                        }
                        var header = rar.nextFileHeader()
                        while (header != null) {
                            currentCoroutineContext().ensureActive()
                            val cleanName = header.fileName.replace('\\', '/')
                            if (entryPaths == null || cleanName in entryPaths) {
                                val outFile = safeResolve(destRoot, canonicalRoot, cleanName)
                                if (header.isDirectory) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { out -> rar.extractFile(header, out) }
                                    count++
                                }
                                emit(
                                    FileOperationProgress(
                                        operationLabel = "Extracting RAR",
                                        currentFileName = cleanName,
                                        completedItems = count
                                    ) to null
                                )
                            }
                            header = rar.nextFileHeader()
                        }
                    }
                }
                ArchiveFormat.TAR, ArchiveFormat.GZIP, ArchiveFormat.BZIP2, ArchiveFormat.XZ -> {
                    val lower = archiveFile.name.lowercase()
                    val isTarWrapped = format == ArchiveFormat.TAR ||
                        lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ||
                        lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ||
                        lower.endsWith(".tar.xz") || lower.endsWith(".txz")
                    val stream = wrapDecompressor(BufferedInputStream(FileInputStream(archiveFile)), format)
                    stream.use { decompressed ->
                        if (isTarWrapped) {
                            TarArchiveInputStream(decompressed).use { tar ->
                                count = extractFromArchiveStream(tar, destRoot, canonicalRoot, entryPaths) { name, done ->
                                    emit(
                                        FileOperationProgress(
                                            operationLabel = "Extracting archive",
                                            currentFileName = name,
                                            completedItems = done
                                        ) to null
                                    )
                                }
                            }
                        } else {
                            val singleName = archiveFile.name.substringBeforeLast('.').ifBlank { "extracted_file" }
                            val outFile = safeResolve(destRoot, canonicalRoot, singleName)
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { out -> decompressed.copyTo(out, 32 * 1024) }
                            count = 1
                        }
                    }
                }
                ArchiveFormat.UNKNOWN -> {
                    emit(
                        FileOperationProgress("Unsupported", isRunning = false) to
                            OperationResult.Error("Archive format not supported.")
                    )
                    return@flow
                }
            }
            emit(
                FileOperationProgress(
                    operationLabel = "Extraction complete",
                    completedItems = count,
                    totalItems = count,
                    isRunning = false
                ) to OperationResult.Success(count)
            )
        } catch (_: UnsupportedRarV5Exception) {
            emit(
                FileOperationProgress("Unsupported RAR5", isRunning = false) to
                    OperationResult.Error("RAR5 format requires an external extractor. Tap 'Open With'.")
            )
        } catch (e: Exception) {
            emit(
                FileOperationProgress("Extraction failed", isRunning = false) to
                    OperationResult.Error(e.message ?: "Archive extraction failed.", e)
            )
        }
    }.flowOn(Dispatchers.IO)

    override fun compressFiles(
        sourcePaths: List<String>,
        outputArchivePath: String,
        format: ArchiveFormat
    ): Flow<Pair<FileOperationProgress, OperationResult<String>?>> = flow {
        val sources = sourcePaths.map { File(it) }.filter { it.exists() }
        if (sources.isEmpty()) {
            emit(
                FileOperationProgress("Compression failed", isRunning = false) to
                    OperationResult.Error("No valid files selected to compress.")
            )
            return@flow
        }
        val outFile = File(outputArchivePath)
        outFile.parentFile?.mkdirs()
        val filesToPack = mutableListOf<Pair<File, String>>()
        for (src in sources) {
            if (src.isDirectory) {
                val baseParent = src.parentFile?.canonicalPath ?: ""
                src.walkTopDown().forEach { child ->
                    if (child.isFile) {
                        val rel = child.canonicalPath.removePrefix(baseParent).trimStart('/')
                        filesToPack.add(child to rel)
                    }
                }
            } else {
                filesToPack.add(src to src.name)
            }
        }
        try {
            when (format) {
                ArchiveFormat.ZIP -> {
                    ZipArchiveOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zipOut ->
                        filesToPack.forEachIndexed { idx, (file, relName) ->
                            currentCoroutineContext().ensureActive()
                            zipOut.putArchiveEntry(ZipArchiveEntry(file, relName))
                            FileInputStream(file).use { it.copyTo(zipOut, 32 * 1024) }
                            zipOut.closeArchiveEntry()
                            emit(
                                FileOperationProgress(
                                    operationLabel = "Creating ZIP",
                                    currentFileName = file.name,
                                    completedItems = idx + 1,
                                    totalItems = filesToPack.size
                                ) to null
                            )
                        }
                    }
                }
                ArchiveFormat.SEVEN_Z -> {
                    SevenZOutputFile(outFile).use { sevenZOut ->
                        filesToPack.forEachIndexed { idx, (file, relName) ->
                            currentCoroutineContext().ensureActive()
                            val entry: SevenZArchiveEntry = sevenZOut.createArchiveEntry(file, relName)
                            sevenZOut.putArchiveEntry(entry)
                            FileInputStream(file).use { input ->
                                val buf = ByteArray(32 * 1024)
                                var read = input.read(buf)
                                while (read != -1) {
                                    sevenZOut.write(buf, 0, read)
                                    read = input.read(buf)
                                }
                            }
                            sevenZOut.closeArchiveEntry()
                            emit(
                                FileOperationProgress(
                                    operationLabel = "Creating 7Z",
                                    currentFileName = file.name,
                                    completedItems = idx + 1,
                                    totalItems = filesToPack.size
                                ) to null
                            )
                        }
                    }
                }
                ArchiveFormat.TAR, ArchiveFormat.GZIP -> {
                    val baseStream = BufferedOutputStream(FileOutputStream(outFile))
                    val wrappedStream = if (format == ArchiveFormat.GZIP) GzipCompressorOutputStream(baseStream) else baseStream
                    TarArchiveOutputStream(wrappedStream).apply {
                        setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                    }.use { tarOut ->
                        filesToPack.forEachIndexed { idx, (file, relName) ->
                            currentCoroutineContext().ensureActive()
                            val entry = TarArchiveEntry(file, relName)
                            tarOut.putArchiveEntry(entry)
                            FileInputStream(file).use { it.copyTo(tarOut, 32 * 1024) }
                            tarOut.closeArchiveEntry()
                            emit(
                                FileOperationProgress(
                                    operationLabel = if (format == ArchiveFormat.GZIP) "Creating TAR.GZ" else "Creating TAR",
                                    currentFileName = file.name,
                                    completedItems = idx + 1,
                                    totalItems = filesToPack.size
                                ) to null
                            )
                        }
                    }
                }
                else -> {
                    emit(
                        FileOperationProgress("Unsupported", isRunning = false) to
                            OperationResult.Error("Creating ${format.displayName} is not supported.")
                    )
                    return@flow
                }
            }
            emit(
                FileOperationProgress(
                    operationLabel = "Archive created",
                    completedItems = filesToPack.size,
                    totalItems = filesToPack.size,
                    isRunning = false
                ) to OperationResult.Success(outFile.absolutePath)
            )
        } catch (e: Exception) {
            outFile.delete()
            emit(
                FileOperationProgress("Compression failed", isRunning = false) to
                    OperationResult.Error(e.message ?: "Failed to create archive.", e)
            )
        }
    }.flowOn(Dispatchers.IO)

    private fun listZipEntries(file: File): List<ArchiveEntry> {
        val result = mutableListOf<ArchiveEntry>()
        ZipFile(file).use { zip ->
            val enumEntries = zip.entries()
            while (enumEntries.hasMoreElements() && result.size < 2000) {
                val e = enumEntries.nextElement()
                val normalized = e.name.trimEnd('/')
                val parent = normalized.substringBeforeLast('/', "")
                result.add(
                    ArchiveEntry(
                        name = normalized.substringAfterLast('/'),
                        path = e.name,
                        parentPath = parent,
                        isDirectory = e.isDirectory,
                        compressedSizeBytes = e.compressedSize.coerceAtLeast(0L),
                        uncompressedSizeBytes = e.size.coerceAtLeast(0L),
                        lastModifiedMillis = e.time.coerceAtLeast(0L)
                    )
                )
            }
        }
        return result
    }

    private fun listSevenZEntries(file: File): List<ArchiveEntry> {
        val result = mutableListOf<ArchiveEntry>()
        SevenZFile.Builder().setFile(file).get().use { sevenZ ->
            var e = sevenZ.nextEntry
            while (e != null && result.size < 2000) {
                val normalized = e.name.trimEnd('/')
                result.add(
                    ArchiveEntry(
                        name = normalized.substringAfterLast('/'),
                        path = e.name,
                        parentPath = normalized.substringBeforeLast('/', ""),
                        isDirectory = e.isDirectory,
                        compressedSizeBytes = 0L,
                        uncompressedSizeBytes = e.size.coerceAtLeast(0L),
                        lastModifiedMillis = if (e.hasLastModifiedDate) e.lastModifiedDate.time else 0L
                    )
                )
                e = sevenZ.nextEntry
            }
        }
        return result
    }

    private fun listRarEntries(file: File): List<ArchiveEntry> {
        val result = mutableListOf<ArchiveEntry>()
        Archive(file).use { rar ->
            var h = rar.nextFileHeader()
            while (h != null && result.size < 2000) {
                val cleanPath = h.fileName.replace('\\', '/').trimEnd('/')
                result.add(
                    ArchiveEntry(
                        name = cleanPath.substringAfterLast('/'),
                        path = cleanPath,
                        parentPath = cleanPath.substringBeforeLast('/', ""),
                        isDirectory = h.isDirectory,
                        compressedSizeBytes = h.fullPackSize.coerceAtLeast(0L),
                        uncompressedSizeBytes = h.fullUnpackSize.coerceAtLeast(0L),
                        lastModifiedMillis = h.mTime?.time ?: 0L,
                        isEncrypted = h.isEncrypted
                    )
                )
                h = rar.nextFileHeader()
            }
        }
        return result
    }

    private fun listCompressedOrTarEntries(file: File, format: ArchiveFormat): List<ArchiveEntry> {
        val lower = file.name.lowercase()
        val isTar = format == ArchiveFormat.TAR ||
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ||
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ||
            lower.endsWith(".tar.xz") || lower.endsWith(".txz")
        if (!isTar) {
            return listOf(
                ArchiveEntry(
                    name = file.name.substringBeforeLast('.'),
                    path = file.name.substringBeforeLast('.'),
                    parentPath = "",
                    isDirectory = false,
                    compressedSizeBytes = file.length(),
                    uncompressedSizeBytes = 0L,
                    lastModifiedMillis = file.lastModified()
                )
            )
        }
        val result = mutableListOf<ArchiveEntry>()
        wrapDecompressor(BufferedInputStream(FileInputStream(file)), format).use { decompressed ->
            TarArchiveInputStream(decompressed).use { tar ->
                var entry = tar.nextEntry
                while (entry != null && result.size < 2000) {
                    val normalized = entry.name.trimEnd('/')
                    result.add(
                        ArchiveEntry(
                            name = normalized.substringAfterLast('/'),
                            path = entry.name,
                            parentPath = normalized.substringBeforeLast('/', ""),
                            isDirectory = entry.isDirectory,
                            compressedSizeBytes = 0L,
                            uncompressedSizeBytes = entry.size.coerceAtLeast(0L),
                            lastModifiedMillis = entry.lastModifiedDate?.time ?: 0L
                        )
                    )
                    entry = tar.nextEntry
                }
            }
        }
        return result
    }

    private fun wrapDecompressor(input: InputStream, format: ArchiveFormat): InputStream = when (format) {
        ArchiveFormat.GZIP -> GzipCompressorInputStream(input)
        ArchiveFormat.BZIP2 -> BZip2CompressorInputStream(input)
        ArchiveFormat.XZ -> XZCompressorInputStream(input)
        else -> input
    }

    private suspend fun extractFromArchiveStream(
        stream: ArchiveInputStream<*>,
        destRoot: File,
        canonicalRoot: String,
        entryPaths: Set<String>?,
        onEntry: suspend (String, Int) -> Unit
    ): Int {
        var count = 0
        var entry = stream.nextEntry
        while (entry != null) {
            currentCoroutineContext().ensureActive()
            if (entryPaths == null || entry.name in entryPaths) {
                val outFile = safeResolve(destRoot, canonicalRoot, entry.name)
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { out -> stream.copyTo(out, 32 * 1024) }
                    count++
                }
                onEntry(entry.name, count)
            }
            entry = stream.nextEntry
        }
        return count
    }

    private fun safeResolve(destRoot: File, canonicalRoot: String, entryName: String): File {
        val target = File(destRoot, entryName)
        val canonicalTarget = target.canonicalPath
        if (!canonicalTarget.startsWith(canonicalRoot + File.separator) && canonicalTarget != canonicalRoot) {
            throw SecurityException("Blocked unsafe archive entry (path traversal): $entryName")
        }
        return target
    }
}
