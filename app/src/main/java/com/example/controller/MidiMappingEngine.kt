package com.example.controller

import com.example.model.ControllerMappingProfile
import com.example.model.DeckTarget
import com.example.model.MidiEventLog
import com.example.model.MidiMappingEntry
import com.example.model.VdjAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MidiLearnTarget(
    val action: VdjAction,
    val deckTarget: DeckTarget,
    val isRelative: Boolean = false
)

/**
 * Evaluates incoming MIDI messages against the active ControllerMappingProfile,
 * supports interactive MIDI Learn binding, and dispatches normalized values to VDJ Mobile.
 */
class MidiMappingEngine(
    private val onMappedAction: (entry: MidiMappingEntry, normalizedValue: Float, relativeDelta: Float) -> Unit,
    private val onLearnCompleted: (ControllerMappingProfile) -> Unit
) {
    private val _activeProfile = MutableStateFlow<ControllerMappingProfile?>(null)
    val activeProfile: StateFlow<ControllerMappingProfile?> = _activeProfile.asStateFlow()

    private val _learnTarget = MutableStateFlow<MidiLearnTarget?>(null)
    val learnTarget: StateFlow<MidiLearnTarget?> = _learnTarget.asStateFlow()

    private val _recentEvents = MutableStateFlow<List<MidiEventLog>>(emptyList())
    val recentEvents: StateFlow<List<MidiEventLog>> = _recentEvents.asStateFlow()

    fun setActiveProfile(profile: ControllerMappingProfile) {
        _activeProfile.value = profile
    }

    fun startMidiLearn(action: VdjAction, deckTarget: DeckTarget, isRelative: Boolean = false) {
        _learnTarget.value = MidiLearnTarget(action, deckTarget, isRelative)
    }

    fun cancelMidiLearn() {
        _learnTarget.value = null
    }

    fun processMidiMessage(msg: ParsedMidiMessage) {
        val currentLearn = _learnTarget.value
        val profile = _activeProfile.value

        if (currentLearn != null && profile != null) {
            val newEntry = MidiMappingEntry(
                id = "${msg.type.name}_${msg.channel}_${msg.data1}_${currentLearn.deckTarget.name}_${currentLearn.action.name}",
                messageType = msg.type,
                channel = msg.channel,
                data1 = msg.data1,
                action = currentLearn.action,
                deckTarget = currentLearn.deckTarget,
                isRelative = currentLearn.isRelative
            )
            val updatedEntries = profile.entries
                .filterNot { it.messageType == msg.type && it.channel == msg.channel && it.data1 == msg.data1 }
                .plus(newEntry)

            val updatedProfile = profile.copy(
                id = if (profile.isBuiltIn) "${profile.id}_custom" else profile.id,
                name = if (profile.isBuiltIn && !profile.name.endsWith("(Edited)")) "${profile.name} (Edited)" else profile.name,
                isBuiltIn = false,
                entries = updatedEntries
            )
            _activeProfile.value = updatedProfile
            _learnTarget.value = null
            onLearnCompleted(updatedProfile)
            recordLog(msg, "Learned -> ${currentLearn.deckTarget.label} ${currentLearn.action.label}")
            return
        }

        val match = profile?.entries?.firstOrNull { entry ->
            entry.messageType == msg.type &&
                entry.channel == msg.channel &&
                (entry.messageType == com.example.model.MidiMessageType.PITCH_BEND || entry.data1 == msg.data1)
        }

        if (match != null) {
            val normalized = when (msg.type) {
                com.example.model.MidiMessageType.PITCH_BEND -> {
                    val combined14Bit = (msg.data2 shl 7) or msg.data1
                    (combined14Bit / 16383f).coerceIn(0f, 1f)
                }
                else -> (msg.data2 / 127f).coerceIn(0f, 1f)
            }
            val relDelta = if (match.isRelative) {
                decodeRelativeMidi(msg.data2)
            } else {
                0f
            }
            onMappedAction(match, normalized, relDelta)
            recordLog(msg, "${match.deckTarget.label}: ${match.action.label}")
        } else {
            recordLog(msg, null)
        }
    }

    private fun decodeRelativeMidi(value: Int): Float {
        // Common DJ jog wheel encoding: 65..127 = CW (+1..+63), 1..63 = CCW (-1..-63) or 64-centered
        return when {
            value in 1..63 -> -value / 64f
            value in 65..127 -> (value - 64) / 64f
            else -> 0f
        }
    }

    private fun recordLog(msg: ParsedMidiMessage, mappedLabel: String?) {
        val log = MidiEventLog(
            timestampMillis = System.currentTimeMillis(),
            messageType = msg.type,
            channel = msg.channel,
            data1 = msg.data1,
            data2 = msg.data2,
            mappedActionLabel = mappedLabel
        )
        _recentEvents.value = (listOf(log) + _recentEvents.value).take(20)
    }
}
