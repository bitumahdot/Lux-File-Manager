package com.luxfilemanager.domain

import com.luxfilemanager.domain.model.ArchiveFormat
import com.luxfilemanager.domain.model.DuplicateGroup
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.FileKind
import com.luxfilemanager.domain.model.SortDirection
import com.luxfilemanager.domain.model.SortOption
import com.luxfilemanager.domain.model.StorageVolume
import com.luxfilemanager.domain.model.StorageVolumeType
import com.luxfilemanager.domain.usecase.FileFormatter
import com.luxfilemanager.domain.usecase.FileNameValidator
import com.luxfilemanager.domain.usecase.FileSortUseCase
import com.luxfilemanager.domain.util.FileClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLogicTest {

    private fun sampleItem(
        name: String,
        isDir: Boolean = false,
        size: Long = 100L,
        modified: Long = 1000L
    ): FileItem {
        val ext = FileClassifier.extractExtension(name)
        return FileItem(
            id = name,
            name = name,
            path = "/storage/emulated/0/$name",
            uriString = "file:///storage/emulated/0/$name",
            parentPath = "/storage/emulated/0",
            isDirectory = isDir,
            sizeBytes = size,
            lastModifiedMillis = modified,
            mimeType = FileClassifier.detectMimeType(name),
            extension = ext,
            category = FileClassifier.classifyCategory(name, isDir),
            kind = FileClassifier.classifyKind(name, isDir)
        )
    }

    @Test
    fun `file classifier identifies images videos audio documents archives and apks`() {
        assertEquals(FileCategory.IMAGES, FileClassifier.classifyCategory("sunset.HEIC", false))
        assertEquals(FileKind.IMAGE, FileClassifier.classifyKind("logo.svg", false))
        assertEquals("image/svg+xml", FileClassifier.detectMimeType("logo.svg"))
        assertEquals(FileCategory.VIDEOS, FileClassifier.classifyCategory("clip.mkv", false))
        assertEquals(FileCategory.AUDIO, FileClassifier.classifyCategory("song.flac", false))
        assertEquals(FileKind.PDF, FileClassifier.classifyKind("report.pdf", false))
        assertEquals(FileKind.DOCX, FileClassifier.classifyKind("notes.docx", false))
        assertEquals(FileKind.XLSX, FileClassifier.classifyKind("budget.xlsx", false))
        assertEquals(FileKind.PPTX, FileClassifier.classifyKind("deck.pptx", false))
        assertEquals(FileKind.MARKDOWN, FileClassifier.classifyKind("README.md", false))
        assertEquals(FileKind.CSV, FileClassifier.classifyKind("data.csv", false))
        assertEquals(FileKind.DATABASE, FileClassifier.classifyKind("app.sqlite3", false))
        assertEquals(FileCategory.APKS, FileClassifier.classifyCategory("lux.apk", false))
        assertEquals(FileKind.AAB, FileClassifier.classifyKind("lux.aab", false))
        assertEquals(ArchiveFormat.GZIP, FileClassifier.detectArchiveFormat("backup.tar.gz"))
        assertEquals(ArchiveFormat.SEVEN_Z, FileClassifier.detectArchiveFormat("archive.7z"))
        assertEquals(ArchiveFormat.RAR, FileClassifier.detectArchiveFormat("pack.rar"))
        assertTrue(FileClassifier.isInspectableArchive("bundle.zip"))
        assertFalse(FileClassifier.isInspectableArchive("photo.png"))
        assertEquals("", FileClassifier.extractExtension(".hiddenfile"))
        assertEquals("", FileClassifier.extractExtension("README"))
    }

    @Test
    fun `sort use case keeps folders first and respects sort option and direction`() {
        val items = listOf(
            sampleItem("zebra.txt", size = 500, modified = 100),
            sampleItem("alpha.pdf", size = 200, modified = 300),
            sampleItem("Downloads", isDir = true, size = 0, modified = 200),
            sampleItem("archive.zip", size = 900, modified = 50)
        )

        val byNameAsc = FileSortUseCase(items, SortOption.NAME, SortDirection.ASC)
        assertEquals(listOf("Downloads", "alpha.pdf", "archive.zip", "zebra.txt"), byNameAsc.map { it.name })

        val bySizeDesc = FileSortUseCase(items, SortOption.SIZE, SortDirection.DESC)
        assertEquals(listOf("Downloads", "archive.zip", "zebra.txt", "alpha.pdf"), bySizeDesc.map { it.name })

        val byDateDesc = FileSortUseCase(items, SortOption.DATE, SortDirection.DESC)
        assertEquals(listOf("Downloads", "alpha.pdf", "zebra.txt", "archive.zip"), byDateDesc.map { it.name })
    }

    @Test
    fun `filename validator rejects illegal names and generates conflict safe names`() {
        assertNotNull(FileNameValidator.validate(""))
        assertNotNull(FileNameValidator.validate("   "))
        assertNotNull(FileNameValidator.validate(".."))
        assertNotNull(FileNameValidator.validate("bad/name.txt"))
        assertNotNull(FileNameValidator.validate("bad:name.txt"))
        assertNull(FileNameValidator.validate("My Document (Final).pdf"))

        val existing = setOf("report.pdf", "report (1).pdf")
        assertEquals("report (2).pdf", FileNameValidator.generateConflictSafeName("report.pdf", existing))
        assertEquals("notes.txt", FileNameValidator.generateConflictSafeName("notes.txt", existing))
    }

    @Test
    fun `formatters and storage calculations return accurate output`() {
        assertEquals("0 B", FileFormatter.formatBytes(0))
        assertEquals("512 B", FileFormatter.formatBytes(512))
        assertEquals("1.5 KB", FileFormatter.formatBytes(1536))
        assertEquals("2.0 MB", FileFormatter.formatBytes(2L * 1024L * 1024L))
        assertEquals("1:05", FileFormatter.formatDuration(65_000))
        assertEquals("1:02:03", FileFormatter.formatDuration(3_723_000))

        val vol = StorageVolume(
            id = "internal",
            label = "Internal",
            path = "/storage/emulated/0",
            totalBytes = 1000L,
            freeBytes = 250L,
            isRemovable = false,
            isPrimary = true,
            volumeType = StorageVolumeType.INTERNAL
        )
        assertEquals(750L, vol.usedBytes)
        assertEquals(0.75f, vol.usedFraction, 0.001f)

        val dupGroup = DuplicateGroup(
            sha256 = "abc",
            sizeBytes = 100L,
            files = listOf(sampleItem("a.bin"), sampleItem("b.bin"), sampleItem("c.bin"))
        )
        assertEquals(200L, dupGroup.wastedBytes)
    }
}
