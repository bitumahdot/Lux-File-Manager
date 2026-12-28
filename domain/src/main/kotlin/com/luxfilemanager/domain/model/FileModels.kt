package com.luxfilemanager.domain.model

enum class FileCategory(val displayName: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    DOWNLOADS("Downloads"),
    APKS("APKs"),
    ARCHIVES("Archives"),
    OTHER("Other")
}

enum class FileKind {
    FOLDER,
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    TEXT,
    MARKDOWN,
    HTML,
    XML,
    CSV,
    JSON,
    DOCX,
    XLSX,
    PPTX,
    RTF,
    ARCHIVE,
    APK,
    AAB,
    JAR,
    LOG,
    SQL,
    DATABASE,
    UNKNOWN
}

enum class SortOption(val displayName: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Date"),
    TYPE("Type")
}

enum class SortDirection(val displayName: String) {
    ASC("Ascending"),
    DESC("Descending")
}

enum class ViewMode {
    LIST,
    GRID
}

data class FileItem(
    val id: String,
    val name: String,
    val path: String,
    val uriString: String,
    val parentPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val mimeType: String,
    val extension: String,
    val category: FileCategory,
    val kind: FileKind,
    val isHidden: Boolean = name.startsWith("."),
    val childCount: Int = 0,
    val isFavorite: Boolean = false,
    val isSafUri: Boolean = false,
    val durationMillis: Long = 0L,
    val width: Int = 0,
    val height: Int = 0
)

enum class StorageVolumeType {
    INTERNAL,
    SD_CARD,
    USB_OTG,
    SAF
}

data class StorageVolume(
    val id: String,
    val label: String,
    val path: String,
    val safUriString: String? = null,
    val totalBytes: Long,
    val freeBytes: Long,
    val isRemovable: Boolean,
    val isPrimary: Boolean,
    val volumeType: StorageVolumeType
) {
    val usedBytes: Long
        get() = (totalBytes - freeBytes).coerceAtLeast(0L)

    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class CategoryStat(
    val category: FileCategory,
    val count: Int,
    val sizeBytes: Long
)

data class StorageBreakdown(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val categories: List<CategoryStat> = emptyList()
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    fun statFor(category: FileCategory): CategoryStat =
        categories.firstOrNull { it.category == category } ?: CategoryStat(category, 0, 0L)
}

enum class ClipboardAction {
    COPY,
    MOVE
}

data class ClipboardState(
    val items: List<FileItem> = emptyList(),
    val action: ClipboardAction = ClipboardAction.COPY,
    val sourcePath: String = ""
) {
    val isEmpty: Boolean get() = items.isEmpty()
}

data class FileOperationProgress(
    val operationLabel: String,
    val currentFileName: String = "",
    val completedItems: Int = 0,
    val totalItems: Int = 0,
    val bytesProcessed: Long = 0L,
    val totalBytes: Long = 0L,
    val isRunning: Boolean = true
) {
    val progressFraction: Float
        get() = when {
            totalBytes > 0L -> (bytesProcessed.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            totalItems > 0 -> (completedItems.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}

sealed class OperationResult<out T> {
    data class Success<T>(val data: T) : OperationResult<T>()
    data class Error(val message: String, val cause: Throwable? = null) : OperationResult<Nothing>()
}
