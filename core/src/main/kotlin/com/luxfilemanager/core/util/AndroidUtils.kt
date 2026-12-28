package com.luxfilemanager.core.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.luxfilemanager.domain.model.FileItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateFormatterUtil {
    fun formatRelativeDate(millis: Long): String {
        if (millis <= 0L) return "Unknown date"
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
        val sameDay = sameYear && now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val isYesterday = yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)

        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        return when {
            sameDay -> "Today, ${timeFmt.format(Date(millis))}"
            isYesterday -> "Yesterday, ${timeFmt.format(Date(millis))}"
            sameYear -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatFullDate(millis: Long): String {
        if (millis <= 0L) return "Unknown"
        return SimpleDateFormat("MMM d, yyyy • h:mm:ss a", Locale.getDefault()).format(Date(millis))
    }

    fun bucketLabel(millis: Long): String {
        if (millis <= 0L) return "Older"
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val diffDays = ((now.timeInMillis - millis) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
        return when {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "Today"
            diffDays == 1L || (now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1) -> "Yesterday"
            diffDays < 7L -> "This Week"
            diffDays < 30L -> "This Month"
            else -> "Older"
        }
    }
}

object ExternalOpener {

    private fun resolveUri(context: Context, item: FileItem): Uri? {
        return when {
            item.isSafUri || item.uriString.startsWith("content://") -> Uri.parse(item.uriString)
            item.path.isNotBlank() -> {
                val file = File(item.path)
                if (!file.exists()) return null
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
            else -> null
        }
    }

    fun resolveFileUri(context: Context, path: String): Uri? {
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    fun openWithExternalApp(context: Context, item: FileItem): String? {
        val uri = resolveUri(context, item) ?: return "File could not be accessed."
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, "Open with"))
            null
        } catch (_: ActivityNotFoundException) {
            "No installed app can open this file type."
        } catch (e: Exception) {
            e.message ?: "Unable to open file."
        }
    }

    fun shareFiles(context: Context, items: List<FileItem>): String? {
        if (items.isEmpty()) return "No files selected."
        val uris = ArrayList<Uri>()
        for (item in items) {
            if (!item.isDirectory) {
                resolveUri(context, item)?.let { uris.add(it) }
            }
        }
        if (uris.isEmpty()) return "Folders cannot be shared directly. Compress them into a ZIP first."

        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType.ifBlank { "*/*" }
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
        return try {
            context.startActivity(Intent.createChooser(intent, "Share").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            null
        } catch (e: Exception) {
            e.message ?: "Unable to share files."
        }
    }

    fun installApk(context: Context, apkPath: String): String? {
        val file = File(apkPath)
        if (!file.exists()) return "APK file no longer exists."
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(permIntent)
            return "Please allow 'Install unknown apps' for Lux File Manager, then tap Install again."
        }
        val uri = resolveFileUri(context, apkPath) ?: return "Could not prepare APK URI."
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            null
        } catch (e: Exception) {
            e.message ?: "Failed to launch installer."
        }
    }

    fun openAllFilesPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(intent) }.onFailure {
                val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                    .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                runCatching { context.startActivity(fallback) }
            }
        }
    }
}
