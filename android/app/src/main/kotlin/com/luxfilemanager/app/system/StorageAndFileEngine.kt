package com.luxfilemanager.app.system

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

object FileMetaHelper {
    private val imgExt = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic", "heif", "avif")
    private val vidExt = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "ts", "flv", "wmv")
    private val audExt = setOf("mp3", "wav", "flac", "aac", "ogg", "opus", "m4a", "wma", "amr")
    private val arcExt = setOf("zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "jar")
    private val docExt = setOf(
        "pdf", "txt", "md", "markdown", "html", "htm", "xml", "csv", "tsv", "json",
        "docx", "xlsx", "pptx", "rtf", "log", "sql", "db", "sqlite", "sqlite3"
    )

    fun ext(name: String): String {
        val i = name.lastIndexOf('.')
        return if (i <= 0 || i == name.lastIndex) "" else name.substring(i + 1).lowercase()
    }

    fun category(name: String, isDir: Boolean): String {
        if (isDir) return "OTHER"
        val e = ext(name)
        return when {
            e in imgExt -> "IMAGES"
            e in vidExt -> "VIDEOS"
            e in audExt -> "AUDIO"
            e == "apk" -> "APKS"
            e in arcExt -> "ARCHIVES"
            e in docExt -> "DOCUMENTS"
            else -> "OTHER"
        }
    }

    fun mime(name: String, fallback: String? = null): String = when (ext(name)) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "svg" -> "image/svg+xml"
        "heic" -> "image/heic"
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "aac" -> "audio/aac"
        "ogg" -> "audio/ogg"
        "opus" -> "audio/opus"
        "m4a" -> "audio/mp4"
        "pdf" -> "application/pdf"
        "txt", "log" -> "text/plain"
        "md" -> "text/markdown"
        "html", "htm" -> "text/html"
        "xml" -> "application/xml"
        "csv" -> "text/csv"
        "json" -> "application/json"
        "zip" -> "application/zip"
        "7z" -> "application/x-7z-compressed"
        "rar" -> "application/vnd.rar"
        "apk" -> "application/vnd.android.package-archive"
        else -> fallback?.takeIf { it.isNotBlank() && it != "*/*" } ?: "application/octet-stream"
    }

    fun fileToMap(file: File, favorites: Set<String>): Map<String, Any?> {
        val isDir = file.isDirectory
        val count = if (isDir) runCatching { file.list()?.size ?: 0 }.getOrDefault(0) else 0
        return mapOf(
            "id" to file.absolutePath,
            "name" to file.name.ifEmpty { "/" },
            "path" to file.absolutePath,
            "uriString" to Uri.fromFile(file).toString(),
            "parentPath" to (file.parent ?: "/"),
            "isDirectory" to isDir,
            "sizeBytes" to if (isDir) 0L else file.length().coerceAtLeast(0L),
            "lastModifiedMillis" to file.lastModified(),
            "mimeType" to if (isDir) "vnd.android.document/directory" else mime(file.name),
            "extension" to if (isDir) "" else ext(file.name),
            "category" to category(file.name, isDir),
            "childCount" to count,
            "isHidden" to file.name.startsWith("."),
            "isFavorite" to (file.absolutePath in favorites),
            "isSafUri" to false
        )
    }

    fun conflictSafeName(name: String, existing: Set<String>): String {
        if (name !in existing) return name
        val dot = name.lastIndexOf('.')
        val hasExt = dot > 0 && dot < name.length - 1
        val base = if (hasExt) name.substring(0, dot) else name
        val ext = if (hasExt) name.substring(dot) else ""
        var i = 1
        while ("$base ($i)$ext" in existing) i++
        return "$base ($i)$ext"
    }
}

class StorageAndFileEngine(
    private val context: Context,
    private val db: LuxLocalDatabase
) {
    private val trashDir: File
        get() = (context.getExternalFilesDir("lux_trash") ?: File(context.filesDir, "lux_trash")).apply { mkdirs() }

    suspend fun getDashboard(): Map<String, Any?> = withContext(Dispatchers.IO) {
        val volumes = getVolumes()
        val primaryPath = (volumes.firstOrNull()?.get("path") as? String)
            ?: Environment.getExternalStorageDirectory().absolutePath
        val stat = readStat(primaryPath)
        val recents = getRecentFiles(100)
        val counts = mutableMapOf<String, Pair<Int, Long>>()
        recents.forEach { item ->
            val cat = item["category"] as? String ?: "OTHER"
            val size = (item["sizeBytes"] as? Long) ?: 0L
            val prev = counts[cat] ?: (0 to 0L)
            counts[cat] = (prev.first + 1) to (prev.second + size)
        }
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (downloadsDir.exists()) {
            val dFiles = downloadsDir.listFiles()?.filter { it.isFile } ?: emptyList()
            counts["DOWNLOADS"] = dFiles.size to dFiles.sumOf { it.length().coerceAtLeast(0L) }
        }
        val breakdown = counts.mapValues { mapOf("count" to it.value.first, "sizeBytes" to it.value.second) }
        val quick = getQuickAccess()
        mapOf(
            "volumes" to volumes,
            "totalBytes" to stat.first,
            "freeBytes" to stat.second,
            "usedBytes" to (stat.first - stat.second).coerceAtLeast(0L),
            "breakdown" to breakdown,
            "quickFolders" to quick,
            "recentFiles" to recents.take(12),
            "favorites" to db.getFavorites(),
            "trashCount" to db.getTrashItems().size,
            "bookmarksCount" to db.getBookmarks().size
        )
    }

    fun getVolumes(): List<Map<String, Any?>> {
        val list = mutableListOf<Map<String, Any?>>()
        val seen = mutableSetOf<String>()
        val internal = Environment.getExternalStorageDirectory()
        if (internal.exists()) {
            seen.add(internal.absolutePath)
            val (total, free) = readStat(internal.absolutePath)
            list.add(
                mapOf(
                    "id" to "internal",
                    "label" to "Internal Storage",
                    "path" to internal.absolutePath,
                    "totalBytes" to total,
                    "freeBytes" to free,
                    "usedBytes" to (total - free).coerceAtLeast(0L),
                    "type" to "INTERNAL"
                )
            )
        }
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (sm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            sm.storageVolumes.forEachIndexed { idx, v ->
                val p = v.directory?.absolutePath ?: return@forEachIndexed
                if (p in seen || !File(p).exists()) return@forEachIndexed
                seen.add(p)
                val (total, free) = readStat(p)
                val desc = v.getDescription(context).orEmpty()
                val isUsb = desc.contains("usb", true) || desc.contains("otg", true)
                list.add(
                    mapOf(
                        "id" to (v.uuid ?: "vol_$idx"),
                        "label" to desc.ifBlank { if (isUsb) "USB Drive" else "SD Card" },
                        "path" to p,
                        "totalBytes" to total,
                        "freeBytes" to free,
                        "usedBytes" to (total - free).coerceAtLeast(0L),
                        "type" to if (isUsb) "USB_OTG" else if (v.isRemovable) "SD_CARD" else "INTERNAL"
                    )
                )
            }
        }
        return list
    }

    private fun getQuickAccess(): List<Map<String, Any?>> {
        val favs = db.getFavoritePaths()
        return listOf(
            "Downloads" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Documents" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            "Pictures" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "DCIM" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
            "Music" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "Movies" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        ).mapNotNull { (label, file) ->
            if (!file.exists()) return@mapNotNull null
            FileMetaHelper.fileToMap(file, favs).toMutableMap().apply { put("name", label) }
        }
    }

    suspend fun getRecentFiles(limit: Int): List<Map<String, Any?>> = withContext(Dispatchers.IO) {
        val favs = db.getFavoritePaths()
        val list = mutableListOf<Map<String, Any?>>()
        val uri = MediaStore.Files.getContentUri("external")
        val proj = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                uri,
                proj,
                "${MediaStore.Files.FileColumns.SIZE} > 0 AND ${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL",
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { c ->
                val idI = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameI = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataI = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val sizeI = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateI = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeI = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                while (c.moveToNext() && list.size < limit) {
                    val path = c.getString(dataI) ?: continue
                    val name = c.getString(nameI) ?: File(path).name
                    if (name.startsWith(".")) continue
                    val contentUri = ContentUris.withAppendedId(uri, c.getLong(idI)).toString()
                    list.add(
                        mapOf(
                            "id" to path,
                            "name" to name,
                            "path" to path,
                            "uriString" to contentUri,
                            "parentPath" to (File(path).parent ?: "/"),
                            "isDirectory" to false,
                            "sizeBytes" to c.getLong(sizeI).coerceAtLeast(0L),
                            "lastModifiedMillis" to c.getLong(dateI) * 1000L,
                            "mimeType" to FileMetaHelper.mime(name, c.getString(mimeI)),
                            "extension" to FileMetaHelper.ext(name),
                            "category" to FileMetaHelper.category(name, false),
                            "childCount" to 0,
                            "isHidden" to false,
                            "isFavorite" to (path in favs),
                            "isSafUri" to false
                        )
                    )
                }
            }
        }
        list
    }

    suspend fun getFilesByCategory(category: String): List<Map<String, Any?>> = withContext(Dispatchers.IO) {
        if (category == "FAVORITES") return@withContext db.getFavorites()
        if (category == "DOWNLOADS") {
            val favs = db.getFavoritePaths()
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            return@withContext dir.listFiles()?.filter { !it.name.startsWith(".") }
                ?.sortedByDescending { it.lastModified() }
                ?.map { FileMetaHelper.fileToMap(it, favs) } ?: emptyList()
        }
        getRecentFiles(1200).filter { category == "ALL" || it["category"] == category }
    }

    suspend fun listDirectory(path: String, showHidden: Boolean): Map<String, Any?> =
        withContext(Dispatchers.IO) {
            try {
                if (path.startsWith("content://")) {
                    return@withContext listSafDirectory(path, showHidden)
                }
                val dir = File(path)
                if (!dir.exists() || !dir.isDirectory) {
                    return@withContext mapOf("ok" to false, "error" to "Folder not found: $path")
                }
                val children = dir.listFiles()
                    ?: return@withContext mapOf(
                        "ok" to false,
                        "restricted" to true,
                        "error" to "Access denied. Grant All Files Access or open Android/data via Shizuku."
                    )
                val favs = db.getFavoritePaths()
                val items = children
                    .filter { showHidden || !it.name.startsWith(".") }
                    .map { FileMetaHelper.fileToMap(it, favs) }
                mapOf("ok" to true, "path" to dir.absolutePath, "items" to items)
            } catch (e: Exception) {
                mapOf("ok" to false, "error" to (e.message ?: "Failed to read folder."))
            }
        }

    private fun listSafDirectory(uriString: String, showHidden: Boolean): Map<String, Any?> {
        val docDir = DocumentFile.fromTreeUri(context, Uri.parse(uriString))
            ?: return mapOf("ok" to false, "error" to "Unable to access SAF folder.")
        val favs = db.getFavoritePaths()
        val items = docDir.listFiles().mapNotNull { d ->
            val name = d.name ?: return@mapNotNull null
            if (!showHidden && name.startsWith(".")) return@mapNotNull null
            val uriStr = d.uri.toString()
            mapOf(
                "id" to uriStr,
                "name" to name,
                "path" to uriStr,
                "uriString" to uriStr,
                "parentPath" to uriString,
                "isDirectory" to d.isDirectory,
                "sizeBytes" to if (d.isDirectory) 0L else d.length().coerceAtLeast(0L),
                "lastModifiedMillis" to d.lastModified(),
                "mimeType" to if (d.isDirectory) "vnd.android.document/directory" else FileMetaHelper.mime(name, d.type),
                "extension" to if (d.isDirectory) "" else FileMetaHelper.ext(name),
                "category" to FileMetaHelper.category(name, d.isDirectory),
                "childCount" to 0,
                "isHidden" to name.startsWith("."),
                "isFavorite" to (uriStr in favs),
                "isSafUri" to true
            )
        }
        return mapOf("ok" to true, "path" to uriString, "items" to items)
    }

    suspend fun createFolder(parentPath: String, name: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (clean.isEmpty() || clean.any { it in "/\\:*?\"<>|" }) {
            return@withContext mapOf("ok" to false, "error" to "Invalid folder name.")
        }
        val target = File(parentPath, clean)
        if (target.exists()) return@withContext mapOf("ok" to false, "error" to "Folder already exists.")
        if (target.mkdirs()) mapOf("ok" to true, "path" to target.absolutePath)
        else mapOf("ok" to false, "error" to "Could not create folder. Check permissions.")
    }

    suspend fun rename(path: String, newName: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty() || clean.any { it in "/\\:*?\"<>|" }) {
            return@withContext mapOf("ok" to false, "error" to "Invalid name.")
        }
        val src = File(path)
        if (!src.exists()) return@withContext mapOf("ok" to false, "error" to "File not found.")
        val dest = File(src.parentFile, clean)
        if (dest.exists()) return@withContext mapOf("ok" to false, "error" to "An item with that name already exists.")
        if (src.renameTo(dest)) mapOf("ok" to true, "path" to dest.absolutePath)
        else mapOf("ok" to false, "error" to "Rename failed.")
    }

    suspend fun copyOrMove(paths: List<String>, destDir: String, isMove: Boolean): Map<String, Any?> =
        withContext(Dispatchers.IO) {
            val dest = File(destDir)
            if (!dest.exists() || !dest.isDirectory) {
                return@withContext mapOf("ok" to false, "error" to "Destination folder unavailable.")
            }
            val existing = dest.list()?.toMutableSet() ?: mutableSetOf()
            var count = 0
            try {
                for (p in paths) {
                    val src = File(p)
                    if (!src.exists()) continue
                    val targetName = FileMetaHelper.conflictSafeName(src.name, existing)
                    existing.add(targetName)
                    val target = File(dest, targetName)
                    if (isMove) {
                        if (!src.renameTo(target)) {
                            copyRec(src, target)
                            src.deleteRecursively()
                        }
                    } else {
                        copyRec(src, target)
                    }
                    count++
                }
                mapOf("ok" to true, "count" to count)
            } catch (e: Exception) {
                mapOf("ok" to false, "error" to (e.message ?: "Operation failed."))
            }
        }

    suspend fun moveToTrash(paths: List<String>): Map<String, Any?> = withContext(Dispatchers.IO) {
        var moved = 0
        for (p in paths) {
            val src = File(p)
            if (!src.exists()) continue
            val trashTarget = File(trashDir, "${UUID.randomUUID().toString().take(8)}_${src.name}")
            val size = if (src.isDirectory) dirSize(src) else src.length()
            val ok = src.renameTo(trashTarget) || runCatching {
                copyRec(src, trashTarget)
                src.deleteRecursively()
            }.getOrDefault(false)
            if (ok) {
                db.recordTrash(
                    originalName = src.name,
                    originalPath = src.absolutePath,
                    trashPath = trashTarget.absolutePath,
                    sizeBytes = size,
                    isDirectory = trashTarget.isDirectory,
                    mimeType = FileMetaHelper.mime(src.name)
                )
                moved++
            }
        }
        if (moved == 0 && paths.isNotEmpty()) mapOf("ok" to false, "error" to "Unable to move items to Trash.")
        else mapOf("ok" to true, "count" to moved)
    }

    suspend fun deletePermanently(paths: List<String>): Map<String, Any?> = withContext(Dispatchers.IO) {
        var deleted = 0
        for (p in paths) {
            if (File(p).deleteRecursively()) deleted++
        }
        mapOf("ok" to (deleted > 0 || paths.isEmpty()), "count" to deleted)
    }

    suspend fun restoreTrash(id: Long, originalPath: String, originalName: String, trashPath: String): Map<String, Any?> =
        withContext(Dispatchers.IO) {
            val trashed = File(trashPath)
            if (!trashed.exists()) {
                db.deleteTrashRecord(id)
                return@withContext mapOf("ok" to false, "error" to "Trash item missing on disk.")
            }
            val parent = File(originalPath).parentFile?.apply { mkdirs() }
                ?: return@withContext mapOf("ok" to false, "error" to "Original folder unavailable.")
            val targetName = FileMetaHelper.conflictSafeName(originalName, parent.list()?.toSet() ?: emptySet())
            val target = File(parent, targetName)
            val ok = trashed.renameTo(target) || runCatching {
                copyRec(trashed, target)
                trashed.deleteRecursively()
            }.getOrDefault(false)
            if (!ok) return@withContext mapOf("ok" to false, "error" to "Failed to restore item.")
            db.deleteTrashRecord(id)
            mapOf("ok" to true, "path" to target.absolutePath)
        }

    suspend fun emptyTrash(): Map<String, Any?> = withContext(Dispatchers.IO) {
        val count = db.getTrashItems().size
        trashDir.listFiles()?.forEach { it.deleteRecursively() }
        db.clearTrashRecords()
        mapOf("ok" to true, "count" to count)
    }

    suspend fun search(rootPath: String, query: String, showHidden: Boolean): List<Map<String, Any?>> =
        withContext(Dispatchers.IO) {
            val needle = query.trim().lowercase()
            if (needle.isEmpty()) return@withContext emptyList()
            db.saveSearch(query)
            val favs = db.getFavoritePaths()
            val out = mutableListOf<Map<String, Any?>>()
            val q = ArrayDeque<File>()
            q.add(File(rootPath))
            while (q.isNotEmpty() && out.size < 400) {
                val cur = q.removeFirst()
                val kids = cur.listFiles() ?: continue
                for (k in kids) {
                    if (!showHidden && k.name.startsWith(".")) continue
                    if (k.name.lowercase().contains(needle)) {
                        out.add(FileMetaHelper.fileToMap(k, favs))
                        if (out.size >= 400) break
                    }
                    if (k.isDirectory && !k.absolutePath.contains("/Android/data")) q.add(k)
                }
            }
            out
        }

    fun shareFile(paths: List<String>): Map<String, Any?> {
        val uris = ArrayList<Uri>()
        paths.forEach { p ->
            val f = File(p)
            if (f.exists() && f.isFile) {
                uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f))
            }
        }
        if (uris.isEmpty()) return mapOf("ok" to false, "error" to "No shareable files selected.")
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = FileMetaHelper.mime(paths.first())
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            mapOf("ok" to true)
        }.getOrElse { mapOf("ok" to false, "error" to (it.message ?: "Share failed.")) }
    }

    fun openWith(path: String): Map<String, Any?> {
        val f = File(path)
        if (!f.exists()) return mapOf("ok" to false, "error" to "File not found.")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, FileMetaHelper.mime(f.name))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, "Open with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            mapOf("ok" to true)
        } catch (_: ActivityNotFoundException) {
            mapOf("ok" to false, "error" to "No app installed to open this file type.")
        }
    }

    fun installApk(path: String): Map<String, Any?> {
        val f = File(path)
        if (!f.exists()) return mapOf("ok" to false, "error" to "APK not found.")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return mapOf("ok" to false, "error" to "Enable 'Install unknown apps' for Lux Files, then retry.")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            mapOf("ok" to true)
        }.getOrElse { mapOf("ok" to false, "error" to (it.message ?: "Installer launch failed.")) }
    }

    private fun readStat(path: String): Pair<Long, Long> = runCatching {
        val s = StatFs(path); s.totalBytes to s.availableBytes
    }.getOrDefault(0L to 0L)

    private fun dirSize(dir: File): Long {
        var total = 0L
        dir.walkTopDown().maxDepth(16).forEach { if (it.isFile) total += it.length().coerceAtLeast(0L) }
        return total
    }

    private fun copyRec(src: File, dest: File) {
        if (src.isDirectory) {
            dest.mkdirs()
            src.listFiles()?.forEach { copyRec(it, File(dest, it.name)) }
        } else {
            src.inputStream().use { input -> dest.outputStream().use { output -> input.copyTo(output, 64 * 1024) } }
        }
    }
}
