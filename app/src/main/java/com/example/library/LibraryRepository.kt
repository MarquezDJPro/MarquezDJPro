package com.example.library

import com.example.data.VdjDatabaseHelper
import com.example.model.LibrarySortMode
import com.example.model.LibraryTrack
import org.json.JSONArray
import org.json.JSONObject

/**
 * Manages the SQLite-cached DJ track library, search, crate filtering, sorting,
 * and M3U / JSON crate import for offline and live performance browsing.
 */
class LibraryRepository(private val db: VdjDatabaseHelper) {

    fun getCachedTracks(): List<LibraryTrack> = db.getAllTracks()

    fun cacheTracks(tracks: List<LibraryTrack>) {
        db.upsertTracks(tracks)
    }

    fun filterAndSort(
        tracks: List<LibraryTrack>,
        query: String,
        crate: String?,
        sortMode: LibrarySortMode
    ): List<LibraryTrack> {
        val q = query.trim().lowercase()
        val filtered = tracks.filter { track ->
            val matchesCrate = crate.isNullOrBlank() || crate == "All Crates" ||
                track.crateName.equals(crate, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                track.title.lowercase().contains(q) ||
                track.artist.lowercase().contains(q) ||
                track.musicalKey.lowercase().contains(q) ||
                track.crateName.lowercase().contains(q)
            matchesCrate && matchesQuery
        }

        return when (sortMode) {
            LibrarySortMode.TITLE -> filtered.sortedBy { it.title.lowercase() }
            LibrarySortMode.BPM -> filtered.sortedBy { it.bpm }
            LibrarySortMode.KEY -> filtered.sortedBy { camelotSortOrder(it.musicalKey) }
            LibrarySortMode.ENERGY -> filtered.sortedByDescending { it.energy }
        }
    }

    fun parseM3uOrJsonPlaylist(content: String, crateName: String): Result<List<LibraryTrack>> {
        return runCatching {
            val trimmed = content.trim()
            if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
                val arr = if (trimmed.startsWith("[")) {
                    JSONArray(trimmed)
                } else {
                    JSONObject(trimmed).getJSONArray("tracks")
                }
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val path = obj.optString("filePath", obj.optString("path", ""))
                        val title = obj.optString("title").ifBlank { path.substringAfterLast('/').substringAfterLast('\\') }
                        if (title.isNotBlank()) {
                            add(
                                LibraryTrack(
                                    id = obj.optString("id", "trk_${path.hashCode()}_$i"),
                                    title = title,
                                    artist = obj.optString("artist", "Unknown Artist"),
                                    bpm = obj.optDouble("bpm", 0.0),
                                    musicalKey = obj.optString("key", obj.optString("musicalKey", "--")),
                                    energy = obj.optInt("energy", 5).coerceIn(1, 10),
                                    durationSeconds = obj.optInt("durationSeconds", 0),
                                    crateName = obj.optString("crateName", crateName),
                                    filePath = path.ifBlank { title }
                                )
                            )
                        }
                    }
                }
            } else {
                // Parse #EXTM3U playlist exported from VirtualDJ
                val lines = trimmed.lines()
                val tracks = mutableListOf<LibraryTrack>()
                var pendingTitle = ""
                var pendingArtist = "Unknown Artist"
                var pendingDuration = 0
                lines.forEachIndexed { idx, rawLine ->
                    val line = rawLine.trim()
                    if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                        val afterColon = line.substringAfter(":")
                        pendingDuration = afterColon.substringBefore(",").toIntOrNull()?.coerceAtLeast(0) ?: 0
                        val meta = afterColon.substringAfter(",", "")
                        if (meta.contains(" - ")) {
                            pendingArtist = meta.substringBefore(" - ").trim()
                            pendingTitle = meta.substringAfter(" - ").trim()
                        } else {
                            pendingTitle = meta.trim()
                        }
                    } else if (line.isNotEmpty() && !line.startsWith("#")) {
                        val fallbackTitle = line.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
                        tracks.add(
                            LibraryTrack(
                                id = "m3u_${line.hashCode()}_$idx",
                                title = pendingTitle.ifBlank { fallbackTitle },
                                artist = pendingArtist,
                                bpm = 0.0,
                                musicalKey = "--",
                                energy = 5,
                                durationSeconds = pendingDuration,
                                crateName = crateName,
                                filePath = line
                            )
                        )
                        pendingTitle = ""
                        pendingArtist = "Unknown Artist"
                        pendingDuration = 0
                    }
                }
                tracks
            }
        }
    }

    private fun camelotSortOrder(key: String): String {
        val clean = key.trim().uppercase()
        val num = clean.takeWhile { it.isDigit() }.toIntOrNull()
        return if (num != null) {
            String.format("%02d%s", num, clean.dropWhile { it.isDigit() })
        } else {
            "99$clean"
        }
    }
}
