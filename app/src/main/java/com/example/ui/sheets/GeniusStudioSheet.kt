package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.EnergyFlowTarget
import com.example.audio.GeniusRecommendation
import com.example.audio.MorphTransitionStyle
import com.example.audio.StepGatePreset
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.GeniusStudioState
import com.example.ui.components.DjActionButton
import com.example.ui.components.HorizontalScrollWithArrows
import com.example.ui.components.LazyColumnScrollArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily

enum class GeniusStudioTab(val label: String) {
    MORPH("MORPH DJ"),
    HARMONIC("HARMONIC GENIUS"),
    GATE_MIC("GATE & MIC")
}

@Composable
fun GeniusStudioSheet(
    deckA: DeckState,
    deckB: DeckState,
    geniusState: GeniusStudioState,
    recommendations: List<GeniusRecommendation>,
    onSetMorphStyle: (MorphTransitionStyle) -> Unit,
    onSetMorphFromDeck: (DeckId) -> Unit,
    onLaunchMorph: () -> Unit,
    onCancelMorph: () -> Unit,
    onTriggerVinylBrake: (DeckId) -> Unit,
    onSelectEnergyTarget: (EnergyFlowTarget) -> Unit,
    onLoadGeniusTrack: (GeniusRecommendation, DeckId, Boolean) -> Unit,
    onSetStepGate: (DeckId, StepGatePreset) -> Unit,
    onToggleCustomGateStep: (DeckId, Int) -> Unit,
    onSetStepGateDepth: (DeckId, Float) -> Unit,
    onToggleClubMic: () -> Unit,
    onToggleMicAutoDuck: () -> Unit,
    onSetMicGain: (Float) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current
    var activeTab by rememberSaveable { mutableStateOf(GeniusStudioTab.MORPH) }
    var gateSelectedDeck by rememberSaveable { mutableStateOf(DeckId.A) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .padding(10.dp)
            .testTag("genius_studio_sheet"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Row: Title + Tabs + EXIT
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MARQUEZ GENIUS & PERFORMANCE ENGINE",
                    color = palette.fxPurple,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = SpaceGroteskFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Autonomous Stem Morph • Harmonic Solver • BPM Step-Gate • Live Auto-Duck Mic",
                    color = palette.textSecondary,
                    fontSize = 9.sp,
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
                tagPrefix = "genius_header",
                modifier = Modifier.weight(1.35f)
            ) {
                GeniusStudioTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    StudioHardwareButton(
                        label = tab.label,
                        tone = if (selected) StudioTone.PURPLE else StudioTone.NEUTRAL,
                        minHeight = 36.dp,
                        fontSizeSp = 9,
                        tag = "genius_tab_${tab.name.lowercase()}",
                        onClick = { activeTab = tab }
                    )
                }

                StudioHardwareButton(
                    label = "EXIT ✕",
                    tone = StudioTone.DANGER,
                    minHeight = 36.dp,
                    fontSizeSp = 9,
                    tag = "genius_close_btn",
                    onClick = onClose
                )
            }
        }

        when (activeTab) {
            GeniusStudioTab.MORPH -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left: Transition Style Choreography Selector
                    Column(
                        modifier = Modifier
                            .weight(1.35f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.background.copy(alpha = 0.72f))
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PHRASE-SYNCED STEM MORPH",
                                color = palette.deckA,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                DeckId.entries.forEach { d ->
                                    val isFrom = geniusState.morphFromDeck == d
                                    val accent = if (d == DeckId.A) palette.deckA else palette.deckB
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minHeight = 28.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (isFrom) accent else palette.surfaceElevated)
                                            .border(1.dp, if (isFrom) accent else palette.border, RoundedCornerShape(5.dp))
                                            .clickable { onSetMorphFromDeck(d) }
                                            .padding(horizontal = 8.dp)
                                            .testTag("morph_from_${d.label.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (d == DeckId.A) "A ➔ B" else "B ➔ A",
                                            color = if (isFrom) palette.background else palette.textPrimary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    }
                                }
                            }
                        }

                        MorphTransitionStyle.entries.forEach { style ->
                            val selected = geniusState.morphStyle == style
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (selected) palette.fxPurple.copy(alpha = 0.22f)
                                        else palette.surfaceElevated.copy(alpha = 0.7f)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) palette.fxPurple else palette.border,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable { onSetMorphStyle(style) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("morph_style_${style.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.label,
                                        color = if (selected) palette.fxPurple else palette.textPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                    Text(
                                        text = style.subtitle,
                                        color = palette.textSecondary,
                                        fontSize = 8.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Right: Live Launchpad + Vinyl Motor Brake Deck Triggers
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.background.copy(alpha = 0.72f))
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (geniusState.morphActive) "AUTOPILOT MORPH ENGAGED" else "ONE-TAP TRANSITION STATUS",
                                color = if (geniusState.morphActive) palette.playGreen else palette.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Text(
                                text = geniusState.morphStatusText,
                                color = palette.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            LinearProgressIndicator(
                                progress = { geniusState.morphProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (geniusState.morphActive) palette.playGreen else palette.fxPurple,
                                trackColor = palette.surfaceElevated
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudioHardwareButton(
                                label = if (geniusState.morphActive) "STOP MORPH" else "LAUNCH MORPH MIX",
                                tone = if (geniusState.morphActive) StudioTone.DANGER else StudioTone.SUCCESS,
                                minHeight = 48.dp,
                                fontSizeSp = 10,
                                tag = if (geniusState.morphActive) "genius_stop_morph_btn" else "genius_launch_morph_btn",
                                onClick = { if (geniusState.morphActive) onCancelMorph() else onLaunchMorph() },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "TURNTABLE VINYL MOTOR BRAKE",
                                color = palette.warningAmber,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DjActionButton(
                                    label = if (deckA.isVinylBraking) "BRAKING A..." else "VINYL BRAKE A",
                                    active = deckA.isVinylBraking,
                                    accentColor = palette.deckA,
                                    tag = "genius_brake_a_btn",
                                    accessibilityLabel = "Trigger realistic vinyl motor spin-down brake on Deck A",
                                    onClick = { onTriggerVinylBrake(DeckId.A) },
                                    fontSizeSp = 9,
                                    minHeight = 40.dp,
                                    showLedStrip = true,
                                    modifier = Modifier.weight(1f)
                                )
                                DjActionButton(
                                    label = if (deckB.isVinylBraking) "BRAKING B..." else "VINYL BRAKE B",
                                    active = deckB.isVinylBraking,
                                    accentColor = palette.deckB,
                                    tag = "genius_brake_b_btn",
                                    accessibilityLabel = "Trigger realistic vinyl motor spin-down brake on Deck B",
                                    onClick = { onTriggerVinylBrake(DeckId.B) },
                                    fontSizeSp = 9,
                                    minHeight = 40.dp,
                                    showLedStrip = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            GeniusStudioTab.HARMONIC -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SET ENERGY FLOW:",
                            color = palette.textSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        EnergyFlowTarget.entries.forEach { target ->
                            val selected = geniusState.energyTarget == target
                            Box(
                                modifier = Modifier
                                    .sizeIn(minHeight = 32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) palette.playGreen else palette.background)
                                    .border(1.dp, if (selected) palette.playGreen else palette.border, RoundedCornerShape(6.dp))
                                    .clickable { onSelectEnergyTarget(target) }
                                    .padding(horizontal = 10.dp)
                                    .testTag("genius_energy_${target.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = target.label,
                                    color = if (selected) palette.background else palette.textPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                        }
                    }

                    if (recommendations.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.background.copy(alpha = 0.6f))
                                .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Scan or add tracks in FILES / CRATES to unlock live Harmonic Genius recommendations.",
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    } else {
                        val recListState = rememberLazyListState()
                        LazyColumnScrollArrows(
                            listState = recListState,
                            accentColor = palette.playGreen,
                            tagPrefix = "genius_rec",
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            LazyColumn(
                                state = recListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("genius_recommendations_list"),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                items(recommendations, key = { it.track.id }) { rec ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(palette.background.copy(alpha = 0.8f))
                                        .border(1.dp, palette.border, RoundedCornerShape(7.dp))
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minWidth = 42.dp, minHeight = 34.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                when {
                                                    rec.score >= 82 -> palette.playGreen.copy(alpha = 0.24f)
                                                    rec.score >= 65 -> palette.warningAmber.copy(alpha = 0.24f)
                                                    else -> palette.surfaceElevated
                                                }
                                            )
                                            .border(
                                                1.dp,
                                                when {
                                                    rec.score >= 82 -> palette.playGreen
                                                    rec.score >= 65 -> palette.warningAmber
                                                    else -> palette.border
                                                },
                                                RoundedCornerShape(6.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${rec.score}%",
                                            color = palette.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rec.track.title,
                                            color = palette.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${rec.track.artist} • ${rec.track.musicalKey} • ${rec.matchSummary}",
                                            color = palette.textSecondary,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    val shiftBadge = if (rec.optimalKeyShiftSemitones != 0) {
                                        val s = rec.optimalKeyShiftSemitones
                                        if (s > 0) "HARM +$s ->" else "HARM $s ->"
                                    } else "LOAD ->"

                                    DjActionButton(
                                        label = "$shiftBadge A",
                                        active = false,
                                        accentColor = palette.deckA,
                                        tag = "genius_load_a_${rec.track.id}",
                                        accessibilityLabel = "Harmonize and load ${rec.track.title} to Deck A",
                                        onClick = { onLoadGeniusTrack(rec, DeckId.A, true) },
                                        fontSizeSp = 9,
                                        minHeight = 36.dp,
                                        minWidth = 64.dp
                                    )
                                    DjActionButton(
                                        label = "$shiftBadge B",
                                        active = false,
                                        accentColor = palette.deckB,
                                        tag = "genius_load_b_${rec.track.id}",
                                        accessibilityLabel = "Harmonize and load ${rec.track.title} to Deck B",
                                        onClick = { onLoadGeniusTrack(rec, DeckId.B, true) },
                                        fontSizeSp = 9,
                                        minHeight = 36.dp,
                                        minWidth = 64.dp
                                    )
                                }
                            }
                        }
                        }
                    }
                }
            }

            GeniusStudioTab.GATE_MIC -> {
                val activeGateDeck = if (gateSelectedDeck == DeckId.A) deckA else deckB
                val deckAccent = if (gateSelectedDeck == DeckId.A) palette.deckA else palette.deckB

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left: Real-Time BPM Step-Gate Sequencer DSP
                    Column(
                        modifier = Modifier
                            .weight(1.3f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.background.copy(alpha = 0.72f))
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BPM STEP-GATE CHOPPER",
                                color = deckAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                DeckId.entries.forEach { d ->
                                    val selected = gateSelectedDeck == d
                                    val color = if (d == DeckId.A) palette.deckA else palette.deckB
                                    Box(
                                        modifier = Modifier
                                            .sizeIn(minHeight = 28.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (selected) color else palette.surfaceElevated)
                                            .border(1.dp, if (selected) color else palette.border, RoundedCornerShape(5.dp))
                                            .clickable { gateSelectedDeck = d }
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "DECK ${d.label}",
                                            color = if (selected) palette.background else palette.textPrimary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    }
                                }
                            }
                        }

                        val presetScroll = rememberScrollState()
                        HorizontalScrollWithArrows(
                            scrollState = presetScroll,
                            accentColor = deckAccent,
                            arrowSize = 24.dp,
                            stepPx = 180f,
                            tagPrefix = "gate_presets",
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StepGatePreset.entries.forEach { preset ->
                                val selected = activeGateDeck.stepGatePreset == preset
                                StudioHardwareButton(
                                    label = preset.label,
                                    tone = if (selected) StudioTone.PRIMARY else StudioTone.NEUTRAL,
                                    accentColor = deckAccent,
                                    minHeight = 32.dp,
                                    fontSizeSp = 9,
                                    tag = "gate_preset_${preset.name.lowercase()}",
                                    onClick = { onSetStepGate(gateSelectedDeck, preset) }
                                )
                            }
                        }

                        Text(
                            text = "8-STEP RHYTHM GRID (TAP TO PROGRAM CUSTOM CHOP)",
                            color = palette.textSecondary,
                            fontSize = 8.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val steps = activeGateDeck.customGateSteps
                            for (i in 0 until 8) {
                                val isOn = (steps.getOrNull(i) ?: 1f) > 0.5f
                                val lit = activeGateDeck.stepGatePreset != StepGatePreset.OFF && isOn
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (lit) deckAccent.copy(alpha = 0.88f)
                                            else if (isOn) palette.surfaceElevated
                                            else palette.background
                                        )
                                        .border(
                                            1.dp,
                                            if (lit) deckAccent else palette.border,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { onToggleCustomGateStep(gateSelectedDeck, i) }
                                        .testTag("gate_step_${i + 1}")
                                        .semantics { contentDescription = "Gate step ${i + 1} ${if (isOn) "active" else "muted"}" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${i + 1}",
                                        color = if (lit) palette.background else palette.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "DEPTH ${(activeGateDeck.stepGateDepth * 100).toInt()}%",
                                color = palette.textSecondary,
                                fontSize = 9.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Slider(
                                value = activeGateDeck.stepGateDepth,
                                onValueChange = { onSetStepGateDepth(gateSelectedDeck, it) },
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = deckAccent,
                                    activeTrackColor = deckAccent,
                                    inactiveTrackColor = palette.border
                                )
                            )
                        }
                    }

                    // Right: Real Hardware Live Club Mic + Talkover Auto-Ducker
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.background.copy(alpha = 0.72f))
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LIVE CLUB MIC BOOTH",
                                    color = palette.playGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                                Text(
                                    text = when {
                                        geniusState.micIsDucking -> "DUCKING -9dB"
                                        geniusState.micEnabled -> "ON AIR"
                                        else -> "STANDBY"
                                    },
                                    color = when {
                                        geniusState.micIsDucking -> palette.warningAmber
                                        geniusState.micEnabled -> palette.playGreen
                                        else -> palette.textSecondary
                                    },
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }

                            LinearProgressIndicator(
                                progress = { geniusState.micLevel.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (geniusState.micLevel > 0.78f) palette.cueRed else palette.playGreen,
                                trackColor = palette.surfaceElevated
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "MIC GAIN ${(geniusState.micGain * 100).toInt()}%",
                                color = palette.textSecondary,
                                fontSize = 9.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Slider(
                                value = geniusState.micGain,
                                onValueChange = onSetMicGain,
                                valueRange = 0.2f..2.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.playGreen,
                                    activeTrackColor = palette.playGreen,
                                    inactiveTrackColor = palette.border
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DjActionButton(
                                label = if (geniusState.micEnabled) "MIC LIVE ON" else "ENABLE MIC",
                                active = geniusState.micEnabled,
                                accentColor = palette.playGreen,
                                tag = "genius_mic_toggle_btn",
                                accessibilityLabel = "Toggle Live Club Microphone Monitor",
                                onClick = onToggleClubMic,
                                fontSizeSp = 9,
                                minHeight = 44.dp,
                                showLedStrip = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            DjActionButton(
                                label = if (geniusState.micAutoDuck) "AUTO-DUCK ON" else "AUTO-DUCK OFF",
                                active = geniusState.micAutoDuck,
                                accentColor = palette.warningAmber,
                                tag = "genius_mic_duck_btn",
                                accessibilityLabel = "Toggle automatic music ducking when speaking into microphone",
                                onClick = onToggleMicAutoDuck,
                                fontSizeSp = 9,
                                minHeight = 44.dp,
                                showLedStrip = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
