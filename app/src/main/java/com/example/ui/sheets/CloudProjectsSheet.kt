package com.example.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DeckState
import com.example.model.DjProject
import com.example.model.LibraryTrack
import com.example.model.MixerState
import com.example.model.SavedCrate
import com.example.ui.components.LazyColumnScrollArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.viewmodel.CloudUiState

@Composable
fun CloudProjectsSheet(
    isSignedIn: Boolean,
    userDisplayName: String,
    userEmail: String?,
    projectsState: CloudUiState<List<DjProject>>,
    cratesState: CloudUiState<List<SavedCrate>>,
    deckA: DeckState,
    deckB: DeckState,
    mixer: MixerState,
    setTimerSeconds: Long,
    libraryTracks: List<LibraryTrack>,
    selectedCrate: String,
    onSaveProject: (DjProject) -> Unit,
    onLoadProject: (DjProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onSaveCurrentCrate: (String, List<String>) -> Unit,
    onDeleteCrate: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVdjPalette.current
    val listState = rememberLazyListState()
    var projectName by remember {
        mutableStateOf(
            listOf(deckA.title, deckB.title).filter { it.isNotBlank() }.joinToString(" x ").ifBlank { "My DJ Mix" }
        )
    }
    var projectNotes by remember { mutableStateOf("") }
    var crateTitleInput by remember { mutableStateOf(if (selectedCrate == "All Crates") "Club Favorites" else selectedCrate) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header with Google account status & Sign In / Sign Out
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "GOOGLE CLOUD VAULT",
                    color = palette.deckA,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = SpaceGroteskFontFamily
                )
                Text(
                    text = if (isSignedIn) {
                        "$userDisplayName${if (!userEmail.isNullOrBlank()) " ($userEmail)" else ""}"
                    } else {
                        "Offline Booth Mode — Local saves only"
                    },
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isSignedIn) {
                    StudioHardwareButton(
                        label = "SIGN OUT",
                        tone = StudioTone.DANGER_RED,
                        minHeight = 40.dp,
                        tag = "cloud_sign_out_btn",
                        onClick = onSignOut
                    )
                }
                StudioHardwareButton(
                    label = "CLOSE ✕",
                    tone = StudioTone.TITANIUM,
                    minHeight = 40.dp,
                    tag = "close_cloud_sheet_btn",
                    onClick = onClose
                )
            }
        }

        if (!isSignedIn) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.deckA.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Offline Booth Active",
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "All mixing, stems, scratch, recording, and local files work 100% offline. Sign in with Google anytime to back up your DJ mixes, hot cues, and crates to Cloud Vault.",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
                StudioHardwareButton(
                    label = "SIGN IN WITH GOOGLE",
                    tone = StudioTone.PRIMARY_CYAN,
                    active = true,
                    minHeight = 48.dp,
                    tag = "cloud_sign_in_prompt_btn",
                    onClick = onRequestSignIn
                )
            }
            return@Column
        }

        // Save Current Booth Mix Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.deckA.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Save Current DJ Booth Session to Google Cloud",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it.take(80) },
                    label = { Text("Project / Mix Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                StudioHardwareButton(
                    label = "SAVE MIX",
                    tone = StudioTone.PLAY_GREEN,
                    active = true,
                    minHeight = 50.dp,
                    tag = "save_cloud_project_btn",
                    onClick = {
                        onSaveProject(
                            DjProject(
                                name = projectName.trim().ifBlank { "My DJ Mix" },
                                deckATitle = deckA.title,
                                deckAArtist = deckA.artist,
                                deckABpm = deckA.bpm,
                                deckAKey = deckA.musicalKey,
                                deckAVolume = deckA.volume.toDouble(),
                                deckAPitch = deckA.pitchPercent.toDouble(),
                                deckAElapsed = deckA.elapsedSeconds,
                                deckBTitle = deckB.title,
                                deckBArtist = deckB.artist,
                                deckBBpm = deckB.bpm,
                                deckBKey = deckB.musicalKey,
                                deckBVolume = deckB.volume.toDouble(),
                                deckBPitch = deckB.pitchPercent.toDouble(),
                                deckBElapsed = deckB.elapsedSeconds,
                                crossfader = mixer.crossfader.toDouble(),
                                masterVolume = mixer.masterVolume.toDouble(),
                                selectedFx = mixer.selectedEffect.name,
                                setTimerSeconds = setTimerSeconds,
                                notes = projectNotes.trim().ifBlank { null }
                            )
                        )
                    }
                )
            }
            OutlinedTextField(
                value = projectNotes,
                onValueChange = { projectNotes = it.take(500) },
                label = { Text("Transition Notes (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Sync Crate Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = crateTitleInput,
                onValueChange = { crateTitleInput = it.take(80) },
                label = { Text("Sync Library Crate (${libraryTracks.size} tracks)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            StudioHardwareButton(
                label = "SYNC CRATE",
                tone = StudioTone.ACTION_MAGENTA,
                active = true,
                minHeight = 46.dp,
                tag = "save_cloud_crate_btn",
                onClick = {
                    val titles = libraryTracks.map { "${it.artist} - ${it.title}".trim(' ', '-') }
                    onSaveCurrentCrate(crateTitleInput.trim().ifBlank { "My DJ Crate" }, titles)
                }
            )
        }

        // Saved Cloud Projects & Crates List with Up/Down Scroll Arrows
        LazyColumnScrollArrows(
            listState = listState,
            accentColor = palette.deckA,
            tagPrefix = "cloud_list",
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "Saved Mix Projects",
                        color = palette.deckA,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                when (projectsState) {
                    is CloudUiState.Loading -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is CloudUiState.Error -> {
                        item {
                            Text(
                                text = projectsState.message,
                                color = palette.cueRed,
                                fontSize = 12.sp
                            )
                        }
                    }
                    is CloudUiState.Success -> {
                        if (projectsState.data.isEmpty()) {
                            item {
                                Text(
                                    text = "No saved DJ mix projects yet. Tap Save Mix above.",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            items(projectsState.data, key = { it.id }) { proj ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.background)
                                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(
                                            text = "A: ${proj.deckATitle.ifBlank { "-" }} (${proj.deckABpm.toInt()} BPM) | B: ${proj.deckBTitle.ifBlank { "-" }} (${proj.deckBBpm.toInt()} BPM)",
                                            color = palette.textSecondary,
                                            fontSize = 11.sp
                                        )
                                        if (!proj.notes.isNullOrBlank()) {
                                            Text(proj.notes, color = palette.warningAmber, fontSize = 11.sp)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StudioHardwareButton(
                                            label = "LOAD",
                                            tone = StudioTone.PRIMARY_CYAN,
                                            active = true,
                                            minHeight = 36.dp,
                                            onClick = { onLoadProject(proj) }
                                        )
                                        StudioHardwareButton(
                                            label = "DELETE",
                                            tone = StudioTone.DANGER_RED,
                                            minHeight = 36.dp,
                                            onClick = { onDeleteProject(proj.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Synced Crates",
                        color = palette.deckB,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                when (cratesState) {
                    is CloudUiState.Loading -> {}
                    is CloudUiState.Error -> {
                        item { Text(cratesState.message, color = palette.cueRed, fontSize = 12.sp) }
                    }
                    is CloudUiState.Success -> {
                        items(cratesState.data, key = { it.id }) { crate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.background)
                                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(crate.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("${crate.trackCount} tracks synced", color = palette.textSecondary, fontSize = 11.sp)
                                }
                                StudioHardwareButton(
                                    label = "REMOVE",
                                    tone = StudioTone.DANGER_RED,
                                    minHeight = 36.dp,
                                    onClick = { onDeleteCrate(crate.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
