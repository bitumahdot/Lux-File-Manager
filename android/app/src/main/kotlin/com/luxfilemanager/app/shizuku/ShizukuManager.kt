package com.luxfilemanager.app.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import rikka.shizuku.Shizuku

/**
 * Lifecycle-safe Shizuku manager:
 * - Detects installation, binder alive state, and permission grant
 * - Manages UserService binding and disconnection recovery
 * - Emits structured status maps for Flutter EventChannel / MethodChannel
 */
class ShizukuManager(
    private val context: Context,
    private val onStatusChanged: (Map<String, Any?>) -> Unit
) {
    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val REQUEST_CODE_SHIZUKU = 2001
        private const val BIND_TIMEOUT_MS = 6_000L
    }

    @Volatile
    private var shellService: ILuxShellService? = null

    @Volatile
    private var isBinding: Boolean = false

    private var pendingBind: CompletableDeferred<ILuxShellService?>? = null
    private var registered = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, LuxShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("lux_shell_service")
            .debuggable(false)
            .version(1)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBinding = false
            val bound = if (service != null && service.pingBinder()) {
                ILuxShellService.Stub.asInterface(service)
            } else null
            shellService = bound
            pendingBind?.complete(bound)
            pendingBind = null
            emitStatus()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBinding = false
            shellService = null
            pendingBind?.complete(null)
            pendingBind = null
            emitStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        emitStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        isBinding = false
        emitStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                emitStatus()
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    runCatching { Shizuku.bindUserService(userServiceArgs, serviceConnection) }
                }
            }
        }

    fun register() {
        if (registered) return
        registered = true
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
    }

    fun unregister() {
        if (!registered) return
        registered = false
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
        unbindService()
    }

    fun unbindService() {
        runCatching {
            if (shellService != null || isBinding) {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
            }
        }
        shellService = null
        isBinding = false
    }

    fun isShizukuInstalled(): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun isBinderAlive(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean = runCatching {
        isBinderAlive() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun getStatusMap(): Map<String, Any?> {
        val installed = isShizukuInstalled()
        val running = isBinderAlive()
        val granted = if (running) hasPermission() else false
        val version = if (running) runCatching { Shizuku.getVersion() }.getOrDefault(-1) else -1
        val shizukuUid = if (running && granted) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
        val bound = shellService != null && runCatching { shellService!!.asBinder().pingBinder() }.getOrDefault(false)
        val statusCode = when {
            !installed -> "NOT_INSTALLED"
            !running -> "STOPPED"
            !granted -> "PERMISSION_REQUIRED"
            bound -> "READY"
            else -> "AUTHORIZED_DISCONNECTED"
        }
        val statusLabel = when (statusCode) {
            "NOT_INSTALLED" -> "Shizuku not installed"
            "STOPPED" -> "Shizuku installed, service stopped"
            "PERMISSION_REQUIRED" -> "Authorization required"
            "AUTHORIZED_DISCONNECTED" -> "Authorized — service connecting"
            "READY" -> if (shizukuUid == 0) "Connected (Root UID 0)" else "Connected (ADB Shell UID $shizukuUid)"
            else -> "Unavailable"
        }
        return mapOf(
            "status" to statusCode,
            "label" to statusLabel,
            "installed" to installed,
            "running" to running,
            "permissionGranted" to granted,
            "serviceBound" to bound,
            "version" to version,
            "uid" to shizukuUid,
            "isShellMode" to (shizukuUid == 2000),
            "isRootMode" to (shizukuUid == 0)
        )
    }

    fun requestPermission(): Map<String, Any?> {
        if (!isShizukuInstalled()) {
            return mapOf("ok" to false, "error" to "Shizuku app is not installed on this device.")
        }
        if (!isBinderAlive()) {
            return mapOf("ok" to false, "error" to "Shizuku service is not running. Start Shizuku via Wireless Debugging or ADB first.")
        }
        return try {
            if (hasPermission()) {
                runCatching { Shizuku.bindUserService(userServiceArgs, serviceConnection) }
                mapOf("ok" to true, "alreadyGranted" to true)
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
                mapOf("ok" to true, "requested" to true)
            } else {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
                mapOf("ok" to true, "requested" to true)
            }
        } catch (e: Exception) {
            mapOf("ok" to false, "error" to (e.message ?: "Unable to request Shizuku permission."))
        }
    }

    suspend fun ensureService(): ILuxShellService? = withContext(Dispatchers.IO) {
        val current = shellService
        if (current != null && runCatching { current.asBinder().pingBinder() }.getOrDefault(false)) {
            return@withContext current
        }
        if (!isBinderAlive() || !hasPermission()) return@withContext null

        val deferred = CompletableDeferred<ILuxShellService?>()
        pendingBind = deferred
        isBinding = true
        val started = withContext(Dispatchers.Main) {
            runCatching {
                Shizuku.bindUserService(userServiceArgs, serviceConnection)
                true
            }.getOrDefault(false)
        }
        if (!started) {
            isBinding = false
            pendingBind = null
            return@withContext null
        }
        withTimeoutOrNull(BIND_TIMEOUT_MS) { deferred.await() }
    }

    suspend fun listRestrictedDirectory(path: String, showHidden: Boolean): Map<String, Any?> {
        val service = ensureService()
            ?: return mapOf("ok" to false, "error" to "Shizuku UserService unavailable. Ensure Shizuku is running and authorized.")
        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject(service.listDirectoryJson(path, showHidden))
                if (!json.optBoolean("ok", false)) {
                    return@withContext mapOf("ok" to false, "error" to json.optString("error", "Shizuku listing failed."))
                }
                val arr = json.optJSONArray("items")
                val list = mutableListOf<Map<String, Any?>>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        list.add(
                            mapOf(
                                "name" to o.optString("name"),
                                "path" to o.optString("path"),
                                "isDirectory" to o.optBoolean("isDirectory"),
                                "sizeBytes" to o.optLong("sizeBytes"),
                                "lastModifiedMillis" to o.optLong("lastModifiedMillis"),
                                "childCount" to o.optInt("childCount")
                            )
                        )
                    }
                }
                mapOf(
                    "ok" to true,
                    "path" to json.optString("path", path),
                    "uid" to json.optInt("uid", -1),
                    "items" to list
                )
            } catch (e: Exception) {
                shellService = null
                emitStatus()
                mapOf("ok" to false, "error" to (e.message ?: "Shizuku binder disconnected during listing."))
            }
        }
    }

    suspend fun getDeviceProps(): Map<String, Any?> {
        val service = ensureService()
            ?: return mapOf("ok" to false, "error" to "Shizuku UserService unavailable.")
        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject(service.getDevicePropsJson())
                val propsObj = json.optJSONObject("props")
                val propsMap = mutableMapOf<String, String>()
                if (propsObj != null) {
                    val keys = propsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        propsMap[k] = propsObj.optString(k)
                    }
                }
                mapOf(
                    "ok" to true,
                    "uid" to json.optInt("uid", -1),
                    "isShellMode" to json.optBoolean("isShellMode"),
                    "isRootMode" to json.optBoolean("isRootMode"),
                    "selinux" to json.optString("selinux", "unknown"),
                    "props" to propsMap
                )
            } catch (e: Exception) {
                shellService = null
                emitStatus()
                mapOf("ok" to false, "error" to (e.message ?: "Failed to read privileged device info."))
            }
        }
    }

    suspend fun getPackageDataInfo(packageName: String): Map<String, Any?> {
        val service = ensureService()
            ?: return mapOf("ok" to false, "error" to "Shizuku UserService unavailable.")
        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject(service.getPackagePathInfoJson(packageName))
                if (!json.optBoolean("ok", false)) {
                    mapOf("ok" to false, "error" to json.optString("error", "Invalid request."))
                } else {
                    mapOf(
                        "ok" to true,
                        "packageName" to json.optString("packageName"),
                        "androidDataExists" to json.optBoolean("androidDataExists"),
                        "androidDataPath" to json.optString("androidDataPath"),
                        "androidDataBytes" to json.optLong("androidDataBytes"),
                        "androidObbExists" to json.optBoolean("androidObbExists"),
                        "androidObbPath" to json.optString("androidObbPath"),
                        "androidObbBytes" to json.optLong("androidObbBytes")
                    )
                }
            } catch (e: Exception) {
                shellService = null
                emitStatus()
                mapOf("ok" to false, "error" to (e.message ?: "Shizuku package inspection failed."))
            }
        }
    }

    private fun emitStatus() {
        onStatusChanged(getStatusMap())
    }
}
