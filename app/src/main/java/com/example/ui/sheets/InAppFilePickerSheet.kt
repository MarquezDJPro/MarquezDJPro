package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.library.DiscoveredMediaFile
import com.example.library.FilePickerMode
import com.example.library.PickerFileType
import com.example.model.DeckId
import com.example.ui.components.HorizontalScrollWithArrows
import com.example.ui.components.LazyColumnScrollArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.TrackMetricsBadgeRow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.CamelotKeyHelper
import java.util.Locale

private enum class PickerSidebarNode(val id: String, val label: String) {
    ALL("ALL", "★ Auto Library"),
    AUDIO("AUDIO", "♪ All Audio"),
    VIDEO("VIDEO", "▶ MP4 Videos"),
    CRATES("CRATES", "▤ Crates / M3U"),
    JSON("JSON", "⚙ MIDI JSON")
}

private enum class PickerTypeFilter(val label: String) {
    ALL("ALL"),
    AUDIO("AUDIO"),
    VIDEO("MP4"),
    CRATE("CRATES"),
    JSON("JSON")
}

@Composable
fun InAppFilePickerSheet(
    mode: FilePickerMode,
    targetDeck: DeckId?,
    targetSamplerSlot: Int? = null,
    files: List<DiscoveredMediaFile>,
    folders: List<String>,
    isScanning: Boolean,
    scanSummary: String,
    linkedFolderCount: Int,
    activeDeckAKey: String = "--",
    activeDeckBKey: String = "--",
    previewingAudioId: String? = null,
    isTestingBuiltInAudio: Boolean = false,
    onToggleBuiltInTestAudio: () -> Unit = {},
    onTogglePreviewFile: (DiscoveredMediaFile) -> Unit = {},
    onAutoScan: () -> Unit,
    onMountFolder: () -> Unit = {},
    onPickSystemMediaFile: () -> Unit = {},
    onPickFileForDeck: (DiscoveredMediaFile, DeckId?) -> Unit,
    onAddFileToVault: (DiscoveredMediaFile) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedSidebarId by remember { mutableStateOf(PickerSidebarNode.ALL.id) }
    var inspectedFileId by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember(mode) {
        mutableStateOf(
            when (mode) {
                FilePickerMode.MEDIA_FOR_DECK -> PickerTypeFilter.ALL
                FilePickerMode.VIDEO_FOR_DECK -> PickerTypeFilter.VIDEO
                FilePickerMode.PLAYLIST_CRATE -> PickerTypeFilter.CRATE
                FilePickerMode.MIDI_JSON -> PickerTypeFilter.JSON
                FilePickerMode.SAMPLER_AUDIO_FOR_SLOT -> PickerTypeFilter.AUDIO
            }
        )
    }

    LaunchedEffect(mode) {
        selectedSidebarId = when (mode) {
            FilePickerMode.MEDIA_FOR_DECK -> PickerSidebarNode.ALL.id
            FilePickerMode.VIDEO_FOR_DECK -> PickerSidebarNode.VIDEO.id
            FilePickerMode.PLAYLIST_CRATE -> PickerSidebarNode.CRATES.id
            FilePickerMode.MIDI_JSON -> PickerSidebarNode.JSON.id
            FilePickerMode.SAMPLER_AUDIO_FOR_SLOT -> PickerSidebarNode.AUDIO.id
        }
    }

    val displayedFiles = remember(files, searchQuery, selectedSidebarId, activeFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        files.filter { file ->
            val matchesFilter = when (activeFilter) {
                PickerTypeFilter.ALL -> true
                PickerTypeFilter.AUDIO -> file.type == PickerFileType.AUDIO
                PickerTypeFilter.VIDEO -> file.type == PickerFileType.VIDEO
                PickerTypeFilter.CRATE -> file.type == PickerFileType.PLAYLIST_CRATE
                PickerTypeFilter.JSON -> file.type == PickerFileType.MIDI_JSON
            }
            val matchesSidebar = when (selectedSidebarId) {
                PickerSidebarNode.ALL.id -> true
                PickerSidebarNode.AUDIO.id -> file.type == PickerFileType.AUDIO
                PickerSidebarNode.VIDEO.id -> file.type == PickerFileType.VIDEO
                PickerSidebarNode.CRATES.id -> file.type == PickerFileType.PLAYLIST_CRATE
                PickerSidebarNode.JSON.id -> file.type == PickerFileType.MIDI_JSON
                else -> file.folderName.equals(selectedSidebarId, ignoreCase = true)
            }
            val matchesQuery = q.isEmpty() ||
                file.name.lowercase(Locale.US).contains(q) ||
                file.title.lowercase(Locale.US).contains(q) ||
                file.artist.lowercase(Locale.US).contains(q) ||
                file.folderName.lowercase(Locale.US).contains(q) ||
                file.musicalKey.lowercase(Locale.US).contains(q)
            matchesFilter && matchesSidebar && matchesQuery
        }
    }

    val inspectedFile = remember(displayedFiles, inspectedFileId, previewingAudioId) {
        val id = previewingAudioId ?: inspectedFileId
        displayedFiles.firstOrNull { it.id == id }
            ?: displayedFiles.firstOrNull { it.type == PickerFileType.AUDIO || it.type == PickerFileType.VIDEO }
    }

    val headerToolbarScroll = rememberScrollState()
    val filterScroll = rememberScrollState()
    val sidebarListState = rememberLazyListState()
    val filesListState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .padding(10.dp)
            .testTag("in_app_file_picker"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Header Row: Title + Target Deck + Arrow-Navigable Actions (Zero Manual Folder Flow)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(0.88f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = mode.title,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = SpaceGroteskFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (targetDeck != null) {
                        val deckColor = if (targetDeck == DeckId.A) palette.deckA else palette.deckB
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(deckColor.copy(alpha = 0.22f))
                                .border(1.dp, deckColor, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "DECK ${targetDeck.label}",
                                color = deckColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    } else if (mode == FilePickerMode.SAMPLER_AUDIO_FOR_SLOT && targetSamplerSlot != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.fxPurple.copy(alpha = 0.22f))
                                .border(1.dp, palette.fxPurple, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "SLOT $targetSamplerSlot",
                                color = palette.fxPurple,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }
                Text(
                    text = if (isScanning) "Auto-discovering songs & extracting BPM / Key / Energy…"
                    else "$scanSummary • Tap any song to preview BPM/Key/Energy",
                    color = palette.deckA,
                    fontSize = 9.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalScrollWithArrows(
                scrollState = headerToolbarScroll,
                accentColor = palette.deckA,
                tagPrefix = "picker_toolbar",
                modifier = Modifier.weight(1.32f)
            ) {
                StudioHardwareButton(
                    label = if (isScanning) "SCANNING…" else "AUTO-FIND",
                    tone = StudioTone.PLAY_GREEN,
                    active = isScanning,
                    enabled = !isScanning,
                    minHeight = 40.dp,
                    tag = "picker_autofind_btn",
                    accessibilityLabel = "Automatically find all songs, MP4 videos, and DJ crates",
                    onClick = onAutoScan
                )

                StudioHardwareButton(
                    label = if (isTestingBuiltInAudio) "■ STOP TEST" else "▶ TEST AUDIO",
                    tone = if (isTestingBuiltInAudio) StudioTone.DANGER_RED else StudioTone.WARN_AMBER,
                    active = isTestingBuiltInAudio,
                    minHeight = 40.dp,
                    tag = "picker_test_audio_btn",
                    accessibilityLabel = "Test built-in sound engine before loading audio",
                    onClick = onToggleBuiltInTestAudio
                )

                StudioHardwareButton(
                    label = if (mode == FilePickerMode.SAMPLER_AUDIO_FOR_SLOT) "+ PICK SFX" else "+ ADD SONGS",
                    tone = StudioTone.PRIMARY_CYAN,
                    minHeight = 40.dp,
                    tag = "picker_device_file_btn",
                    accessibilityLabel = "Select one or more songs directly into your Auto Library",
                    onClick = onPickSystemMediaFile
                )

                StudioHardwareButton(
                    label = "EXIT",
                    tone = StudioTone.DANGER_RED,
                    active = true,
                    minHeight = 40.dp,
                    tag = "picker_close_btn",
                    accessibilityLabel = "Exit in-app file browser",
                    onClick = onClose
                )
            }
        }

        // Search + Quick Type Filter Chips with Horizontal Arrow Nav
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search song, artist, BPM, Camelot key (8A)…", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier
                    .weight(1.15f)
                    .testTag("picker_search_input")
            )

            HorizontalScrollWithArrows(
                scrollState = filterScroll,
                accentColor = palette.deckB,
                tagPrefix = "picker_filter_bar",
                modifier = Modifier.weight(1.05f)
            ) {
                PickerTypeFilter.entries.forEach { filter ->
                    val selected = activeFilter == filter
                    StudioHardwareButton(
                        label = filter.label,
                        tone = if (selected) StudioTone.ACTION_MAGENTA else StudioTone.GHOST,
                        active = selected,
                        minHeight = 38.dp,
                        minWidth = 46.dp,
                        fontSizeSp = 9,
                        horizontalPadding = 8.dp,
                        tag = "picker_filter_${filter.name.lowercase(Locale.US)}",
                        onClick = {
                            activeFilter = filter
                            selectedSidebarId = when (filter) {
                                PickerTypeFilter.ALL -> PickerSidebarNode.ALL.id
                                PickerTypeFilter.AUDIO -> PickerSidebarNode.AUDIO.id
                                PickerTypeFilter.VIDEO -> PickerSidebarNode.VIDEO.id
                                PickerTypeFilter.CRATE -> PickerSidebarNode.CRATES.id
                                PickerTypeFilter.JSON -> PickerSidebarNode.JSON.id
                            }
                        }
                    )
                }
            }
        }

        // Two-Pane Auto Library & File Explorer + Pre-Play Inspector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Left Sidebar: Auto Sources + Discovered Groups with Arrow Nav
            LazyColumnScrollArrows(
                listState = sidebarListState,
                accentColor = palette.deckA,
                tagPrefix = "picker_sidebar",
                modifier = Modifier
                    .weight(0.34f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(5.dp)
            ) {
                LazyColumn(
                    state = sidebarListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Text(
                            text = "AUTO SONG LIBRARY",
                            color = palette.textSecondary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFontFamily,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    items(PickerSidebarNode.entries, key = { it.id }) { node ->
                        val count = when (node) {
                            PickerSidebarNode.ALL -> files.size
                            PickerSidebarNode.AUDIO -> files.count { it.type == PickerFileType.AUDIO }
                            PickerSidebarNode.VIDEO -> files.count { it.type == PickerFileType.VIDEO }
                            PickerSidebarNode.CRATES -> files.count { it.type == PickerFileType.PLAYLIST_CRATE }
                            PickerSidebarNode.JSON -> files.count { it.type == PickerFileType.MIDI_JSON }
                        }
                        SidebarFolderRow(
                            label = node.label,
                            count = count,
                            selected = selectedSidebarId == node.id,
                            onClick = {
                                selectedSidebarId = node.id
                                activeFilter = when (node) {
                                    PickerSidebarNode.ALL -> PickerTypeFilter.ALL
                                    PickerSidebarNode.AUDIO -> PickerTypeFilter.AUDIO
                                    PickerSidebarNode.VIDEO -> PickerTypeFilter.VIDEO
                                    PickerSidebarNode.CRATES -> PickerTypeFilter.CRATE
                                    PickerSidebarNode.JSON -> PickerTypeFilter.JSON
                                }
                            }
                        )
                    }

                    if (folders.isNotEmpty()) {
                        item {
                            Text(
                                text = "COLLECTIONS (${folders.size})",
                                color = palette.textSecondary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                            )
                        }

                        items(folders, key = { "folder_$it" }) { folderName ->
                            val count = files.count { it.folderName.equals(folderName, ignoreCase = true) }
                            SidebarFolderRow(
                                label = "♪ $folderName",
                                count = count,
                                selected = selectedSidebarId.equals(folderName, ignoreCase = true),
                                onClick = {
                                    selectedSidebarId = folderName
                                    activeFilter = PickerTypeFilter.ALL
                                }
                            )
                        }
                    }
                }
            }

            // Right Pane: Pre-Play Track Inspector + File Browser Results with Up/Down Arrows
            Column(
                modifier = Modifier
                    .weight(0.66f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (inspectedFile != null) {
                    PrePlayTrackInspectorCard(
                        file = inspectedFile,
                        activeDeckAKey = activeDeckAKey,
                        activeDeckBKey = activeDeckBKey,
                        targetDeck = targetDeck,
                        isPreviewing = previewingAudioId == inspectedFile.id,
                        onTogglePreview = { onTogglePreviewFile(inspectedFile) },
                        onLoadToDeck = { d -> onPickFileForDeck(inspectedFile, d) }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.background)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(5.dp)
                ) {
                    if (displayedFiles.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isScanning) "Auto-scanning your device songs…" else "No matching songs in this filter",
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap AUTO-FIND to refresh your automatic song library, or tap + ADD SONGS to select multiple songs straight into the booth.",
                                color = palette.textSecondary,
                                fontSize = 10.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StudioHardwareButton(
                                    label = "AUTO-FIND NOW",
                                    tone = StudioTone.PLAY_GREEN,
                                    onClick = onAutoScan
                                )
                                StudioHardwareButton(
                                    label = "+ ADD SONGS",
                                    tone = StudioTone.PRIMARY_CYAN,
                                    onClick = onPickSystemMediaFile
                                )
                            }
                        }
                    } else {
                        LazyColumnScrollArrows(
                            listState = filesListState,
                            accentColor = palette.deckB,
                            tagPrefix = "picker_list",
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                state = filesListState,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                items(displayedFiles, key = { it.id }) { file ->
                                    DiscoveredFileRow(
                                        file = file,
                                        mode = mode,
                                        targetDeck = targetDeck,
                                        targetSamplerSlot = targetSamplerSlot,
                                        isSelected = inspectedFile?.id == file.id,
                                        isPreviewing = previewingAudioId == file.id,
                                        onInspect = { inspectedFileId = file.id },
                                        onTogglePreview = {
                                            inspectedFileId = file.id
                                            onTogglePreviewFile(file)
                                        },
                                        onPickForDeck = { d -> onPickFileForDeck(file, d) },
                                        onAddToVault = { onAddFileToVault(file) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrePlayTrackInspectorCard(
    file: DiscoveredMediaFile,
    activeDeckAKey: String,
    activeDeckBKey: String,
    targetDeck: DeckId?,
    isPreviewing: Boolean,
    onTogglePreview: () -> Unit,
    onLoadToDeck: (DeckId?) -> Unit
) {
    val palette = LocalVdjPalette.current
    val matchA = CamelotKeyHelper.evaluateMatch(activeDeckAKey, file.musicalKey)
    val matchB = CamelotKeyHelper.evaluateMatch(activeDeckBKey, file.musicalKey)
    val energyLabel = when {
        file.energy >= 8 -> "Peak Club Vibe"
        file.energy >= 6 -> "Dancefloor Groove"
        file.energy >= 4 -> "Mid-Tempo Flow"
        else -> "Warm-Up / Chill"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(palette.surfaceElevated, palette.background)
                )
            )
            .border(1.2.dp, palette.deckA.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag("picker_preplay_inspector"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PRE-PLAY INFO",
                    color = palette.deckA,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Text(
                    text = energyLabel,
                    color = palette.warningAmber,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
                if (matchA.isCompatible || matchB.isCompatible) {
                    val decks = buildList {
                        if (matchA.isCompatible) add("A")
                        if (matchB.isCompatible) add("B")
                    }.joinToString("/")
                    Text(
                        text = "✓ HARMONIC W/ DECK $decks",
                        color = palette.playGreen,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
            Text(
                text = "${file.title} — ${file.artist}",
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TrackMetricsBadgeRow(
                bpm = file.bpm,
                musicalKey = file.musicalKey,
                energy = file.energy,
                durationSeconds = file.durationSeconds,
                isPreAnalyzed = file.isPreAnalyzed
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioHardwareButton(
                label = if (isPreviewing) "■ STOP" else "▶ CUE TEST",
                tone = if (isPreviewing) StudioTone.DANGER_RED else StudioTone.PLAY_GREEN,
                active = isPreviewing,
                minHeight = 36.dp,
                fontSizeSp = 9,
                onClick = onTogglePreview
            )
            if (targetDeck != null) {
                StudioHardwareButton(
                    label = "LOAD ${targetDeck.label}",
                    tone = if (targetDeck == DeckId.A) StudioTone.PRIMARY_CYAN else StudioTone.ACTION_MAGENTA,
                    active = true,
                    minHeight = 36.dp,
                    fontSizeSp = 9,
                    onClick = { onLoadToDeck(targetDeck) }
                )
            }
        }
    }
}

@Composable
private fun SidebarFolderRow(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalVdjPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) palette.deckA.copy(alpha = 0.22f) else palette.surface)
            .border(
                width = 1.dp,
                color = if (selected) palette.deckA else palette.border.copy(alpha = 0.55f),
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) palette.deckA else palette.textPrimary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = count.toString(),
            color = if (selected) palette.deckA else palette.textSecondary,
            fontSize = 9.sp,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DiscoveredFileRow(
    file: DiscoveredMediaFile,
    mode: FilePickerMode,
    targetDeck: DeckId?,
    targetSamplerSlot: Int?,
    isSelected: Boolean,
    isPreviewing: Boolean,
    onInspect: () -> Unit,
    onTogglePreview: () -> Unit,
    onPickForDeck: (DeckId?) -> Unit,
    onAddToVault: () -> Unit
) {
    val palette = LocalVdjPalette.current
    val badgeColor = when (file.type) {
        PickerFileType.AUDIO -> palette.deckA
        PickerFileType.VIDEO -> palette.fxPurple
        PickerFileType.PLAYLIST_CRATE -> palette.warningAmber
        PickerFileType.MIDI_JSON -> palette.playGreen
        PickerFileType.FOLDER -> palette.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) palette.deckA.copy(alpha = 0.12f) else palette.surfaceElevated)
            .border(
                width = if (isSelected) 1.3.dp else 1.dp,
                color = if (isSelected) palette.deckA else palette.border,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onInspect)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("picker_file_row_${file.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 44.dp, minHeight = 32.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor.copy(alpha = 0.18f))
                .border(1.dp, badgeColor.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = file.type.shortBadge,
                color = badgeColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = file.title,
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${file.artist} • ${file.folderName} • ${formatFileSize(file.sizeBytes)}",
                color = palette.textSecondary,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (file.type == PickerFileType.AUDIO || file.type == PickerFileType.VIDEO) {
                TrackMetricsBadgeRow(
                    bpm = file.bpm,
                    musicalKey = file.musicalKey,
                    energy = file.energy,
                    durationSeconds = file.durationSeconds,
                    isPreAnalyzed = file.isPreAnalyzed
                )
            }
        }

        when (file.type) {
            PickerFileType.AUDIO, PickerFileType.VIDEO -> {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    StudioHardwareButton(
                        label = if (isPreviewing) "■ STOP" else "▶ TEST",
                        tone = if (isPreviewing) StudioTone.DANGER_RED else StudioTone.PLAY_GREEN,
                        active = isPreviewing,
                        minWidth = 52.dp,
                        minHeight = 36.dp,
                        fontSizeSp = 9,
                        horizontalPadding = 7.dp,
                        tag = "picker_preview_${file.id}",
                        accessibilityLabel = "Test play ${file.title} before placing",
                        onClick = onTogglePreview
                    )
                    if (mode == FilePickerMode.SAMPLER_AUDIO_FOR_SLOT && targetSamplerSlot != null) {
                        StudioHardwareButton(
                            label = "SLOT $targetSamplerSlot",
                            tone = StudioTone.STEM_PURPLE,
                            active = true,
                            minWidth = 72.dp,
                            minHeight = 36.dp,
                            fontSizeSp = 9,
                            tag = "picker_assign_slot_${file.id}",
                            onClick = { onPickForDeck(null) }
                        )
                    } else if (targetDeck != null) {
                        StudioHardwareButton(
                            label = "LOAD ${targetDeck.label}",
                            tone = if (targetDeck == DeckId.A) StudioTone.PRIMARY_CYAN else StudioTone.ACTION_MAGENTA,
                            active = true,
                            minWidth = 54.dp,
                            minHeight = 36.dp,
                            fontSizeSp = 9,
                            horizontalPadding = 8.dp,
                            tag = "picker_load_target_${file.id}",
                            onClick = { onPickForDeck(targetDeck) }
                        )
                        StudioHardwareButton(
                            label = "+",
                            tone = StudioTone.TITANIUM,
                            minWidth = 42.dp,
                            minHeight = 36.dp,
                            fontSizeSp = 11,
                            horizontalPadding = 6.dp,
                            onClick = onAddToVault
                        )
                    } else {
                        StudioHardwareButton(
                            label = "A",
                            tone = StudioTone.PRIMARY_CYAN,
                            active = true,
                            minWidth = 44.dp,
                            minHeight = 36.dp,
                            fontSizeSp = 10,
                            horizontalPadding = 8.dp,
                            onClick = { onPickForDeck(DeckId.A) }
                        )
                        StudioHardwareButton(
                            label = "B",
                            tone = StudioTone.ACTION_MAGENTA,
                            active = true,
                            minWidth = 44.dp,
                            minHeight = 36.dp,
                            fontSizeSp = 10,
                            horizontalPadding = 8.dp,
                            onClick = { onPickForDeck(DeckId.B) }
                        )
                        StudioHardwareButton(
                            label = "+",
                            tone = StudioTone.TITANIUM,
                            minWidth = 42.dp,
                            minHeight = 36.dp,
                            fontSizeSp = 11,
                            horizontalPadding = 6.dp,
                            onClick = onAddToVault
                        )
                    }
                }
            }

            PickerFileType.PLAYLIST_CRATE -> {
                StudioHardwareButton(
                    label = "IMPORT",
                    tone = StudioTone.WARN_AMBER,
                    active = true,
                    minHeight = 36.dp,
                    fontSizeSp = 9,
                    onClick = { onPickForDeck(null) }
                )
            }

            PickerFileType.MIDI_JSON -> {
                StudioHardwareButton(
                    label = "LOAD JSON",
                    tone = StudioTone.PLAY_GREEN,
                    active = true,
                    minHeight = 36.dp,
                    fontSizeSp = 9,
                    onClick = { onPickForDeck(null) }
                )
            }

            PickerFileType.FOLDER -> Unit
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "--"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
