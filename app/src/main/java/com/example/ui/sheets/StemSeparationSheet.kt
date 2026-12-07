package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.StemType
import com.example.ui.components.DjActionButton
import com.example.ui.components.HorizontalScrollWithArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.VerticalFader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily

enum class StemStudioScope(val label: String) {
    DUAL("DUAL A+B"),
    DECK_A("DECK A"),
    DECK_B("DECK B")
}

@Composable
fun StemSeparationSheet(
    deckA: DeckState,
    deckB: DeckState,
    initialScope: StemStudioScope,
    onStemLevel: (DeckId, StemType, Float) -> Unit,
    onToggleStemMute: (DeckId, StemType) -> Unit,
    onIsolateAcapella: (DeckId) -> Unit,
    onIsolateInstrumental: (DeckId) -> Unit,
    onIsolateDrumsAndBass: (DeckId) -> Unit,
    onMuteDrumsOnly: (DeckId) -> Unit,
    onVocalEchoOut: (DeckId) -> Unit,
    onSwapBassAcrossDecks: () -> Unit,
    onAcapellaOverInstrumentalSwap: () -> Unit,
    onResetDeckStems: (DeckId) -> Unit,
    onResetAllStems: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current
    var scope by rememberSaveable(initialScope) { mutableStateOf(initialScope) }

    val focusedDeckId = when (scope) {
        StemStudioScope.DECK_B -> DeckId.B
        else -> DeckId.A
    }
    val focusedDeck = if (focusedDeckId == DeckId.A) deckA else deckB
    val focusedAccent = if (focusedDeckId == DeckId.A) palette.deckA else palette.deckB

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .padding(8.dp)
            .testTag("stem_separation_sheet"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Header: Title + Scope Tabs + Reset All + Exit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REAL-TIME STEMS 2.0 STUDIO",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = SpaceGroteskFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Isolated Vocals • Instruments • Bass • Drums (Zero Mixer Collision)",
                    color = palette.fxPurple,
                    fontSize = 9.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val headerScroll = rememberScrollState()
            HorizontalScrollWithArrows(
                scrollState = headerScroll,
                accentColor = palette.fxPurple,
                arrowSize = 24.dp,
                stepPx = 180f,
                tagPrefix = "stems_header",
                modifier = Modifier.weight(1.3f)
            ) {
                StemStudioScope.entries.forEach { tab ->
                    val selected = scope == tab
                    StudioHardwareButton(
                        label = tab.label,
                        tone = if (selected) StudioTone.PURPLE else StudioTone.NEUTRAL,
                        minHeight = 36.dp,
                        fontSizeSp = 9,
                        tag = "stems_scope_${tab.name.lowercase()}",
                        onClick = { scope = tab }
                    )
                }

                StudioHardwareButton(
                    label = "RESET ALL",
                    tone = StudioTone.AMBER,
                    minHeight = 36.dp,
                    fontSizeSp = 9,
                    tag = "stems_reset_all_btn",
                    onClick = onResetAllStems
                )

                StudioHardwareButton(
                    label = "EXIT ✕",
                    tone = StudioTone.DANGER,
                    minHeight = 36.dp,
                    fontSizeSp = 9,
                    tag = "stems_close_btn",
                    onClick = onClose
                )
            }
        }

        // Main Two-Column Separation Stage:
        // Left: Stem Separation Faders & Mute Controls | Right: Dedicated Stem Button Library
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // LEFT PANE: Real-Time Stem Separation Faders (Deck A / Deck B or Dual)
            Row(
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (scope) {
                    StemStudioScope.DUAL -> {
                        DeckStemMixerColumn(
                            deck = deckA,
                            accent = palette.deckA,
                            onStemLevel = { stem, v -> onStemLevel(DeckId.A, stem, v) },
                            onToggleStemMute = { stem -> onToggleStemMute(DeckId.A, stem) },
                            onReset = { onResetDeckStems(DeckId.A) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        DeckStemMixerColumn(
                            deck = deckB,
                            accent = palette.deckB,
                            onStemLevel = { stem, v -> onStemLevel(DeckId.B, stem, v) },
                            onToggleStemMute = { stem -> onToggleStemMute(DeckId.B, stem) },
                            onReset = { onResetDeckStems(DeckId.B) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    StemStudioScope.DECK_A -> {
                        DeckStemMixerColumn(
                            deck = deckA,
                            accent = palette.deckA,
                            onStemLevel = { stem, v -> onStemLevel(DeckId.A, stem, v) },
                            onToggleStemMute = { stem -> onToggleStemMute(DeckId.A, stem) },
                            onReset = { onResetDeckStems(DeckId.A) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                        )
                    }
                    StemStudioScope.DECK_B -> {
                        DeckStemMixerColumn(
                            deck = deckB,
                            accent = palette.deckB,
                            onStemLevel = { stem, v -> onStemLevel(DeckId.B, stem, v) },
                            onToggleStemMute = { stem -> onToggleStemMute(DeckId.B, stem) },
                            onReset = { onResetDeckStems(DeckId.B) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                        )
                    }
                }
            }

            // RIGHT PANE: Dedicated Stem Button Library (Macros & Cross-Deck Swaps)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.fxPurple.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(6.dp)
                    .testTag("stem_button_library")
            ) {
                val libBtnMinH = ((maxHeight - 36.dp) / 4f).coerceIn(24.dp, 32.dp)
                val libFontSp = if (libBtnMinH < 27.dp) 8 else 9
                Column(
                    modifier = Modifier.fillMaxHeight().fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STEM BUTTON LIBRARY",
                            color = palette.fxPurple,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = "TARGET: DECK ${focusedDeckId.label}",
                            color = focusedAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }

                    // Row 1: Acapella & Instrumental
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DjActionButton(
                            label = "ACAPELLA",
                            active = focusedDeck.stems.isAcapella,
                            accentColor = palette.fxPurple,
                            tag = "stem_lib_acapella",
                            accessibilityLabel = "Isolate Vocal Acapella on Deck ${focusedDeckId.label}",
                            onClick = { onIsolateAcapella(focusedDeckId) },
                            fontSizeSp = libFontSp,
                            minHeight = libBtnMinH,
                            showLedStrip = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        DjActionButton(
                            label = "INSTRUMENTAL",
                            active = focusedDeck.stems.isInstrumental,
                            accentColor = focusedAccent,
                            tag = "stem_lib_instrumental",
                            accessibilityLabel = "Isolate Instrumental on Deck ${focusedDeckId.label}",
                            onClick = { onIsolateInstrumental(focusedDeckId) },
                            fontSizeSp = libFontSp,
                            minHeight = libBtnMinH,
                            showLedStrip = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }

                    // Row 2: Drums+Bass & No Drums
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val drumsAndBassOnly = focusedDeck.stems.vocalMuted &&
                            focusedDeck.stems.instrumentsMuted &&
                            !focusedDeck.stems.bassMuted &&
                            !focusedDeck.stems.drumsMuted
                        DjActionButton(
                            label = "DRUMS + BASS",
                            active = drumsAndBassOnly,
                            accentColor = palette.playGreen,
                            tag = "stem_lib_drums_bass",
                            accessibilityLabel = "Isolate Drums and Bass groove on Deck ${focusedDeckId.label}",
                            onClick = { onIsolateDrumsAndBass(focusedDeckId) },
                            fontSizeSp = libFontSp,
                            minHeight = libBtnMinH,
                            showLedStrip = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        DjActionButton(
                            label = "DROP / NO DRUM",
                            active = focusedDeck.stems.drumsMuted && !focusedDeck.stems.vocalMuted,
                            accentColor = palette.warningAmber,
                            tag = "stem_lib_no_drums",
                            accessibilityLabel = "Mute Drums on Deck ${focusedDeckId.label}",
                            onClick = { onMuteDrumsOnly(focusedDeckId) },
                            fontSizeSp = libFontSp,
                            minHeight = libBtnMinH,
                            showLedStrip = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }

                    // Row 3: Vocal Echo Out & Reset Deck
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DjActionButton(
                            label = "VOX ECHO OUT",
                            active = false,
                            accentColor = palette.fxPurple,
                            tag = "stem_lib_vox_echo",
                            accessibilityLabel = "Trigger Vocal Echo Out on Deck ${focusedDeckId.label}",
                            onClick = { onVocalEchoOut(focusedDeckId) },
                            fontSizeSp = libFontSp,
                            minHeight = libBtnMinH,
                            showLedStrip = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        DjActionButton(
                            label = "RESET DECK ${focusedDeckId.label}",
                            active = false,
                            accentColor = palette.textPrimary,
                            tag = "stem_lib_reset_deck",
                            accessibilityLabel = "Reset all stems on Deck ${focusedDeckId.label}",
                            onClick = { onResetDeckStems(focusedDeckId) },
                            fontSizeSp = libFontSp,
                            minHeight = libBtnMinH,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }

                    // Row 4: Cross-Deck Pro Stem Swaps (A <-> B)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DjActionButton(
                            label = "BASS SWAP A⇄B",
                            active = deckA.stems.bassMuted != deckB.stems.bassMuted,
                            accentColor = palette.deckA,
                            tag = "stem_lib_bass_swap",
                            accessibilityLabel = "Swap bass stems between Deck A and Deck B",
                            onClick = onSwapBassAcrossDecks,
                            fontSizeSp = libFontSp,
                            minHeight = libBtnMinH,
                            showLedStrip = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        DjActionButton(
                            label = "A VOX + B INST",
                            active = deckA.stems.isAcapella && deckB.stems.isInstrumental,
                            accentColor = palette.deckB,
                            tag = "stem_lib_mashup_swap",
                            accessibilityLabel = "Mashup Deck A Acapella over Deck B Instrumental",
                            onClick = onAcapellaOverInstrumentalSwap,
                            fontSizeSp = libFontSp,
                            minHeight = libBtnMinH,
                            showLedStrip = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckStemMixerColumn(
    deck: DeckState,
    accent: Color,
    onStemLevel: (StemType, Float) -> Unit,
    onToggleStemMute: (StemType) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val deckTag = deck.deckId.label.lowercase()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.7f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DECK ${deck.deckId.label} ${deck.title.ifBlank { "" }}".trim(),
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("stem_deck_${deckTag}_reset"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "100%",
                    color = palette.textPrimary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }

        // Real-Time 4-Lane Separated Stem Soundwaves (StemWaveEngine)
        com.example.ui.components.StemFourLaneWaveMonitor(
            deck = deck,
            deckAccent = accent,
            modifier = Modifier.height(52.dp)
        )

        // 4 Separated Stem Vertical Faders + Dedicated Mute Pads Below Each
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StemType.entries.forEach { stem ->
                val stemColor = when (stem) {
                    StemType.VOCAL -> palette.fxPurple
                    StemType.INSTRUMENTS -> accent
                    StemType.BASS -> palette.playGreen
                    StemType.DRUMS -> palette.warningAmber
                }
                val level = deck.stems.levelOf(stem)
                val isMuted = deck.stems.isMuted(stem)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    VerticalFader(
                        value = if (isMuted) 0f else level,
                        onValueChange = { onStemLevel(stem, it) },
                        accentColor = if (isMuted) palette.cueRed else stemColor,
                        label = stem.shortLabel,
                        valueText = if (isMuted) "MUTE" else "${(level * 100).toInt()}%",
                        tag = "stem_fader_${deckTag}_${stem.name.lowercase()}",
                        accessibilityLabel = "Deck ${deck.deckId.label} ${stem.label} stem level",
                        defaultValue = 1f,
                        faderWidth = 30.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 28.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (isMuted) palette.cueRed else stemColor.copy(alpha = 0.2f))
                            .border(
                                1.dp,
                                if (isMuted) palette.cueRed else stemColor,
                                RoundedCornerShape(5.dp)
                            )
                            .clickable { onToggleStemMute(stem) }
                            .testTag("stem_mute_${deckTag}_${stem.name.lowercase()}")
                            .semantics {
                                contentDescription = "Toggle ${stem.label} mute on Deck ${deck.deckId.label}"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isMuted) "MUTED" else stem.shortLabel,
                            color = if (isMuted) palette.background else stemColor,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
