package com.example.util

import kotlin.math.abs

enum class HarmonicMatchStatus(val label: String, val isCompatible: Boolean) {
    NONE("NO KEY", false),
    EXACT("EXACT KEY MATCH", true),
    ADJACENT("CAMELOT ±1 MATCH", true),
    RELATIVE("RELATIVE MAJ/MIN", true),
    CLASH("KEY CLASH", false)
}

object CamelotKeyHelper {

    private val standardToCamelot = mapOf(
        "ABM" to "1A", "G#M" to "1A", "B" to "1B", "CB" to "1B",
        "EBM" to "2A", "D#M" to "2A", "F#" to "2B", "GB" to "2B",
        "BBM" to "3A", "A#M" to "3A", "DB" to "3B", "C#" to "3B",
        "FM" to "4A", "AB" to "4B", "G#" to "4B",
        "CM" to "5A", "EB" to "5B", "D#" to "5B",
        "GM" to "6A", "BB" to "6B", "A#" to "6B",
        "DM" to "7A", "F" to "7B",
        "AM" to "8A", "C" to "8B",
        "EM" to "9A", "G" to "9B",
        "BM" to "10A", "D" to "10B",
        "F#M" to "11A", "GBM" to "11A", "A" to "11B",
        "C#M" to "12A", "DBM" to "12A", "E" to "12B"
    )

    fun toCamelot(rawKey: String): Pair<Int, Char>? {
        val clean = rawKey.trim().uppercase()
        if (clean.isEmpty() || clean == "--") return null

        val directNum = clean.dropLast(1).toIntOrNull()
        val directLetter = clean.lastOrNull()
        if (directNum != null && directNum in 1..12 && (directLetter == 'A' || directLetter == 'B')) {
            return directNum to directLetter
        }

        val mapped = standardToCamelot[clean] ?: return null
        val num = mapped.dropLast(1).toIntOrNull() ?: return null
        val letter = mapped.last()
        return num to letter
    }

    fun evaluateMatch(keyA: String, keyB: String): HarmonicMatchStatus {
        val a = toCamelot(keyA) ?: return HarmonicMatchStatus.NONE
        val b = toCamelot(keyB) ?: return HarmonicMatchStatus.NONE

        if (a == b) return HarmonicMatchStatus.EXACT
        if (a.first == b.first && a.second != b.second) return HarmonicMatchStatus.RELATIVE

        if (a.second == b.second) {
            val diff = abs(a.first - b.first)
            if (diff == 1 || diff == 11) {
                return HarmonicMatchStatus.ADJACENT
            }
        }
        return HarmonicMatchStatus.CLASH
    }
}
