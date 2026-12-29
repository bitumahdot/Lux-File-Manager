package com.luxfilemanager.app.system

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Lightweight SQLite store for Favorites, Bookmarks, Recent Searches, and Trash metadata.
 * Zero annotation-processor overhead and ultra-low RAM footprint on 2GB devices.
 */
class LuxLocalDatabase(context: Context) : SQLiteOpenHelper(context, "lux_files.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE favorites (
                path TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                uri_string TEXT NOT NULL,
                parent_path TEXT NOT NULL,
                is_directory INTEGER NOT NULL,
                size_bytes INTEGER NOT NULL,
                last_modified_millis INTEGER NOT NULL,
                mime_type TEXT NOT NULL,
                is_saf_uri INTEGER NOT NULL,
                added_at_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE bookmarks (
                path TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                uri_string TEXT NOT NULL,
                is_saf_uri INTEGER NOT NULL,
                added_at_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE recent_searches (
                query TEXT PRIMARY KEY,
                timestamp_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE trash_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                original_name TEXT NOT NULL,
                original_path TEXT NOT NULL,
                trash_path TEXT NOT NULL,
                size_bytes INTEGER NOT NULL,
                is_directory INTEGER NOT NULL,
                mime_type TEXT NOT NULL,
                deleted_at_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun getFavoritePaths(): Set<String> {
        val set = HashSet<String>()
        readableDatabase.rawQuery("SELECT path FROM favorites", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0))
        }
        return set
    }

    fun getFavorites(): List<Map<String, Any?>> {
        val list = mutableListOf<Map<String, Any?>>()
        readableDatabase.rawQuery("SELECT * FROM favorites ORDER BY added_at_millis DESC", null).use { c ->
            while (c.moveToNext()) {
                val path = c.getString(0)
                val name = c.getString(1)
                list.add(
                    mapOf(
                        "id" to path,
                        "path" to path,
                        "name" to name,
                        "uriString" to c.getString(2),
                        "parentPath" to c.getString(3),
                        "isDirectory" to (c.getInt(4) == 1),
                        "sizeBytes" to c.getLong(5),
                        "lastModifiedMillis" to c.getLong(6),
                        "mimeType" to c.getString(7),
                        "isSafUri" to (c.getInt(8) == 1),
                        "isFavorite" to true,
                        "extension" to name.substringAfterLast('.', "").lowercase().takeIf { name.contains('.') }.orEmpty()
                    )
                )
            }
        }
        return list
    }

    fun toggleFavorite(item: Map<String, Any?>): Boolean {
        val path = item["path"] as? String ?: return false
        val exists = readableDatabase.rawQuery("SELECT 1 FROM favorites WHERE path = ?", arrayOf(path)).use { it.moveToFirst() }
        return if (exists) {
            writableDatabase.delete("favorites", "path = ?", arrayOf(path))
            false
        } else {
            val cv = ContentValues().apply {
                put("path", path)
                put("name", (item["name"] as? String) ?: path.substringAfterLast('/'))
                put("uri_string", (item["uriString"] as? String) ?: "")
                put("parent_path", (item["parentPath"] as? String) ?: "")
                put("is_directory", if ((item["isDirectory"] as? Boolean) == true) 1 else 0)
                put("size_bytes", (item["sizeBytes"] as? Number)?.toLong() ?: 0L)
                put("last_modified_millis", (item["lastModifiedMillis"] as? Number)?.toLong() ?: 0L)
                put("mime_type", (item["mimeType"] as? String) ?: "application/octet-stream")
                put("is_saf_uri", if ((item["isSafUri"] as? Boolean) == true) 1 else 0)
                put("added_at_millis", System.currentTimeMillis())
            }
            writableDatabase.insertWithOnConflict("favorites", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            true
        }
    }

    fun getBookmarks(): List<Map<String, Any?>> {
        val list = mutableListOf<Map<String, Any?>>()
        readableDatabase.rawQuery("SELECT * FROM bookmarks ORDER BY added_at_millis DESC", null).use { c ->
            while (c.moveToNext()) {
                list.add(
                    mapOf(
                        "path" to c.getString(0),
                        "name" to c.getString(1),
                        "uriString" to c.getString(2),
                        "isSafUri" to (c.getInt(3) == 1),
                        "addedAtMillis" to c.getLong(4)
                    )
                )
            }
        }
        return list
    }

    fun addBookmark(name: String, path: String, isSaf: Boolean) {
        val cv = ContentValues().apply {
            put("path", path)
            put("name", name)
            put("uri_string", path)
            put("is_saf_uri", if (isSaf) 1 else 0)
            put("added_at_millis", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("bookmarks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun removeBookmark(path: String) {
        writableDatabase.delete("bookmarks", "path = ?", arrayOf(path))
    }

    fun saveSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val cv = ContentValues().apply {
            put("query", q)
            put("timestamp_millis", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("recent_searches", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getRecentSearches(limit: Int = 10): List<String> {
        val list = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT query FROM recent_searches ORDER BY timestamp_millis DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) list.add(c.getString(0))
        }
        return list
    }

    fun recordTrash(
        originalName: String,
        originalPath: String,
        trashPath: String,
        sizeBytes: Long,
        isDirectory: Boolean,
        mimeType: String
    ) {
        val cv = ContentValues().apply {
            put("original_name", originalName)
            put("original_path", originalPath)
            put("trash_path", trashPath)
            put("size_bytes", sizeBytes)
            put("is_directory", if (isDirectory) 1 else 0)
            put("mime_type", mimeType)
            put("deleted_at_millis", System.currentTimeMillis())
        }
        writableDatabase.insert("trash_items", null, cv)
    }

    fun getTrashItems(): List<Map<String, Any?>> {
        val list = mutableListOf<Map<String, Any?>>()
        readableDatabase.rawQuery("SELECT * FROM trash_items ORDER BY deleted_at_millis DESC", null).use { c ->
            while (c.moveToNext()) {
                list.add(
                    mapOf(
                        "id" to c.getLong(0),
                        "originalName" to c.getString(1),
                        "originalPath" to c.getString(2),
                        "trashPath" to c.getString(3),
                        "sizeBytes" to c.getLong(4),
                        "isDirectory" to (c.getInt(5) == 1),
                        "mimeType" to c.getString(6),
                        "deletedAtMillis" to c.getLong(7)
                    )
                )
            }
        }
        return list
    }

    fun deleteTrashRecord(id: Long) {
        writableDatabase.delete("trash_items", "id = ?", arrayOf(id.toString()))
    }

    fun clearTrashRecords() {
        writableDatabase.delete("trash_items", null, null)
    }
}
