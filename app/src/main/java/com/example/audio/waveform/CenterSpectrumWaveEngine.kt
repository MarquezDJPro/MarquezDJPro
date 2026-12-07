package com.example.audio.waveform

import com.example.model.DeckState

/**
 * Dedicated Center Scrolling Multi-Band Spectrum Soundwave Engine:
 * Produces scrolling real-frequency Bass / Mid / High slices centered at the deck's playhead,
 * reacting directly to isolated or muted stems and channel filter sweeps.
 */
object CenterSpectrumWaveEngine {

    const val VISIBLE_SLICES = 68

    fun buildScrollingWindow(deck: DeckState): List<MultiBandWaveSlice?> {
        val profile = deck.waveProfile
        val fallback = deck.waveformPeaks
        val totalSize = profile?.compositeWave?.size?.takeIf { it > 0 } ?: fallback.size
        if (totalSize == 0) return List(VISIBLE_SLICES) { null }

        val stems = deck.stems
        val filter = deck.filter
        val filterLowCut = if (filter > 0.56f) (1f - ((filter - 0.56f) * 2.1f)).coerceIn(0.08f, 1f) else 1f
        val filterHighCut = if (filter < 0.44f) (1f - ((0.44f - filter) * 2.1f)).coerceIn(0.08f, 1f) else 1f

        val bassMult = (if (stems.bassMuted) 0.08f else stems.bassLevel.coerceIn(0f, 1.1f)) * filterLowCut
        val midMult = when {
            stems.vocalMuted && stems.instrumentsMuted -> 0.08f
            stems.vocalMuted -> (stems.instrumentsLevel * 0.68f).coerceIn(0.1f, 1f)
            stems.instrumentsMuted -> (stems.vocalLevel * 0.68f).coerceIn(0.1f, 1f)
            else -> ((stems.vocalLevel + stems.instrumentsLevel) * 0.5f).coerceIn(0.1f, 1.1f)
        }
        val highMult = (if (stems.drumsMuted) 0.12f else stems.drumsLevel.coerceIn(0f, 1.1f)) * filterHighCut

        val centerIdx = (deck.progressFraction * totalSize).toInt()
        val startIdx = centerIdx - (VISIBLE_SLICES / 2)

        return List(VISIBLE_SLICES) { slot ->
            val src = startIdx + slot
            if (src !in 0 until totalSize) {
                null
            } else if (profile != null && profile.compositeWave.isNotEmpty()) {
                val b = (profile.bassWave.getOrElse(src) { 0.2f } * bassMult).coerceIn(0.05f, 1f)
                val m = (profile.midWave.getOrElse(src) { 0.25f } * midMult).coerceIn(0.05f, 1f)
                val h = (profile.highWave.getOrElse(src) { 0.2f } * highMult).coerceIn(0.05f, 1f)
                val c = maxOf(b, m, h).coerceIn(0.08f, 1f)
                MultiBandWaveSlice(src, b, m, h, c)
            } else {
                val amp = fallback[src].coerceIn(0.08f, 1f)
                val b = (amp * 0.72f * bassMult).coerceIn(0.05f, 1f)
                val m = (amp * 0.88f * midMult).coerceIn(0.05f, 1f)
                val h = (amp * 0.96f * highMult).coerceIn(0.05f, 1f)
                MultiBandWaveSlice(src, b, m, h, maxOf(b, m, h))
            }
        }
    }
}
