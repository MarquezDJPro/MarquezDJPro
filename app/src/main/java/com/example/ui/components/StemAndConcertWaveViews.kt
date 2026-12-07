package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ConcertAcousticProfile
import com.example.audio.waveform.MasterScopeSnapshot
import com.example.audio.waveform.StemWaveEngine
import com.example.model.DeckState
import com.example.model.StemType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette

/**
 * 4-Lane Live Stem Soundwave Monitor powered by StemWaveEngine:
 * Displays independent scrolling soundwaves for VOCAL, INSTRUMENTS, BASS, and DRUMS.
 */
@Composable
fun StemFourLaneWaveMonitor(
    deck: DeckState,
    deckAccent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val lanes = remember(deck.progressFraction, deck.stems, deck.waveProfile, deck.waveformPeaks) {
        StemWaveEngine.buildStemLanes(deck)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF06080C))
            .border(1.dp, Color(0xFF262D3B), RoundedCornerShape(7.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("stem_4lane_wave_monitor"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        lanes.forEach { lane ->
            val laneColor = when (lane.stemType) {
                StemType.VOCAL -> palette.fxPurple
                StemType.INSTRUMENTS -> deckAccent
                StemType.BASS -> palette.playGreen
                StemType.DRUMS -> palette.warningAmber
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lane.stemType.shortLabel,
                    color = if (lane.isMuted) palette.cueRed else laneColor,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily,
                    modifier = Modifier.padding(end = 2.dp)
                )
                Canvas(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val w = size.width
                    val h = size.height
                    if (w <= 4f || h <= 2f) return@Canvas
                    val midY = h / 2f
                    val count = lane.slices.size.coerceAtLeast(1)
                    val step = w / count
                    val barW = (step * 0.68f).coerceAtLeast(1.5f)
                    val centerX = w / 2f

                    for (i in 0 until count) {
                        val amp = lane.slices[i]
                        val x = i * step + (step - barW) / 2f
                        val barH = (h * 0.90f * amp).coerceAtLeast(1.2f)
                        val past = x < centerX
                        val baseAlpha = when {
                            lane.isMuted -> 0.16f
                            past -> 0.45f
                            else -> 0.95f
                        }
                        drawRoundRect(
                            color = (if (lane.isMuted) palette.cueRed else laneColor).copy(alpha = baseAlpha),
                            topLeft = Offset(x, midY - barH / 2f),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                        )
                    }

                    // Center playhead hairline
                    drawLine(
                        color = Color.White.copy(alpha = 0.72f),
                        start = Offset(centerX, 0f),
                        end = Offset(centerX, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
        }
    }
}

/**
 * Live Concert Master Spectrum & Oscilloscope Strip powered by ConcertMasterScopeEngine.
 * Renders real-time post-DSP 16-band Concert PA FFT spectrum + live stereo oscilloscope wave
 * + L/R RMS activity + Anti-Clip Limiter LED + Acoustic Profile switcher (ARENA/CLUB/STUDIO/FLAT).
 */
@Composable
fun ConcertMasterScopeStrip(
    scope: MasterScopeSnapshot,
    concertProfile: ConcertAcousticProfile,
    onCycleProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val profileColor = when (concertProfile) {
        ConcertAcousticProfile.CONCERT_ARENA -> Color(0xFF00E5FF)
        ConcertAcousticProfile.CLUB_PUNCH -> Color(0xFFFF9F1C)
        ConcertAcousticProfile.STUDIO_HI_FI -> palette.playGreen
        ConcertAcousticProfile.PURE_FLAT -> palette.textSecondary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF070A0F), Color(0xFF0D131D), Color(0xFF070A0F))
                )
            )
            .border(1.dp, Color(0xFF252E3D), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Selectable Concert Acoustic Engine Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(profileColor.copy(alpha = 0.16f))
                .border(1.dp, profileColor.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                .clickable(onClick = onCycleProfile)
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .testTag("concert_profile_btn")
                .semantics {
                    contentDescription = "Cycle Concert Audio Engine profile: ${concertProfile.label}"
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = concertProfile.badge,
                color = profileColor,
                fontSize = 7.sp,
                lineHeight = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily
            )
        }

        // Live 16-Band Spectrum + Oscilloscope Canvas
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("concert_master_scope_canvas")
        ) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 2f) return@Canvas

            val bands = scope.spectrum16
            if (bands.isNotEmpty()) {
                val step = w / bands.size.toFloat()
                val barW = (step * 0.66f).coerceAtLeast(1.5f)
                bands.forEachIndexed { idx, amp ->
                    val bh = (h * 0.92f * amp.coerceIn(0.04f, 1f)).coerceAtLeast(1.2f)
                    val x = idx * step + (step - barW) / 2f
                    val barColor = when {
                        idx < 4 -> Color(0xFFEF4444)       // Concert Sub/Bass
                        idx < 10 -> Color(0xFFFF9F1C)      // Warm Mids / Vocals
                        else -> Color(0xFF00E5FF)          // Crisp Air / Hi-Hats
                    }
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.78f),
                        topLeft = Offset(x, h - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    )
                }
            }

            // Live Stereo Oscilloscope trace overlay
            val osc = scope.oscilloscope48
            if (osc.size >= 2) {
                val path = Path()
                val stepX = w / (osc.size - 1).toFloat()
                val midY = h * 0.5f
                osc.forEachIndexed { i, sample ->
                    val px = i * stepX
                    val py = midY - sample * (h * 0.42f)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.72f),
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Anti-Clip Brickwall Limiter LED + Stereo L/R RMS indicator
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (scope.isClippingProtected) Color(0xFFFF9F1C) else palette.playGreen.copy(alpha = 0.8f)
                    )
            )
            Text(
                text = if (scope.isClippingProtected) "LIM" else "PA",
                color = if (scope.isClippingProtected) Color(0xFFFFB347) else palette.textSecondary,
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily
            )
        }
    }
}
