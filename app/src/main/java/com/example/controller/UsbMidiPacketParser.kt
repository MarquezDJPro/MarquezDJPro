package com.example.controller

import com.example.model.MidiMessageType

data class ParsedMidiMessage(
    val type: MidiMessageType,
    val channel: Int, // 0..15
    val data1: Int,   // 0..127
    val data2: Int    // 0..127
)

/**
 * Parses both raw 3-byte MIDI streams (from android.media.midi on API 23+)
 * and 4-byte USB-MIDI Event Packets (from android.hardware.usb on API 21+).
 */
object UsbMidiPacketParser {

    /**
     * Parses a buffer of 4-byte USB Audio/MIDI 1.0 packets from a USB bulk/interrupt transfer.
     */
    fun parseUsbMidiPackets(buffer: ByteArray, length: Int): List<ParsedMidiMessage> {
        val messages = mutableListOf<ParsedMidiMessage>()
        var offset = 0
        while (offset + 3 < length) {
            val header = buffer[offset].toInt() and 0xFF
            val cin = header and 0x0F // Code Index Number
            val status = buffer[offset + 1].toInt() and 0xFF
            val data1 = buffer[offset + 2].toInt() and 0x7F
            val data2 = buffer[offset + 3].toInt() and 0x7F

            // CIN 0x08 = Note Off, 0x09 = Note On, 0x0B = Control Change, 0x0E = Pitch Bend
            if (cin in listOf(0x08, 0x09, 0x0B, 0x0E)) {
                parseThreeBytes(status, data1, data2)?.let { messages.add(it) }
            }
            offset += 4
        }
        return messages
    }

    /**
     * Parses a raw MIDI byte buffer from android.media.midi.MidiReceiver.onSend.
     */
    fun parseMidiStream(data: ByteArray, offset: Int, count: Int): List<ParsedMidiMessage> {
        val messages = mutableListOf<ParsedMidiMessage>()
        var i = offset
        val end = (offset + count).coerceAtMost(data.size)
        var runningStatus = 0

        while (i < end) {
            val b = data[i].toInt() and 0xFF
            if (b >= 0xF0) {
                // System common / real-time: skip 1-byte real-time or SysEx until 0xF7
                if (b == 0xF0) {
                    while (i < end && (data[i].toInt() and 0xFF) != 0xF7) i++
                }
                i++
                continue
            }
            if (b and 0x80 != 0) {
                runningStatus = b
                i++
            }
            val status = runningStatus
            if (status == 0) {
                i++
                continue
            }
            val msgTypeNibble = status and 0xF0
            if (msgTypeNibble == 0xC0 || msgTypeNibble == 0xD0) {
                // 2-byte messages (Program Change / Channel Pressure)
                i += 1
                continue
            }
            if (i + 1 < end) {
                val d1 = data[i].toInt() and 0x7F
                val d2 = data[i + 1].toInt() and 0x7F
                parseThreeBytes(status, d1, d2)?.let { messages.add(it) }
                i += 2
            } else {
                break
            }
        }
        return messages
    }

    private fun parseThreeBytes(status: Int, data1: Int, data2: Int): ParsedMidiMessage? {
        val channel = status and 0x0F
        return when (status and 0xF0) {
            0x90 -> {
                if (data2 > 0) {
                    ParsedMidiMessage(MidiMessageType.NOTE_ON, channel, data1, data2)
                } else {
                    null // Note On velocity 0 is Note Off
                }
            }
            0xB0 -> ParsedMidiMessage(MidiMessageType.CONTROL_CHANGE, channel, data1, data2)
            0xE0 -> ParsedMidiMessage(MidiMessageType.PITCH_BEND, channel, data1, data2)
            else -> null
        }
    }
}
