package com.luxfilemanager.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.util.Xml
import com.luxfilemanager.domain.model.AabInfo
import com.luxfilemanager.domain.model.AabModuleInfo
import com.luxfilemanager.domain.model.ApkInfo
import com.luxfilemanager.domain.model.DocumentPreview
import com.luxfilemanager.domain.model.DocxBlock
import com.luxfilemanager.domain.model.FileKind
import com.luxfilemanager.domain.model.OperationResult
import com.luxfilemanager.domain.model.PptxSlide
import com.luxfilemanager.domain.model.SqliteTableInfo
import com.luxfilemanager.domain.model.XlsxSheet
import com.luxfilemanager.domain.repository.DocumentRepository
import com.luxfilemanager.domain.util.FileClassifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : DocumentRepository {

    companion object {
        private const val MAX_TEXT_BYTES = 512 * 1024 // 512 KB cap for 2GB RAM safety
        private const val MAX_CSV_ROWS = 500
        private const val MAX_DOC_BLOCKS = 800
    }

    override suspend fun loadPreview(filePath: String, mimeType: String): OperationResult<DocumentPreview> =
        withContext(Dispatchers.IO) {
            val file = File(filePath)
            if (!file.exists()) return@withContext OperationResult.Error("File not found.")
            val kind = FileClassifier.classifyKind(file.name, false)
            val ext = FileClassifier.extractExtension(file.name)
            try {
                val preview: DocumentPreview = when (kind) {
                    FileKind.TEXT, FileKind.LOG -> {
                        val (text, truncated) = readBoundedText(file)
                        DocumentPreview.PlainText(text, truncated, text.lines().size)
                    }
                    FileKind.MARKDOWN -> {
                        val (text, truncated) = readBoundedText(file)
                        DocumentPreview.Markdown(text, truncated)
                    }
                    FileKind.JSON -> {
                        val (raw, truncated) = readBoundedText(file)
                        val formatted = formatJsonSafe(raw)
                        DocumentPreview.Code("JSON", formatted, truncated)
                    }
                    FileKind.XML -> {
                        val (raw, truncated) = readBoundedText(file)
                        DocumentPreview.Code("XML", raw, truncated)
                    }
                    FileKind.SQL -> {
                        val (raw, truncated) = readBoundedText(file)
                        DocumentPreview.Code("SQL", raw, truncated)
                    }
                    FileKind.HTML -> {
                        val (raw, truncated) = readBoundedText(file)
                        DocumentPreview.Html(raw, file.parentFile?.toURI()?.toString(), truncated)
                    }
                    FileKind.CSV -> parseCsv(file, if (ext == "tsv") '\t' else ',')
                    FileKind.DOCX -> parseDocx(file)
                    FileKind.XLSX -> parseXlsx(file)
                    FileKind.PPTX -> parsePptx(file)
                    FileKind.RTF -> parseRtf(file)
                    FileKind.APK -> parseApk(file)
                    FileKind.AAB -> parseAab(file)
                    FileKind.DATABASE -> parseSqlite(file)
                    else -> DocumentPreview.Unsupported(
                        extension = ext.uppercase().ifBlank { "FILE" },
                        mimeType = mimeType,
                        reason = "This format does not have a built-in viewer yet. Open it with an installed app."
                    )
                }
                OperationResult.Success(preview)
            } catch (e: Exception) {
                OperationResult.Error(e.message ?: "Unable to parse document.", e)
            }
        }

    private fun readBoundedText(file: File): Pair<String, Boolean> {
        val truncated = file.length() > MAX_TEXT_BYTES
        val bytes = file.inputStream().use { input ->
            val targetSize = minOf(file.length(), MAX_TEXT_BYTES.toLong()).toInt()
            val buf = ByteArray(targetSize)
            var total = 0
            while (total < targetSize) {
                val read = input.read(buf, total, targetSize - total)
                if (read <= 0) break
                total += read
            }
            buf.copyOf(total)
        }
        return bytes.toString(Charsets.UTF_8) to truncated
    }

    private fun formatJsonSafe(raw: String): String {
        val trimmed = raw.trim()
        return runCatching {
            when {
                trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
                trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
                else -> raw
            }
        }.getOrDefault(raw)
    }

    private fun parseCsv(file: File, delimiter: Char): DocumentPreview.Csv {
        val rows = mutableListOf<List<String>>()
        var truncated = false
        file.bufferedReader(Charsets.UTF_8).use { reader ->
            var line = reader.readLine()
            while (line != null) {
                if (rows.size >= MAX_CSV_ROWS + 1) {
                    truncated = true
                    break
                }
                rows.add(splitCsvLine(line, delimiter))
                line = reader.readLine()
            }
        }
        val headers = rows.firstOrNull() ?: emptyList()
        val body = if (rows.size > 1) rows.drop(1) else emptyList()
        return DocumentPreview.Csv(headers, body, truncated)
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    cells.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        cells.add(current.toString())
        return cells
    }

    private fun parseDocx(file: File): DocumentPreview {
        ZipFile(file).use { zip ->
            val docEntry = zip.getEntry("word/document.xml")
                ?: return DocumentPreview.Unsupported("DOCX", "application/vnd.openxmlformats", "Invalid DOCX structure (missing word/document.xml).")
            val blocks = mutableListOf<DocxBlock>()
            var truncated = false
            zip.getInputStream(docEntry).use { stream ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(stream, "UTF-8")
                var event = parser.eventType
                val paragraph = StringBuilder()
                var isHeading = false
                var headingLevel = 0
                var isListItem = false
                while (event != XmlPullParser.END_DOCUMENT) {
                    val tag = parser.name?.substringAfter(':') ?: ""
                    when (event) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "p" -> {
                                paragraph.clear()
                                isHeading = false
                                headingLevel = 0
                                isListItem = false
                            }
                            "pStyle" -> {
                                val styleVal = parser.getAttributeValue(null, "w:val")
                                    ?: parser.getAttributeValue(null, "val") ?: ""
                                if (styleVal.startsWith("Heading", ignoreCase = true)) {
                                    isHeading = true
                                    headingLevel = styleVal.filter { it.isDigit() }.toIntOrNull() ?: 1
                                }
                            }
                            "numPr" -> isListItem = true
                            "t" -> {
                                val txt = parser.nextText()
                                paragraph.append(txt)
                            }
                            "tab" -> paragraph.append("\t")
                            "br" -> paragraph.append("\n")
                        }
                        XmlPullParser.END_TAG -> if (tag == "p") {
                            val text = paragraph.toString().trim()
                            if (text.isNotEmpty()) {
                                if (blocks.size >= MAX_DOC_BLOCKS) {
                                    truncated = true
                                    break
                                }
                                blocks.add(DocxBlock(text, isHeading, headingLevel, isListItem))
                            }
                        }
                    }
                    event = parser.next()
                }
            }
            return DocumentPreview.Docx(blocks, truncated)
        }
    }

    private fun parseXlsx(file: File): DocumentPreview {
        ZipFile(file).use { zip ->
            val sharedStrings = zip.getEntry("xl/sharedStrings.xml")?.let { entry ->
                zip.getInputStream(entry).use(::readSharedStrings)
            } ?: emptyList()

            val sheetNames = zip.getEntry("xl/workbook.xml")?.let { entry ->
                zip.getInputStream(entry).use(::readWorkbookSheetNames)
            } ?: emptyList()

            val sheetEntries = zip.entries().toList()
                .filter { it.name.startsWith("xl/worksheets/sheet") && it.name.endsWith(".xml") }
                .sortedBy { it.name.filter(Char::isDigit).toIntOrNull() ?: 999 }
                .take(8)

            var truncated = false
            val sheets = sheetEntries.mapIndexed { idx, entry ->
                val (rows, wasTrunc) = zip.getInputStream(entry).use { readWorksheetRows(it, sharedStrings) }
                if (wasTrunc) truncated = true
                XlsxSheet(
                    name = sheetNames.getOrNull(idx) ?: "Sheet ${idx + 1}",
                    rows = rows
                )
            }
            if (sheets.isEmpty()) {
                return DocumentPreview.Unsupported("XLSX", "application/vnd.openxmlformats", "No readable worksheets found.")
            }
            return DocumentPreview.Xlsx(sheets, truncated)
        }
    }

    private fun readSharedStrings(stream: InputStream): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")
        var event = parser.eventType
        val sb = StringBuilder()
        var inSi = false
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "si" -> { inSi = true; sb.clear() }
                    "t" -> if (inSi) sb.append(parser.nextText())
                }
                XmlPullParser.END_TAG -> if (tag == "si") {
                    inSi = false
                    list.add(sb.toString())
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun readWorkbookSheetNames(stream: InputStream): List<String> {
        val names = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && (parser.name?.substringAfter(':') == "sheet")) {
                parser.getAttributeValue(null, "name")?.let(names::add)
            }
            event = parser.next()
        }
        return names
    }

    private fun readWorksheetRows(
        stream: InputStream,
        sharedStrings: List<String>
    ): Pair<List<List<String>>, Boolean> {
        val rows = mutableListOf<List<String>>()
        var truncated = false
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")
        var event = parser.eventType
        val currentRow = mutableListOf<String>()
        var cellType: String? = null
        var cellValue = ""
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':') ?: ""
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "row" -> currentRow.clear()
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t")
                        cellValue = ""
                    }
                    "v", "t" -> {
                        val raw = parser.nextText()
                        cellValue = if (cellType == "s") {
                            raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                        } else {
                            raw
                        }
                    }
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "c" -> currentRow.add(cellValue)
                    "row" -> {
                        if (currentRow.any { it.isNotBlank() }) {
                            if (rows.size >= 250) {
                                truncated = true
                                break
                            }
                            rows.add(currentRow.toList())
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows to truncated
    }

    private fun parsePptx(file: File): DocumentPreview {
        ZipFile(file).use { zip ->
            val slideEntries = zip.entries().toList()
                .filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
                .sortedBy { it.name.filter(Char::isDigit).toIntOrNull() ?: 999 }
            val truncated = slideEntries.size > 100
            val slides = slideEntries.take(100).mapIndexed { index, entry ->
                val lines = mutableListOf<String>()
                zip.getInputStream(entry).use { stream ->
                    val parser = Xml.newPullParser()
                    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                    parser.setInput(stream, "UTF-8")
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        if (event == XmlPullParser.START_TAG && parser.name?.substringAfter(':') == "t") {
                            val txt = parser.nextText().trim()
                            if (txt.isNotEmpty()) lines.add(txt)
                        }
                        event = parser.next()
                    }
                }
                PptxSlide(number = index + 1, lines = lines)
            }
            return DocumentPreview.Pptx(slides, truncated)
        }
    }

    private fun parseRtf(file: File): DocumentPreview.Rtf {
        val (raw, truncated) = readBoundedText(file)
        val cleaned = raw
            .replace(Regex("\\\\par\\b"), "\n")
            .replace(Regex("\\\\line\\b"), "\n")
            .replace(Regex("\\\\tab\\b"), "\t")
            .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "")
            .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
            .replace("{", "")
            .replace("}", "")
            .trim()
        return DocumentPreview.Rtf(cleaned, truncated)
    }

    @Suppress("DEPRECATION")
    private fun parseApk(file: File): DocumentPreview {
        val pm = context.packageManager
        val flags = PackageManager.GET_PERMISSIONS
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageArchiveInfo(file.absolutePath, flags)
        }
        val appInfo = info?.applicationInfo?.apply {
            sourceDir = file.absolutePath
            publicSourceDir = file.absolutePath
        }
        val appName = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
            ?: file.nameWithoutExtension
        val versionCode = if (info == null) 0L else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
        var dexCount = 0
        var entryCount = 0
        val abis = mutableSetOf<String>()
        runCatching {
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val name = entries.nextElement().name
                    entryCount++
                    if (name.endsWith(".dex") && !name.contains('/')) dexCount++
                    if (name.startsWith("lib/")) {
                        val parts = name.split('/')
                        if (parts.size >= 2) abis.add(parts[1])
                    }
                }
            }
        }
        return DocumentPreview.Apk(
            ApkInfo(
                appName = appName,
                packageName = info?.packageName ?: "Unknown",
                versionName = info?.versionName ?: "Unknown",
                versionCode = versionCode,
                minSdk = appInfo?.minSdkVersion ?: 0,
                targetSdk = appInfo?.targetSdkVersion ?: 0,
                fileSizeBytes = file.length(),
                permissions = info?.requestedPermissions?.toList() ?: emptyList(),
                dexCount = dexCount,
                entryCount = entryCount,
                nativeAbis = abis.sorted()
            )
        )
    }

    private fun parseAab(file: File): DocumentPreview {
        val modules = mutableMapOf<String, Triple<Int, Long, Long>>()
        var totalEntries = 0
        ZipFile(file).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                totalEntries++
                val modName = e.name.substringBefore('/', "BundleMetadata")
                val prev = modules[modName] ?: Triple(0, 0L, 0L)
                modules[modName] = Triple(
                    prev.first + 1,
                    prev.second + e.compressedSize.coerceAtLeast(0L),
                    prev.third + e.size.coerceAtLeast(0L)
                )
            }
        }
        val list = modules.entries.map { (name, stats) ->
            AabModuleInfo(name, stats.first, stats.second, stats.third)
        }.sortedByDescending { it.uncompressedBytes }
        return DocumentPreview.Aab(AabInfo(file.name, file.length(), totalEntries, list))
    }

    private fun parseSqlite(file: File): DocumentPreview {
        SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val tableNames = mutableListOf<String>()
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name",
                null
            ).use { c ->
                while (c.moveToNext()) tableNames.add(c.getString(0))
            }
            val tables = tableNames.take(30).map { tbl ->
                val quoted = "\"${tbl.replace("\"", "\"\"")}\""
                val rowCount = runCatching {
                    db.rawQuery("SELECT COUNT(*) FROM $quoted", null).use { c ->
                        if (c.moveToFirst()) c.getLong(0) else 0L
                    }
                }.getOrDefault(0L)
                val columns = mutableListOf<String>()
                val rows = mutableListOf<List<String>>()
                runCatching {
                    db.rawQuery("SELECT * FROM $quoted LIMIT 40", null).use { c ->
                        columns.addAll(c.columnNames)
                        while (c.moveToNext()) {
                            rows.add(
                                List(c.columnCount) { idx ->
                                    runCatching { c.getString(idx) ?: "NULL" }.getOrDefault("[BLOB]")
                                }
                            )
                        }
                    }
                }
                SqliteTableInfo(tbl, rowCount, columns, rows)
            }
            return DocumentPreview.Sqlite(tables, db.pageSize, db.version)
        }
    }
}
