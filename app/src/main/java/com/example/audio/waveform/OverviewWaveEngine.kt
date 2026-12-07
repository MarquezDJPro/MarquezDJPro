package com.example.audio.waveform

import com.example.model.DeckState
import com.example.model.StemsState
import kotlin.math.roundToInt

/**
 * Dedicated Overview Soundwave Engine:
 * Produces full-track tri-band waveform slices (Bass, Mid, High) reactive to active StemsState
 * for per-deck TrackHeaderCard overview scrubbing strips.
 */
object OverviewWaveEngine {

    fun buildOverviewSlices(
        deck: DeckState,
        targetBars: Int = 64
    ): List<MultiBandWaveSlice> {
        val profile = deck.waveProfile
        val stems = deck.stems
        val bassScale = if (stems.bassMuted) 0.12f else stems.bassLevel.coerceIn(0f, 1.1f)
        val midScale = when {
            stems.vocalMuted && stems.instrumentsMuted -> 0.12f
            stems.vocalMuted -> (stems.instrumentsLevel * 0.65f).coerceIn(0.15f, 1f)
            stems.instrumentsMuted -> (stems.vocalLevel * 0.65f).coerceIn(0.15f, 1f)
            else -> ((stems.vocalLevel + stems.instrumentsLevel) * 0.5f).coerceIn(0.15f, 1.1f)
        }
        val highScale = if (stems.drumsMuted) 0.18f else stems.drumsLevel.coerceIn(0f, 1.1f)

        if (profile != null && profile.compositeWave.isNotEmpty()) {
            val n = profile.compositeWave.size
            return List(targetBars) { barIdx ->
                val srcIdx = ((barIdx.toFloat() / targetBars) * n).roundToInt().coerceIn(0, n - 1)
                val b = (profile.bassWave.getOrElse(srcIdx) { 0.25f } * bassScale).coerceIn(0.05f, 1f)
                val m = (profile.midWave.getOrElse(srcIdx) { 0.25f } * midScale).coerceIn(0.05f, 1f)
                val h = (profile.highWave.getOrElse(srcIdx) { 0.2f } * highScale).coerceIn(0.05f, 1f)
                val c = maxOf(b, m, h).coerceIn(0.08f, 1f)
                MultiBandWaveSlice(barIdx, b, m, h, c)
            }
        }

        val fallback = deck.waveformPeaks
        if (fallback.isNotEmpty()) {
            val n = fallback.size
            return List(targetBars) { barIdx ->
                val srcIdx = ((barIdx.toFloat() / targetBars) * n).roundToInt().coerceIn(0, n - 1)
                val amp = fallback[srcIdx].coerceIn(0.1f, 1f)
                MultiBandWaveSlice(
                    index = barIdx,
                    bassAmp = (amp * bassScale * 0.9f).coerceIn(0.05f, 1f),
                    midAmp = (amp * midScale * 0.85f).coerceIn(0.05f, 1f),
                    highAmp = (amp * highScale * 0.72f).coerceIn(0.05f, 1f),
                    compositeAmp = amp
                )
            }
        }

        return List(targetBars) { barIdx ->
            MultiBandWaveSlice(barIdx, 0.08f, 0.10f, 0.08f, 0.12f)
        }
    }
}
