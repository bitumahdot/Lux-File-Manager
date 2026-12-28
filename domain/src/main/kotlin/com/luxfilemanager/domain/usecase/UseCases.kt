package com.luxfilemanager.domain.usecase

import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.SortDirection
import com.luxfilemanager.domain.model.SortOption
import java.util.Locale

object FileSortUseCase {
    operator fun invoke(
        items: List<FileItem>,
        sortOption: SortOption,
        direction: SortDirection,
        foldersFirst: Boolean = true
    ): List<FileItem> {
        val baseComparator = when (sortOption) {
            SortOption.NAME -> compareBy<FileItem> { it.name.lowercase(Locale.ROOT) }
            SortOption.SIZE -> compareBy<FileItem> { it.sizeBytes }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortOption.DATE -> compareBy<FileItem> { it.lastModifiedMillis }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortOption.TYPE -> compareBy<FileItem> { it.extension.lowercase(Locale.ROOT) }.thenBy { it.name.lowercase(Locale.ROOT) }
        }
        val directedComparator = if (direction == SortDirection.DESC) {
            baseComparator.reversed()
        } else {
            baseComparator
        }
        val finalComparator = if (foldersFirst) {
            compareByDescending<FileItem> { it.isDirectory }.then(directedComparator)
        } else {
            directedComparator
        }
        return items.sortedWith(finalComparator)
    }
}

object FileNameValidator {
    private val illegalChars = setOf('/', '\\', '\u0000', ':', '*', '?', '"', '<', '>', '|')

    fun validate(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Name cannot be empty."
            trimmed == "." || trimmed == ".." -> "Invalid reserved name."
            trimmed.length > 255 -> "Name is too long (maximum 255 characters)."
            trimmed.any { it in illegalChars } -> "Name cannot contain / \\ : * ? \" < > |"
            else -> null
        }
    }

    fun generateConflictSafeName(originalName: String, existingNames: Set<String>): String {
        if (originalName !in existingNames) return originalName
        val dotIndex = originalName.lastIndexOf('.')
        val hasExt = dotIndex > 0 && dotIndex < originalName.length - 1
        val base = if (hasExt) originalName.substring(0, dotIndex) else originalName
        val ext = if (hasExt) originalName.substring(dotIndex) else ""
        var counter = 1
        while (true) {
            val candidate = "$base ($counter)$ext"
            if (candidate !in existingNames) return candidate
            counter++
        }
    }
}

object FileFormatter {
    private val units = arrayOf("B", "KB", "MB", "GB", "TB")

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return if (unitIndex == 0 || value >= 100.0) {
            String.format(Locale.US, "%.0f %s", value, units[unitIndex])
        } else {
            String.format(Locale.US, "%.1f %s", value, units[unitIndex])
        }
    }

    fun formatDuration(millis: Long): String {
        if (millis <= 0L) return "0:00"
        val totalSeconds = millis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun sanitizePathSegment(path: String): String =
        path.trimEnd('/').ifEmpty { "/" }
}
