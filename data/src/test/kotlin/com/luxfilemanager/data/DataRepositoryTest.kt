package com.luxfilemanager.data

import com.luxfilemanager.data.repository.ArchiveRepositoryImpl
import com.luxfilemanager.data.repository.ChecksumRepositoryImpl
import com.luxfilemanager.domain.model.ArchiveFormat
import com.luxfilemanager.domain.model.OperationResult
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DataRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `checksum repository computes exact known SHA-256 digest`() = runTest {
        val file = tempFolder.newFile("hello.txt")
        file.writeText("lux-file-manager")
        val repo = ChecksumRepositoryImpl()
        val result = repo.calculateHash(file.absolutePath, "SHA-256")
        assertTrue(result is OperationResult.Success)
        val hex = (result as OperationResult.Success).data.hexDigest
        assertEquals("4bf81145293335ab1211f07e0dff4ec476f724bd568d0b95f037d1ec67b24f0b", hex)
    }

    @Test
    fun `archive repository creates inspects and extracts zip cleanly`() = runTest {
        val srcDir = tempFolder.newFolder("src")
        val doc = File(srcDir, "readme.txt").apply { writeText("Hello from Lux!") }
        val archiveFile = File(tempFolder.root, "bundle.zip")
        val extractDir = File(tempFolder.root, "out")

        val repo = ArchiveRepositoryImpl()

        val createResult = repo.compressFiles(
            sourcePaths = listOf(doc.absolutePath),
            outputArchivePath = archiveFile.absolutePath,
            format = ArchiveFormat.ZIP
        ).last().second
        assertTrue(createResult is OperationResult.Success)
        assertTrue(archiveFile.exists())

        val listResult = repo.listEntries(archiveFile.absolutePath)
        assertTrue(listResult is OperationResult.Success)
        val (fmt, entries) = (listResult as OperationResult.Success).data
        assertEquals(ArchiveFormat.ZIP, fmt)
        assertEquals(1, entries.size)
        assertEquals("readme.txt", entries.first().name)

        val extractResult = repo.extractArchive(archiveFile.absolutePath, extractDir.absolutePath).last().second
        assertTrue(extractResult is OperationResult.Success)
        val extracted = File(extractDir, "readme.txt")
        assertTrue(extracted.exists())
        assertEquals("Hello from Lux!", extracted.readText())
    }
}
