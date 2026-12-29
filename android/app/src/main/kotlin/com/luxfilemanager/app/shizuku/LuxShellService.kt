package com.luxfilemanager.app.shizuku

import android.os.Process
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.system.exitProcess

/**
 * Genuine Shizuku UserService running in the privileged Shizuku process (typically shell UID 2000).
 * Only exposes bounded, read-only, sanitized operations — NO arbitrary command execution and
 * NO root-only assumptions.
 */
class LuxShellService : ILuxShellService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exit() {
        destroy()
    }

    override fun getUid(): Int = Process.myUid()

    override fun getSelinuxContext(): String {
        return runCatching {
            File("/proc/self/attr/current").readText().trim().trim('\u0000')
        }.getOrDefault("unknown")
    }

    override fun listDirectoryJson(path: String, showHidden: Boolean): String {
        val result = JSONObject()
        val items = JSONArray()
        return try {
            val clean = sanitizePath(path)
            val dir = File(clean)
            if (!dir.exists() || !dir.isDirectory) {
                result.put("ok", false)
                result.put("error", "Directory does not exist or is inaccessible: $clean")
                return result.toString()
            }
            val children = dir.listFiles()
            if (children == null) {
                result.put("ok", false)
                result.put("error", "Permission denied listing $clean at UID ${Process.myUid()}.")
                return result.toString()
            }
            var count = 0
            for (child in children) {
                if (count >= 1500) break
                if (!showHidden && child.name.startsWith(".")) continue
                val obj = JSONObject()
                obj.put("name", child.name)
                obj.put("path", child.absolutePath)
                obj.put("isDirectory", child.isDirectory)
                obj.put("sizeBytes", if (child.isDirectory) 0L else child.length().coerceAtLeast(0L))
                obj.put("lastModifiedMillis", child.lastModified())
                obj.put("childCount", if (child.isDirectory) runCatching { child.list()?.size ?: 0 }.getOrDefault(0) else 0)
                items.put(obj)
                count++
            }
            result.put("ok", true)
            result.put("path", clean)
            result.put("uid", Process.myUid())
            result.put("items", items)
            result.toString()
        } catch (e: Exception) {
            result.put("ok", false)
            result.put("error", e.message ?: "Shizuku directory listing failed.")
            result.toString()
        }
    }

    override fun getDirectorySize(path: String): Long {
        val clean = sanitizePath(path)
        val root = File(clean)
        if (!root.exists()) return -1L
        if (!root.isDirectory) return root.length().coerceAtLeast(0L)
        var total = 0L
        var visited = 0
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (stack.isNotEmpty() && visited < 10_000) {
            val current = stack.removeLast()
            val list = current.listFiles() ?: continue
            for (child in list) {
                visited++
                if (child.isDirectory) {
                    if (runCatching { child.canonicalPath == child.absolutePath }.getOrDefault(false)) {
                        stack.add(child)
                    }
                } else if (child.isFile) {
                    total += child.length().coerceAtLeast(0L)
                }
            }
        }
        return total
    }

    override fun getDevicePropsJson(): String {
        val obj = JSONObject()
        val allowed = listOf(
            "ro.product.manufacturer",
            "ro.product.model",
            "ro.build.version.release",
            "ro.build.version.sdk",
            "ro.build.version.security_patch",
            "ro.hardware",
            "ro.board.platform"
        )
        obj.put("uid", Process.myUid())
        obj.put("isShellMode", Process.myUid() == 2000)
        obj.put("isRootMode", Process.myUid() == 0)
        obj.put("selinux", getSelinuxContext())
        val props = JSONObject()
        for (key in allowed) {
            val value = runCatching {
                val proc = ProcessBuilder("getprop", key).start()
                val text = proc.inputStream.bufferedReader().use { it.readText().trim() }
                proc.waitFor()
                text
            }.getOrDefault("")
            if (value.isNotEmpty()) props.put(key, value)
        }
        obj.put("props", props)
        return obj.toString()
    }

    override fun getPackagePathInfoJson(packageName: String): String {
        val out = JSONObject()
        if (!Regex("^[a-zA-Z0-9._]+$").matches(packageName)) {
            out.put("ok", false)
            out.put("error", "Invalid package name.")
            return out.toString()
        }
        val dataDir = File("/storage/emulated/0/Android/data/$packageName")
        val obbDir = File("/storage/emulated/0/Android/obb/$packageName")
        out.put("ok", true)
        out.put("packageName", packageName)
        out.put("androidDataExists", dataDir.exists())
        out.put("androidDataPath", dataDir.absolutePath)
        out.put("androidDataBytes", if (dataDir.exists()) getDirectorySize(dataDir.absolutePath) else 0L)
        out.put("androidObbExists", obbDir.exists())
        out.put("androidObbPath", obbDir.absolutePath)
        out.put("androidObbBytes", if (obbDir.exists()) getDirectorySize(obbDir.absolutePath) else 0L)
        return out.toString()
    }

    private fun sanitizePath(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.startsWith("/")) { "Absolute path required." }
        require(!trimmed.contains('\u0000')) { "Invalid path characters." }
        require(!trimmed.contains("..")) { "Parent traversal segments are not allowed." }
        return trimmed
    }
}
