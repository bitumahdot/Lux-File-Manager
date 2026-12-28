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

/**
 * Zero-allocation-per-frame date formatter using ThreadLocal formatters.
 * Prevents SimpleDateFormat & Calendar churn during 90/120 FPS list scrolling.
 */
object DateFormatterUtil {
    private val timeFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("h:mm a", Locale.getDefault())
    }
    private val monthDayFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MMM d", Locale.getDefault())
    }
    private val fullShortFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    }
    private val fullDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
    }

    @Volatile
    private var cachedDayKey: Long = -1L
    @Volatile
    private var todayStartMillis: Long = 0L
    @Volatile
    private var yesterdayStartMillis: Long = 0L
    @Volatile
    private var yearStartMillis: Long = 0L

    private fun refreshDayBoundaries(nowMillis: Long) {
        val dayKey = nowMillis / 60_000L // refresh at most once per minute
        if (dayKey == cachedDayKey) return
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        todayStartMillis = cal.timeInMillis
        yesterdayStartMillis = todayStartMillis - 86_400_000L
        cal.set(Calendar.DAY_OF_YEAR, 1)
        yearStartMillis = cal.timeInMillis
        cachedDayKey = dayKey
    }

    fun formatRelativeDate(millis: Long): String {
        if (millis <= 0L) return "Unknown date"
        refreshDayBoundaries(System.currentTimeMillis())
        return when {
            millis >= todayStartMillis -> "Today, ${timeFmt.get()!!.format(Date(millis))}"
            millis >= yesterdayStartMillis -> "Yesterday"
            millis >= yearStartMillis -> monthDayFmt.get()!!.format(Date(millis))
            else -> fullShortFmt.get()!!.format(Date(millis))
        }
    }

    fun formatFullDate(millis: Long): String {
        if (millis <= 0L) return "Unknown"
        return fullDateFmt.get()!!.format(Date(millis))
    }

    fun bucketLabel(millis: Long): String {
        if (millis <= 0L) return "Older"
        val now = System.currentTimeMillis()
        refreshDayBoundaries(now)
        return when {
            millis >= todayStartMillis -> "Today"
            millis >= yesterdayStartMillis -> "Yesterday"
            millis >= todayStartMillis - 6L * 86_400_000L -> "This Week"
            millis >= todayStartMillis - 29L * 86_400_000L -> "This Month"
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
        val uris = ArrayList<Uri>(items.size)
        for (item in items) {
            if (!item.isDirectory) {
                resolveUri(context, item)?.let(uris::add)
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
            return "Allow 'Install unknown apps' for Lux Files, then tap Install again."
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
