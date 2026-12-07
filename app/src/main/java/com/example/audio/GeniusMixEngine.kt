package com.example.audio

import com.example.model.DeckState
import com.example.model.LibraryTrack
import com.example.util.CamelotKeyHelper
import com.example.util.HarmonicMatchStatus
import kotlin.math.abs
import kotlin.math.pow

enum class EnergyFlowTarget(val label: String, val targetEnergy: Int) {
    WARM_UP("WARM UP", 5),
    PEAK_HOUR("PEAK HOUR", 9),
    COOL_DOWN("SUNSET / CHILL", 4)
}

enum class MorphTransitionStyle(val label: String, val subtitle: String) {
    BASS_SWAP_DROP(
        "BASS SWAP DROP",
        "Auto-BPM + Key lock, cut incoming bass, drop & swap on phrase"
    ),
    ACAPELLA_MASHUP(
        "ACAPELLA MASHUP",
        "Float incoming vocals over live beat, wash out, lock drop"
    ),
    ECHO_WASH_OUT(
        "ECHO WASH DROP",
        "Spacious Reverb/Echo wash on outgoing deck into clean blend"
    ),
    VINYL_BRAKE_DROP(
        "VINYL BRAKE DROP",
        "Classic turntable motor spin-down into instant incoming drop"
    )
}

enum class StepGatePreset(
    val label: String,
    val stepsPerBar: Int,
    val pattern: List<Float>
) {
    OFF("OFF", 8, listOf(1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f)),
    TRANCE_8TH("1/8 TRANCE", 8, listOf(1f, 0.14f, 1f, 0.14f, 1f, 0.14f, 1f, 0.14f)),
    STUTTER_16TH(
        "1/16 STUTTER",
        16,
        listOf(1f, 0.14f, 1f, 0.14f, 1f, 0.85f, 0.14f, 1f, 1f, 0.14f, 1f, 0.18f, 0.9f, 0.14f, 1f, 0.2f)
    ),
    DUB_TRIPLET(
        "DUB 3/4",
        12,
        listOf(1f, 0.16f, 0.16f, 1f, 0.16f, 0.72f, 1f, 0.16f, 0.16f, 0.88f, 0.16f, 0.16f)
    ),
    DROP_CHOP("DROP CHOP", 8, listOf(1f, 1f, 0.14f, 1f, 0.14f, 0.9f, 0.14f, 0.14f)),
    CUSTOM("CUSTOM 8", 8, listOf(1f, 0.18f, 1f, 0.18f, 1f, 1f, 0.18f, 0.85f))
}

data class GeniusRecommendation(
    val track: LibraryTrack,
    val score: Int,
    val matchSummary: String,
    val optimalKeyShiftSemitones: Int,
    val targetBpmDeltaPercent: Float
)

object GeniusMixEngine {

    /**
     * Finds the minimal semitone shift (-6..+6) that harmonizes [sourceKey] into [targetKey]
     * on the Camelot wheel (+1 semitone = +7 steps around the 12-hour Camelot clock).
     */
    fun computeOptimalSemitoneShift(sourceKey: String, targetKey: String): Int {
        val src = CamelotKeyHelper.toCamelot(sourceKey) ?: return 0
        val dst = CamelotKeyHelper.toCamelot(targetKey) ?: return 0

        if (src == dst) return 0
        if (src.first == dst.first) return 0 // Relative major/minor already locks harmonically

        // Check same Camelot number match first within +-3 semitones to preserve vocal timbre
        val searchOrder = listOf(0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5, 6)
        var exactShift: Int? = null
        var adjacentShift: Int? = null

        for (shift in searchOrder) {
            val shiftedNum = ((src.first - 1 + 7 * shift).mod(12)) + 1
            if (shiftedNum == dst.first && exactShift == null) {
                exactShift = shift
            }
            if (src.second == dst.second && adjacentShift == null) {
                val diff = abs(shiftedNum - dst.first)
                if (diff == 1 || diff == 11) {
                    adjacentShift = shift
                }
            }
        }

        return when {
            exactShift != null && abs(exactShift) <= 3 -> exactShift
            adjacentShift != null && abs(adjacentShift) <= 2 -> adjacentShift
            exactShift != null -> exactShift
            else -> 0
        }
    }

    /**
     * Ranks a library track against the currently playing [masterDeck] and [energyTarget]
     * using Camelot harmonic compatibility, BPM/half-time proximity, and energy curve fit.
     */
    fun scoreTrackForMaster(
        candidate: LibraryTrack,
        masterDeck: DeckState,
        energyTarget: EnergyFlowTarget
    ): GeniusRecommendation {
        val refBpm = masterDeck.effectiveBpm.takeIf { it > 0.0 } ?: masterDeck.bpm
        val refKey = masterDeck.musicalKey

        val optimalShift = computeOptimalSemitoneShift(candidate.musicalKey, refKey)
        val rawMatch = CamelotKeyHelper.evaluateMatch(candidate.musicalKey, refKey)
        val keyPoints = when (rawMatch) {
            HarmonicMatchStatus.EXACT -> 45
            HarmonicMatchStatus.RELATIVE -> 42
            HarmonicMatchStatus.ADJACENT -> 38
            HarmonicMatchStatus.CLASH -> if (optimalShift != 0 && abs(optimalShift) <= 3) 32 else 14
            HarmonicMatchStatus.NONE -> 24
        }

        val (bpmDeltaPct, bpmPoints) = if (refBpm > 0.0 && candidate.bpm > 0.0) {
            val directPct = (((refBpm / candidate.bpm) - 1.0) * 100.0).toFloat()
            val halfPct = (((refBpm / (candidate.bpm * 2.0)) - 1.0) * 100.0).toFloat()
            val doublePct = (((refBpm / (candidate.bpm * 0.5)) - 1.0) * 100.0).toFloat()
            val bestPct = listOf(directPct, halfPct, doublePct).minByOrNull { abs(it) } ?: directPct
            val absDiff = abs(bestPct)
            val pts = when {
                absDiff <= 2f -> 35
                absDiff <= 6f -> 30
                absDiff <= 10f -> 22
                absDiff <= 16f -> 12
                else -> 4
            }
            bestPct to pts
        } else {
            0f to 20
        }

        val energyDiff = abs(candidate.energy.coerceIn(1, 10) - energyTarget.targetEnergy)
        val energyPoints = (20 - energyDiff * 3).coerceIn(2, 20)

        val totalScore = (keyPoints + bpmPoints + energyPoints).coerceIn(1, 100)
        val keyLabel = when {
            rawMatch == HarmonicMatchStatus.EXACT -> "Exact Key"
            rawMatch == HarmonicMatchStatus.RELATIVE -> "Relative Key"
            rawMatch == HarmonicMatchStatus.ADJACENT -> "Camelot ±1"
            optimalShift > 0 -> "Harmonize +$optimalShift st"
            optimalShift < 0 -> "Harmonize $optimalShift st"
            else -> "Open Blend"
        }
        val bpmLabel = if (refBpm > 0.0 && candidate.bpm > 0.0) {
            val sign = if (bpmDeltaPct >= 0f) "+" else ""
            "$sign${"%.1f".format(java.util.Locale.US, bpmDeltaPct)}% BPM"
        } else {
            "Any BPM"
        }

        return GeniusRecommendation(
            track = candidate,
            score = totalScore,
            matchSummary = "$keyLabel • $bpmLabel",
            optimalKeyShiftSemitones = if (rawMatch.isCompatible) 0 else optimalShift,
            targetBpmDeltaPercent = bpmDeltaPct
        )
    }

    /**
     * Real-time BPM-locked Trance Gate / Step Chopper envelope (0.14f..1.0f).
     */
    fun computeGateEnvelope(
        elapsedSec: Double,
        bpm: Double,
        preset: StepGatePreset,
        customSteps: List<Float>,
        depth: Float
    ): Float {
        if (preset == StepGatePreset.OFF) return 1f
        val activePattern = if (preset == StepGatePreset.CUSTOM) {
            customSteps.ifEmpty { preset.pattern }
        } else {
            preset.pattern
        }
        val effectiveBpm = bpm.takeIf { it > 20.0 } ?: 124.0
        val beatsPerSec = effectiveBpm / 60.0
        val barProgress = (elapsedSec * beatsPerSec / 4.0).coerceAtLeast(0.0)
        val fracInBar = barProgress - kotlin.math.floor(barProgress)
        val stepIndex = (fracInBar * activePattern.size).toInt().coerceIn(0, activePattern.lastIndex)
        val stepLevel = activePattern[stepIndex].coerceIn(0.1f, 1f)
        val d = depth.coerceIn(0f, 1f)
        return (1f - (1f - stepLevel) * d).coerceIn(0.1f, 1f)
    }

    /**
     * Exponential platter deceleration curve for authentic turntable Vinyl Motor Brake.
     * [progress] moves 0f (full speed) -> 1f (stopped).
     */
    fun computeVinylBrakeMultiplier(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return (1f - p).pow(1.85f).coerceIn(0f, 1f)
    }
}
