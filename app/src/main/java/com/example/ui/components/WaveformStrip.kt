package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.audio.waveform.OverviewWaveEngine
import com.example.audio.waveform.TrackMultiWaveProfile
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.HotCuePad
import com.example.model.StemsState
import com.example.ui.theme.LocalVdjPalette

/**
 * Full-track Deck Overview Soundwave powered by OverviewWaveEngine.
 * Renders distinct tri-band frequency layers (Sub-Bass, Mid/Vocal, High Air)
 * plus Hot Cue markers, Loop zone highlight, and interactive scrub seek.
 */
@Composable
fun WaveformStrip(
    deckId: DeckId,
    peaks: List<Float>,
    progressFraction: Float,
    loopActive: Boolean,
    hotCues: List<HotCuePad>,
    totalSeconds: Double,
    stems: StemsState,
    accentColor: Color,
    waveProfile: TrackMultiWaveProfile? = null,
    onSeek: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val syntheticDeck = remember(deckId, peaks, stems, waveProfile) {
        DeckState(
            deckId = deckId,
            waveformPeaks = peaks,
            stems = stems,
            waveProfile = waveProfile
        )
    }
    val slices = remember(syntheticDeck) {
        OverviewWaveEngine.buildOverviewSlices(syntheticDeck, targetBars = 64)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF07090D))
            .border(1.dp, palette.border, RoundedCornerShape(5.dp))
            .testTag("deck_${deckId.label.lowercase()}_overview_waveform")
            .semantics {
                contentDescription = "Deck ${deckId.label} multi-band overview waveform display. Tap or drag to seek."
            }
            .pointerInput(deckId) {
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                }
            }
            .pointerInput(deckId) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeek((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val count = slices.size.coerceAtLeast(1)
        val step = w / count
        val barWidth = (step * 0.72f).coerceAtLeast(1.6f)
        val playheadX = (w * progressFraction.coerceIn(0f, 1f))

        if (loopActive) {
            val loopStart = (playheadX - w * 0.06f).coerceAtLeast(0f)
            val loopWidth = (w * 0.12f).coerceAtMost(w - loopStart)
            drawRect(
                color = palette.playGreen.copy(alpha = 0.24f),
                topLeft = Offset(loopStart, 0f),
                size = Size(loopWidth, h)
            )
        }

        slices.forEachIndexed { idx, slice ->
            val x = idx * step + (step - barWidth) / 2f
            val played = x <= playheadX
            val alpha = if (peaks.isEmpty() && waveProfile == null) 0.25f else if (played) 0.96f else 0.42f

            // Highs / air outer halo (Deck accent or cyan-green)
            val highH = (h * 0.86f * slice.highAmp).coerceAtLeast(1.4f)
            drawRoundRect(
                color = accentColor.copy(alpha = alpha * 0.85f),
                topLeft = Offset(x, (h - highH) / 2f),
                size = Size(barWidth, highH),
                cornerRadius = CornerRadius(1.2f, 1.2f)
            )

            // Mid / vocal core (Warm amber-gold)
            val midH = (h * 0.76f * slice.midAmp).coerceAtLeast(1.2f)
            drawRoundRect(
                color = Color(0xFFFFB347).copy(alpha = alpha * 0.88f),
                topLeft = Offset(x, (h - midH) / 2f),
                size = Size(barWidth, midH),
                cornerRadius = CornerRadius(1.0f, 1.0f)
            )

            // Sub-bass warm red core
            if (!stems.bassMuted) {
                val bassH = (h * 0.56f * slice.bassAmp).coerceAtLeast(1.0f)
                drawRoundRect(
                    color = Color(0xFFEF4444).copy(alpha = alpha * 0.90f),
                    topLeft = Offset(x, (h - bassH) / 2f),
                    size = Size(barWidth, bassH),
                    cornerRadius = CornerRadius(1.0f, 1.0f)
                )
            }
        }

        if (totalSeconds > 0.0) {
            hotCues.filter { it.isSet }.forEach { cue ->
                val cueFrac = (cue.positionSeconds / totalSeconds).toFloat().coerceIn(0f, 1f)
                val cx = w * cueFrac
                drawLine(
                    color = palette.cueRed,
                    start = Offset(cx, 0f),
                    end = Offset(cx, h),
                    strokeWidth = 1.8.dp.toPx()
                )
            }
        }

        drawLine(
            color = Color.White,
            start = Offset(playheadX, 0f),
            end = Offset(playheadX, h),
            strokeWidth = 2.dp.toPx()
        )
    }
}
