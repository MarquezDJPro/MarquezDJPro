package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DeckId
import com.example.model.LibrarySortMode
import com.example.model.LibraryTrack
import com.example.ui.components.HorizontalScrollWithArrows
import com.example.ui.components.LazyColumnScrollArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.TrackMetricsBadgeRow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.CamelotKeyHelper

@Composable
fun LibraryDrawer(
    tracks: List<LibraryTrack>,
    crates: List<String>,
    selectedCrate: String,
    searchQuery: String,
    sortMode: LibrarySortMode,
    activeDeckAKey: String,
    activeDeckBKey: String,
    isScanningMedia: Boolean = false,
    previewingTrackId: String? = null,
    onTogglePreviewTrack: (LibraryTrack) -> Unit = {},
    onLoadTestAudioToDeck: (DeckId) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectCrate: (String) -> Unit,
    onSelectSort: (LibrarySortMode) -> Unit,
    onLoadToDeck: (LibraryTrack, DeckId) -> Unit,
    onSyncFromVdj: () -> Unit,
    onAutoFindMedia: () -> Unit = {},
    onImportPlaylist: () -> Unit,
    onPickMp4VideoToLibrary: () -> Unit,
    onPickLocalAudioToLibrary: () -> Unit,
    onPickSystemMediaFile: () -> Unit = {},
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current

    var inspectedTrackId by remember { mutableStateOf<String?>(null) }
    val inspectedTrack = remember(tracks, inspectedTrackId, previewingTrackId) {
        val id = previewingTrackId ?: inspectedTrackId
        tracks.firstOrNull { it.id == id } ?: tracks.firstOrNull()
    }

    val headerActionsScroll = rememberScrollState()
    val cratesScroll = rememberScrollState()
    val trackListState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Aesthetic Header + Arrow-Navigable Quick Pickers + Exit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(0.85f)) {
                Text(
                    text = "AUTO SONG LIBRARY & CRATES",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = SpaceGroteskFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "AUTO-INDEXED • BPM, KEY & ENERGY READY BEFORE PLAY",
                    color = palette.deckA,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalScrollWithArrows(
                scrollState = headerActionsScroll,
                accentColor = palette.deckA,
                tagPrefix = "lib_toolbar",
                modifier = Modifier.weight(1.35f)
            ) {
                StudioHardwareButton(
                    label = "▶ TEST TRACK",
                    tone = StudioTone.WARN_AMBER,
                    minHeight = 40.dp,
                    tag = "lib_load_test_audio_btn",
                    onClick = { onLoadTestAudioToDeck(DeckId.A) }
                )
                StudioHardwareButton(
                    label = if (isScanningMedia) "SCAN…" else "AUTO-FIND",
                    tone = StudioTone.PLAY_GREEN,
                    active = isScanningMedia,
                    enabled = !isScanningMedia,
                    minHeight = 40.dp,
                    tag = "lib_autofind_btn",
                    onClick = onAutoFindMedia
                )
                StudioHardwareButton(
                    label = "+ ADD SONGS",
                    tone = StudioTone.PRIMARY_CYAN,
                    minHeight = 40.dp,
                    tag = "lib_pick_device_file_btn",
                    onClick = onPickSystemMediaFile
                )
                StudioHardwareButton(
                    label = "+ MP4",
                    tone = StudioTone.STEM_PURPLE,
                    minHeight = 40.dp,
                    tag = "lib_pick_mp4_btn",
                    onClick = onPickMp4VideoToLibrary
                )
                StudioHardwareButton(
                    label = "BROWSE",
                    tone = StudioTone.TITANIUM,
                    minHeight = 40.dp,
                    tag = "lib_pick_audio_btn",
                    onClick = onPickLocalAudioToLibrary
                )
                StudioHardwareButton(
                    label = "SYNC VDJ",
                    tone = StudioTone.TITANIUM,
                    minHeight = 40.dp,
                    tag = "lib_sync_vdj_btn",
                    onClick = onSyncFromVdj
                )
                StudioHardwareButton(
                    label = "CRATE",
                    tone = StudioTone.TITANIUM,
                    minHeight = 40.dp,
                    tag = "lib_import_playlist_btn",
                    onClick = onImportPlaylist
                )
                StudioHardwareButton(
                    label = "EXIT",
                    tone = StudioTone.DANGER_RED,
                    active = true,
                    minHeight = 40.dp,
                    tag = "lib_close_btn",
                    onClick = onClose
                )
            }
        }

        // Search + Sort compact row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search title, artist, BPM, Camelot key…", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier
                    .weight(1.35f)
                    .testTag("lib_search_input")
            )

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LibrarySortMode.entries.forEach { mode ->
                    val selected = sortMode == mode
                    StudioHardwareButton(
                        label = mode.label,
                        tone = if (selected) StudioTone.ACTION_MAGENTA else StudioTone.GHOST,
                        active = selected,
                        minHeight = 42.dp,
                        minWidth = 44.dp,
                        fontSizeSp = 9,
                        horizontalPadding = 4.dp,
                        tag = "lib_sort_${mode.name.lowercase()}",
                        onClick = { onSelectSort(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Crates filter row with Arrow Navigation
        HorizontalScrollWithArrows(
            scrollState = cratesScroll,
            accentColor = palette.fxPurple,
            tagPrefix = "lib_crates",
            modifier = Modifier.fillMaxWidth()
        ) {
            crates.forEach { crate ->
                val selected = crate == selectedCrate
                StudioHardwareButton(
                    label = crate,
                    tone = if (selected) StudioTone.PRIMARY_CYAN else StudioTone.GHOST,
                    active = selected,
                    minHeight = 32.dp,
                    minWidth = 60.dp,
                    fontSizeSp = 10,
                    horizontalPadding = 12.dp,
                    cornerRadius = 16.dp,
                    showLedStrip = false,
                    onClick = { onSelectCrate(crate) }
                )
            }
        }

        // Pre-Play Song Inspector Bar
        if (inspectedTrack != null) {
            val matchA = CamelotKeyHelper.evaluateMatch(activeDeckAKey, inspectedTrack.musicalKey).isCompatible
            val matchB = CamelotKeyHelper.evaluateMatch(activeDeckBKey, inspectedTrack.musicalKey).isCompatible
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.background)
                    .border(1.2.dp, palette.deckA.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("lib_preplay_inspector"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SONG INFO BEFORE PLAY",
                            color = palette.deckA,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        if (matchA || matchB) {
                            Text(
                                text = "✓ HARMONIC MATCH",
                                color = palette.playGreen,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                    Text(
                        text = "${inspectedTrack.title} • ${inspectedTrack.artist}",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TrackMetricsBadgeRow(
                        bpm = inspectedTrack.bpm,
                        musicalKey = inspectedTrack.musicalKey,
                        energy = inspectedTrack.energy,
                        durationSeconds = inspectedTrack.durationSeconds
                    )
                }

                StudioHardwareButton(
                    label = if (previewingTrackId == inspectedTrack.id) "■ STOP" else "▶ TEST",
                    tone = if (previewingTrackId == inspectedTrack.id) StudioTone.DANGER_RED else StudioTone.PLAY_GREEN,
                    active = previewingTrackId == inspectedTrack.id,
                    minHeight = 36.dp,
                    fontSizeSp = 9,
                    onClick = { onTogglePreviewTrack(inspectedTrack) }
                )
            }
        }

        if (tracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Your Auto Song Library is ready",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap AUTO-FIND to discover all audio & MP4 files automatically, or tap + ADD SONGS to add tracks directly without manual folders.",
                    color = palette.textSecondary,
                    fontSize = 11.sp
                )
            }
        } else {
            LazyColumnScrollArrows(
                listState = trackListState,
                accentColor = palette.deckA,
                tagPrefix = "lib_list",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 260.dp)
            ) {
                LazyColumn(
                    state = trackListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(tracks, key = { it.id }) { track ->
                        SwipeableTrackCard(
                            track = track,
                            activeDeckAKey = activeDeckAKey,
                            activeDeckBKey = activeDeckBKey,
                            isSelected = inspectedTrack?.id == track.id,
                            isPreviewing = previewingTrackId == track.id,
                            onSelect = { inspectedTrackId = track.id },
                            onTogglePreview = {
                                inspectedTrackId = track.id
                                onTogglePreviewTrack(track)
                            },
                            onLoadToDeck = onLoadToDeck
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeableTrackCard(
    track: LibraryTrack,
    activeDeckAKey: String,
    activeDeckBKey: String,
    isSelected: Boolean,
    isPreviewing: Boolean,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit,
    onLoadToDeck: (LibraryTrack, DeckId) -> Unit
) {
    val palette = LocalVdjPalette.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { 88.dp.toPx() }
    var dragOffsetPx by remember(track.id) { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swipe_track_offset"
    )

    val matchA = CamelotKeyHelper.evaluateMatch(activeDeckAKey, track.musicalKey).isCompatible
    val matchB = CamelotKeyHelper.evaluateMatch(activeDeckBKey, track.musicalKey).isCompatible
    val harmonicMatch = matchA || matchB

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    animatedOffset < -20f -> palette.deckA.copy(alpha = 0.28f)
                    animatedOffset > 20f -> palette.deckB.copy(alpha = 0.28f)
                    else -> palette.background
                }
            )
            .testTag("lib_track_card_${track.id}")
    ) {
        // Directional Reveal Backdrop Labels
        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "→ LOAD DECK B",
                color = palette.deckB,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily
            )
            Text(
                text = "LOAD DECK A ←",
                color = palette.deckA,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily
            )
        }

        // Foreground Draggable Track Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = animatedOffset }
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(palette.surfaceElevated, palette.surface)
                    )
                )
                .border(
                    width = if (isSelected || harmonicMatch) 1.3.dp else 1.dp,
                    color = when {
                        animatedOffset < -20f -> palette.deckA
                        animatedOffset > 20f -> palette.deckB
                        isSelected -> palette.deckA
                        harmonicMatch -> palette.playGreen.copy(alpha = 0.7f)
                        else -> palette.border
                    },
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onSelect)
                .pointerInput(track.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragOffsetPx <= -thresholdPx -> onLoadToDeck(track, DeckId.A)
                                dragOffsetPx >= thresholdPx -> onLoadToDeck(track, DeckId.B)
                            }
                            dragOffsetPx = 0f
                        },
                        onDragCancel = { dragOffsetPx = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(-thresholdPx * 1.4f, thresholdPx * 1.4f)
                        }
                    )
                }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Aesthetic Camelot / Media Badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (track.isVideo) palette.fxPurple.copy(alpha = 0.22f)
                        else if (harmonicMatch) palette.playGreen.copy(alpha = 0.2f)
                        else palette.background
                    )
                    .border(
                        1.dp,
                        if (track.isVideo) palette.fxPurple
                        else if (harmonicMatch) palette.playGreen
                        else palette.border,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (track.isVideo) "MP4" else track.musicalKey.take(3),
                    color = if (track.isVideo) palette.fxPurple else if (harmonicMatch) palette.playGreen else palette.textPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.title,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (harmonicMatch) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.playGreen.copy(alpha = 0.18f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "HARMONIC",
                                color = palette.playGreen,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }
                Text(
                    text = "${track.artist} • ${track.crateName}",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TrackMetricsBadgeRow(
                    bpm = track.bpm,
                    musicalKey = track.musicalKey,
                    energy = track.energy,
                    durationSeconds = track.durationSeconds
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StudioHardwareButton(
                    label = if (isPreviewing) "■" else "TEST",
                    tone = if (isPreviewing) StudioTone.DANGER_RED else StudioTone.PLAY_GREEN,
                    active = isPreviewing,
                    minWidth = 50.dp,
                    minHeight = 40.dp,
                    fontSizeSp = 10,
                    tag = "lib_preview_${track.id}",
                    onClick = onTogglePreview
                )

                StudioHardwareButton(
                    label = "A",
                    tone = StudioTone.PRIMARY_CYAN,
                    active = true,
                    minWidth = 46.dp,
                    minHeight = 40.dp,
                    fontSizeSp = 11,
                    tag = "lib_load_a_${track.id}",
                    onClick = { onLoadToDeck(track, DeckId.A) }
                )

                StudioHardwareButton(
                    label = "B",
                    tone = StudioTone.ACTION_MAGENTA,
                    active = true,
                    minWidth = 46.dp,
                    minHeight = 40.dp,
                    fontSizeSp = 11,
                    tag = "lib_load_b_${track.id}",
                    onClick = { onLoadToDeck(track, DeckId.B) }
                )
            }
        }
    }
}
