package com.example.ui.sheets

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.model.SamplerPadInfo
import com.example.ui.components.HorizontalScrollWithArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily

/**
 * Dedicated User Sampler Rack (completely isolated from Center Mixer knobs).
 * All 8 slots begin empty so the DJ can assign their own audio files from the
 * custom in-app File Browser—zero built-in SFX clutter.
 */
@Composable
fun SamplerSheet(
    samplerPads: List<SamplerPadInfo>,
    samplerVolume: Float,
    isTestingAudio: Boolean = false,
    onToggleTestAudio: () -> Unit = {},
    onSamplerVolumeChange: (Float) -> Unit,
    onTriggerPad: (Int) -> Unit,
    onPickAudioForSlot: (Int) -> Unit,
    onPickSystemAudioForSlot: (Int) -> Unit = {},
    onClearSlot: (Int) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current
    val toolbarScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .padding(12.dp)
            .testTag("user_sampler_sheet"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + Volume + Add SFX + Arrow Nav Toolbar + Exit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(0.85f)) {
                Text(
                    text = "CUSTOM AUDIO SAMPLER",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = SpaceGroteskFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Empty by default — run ▶ TEST AUDIO first, then + ADD SFX",
                    color = palette.fxPurple,
                    fontSize = 9.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalScrollWithArrows(
                scrollState = toolbarScroll,
                accentColor = palette.fxPurple,
                tagPrefix = "sampler_toolbar",
                modifier = Modifier.weight(1.35f)
            ) {
                StudioHardwareButton(
                    label = if (isTestingAudio) "■ STOP TEST" else "▶ TEST AUDIO",
                    tone = if (isTestingAudio) StudioTone.DANGER_RED else StudioTone.PLAY_GREEN,
                    active = isTestingAudio,
                    minHeight = 38.dp,
                    fontSizeSp = 9,
                    tag = "sampler_test_audio_btn",
                    onClick = onToggleTestAudio
                )

                val nextEmptySlot = samplerPads.firstOrNull { !it.isLoaded }?.slot ?: 1
                StudioHardwareButton(
                    label = "+ ADD SFX",
                    tone = StudioTone.PRIMARY_CYAN,
                    active = true,
                    minHeight = 38.dp,
                    fontSizeSp = 9,
                    tag = "sampler_add_next_sfx_btn",
                    onClick = { onPickAudioForSlot(nextEmptySlot) }
                )

                StudioHardwareButton(
                    label = "+ PICK FILE",
                    tone = StudioTone.ACTION_MAGENTA,
                    minHeight = 38.dp,
                    fontSizeSp = 9,
                    tag = "sampler_add_file_btn",
                    onClick = { onPickSystemAudioForSlot(nextEmptySlot) }
                )

                Text(
                    text = "VOL ${(samplerVolume * 100).toInt()}%",
                    color = palette.deckA,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Slider(
                    value = samplerVolume,
                    onValueChange = onSamplerVolumeChange,
                    modifier = Modifier.width(76.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.fxPurple,
                        activeTrackColor = palette.fxPurple
                    )
                )
                StudioHardwareButton(
                    label = "EXIT",
                    tone = StudioTone.DANGER_RED,
                    active = true,
                    minHeight = 38.dp,
                    fontSizeSp = 10,
                    tag = "sampler_close_btn",
                    onClick = onClose
                )
            }
        }

        // Spacious 4 x 2 Custom Audio Pads Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (row in 0..1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0..3) {
                        val slot = row * 4 + col + 1
                        val pad = samplerPads.getOrNull(slot - 1) ?: SamplerPadInfo(slot = slot)
                        SamplerSlotCard(
                            pad = pad,
                            isTestingAudio = isTestingAudio,
                            onTestAudio = onToggleTestAudio,
                            onTrigger = {
                                if (pad.isLoaded) onTriggerPad(slot) else onPickAudioForSlot(slot)
                            },
                            onAssign = { onPickAudioForSlot(slot) },
                            onClear = { onClearSlot(slot) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SamplerSlotCard(
    pad: SamplerPadInfo,
    isTestingAudio: Boolean,
    onTestAudio: () -> Unit,
    onTrigger: () -> Unit,
    onAssign: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val borderColor = when {
        pad.isPlaying -> palette.playGreen
        pad.isLoaded -> palette.fxPurple
        else -> palette.border
    }
    val bgColor = when {
        pad.isPlaying -> palette.playGreen.copy(alpha = 0.28f)
        pad.isLoaded -> palette.fxPurple.copy(alpha = 0.14f)
        else -> palette.background
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(if (pad.isLoaded) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onTrigger)
            .padding(7.dp)
            .testTag("sampler_slot_${pad.slot}")
            .semantics {
                contentDescription = if (pad.isLoaded) {
                    "Sampler slot ${pad.slot}: ${pad.name}. Tap to trigger."
                } else {
                    "Sampler slot ${pad.slot} empty. Tap Add SFX to load your audio."
                }
            },
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SLOT ${pad.slot}",
                color = if (pad.isLoaded) palette.fxPurple else palette.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily
            )
            if (pad.isLoaded) {
                Text(
                    text = if (pad.isPlaying) "PLAYING" else "READY",
                    color = if (pad.isPlaying) palette.playGreen else palette.textSecondary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }

        Text(
            text = if (pad.isLoaded) pad.name else "EMPTY PAD",
            color = if (pad.isLoaded) palette.textPrimary else palette.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (pad.isLoaded) {
                StudioHardwareButton(
                    label = "SWAP",
                    tone = StudioTone.PRIMARY_CYAN,
                    minHeight = 32.dp,
                    fontSizeSp = 9,
                    tag = "sampler_change_${pad.slot}",
                    onClick = onAssign,
                    modifier = Modifier.weight(1f)
                )
                StudioHardwareButton(
                    label = "CLR",
                    tone = StudioTone.DANGER_RED,
                    minWidth = 44.dp,
                    minHeight = 32.dp,
                    fontSizeSp = 9,
                    tag = "sampler_clear_${pad.slot}",
                    onClick = onClear
                )
            } else {
                StudioHardwareButton(
                    label = if (isTestingAudio) "■ STOP" else "TEST",
                    tone = if (isTestingAudio) StudioTone.DANGER_RED else StudioTone.PLAY_GREEN,
                    active = isTestingAudio,
                    minWidth = 46.dp,
                    minHeight = 32.dp,
                    fontSizeSp = 8,
                    horizontalPadding = 5.dp,
                    tag = "sampler_test_slot_${pad.slot}",
                    onClick = onTestAudio
                )
                StudioHardwareButton(
                    label = "+ ADD SFX",
                    tone = StudioTone.PRIMARY_CYAN,
                    minHeight = 32.dp,
                    fontSizeSp = 9,
                    horizontalPadding = 4.dp,
                    tag = "sampler_add_sfx_${pad.slot}",
                    onClick = onAssign,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
