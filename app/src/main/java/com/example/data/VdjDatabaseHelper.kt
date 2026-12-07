package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.model.ControllerMappingProfile
import com.example.model.DeckId
import com.example.model.LibraryTrack
import com.example.model.RecordingInfo
import com.example.model.RecordingTarget
import com.example.model.SessionLogEntry

class VdjDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    companion object {
        private const val DATABASE_NAME = "vdj_mobile.db"
        private const val DATABASE_VERSION = 2

        private const val TABLE_MAPPINGS = "controller_mappings"
        private const val TABLE_TRACKS = "library_tracks"
        private const val TABLE_SESSION_LOGS = "session_logs"
        private const val TABLE_RECORDINGS = "recordings"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_MAPPINGS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                device_pattern TEXT NOT NULL,
                vendor_id INTEGER,
                product_id INTEGER,
                json_blob TEXT NOT NULL,
                is_built_in INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_TRACKS (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                bpm REAL NOT NULL,
                musical_key TEXT NOT NULL,
                energy INTEGER NOT NULL,
                duration_sec INTEGER NOT NULL,
                crate_name TEXT NOT NULL,
                file_path TEXT NOT NULL,
                last_loaded_at INTEGER NOT NULL DEFAULT 0,
                media_uri TEXT NOT NULL DEFAULT '',
                is_video INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_SESSION_LOGS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                deck_id TEXT NOT NULL,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                bpm REAL NOT NULL,
                musical_key TEXT NOT NULL,
                notes TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_RECORDINGS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                file_name TEXT NOT NULL,
                file_path TEXT NOT NULL,
                target TEXT NOT NULL,
                duration_sec INTEGER NOT NULL,
                created_at_ms INTEGER NOT NULL,
                size_bytes INTEGER NOT NULL
            )
            """.trimIndent()
        )

        seedBuiltInMappings(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE $TABLE_TRACKS ADD COLUMN media_uri TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE $TABLE_TRACKS ADD COLUMN is_video INTEGER NOT NULL DEFAULT 0") }
        } else {
            db.execSQL("DROP TABLE IF EXISTS $TABLE_MAPPINGS")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_TRACKS")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_SESSION_LOGS")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_RECORDINGS")
            onCreate(db)
        }
    }

    private fun seedBuiltInMappings(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        BuiltInMappings.all.forEach { profile ->
            val values = ContentValues().apply {
                put("id", profile.id)
                put("name", profile.name)
                put("device_pattern", profile.devicePattern)
                if (profile.vendorId != null) put("vendor_id", profile.vendorId) else putNull("vendor_id")
                if (profile.productId != null) put("product_id", profile.productId) else putNull("product_id")
                put("json_blob", MappingJsonSerializer.toJson(profile))
                put("is_built_in", 1)
                put("updated_at", now)
            }
            db.insertWithOnConflict(TABLE_MAPPINGS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun getAllMappings(): List<ControllerMappingProfile> {
        val db = readableDatabase
        val list = mutableListOf<ControllerMappingProfile>()
        db.query(TABLE_MAPPINGS, arrayOf("json_blob"), null, null, null, null, "is_built_in DESC, name ASC").use { cursor ->
            while (cursor.moveToNext()) {
                val json = cursor.getString(0)
                MappingJsonSerializer.fromJson(json).getOrNull()?.let { list.add(it) }
            }
        }
        return list
    }

    fun upsertMapping(profile: ControllerMappingProfile) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("id", profile.id)
            put("name", profile.name)
            put("device_pattern", profile.devicePattern)
            if (profile.vendorId != null) put("vendor_id", profile.vendorId) else putNull("vendor_id")
            if (profile.productId != null) put("product_id", profile.productId) else putNull("product_id")
            put("json_blob", MappingJsonSerializer.toJson(profile))
            put("is_built_in", if (profile.isBuiltIn) 1 else 0)
            put("updated_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict(TABLE_MAPPINGS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteMapping(id: String) {
        writableDatabase.delete(TABLE_MAPPINGS, "id = ? AND is_built_in = 0", arrayOf(id))
    }

    fun getAllTracks(): List<LibraryTrack> {
        val db = readableDatabase
        val list = mutableListOf<LibraryTrack>()
        db.query(TABLE_TRACKS, null, null, null, null, null, "title ASC").use { cursor ->
            val idxId = cursor.getColumnIndexOrThrow("id")
            val idxTitle = cursor.getColumnIndexOrThrow("title")
            val idxArtist = cursor.getColumnIndexOrThrow("artist")
            val idxBpm = cursor.getColumnIndexOrThrow("bpm")
            val idxKey = cursor.getColumnIndexOrThrow("musical_key")
            val idxEnergy = cursor.getColumnIndexOrThrow("energy")
            val idxDur = cursor.getColumnIndexOrThrow("duration_sec")
            val idxCrate = cursor.getColumnIndexOrThrow("crate_name")
            val idxPath = cursor.getColumnIndexOrThrow("file_path")
            val idxLoaded = cursor.getColumnIndexOrThrow("last_loaded_at")
            val idxMediaUri = cursor.getColumnIndex("media_uri")
            val idxIsVideo = cursor.getColumnIndex("is_video")
            while (cursor.moveToNext()) {
                list.add(
                    LibraryTrack(
                        id = cursor.getString(idxId),
                        title = cursor.getString(idxTitle),
                        artist = cursor.getString(idxArtist),
                        bpm = cursor.getDouble(idxBpm),
                        musicalKey = cursor.getString(idxKey),
                        energy = cursor.getInt(idxEnergy),
                        durationSeconds = cursor.getInt(idxDur),
                        crateName = cursor.getString(idxCrate),
                        filePath = cursor.getString(idxPath),
                        lastLoadedAt = cursor.getLong(idxLoaded),
                        mediaUri = if (idxMediaUri >= 0) cursor.getString(idxMediaUri).orEmpty() else "",
                        isVideo = idxIsVideo >= 0 && cursor.getInt(idxIsVideo) == 1
                    )
                )
            }
        }
        return list
    }

    fun upsertTracks(tracks: List<LibraryTrack>) {
        if (tracks.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            tracks.forEach { track ->
                val values = ContentValues().apply {
                    put("id", track.id)
                    put("title", track.title)
                    put("artist", track.artist)
                    put("bpm", track.bpm)
                    put("musical_key", track.musicalKey)
                    put("energy", track.energy)
                    put("duration_sec", track.durationSeconds)
                    put("crate_name", track.crateName)
                    put("file_path", track.filePath)
                    put("last_loaded_at", track.lastLoadedAt)
                    put("media_uri", track.mediaUri)
                    put("is_video", if (track.isVideo) 1 else 0)
                }
                db.insertWithOnConflict(TABLE_TRACKS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getSessionLogs(): List<SessionLogEntry> {
        val db = readableDatabase
        val list = mutableListOf<SessionLogEntry>()
        db.query(TABLE_SESSION_LOGS, null, null, null, null, null, "timestamp_ms DESC").use { cursor ->
            val idxId = cursor.getColumnIndexOrThrow("id")
            val idxTs = cursor.getColumnIndexOrThrow("timestamp_ms")
            val idxDeck = cursor.getColumnIndexOrThrow("deck_id")
            val idxTitle = cursor.getColumnIndexOrThrow("title")
            val idxArtist = cursor.getColumnIndexOrThrow("artist")
            val idxBpm = cursor.getColumnIndexOrThrow("bpm")
            val idxKey = cursor.getColumnIndexOrThrow("musical_key")
            val idxNotes = cursor.getColumnIndexOrThrow("notes")
            while (cursor.moveToNext()) {
                val deck = runCatching { DeckId.valueOf(cursor.getString(idxDeck)) }.getOrDefault(DeckId.A)
                list.add(
                    SessionLogEntry(
                        id = cursor.getLong(idxId),
                        timestampMillis = cursor.getLong(idxTs),
                        deckId = deck,
                        title = cursor.getString(idxTitle),
                        artist = cursor.getString(idxArtist),
                        bpm = cursor.getDouble(idxBpm),
                        musicalKey = cursor.getString(idxKey),
                        notes = cursor.getString(idxNotes)
                    )
                )
            }
        }
        return list
    }

    fun insertSessionLog(entry: SessionLogEntry): Long {
        val values = ContentValues().apply {
            put("timestamp_ms", entry.timestampMillis)
            put("deck_id", entry.deckId.name)
            put("title", entry.title)
            put("artist", entry.artist)
            put("bpm", entry.bpm)
            put("musical_key", entry.musicalKey)
            put("notes", entry.notes)
        }
        return writableDatabase.insert(TABLE_SESSION_LOGS, null, values)
    }

    fun clearSessionLogs() {
        writableDatabase.delete(TABLE_SESSION_LOGS, null, null)
    }

    fun getRecordings(): List<RecordingInfo> {
        val db = readableDatabase
        val list = mutableListOf<RecordingInfo>()
        db.query(TABLE_RECORDINGS, null, null, null, null, null, "created_at_ms DESC").use { cursor ->
            val idxId = cursor.getColumnIndexOrThrow("id")
            val idxName = cursor.getColumnIndexOrThrow("file_name")
            val idxPath = cursor.getColumnIndexOrThrow("file_path")
            val idxTarget = cursor.getColumnIndexOrThrow("target")
            val idxDur = cursor.getColumnIndexOrThrow("duration_sec")
            val idxCreated = cursor.getColumnIndexOrThrow("created_at_ms")
            val idxSize = cursor.getColumnIndexOrThrow("size_bytes")
            while (cursor.moveToNext()) {
                val target = runCatching { RecordingTarget.valueOf(cursor.getString(idxTarget)) }
                    .getOrDefault(RecordingTarget.PHONE)
                list.add(
                    RecordingInfo(
                        id = cursor.getLong(idxId),
                        fileName = cursor.getString(idxName),
                        filePath = cursor.getString(idxPath),
                        target = target,
                        durationSeconds = cursor.getLong(idxDur),
                        createdAtMillis = cursor.getLong(idxCreated),
                        sizeBytes = cursor.getLong(idxSize)
                    )
                )
            }
        }
        return list
    }

    fun insertRecording(info: RecordingInfo): Long {
        val values = ContentValues().apply {
            put("file_name", info.fileName)
            put("file_path", info.filePath)
            put("target", info.target.name)
            put("duration_sec", info.durationSeconds)
            put("created_at_ms", info.createdAtMillis)
            put("size_bytes", info.sizeBytes)
        }
        return writableDatabase.insert(TABLE_RECORDINGS, null, values)
    }
}
