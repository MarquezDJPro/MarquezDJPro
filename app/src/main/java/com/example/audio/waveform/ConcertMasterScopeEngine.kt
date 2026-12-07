package com.example.audio.waveform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dedicated Live Concert Master Oscilloscope & 16-Band Spectrum Analyzer Engine.
 *
 * Consumes post-DSP 44.1 kHz Stereo float PCM frames directly from ConcertPcmAudioEngine,
 * computes 16 logarithmic Concert PA frequency bands via a fast Goertzel bank + 48-point
 * stereo oscilloscope + L/R RMS/Peak/Stereo Width telemetry, throttled smoothly at ~30 FPS.
 */
class ConcertMasterScopeEngine(private val sampleRate: Float = 44100f) {

    companion object {
        private const val UPDATE_INTERVAL_MS = 33L
        private const val BAND_COUNT = 16
        private const val SCOPE_POINTS = 48
        private val BAND_FREQS_HZ = floatArrayOf(
            45f, 70f, 110f, 165f, 250f, 380f, 560f, 820f,
            1200f, 1750f, 2500f, 3600f, 5200f, 7400f, 10500f, 14200f
        )
    }

    private val _snapshot = MutableStateFlow(MasterScopeSnapshot())
    val snapshot: StateFlow<MasterScopeSnapshot> = _snapshot.asStateFlow()

    private var lastUpdateMs = 0L
    private val smoothedBands = FloatArray(BAND_COUNT)
    private var smoothedLeft = 0f
    private var smoothedRight = 0f
    private var smoothedPeak = 0f
    private var smoothedWidth = 0f

    // Precompute Goertzel coefficients for 256-sample stride analysis
    private val goertzelCoeffs = FloatArray(BAND_COUNT) { idx ->
        val k = (256.0 * BAND_FREQS_HZ[idx] / sampleRate)
        (2.0 * cos(2.0 * PI * k / 256.0)).toFloat()
    }

    fun onPcmMasterBlock(interleavedStereo: FloatArray, frameCount: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastUpdateMs < UPDATE_INTERVAL_MS) return
        lastUpdateMs = now

        val count = frameCount.coerceAtMost(interleavedStereo.size / 2)
        if (count < 64) return

        var sumL2 = 0.0
        var sumR2 = 0.0
        var sumMid2 = 0.0
        var sumSide2 = 0.0
        var peak = 0f

        for (i in 0 until count) {
            val l = interleavedStereo[i * 2]
            val r = interleavedStereo[i * 2 + 1]
            sumL2 += l * l
            sumR2 += r * r
            val m = (l + r) * 0.5f
            val s = (l - r) * 0.5f
            sumMid2 += m * m
            sumSide2 += s * s
            peak = max(peak, max(abs(l), abs(r)))
        }

        val rmsL = sqrt(sumL2 / count).toFloat().coerceIn(0f, 1f)
        val rmsR = sqrt(sumR2 / count).toFloat().coerceIn(0f, 1f)
        smoothedLeft = smoothedLeft * 0.45f + (rmsL * 1.9f).coerceIn(0f, 1f) * 0.55f
        smoothedRight = smoothedRight * 0.45f + (rmsR * 1.9f).coerceIn(0f, 1f) * 0.55f
        smoothedPeak = max(peak, smoothedPeak * 0.85f).coerceIn(0f, 1f)

        val widthRaw = (sqrt(sumSide2) / (sqrt(sumMid2) + sqrt(sumSide2) + 1e-5)).toFloat()
        smoothedWidth = smoothedWidth * 0.7f + (widthRaw * 1.8f).coerceIn(0f, 1f) * 0.3f

        // 48-point waveform scope downsampled across buffer
        val scope = List(SCOPE_POINTS) { p ->
            val idx = ((p.toFloat() / SCOPE_POINTS) * count).toInt().coerceIn(0, count - 1)
            val mono = (interleavedStereo[idx * 2] + interleavedStereo[idx * 2 + 1]) * 0.5f
            mono.coerceIn(-1f, 1f)
        }

        // 16-band Goertzel analyzer on 256 samples
        val windowN = count.coerceAtMost(256)
        val bands = List(BAND_COUNT) { b ->
            val coeff = goertzelCoeffs[b]
            var q0: Float
            var q1 = 0f
            var q2 = 0f
            for (n in 0 until windowN) {
                val win = 0.5f - 0.5f * cos((2.0 * PI * n / windowN).toFloat())
                val mono = ((interleavedStereo[n * 2] + interleavedStereo[n * 2 + 1]) * 0.5f) * win
                q0 = coeff * q1 - q2 + mono
                q2 = q1
                q1 = q0
            }
            val magSq = (q1 * q1 + q2 * q2 - q1 * q2 * coeff).coerceAtLeast(0f)
            val mag = (sqrt(magSq) / (windowN * 0.28f)).coerceIn(0f, 1f)
            val shaped = sqrt(mag).coerceIn(0.04f, 1f)
            smoothedBands[b] = if (shaped > smoothedBands[b]) {
                smoothedBands[b] * 0.25f + shaped * 0.75f
            } else {
                smoothedBands[b] * 0.78f + shaped * 0.22f
            }
            smoothedBands[b]
        }

        _snapshot.value = MasterScopeSnapshot(
            spectrum16 = bands,
            oscilloscope48 = scope,
            leftRms = smoothedLeft,
            rightRms = smoothedRight,
            peakLevel = smoothedPeak,
            stereoWidth = smoothedWidth,
            isClippingProtected = peak >= 0.90f
        )
    }

    fun reset() {
        smoothedBands.fill(0f)
        smoothedLeft = 0f
        smoothedRight = 0f
        smoothedPeak = 0f
        smoothedWidth = 0f
        _snapshot.value = MasterScopeSnapshot()
    }
}
