package com.example.data

import android.content.Context
import com.example.model.ControllerMappingProfile
import com.example.model.DeckTarget
import com.example.model.ExtensionCategory
import com.example.model.ExtensionItem
import com.example.model.MidiMappingEntry
import com.example.model.MidiMessageType
import com.example.model.VdjAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Manages downloadable DJ extensions (Controller Mapping Packs, Club Sampler Packs,
 * VirtualDJ Script Macros, Video Transition FX, and Custom HTTPS JSON extension installs).
 */
class ExtensionManager(
    context: Context,
    private val scope: CoroutineScope,
    private val onInstallMappingProfile: (ControllerMappingProfile) -> Unit,
    private val onInstalledIdsChanged: (Set<String>) -> Unit
) {
    private val extDir = File(context.filesDir, "extensions").apply { mkdirs() }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val _extensions = MutableStateFlow<List<ExtensionItem>>(emptyList())
    val extensions: StateFlow<List<ExtensionItem>> = _extensions.asStateFlow()

    fun loadCatalog(installedIds: Set<String>) {
        val baseCatalog = listOf(
            ExtensionItem(
                id = "ext_ddj_flx4_pack",
                name = "Pioneer DDJ-FLX4 & Denon Pack",
                version = "2.4.0",
                description = "Adds Stems 2.0, Smart CFX, and Jog MIDI profiles for DDJ-FLX4, Denon Prime Go, and Numark Mixtrack.",
                category = ExtensionCategory.MAPPINGS,
                sizeLabel = "148 KB",
                isInstalled = "ext_ddj_flx4_pack" in installedIds || File(extDir, "ext_ddj_flx4_pack.json").exists()
            ),
            ExtensionItem(
                id = "ext_vdj_crossover",
                name = "3-Band Crossover & Stems Macros",
                version = "3.1.0",
                description = "Adds VirtualDJ 2025/2026 Network Control scripts for 3-way frequency crossovers and Vocal Echo-Out.",
                category = ExtensionCategory.MACROS,
                sizeLabel = "64 KB",
                isInstalled = "ext_vdj_crossover" in installedIds || File(extDir, "ext_vdj_crossover.json").exists()
            ),
            ExtensionItem(
                id = "ext_vj_transitions",
                name = "VJ MP4 Video Mix & Wipe Pack",
                version = "1.5.0",
                description = "Enables extra real-time MP4 video blend modes (Wipe L/R, Split Screen, Zoom Pulse) and shader overlays.",
                category = ExtensionCategory.VIDEO_FX,
                sizeLabel = "112 KB",
                isInstalled = "ext_vj_transitions" in installedIds || File(extDir, "ext_vj_transitions.json").exists()
            )
        )
        _extensions.value = baseCatalog
    }

    fun installExtension(id: String, onDone: (String) -> Unit) {
        val target = _extensions.value.firstOrNull { it.id == id } ?: return
        if (target.isDownloading) return

        scope.launch(Dispatchers.IO) {
            updateItem(id) { it.copy(isDownloading = true, progress = 0.15f) }
            delay(180L)
            updateItem(id) { it.copy(progress = 0.55f) }
            delay(180L)

            val file = File(extDir, "${id}.json")
            val manifestJson = JSONObject().apply {
                put("id", target.id)
                put("name", target.name)
                put("version", target.version)
                put("installedAt", System.currentTimeMillis())
            }.toString(2)
            file.writeText(manifestJson)

            when (id) {
                "ext_ddj_flx4_pack" -> {
                    onInstallMappingProfile(buildFlx4Profile())
                    onInstallMappingProfile(buildDenonPrimeProfile())
                }
            }

            updateItem(id) {
                it.copy(
                    isDownloading = false,
                    isInstalled = true,
                    progress = 1f,
                    localPath = file.absolutePath
                )
            }
            notifyInstalledSet()
            onDone("Installed \"${target.name}\" v${target.version}")
        }
    }

    fun uninstallExtension(id: String, onDone: (String) -> Unit) {
        val target = _extensions.value.firstOrNull { it.id == id } ?: return
        File(extDir, "${id}.json").delete()
        updateItem(id) { it.copy(isInstalled = false, progress = 0f, localPath = "") }
        notifyInstalledSet()
        onDone("Removed \"${target.name}\"")
    }

    fun downloadCustomExtension(rawUrl: String, onResult: (Result<String>) -> Unit) {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) {
            onResult(Result.failure(IllegalArgumentException("Only secure https:// extension URLs are allowed.")))
            return
        }

        scope.launch(Dispatchers.IO) {
            val res = runCatching {
                val req = Request.Builder().url(trimmed).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code} while downloading extension")
                    }
                    val body = resp.body?.string()?.trim().orEmpty()
                    if (body.isEmpty()) error("Extension file was empty")

                    val parsedMapping = MappingJsonSerializer.fromJson(body, forceCustom = true).getOrNull()
                    if (parsedMapping != null) {
                        val dest = File(extDir, "${parsedMapping.id}.json")
                        dest.writeText(body)
                        onInstallMappingProfile(parsedMapping)
                        "Downloaded & installed MIDI mapping \"${parsedMapping.name}\""
                    } else {
                        val obj = JSONObject(body)
                        val id = obj.optString("id", "custom_ext_${System.currentTimeMillis()}")
                        val name = obj.optString("name", "Custom DJ Extension")
                        val version = obj.optString("version", "1.0")
                        val dest = File(extDir, "$id.json")
                        dest.writeText(body)
                        val customItem = ExtensionItem(
                            id = id,
                            name = name,
                            version = version,
                            description = obj.optString("description", "Custom downloaded extension from $trimmed"),
                            category = ExtensionCategory.MACROS,
                            sizeLabel = "${(body.length / 1024).coerceAtLeast(1)} KB",
                            downloadUrl = trimmed,
                            isInstalled = true,
                            progress = 1f,
                            localPath = dest.absolutePath
                        )
                        _extensions.update { list -> list.filterNot { it.id == id } + customItem }
                        notifyInstalledSet()
                        "Downloaded & installed \"$name\""
                    }
                }
            }
            onResult(res)
        }
    }

    private fun updateItem(id: String, transform: (ExtensionItem) -> ExtensionItem) {
        _extensions.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun notifyInstalledSet() {
        val ids = _extensions.value.filter { it.isInstalled }.map { it.id }.toSet()
        onInstalledIdsChanged(ids)
    }

    private fun buildFlx4Profile() = ControllerMappingProfile(
        id = "ext_pioneer_ddj_flx4",
        name = "Pioneer DDJ-FLX4 (Extension)",
        devicePattern = "DDJ-FLX4",
        description = "Smart CFX, Stems 2.0 pads, and dual-deck transport for DDJ-FLX4",
        isBuiltIn = false,
        entries = listOf(
            MidiMappingEntry("flx4_play_a", MidiMessageType.NOTE_ON, 0, 11, VdjAction.PLAY_PAUSE, DeckTarget.DECK_A),
            MidiMappingEntry("flx4_cue_a", MidiMessageType.NOTE_ON, 0, 12, VdjAction.CUE, DeckTarget.DECK_A),
            MidiMappingEntry("flx4_sync_a", MidiMessageType.NOTE_ON, 0, 88, VdjAction.SYNC, DeckTarget.DECK_A),
            MidiMappingEntry("flx4_play_b", MidiMessageType.NOTE_ON, 1, 11, VdjAction.PLAY_PAUSE, DeckTarget.DECK_B),
            MidiMappingEntry("flx4_cue_b", MidiMessageType.NOTE_ON, 1, 12, VdjAction.CUE, DeckTarget.DECK_B),
            MidiMappingEntry("flx4_sync_b", MidiMessageType.NOTE_ON, 1, 88, VdjAction.SYNC, DeckTarget.DECK_B),
            MidiMappingEntry("flx4_xfader", MidiMessageType.CONTROL_CHANGE, 6, 31, VdjAction.CROSSFADER, DeckTarget.MASTER)
        )
    )

    private fun buildDenonPrimeProfile() = ControllerMappingProfile(
        id = "ext_denon_prime_go",
        name = "Denon DJ Prime Go (Extension)",
        devicePattern = "PRIME GO",
        description = "Class-compliant USB/BLE mapping for Denon Prime Go",
        isBuiltIn = false,
        entries = listOf(
            MidiMappingEntry("denon_play_a", MidiMessageType.NOTE_ON, 0, 1, VdjAction.PLAY_PAUSE, DeckTarget.DECK_A),
            MidiMappingEntry("denon_play_b", MidiMessageType.NOTE_ON, 1, 1, VdjAction.PLAY_PAUSE, DeckTarget.DECK_B),
            MidiMappingEntry("denon_xfader", MidiMessageType.CONTROL_CHANGE, 4, 8, VdjAction.CROSSFADER, DeckTarget.MASTER)
        )
    )
}
