package com.luxfilemanager.app.bridge

import android.app.Activity
import android.content.Intent
import android.os.Environment
import com.luxfilemanager.app.permissions.PermissionManager
import com.luxfilemanager.app.services.AudioBridgeController
import com.luxfilemanager.app.services.VideoPlayerActivity
import com.luxfilemanager.app.shizuku.ShizukuManager
import com.luxfilemanager.app.system.ArchiveAndDocumentEngine
import com.luxfilemanager.app.system.LuxLocalDatabase
import com.luxfilemanager.app.system.StorageAndFileEngine
import com.luxfilemanager.app.system.SystemInfoEngine
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Typed, lifecycle-safe MethodChannel + EventChannel bridge between Flutter and native Kotlin.
 * Enforces timeouts, structured error responses, and explicit permission checks.
 */
class LuxMethodBridge(
    private val activity: Activity,
    messenger: BinaryMessenger
) : MethodChannel.MethodCallHandler {

    companion object {
        const val METHOD_CHANNEL = "com.luxfilemanager.app/native"
        const val SHIZUKU_EVENTS = "com.luxfilemanager.app/shizuku_status"
        const val AUDIO_EVENTS = "com.luxfilemanager.app/audio_state"
        private const val DEFAULT_TIMEOUT_MS = 25_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val db = LuxLocalDatabase(activity.applicationContext)
    private val permissionManager = PermissionManager(activity.applicationContext)
    private val storageEngine = StorageAndFileEngine(activity.applicationContext, db)
    private val docArchiveEngine = ArchiveAndDocumentEngine(activity.applicationContext)
    private val systemInfoEngine = SystemInfoEngine(activity.applicationContext, permissionManager)

    private var shizukuSink: EventChannel.EventSink? = null
    private var audioSink: EventChannel.EventSink? = null

    val shizukuManager = ShizukuManager(activity.applicationContext) { status ->
        scope.launch { shizukuSink?.success(status) }
    }
    private val audioController = AudioBridgeController(activity.applicationContext) { state ->
        scope.launch { audioSink?.success(state) }
    }

    private val prefs by lazy {
        activity.getSharedPreferences("lux_flutter_prefs", Activity.MODE_PRIVATE)
    }

    private val methodChannel = MethodChannel(messenger, METHOD_CHANNEL).apply {
        setMethodCallHandler(this@LuxMethodBridge)
    }

    private val shizukuEventChannel = EventChannel(messenger, SHIZUKU_EVENTS).apply {
        setStreamHandler(object : EventChannel.StreamHandler {
            override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                shizukuSink = events
                events?.success(shizukuManager.getStatusMap())
            }
            override fun onCancel(arguments: Any?) { shizukuSink = null }
        })
    }

    private val audioEventChannel = EventChannel(messenger, AUDIO_EVENTS).apply {
        setStreamHandler(object : EventChannel.StreamHandler {
            override fun onListen(arguments: Any?, events: EventChannel.EventSink?) { audioSink = events }
            override fun onCancel(arguments: Any?) { audioSink = null }
        })
    }

    init {
        shizukuManager.register()
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        scope.launch {
            try {
                val response: Any? = withTimeout(if (call.method == "findDuplicates") 90_000L else DEFAULT_TIMEOUT_MS) {
                    dispatch(call)
                }
                result.success(response)
            } catch (e: Exception) {
                result.error("NATIVE_ERROR", e.message ?: "Unexpected native error in ${call.method}", null)
            }
        }
    }

    private suspend fun dispatch(call: MethodCall): Any? = when (call.method) {
        // ---- Preferences ----
        "getPreferences" -> mapOf(
            "themeMode" to (prefs.getString("themeMode", "LIGHT") ?: "LIGHT"),
            "showHidden" to prefs.getBoolean("showHidden", false),
            "gridView" to prefs.getBoolean("gridView", false),
            "compactMode" to prefs.getBoolean("compactMode", false),
            "reduceMotion" to prefs.getBoolean("reduceMotion", false),
            "haptics" to prefs.getBoolean("haptics", true)
        )
        "setPreference" -> {
            val key = call.argument<String>("key") ?: error("Missing key")
            val value = call.argument<Any>("value")
            prefs.edit().apply {
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is String -> putString(key, value)
                    is Int -> putInt(key, value)
                }
            }.apply()
            true
        }

        // ---- Storage & Files ----
        "getDashboard" -> storageEngine.getDashboard()
        "getVolumes" -> storageEngine.getVolumes()
        "getRecentFiles" -> storageEngine.getRecentFiles(call.argument<Int>("limit") ?: 250)
        "getFilesByCategory" -> storageEngine.getFilesByCategory(call.argument<String>("category") ?: "ALL")
        "listDirectory" -> storageEngine.listDirectory(
            call.argument<String>("path") ?: Environment.getExternalStorageDirectory().absolutePath,
            call.argument<Boolean>("showHidden") ?: false
        )
        "createFolder" -> storageEngine.createFolder(
            call.argument<String>("parentPath").orEmpty(),
            call.argument<String>("name").orEmpty()
        )
        "renameItem" -> storageEngine.rename(
            call.argument<String>("path").orEmpty(),
            call.argument<String>("newName").orEmpty()
        )
        "copyOrMove" -> storageEngine.copyOrMove(
            call.argument<List<String>>("paths").orEmpty(),
            call.argument<String>("destDir").orEmpty(),
            call.argument<Boolean>("isMove") ?: false
        )
        "moveToTrash" -> storageEngine.moveToTrash(call.argument<List<String>>("paths").orEmpty())
        "deletePermanently" -> storageEngine.deletePermanently(call.argument<List<String>>("paths").orEmpty())
        "searchFiles" -> storageEngine.search(
            call.argument<String>("rootPath") ?: Environment.getExternalStorageDirectory().absolutePath,
            call.argument<String>("query").orEmpty(),
            call.argument<Boolean>("showHidden") ?: false
        )
        "getRecentSearches" -> db.getRecentSearches()
        "shareFiles" -> storageEngine.shareFile(call.argument<List<String>>("paths").orEmpty())
        "openWith" -> storageEngine.openWith(call.argument<String>("path").orEmpty())
        "installApk" -> storageEngine.installApk(call.argument<String>("path").orEmpty())
        "openSafPicker" -> {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            @Suppress("DEPRECATION")
            activity.startActivityForResult(intent, PermissionManager.REQUEST_CODE_SAF_TREE)
            mapOf("ok" to true, "launched" to true)
        }

        // ---- Favorites / Bookmarks / Trash ----
        "getFavorites" -> db.getFavorites()
        "toggleFavorite" -> db.toggleFavorite(call.argument<Map<String, Any?>>("item").orEmpty())
        "getBookmarks" -> db.getBookmarks()
        "addBookmark" -> {
            val name = call.argument<String>("name").orEmpty()
            val path = call.argument<String>("path").orEmpty()
            db.addBookmark(name, path, path.startsWith("content://"))
            true
        }
        "removeBookmark" -> { db.removeBookmark(call.argument<String>("path").orEmpty()); true }
        "getTrashItems" -> db.getTrashItems()
        "restoreTrash" -> storageEngine.restoreTrash(
            (call.argument<Number>("id")?.toLong()) ?: -1L,
            call.argument<String>("originalPath").orEmpty(),
            call.argument<String>("originalName").orEmpty(),
            call.argument<String>("trashPath").orEmpty()
        )
        "deleteTrashForever" -> {
            val id = (call.argument<Number>("id")?.toLong()) ?: -1L
            val path = call.argument<String>("trashPath").orEmpty()
            storageEngine.deletePermanently(listOf(path))
            db.deleteTrashRecord(id)
            mapOf("ok" to true)
        }
        "emptyTrash" -> storageEngine.emptyTrash()

        // ---- Analyzer, Checksum, Docs, PDF, Archives ----
        "computeHash" -> docArchiveEngine.computeHash(
            call.argument<String>("path").orEmpty(),
            call.argument<String>("algorithm") ?: "SHA-256"
        )
        "analyzeStorage" -> docArchiveEngine.analyzeStorage(
            call.argument<String>("rootPath") ?: Environment.getExternalStorageDirectory().absolutePath
        )
        "findLargeFiles" -> docArchiveEngine.findLargeFiles(
            call.argument<String>("rootPath") ?: Environment.getExternalStorageDirectory().absolutePath,
            (call.argument<Number>("minBytes")?.toLong()) ?: (50L * 1024L * 1024L)
        )
        "findDuplicates" -> docArchiveEngine.findDuplicates(
            call.argument<String>("rootPath") ?: Environment.getExternalStorageDirectory().absolutePath
        )
        "findEmptyFolders" -> docArchiveEngine.findEmptyFolders(
            call.argument<String>("rootPath") ?: Environment.getExternalStorageDirectory().absolutePath
        )
        "getPdfInfo" -> docArchiveEngine.getPdfInfo(call.argument<String>("path").orEmpty())
        "renderPdfPage" -> docArchiveEngine.renderPdfPage(
            call.argument<String>("path").orEmpty(),
            call.argument<Int>("pageIndex") ?: 0
        )
        "loadDocumentPreview" -> docArchiveEngine.loadDocumentPreview(call.argument<String>("path").orEmpty())
        "listArchive" -> docArchiveEngine.listArchive(call.argument<String>("path").orEmpty())
        "extractArchive" -> docArchiveEngine.extractArchive(call.argument<String>("path").orEmpty())
        "compressFiles" -> docArchiveEngine.compressFiles(
            call.argument<List<String>>("paths").orEmpty(),
            call.argument<String>("outputPath").orEmpty(),
            call.argument<String>("format") ?: "ZIP"
        )

        // ---- Native Media3 Player ----
        "openVideoPlayer" -> {
            val intent = Intent(activity, VideoPlayerActivity::class.java).apply {
                putExtra("path", call.argument<String>("path").orEmpty())
                putExtra("title", call.argument<String>("title").orEmpty())
            }
            activity.startActivity(intent)
            true
        }
        "audioPlay" -> {
            audioController.play(call.argument<String>("path").orEmpty(), call.argument<String>("title").orEmpty())
            true
        }
        "audioToggle" -> { audioController.togglePlay(); true }
        "audioSeek" -> { audioController.seekTo((call.argument<Number>("positionMs")?.toLong()) ?: 0L); true }
        "audioSpeed" -> { audioController.setSpeed((call.argument<Number>("speed")?.toFloat()) ?: 1.0f); true }
        "audioStop" -> { audioController.stop(); true }

        // ---- Permissions ----
        "getPermissionAudit" -> permissionManager.getAuditMap()
        "requestMediaPermissions" -> { permissionManager.requestMediaPermissions(activity); true }
        "openAllFilesSettings" -> { permissionManager.openAllFilesSettings(); true }
        "openUsageStatsSettings" -> { permissionManager.openUsageStatsSettings(); true }
        "openAppDetails" -> { permissionManager.openAppDetails(call.argument<String>("packageName").orEmpty()); true }

        // ---- System Info & PackageManager ----
        "getInstalledApps" -> systemInfoEngine.getInstalledApps(call.argument<Boolean>("includeSystem") ?: false)
        "launchApp" -> systemInfoEngine.launchApp(call.argument<String>("packageName").orEmpty())
        "exportApk" -> systemInfoEngine.exportApk(call.argument<String>("packageName").orEmpty())
        "getBatteryInfo" -> systemInfoEngine.getBatteryInfo()
        "getUsageStats" -> systemInfoEngine.getUsageStats()

        // ---- Shizuku API ----
        "getShizukuStatus" -> shizukuManager.getStatusMap()
        "requestShizukuPermission" -> shizukuManager.requestPermission()
        "shizukuListDir" -> shizukuManager.listRestrictedDirectory(
            call.argument<String>("path") ?: "/storage/emulated/0/Android/data",
            call.argument<Boolean>("showHidden") ?: false
        )
        "shizukuDeviceProps" -> shizukuManager.getDeviceProps()
        "shizukuPackageDataInfo" -> shizukuManager.getPackageDataInfo(call.argument<String>("packageName").orEmpty())

        else -> error("Unknown method: ${call.method}")
    }

    fun handleSafResult(intent: Intent?) {
        val uri = intent?.data ?: return
        val saved = runCatching {
            activity.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            db.addBookmark("External Drive", uri.toString(), true)
            true
        }.getOrDefault(false)
        android.widget.Toast.makeText(
            activity,
            if (saved) "External drive saved to Bookmarks." else "Could not persist drive access.",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    fun dispose() {
        methodChannel.setMethodCallHandler(null)
        shizukuEventChannel.setStreamHandler(null)
        audioEventChannel.setStreamHandler(null)
        shizukuManager.unregister()
        audioController.dispose()
        scope.cancel()
        db.close()
    }
}
