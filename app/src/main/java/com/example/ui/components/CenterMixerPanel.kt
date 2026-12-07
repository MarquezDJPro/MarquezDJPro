package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CenterBayMode
import com.example.model.CrossoverMode
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.EffectType
import com.example.model.MixerChannelMode
import com.example.model.MixerState
import com.example.model.StemFxTarget
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import java.util.Locale

/**
 * Center Console Bay matching edjing Mix reference:
 * Top 4 hardware icon switchers:
 * 1) WAVEFORMS (glowing amber-orange active pill -> stacked color spectrum + A [-][+] / B [-][+] beat nudge)
 * 2) LOOP_TOOLS (auto-loop 1/2..8B, IN/OUT, beat-jump, slip, key-lock, vinyl brake)
 * 3) EQ_MIXER (3-band EQ + Kill switches + Filter + Gain + Stereo LED VU + Master volume + PFL)
 * 4) FX_CROSSOVER (FX XY Pad + Echo/Reverb/Flanger/Sweep + 3-Band Crossover)
 */
@Composable
fun CenterMixerPanel(
    deckA: DeckState,
    deckB: DeckState,
    mixer: MixerState,
    tapBpm: Double?,
    leftHandedLayout: Boolean,
    masterScope: com.example.audio.waveform.MasterScopeSnapshot = com.example.audio.waveform.MasterScopeSnapshot(),
    onCycleConcertProfile: () -> Unit = {},
    onSelectCenterBayMode: (CenterBayMode) -> Unit,
    onSelectChannelMode: (MixerChannelMode) -> Unit,
    onSeekDeck: (DeckId, Float) -> Unit,
    onNudgeBeatPhase: (DeckId, Double) -> Unit,
    onToggleLoop: (DeckId, Float?) -> Unit,
    onLoopIn: (DeckId) -> Unit,
    onLoopOut: (DeckId) -> Unit,
    onBeatJump: (DeckId, Float) -> Unit,
    onToggleSlip: (DeckId) -> Unit,
    onToggleKeyLock: (DeckId) -> Unit,
    onTriggerBrake: (DeckId) -> Unit,
    onTogglePfl: (DeckId) -> Unit,
    onTapBpm: () -> Unit,
    onCrossoverMode: (CrossoverMode) -> Unit,
    onCrossoverLowHz: (Float) -> Unit,
    onCrossoverHighHz: (Float) -> Unit,
    onEqHigh: (DeckId, Float) -> Unit,
    onEqMid: (DeckId, Float) -> Unit,
    onEqLow: (DeckId, Float) -> Unit,
    onToggleEqKill: (DeckId, String) -> Unit,
    onFilter: (DeckId, Float) -> Unit,
    onGain: (DeckId, Float) -> Unit,
    onVolume: (DeckId, Float) -> Unit,
    onMasterVolume: (Float) -> Unit,
    onSelectEffect: (EffectType) -> Unit,
    onSelectEffectStemTarget: (StemFxTarget) -> Unit,
    onToggleEffect: () -> Unit,
    onEffectXy: (Float, Float, Boolean) -> Unit,
    onEffectBeatSync: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val leftDeck = if (leftHandedLayout) deckB else deckA
    val rightDeck = if (leftHandedLayout) deckA else deckB
    val leftAccent = if (leftDeck.deckId == DeckId.A) palette.deckA else palette.deckB
    val rightAccent = if (rightDeck.deckId == DeckId.A) palette.deckA else palette.deckB
    var showStemWaveView by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF151922), Color(0xFF0A0D12))
                )
            )
            .border(1.dp, Color(0xFF28303E), RoundedCornerShape(10.dp))
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Top 4-Icon Mode Switcher matching edjing Mix hardware dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(27.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CenterModeIconPill(
                mode = CenterBayMode.WAVEFORMS,
                selected = mixer.centerBayMode == CenterBayMode.WAVEFORMS,
                onClick = { onSelectCenterBayMode(CenterBayMode.WAVEFORMS) },
                modifier = Modifier.weight(1f)
            )
            CenterModeIconPill(
                mode = CenterBayMode.LOOP_TOOLS,
                selected = mixer.centerBayMode == CenterBayMode.LOOP_TOOLS,
                onClick = { onSelectCenterBayMode(CenterBayMode.LOOP_TOOLS) },
                modifier = Modifier.weight(1f)
            )
            CenterModeIconPill(
                mode = CenterBayMode.EQ_MIXER,
                selected = mixer.centerBayMode == CenterBayMode.EQ_MIXER,
                onClick = { onSelectCenterBayMode(CenterBayMode.EQ_MIXER) },
                modifier = Modifier.weight(1f)
            )
            CenterModeIconPill(
                mode = CenterBayMode.FX_CROSSOVER,
                selected = mixer.centerBayMode == CenterBayMode.FX_CROSSOVER,
                onClick = { onSelectCenterBayMode(CenterBayMode.FX_CROSSOVER) },
                modifier = Modifier.weight(1f)
            )
        }

        // Mode Stage
        AnimatedContent(
            targetState = mixer.centerBayMode,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            label = "center_bay_stage"
        ) { bayMode ->
            when (bayMode) {
                CenterBayMode.WAVEFORMS -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        // A [-][+]  |  TAP  |  STEM-WAVES  |  [-][+] B
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = leftDeck.deckId.label,
                                    color = palette.textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                                NudgeMiniButton("-", "phase_minus_${leftDeck.deckId.label.lowercase()}") {
                                    onNudgeBeatPhase(leftDeck.deckId, -0.04)
                                }
                                NudgeMiniButton("+", "phase_plus_${leftDeck.deckId.label.lowercase()}") {
                                    onNudgeBeatPhase(leftDeck.deckId, 0.04)
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (tapBpm != null) Color(0xFFFF9F1C).copy(alpha = 0.22f) else Color(0xFF171B24))
                                        .border(1.dp, Color(0xFF2D3442), RoundedCornerShape(4.dp))
                                        .clickable(onClick = onTapBpm)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                        .testTag("center_tap_bpm_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (tapBpm != null) String.format(Locale.US, "%.0f", tapBpm) else "TAP",
                                        color = if (tapBpm != null) Color(0xFFFFB347) else palette.textSecondary,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (showStemWaveView) palette.fxPurple.copy(alpha = 0.24f) else Color(0xFF171B24))
                                        .border(
                                            1.dp,
                                            if (showStemWaveView) palette.fxPurple else Color(0xFF2D3442),
                                            RoundedCornerShape(4.dp)
                                        )
                                        .clickable { showStemWaveView = !showStemWaveView }
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                        .testTag("center_stem_wave_toggle_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (showStemWaveView) "4-STEM" else "RGB",
                                        color = if (showStemWaveView) palette.fxPurple else palette.deckA,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NudgeMiniButton("-", "phase_minus_${rightDeck.deckId.label.lowercase()}") {
                                    onNudgeBeatPhase(rightDeck.deckId, -0.04)
                                }
                                NudgeMiniButton("+", "phase_plus_${rightDeck.deckId.label.lowercase()}") {
                                    onNudgeBeatPhase(rightDeck.deckId, 0.04)
                                }
                                Text(
                                    text = rightDeck.deckId.label,
                                    color = palette.textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                        }

                        if (!showStemWaveView) {
                            CenterSpectrumWaveformBox(
                                deckA = deckA,
                                deckB = deckB,
                                leftHandedLayout = leftHandedLayout,
                                onSeekDeck = onSeekDeck,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        } else {
                            val activeWaveDeck = if (deckB.isPlaying && !deckA.isPlaying) deckB else deckA
                            val activeWaveAccent = if (activeWaveDeck.deckId == DeckId.A) palette.deckA else palette.deckB
                            StemFourLaneWaveMonitor(
                                deck = activeWaveDeck,
                                deckAccent = activeWaveAccent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }

                        ConcertMasterScopeStrip(
                            scope = masterScope,
                            concertProfile = mixer.concertProfile,
                            onCycleProfile = onCycleConcertProfile
                        )
                    }
                }

                CenterBayMode.LOOP_TOOLS -> {
                    var targetLoopDeck by remember { mutableStateOf(DeckId.A) }
                    val activeDeck = if (targetLoopDeck == DeckId.A) deckA else deckB
                    val accent = if (targetLoopDeck == DeckId.A) palette.deckA else palette.deckB

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0A0D12))
                            .border(1.dp, Color(0xFF252B37), RoundedCornerShape(8.dp))
                            .padding(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(DeckId.A, DeckId.B).forEach { id ->
                                val selected = targetLoopDeck == id
                                val c = if (id == DeckId.A) palette.deckA else palette.deckB
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (selected) c else Color(0xFF171B24))
                                        .border(1.dp, if (selected) c else Color(0xFF2C3443), RoundedCornerShape(5.dp))
                                        .clickable { targetLoopDeck = id }
                                        .testTag("loop_bay_select_${id.label.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "DECK ${id.label} LOOP",
                                        color = if (selected) Color(0xFF0A0D12) else palette.textPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            listOf(0.5f to "1/2", 1f to "1B", 2f to "2B", 4f to "4B", 8f to "8B").forEach { (beats, label) ->
                                val active = activeDeck.loopActive && activeDeck.loopSizeBeats == beats
                                DjActionButton(
                                    label = label,
                                    active = active,
                                    accentColor = Color(0xFFFF9F1C),
                                    tag = "center_loop_$label",
                                    accessibilityLabel = "Loop $label beats on Deck ${activeDeck.deckId.label}",
                                    onClick = { onToggleLoop(targetLoopDeck, beats) },
                                    minHeight = 24.dp,
                                    minWidth = 24.dp,
                                    fontSizeSp = 9,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            DjActionButton(
                                label = "IN",
                                active = activeDeck.loopInSet,
                                accentColor = accent,
                                tag = "center_loop_in",
                                accessibilityLabel = "Loop In",
                                onClick = { onLoopIn(targetLoopDeck) },
                                minHeight = 24.dp,
                                minWidth = 24.dp,
                                fontSizeSp = 9,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            DjActionButton(
                                label = "OUT",
                                active = activeDeck.loopOutSet,
                                accentColor = accent,
                                tag = "center_loop_out",
                                accessibilityLabel = "Loop Out",
                                onClick = { onLoopOut(targetLoopDeck) },
                                minHeight = 24.dp,
                                minWidth = 24.dp,
                                fontSizeSp = 9,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            DjActionButton(
                                label = "<<4B",
                                active = false,
                                accentColor = accent,
                                tag = "center_jump_back",
                                accessibilityLabel = "Beat jump back 4 beats",
                                onClick = { onBeatJump(targetLoopDeck, -4f) },
                                minHeight = 24.dp,
                                minWidth = 24.dp,
                                fontSizeSp = 9,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            DjActionButton(
                                label = "4B>>",
                                active = false,
                                accentColor = accent,
                                tag = "center_jump_fwd",
                                accessibilityLabel = "Beat jump forward 4 beats",
                                onClick = { onBeatJump(targetLoopDeck, 4f) },
                                minHeight = 24.dp,
                                minWidth = 24.dp,
                                fontSizeSp = 9,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.95f),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            DjActionButton(
                                label = "SLIP",
                                active = activeDeck.isSlipModeEnabled,
                                accentColor = palette.fxPurple,
                                tag = "center_slip_btn",
                                accessibilityLabel = "Slip mode",
                                onClick = { onToggleSlip(targetLoopDeck) },
                                minHeight = 24.dp,
                                minWidth = 24.dp,
                                fontSizeSp = 9,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            DjActionButton(
                                label = "KEY",
                                active = activeDeck.isKeyLockEnabled,
                                accentColor = palette.playGreen,
                                tag = "center_keylock_btn",
                                accessibilityLabel = "Key lock",
                                onClick = { onToggleKeyLock(targetLoopDeck) },
                                minHeight = 24.dp,
                                minWidth = 24.dp,
                                fontSizeSp = 9,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            DjActionButton(
                                label = "BRAKE",
                                active = activeDeck.isVinylBraking,
                                accentColor = palette.cueRed,
                                tag = "center_brake_btn",
                                accessibilityLabel = "Vinyl brake",
                                onClick = { onTriggerBrake(targetLoopDeck) },
                                minHeight = 24.dp,
                                minWidth = 24.dp,
                                fontSizeSp = 9,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }

                CenterBayMode.EQ_MIXER -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            ChannelKnobRack(
                                deck = leftDeck,
                                accent = leftAccent,
                                onEqHigh = { onEqHigh(leftDeck.deckId, it) },
                                onEqMid = { onEqMid(leftDeck.deckId, it) },
                                onEqLow = { onEqLow(leftDeck.deckId, it) },
                                onToggleKill = { onToggleEqKill(leftDeck.deckId, it) },
                                onFilter = { onFilter(leftDeck.deckId, it) },
                                onGain = { onGain(leftDeck.deckId, it) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )

                            val masterPlaying = deckA.isPlaying || deckB.isPlaying
                            val masterGain = (
                                (if (deckA.isPlaying) deckA.volume else 0f) +
                                    (if (deckB.isPlaying) deckB.volume else 0f)
                                ).coerceAtMost(1f) * mixer.masterVolume

                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(0xFF0A0D12))
                                    .border(1.dp, Color(0xFF232934), RoundedCornerShape(7.dp))
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    VuMeterBar(
                                        isPlaying = leftDeck.isPlaying,
                                        channelGain = leftDeck.volume * leftDeck.gain,
                                        label = leftDeck.deckId.label,
                                        meterWidth = 7.dp,
                                        ledWidth = 5.dp,
                                        modifier = Modifier.fillMaxHeight()
                                    )
                                    VuMeterBar(
                                        isPlaying = masterPlaying,
                                        channelGain = masterGain,
                                        label = "M",
                                        meterWidth = 7.dp,
                                        ledWidth = 5.dp,
                                        modifier = Modifier.fillMaxHeight()
                                    )
                                    VuMeterBar(
                                        isPlaying = rightDeck.isPlaying,
                                        channelGain = rightDeck.volume * rightDeck.gain,
                                        label = rightDeck.deckId.label,
                                        meterWidth = 7.dp,
                                        ledWidth = 5.dp,
                                        modifier = Modifier.fillMaxHeight()
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    DjActionButton(
                                        label = "PFL",
                                        active = leftDeck.isPflActive,
                                        accentColor = leftAccent,
                                        tag = "center_pfl_${leftDeck.deckId.label.lowercase()}",
                                        accessibilityLabel = "PFL Deck ${leftDeck.deckId.label}",
                                        onClick = { onTogglePfl(leftDeck.deckId) },
                                        minHeight = 20.dp,
                                        minWidth = 22.dp,
                                        fontSizeSp = 7
                                    )
                                    DjActionButton(
                                        label = "PFL",
                                        active = rightDeck.isPflActive,
                                        accentColor = rightAccent,
                                        tag = "center_pfl_${rightDeck.deckId.label.lowercase()}",
                                        accessibilityLabel = "PFL Deck ${rightDeck.deckId.label}",
                                        onClick = { onTogglePfl(rightDeck.deckId) },
                                        minHeight = 20.dp,
                                        minWidth = 22.dp,
                                        fontSizeSp = 7
                                    )
                                }
                            }

                            ChannelKnobRack(
                                deck = rightDeck,
                                accent = rightAccent,
                                onEqHigh = { onEqHigh(rightDeck.deckId, it) },
                                onEqMid = { onEqMid(rightDeck.deckId, it) },
                                onEqLow = { onEqLow(rightDeck.deckId, it) },
                                onToggleKill = { onToggleEqKill(rightDeck.deckId, it) },
                                onFilter = { onFilter(rightDeck.deckId, it) },
                                onGain = { onGain(rightDeck.deckId, it) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }

                        MasterGainBar(
                            masterVolume = mixer.masterVolume,
                            onMasterVolume = onMasterVolume
                        )
                    }
                }

                CenterBayMode.FX_CROSSOVER -> {
                    val isCrossover = mixer.channelMode == MixerChannelMode.CROSSOVER
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                MixerChannelMode.FX to "FX PAD",
                                MixerChannelMode.CROSSOVER to "3-BAND X-OVR"
                            ).forEach { (m, label) ->
                                val selected = if (isCrossover) m == MixerChannelMode.CROSSOVER else m == MixerChannelMode.FX
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (selected) Color(0xFFFF9F1C) else Color(0xFF171B24))
                                        .border(1.dp, if (selected) Color(0xFFFFC107) else Color(0xFF2B3240), RoundedCornerShape(5.dp))
                                        .clickable { onSelectChannelMode(m) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color(0xFF0A0D12) else palette.textPrimary,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                            }
                        }

                        if (!isCrossover) {
                            FxBayPanel(
                                mixer = mixer,
                                onToggleEffect = onToggleEffect,
                                onSelectEffect = onSelectEffect,
                                onSelectEffectStemTarget = onSelectEffectStemTarget,
                                onEffectXy = onEffectXy,
                                onEffectBeatSync = onEffectBeatSync,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            CrossoverPanel(
                                deckA = leftDeck,
                                deckB = rightDeck,
                                leftAccent = leftAccent,
                                rightAccent = rightAccent,
                                mixer = mixer,
                                onCrossoverMode = onCrossoverMode,
                                onLowHz = onCrossoverLowHz,
                                onHighHz = onCrossoverHighHz,
                                onVolume = onVolume,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterModeIconPill(
    mode: CenterBayMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeOrange = Color(0xFFFF9F1C)
    val iconColor = if (selected) Color(0xFF0B0E14) else Color(0xFFC2C9D6)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) {
                    Brush.verticalGradient(colors = listOf(Color(0xFFFFB347), activeOrange))
                } else {
                    Brush.verticalGradient(colors = listOf(Color(0xFF1B202B), Color(0xFF12161E)))
                }
            )
            .border(
                1.dp,
                if (selected) Color(0xFFFFC107) else Color(0xFF2D3544),
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .testTag("center_mode_${mode.name.lowercase()}")
            .semantics { contentDescription = "Center bay mode ${mode.label}" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val w = size.width
            val h = size.height
            when (mode) {
                CenterBayMode.WAVEFORMS -> {
                    val heights = listOf(0.35f, 0.72f, 1.0f, 0.60f, 0.85f, 0.40f)
                    val barW = w / (heights.size * 1.8f)
                    val step = w / heights.size
                    heights.forEachIndexed { idx, frac ->
                        val bh = h * frac
                        drawRoundRect(
                            color = iconColor,
                            topLeft = Offset(idx * step + (step - barW) / 2f, (h - bh) / 2f),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }
                CenterBayMode.LOOP_TOOLS -> {
                    val strokeW = 1.8.dp.toPx()
                    drawArc(
                        color = iconColor,
                        startAngle = 35f,
                        sweepAngle = 290f,
                        useCenter = false,
                        topLeft = Offset(w * 0.14f, h * 0.14f),
                        size = Size(w * 0.72f, h * 0.72f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = iconColor,
                        radius = 2.dp.toPx(),
                        center = Offset(w * 0.82f, h * 0.5f)
                    )
                }
                CenterBayMode.EQ_MIXER -> {
                    val positions = listOf(0.22f, 0.50f, 0.78f)
                    val knobYs = listOf(0.34f, 0.68f, 0.45f)
                    positions.forEachIndexed { idx, px ->
                        drawLine(
                            color = iconColor.copy(alpha = 0.75f),
                            start = Offset(w * px, h * 0.10f),
                            end = Offset(w * px, h * 0.90f),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = iconColor,
                            radius = 2.4.dp.toPx(),
                            center = Offset(w * px, h * knobYs[idx])
                        )
                    }
                }
                CenterBayMode.FX_CROSSOVER -> {
                    drawCircle(
                        color = iconColor.copy(alpha = 0.45f),
                        radius = w * 0.36f,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                    drawCircle(
                        color = iconColor,
                        radius = 2.4.dp.toPx(),
                        center = Offset(w * 0.36f, h * 0.5f)
                    )
                    drawCircle(
                        color = iconColor,
                        radius = 2.4.dp.toPx(),
                        center = Offset(w * 0.64f, h * 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun NudgeMiniButton(
    symbol: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 22.dp, height = 20.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1A1F29))
            .border(1.dp, Color(0xFF333B4C), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = Color.White,
            fontSize = 11.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MasterGainBar(
    masterVolume: Float,
    onMasterVolume: (Float) -> Unit
) {
    val palette = LocalVdjPalette.current
    var barWidthPx by remember { mutableIntStateOf(1) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "MST",
            color = palette.textSecondary,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = JetBrainsMonoFontFamily
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(16.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .testTag("mixer_master_volume")
                .semantics {
                    contentDescription = "Master output volume ${(masterVolume * 100).toInt()} percent"
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { onMasterVolume(0.85f) },
                        onTap = { offset ->
                            onMasterVolume((offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f))
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onMasterVolume((change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val h = size.height
                val w = size.width
                if (w <= 2f || h <= 2f) return@Canvas
                val barH = 4.dp.toPx()
                val topY = (h - barH) / 2f
                drawRoundRect(
                    color = palette.surfaceElevated,
                    topLeft = Offset(0f, topY),
                    size = Size(w, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                )
                val fillW = (w * masterVolume.coerceIn(0f, 1f)).coerceAtLeast(1f)
                drawRoundRect(
                    color = palette.playGreen,
                    topLeft = Offset(0f, topY),
                    size = Size(fillW, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                )
                drawCircle(
                    color = palette.textPrimary,
                    radius = 4.5.dp.toPx(),
                    center = Offset(fillW.coerceIn(4.5.dp.toPx(), w - 4.5.dp.toPx()), h / 2f)
                )
            }
        }
        Text(
            text = "${(masterVolume * 100).toInt()}%",
            color = palette.textPrimary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFontFamily
        )
    }
}

@Composable
private fun FxBayPanel(
    mixer: MixerState,
    onToggleEffect: () -> Unit,
    onSelectEffect: (EffectType) -> Unit,
    onSelectEffectStemTarget: (StemFxTarget) -> Unit,
    onEffectXy: (Float, Float, Boolean) -> Unit,
    onEffectBeatSync: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0A0D12))
            .border(1.dp, Color(0xFF252B37), RoundedCornerShape(8.dp))
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DjActionButton(
                label = if (mixer.effectActive) "FX ON" else "FX",
                active = mixer.effectActive,
                accentColor = Color(0xFFFF9F1C),
                tag = "fx_toggle_btn",
                accessibilityLabel = "Toggle ${mixer.selectedEffect.label} effect",
                onClick = onToggleEffect,
                fontSizeSp = 8,
                minHeight = 22.dp,
                minWidth = 30.dp,
                modifier = Modifier.weight(1.1f).fillMaxHeight()
            )
            EffectType.entries.forEach { fx ->
                val selected = mixer.selectedEffect == fx
                val shortFx = when (fx) {
                    EffectType.ECHO -> "ECHO"
                    EffectType.REVERB -> "REV"
                    EffectType.FLANGER -> "FLNG"
                    EffectType.FILTER_SWEEP -> "SWP"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (selected) palette.fxPurple.copy(alpha = 0.24f) else palette.surfaceElevated)
                        .border(1.dp, if (selected) palette.fxPurple else palette.border, RoundedCornerShape(5.dp))
                        .clickable { onSelectEffect(fx) }
                        .testTag("fx_select_${fx.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = shortFx,
                        color = if (selected) palette.fxPurple else palette.textSecondary,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StemFxTarget.entries.forEach { target ->
                val chosen = mixer.effectStemTarget == target
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (chosen) palette.deckA.copy(alpha = 0.22f) else palette.surfaceElevated)
                        .border(1.dp, if (chosen) palette.deckA else palette.border, RoundedCornerShape(4.dp))
                        .clickable { onSelectEffectStemTarget(target) }
                        .testTag("fx_target_${target.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = target.label,
                        color = if (chosen) palette.deckA else palette.textSecondary,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            listOf("1/4", "1/2", "1", "2").forEach { beat ->
                val active = mixer.effectBeatSync == beat
                Box(
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) palette.fxPurple.copy(alpha = 0.24f) else palette.surfaceElevated)
                        .border(1.dp, if (active) palette.fxPurple else palette.border, RoundedCornerShape(4.dp))
                        .clickable { onEffectBeatSync(beat) }
                        .testTag("fx_beat_$beat"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = beat,
                        color = if (active) palette.fxPurple else palette.textSecondary,
                        fontSize = 7.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            if (mixer.effectActive) palette.fxPurple.copy(alpha = 0.18f) else palette.surfaceElevated,
                            palette.surface
                        )
                    )
                )
                .border(
                    1.dp,
                    if (mixer.effectActive) palette.fxPurple else palette.border,
                    RoundedCornerShape(6.dp)
                )
                .testTag("fx_xy_pad")
                .semantics {
                    contentDescription = "XY Touch FX Pad"
                }
                .pointerInput(mixer.selectedEffect) {
                    detectTapGestures(
                        onPress = { offset ->
                            val nx = (offset.x / size.width).coerceIn(0f, 1f)
                            val ny = (1f - offset.y / size.height).coerceIn(0f, 1f)
                            onEffectXy(nx, ny, true)
                            tryAwaitRelease()
                        }
                    )
                }
                .pointerInput(mixer.selectedEffect) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val nx = (offset.x / size.width).coerceIn(0f, 1f)
                            val ny = (1f - offset.y / size.height).coerceIn(0f, 1f)
                            onEffectXy(nx, ny, true)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                            val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                            onEffectXy(nx, ny, true)
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                if (size.width <= 2f || size.height <= 2f) return@Canvas
                val px = size.width * mixer.effectParamX
                val py = size.height * (1f - mixer.effectWetDry)
                drawLine(
                    color = palette.fxPurple.copy(alpha = 0.32f),
                    start = Offset(px, 0f),
                    end = Offset(px, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = palette.fxPurple.copy(alpha = 0.32f),
                    start = Offset(0f, py),
                    end = Offset(size.width, py),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = (if (mixer.effectActive) palette.fxPurple else palette.textSecondary).copy(alpha = 0.28f),
                    radius = 12.dp.toPx(),
                    center = Offset(px, py)
                )
                drawCircle(
                    color = if (mixer.effectActive) palette.fxPurple else palette.textSecondary,
                    radius = 5.dp.toPx(),
                    center = Offset(px, py)
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${mixer.selectedEffect.label.uppercase()} • ${mixer.effectStemTarget.label}",
                    color = palette.textPrimary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Text(
                    text = "WET ${(mixer.effectWetDry * 100).toInt()}%",
                    color = palette.fxPurple,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
    }
}

@Composable
private fun CrossoverPanel(
    deckA: DeckState,
    deckB: DeckState,
    leftAccent: Color,
    rightAccent: Color,
    mixer: MixerState,
    onCrossoverMode: (CrossoverMode) -> Unit,
    onLowHz: (Float) -> Unit,
    onHighHz: (Float) -> Unit,
    onVolume: (DeckId, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val lowNorm = ((mixer.crossoverLowHz - 70f) / (650f - 70f)).coerceIn(0f, 1f)
    val highNorm = ((mixer.crossoverHighHz - 1400f) / (8000f - 1400f)).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            CrossoverMode.entries.forEach { mode ->
                val selected = mixer.crossoverMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (selected) palette.warningAmber.copy(alpha = 0.25f) else palette.surfaceElevated)
                        .border(1.dp, if (selected) palette.warningAmber else palette.border, RoundedCornerShape(5.dp))
                        .clickable { onCrossoverMode(mode) }
                        .testTag("xover_mode_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = if (selected) palette.warningAmber else palette.textSecondary,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val knobSize = ((maxHeight - 20.dp) / 2f).coerceIn(16.dp, 24.dp)
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VerticalFader(
                    value = deckA.volume,
                    onValueChange = { onVolume(deckA.deckId, it) },
                    accentColor = leftAccent,
                    label = "CH ${deckA.deckId.label}",
                    valueText = "${(deckA.volume * 100).toInt()}%",
                    tag = "xover_vol_left",
                    accessibilityLabel = "Channel ${deckA.deckId.label} volume",
                    defaultValue = 0.85f,
                    faderWidth = 30.dp,
                    modifier = Modifier.fillMaxHeight()
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    RotaryKnob(
                        value = lowNorm,
                        onValueChange = { norm -> onLowHz(70f + norm * (650f - 70f)) },
                        label = "${mixer.crossoverLowHz.toInt()}Hz",
                        accentColor = palette.playGreen,
                        tag = "xover_low_hz_knob",
                        accessibilityLabel = "Low-Mid crossover frequency",
                        knobSize = knobSize,
                        defaultValue = 0.31f,
                        bipolar = false
                    )
                    RotaryKnob(
                        value = highNorm,
                        onValueChange = { norm -> onHighHz(1400f + norm * (8000f - 1400f)) },
                        label = String.format(Locale.US, "%.1fk", mixer.crossoverHighHz / 1000f),
                        accentColor = palette.deckA,
                        tag = "xover_high_hz_knob",
                        accessibilityLabel = "Mid-High crossover frequency",
                        knobSize = knobSize,
                        defaultValue = 0.27f,
                        bipolar = false
                    )
                }
                VerticalFader(
                    value = deckB.volume,
                    onValueChange = { onVolume(deckB.deckId, it) },
                    accentColor = rightAccent,
                    label = "CH ${deckB.deckId.label}",
                    valueText = "${(deckB.volume * 100).toInt()}%",
                    tag = "xover_vol_right",
                    accessibilityLabel = "Channel ${deckB.deckId.label} volume",
                    defaultValue = 0.85f,
                    faderWidth = 30.dp,
                    modifier = Modifier.fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun ChannelKnobRack(
    deck: DeckState,
    accent: Color,
    onEqHigh: (Float) -> Unit,
    onEqMid: (Float) -> Unit,
    onEqLow: (Float) -> Unit,
    onToggleKill: (String) -> Unit,
    onFilter: (Float) -> Unit,
    onGain: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val tagPrefix = "ch_${deck.deckId.label.lowercase()}"

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF0A0D12))
            .border(1.dp, Color(0xFF232934), RoundedCornerShape(7.dp))
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "CH ${deck.deckId.label}",
            color = accent,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = JetBrainsMonoFontFamily,
            maxLines = 1
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val knobSize = ((maxHeight - 28.dp) / 3f).coerceIn(15.dp, 24.dp)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        value = deck.eqHigh,
                        onValueChange = onEqHigh,
                        label = "HI",
                        accentColor = accent,
                        tag = "${tagPrefix}_eq_high",
                        accessibilityLabel = "Channel ${deck.deckId.label} EQ high",
                        knobSize = knobSize,
                        defaultValue = 0.5f,
                        isKilled = deck.eqHighKill,
                        onToggleKill = { onToggleKill("high") }
                    )
                    RotaryKnob(
                        value = deck.eqMid,
                        onValueChange = onEqMid,
                        label = "MID",
                        accentColor = accent,
                        tag = "${tagPrefix}_eq_mid",
                        accessibilityLabel = "Channel ${deck.deckId.label} EQ mid",
                        knobSize = knobSize,
                        defaultValue = 0.5f,
                        isKilled = deck.eqMidKill,
                        onToggleKill = { onToggleKill("mid") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        value = deck.eqLow,
                        onValueChange = onEqLow,
                        label = "LOW",
                        accentColor = accent,
                        tag = "${tagPrefix}_eq_low",
                        accessibilityLabel = "Channel ${deck.deckId.label} EQ low",
                        knobSize = knobSize,
                        defaultValue = 0.5f,
                        isKilled = deck.eqLowKill,
                        onToggleKill = { onToggleKill("low") }
                    )
                    RotaryKnob(
                        value = deck.gain,
                        onValueChange = onGain,
                        label = "GAIN",
                        accentColor = accent,
                        tag = "${tagPrefix}_gain",
                        accessibilityLabel = "Channel ${deck.deckId.label} gain",
                        knobSize = knobSize,
                        defaultValue = 0.5f
                    )
                }
                RotaryKnob(
                    value = deck.filter,
                    onValueChange = onFilter,
                    label = when {
                        deck.filter < 0.45f -> "LPF"
                        deck.filter > 0.55f -> "HPF"
                        else -> "FLT"
                    },
                    accentColor = palette.warningAmber,
                    tag = "${tagPrefix}_filter",
                    accessibilityLabel = "Channel ${deck.deckId.label} filter",
                    knobSize = (knobSize + 2.dp).coerceAtMost(25.dp),
                    defaultValue = 0.5f
                )
            }
        }
    }
}
