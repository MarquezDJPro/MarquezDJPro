package com.example.audio.waveform

import com.example.model.DeckState
import com.example.model.StemType

/**
 * Dedicated 4-Lane Real-Time Stem Wave Engine:
 * Generates independent scrolling waveform lanes for VOCAL, INSTRUMENTS, BASS, and DRUMS
 * directly from the track's decoded per-stem energy profile and live stem mute/fader levels.
 */
object StemWaveEngine {

    const val STEM_WINDOW_SLICES = 44

    fun buildStemLanes(deck: DeckState): List<StemWaveLaneData> {
        val profile = deck.waveProfile
        val fallback = deck.waveformPeaks
        val totalSize = profile?.compositeWave?.size?.takeIf { it > 0 } ?: fallback.size
        val stems = deck.stems

        return StemType.entries.map { stemType ->
            val muted = stems.isMuted(stemType)
            val level = if (muted) 0f else stems.levelOf(stemType).coerceIn(0f, 1f)

            val slices = if (totalSize == 0) {
                List(STEM_WINDOW_SLICES) { 0.08f }
            } else {
                val centerIdx = (deck.progressFraction * totalSize).toInt()
                val startIdx = centerIdx - (STEM_WINDOW_SLICES / 2)
                val sourceList: List<Float> = when {
                    profile != null && profile.compositeWave.isNotEmpty() -> when (stemType) {
                        StemType.VOCAL -> profile.vocalWave
                        StemType.INSTRUMENTS -> profile.instrumentsWave
                        StemType.BASS -> profile.bassWave
                        StemType.DRUMS -> profile.drumsWave
                    }
                    else -> fallback
                }

                List(STEM_WINDOW_SLICES) { slot ->
                    val src = startIdx + slot
                    if (src !in sourceList.indices) {
                        0.05f
                    } else {
                        val raw = sourceList[src].coerceIn(0.06f, 1f)
                        if (muted) {
                            (raw * 0.14f).coerceAtLeast(0.05f)
                        } else {
                            (raw * (0.18f + level * 0.82f)).coerceIn(0.06f, 1f)
                        }
                    }
                }
            }

            StemWaveLaneData(
                stemType = stemType,
                slices = slices,
                activeGain = level,
                isMuted = muted
            )
        }
    }
}
