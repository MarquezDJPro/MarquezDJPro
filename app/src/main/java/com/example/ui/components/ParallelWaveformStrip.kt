package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.waveform.CenterSpectrumWaveEngine
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.util.CamelotKeyHelper
import java.util.Locale

/**
 * Center Stacked Multi-Band Spectrum Scrolling Waveform Bay powered by CenterSpectrumWaveEngine:
 * - Uses genuine decoded Sub-Bass (#FF3B5C), Mid/Vocal (#FF9F1C / #FFD54F), and High/Drum (#00F0D8 / #4ADE80)
 *   energy slices per deck (and falls back gracefully when a remote VDJ track is not local).
 * - Scrolling white beat numbers ("1", "2", "3") along top edge of each lane.
 * - Center bright needle playhead + A/B live BPM overlay + interactive horizontal drag/tap seek.
 */
@Composable
fun CenterSpectrumWaveformBox(
    deckA: DeckState,
    deckB: DeckState,
    leftHandedLayout: Boolean,
    onSeekDeck: (DeckId, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val topDeck = if (leftHandedLayout) deckB else deckA
    val bottomDeck = if (leftHandedLayout) deckA else deckB
    val topAccent = if (leftHandedLayout) palette.deckB else palette.deckA
    val bottomAccent = if (leftHandedLayout) palette.deckA else palette.deckB

    val keyMatch = CamelotKeyHelper.evaluateMatch(deckA.musicalKey, deckB.musicalKey)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF07090D))
            .border(1.dp, Color(0xFF282F3C), RoundedCornerShape(8.dp))
            .testTag("center_spectrum_waveforms")
            .semantics {
                contentDescription = "Stacked scrolling multi-band spectrum waveforms for Deck A and Deck B. Tap or drag to seek."
            }
            .pointerInput(topDeck.deckId, bottomDeck.deckId) {
                detectTapGestures { offset ->
                    val targetDeck = if (offset.y < size.height / 2f) topDeck.deckId else bottomDeck.deckId
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekDeck(targetDeck, frac)
                }
            }
            .pointerInput(topDeck.deckId, bottomDeck.deckId) {
                var activeDeck = topDeck.deckId
                var lastX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { start ->
                        activeDeck = if (start.y < size.height / 2f) topDeck.deckId else bottomDeck.deckId
                        lastX = start.x
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val targetDeck = if (activeDeck == topDeck.deckId) topDeck else bottomDeck
                        val dx = change.position.x - lastX
                        lastX = change.position.x
                        if (size.width > 0) {
                            val deltaFrac = -(dx / size.width.toFloat()) * 0.28f
                            onSeekDeck(activeDeck, (targetDeck.progressFraction + deltaFrac).coerceIn(0f, 1f))
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 4f) return@Canvas
            val midY = h / 2f
            val centerX = w / 2f

            // Subtle dark horizon gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B0E14), Color(0xFF06080B), Color(0xFF0B0E14))
                ),
                size = size
            )

            // Center vertical playhead aura
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF00E5FF).copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    startX = centerX - 24.dp.toPx(),
                    endX = centerX + 24.dp.toPx()
                ),
                topLeft = Offset(centerX - 24.dp.toPx(), 0f),
                size = Size(48.dp.toPx(), h)
            )

            // Draw Top Deck Scrolling Multi-Band Spectrum Waveform
            drawSpectrumEngineLane(
                deck = topDeck,
                laneTop = 10.dp.toPx(),
                laneHeight = (midY - 12.dp.toPx()).coerceAtLeast(8f),
                centerX = centerX
            )

            // Horizontal divider between Deck A & Deck B lanes
            drawLine(
                color = Color(0xFF202632),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.dp.toPx()
            )

            // Draw Bottom Deck Scrolling Multi-Band Spectrum Waveform
            drawSpectrumEngineLane(
                deck = bottomDeck,
                laneTop = midY + 10.dp.toPx(),
                laneHeight = (midY - 12.dp.toPx()).coerceAtLeast(8f),
                centerX = centerX
            )

            // Sharp Center White/Cyan Vertical Cursor Needle
            drawLine(
                color = Color(0xFF00E5FF).copy(alpha = 0.28f),
                start = Offset(centerX, 0f),
                end = Offset(centerX, h),
                strokeWidth = 5.dp.toPx()
            )
            drawLine(
                color = Color.White,
                start = Offset(centerX, 0f),
                end = Offset(centerX, h),
                strokeWidth = 1.8.dp.toPx()
            )
        }

        // Beat Grid Marker Badges ("1", "2", "3") along top edge of each lane
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(0.49f)
                .padding(top = 1.dp, end = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("1", "2", "3").forEach { n ->
                Text(
                    text = n,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.49f)
                .padding(top = 8.dp, end = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("1", "2", "3").forEach { n ->
                Text(
                    text = n,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }

        // Left-side BPM + Key Match + Real Wave Engine indicator
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${topDeck.deckId.label} ${if (topDeck.effectiveBpm > 0.0) String.format(Locale.US, "%.1f", topDeck.effectiveBpm) else "--.-"}",
                color = if (topDeck.isPlaying) Color(0xFFFFB347) else topAccent.copy(alpha = 0.88f),
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily
            )
            Text(
                text = "${bottomDeck.deckId.label} ${if (bottomDeck.effectiveBpm > 0.0) String.format(Locale.US, "%.1f", bottomDeck.effectiveBpm) else "--.-"}",
                color = bottomAccent.copy(alpha = 0.92f),
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily
            )
            if (keyMatch.label.isNotBlank() && keyMatch.label != "--") {
                Text(
                    text = keyMatch.label,
                    color = if (keyMatch.isCompatible) palette.playGreen else palette.textSecondary,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSpectrumEngineLane(
    deck: DeckState,
    laneTop: Float,
    laneHeight: Float,
    centerX: Float
) {
    val windowSlices = CenterSpectrumWaveEngine.buildScrollingWindow(deck)
    val hasAnyContent = windowSlices.any { it != null }
    if (!hasAnyContent) {
        drawLine(
            color = Color(0xFF28303E),
            start = Offset(0f, laneTop + laneHeight / 2f),
            end = Offset(size.width, laneTop + laneHeight / 2f),
            strokeWidth = 1.dp.toPx()
        )
        return
    }

    val visibleCount = windowSlices.size
    val sliceW = size.width / visibleCount.toFloat()
    val barW = (sliceW * 0.72f).coerceAtLeast(1.8f)
    val midY = laneTop + laneHeight / 2f

    // Draw vertical beatgrid lines across lane synced to progressFraction
    val gridSpacing = size.width / 12f
    val gridOffset = ((deck.progressFraction * 64f) % 1f) * gridSpacing
    for (g in 0..12) {
        val gx = g * gridSpacing - gridOffset
        if (gx in 0f..size.width) {
            val isBar = g % 4 == 0
            drawLine(
                color = if (isBar) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                start = Offset(gx, laneTop - 4.dp.toPx()),
                end = Offset(gx, laneTop + laneHeight + 2.dp.toPx()),
                strokeWidth = if (isBar) 1.2.dp.toPx() else 0.7.dp.toPx()
            )
        }
    }

    for (i in 0 until visibleCount) {
        val slice = windowSlices[i] ?: continue
        val x = i * sliceW + (sliceW - barW) / 2f
        val isPast = x < centerX
        val alphaBase = if (isPast) 0.44f else 0.96f

        // 1. High / Air Layer (Crisp Cyan-Emerald, bright golden peak on strong transients)
        val highH = (laneHeight * 0.92f * slice.highAmp).coerceAtLeast(1.6f)
        val highColor = when {
            slice.highAmp > 0.76f -> Color(0xFFFFD54F)
            slice.highAmp > 0.45f -> Color(0xFF4ADE80)
            else -> Color(0xFF38BDF8)
        }
        drawRoundRect(
            color = highColor.copy(alpha = alphaBase * 0.86f),
            topLeft = Offset(x, midY - highH / 2f),
            size = Size(barW, highH),
            cornerRadius = CornerRadius(1.2f, 1.2f)
        )

        // 2. Mid / Vocal Layer (Warm Amber-Orange)
        val midH = (laneHeight * 0.84f * slice.midAmp).coerceAtLeast(1.4f)
        drawRoundRect(
            color = Color(0xFFFF9F1C).copy(alpha = alphaBase * 0.88f),
            topLeft = Offset(x, midY - midH / 2f),
            size = Size(barW, midH),
            cornerRadius = CornerRadius(1.0f, 1.0f)
        )

        // 3. Sub-Bass Layer (Rich Coral Red)
        if (!deck.stems.bassMuted) {
            val bassH = (laneHeight * 0.68f * slice.bassAmp).coerceAtLeast(1.2f)
            drawRoundRect(
                color = Color(0xFFEF4444).copy(alpha = alphaBase * 0.94f),
                topLeft = Offset(x, midY - bassH / 2f),
                size = Size(barW, bassH),
                cornerRadius = CornerRadius(1.0f, 1.0f)
            )
        }
    }
}

@Composable
fun ParallelWaveformStrip(
    deckA: DeckState,
    deckB: DeckState,
    leftHandedLayout: Boolean,
    onSeekDeck: (DeckId, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    CenterSpectrumWaveformBox(
        deckA = deckA,
        deckB = deckB,
        leftHandedLayout = leftHandedLayout,
        onSeekDeck = onSeekDeck,
        modifier = modifier.height(74.dp)
    )
}
