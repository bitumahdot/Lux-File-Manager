package com.luxfilemanager.domain.util

import com.luxfilemanager.domain.model.ArchiveFormat
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileKind

object FileClassifier {

    private val imageExtensions = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic", "heif", "avif", "ico", "tiff", "tif"
    )
    private val videoExtensions = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "ts", "flv", "wmv", "mpeg", "mpg"
    )
    private val audioExtensions = setOf(
        "mp3", "wav", "flac", "aac", "ogg", "opus", "m4a", "wma", "amr", "mid", "midi", "aiff"
    )
    private val archiveExtensions = setOf(
        "zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "zst"
    )
    private val documentExtensions = setOf(
        "pdf", "txt", "md", "markdown", "html", "htm", "xml", "csv", "tsv", "json",
        "docx", "doc", "xlsx", "xls", "pptx", "ppt", "rtf", "odt", "ods", "odp", "epub"
    )
    private val codeOrLogExtensions = setOf(
        "log", "sql", "kt", "kts", "java", "py", "js", "ts", "css", "yaml", "yml", "toml", "ini", "cfg", "sh", "c", "cpp", "h"
    )

    private val mimeMap = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "bmp" to "image/bmp",
        "svg" to "image/svg+xml",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "mp4" to "video/mp4",
        "mkv" to "video/x-matroska",
        "avi" to "video/x-msvideo",
        "mov" to "video/quicktime",
        "webm" to "video/webm",
        "3gp" to "video/3gpp",
        "m4v" to "video/x-m4v",
        "ts" to "video/mp2t",
        "mp3" to "audio/mpeg",
        "wav" to "audio/wav",
        "flac" to "audio/flac",
        "aac" to "audio/aac",
        "ogg" to "audio/ogg",
        "opus" to "audio/opus",
        "m4a" to "audio/mp4",
        "wma" to "audio/x-ms-wma",
        "pdf" to "application/pdf",
        "txt" to "text/plain",
        "log" to "text/plain",
        "md" to "text/markdown",
        "markdown" to "text/markdown",
        "html" to "text/html",
        "htm" to "text/html",
        "xml" to "application/xml",
        "csv" to "text/csv",
        "json" to "application/json",
        "sql" to "application/sql",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "rtf" to "application/rtf",
        "zip" to "application/zip",
        "7z" to "application/x-7z-compressed",
        "rar" to "application/vnd.rar",
        "tar" to "application/x-tar",
        "gz" to "application/gzip",
        "tgz" to "application/gzip",
        "bz2" to "application/x-bzip2",
        "xz" to "application/x-xz",
        "apk" to "application/vnd.android.package-archive",
        "aab" to "application/octet-stream",
        "jar" to "application/java-archive",
        "db" to "application/x-sqlite3",
        "sqlite" to "application/x-sqlite3",
        "sqlite3" to "application/x-sqlite3"
    )

    fun extractExtension(fileName: String): String {
        val lastDot = fileName.lastIndexOf('.')
        if (lastDot <= 0 || lastDot == fileName.length - 1) return ""
        return fileName.substring(lastDot + 1).lowercase()
    }

    fun detectMimeType(fileName: String, fallbackMime: String? = null): String {
        val ext = extractExtension(fileName)
        return mimeMap[ext]
            ?: fallbackMime?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: "application/octet-stream"
    }

    fun classifyKind(fileName: String, isDirectory: Boolean): FileKind {
        if (isDirectory) return FileKind.FOLDER
        val ext = extractExtension(fileName)
        return when {
            ext in imageExtensions -> FileKind.IMAGE
            ext in videoExtensions -> FileKind.VIDEO
            ext in audioExtensions -> FileKind.AUDIO
            ext == "pdf" -> FileKind.PDF
            ext == "md" || ext == "markdown" -> FileKind.MARKDOWN
            ext == "html" || ext == "htm" -> FileKind.HTML
            ext == "xml" -> FileKind.XML
            ext == "csv" || ext == "tsv" -> FileKind.CSV
            ext == "json" -> FileKind.JSON
            ext == "docx" -> FileKind.DOCX
            ext == "xlsx" -> FileKind.XLSX
            ext == "pptx" -> FileKind.PPTX
            ext == "rtf" -> FileKind.RTF
            ext == "apk" -> FileKind.APK
            ext == "aab" -> FileKind.AAB
            ext == "jar" -> FileKind.JAR
            ext == "log" -> FileKind.LOG
            ext == "sql" -> FileKind.SQL
            ext == "db" || ext == "sqlite" || ext == "sqlite3" -> FileKind.DATABASE
            ext in archiveExtensions -> FileKind.ARCHIVE
            ext == "txt" || ext in codeOrLogExtensions -> FileKind.TEXT
            else -> FileKind.UNKNOWN
        }
    }

    fun classifyCategory(fileName: String, isDirectory: Boolean): FileCategory {
        if (isDirectory) return FileCategory.OTHER
        val ext = extractExtension(fileName)
        return when {
            ext in imageExtensions -> FileCategory.IMAGES
            ext in videoExtensions -> FileCategory.VIDEOS
            ext in audioExtensions -> FileCategory.AUDIO
            ext == "apk" -> FileCategory.APKS
            ext in archiveExtensions -> FileCategory.ARCHIVES
            ext in documentExtensions || ext in codeOrLogExtensions -> FileCategory.DOCUMENTS
            else -> FileCategory.OTHER
        }
    }

    fun detectArchiveFormat(fileName: String): ArchiveFormat {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> ArchiveFormat.GZIP
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") || lower.endsWith(".bz2") -> ArchiveFormat.BZIP2
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") || lower.endsWith(".xz") -> ArchiveFormat.XZ
            lower.endsWith(".zip") || lower.endsWith(".jar") || lower.endsWith(".apk") -> ArchiveFormat.ZIP
            lower.endsWith(".7z") -> ArchiveFormat.SEVEN_Z
            lower.endsWith(".rar") -> ArchiveFormat.RAR
            lower.endsWith(".tar") -> ArchiveFormat.TAR
            lower.endsWith(".gz") -> ArchiveFormat.GZIP
            else -> ArchiveFormat.UNKNOWN
        }
    }

    fun isInspectableArchive(fileName: String): Boolean {
        val ext = extractExtension(fileName)
        return ext in setOf("zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "jar")
    }
}
