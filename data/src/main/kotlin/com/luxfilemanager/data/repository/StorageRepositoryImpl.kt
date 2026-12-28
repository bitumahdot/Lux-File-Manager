package com.luxfilemanager.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.luxfilemanager.domain.model.CategoryStat
import com.luxfilemanager.domain.model.FileCategory
import com.luxfilemanager.domain.model.FileItem
import com.luxfilemanager.domain.model.StorageBreakdown
import com.luxfilemanager.domain.model.StorageVolume
import com.luxfilemanager.domain.model.StorageVolumeType
import com.luxfilemanager.domain.repository.MediaStoreRepository
import com.luxfilemanager.domain.repository.StorageRepository
import com.luxfilemanager.domain.util.FileClassifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StorageRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaStoreRepository: MediaStoreRepository
) : StorageRepository {

    override suspend fun getStorageVolumes(): List<StorageVolume> = withContext(Dispatchers.IO) {
        val volumes = mutableListOf<StorageVolume>()
        val seenPaths = mutableSetOf<String>()

        val internalRoot = Environment.getExternalStorageDirectory()
        if (internalRoot.exists()) {
            val stats = readStatFs(internalRoot.absolutePath)
            seenPaths.add(internalRoot.absolutePath)
            volumes.add(
                StorageVolume(
                    id = "internal",
                    label = "Internal Storage",
                    path = internalRoot.absolutePath,
                    totalBytes = stats.first,
                    freeBytes = stats.second,
                    isRemovable = false,
                    isPrimary = true,
                    volumeType = StorageVolumeType.INTERNAL
                )
            )
        }

        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (storageManager != null) {
            storageManager.storageVolumes.forEachIndexed { idx, vol ->
                val dirPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    vol.directory?.absolutePath
                } else {
                    null
                }
                if (dirPath != null && dirPath !in seenPaths && File(dirPath).exists()) {
                    seenPaths.add(dirPath)
                    val stats = readStatFs(dirPath)
                    val desc = vol.getDescription(context).orEmpty()
                    val isUsb = desc.contains("usb", ignoreCase = true) || desc.contains("otg", ignoreCase = true)
                    volumes.add(
                        StorageVolume(
                            id = vol.uuid ?: "vol_$idx",
                            label = desc.ifBlank { if (isUsb) "USB Drive" else "SD Card" },
                            path = dirPath,
                            totalBytes = stats.first,
                            freeBytes = stats.second,
                            isRemovable = vol.isRemovable,
                            isPrimary = vol.isPrimary,
                            volumeType = when {
                                isUsb -> StorageVolumeType.USB_OTG
                                vol.isRemovable -> StorageVolumeType.SD_CARD
                                else -> StorageVolumeType.INTERNAL
                            }
                        )
                    )
                }
            }
        }
        volumes
    }

    override suspend fun getStorageBreakdown(rootPath: String): StorageBreakdown =
        withContext(Dispatchers.IO) {
            val (total, free) = readStatFs(rootPath)
            val used = (total - free).coerceAtLeast(0L)
            val counts = mediaStoreRepository.getCategoryCounts()
            val stats = listOf(
                FileCategory.IMAGES,
                FileCategory.VIDEOS,
                FileCategory.AUDIO,
                FileCategory.DOCUMENTS,
                FileCategory.DOWNLOADS,
                FileCategory.APKS,
                FileCategory.ARCHIVES
            ).map { cat ->
                val pair = counts[cat] ?: (0 to 0L)
                CategoryStat(category = cat, count = pair.first, sizeBytes = pair.second)
            }
            StorageBreakdown(
                totalBytes = total,
                usedBytes = used,
                freeBytes = free,
                categories = stats
            )
        }

    override suspend fun getQuickAccessFolders(): List<FileItem> = withContext(Dispatchers.IO) {
        val candidates = listOf(
            "Downloads" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Documents" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            "Pictures" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "DCIM" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
            "Music" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "Movies" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        )
        candidates.mapNotNull { (label, file) ->
            if (!file.exists()) return@mapNotNull null
            FileItem(
                id = file.absolutePath,
                name = label,
                path = file.absolutePath,
                uriString = Uri.fromFile(file).toString(),
                parentPath = file.parent ?: "/",
                isDirectory = true,
                sizeBytes = 0L,
                lastModifiedMillis = file.lastModified(),
                mimeType = "vnd.android.document/directory",
                extension = "",
                category = FileClassifier.classifyCategory(label, true),
                kind = FileClassifier.classifyKind(label, true),
                childCount = runCatching { file.list()?.size ?: 0 }.getOrDefault(0)
            )
        }
    }

    private fun readStatFs(path: String): Pair<Long, Long> {
        return try {
            val stat = StatFs(path)
            stat.totalBytes to stat.availableBytes
        } catch (_: Exception) {
            0L to 0L
        }
    }
}
