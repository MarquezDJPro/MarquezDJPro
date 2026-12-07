package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.RecordingInfo
import com.example.model.RecordingState
import com.example.model.RecordingTarget
import com.example.model.SessionLogEntry
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.VerticalScrollWithArrows
import com.example.ui.components.formatTimerClock
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordingSessionSheet(
    recordingTarget: RecordingTarget,
    recordingState: RecordingState,
    recordings: List<RecordingInfo>,
    sessionLogs: List<SessionLogEntry>,
    setTimerSeconds: Long,
    isSetTimerRunning: Boolean,
    onSelectTarget: (RecordingTarget) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onExportRecording: (RecordingInfo) -> Unit,
    onToggleSetTimer: () -> Unit,
    onResetSetTimer: () -> Unit,
    onClearSessionLogs: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current
    val scrollState = rememberScrollState()
    val isRecording = recordingState is RecordingState.RecordingPhone ||
        recordingState is RecordingState.RecordingComputer

    VerticalScrollWithArrows(
        scrollState = scrollState,
        accentColor = palette.cueRed,
        tagPrefix = "rec_scroll",
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recording & Session Log",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                StudioHardwareButton(
                    label = "CLOSE ✕",
                    tone = StudioTone.DANGER_RED,
                    minHeight = 44.dp,
                    tag = "rec_close_btn",
                    onClick = onClose
                )
            }

            // Target Selector
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecordingTarget.entries.forEach { target ->
                    val selected = recordingTarget == target
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .sizeIn(minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) palette.deckA.copy(alpha = 0.2f) else palette.surfaceElevated)
                            .border(1.dp, if (selected) palette.deckA else palette.border, RoundedCornerShape(8.dp))
                            .clickable(enabled = !isRecording) { onSelectTarget(target) }
                            .testTag("rec_target_${target.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = target.label,
                            color = if (selected) palette.deckA else palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (recordingState is RecordingState.Error) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cueRed.copy(alpha = 0.16f))
                        .border(1.dp, palette.cueRed, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(recordingState.message, color = palette.cueRed, fontSize = 12.sp)
                }
            }

            if (recordingState is RecordingState.RecordingPhone) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Recording Phone WAV: ${recordingState.fileName} (${formatTimerClock(recordingState.elapsedSeconds)})",
                        color = palette.cueRed,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp
                    )
                    LinearProgressIndicator(
                        progress = { recordingState.peakLevel },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp),
                        color = palette.playGreen,
                        trackColor = palette.border
                    )
                }
            } else if (recordingState is RecordingState.RecordingComputer) {
                Text(
                    text = "Recording on VirtualDJ Host (${formatTimerClock(recordingState.elapsedSeconds)})",
                    color = palette.cueRed,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp
                )
            }

            StudioHardwareButton(
                label = if (isRecording) "STOP RECORDING" else "START RECORDING (${recordingTarget.label})",
                tone = if (isRecording) StudioTone.DANGER_RED else StudioTone.PLAY_GREEN,
                active = true,
                minHeight = 48.dp,
                tag = "rec_start_stop_btn",
                onClick = if (isRecording) onStopRecording else onStartRecording,
                modifier = Modifier.fillMaxWidth()
            )

            // Set Timer Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Set Timer", color = palette.textSecondary, fontSize = 11.sp)
                    Text(
                        text = formatTimerClock(setTimerSeconds),
                        color = palette.textPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioHardwareButton(
                        label = if (isSetTimerRunning) "PAUSE" else "START",
                        tone = if (isSetTimerRunning) StudioTone.WARN_AMBER else StudioTone.PLAY_GREEN,
                        active = true,
                        minHeight = 44.dp,
                        onClick = onToggleSetTimer
                    )
                    StudioHardwareButton(
                        label = "RESET",
                        tone = StudioTone.TITANIUM,
                        minHeight = 44.dp,
                        onClick = onResetSetTimer
                    )
                }
            }

            // Saved Recordings
            if (recordings.isNotEmpty()) {
                Text("Saved Recordings", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                recordings.take(5).forEach { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.fileName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                "${rec.target.label} • ${formatTimerClock(rec.durationSeconds)}",
                                color = palette.textSecondary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp
                            )
                        }
                        if (rec.target == RecordingTarget.PHONE) {
                            StudioHardwareButton(
                                label = "SAVE WAV",
                                tone = StudioTone.PRIMARY_CYAN,
                                minHeight = 40.dp,
                                onClick = { onExportRecording(rec) }
                            )
                        }
                    }
                }
            }

            // Session Log
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Session Track Log", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (sessionLogs.isNotEmpty()) {
                    StudioHardwareButton(
                        label = "CLEAR LOG",
                        tone = StudioTone.DANGER_RED,
                        minHeight = 38.dp,
                        onClick = onClearSessionLogs
                    )
                }
            }

            if (sessionLogs.isEmpty()) {
                Text("Tracks loaded during your set are logged here automatically.", color = palette.textSecondary, fontSize = 12.sp)
            } else {
                val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
                sessionLogs.take(15).forEach { log ->
                    Text(
                        text = "${timeFmt.format(Date(log.timestampMillis))} [Deck ${log.deckId.label}] ${log.title} — ${log.artist} (${log.bpm} BPM, ${log.musicalKey})",
                        color = palette.textPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
