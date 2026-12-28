package com.luxfilemanager.domain.model

data class BookmarkItem(
    val id: Long = 0L,
    val name: String,
    val path: String,
    val uriString: String,
    val isSafUri: Boolean,
    val addedAtMillis: Long
)

data class TrashItem(
    val id: Long = 0L,
    val originalName: String,
    val originalPath: String,
    val trashPath: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val mimeType: String,
    val deletedAtMillis: Long
)

data class RecentSearch(
    val query: String,
    val timestampMillis: Long
)

data class DuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<FileItem>
) {
    val wastedBytes: Long
        get() = if (files.size > 1) sizeBytes * (files.size - 1) else 0L
}

data class FolderSizeEntry(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val percentageOfTotal: Float = 0f
)

enum class ArchiveFormat(val extension: String, val displayName: String, val supportsCreation: Boolean) {
    ZIP("zip", "ZIP Archive", true),
    SEVEN_Z("7z", "7-Zip Archive", true),
    RAR("rar", "RAR Archive", false),
    TAR("tar", "TAR Archive", true),
    GZIP("tar.gz", "GZIP (tar.gz)", true),
    BZIP2("bz2", "BZIP2 Archive", false),
    XZ("xz", "XZ Archive", false),
    UNKNOWN("", "Archive", false)
}

data class ArchiveEntry(
    val name: String,
    val path: String,
    val parentPath: String,
    val isDirectory: Boolean,
    val compressedSizeBytes: Long,
    val uncompressedSizeBytes: Long,
    val lastModifiedMillis: Long,
    val isEncrypted: Boolean = false
)

enum class ThemeMode(val displayName: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val showHiddenFiles: Boolean = false,
    val defaultViewMode: ViewMode = ViewMode.LIST,
    val defaultSortOption: SortOption = SortOption.NAME,
    val defaultSortDirection: SortDirection = SortDirection.ASC,
    val compactMode: Boolean = false,
    val reduceAnimations: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val largeFileThresholdBytes: Long = 50L * 1024L * 1024L,
    val hasSeenOnboarding: Boolean = false
)

data class HashResult(
    val algorithm: String,
    val hexDigest: String,
    val fileName: String,
    val fileSizeBytes: Long
)

data class ApkInfo(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val fileSizeBytes: Long,
    val permissions: List<String>,
    val dexCount: Int,
    val entryCount: Int,
    val nativeAbis: List<String>
)

data class AabModuleInfo(
    val name: String,
    val entryCount: Int,
    val compressedBytes: Long,
    val uncompressedBytes: Long
)

data class AabInfo(
    val fileName: String,
    val fileSizeBytes: Long,
    val totalEntries: Int,
    val modules: List<AabModuleInfo>
)

data class SqliteTableInfo(
    val name: String,
    val rowCount: Long,
    val columns: List<String>,
    val sampleRows: List<List<String>>
)

data class DocxBlock(
    val text: String,
    val isHeading: Boolean = false,
    val headingLevel: Int = 0,
    val isListItem: Boolean = false
)

data class XlsxSheet(
    val name: String,
    val rows: List<List<String>>
)

data class PptxSlide(
    val number: Int,
    val lines: List<String>
)

sealed interface DocumentPreview {
    data class PlainText(val content: String, val truncated: Boolean, val totalLines: Int) : DocumentPreview
    data class Markdown(val content: String, val truncated: Boolean) : DocumentPreview
    data class Code(val language: String, val content: String, val truncated: Boolean) : DocumentPreview
    data class Csv(val headers: List<String>, val rows: List<List<String>>, val truncated: Boolean) : DocumentPreview
    data class Html(val content: String, val baseUri: String?, val truncated: Boolean) : DocumentPreview
    data class Docx(val blocks: List<DocxBlock>, val truncated: Boolean) : DocumentPreview
    data class Xlsx(val sheets: List<XlsxSheet>, val truncated: Boolean) : DocumentPreview
    data class Pptx(val slides: List<PptxSlide>, val truncated: Boolean) : DocumentPreview
    data class Rtf(val text: String, val truncated: Boolean) : DocumentPreview
    data class Apk(val info: ApkInfo) : DocumentPreview
    data class Aab(val info: AabInfo) : DocumentPreview
    data class Sqlite(val tables: List<SqliteTableInfo>, val pageSize: Long, val version: Int) : DocumentPreview
    data class Unsupported(val extension: String, val mimeType: String, val reason: String) : DocumentPreview
}

data class MediaQueueItem(
    val uriString: String,
    val path: String,
    val title: String,
    val subtitle: String,
    val mimeType: String,
    val durationMillis: Long = 0L,
    val isVideo: Boolean = false
)
