package com.luxfilemanager.app.system

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import com.luxfilemanager.app.permissions.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

/**
 * Native Android system telemetry & PackageManager engine.
 */
class SystemInfoEngine(
    private val context: Context,
    private val permissionManager: PermissionManager
) {

    @Suppress("DEPRECATION")
    suspend fun getInstalledApps(includeSystem: Boolean): List<Map<String, Any?>> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val flags = PackageManager.GET_META_DATA or PackageManager.GET_PERMISSIONS
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getInstalledPackages(flags)
            }
            packages.mapNotNull { info ->
                val app = info.applicationInfo ?: return@mapNotNull null
                val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (!includeSystem && isSystem) return@mapNotNull null
                val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(info.packageName)
                val apkFile = File(app.sourceDir)
                val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
                mapOf(
                    "appName" to label,
                    "packageName" to info.packageName,
                    "versionName" to (info.versionName ?: "—"),
                    "versionCode" to vCode,
                    "isSystem" to isSystem,
                    "minSdk" to app.minSdkVersion,
                    "targetSdk" to app.targetSdkVersion,
                    "apkPath" to app.sourceDir,
                    "apkSizeBytes" to if (apkFile.exists()) apkFile.length() else 0L,
                    "lastUpdateMillis" to info.lastUpdateTime,
                    "permissionsCount" to (info.requestedPermissions?.size ?: 0),
                    "permissions" to (info.requestedPermissions?.take(60)?.toList() ?: emptyList<String>())
                )
            }.sortedBy { (it["appName"] as String).lowercase() }
        }

    fun launchApp(packageName: String): Map<String, Any?> {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return mapOf("ok" to false, "error" to "App has no launchable activity.")
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            mapOf("ok" to true)
        }.getOrElse {
            mapOf("ok" to false, "error" to (it.message ?: "Unable to launch app."))
        }
    }

    suspend fun exportApk(packageName: String): Map<String, Any?> = withContext(Dispatchers.IO) {
        try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(packageName, 0)
            }
            val label = context.packageManager.getApplicationLabel(info).toString()
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val src = File(info.sourceDir)
            if (!src.exists()) return@withContext mapOf("ok" to false, "error" to "Source APK not accessible.")
            val outDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "Lux_APK_Backups"
            ).apply { mkdirs() }
            val dest = File(outDir, "${label}.apk")
            src.inputStream().use { input -> dest.outputStream().use { output -> input.copyTo(output, 64 * 1024) } }
            mapOf("ok" to true, "outputPath" to dest.absolutePath, "sizeBytes" to dest.length())
        } catch (e: Exception) {
            mapOf("ok" to false, "error" to (e.message ?: "APK export failed."))
        }
    }

    fun getBatteryInfo(): Map<String, Any?> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val pct = if (level >= 0) (level * 100) / scale else -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Unknown"
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }
        val healthLabel = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }
        val pluggedLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }
        return mapOf(
            "levelPercent" to pct,
            "status" to statusLabel,
            "health" to healthLabel,
            "temperatureC" to (tempTenths / 10.0),
            "voltageMv" to voltageMv,
            "technology" to tech,
            "powerSource" to pluggedLabel,
            "deviceModel" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "androidVersion" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }

    suspend fun getUsageStats(): Map<String, Any?> = withContext(Dispatchers.IO) {
        if (!permissionManager.hasUsageStatsAccess()) {
            return@withContext mapOf(
                "ok" to false,
                "permissionRequired" to true,
                "error" to "Usage access permission is required to read app screen time."
            )
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext mapOf("ok" to false, "error" to "UsageStatsManager unavailable.")
        val end = System.currentTimeMillis()
        val start = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
            ?.filter { it.totalTimeInForeground > 0L }
            ?.sortedByDescending { it.totalTimeInForeground }
            ?.take(25)
            ?: emptyList()
        val pm = context.packageManager
        val list = stats.map { s ->
            val label = runCatching {
                val ai = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(s.packageName, PackageManager.ApplicationInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(s.packageName, 0)
                }
                pm.getApplicationLabel(ai).toString()
            }.getOrDefault(s.packageName)
            mapOf(
                "packageName" to s.packageName,
                "appName" to label,
                "foregroundMillis" to s.totalTimeInForeground,
                "lastUsedMillis" to s.lastTimeUsed
            )
        }
        mapOf("ok" to true, "stats" to list)
    }
}
