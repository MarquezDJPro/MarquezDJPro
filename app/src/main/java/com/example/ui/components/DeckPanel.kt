package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import java.util.Locale

/**
 * Top Track Header Card matching the edjing Mix reference layout:
 * - Square album art thumbnail (left for Deck A, right for Deck B)
 * - Artist + Track Title + BPM + -MM:SS remaining countdown
 * - Full-width mini overview waveform strip with hot-cue & playhead scrubbing
 */
@Composable
fun TrackHeaderCard(
    deck: DeckState,
    artworkBitmap: Bitmap?,
    accent: Color,
    mirroredRight: Boolean,
    onSeek: (Float) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val deckTag = deck.deckId.label.lowercase()
    val artBitmap = remember(artworkBitmap) { artworkBitmap?.asImageBitmap() }

    val thumbComposable: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF141821))
                .border(1.2.dp, if (deck.title.isNotBlank()) accent.copy(alpha = 0.75f) else Color(0xFF2B3240), RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenLibrary)
                .testTag("deck_${deckTag}_artwork_thumb")
                .semantics { contentDescription = "Open library for Deck ${deck.deckId.label}" },
            contentAlignment = Alignment.Center
        ) {
            if (artBitmap != null) {
                Image(
                    bitmap = artBitmap,
                    contentDescription = "Artwork for ${deck.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * 0.34f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = accent.copy(alpha = 0.72f),
                        radius = r,
                        center = c,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawCircle(color = Color.White.copy(alpha = 0.8f), radius = 2.5.dp.toPx(), center = c)
                }
            }
        }
    }

    val infoAndWaveComposable: @Composable (Modifier) -> Unit = { colMod ->
        Column(
            modifier = colMod,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenLibrary),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = deck.artist.ifBlank { "Deck ${deck.deckId.label} Ready" },
                        color = palette.textSecondary,
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = deck.title.ifBlank { "TAP TO LOAD TRACK" },
                        color = palette.textPrimary,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (deck.musicalKey.isNotBlank() && deck.musicalKey != "--") {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(accent.copy(alpha = 0.18f))
                                    .padding(horizontal = 3.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = deck.musicalKey,
                                    color = accent,
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    maxLines = 1
                                )
                            }
                        }
                        Text(
                            text = if (deck.effectiveBpm > 0.0) String.format(Locale.US, "%.1f BPM", deck.effectiveBpm) else "--.- BPM",
                            color = if (deck.isSyncEnabled) Color(0xFF00EEFF) else palette.textPrimary,
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "-${formatSeconds(deck.remainingSeconds)}",
                        color = palette.textSecondary,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1
                    )
                }
            }

            WaveformStrip(
                deckId = deck.deckId,
                peaks = deck.waveformPeaks,
                progressFraction = deck.progressFraction,
                loopActive = deck.loopActive,
                hotCues = deck.hotCues,
                totalSeconds = deck.totalSeconds,
                stems = deck.stems,
                accentColor = accent,
                waveProfile = deck.waveProfile,
                onSeek = onSeek,
                modifier = Modifier.height(11.dp)
            )
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF161C28), Color(0xFF0B0E16))
                )
            )
            .border(
                width = if (deck.isPlaying) 1.2.dp else 1.dp,
                color = if (deck.isPlaying) accent.copy(alpha = 0.7f) else Color(0xFF2B3448),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 5.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!mirroredRight) {
            thumbComposable()
            infoAndWaveComposable(Modifier.weight(1f))
        } else {
            infoAndWaveComposable(Modifier.weight(1f))
            thumbComposable()
        }
    }
}

/**
 * Clean Hardware Side Platter Bay modeled after edjing Mix:
 * - Outer Pitch Vertical Fader (inverted DJ-style + pitch range badge on platter)
 * - Hero Black Vinyl JogWheel with glowing Cyan Rotating Needle
 * - Inner Volume Vertical Fader + dedicated FX Toggle button below
 * Mirrored horizontally on Deck B so VOL + FX sit adjacent to Center Bay!
 */
@Composable
fun DeckPanel(
    deck: DeckState,
    artworkBitmap: Bitmap?,
    pitchRangePercent: Float,
    mirroredLayout: Boolean,
    fxActiveForDeck: Boolean,
    onPitchChange: (Float) -> Unit,
    onCyclePitchRange: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleDeckFx: () -> Unit,
    onJogTouch: (Boolean) -> Unit,
    onJogDelta: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val accent: Color = if (deck.deckId == DeckId.A) palette.deckA else palette.deckB
    val deckTag = deck.deckId.label.lowercase()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF171D2A), Color(0xFF0A0D14))
                )
            )
            .border(
                width = if (deck.isPlaying) 1.4.dp else 1.dp,
                color = if (deck.isPlaying) accent.copy(alpha = 0.72f) else Color(0xFF2B3447),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        val faderColW = when {
            maxWidth < 210.dp -> 30.dp
            maxWidth < 260.dp -> 34.dp
            else -> 38.dp
        }
        val pitchNorm = ((deck.pitchPercent + pitchRangePercent) / (2f * pitchRangePercent)).coerceIn(0f, 1f)
        val isTempoCentered = kotlin.math.abs(deck.pitchPercent) < 0.05f
        val tempoNeutralCapBorder = if (isTempoCentered) Color(0xFF22C55E) else Color(0xFFFFB347)
        val tempoNeutralValueColor = if (isTempoCentered) Color(0xFF22C55E) else Color(0xFFFFB347)

        val pitchColumn: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .width(faderColW)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0A0D12))
                    .border(1.dp, Color(0xFF232934), RoundedCornerShape(6.dp))
                    .padding(vertical = 3.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF171B24))
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TEMPO",
                        color = if (isTempoCentered) Color(0xFF22C55E) else Color(0xFFE2E8F0),
                        fontSize = 7.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1
                    )
                }
                VerticalFader(
                    value = pitchNorm,
                    onValueChange = { norm ->
                        onPitchChange((norm * 2f - 1f) * pitchRangePercent)
                    },
                    accentColor = Color(0xFFE2E8F0),
                    label = "",
                    valueText = String.format(Locale.US, "%+.1f", deck.pitchPercent),
                    tag = "deck_${deckTag}_pitch_fader",
                    accessibilityLabel = "Deck ${deck.deckId.label} centered tempo fader",
                    inverted = true,
                    defaultValue = 0.5f,
                    faderWidth = faderColW - 4.dp,
                    showRailFill = false,
                    centerDetentColor = Color(0xFF22C55E),
                    capBorderColor = tempoNeutralCapBorder,
                    valueColor = tempoNeutralValueColor,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (isTempoCentered) Color(0xFF22C55E).copy(alpha = 0.22f)
                            else Color(0xFF1B202A)
                        )
                        .border(
                            1.dp,
                            if (isTempoCentered) Color(0xFF22C55E) else Color(0xFF475569),
                            RoundedCornerShape(4.dp)
                        )
                        .clickable { onPitchChange(0f) }
                        .padding(vertical = 2.dp)
                        .testTag("deck_${deckTag}_tempo_reset_btn")
                        .semantics { contentDescription = "Reset Deck ${deck.deckId.label} tempo to centered zero percent" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "0%",
                        color = if (isTempoCentered) Color(0xFF22C55E) else Color(0xFFE2E8F0),
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
        }

        val volFxColumn: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .width(faderColW)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0A0D12))
                    .border(1.dp, Color(0xFF232934), RoundedCornerShape(6.dp))
                    .padding(vertical = 3.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF171B24))
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "VOL",
                        color = Color(0xFFFFB347),
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1
                    )
                }
                VerticalFader(
                    value = deck.volume,
                    onValueChange = onVolumeChange,
                    accentColor = Color(0xFFFFB347),
                    label = "",
                    valueText = "${(deck.volume * 100).toInt()}%",
                    tag = "ch_${deckTag}_volume",
                    accessibilityLabel = "Deck ${deck.deckId.label} volume fader",
                    defaultValue = 0.85f,
                    faderWidth = faderColW - 4.dp,
                    modifier = Modifier.weight(1f)
                )
                StudioHardwareButton(
                    label = "FX",
                    tone = if (fxActiveForDeck) StudioTone.WARN_AMBER else StudioTone.TITANIUM,
                    active = fxActiveForDeck,
                    minHeight = 28.dp,
                    minWidth = faderColW - 6.dp,
                    fontSizeSp = 9,
                    horizontalPadding = 2.dp,
                    cornerRadius = 5.dp,
                    tag = "deck_${deckTag}_fx_btn",
                    accessibilityLabel = "Open FX controls for Deck ${deck.deckId.label}",
                    onClick = onToggleDeckFx,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val platterComposable: @Composable (Modifier) -> Unit = { mod ->
            JogWheel(
                deckId = deck.deckId,
                angleDegrees = deck.jogAngleDegrees,
                progressFraction = deck.progressFraction,
                isPlaying = deck.isPlaying,
                jogMode = deck.jogMode,
                accentColor = accent,
                artworkBitmap = artworkBitmap,
                trackTitle = deck.title,
                pitchRangePercent = pitchRangePercent,
                onCyclePitchRange = onCyclePitchRange,
                onJogTouch = onJogTouch,
                onJogDelta = onJogDelta,
                modifier = mod
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!mirroredLayout) {
                pitchColumn()
                platterComposable(Modifier.weight(1f).fillMaxHeight())
                volFxColumn()
            } else {
                volFxColumn()
                platterComposable(Modifier.weight(1f).fillMaxHeight())
                pitchColumn()
            }
        }
    }
}

fun formatSeconds(sec: Double): String {
    val total = sec.toInt().coerceAtLeast(0)
    val mins = total / 60
    val rem = total % 60
    return String.format(Locale.US, "%02d:%02d", mins, rem)
}
