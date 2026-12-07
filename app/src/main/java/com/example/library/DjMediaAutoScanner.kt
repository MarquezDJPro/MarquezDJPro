package com.example.library

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.audio.BuiltInTestAudioEngine
import com.example.model.LibraryTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class PickerFileType(val shortBadge: String) {
    FOLDER("DIR"),
    AUDIO("AUDIO"),
    VIDEO("MP4"),
    PLAYLIST_CRATE("CRATE"),
    MIDI_JSON("JSON")
}

enum class FilePickerMode(val title: String) {
    MEDIA_FOR_DECK("PICK TRACK OR MP4"),
    VIDEO_FOR_DECK("PICK MP4 VIDEO"),
    PLAYLIST_CRATE("IMPORT VDJ / SERATO / M3U"),
    MIDI_JSON("IMPORT MIDI MAPPING JSON"),
    SAMPLER_AUDIO_FOR_SLOT("ASSIGN USER SAMPLER AUDIO")
}

data class DiscoveredMediaFile(
    val id: String,
    val name: String,
    val title: String,
    val artist: String,
    val uriString: String,
    val folderName: String,
    val parentPath: String,
    val sizeBytes: Long,
    val durationSeconds: Int,
    val bpm: Double,
    val musicalKey: String,
    val type: PickerFileType,
    val sourceTag: String,
    val isDirectory: Boolean = false,
    val energy: Int = 6,
    val isPreAnalyzed: Boolean = false
)

data class AutoScanResult(
    val files: List<DiscoveredMediaFile>,
    val folders: List<String>,
    val importedCrateTracks: List<LibraryTrack>,
    val summaryText: String
)

/**
 * Automatic media and crate finder modeled after VirtualDJ and Serato DJ.
 * Zero-manual-folder workflow: automatically indexes MediaStore Audio/Video, readable
 * public Music/Downloads/VirtualDJ/_Serato_ directories, persisted imported track URIs,
 * and Marquez DJ Pro's internal Booth & Test Audio library.
 */
class DjMediaAutoScanner(private val context: Context) {

    private val linkedPrefs = context.applicationContext
        .getSharedPreferences("marquez_linked_folders", Context.MODE_PRIVATE)

    fun getLinkedTreeUris(): List<Uri> {
        val raw = linkedPrefs.getStringSet(KEY_LINKED_URIS, emptySet()).orEmpty()
        return raw.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
    }

    fun addLinkedTreeUri(uri: Uri) {
        val existing = linkedPrefs.getStringSet(KEY_LINKED_URIS, emptySet()).orEmpty().toMutableSet()
        existing.add(uri.toString())
        linkedPrefs.edit().putStringSet(KEY_LINKED_URIS, existing).apply()
    }

    fun getImportedFileUris(): List<Uri> {
        val raw = linkedPrefs.getStringSet(KEY_IMPORTED_FILE_URIS, emptySet()).orEmpty()
        return raw.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
    }

    fun addImportedFileUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val existing = linkedPrefs.getStringSet(KEY_IMPORTED_FILE_URIS, emptySet()).orEmpty().toMutableSet()
        uris.forEach { existing.add(it.toString()) }
        linkedPrefs.edit().putStringSet(KEY_IMPORTED_FILE_URIS, existing).apply()
    }

    fun buildDiscoveredFileFromUri(uri: Uri, folderLabel: String = "Added Songs"): DiscoveredMediaFile? {
        var displayName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "Track.mp3"
        var sizeBytes = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    android.provider.OpenableColumns.DISPLAY_NAME,
                    android.provider.OpenableColumns.SIZE
                ),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (nIdx >= 0) {
                        c.getString(nIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    if (sIdx >= 0) {
                        sizeBytes = c.getLong(sIdx).coerceAtLeast(0L)
                    }
                }
            }
        }
        val mime = runCatching { context.contentResolver.getType(uri).orEmpty() }.getOrDefault("")
        val type = classifyMediaFile(displayName, mime) ?: PickerFileType.AUDIO
        return DiscoveredMediaFile(
            id = "imp_${uri.toString().hashCode()}",
            name = displayName,
            title = cleanTitleFromFilename(displayName),
            artist = extractArtistFromFilename(displayName, "My Music"),
            uriString = uri.toString(),
            folderName = folderLabel,
            parentPath = folderLabel,
            sizeBytes = sizeBytes,
            durationSeconds = 0,
            bpm = extractBpmFromName(displayName),
            musicalKey = extractKeyFromName(displayName),
            type = type,
            sourceTag = "Added Song",
            energy = estimateEnergyHint(displayName),
            isPreAnalyzed = false
        )
    }

    suspend fun scanAll(libraryRepo: LibraryRepository): AutoScanResult = withContext(Dispatchers.IO) {
        val discovered = LinkedHashMap<String, DiscoveredMediaFile>()
        val folderSet = linkedSetOf<String>()
        val importedCrateTracks = mutableListOf<LibraryTrack>()

        fun addFile(item: DiscoveredMediaFile) {
            val dedupKey = "${item.name.lowercase()}_${item.sizeBytes}_${item.folderName.lowercase()}"
            if (!discovered.containsKey(item.uriString) && !discovered.containsKey(dedupKey)) {
                discovered[item.uriString] = item
                if (item.folderName.isNotBlank()) folderSet.add(item.folderName)
            }
        }

        // 0. Always include built-in zero-network 124 BPM Concert Test Audio
        addFile(BuiltInTestAudioEngine.buildDiscoveredFile(context))

        // 1. Auto-scan MediaStore Audio & Video (local tracks & MP4 music videos)
        queryMediaStoreAudio().forEach(::addFile)
        queryMediaStoreVideo().forEach(::addFile)

        // 1b. Include persisted imported single/multi track URIs
        getImportedFileUris().forEach { uri ->
            buildDiscoveredFileFromUri(uri, "My Added Songs")?.let(::addFile)
        }

        // 2. Scan readable device folders automatically (Music, Downloads, Movies, VirtualDJ, _Serato_, Booth)
        val candidateRoots = buildList {
            add(context.filesDir to "Marquez Booth")
            context.getExternalFilesDir(null)?.let { add(it to "App Storage") }
            runCatching {
                @Suppress("DEPRECATION")
                val extRoot = Environment.getExternalStorageDirectory()
                if (extRoot != null && extRoot.exists()) {
                    add(File(extRoot, "Music") to "Music")
                    add(File(extRoot, "Download") to "Download")
                    add(File(extRoot, "Downloads") to "Downloads")
                    add(File(extRoot, "Movies") to "Movies")
                    add(File(extRoot, "Documents") to "Documents")
                    add(File(extRoot, "VirtualDJ") to "VirtualDJ")
                    add(File(extRoot, "_Serato_") to "Serato")
                    add(File(extRoot, "Serato") to "Serato")
                }
            }
        }

        candidateRoots.forEach { (dir, rootLabel) ->
            scanLocalDirectory(dir, rootLabel, depth = 0, maxDepth = 4) { item ->
                addFile(item)
                if (item.type == PickerFileType.PLAYLIST_CRATE) {
                    parseLocalCrateFile(File(item.uriString), libraryRepo)?.let { parsed ->
                        importedCrateTracks.addAll(parsed)
                    }
                }
            }
        }

        // 3. Scan any previously linked SAF folder trees silently in background
        getLinkedTreeUris().forEach { treeUri ->
            scanDocumentTree(treeUri, rootLabel = "Auto Library", depth = 0, maxDepth = 4) { item ->
                addFile(item)
                if (item.type == PickerFileType.PLAYLIST_CRATE) {
                    parseContentCrateUri(Uri.parse(item.uriString), item.name, libraryRepo)?.let { parsed ->
                        importedCrateTracks.addAll(parsed)
                    }
                }
            }
        }

        // 4. Include bundled MIDI mapping JSON templates from assets/mappings
        runCatching {
            context.assets.list("mappings")?.forEach { fileName ->
                if (fileName.endsWith(".json", ignoreCase = true)) {
                    addFile(
                        DiscoveredMediaFile(
                            id = "asset_map_$fileName",
                            name = fileName,
                            title = fileName.substringBeforeLast('.').replace('_', ' '),
                            artist = "Bundled Controller Mapping",
                            uriString = "asset://mappings/$fileName",
                            folderName = "Bundled Mappings",
                            parentPath = "assets/mappings",
                            sizeBytes = 2048L,
                            durationSeconds = 0,
                            bpm = 0.0,
                            musicalKey = "--",
                            type = PickerFileType.MIDI_JSON,
                            sourceTag = "Bundled",
                            energy = 5,
                            isPreAnalyzed = true
                        )
                    )
                }
            }
        }

        val allFiles = discovered.values.sortedWith(
            compareBy<DiscoveredMediaFile> { it.type.ordinal }.thenBy { it.title.lowercase() }
        )
        val audioCount = allFiles.count { it.type == PickerFileType.AUDIO }
        val videoCount = allFiles.count { it.type == PickerFileType.VIDEO }
        val crateCount = allFiles.count { it.type == PickerFileType.PLAYLIST_CRATE }
        val jsonCount = allFiles.count { it.type == PickerFileType.MIDI_JSON }
        val summary = "Auto-Found $audioCount audio • $videoCount MP4 • $crateCount crates • $jsonCount JSON"

        AutoScanResult(
            files = allFiles,
            folders = folderSet.toList().sorted(),
            importedCrateTracks = importedCrateTracks,
            summaryText = summary
        )
    }

    fun listDirectChildrenForPath(
        folderName: String,
        allFiles: List<DiscoveredMediaFile>
    ): List<DiscoveredMediaFile> {
        return allFiles.filter { it.folderName.equals(folderName, ignoreCase = true) }
    }

    private fun queryMediaStoreAudio(): List<DiscoveredMediaFile> {
        val result = mutableListOf<DiscoveredMediaFile>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: "Track_$id.mp3"
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Local Library"
                    val durationSec = (cursor.getLong(durCol) / 1000L).toInt().coerceAtLeast(0)
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty().trim('/') else "Music"
                    val folder = relPath.substringAfterLast('/').ifBlank { "Music" }
                    val contentUri = ContentUris.withAppendedId(uri, id)

                    result.add(
                        DiscoveredMediaFile(
                            id = "ms_aud_$id",
                            name = displayName,
                            title = title,
                            artist = artist,
                            uriString = contentUri.toString(),
                            folderName = folder,
                            parentPath = relPath.ifBlank { "Music" },
                            sizeBytes = size,
                            durationSeconds = durationSec,
                            bpm = extractBpmFromName(displayName),
                            musicalKey = extractKeyFromName(displayName),
                            type = PickerFileType.AUDIO,
                            sourceTag = "Auto-Found"
                        )
                    )
                }
            }
        }
        return result
    }

    private fun queryMediaStoreVideo(): List<DiscoveredMediaFile> {
        val result = mutableListOf<DiscoveredMediaFile>()
        val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: "Video_$id.mp4"
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val durationSec = (cursor.getLong(durCol) / 1000L).toInt().coerceAtLeast(0)
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty().trim('/') else "Movies"
                    val folder = relPath.substringAfterLast('/').ifBlank { "Movies" }
                    val contentUri = ContentUris.withAppendedId(uri, id)

                    result.add(
                        DiscoveredMediaFile(
                            id = "ms_vid_$id",
                            name = displayName,
                            title = title,
                            artist = "MP4 Video Mix",
                            uriString = contentUri.toString(),
                            folderName = folder,
                            parentPath = relPath.ifBlank { "Movies" },
                            sizeBytes = size,
                            durationSeconds = durationSec,
                            bpm = extractBpmFromName(displayName),
                            musicalKey = extractKeyFromName(displayName),
                            type = PickerFileType.VIDEO,
                            sourceTag = "Auto-Found"
                        )
                    )
                }
            }
        }
        return result
    }

    private fun scanLocalDirectory(
        dir: File,
        folderLabel: String,
        depth: Int,
        maxDepth: Int,
        onFound: (DiscoveredMediaFile) -> Unit
    ) {
        if (depth > maxDepth || !dir.exists() || !dir.isDirectory || !dir.canRead()) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (child.name.startsWith(".") && !child.name.equals("_Serato_", ignoreCase = true)) continue
            if (child.isDirectory) {
                scanLocalDirectory(child, child.name, depth + 1, maxDepth, onFound)
            } else if (child.canRead()) {
                val type = classifyMediaFile(child.name) ?: continue
                if (child.name.equals("marquez_intro_fx.wav", ignoreCase = true) ||
                    child.name.equals(BuiltInTestAudioEngine.TEST_TRACK_FILENAME, ignoreCase = true)
                ) continue
                onFound(
                    DiscoveredMediaFile(
                        id = "file_${child.absolutePath.hashCode()}",
                        name = child.name,
                        title = cleanTitleFromFilename(child.name),
                        artist = extractArtistFromFilename(child.name, folderLabel),
                        uriString = Uri.fromFile(child).toString(),
                        folderName = folderLabel,
                        parentPath = dir.absolutePath,
                        sizeBytes = child.length(),
                        durationSeconds = 0,
                        bpm = extractBpmFromName(child.name),
                        musicalKey = extractKeyFromName(child.name),
                        type = type,
                        sourceTag = if (folderLabel.contains("Serato", true) || folderLabel.contains("VirtualDJ", true)) folderLabel else "Folder"
                    )
                )
            }
        }
    }

    private fun scanDocumentTree(
        treeUri: Uri,
        rootLabel: String,
        depth: Int,
        maxDepth: Int,
        onFound: (DiscoveredMediaFile) -> Unit
    ) {
        if (depth > maxDepth) return
        val rootDocId = runCatching {
            if (DocumentsContract.isDocumentUri(context, treeUri)) {
                DocumentsContract.getDocumentId(treeUri)
            } else {
                DocumentsContract.getTreeDocumentId(treeUri)
            }
        }.getOrNull() ?: return

        scanDocumentNode(treeUri, rootDocId, rootLabel, depth, maxDepth, onFound)
    }

    private fun scanDocumentNode(
        treeUri: Uri,
        parentDocId: String,
        folderLabel: String,
        depth: Int,
        maxDepth: Int,
        onFound: (DiscoveredMediaFile) -> Unit
    ) {
        if (depth > maxDepth) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)

                while (c.moveToNext()) {
                    val docId = c.getString(idIdx)
                    val name = c.getString(nameIdx) ?: continue
                    val mime = c.getString(mimeIdx) ?: ""
                    val size = c.getLong(sizeIdx).coerceAtLeast(0L)

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        scanDocumentNode(treeUri, docId, name, depth + 1, maxDepth, onFound)
                    } else {
                        val type = classifyMediaFile(name, mime) ?: continue
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        onFound(
                            DiscoveredMediaFile(
                                id = "saf_${docId.hashCode()}",
                                name = name,
                                title = cleanTitleFromFilename(name),
                                artist = extractArtistFromFilename(name, folderLabel),
                                uriString = docUri.toString(),
                                folderName = folderLabel,
                                parentPath = folderLabel,
                                sizeBytes = size,
                                durationSeconds = 0,
                                bpm = extractBpmFromName(name),
                                musicalKey = extractKeyFromName(name),
                                type = type,
                                sourceTag = "Mounted"
                            )
                        )
                    }
                }
            }
        }
    }

    private fun parseLocalCrateFile(file: File, libraryRepo: LibraryRepository): List<LibraryTrack>? {
        if (!file.exists() || !file.canRead()) return null
        val lower = file.name.lowercase(Locale.US)
        val crateName = file.nameWithoutExtension.ifBlank { "Auto Crate" }
        return when {
            lower.endsWith(".crate") -> runCatching {
                parseSeratoCrateBytes(file.readBytes(), crateName)
            }.getOrNull()
            lower.endsWith(".xml") || lower.endsWith(".vdjfolder") -> runCatching {
                parseVdjXml(file.readText(), crateName)
            }.getOrNull()
            lower.endsWith(".m3u") || lower.endsWith(".m3u8") -> runCatching {
                libraryRepo.parseM3uOrJsonPlaylist(file.readText(), crateName).getOrNull()
            }.getOrNull()
            else -> null
        }
    }

    private fun parseContentCrateUri(uri: Uri, name: String, libraryRepo: LibraryRepository): List<LibraryTrack>? {
        val lower = name.lowercase(Locale.US)
        val crateName = name.substringBeforeLast('.').ifBlank { "Mounted Crate" }
        return when {
            lower.endsWith(".crate") -> runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?.let { parseSeratoCrateBytes(it, crateName) }
            }.getOrNull()
            lower.endsWith(".xml") || lower.endsWith(".vdjfolder") -> runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?.let { parseVdjXml(it, crateName) }
            }.getOrNull()
            lower.endsWith(".m3u") || lower.endsWith(".m3u8") -> runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?.let { libraryRepo.parseM3uOrJsonPlaylist(it, crateName).getOrNull() }
            }.getOrNull()
            else -> null
        }
    }

    fun readFileText(uriString: String): String? {
        return runCatching {
            when {
                uriString.startsWith("asset://") -> {
                    val assetPath = uriString.removePrefix("asset://")
                    context.assets.open(assetPath).bufferedReader().use { it.readText() }
                }
                uriString.startsWith("file://") -> {
                    File(Uri.parse(uriString).path.orEmpty()).readText()
                }
                else -> {
                    context.contentResolver.openInputStream(Uri.parse(uriString))
                        ?.bufferedReader()?.use { it.readText() }
                }
            }
        }.getOrNull()
    }

    fun readFileBytes(uriString: String): ByteArray? {
        return runCatching {
            if (uriString.startsWith("file://")) {
                File(Uri.parse(uriString).path.orEmpty()).readBytes()
            } else {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use { it.readBytes() }
            }
        }.getOrNull()
    }

    companion object {
        private const val KEY_LINKED_URIS = "linked_saf_tree_uris_v1"
        private const val KEY_IMPORTED_FILE_URIS = "imported_media_file_uris_v1"

        private val AUDIO_EXTS = setOf("mp3", "wav", "flac", "m4a", "aac", "ogg", "aiff", "opus")
        private val VIDEO_EXTS = setOf("mp4", "mov", "mkv", "webm", "m4v")
        private val CRATE_EXTS = setOf("m3u", "m3u8", "crate", "vdjfolder", "xml")

        fun classifyMediaFile(name: String, mimeType: String = ""): PickerFileType? {
            val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
            return when {
                ext in VIDEO_EXTS || mimeType.startsWith("video/") -> PickerFileType.VIDEO
                ext in AUDIO_EXTS || mimeType.startsWith("audio/") -> PickerFileType.AUDIO
                ext in CRATE_EXTS -> PickerFileType.PLAYLIST_CRATE
                ext == "json" -> PickerFileType.MIDI_JSON
                else -> null
            }
        }

        fun cleanTitleFromFilename(name: String): String {
            val stem = name.substringBeforeLast('.')
            return if (stem.contains(" - ")) stem.substringAfter(" - ").trim() else stem.trim()
        }

        fun extractArtistFromFilename(name: String, fallback: String): String {
            val stem = name.substringBeforeLast('.')
            return if (stem.contains(" - ")) stem.substringBefore(" - ").trim().ifBlank { fallback } else fallback
        }

        fun extractBpmFromName(name: String): Double {
            val regex = Regex("""\b(6\d|7\d|8\d|9\d|1[0-7]\d)(?:\.\d+)?\s*(?:bpm)?\b""", RegexOption.IGNORE_CASE)
            val match = regex.find(name) ?: return 0.0
            val bpm = match.groupValues[1].toDoubleOrNull() ?: return 0.0
            return if (bpm in 60.0..180.0) bpm else 0.0
        }

        fun extractKeyFromName(name: String): String {
            val camelot = Regex("""\b(1[0-2]|[1-9])[AB]\b""", RegexOption.IGNORE_CASE).find(name)
            return camelot?.value?.uppercase(Locale.US) ?: "--"
        }

        fun estimateEnergyHint(name: String): Int {
            val lower = name.lowercase(Locale.US)
            return when {
                lower.contains("hard") || lower.contains("festival") || lower.contains("rave") || lower.contains("drop") -> 9
                lower.contains("remix") || lower.contains("club") || lower.contains("bounce") || lower.contains("party") -> 8
                lower.contains("chill") || lower.contains("ambient") || lower.contains("acoustic") -> 4
                else -> 6
            }
        }

        /**
         * Parses Serato binary .crate subcrate files (`ptrk` big-endian UTF-16 track paths).
         */
        fun parseSeratoCrateBytes(bytes: ByteArray, crateName: String): List<LibraryTrack> {
            val tracks = mutableListOf<LibraryTrack>()
            val marker = byteArrayOf('p'.code.toByte(), 't'.code.toByte(), 'r'.code.toByte(), 'k'.code.toByte())
            var i = 0
            while (i <= bytes.size - 8) {
                if (bytes[i] == marker[0] && bytes[i + 1] == marker[1] &&
                    bytes[i + 2] == marker[2] && bytes[i + 3] == marker[3]
                ) {
                    val len = ((bytes[i + 4].toInt() and 0xFF) shl 24) or
                        ((bytes[i + 5].toInt() and 0xFF) shl 16) or
                        ((bytes[i + 6].toInt() and 0xFF) shl 8) or
                        (bytes[i + 7].toInt() and 0xFF)
                    val start = i + 8
                    if (len in 2..4096 && start + len <= bytes.size) {
                        val path = String(bytes, start, len, StandardCharsets.UTF_16BE).trim('\u0000', ' ')
                        if (path.isNotBlank()) {
                            val fileName = path.substringAfterLast('/').substringAfterLast('\\')
                            tracks.add(
                                LibraryTrack(
                                    id = "serato_${path.hashCode()}_${tracks.size}",
                                    title = cleanTitleFromFilename(fileName),
                                    artist = extractArtistFromFilename(fileName, "Serato Crate"),
                                    bpm = extractBpmFromName(fileName),
                                    musicalKey = extractKeyFromName(fileName),
                                    energy = 7,
                                    durationSeconds = 0,
                                    crateName = crateName,
                                    filePath = path,
                                    isVideo = classifyMediaFile(fileName) == PickerFileType.VIDEO
                                )
                            )
                        }
                        i = start + len
                        continue
                    }
                }
                i++
            }
            return tracks
        }

        /**
         * Parses VirtualDJ database.xml / .vdjfolder entries (`<Song FilePath="..." ... />`).
         */
        fun parseVdjXml(xmlText: String, crateName: String): List<LibraryTrack> {
            val tracks = mutableListOf<LibraryTrack>()
            val songRegex = Regex("""<Song\b([^>]+)/?>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            songRegex.findAll(xmlText).forEachIndexed { idx, match ->
                val attrs = match.groupValues[1]
                val filePath = attrValue(attrs, "FilePath") ?: attrValue(attrs, "Path") ?: return@forEachIndexed
                val fileName = filePath.substringAfterLast('/').substringAfterLast('\\')
                val title = attrValue(attrs, "Title")?.ifBlank { null } ?: cleanTitleFromFilename(fileName)
                val artist = attrValue(attrs, "Author")?.ifBlank { null }
                    ?: attrValue(attrs, "Artist")?.ifBlank { null }
                    ?: extractArtistFromFilename(fileName, "VirtualDJ")
                val bpm = attrValue(attrs, "Bpm")?.toDoubleOrNull() ?: extractBpmFromName(fileName)
                val key = attrValue(attrs, "Key")?.ifBlank { null } ?: extractKeyFromName(fileName)
                val lengthSec = attrValue(attrs, "SongLength")?.toDoubleOrNull()?.toInt() ?: 0

                tracks.add(
                    LibraryTrack(
                        id = "vdj_${filePath.hashCode()}_$idx",
                        title = title,
                        artist = artist,
                        bpm = bpm,
                        musicalKey = key,
                        energy = 7,
                        durationSeconds = lengthSec,
                        crateName = crateName,
                        filePath = filePath,
                        isVideo = classifyMediaFile(fileName) == PickerFileType.VIDEO
                    )
                )
            }
            return tracks
        }

        private fun attrValue(attrs: String, name: String): String? {
            val m = Regex("""\b$name\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE).find(attrs)
            return m?.groupValues?.getOrNull(1)
        }
    }
}
