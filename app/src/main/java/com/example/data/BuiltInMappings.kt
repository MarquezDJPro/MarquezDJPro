package com.example.data

import com.example.model.ControllerMappingProfile
import com.example.model.DeckTarget
import com.example.model.MidiMappingEntry
import com.example.model.MidiMessageType
import com.example.model.VdjAction

object BuiltInMappings {

    private fun entry(
        type: MidiMessageType,
        ch: Int,
        data1: Int,
        action: VdjAction,
        deck: DeckTarget,
        rel: Boolean = false
    ) = MidiMappingEntry(
        id = "${type.name}_${ch}_${data1}_${deck.name}_${action.name}",
        messageType = type,
        channel = ch,
        data1 = data1,
        action = action,
        deckTarget = deck,
        isRelative = rel
    )

    val pioneerDdj400 = ControllerMappingProfile(
        id = "pioneer_ddj_400",
        name = "Pioneer DDJ-400 / DDJ-FLX4",
        devicePattern = "DDJ-400|DDJ-FLX4|Pioneer",
        vendorId = 11160,
        productId = null,
        description = "Standard Pioneer 2-deck layout: transport, jog platters, 3-band EQ, filter, tempo, hot cues, and crossfader.",
        isBuiltIn = true,
        entries = listOf(
            // Deck A (Ch 0)
            entry(MidiMessageType.NOTE_ON, 0, 11, VdjAction.PLAY_PAUSE, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 12, VdjAction.CUE, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 88, VdjAction.SYNC, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 26, VdjAction.KEY_LOCK, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 16, VdjAction.LOOP_IN, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 17, VdjAction.LOOP_OUT, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 54, VdjAction.JOG_TOUCH, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 34, VdjAction.JOG_WHEEL, DeckTarget.DECK_A, rel = true),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 0, VdjAction.PITCH_FADER, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 19, VdjAction.VOLUME, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 4, VdjAction.GAIN, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 7, VdjAction.EQ_HIGH, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 11, VdjAction.EQ_MID, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 15, VdjAction.EQ_LOW, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 6, 23, VdjAction.FILTER, DeckTarget.DECK_A),
            // Deck A Hot Cues (Ch 7)
            entry(MidiMessageType.NOTE_ON, 7, 0, VdjAction.HOT_CUE_1, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 7, 1, VdjAction.HOT_CUE_2, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 7, 2, VdjAction.HOT_CUE_3, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 7, 3, VdjAction.HOT_CUE_4, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 7, 4, VdjAction.HOT_CUE_5, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 7, 5, VdjAction.HOT_CUE_6, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 7, 6, VdjAction.HOT_CUE_7, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 7, 7, VdjAction.HOT_CUE_8, DeckTarget.DECK_A),

            // Deck B (Ch 1)
            entry(MidiMessageType.NOTE_ON, 1, 11, VdjAction.PLAY_PAUSE, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 12, VdjAction.CUE, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 88, VdjAction.SYNC, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 26, VdjAction.KEY_LOCK, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 16, VdjAction.LOOP_IN, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 17, VdjAction.LOOP_OUT, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 54, VdjAction.JOG_TOUCH, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 34, VdjAction.JOG_WHEEL, DeckTarget.DECK_B, rel = true),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 0, VdjAction.PITCH_FADER, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 19, VdjAction.VOLUME, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 4, VdjAction.GAIN, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 7, VdjAction.EQ_HIGH, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 11, VdjAction.EQ_MID, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 15, VdjAction.EQ_LOW, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 6, 24, VdjAction.FILTER, DeckTarget.DECK_B),
            // Deck B Hot Cues (Ch 9)
            entry(MidiMessageType.NOTE_ON, 9, 0, VdjAction.HOT_CUE_1, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 9, 1, VdjAction.HOT_CUE_2, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 9, 2, VdjAction.HOT_CUE_3, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 9, 3, VdjAction.HOT_CUE_4, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 9, 4, VdjAction.HOT_CUE_5, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 9, 5, VdjAction.HOT_CUE_6, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 9, 6, VdjAction.HOT_CUE_7, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 9, 7, VdjAction.HOT_CUE_8, DeckTarget.DECK_B),

            // Mixer / Master (Ch 6)
            entry(MidiMessageType.CONTROL_CHANGE, 6, 31, VdjAction.CROSSFADER, DeckTarget.MASTER),
            entry(MidiMessageType.CONTROL_CHANGE, 6, 8, VdjAction.MASTER_VOLUME, DeckTarget.MASTER),
            entry(MidiMessageType.NOTE_ON, 6, 70, VdjAction.LOAD_TRACK, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 6, 71, VdjAction.LOAD_TRACK, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 6, 64, VdjAction.BROWSER_SCROLL_DOWN, DeckTarget.MASTER, rel = true)
        )
    )

    val numarkMixtrackProFx = ControllerMappingProfile(
        id = "numark_mixtrack_pro_fx",
        name = "Numark Mixtrack Pro FX",
        devicePattern = "Mixtrack|Numark",
        vendorId = 6353,
        productId = null,
        description = "Numark Mixtrack Pro FX / Platinum FX 2-deck controller mapping.",
        isBuiltIn = true,
        entries = listOf(
            entry(MidiMessageType.NOTE_ON, 0, 0, VdjAction.PLAY_PAUSE, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 1, VdjAction.CUE, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 2, VdjAction.SYNC, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 6, VdjAction.JOG_TOUCH, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 6, VdjAction.JOG_WHEEL, DeckTarget.DECK_A, rel = true),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 9, VdjAction.PITCH_FADER, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 28, VdjAction.VOLUME, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 23, VdjAction.EQ_HIGH, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 24, VdjAction.EQ_MID, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 25, VdjAction.EQ_LOW, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 26, VdjAction.FILTER, DeckTarget.DECK_A),

            entry(MidiMessageType.NOTE_ON, 1, 0, VdjAction.PLAY_PAUSE, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 1, VdjAction.CUE, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 2, VdjAction.SYNC, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 6, VdjAction.JOG_TOUCH, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 6, VdjAction.JOG_WHEEL, DeckTarget.DECK_B, rel = true),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 9, VdjAction.PITCH_FADER, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 28, VdjAction.VOLUME, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 23, VdjAction.EQ_HIGH, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 24, VdjAction.EQ_MID, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 25, VdjAction.EQ_LOW, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 26, VdjAction.FILTER, DeckTarget.DECK_B),

            entry(MidiMessageType.CONTROL_CHANGE, 15, 8, VdjAction.CROSSFADER, DeckTarget.MASTER),
            entry(MidiMessageType.CONTROL_CHANGE, 8, 4, VdjAction.FX_WET_DRY, DeckTarget.MASTER),
            entry(MidiMessageType.NOTE_ON, 8, 0, VdjAction.FX_TOGGLE, DeckTarget.MASTER)
        )
    )

    val herculesInpulse300 = ControllerMappingProfile(
        id = "hercules_inpulse_300",
        name = "Hercules DJControl Inpulse 300",
        devicePattern = "Inpulse|Hercules|DJControl",
        vendorId = 1768,
        productId = null,
        description = "Hercules Inpulse 200/300/500 standard MIDI mapping.",
        isBuiltIn = true,
        entries = listOf(
            entry(MidiMessageType.NOTE_ON, 1, 7, VdjAction.PLAY_PAUSE, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 1, 6, VdjAction.CUE, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 1, 5, VdjAction.SYNC, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 10, VdjAction.JOG_WHEEL, DeckTarget.DECK_A, rel = true),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 8, VdjAction.PITCH_FADER, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 0, VdjAction.VOLUME, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 4, VdjAction.EQ_HIGH, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 3, VdjAction.EQ_MID, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 2, VdjAction.EQ_LOW, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 1, VdjAction.FILTER, DeckTarget.DECK_A),

            entry(MidiMessageType.NOTE_ON, 2, 7, VdjAction.PLAY_PAUSE, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 2, 6, VdjAction.CUE, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 2, 5, VdjAction.SYNC, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 2, 10, VdjAction.JOG_WHEEL, DeckTarget.DECK_B, rel = true),
            entry(MidiMessageType.CONTROL_CHANGE, 2, 8, VdjAction.PITCH_FADER, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 2, 0, VdjAction.VOLUME, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 2, 4, VdjAction.EQ_HIGH, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 2, 3, VdjAction.EQ_MID, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 2, 2, VdjAction.EQ_LOW, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 2, 1, VdjAction.FILTER, DeckTarget.DECK_B),

            entry(MidiMessageType.CONTROL_CHANGE, 0, 0, VdjAction.CROSSFADER, DeckTarget.MASTER)
        )
    )

    val genericClassCompliant = ControllerMappingProfile(
        id = "generic_2deck_midi",
        name = "Generic Class-Compliant 2-Deck MIDI",
        devicePattern = ".*",
        vendorId = null,
        productId = null,
        description = "Universal starter mapping on MIDI Channel 1 (Deck A), Channel 2 (Deck B), and Channel 3 (Mixer). Ideal base for MIDI Learn.",
        isBuiltIn = true,
        entries = listOf(
            entry(MidiMessageType.NOTE_ON, 0, 36, VdjAction.PLAY_PAUSE, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 37, VdjAction.CUE, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 38, VdjAction.SYNC, DeckTarget.DECK_A),
            entry(MidiMessageType.NOTE_ON, 0, 39, VdjAction.LOOP_TOGGLE, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 1, VdjAction.VOLUME, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 2, VdjAction.PITCH_FADER, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 3, VdjAction.EQ_HIGH, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 4, VdjAction.EQ_MID, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 5, VdjAction.EQ_LOW, DeckTarget.DECK_A),
            entry(MidiMessageType.CONTROL_CHANGE, 0, 6, VdjAction.FILTER, DeckTarget.DECK_A),

            entry(MidiMessageType.NOTE_ON, 1, 36, VdjAction.PLAY_PAUSE, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 37, VdjAction.CUE, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 38, VdjAction.SYNC, DeckTarget.DECK_B),
            entry(MidiMessageType.NOTE_ON, 1, 39, VdjAction.LOOP_TOGGLE, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 1, VdjAction.VOLUME, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 2, VdjAction.PITCH_FADER, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 3, VdjAction.EQ_HIGH, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 4, VdjAction.EQ_MID, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 5, VdjAction.EQ_LOW, DeckTarget.DECK_B),
            entry(MidiMessageType.CONTROL_CHANGE, 1, 6, VdjAction.FILTER, DeckTarget.DECK_B),

            entry(MidiMessageType.CONTROL_CHANGE, 2, 7, VdjAction.CROSSFADER, DeckTarget.MASTER),
            entry(MidiMessageType.CONTROL_CHANGE, 2, 8, VdjAction.FX_WET_DRY, DeckTarget.MASTER)
        )
    )

    val all: List<ControllerMappingProfile> = listOf(
        pioneerDdj400,
        numarkMixtrackProFx,
        herculesInpulse300,
        genericClassCompliant
    )
}
