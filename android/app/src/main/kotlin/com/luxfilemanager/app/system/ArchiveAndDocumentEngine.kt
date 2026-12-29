package com.luxfilemanager.app.system

import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Xml
import com.github.junrar.Archive
import com.github.junrar.exception.UnsupportedRarV5Exception
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

class ArchiveAndDocumentEngine(private val context: Context) {

    // -------- CHECKSUM --------
    suspend fun computeHash(path: String, algorithm: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists() || !f.isFile) return@withContext mapOf("ok" to false, "error" to "File not found.")
        runCatching {
            val md = MessageDigest.getInstance(algorithm)
            val buf = ByteArray(64 * 1024)
            f.inputStream().use { input ->
                var n = input.read(buf)
                while (n != -1) { md.update(buf, 0, n); n = input.read(buf) }
            }
            mapOf(
                "ok" to true,
                "algorithm" to algorithm,
                "hexDigest" to md.digest().joinToString("") { "%02x".format(it) },
                "fileName" to f.name,
                "sizeBytes" to f.length()
            )
        }.getOrElse { mapOf("ok" to false, "error" to (it.message ?: "Checksum failed.")) }
    }

    // -------- ANALYZER --------
    suspend fun analyzeStorage(rootPath: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        val kids = root.listFiles()
            ?: return@withContext mapOf("ok" to false, "error" to "Storage permission needed.")
        val raw = mutableListOf<Triple<String, String, Pair<Long, Int>>>()
        for (c in kids) {
            if (c.name == "Android") continue
            var sz = 0L; var cnt = 0
            walkFiles(c) { f -> sz += f.length().coerceAtLeast(0L); cnt++ }
            raw.add(Triple(c.name, c.absolutePath, sz to cnt))
        }
        val total = raw.sumOf { it.third.first }.coerceAtLeast(1L)
        val sorted = raw.sortedByDescending { it.third.first }.map {
            mapOf(
                "name" to it.first,
                "path" to it.second,
                "sizeBytes" to it.third.first,
                "fileCount" to it.third.second,
                "fraction" to (it.third.first.toDouble() / total.toDouble()).coerceIn(0.0, 1.0)
            )
        }
        mapOf("ok" to true, "folders" to sorted)
    }

    suspend fun findLargeFiles(rootPath: String, minBytes: Long): List<Map<String, Any?>> =
        withContext(Dispatchers.IO) {
            val out = mutableListOf<Map<String, Any?>>()
            walkFiles(File(rootPath)) { f ->
                if (f.length() >= minBytes) out.add(FileMetaHelper.fileToMap(f, emptySet()))
            }
            out.sortedByDescending { it["sizeBytes"] as Long }.take(300)
        }

    suspend fun findDuplicates(rootPath: String): List<Map<String, Any?>> = withContext(Dispatchers.IO) {
        val bySize = HashMap<Long, MutableList<File>>()
        walkFiles(File(rootPath)) { f ->
            if (f.length() >= 1024L) bySize.getOrPut(f.length()) { mutableListOf() }.add(f)
        }
        val byHash = HashMap<String, MutableList<File>>()
        bySize.values.filter { it.size >= 2 }.forEach { group ->
            group.forEach { f ->
                val h = runCatching {
                    val md = MessageDigest.getInstance("SHA-256")
                    val buf = ByteArray(64 * 1024)
                    f.inputStream().use { inp -> var n = inp.read(buf); while (n != -1) { md.update(buf, 0, n); n = inp.read(buf) } }
                    md.digest().joinToString("") { "%02x".format(it) }
                }.getOrNull()
                if (h != null) byHash.getOrPut(h) { mutableListOf() }.add(f)
            }
        }
        byHash.entries.filter { it.value.size >= 2 }.map { (sha, files) ->
            val sorted = files.sortedByDescending { it.lastModified() }
            val size = sorted.first().length()
            mapOf(
                "sha256" to sha,
                "sizeBytes" to size,
                "wastedBytes" to size * (sorted.size - 1),
                "files" to sorted.map { FileMetaHelper.fileToMap(it, emptySet()) }
            )
        }.sortedByDescending { it["wastedBytes"] as Long }
    }

    suspend fun findEmptyFolders(rootPath: String): List<Map<String, Any?>> = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        val out = mutableListOf<Map<String, Any?>>()
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (stack.isNotEmpty() && out.size < 300) {
            val d = stack.removeLast()
            if (d.absolutePath.contains("/Android/data") || d.absolutePath.contains("/Android/obb")) continue
            val kids = d.listFiles() ?: continue
            if (kids.isEmpty() && d.absolutePath != root.absolutePath) out.add(FileMetaHelper.fileToMap(d, emptySet()))
            else kids.filter { it.isDirectory }.forEach(stack::add)
        }
        out
    }

    // -------- PDF --------
    suspend fun getPdfInfo(path: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists()) return@withContext mapOf("ok" to false, "error" to "PDF not found.")
        runCatching {
            ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r -> mapOf("ok" to true, "pageCount" to r.pageCount) }
            }
        }.getOrElse { mapOf("ok" to false, "error" to (it.message ?: "Unable to open PDF.")) }
    }

    suspend fun renderPdfPage(path: String, pageIndex: Int): Map<String, Any?> = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r ->
                    val safeIdx = pageIndex.coerceIn(0, (r.pageCount - 1).coerceAtLeast(0))
                    r.openPage(safeIdx).use { p ->
                        val w = 1280
                        val h = (p.height * (w.toFloat() / p.width.coerceAtLeast(1))).toInt().coerceIn(200, 2400)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val out = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
                        bmp.recycle()
                        mapOf("ok" to true, "bytes" to out.toByteArray(), "pageCount" to r.pageCount, "pageIndex" to safeIdx)
                    }
                }
            }
        }.getOrElse { mapOf("ok" to false, "error" to (it.message ?: "Failed to render PDF page.")) }
    }

    // -------- DOCUMENTS --------
    suspend fun loadDocumentPreview(path: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists()) return@withContext mapOf("ok" to false, "error" to "File not found.")
        val ext = FileMetaHelper.ext(f.name)
        try {
            when (ext) {
                "txt", "log", "md", "markdown", "html", "htm", "xml", "sql" -> {
                    val text = readBounded(f)
                    mapOf("ok" to true, "kind" to ext.uppercase(), "text" to text, "truncated" to (f.length() > 512 * 1024))
                }
                "json" -> {
                    val raw = readBounded(f).trim()
                    val pretty = runCatching {
                        if (raw.startsWith("{")) JSONObject(raw).toString(2)
                        else if (raw.startsWith("[")) JSONArray(raw).toString(2) else raw
                    }.getOrDefault(raw)
                    mapOf("ok" to true, "kind" to "JSON", "text" to pretty, "truncated" to (f.length() > 512 * 1024))
                }
                "csv", "tsv" -> {
                    val delim = if (ext == "tsv") '\t' else ','
                    val rows = f.bufferedReader().useLines { lines ->
                        lines.take(250).map { it.split(delim) }.toList()
                    }
                    mapOf("ok" to true, "kind" to "TABLE", "rows" to rows)
                }
                "docx" -> mapOf("ok" to true, "kind" to "TEXT", "text" to parseDocx(f))
                "xlsx" -> mapOf("ok" to true, "kind" to "TEXT", "text" to parseXlsxText(f))
                "pptx" -> mapOf("ok" to true, "kind" to "TEXT", "text" to parsePptxText(f))
                "rtf" -> {
                    val clean = readBounded(f)
                        .replace(Regex("\\\\par\\b|\\\\line\\b"), "\n")
                        .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
                        .replace("{", "").replace("}", "").trim()
                    mapOf("ok" to true, "kind" to "TEXT", "text" to clean)
                }
                "apk" -> parseApk(f)
                "db", "sqlite", "sqlite3" -> parseSqlite(f)
                else -> mapOf(
                    "ok" to true,
                    "kind" to "UNSUPPORTED",
                    "extension" to ext.uppercase().ifBlank { "FILE" },
                    "message" to "No built-in preview for this format. Tap Open With to launch an external app."
                )
            }
        } catch (e: Exception) {
            mapOf("ok" to false, "error" to (e.message ?: "Preview failed."))
        }
    }

    // -------- ARCHIVES --------
    suspend fun listArchive(path: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists()) return@withContext mapOf("ok" to false, "error" to "Archive not found.")
        val lower = f.name.lowercase()
        try {
            val entries = when {
                lower.endsWith(".zip") || lower.endsWith(".jar") || lower.endsWith(".apk") -> {
                    ZipFile(f).use { z ->
                        z.entries().toList().take(1500).map {
                            mapOf("name" to it.name.trimEnd('/').substringAfterLast('/'), "path" to it.name, "isDirectory" to it.isDirectory, "sizeBytes" to it.size.coerceAtLeast(0L))
                        }
                    }
                }
                lower.endsWith(".7z") -> SevenZFile.Builder().setFile(f).get().use { s ->
                    val list = mutableListOf<Map<String, Any?>>()
                    var e = s.nextEntry
                    while (e != null && list.size < 1500) {
                        list.add(mapOf("name" to e.name.trimEnd('/').substringAfterLast('/'), "path" to e.name, "isDirectory" to e.isDirectory, "sizeBytes" to e.size.coerceAtLeast(0L)))
                        e = s.nextEntry
                    }
                    list
                }
                lower.endsWith(".rar") -> Archive(f).use { r ->
                    val list = mutableListOf<Map<String, Any?>>()
                    var h = r.nextFileHeader()
                    while (h != null && list.size < 1500) {
                        val p = h.fileName.replace('\\', '/')
                        list.add(mapOf("name" to p.trimEnd('/').substringAfterLast('/'), "path" to p, "isDirectory" to h.isDirectory, "sizeBytes" to h.fullUnpackSize.coerceAtLeast(0L)))
                        h = r.nextFileHeader()
                    }
                    list
                }
                lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz") || lower.endsWith(".tar.bz2") || lower.endsWith(".tar.xz") -> {
                    val base = BufferedInputStream(FileInputStream(f))
                    val stream = when {
                        lower.endsWith(".gz") || lower.endsWith(".tgz") -> GzipCompressorInputStream(base)
                        lower.endsWith(".bz2") -> BZip2CompressorInputStream(base)
                        lower.endsWith(".xz") -> XZCompressorInputStream(base)
                        else -> base
                    }
                    stream.use { dec ->
                        TarArchiveInputStream(dec).use { tar ->
                            val list = mutableListOf<Map<String, Any?>>()
                            var e = tar.nextEntry
                            while (e != null && list.size < 1500) {
                                list.add(mapOf("name" to e.name.trimEnd('/').substringAfterLast('/'), "path" to e.name, "isDirectory" to e.isDirectory, "sizeBytes" to e.size.coerceAtLeast(0L)))
                                e = tar.nextEntry
                            }
                            list
                        }
                    }
                }
                else -> return@withContext mapOf("ok" to false, "error" to "Unsupported archive format.")
            }
            mapOf("ok" to true, "entries" to entries)
        } catch (_: UnsupportedRarV5Exception) {
            mapOf("ok" to false, "error" to "RAR5 archives require an external extractor. Use Open With.")
        } catch (e: Exception) {
            mapOf("ok" to false, "error" to (e.message ?: "Failed to read archive."))
        }
    }

    suspend fun extractArchive(path: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        val f = File(path)
        val dest = File(f.parentFile, f.nameWithoutExtension).apply { mkdirs() }
        val rootCanon = dest.canonicalPath
        val lower = f.name.lowercase()
        var count = 0
        try {
            when {
                lower.endsWith(".zip") || lower.endsWith(".jar") -> ZipFile(f).use { z ->
                    z.entries().toList().forEach { e ->
                        val out = safeTarget(dest, rootCanon, e.name)
                        if (e.isDirectory) out.mkdirs() else {
                            out.parentFile?.mkdirs()
                            z.getInputStream(e).use { inp -> FileOutputStream(out).use { inp.copyTo(it, 32 * 1024) } }
                            count++
                        }
                    }
                }
                lower.endsWith(".7z") -> SevenZFile.Builder().setFile(f).get().use { s ->
                    var e = s.nextEntry
                    val buf = ByteArray(32 * 1024)
                    while (e != null) {
                        val out = safeTarget(dest, rootCanon, e.name)
                        if (e.isDirectory) out.mkdirs() else {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).use { o -> var r = s.read(buf); while (r > 0) { o.write(buf, 0, r); r = s.read(buf) } }
                            count++
                        }
                        e = s.nextEntry
                    }
                }
                lower.endsWith(".rar") -> Archive(f).use { r ->
                    if (r.isEncrypted) return@withContext mapOf("ok" to false, "error" to "Encrypted RAR not supported.")
                    var h = r.nextFileHeader()
                    while (h != null) {
                        val out = safeTarget(dest, rootCanon, h.fileName.replace('\\', '/'))
                        if (h.isDirectory) out.mkdirs() else {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).use { o -> r.extractFile(h, o) }
                            count++
                        }
                        h = r.nextFileHeader()
                    }
                }
                else -> {
                    val base = BufferedInputStream(FileInputStream(f))
                    val dec = when {
                        lower.endsWith(".gz") || lower.endsWith(".tgz") -> GzipCompressorInputStream(base)
                        lower.endsWith(".bz2") -> BZip2CompressorInputStream(base)
                        lower.endsWith(".xz") -> XZCompressorInputStream(base)
                        else -> base
                    }
                    dec.use { d ->
                        TarArchiveInputStream(d).use { tar ->
                            var e = tar.nextEntry
                            while (e != null) {
                                val out = safeTarget(dest, rootCanon, e.name)
                                if (e.isDirectory) out.mkdirs() else {
                                    out.parentFile?.mkdirs()
                                    FileOutputStream(out).use { o -> tar.copyTo(o, 32 * 1024) }
                                    count++
                                }
                                e = tar.nextEntry
                            }
                        }
                    }
                }
            }
            mapOf("ok" to true, "count" to count, "destination" to dest.absolutePath)
        } catch (_: UnsupportedRarV5Exception) {
            mapOf("ok" to false, "error" to "RAR5 requires an external extractor.")
        } catch (e: Exception) {
            mapOf("ok" to false, "error" to (e.message ?: "Extraction failed."))
        }
    }

    suspend fun compressFiles(paths: List<String>, outPath: String, format: String): Map<String, Any?> =
        withContext(Dispatchers.IO) {
            val outFile = File(outPath)
            val packed = mutableListOf<Pair<File, String>>()
            paths.map(::File).filter(File::exists).forEach { src ->
                if (src.isDirectory) {
                    val base = src.parentFile?.canonicalPath ?: ""
                    src.walkTopDown().filter(File::isFile).forEach {
                        packed.add(it to it.canonicalPath.removePrefix(base).trimStart('/'))
                    }
                } else packed.add(src to src.name)
            }
            if (packed.isEmpty()) return@withContext mapOf("ok" to false, "error" to "No valid files to compress.")
            try {
                when (format.uppercase()) {
                    "ZIP" -> ZipArchiveOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { z ->
                        packed.forEach { (f, rel) ->
                            z.putArchiveEntry(ZipArchiveEntry(f, rel))
                            f.inputStream().use { it.copyTo(z, 32 * 1024) }
                            z.closeArchiveEntry()
                        }
                    }
                    "7Z" -> SevenZOutputFile(outFile).use { s ->
                        val buf = ByteArray(32 * 1024)
                        packed.forEach { (f, rel) ->
                            s.putArchiveEntry(s.createArchiveEntry(f, rel))
                            f.inputStream().use { inp -> var r = inp.read(buf); while (r != -1) { s.write(buf, 0, r); r = inp.read(buf) } }
                            s.closeArchiveEntry()
                        }
                    }
                    "TAR.GZ", "GZ" -> TarArchiveOutputStream(GzipCompressorOutputStream(BufferedOutputStream(FileOutputStream(outFile)))).use { t ->
                        t.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                        packed.forEach { (f, rel) ->
                            t.putArchiveEntry(TarArchiveEntry(f, rel))
                            f.inputStream().use { it.copyTo(t, 32 * 1024) }
                            t.closeArchiveEntry()
                        }
                    }
                }
                mapOf("ok" to true, "outputPath" to outFile.absolutePath, "count" to packed.size)
            } catch (e: Exception) {
                outFile.delete()
                mapOf("ok" to false, "error" to (e.message ?: "Compression failed."))
            }
        }

    private fun readBounded(f: File): String {
        val cap = minOf(f.length(), 512L * 1024L).toInt()
        val buf = ByteArray(cap)
        var offset = 0
        f.inputStream().use { input ->
            while (offset < cap) {
                val read = input.read(buf, offset, cap - offset)
                if (read <= 0) break
                offset += read
            }
        }
        return String(buf, 0, offset, Charsets.UTF_8)
    }

    private fun parseDocx(f: File): String = ZipFile(f).use { z ->
        val e = z.getEntry("word/document.xml") ?: return "Invalid DOCX file."
        val sb = StringBuilder()
        z.getInputStream(e).use { inp ->
            val p = Xml.newPullParser()
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            p.setInput(inp, "UTF-8")
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT && sb.length < 150_000) {
                val tag = p.name?.substringAfter(':') ?: ""
                if (ev == XmlPullParser.START_TAG && tag == "t") sb.append(p.nextText())
                else if (ev == XmlPullParser.END_TAG && tag == "p") sb.append("\n\n")
                ev = p.next()
            }
        }
        sb.toString().trim()
    }

    private fun parseXlsxText(f: File): String = ZipFile(f).use { z ->
        val sb = StringBuilder()
        z.entries().toList().filter { it.name.startsWith("xl/worksheets/sheet") && it.name.endsWith(".xml") }
            .take(5).forEachIndexed { idx, e ->
                sb.append("=== Sheet ${idx + 1} ===\n")
                z.getInputStream(e).use { inp ->
                    val p = Xml.newPullParser()
                    p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                    p.setInput(inp, "UTF-8")
                    var ev = p.eventType
                    while (ev != XmlPullParser.END_DOCUMENT && sb.length < 100_000) {
                        val tag = p.name?.substringAfter(':') ?: ""
                        if (ev == XmlPullParser.START_TAG && (tag == "v" || tag == "t")) sb.append(p.nextText()).append(" | ")
                        else if (ev == XmlPullParser.END_TAG && tag == "row") sb.append("\n")
                        ev = p.next()
                    }
                }
                sb.append("\n")
            }
        sb.toString().trim()
    }

    private fun parsePptxText(f: File): String = ZipFile(f).use { z ->
        val sb = StringBuilder()
        z.entries().toList().filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
            .sortedBy { it.name.filter(Char::isDigit).toIntOrNull() ?: 999 }.take(60).forEachIndexed { idx, e ->
                sb.append("— Slide ${idx + 1} —\n")
                z.getInputStream(e).use { inp ->
                    val p = Xml.newPullParser()
                    p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                    p.setInput(inp, "UTF-8")
                    var ev = p.eventType
                    while (ev != XmlPullParser.END_DOCUMENT) {
                        if (ev == XmlPullParser.START_TAG && p.name?.substringAfter(':') == "t") {
                            sb.append(p.nextText()).append("\n")
                        }
                        ev = p.next()
                    }
                }
                sb.append("\n")
            }
        sb.toString().trim()
    }

    @Suppress("DEPRECATION")
    private fun parseApk(f: File): Map<String, Any?> {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(f.absolutePath, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else pm.getPackageArchiveInfo(f.absolutePath, PackageManager.GET_PERMISSIONS)
        val app = info?.applicationInfo?.apply { sourceDir = f.absolutePath; publicSourceDir = f.absolutePath }
        val appName = app?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() } ?: f.nameWithoutExtension
        val vCode = if (info == null) 0L else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
        return mapOf(
            "ok" to true,
            "kind" to "APK",
            "appName" to appName,
            "packageName" to (info?.packageName ?: "Unknown"),
            "versionName" to (info?.versionName ?: "—"),
            "versionCode" to vCode,
            "minSdk" to (app?.minSdkVersion ?: 0),
            "targetSdk" to (app?.targetSdkVersion ?: 0),
            "sizeBytes" to f.length(),
            "permissions" to (info?.requestedPermissions?.take(60)?.toList() ?: emptyList<String>())
        )
    }

    private fun parseSqlite(f: File): Map<String, Any?> {
        SQLiteDatabase.openDatabase(f.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val sb = StringBuilder()
            sb.append("SQLite v${db.version} · Page size ${db.pageSize} B\n\n")
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name", null).use { c ->
                while (c.moveToNext()) {
                    val tbl = c.getString(0)
                    val cnt = runCatching {
                        db.rawQuery("SELECT COUNT(*) FROM \"$tbl\"", null).use { r -> if (r.moveToFirst()) r.getLong(0) else 0L }
                    }.getOrDefault(0L)
                    sb.append("• $tbl ($cnt rows)\n")
                }
            }
            return mapOf("ok" to true, "kind" to "TEXT", "text" to sb.toString().trim())
        }
    }

    private fun safeTarget(destRoot: File, canonicalRoot: String, name: String): File {
        val target = File(destRoot, name)
        val canon = target.canonicalPath
        if (!canon.startsWith(canonicalRoot + File.separator) && canon != canonicalRoot) {
            throw SecurityException("Blocked archive path traversal: $name")
        }
        return target
    }

    private fun walkFiles(root: File, onFile: (File) -> Unit) {
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (stack.isNotEmpty()) {
            val cur = stack.removeLast()
            val p = cur.absolutePath
            if (p.contains("/Android/data") || p.contains("/Android/obb")) continue
            val kids = cur.listFiles() ?: continue
            for (c in kids) {
                if (c.isDirectory) {
                    if (runCatching { c.canonicalPath == c.absolutePath }.getOrDefault(false)) stack.add(c)
                } else if (c.isFile) onFile(c)
            }
        }
    }
}
