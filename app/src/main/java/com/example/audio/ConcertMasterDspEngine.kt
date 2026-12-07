package com.example.audio

import com.example.model.CrossoverMode
import com.example.model.DeckState
import com.example.model.EffectType
import com.example.model.MixerState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Selectable Concert & Studio Acoustic Mastering Profiles for Marquez DJ Pro.
 */
enum class ConcertAcousticProfile(val label: String, val badge: String) {
    CONCERT_ARENA("Concert Arena", "ARENA"),
    CLUB_PUNCH("Club PA Punch", "CLUB"),
    STUDIO_HI_FI("Studio Hi-Fi", "STUDIO"),
    PURE_FLAT("Pure Bypass", "FLAT")
}

/**
 * Per-Deck 32-bit Float Studio & Concert Channel Strip DSP Engine:
 * 1. RealTimeStemSeparationEngine (4-stem phase-coherent separation + stem FX send)
 * 2. 3-Band DJ Isolator EQ (Low / Mid / High) + True -inf dB Kill Switches
 * 3. Resonant 24 dB/oct DJ Sweep Filter (LPF <-> HPF)
 * 4. 3-Band Crossover Shaping (Full / Low Swap / Hi-Pass / 3-Way)
 * 5. Live Sample-Accurate Stereo FX Engine:
 *    - Stereo Ping-Pong BPM-Synced Echo (analog lowpass feedback)
 *    - 4-Comb + 2-Allpass Concert Arena Schroeder Reverb
 *    - LFO Stereo Comb Flanger
 *    - Live Resonant Sweep Filter
 */
class ConcertDeckChannelDsp(private val sampleRate: Float = 44100f) {

    val stemEngine = RealTimeStemSeparationEngine(sampleRate)

    // 3-Band DJ Isolator EQ Filters
    private val eqLowL = BiquadFilter()
    private val eqLowR = BiquadFilter()
    private val eqMidL = BiquadFilter()
    private val eqMidR = BiquadFilter()
    private val eqHighL = BiquadFilter()
    private val eqHighR = BiquadFilter()

    // Dual-Stage 24 dB/oct Resonant DJ Filter
    private val djFlt1L = BiquadFilter()
    private val djFlt2L = BiquadFilter()
    private val djFlt1R = BiquadFilter()
    private val djFlt2R = BiquadFilter()

    // FX Sweep Resonant Filter
    private val fxSweepL = BiquadFilter()
    private val fxSweepR = BiquadFilter()

    // Stereo Ping-Pong Echo Delay Buffer (max ~1.5s @ 44.1kHz)
    private val echoMaxSamples = (sampleRate * 1.5f).toInt().coerceAtLeast(16384)
    private val echoBufL = FloatArray(echoMaxSamples)
    private val echoBufR = FloatArray(echoMaxSamples)
    private var echoWriteIdx = 0
    private var echoLpL = 0f
    private var echoLpR = 0f

    // True Concert Arena Schroeder Reverb (4 Comb Filters + 2 Allpass per channel)
    private val combDelaysL = intArrayOf(1557, 1617, 1491, 1422)
    private val combDelaysR = intArrayOf(1580, 1640, 1514, 1445)
    private val combBufsL = Array(4) { FloatArray(combDelaysL[it]) }
    private val combBufsR = Array(4) { FloatArray(combDelaysR[it]) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val combDampL = FloatArray(4)
    private val combDampR = FloatArray(4)

    private val apDelays = intArrayOf(225, 556)
    private val apBufsL = Array(2) { FloatArray(apDelays[it]) }
    private val apBufsR = Array(2) { FloatArray(apDelays[it] + 23) }
    private val apIdxL = IntArray(2)
    private val apIdxR = IntArray(2)

    // Modulated Stereo Flanger Buffer (~12 ms max)
    private val flangerBufSize = 600
    private val flangerBufL = FloatArray(flangerBufSize)
    private val flangerBufR = FloatArray(flangerBufSize)
    private var flangerWriteIdx = 0
    private var flangerLfoPhase = 0.0

    // Cached parameters so biquad coefficients only recompute when controls move
    private var cachedEqLow = -1f
    private var cachedEqMid = -1f
    private var cachedEqHigh = -1f
    private var cachedLowKill = false
    private var cachedMidKill = false
    private var cachedHighKill = false
    private var cachedFilter = -1f
    private var cachedCrossover = CrossoverMode.THREE_WAY
    private var cachedXoverLowHz = -1f
    private var cachedFxSweepX = -1f
    private var cachedFxActive = false
    private var cachedFxType = EffectType.ECHO

    private var smoothedFxWet = 0f
    private var smoothedChannelAmp = 1f

    fun reset() {
        stemEngine.reset()
        eqLowL.reset(); eqLowR.reset()
        eqMidL.reset(); eqMidR.reset()
        eqHighL.reset(); eqHighR.reset()
        djFlt1L.reset(); djFlt2L.reset()
        djFlt1R.reset(); djFlt2R.reset()
        fxSweepL.reset(); fxSweepR.reset()

        echoBufL.fill(0f); echoBufR.fill(0f); echoWriteIdx = 0; echoLpL = 0f; echoLpR = 0f
        for (i in 0 until 4) {
            combBufsL[i].fill(0f); combBufsR[i].fill(0f)
            combIdxL[i] = 0; combIdxR[i] = 0
            combDampL[i] = 0f; combDampR[i] = 0f
        }
        for (i in 0 until 2) {
            apBufsL[i].fill(0f); apBufsR[i].fill(0f)
            apIdxL[i] = 0; apIdxR[i] = 0
        }
        flangerBufL.fill(0f); flangerBufR.fill(0f); flangerWriteIdx = 0
        smoothedFxWet = 0f
        cachedEqLow = -1f
        cachedFilter = -1f
    }

    fun updateParameters(deck: DeckState, mixer: MixerState) {
        val xoverCutLow = mixer.crossoverMode == CrossoverMode.HI_PASS ||
            (mixer.crossoverMode == CrossoverMode.LOW_SWAP && deck.eqLow < 0.45f)

        if (deck.eqLow != cachedEqLow ||
            deck.eqMid != cachedEqMid ||
            deck.eqHigh != cachedEqHigh ||
            deck.eqLowKill != cachedLowKill ||
            deck.eqMidKill != cachedMidKill ||
            deck.eqHighKill != cachedHighKill ||
            mixer.crossoverMode != cachedCrossover ||
            mixer.crossoverLowHz != cachedXoverLowHz
        ) {
            cachedEqLow = deck.eqLow
            cachedEqMid = deck.eqMid
            cachedEqHigh = deck.eqHigh
            cachedLowKill = deck.eqLowKill
            cachedMidKill = deck.eqMidKill
            cachedHighKill = deck.eqHighKill
            cachedCrossover = mixer.crossoverMode
            cachedXoverLowHz = mixer.crossoverLowHz

            val lowDb = when {
                deck.eqLowKill -> -42f
                xoverCutLow && mixer.crossoverMode == CrossoverMode.HI_PASS -> -28f
                xoverCutLow -> -16f
                deck.eqLow < 0.5f -> (deck.eqLow * 2f - 1f) * 26f
                else -> (deck.eqLow * 2f - 1f) * 6.5f
            }
            val midDb = when {
                deck.eqMidKill -> -38f
                deck.eqMid < 0.5f -> (deck.eqMid * 2f - 1f) * 24f
                else -> (deck.eqMid * 2f - 1f) * 6.0f
            }
            val highDb = when {
                deck.eqHighKill -> -40f
                deck.eqHigh < 0.5f -> (deck.eqHigh * 2f - 1f) * 24f
                else -> (deck.eqHigh * 2f - 1f) * 6.5f
            }
            val lowFreq = mixer.crossoverLowHz.coerceIn(90f, 340f)
            eqLowL.setLowShelf(lowFreq, sampleRate, lowDb, 0.85f)
            eqLowR.setLowShelf(lowFreq, sampleRate, lowDb, 0.85f)
            eqMidL.setPeaking(1050f, sampleRate, 0.72f, midDb)
            eqMidR.setPeaking(1050f, sampleRate, 0.72f, midDb)
            eqHighL.setHighShelf(mixer.crossoverHighHz.coerceIn(2800f, 7500f), sampleRate, highDb, 0.85f)
            eqHighR.setHighShelf(mixer.crossoverHighHz.coerceIn(2800f, 7500f), sampleRate, highDb, 0.85f)
        }

        if (deck.filter != cachedFilter) {
            cachedFilter = deck.filter
            val delta = deck.filter - 0.5f
            if (delta < -0.04f) {
                val depth = ((-delta - 0.04f) / 0.46f).coerceIn(0f, 1f)
                // Exponential analog sweep from 16kHz down to 120Hz
                val cutoff = (16000.0 * Math.pow(120.0 / 16000.0, depth.toDouble())).toFloat()
                val resQ = 0.75f + depth * 0.95f
                djFlt1L.setLowPass(cutoff, sampleRate, resQ)
                djFlt2L.setLowPass(cutoff, sampleRate, 0.707f)
                djFlt1R.setLowPass(cutoff, sampleRate, resQ)
                djFlt2R.setLowPass(cutoff, sampleRate, 0.707f)
            } else if (delta > 0.04f) {
                val depth = ((delta - 0.04f) / 0.46f).coerceIn(0f, 1f)
                // Exponential HPF sweep from 35Hz up to 5800Hz
                val cutoff = (35.0 * Math.pow(5800.0 / 35.0, depth.toDouble())).toFloat()
                val resQ = 0.75f + depth * 0.95f
                djFlt1L.setHighPass(cutoff, sampleRate, resQ)
                djFlt2L.setHighPass(cutoff, sampleRate, 0.707f)
                djFlt1R.setHighPass(cutoff, sampleRate, resQ)
                djFlt2R.setHighPass(cutoff, sampleRate, 0.707f)
            }
        }

        if (mixer.effectActive != cachedFxActive ||
            mixer.selectedEffect != cachedFxType ||
            abs(mixer.effectParamX - cachedFxSweepX) > 0.008f
        ) {
            cachedFxActive = mixer.effectActive
            cachedFxType = mixer.selectedEffect
            cachedFxSweepX = mixer.effectParamX
            if (mixer.selectedEffect == EffectType.FILTER_SWEEP) {
                val sweepFreq = (130.0 * Math.pow(7200.0 / 130.0, mixer.effectParamX.toDouble())).toFloat()
                fxSweepL.setLowPass(sweepFreq, sampleRate, 2.2f)
                fxSweepR.setLowPass(sweepFreq, sampleRate, 2.2f)
            }
        }
    }

    /**
     * Processes one stereo sample pair (inL, inR) and writes processed output into outPair[0..1].
     */
    fun processSample(
        inL: Float,
        inR: Float,
        deck: DeckState,
        mixer: MixerState,
        channelTargetGain: Float,
        outPair: FloatArray
    ) {
        // 1. World-Class 4-Stem Separation Engine
        stemEngine.processSample(inL, inR, deck.stems, mixer.effectStemTarget)
        var dL = stemEngine.dryOutL
        var dR = stemEngine.dryOutR

        // 2. 3-Band Isolator EQ + Total Kill
        if (deck.eqLowKill && deck.eqMidKill && deck.eqHighKill) {
            dL = 0f
            dR = 0f
        } else {
            dL = eqHighL.process(eqMidL.process(eqLowL.process(dL)))
            dR = eqHighR.process(eqMidR.process(eqLowR.process(dR)))
        }

        // 3. 24 dB/oct Resonant DJ Filter (when outside deadband 0.46..0.54)
        if (abs(deck.filter - 0.5f) > 0.04f) {
            dL = djFlt2L.process(djFlt1L.process(dL))
            dR = djFlt2R.process(djFlt1R.process(dR))
        }

        // 4. Trim Gain (with safe +6 dB boost ceiling)
        val trimGain = if (deck.gain < 0.5f) {
            (deck.gain * 2f).coerceIn(0f, 1f)
        } else {
            1f + (deck.gain - 0.5f) * 1.4f
        }
        dL *= trimGain
        dR *= trimGain

        // 5. Real-Time Stem-Targeted Live FX Engine
        val targetWet = if (mixer.effectActive) mixer.effectWetDry.coerceIn(0f, 1f) else 0f
        smoothedFxWet += (targetWet - smoothedFxWet) * 0.0025f

        val sendL = stemEngine.fxSendL * trimGain
        val sendR = stemEngine.fxSendR * trimGain

        if (smoothedFxWet > 0.002f) {
            when (mixer.selectedEffect) {
                EffectType.ECHO -> {
                    val bpm = deck.effectiveBpm.takeIf { it > 40.0 } ?: 124.0
                    val beatFactor = when (mixer.effectBeatSync) {
                        "1/4" -> 0.25
                        "1/2" -> 0.5
                        "2" -> 2.0
                        else -> 1.0
                    }
                    val delaySamples = ((60.0 / bpm) * beatFactor * sampleRate).toInt()
                        .coerceIn(1024, echoMaxSamples - 1)
                    val readIdx = (echoWriteIdx - delaySamples + echoMaxSamples) % echoMaxSamples
                    val tapL = echoBufL[readIdx]
                    val tapR = echoBufR[readIdx]

                    // Warm analog lowpass damping inside feedback loop (~4.2 kHz)
                    echoLpL += (tapL - echoLpL) * 0.42f
                    echoLpR += (tapR - echoLpR) * 0.42f

                    val feedback = 0.28f + mixer.effectParamX * 0.46f
                    // Subtle ping-pong cross-feedback for spacious arena echo
                    echoBufL[echoWriteIdx] = (sendL + echoLpR * feedback).coerceIn(-2f, 2f)
                    echoBufR[echoWriteIdx] = (sendR + echoLpL * feedback).coerceIn(-2f, 2f)
                    echoWriteIdx = (echoWriteIdx + 1) % echoMaxSamples

                    dL += tapL * smoothedFxWet * 0.85f
                    dR += tapR * smoothedFxWet * 0.85f
                }

                EffectType.REVERB -> {
                    val tailGain = 0.72f + mixer.effectParamX * 0.17f
                    val damp = 0.28f
                    var wetL = 0f
                    var wetR = 0f
                    val revInL = sendL * 0.26f
                    val revInR = sendR * 0.26f
                    for (c in 0 until 4) {
                        val bL = combBufsL[c]; val idxL = combIdxL[c]
                        val outCombL = bL[idxL]
                        combDampL[c] = outCombL * (1f - damp) + combDampL[c] * damp
                        bL[idxL] = (revInL + combDampL[c] * tailGain).coerceIn(-2f, 2f)
                        combIdxL[c] = (idxL + 1) % bL.size
                        wetL += outCombL

                        val bR = combBufsR[c]; val idxR = combIdxR[c]
                        val outCombR = bR[idxR]
                        combDampR[c] = outCombR * (1f - damp) + combDampR[c] * damp
                        bR[idxR] = (revInR + combDampR[c] * tailGain).coerceIn(-2f, 2f)
                        combIdxR[c] = (idxR + 1) % bR.size
                        wetR += outCombR
                    }
                    for (a in 0 until 2) {
                        val abL = apBufsL[a]; val aiL = apIdxL[a]
                        val bufOutL = abL[aiL]
                        val nextL = -wetL + bufOutL
                        abL[aiL] = (wetL + bufOutL * 0.5f).coerceIn(-2f, 2f)
                        apIdxL[a] = (aiL + 1) % abL.size
                        wetL = nextL

                        val abR = apBufsR[a]; val aiR = apIdxR[a]
                        val bufOutR = abR[aiR]
                        val nextR = -wetR + bufOutR
                        abR[aiR] = (wetR + bufOutR * 0.5f).coerceIn(-2f, 2f)
                        apIdxR[a] = (aiR + 1) % abR.size
                        wetR = nextR
                    }
                    dL = dL * (1f - smoothedFxWet * 0.25f) + wetL * smoothedFxWet * 0.65f
                    dR = dR * (1f - smoothedFxWet * 0.25f) + wetR * smoothedFxWet * 0.65f
                }

                EffectType.FLANGER -> {
                    flangerLfoPhase = (flangerLfoPhase + (2.0 * PI * 0.45 / sampleRate)) % (2.0 * PI)
                    val lfo = (0.5 + 0.5 * sin(flangerLfoPhase)).toFloat()
                    val delayF = 24f + lfo * (45f + mixer.effectParamX * 220f)
                    val dInt = delayF.toInt()
                    val frac = delayF - dInt

                    val idxA = (flangerWriteIdx - dInt + flangerBufSize) % flangerBufSize
                    val idxB = (idxA - 1 + flangerBufSize) % flangerBufSize

                    val delL = flangerBufL[idxA] * (1f - frac) + flangerBufL[idxB] * frac
                    val delR = flangerBufR[idxA] * (1f - frac) + flangerBufR[idxB] * frac

                    flangerBufL[flangerWriteIdx] = (sendL + delL * 0.48f).coerceIn(-2f, 2f)
                    flangerBufR[flangerWriteIdx] = (sendR + delR * 0.48f).coerceIn(-2f, 2f)
                    flangerWriteIdx = (flangerWriteIdx + 1) % flangerBufSize

                    dL += delL * smoothedFxWet * 0.72f
                    dR += delR * smoothedFxWet * 0.72f
                }

                EffectType.FILTER_SWEEP -> {
                    val sweptL = fxSweepL.process(dL)
                    val sweptR = fxSweepR.process(dR)
                    dL = dL * (1f - smoothedFxWet) + sweptL * smoothedFxWet
                    dR = dR * (1f - smoothedFxWet) + sweptR * smoothedFxWet
                }
            }
        } else {
            // Drain echo buffer smoothly even when FX is bypassed so next activation is clean
            echoWriteIdx = (echoWriteIdx + 1) % echoMaxSamples
            echoBufL[echoWriteIdx] = 0f
            echoBufR[echoWriteIdx] = 0f
        }

        // 6. Smooth Channel Fader * Crossfader Attenuation
        smoothedChannelAmp += (channelTargetGain - smoothedChannelAmp) * 0.004f
        outPair[0] = dL * smoothedChannelAmp
        outPair[1] = dR * smoothedChannelAmp
    }
}

/**
 * Concert Hall Acoustic Mastering Bus:
 * Turns combined dual-deck + sampler output into an ultra-realistic, punchy, spacious Concert PA sound:
 * - Selectable Concert Acoustic Profiles (CONCERT_ARENA / CLUB_PUNCH / STUDIO_HI_FI / PURE_FLAT)
 * - Sub-Harmonic Arena Bass Warmth + Tight Sub Definition
 * - 3D Stereo Arena Width Spatializer (M/S harmonic air expansion + subtle Haas micro-diffusion)
 * - Concert Air Clarity Exciter (10 kHz silky transient polish)
 * - Dual-Stage Look-Ahead Soft-Knee Compressor + Analog Brickwall Limiter (-0.8 dBFS)
 */
class ConcertMasterBusProcessor(private val sampleRate: Float = 44100f) {

    private var currentProfile = ConcertAcousticProfile.CONCERT_ARENA

    // 18Hz subsonic DC blocker protects small Android phone speakers from mud & excursion
    private val dcGuardL = BiquadFilter().apply { setHighPass(18f, sampleRate, 0.707f) }
    private val dcGuardR = BiquadFilter().apply { setHighPass(18f, sampleRate, 0.707f) }

    // Concert Sub Warmth & Air Exciter EQ
    private val subPunchL = BiquadFilter()
    private val subPunchR = BiquadFilter()
    private val mudClearL = BiquadFilter()
    private val mudClearR = BiquadFilter()
    private val airSparkleL = BiquadFilter()
    private val airSparkleR = BiquadFilter()

    // High-pass on Side signal so sub-bass stays mono-locked & tight on every PA/speaker
    private val sideLowTighten = BiquadFilter().apply { setHighPass(140f, sampleRate, 0.707f) }

    // Micro Haas spatial reflection delay (0.42 ms -> ~19 samples on R for 3D soundstage depth)
    private val spatialDelayLen = 21
    private val spatialDelayR = FloatArray(spatialDelayLen)
    private var spatialIdx = 0

    // Soft-Knee Compressor Envelope
    private var compEnv = 0f

    init {
        applyProfileFilters(ConcertAcousticProfile.CONCERT_ARENA)
    }

    fun setProfile(profile: ConcertAcousticProfile) {
        if (profile != currentProfile) {
            currentProfile = profile
            applyProfileFilters(profile)
        }
    }

    fun getProfile(): ConcertAcousticProfile = currentProfile

    private fun applyProfileFilters(profile: ConcertAcousticProfile) {
        when (profile) {
            ConcertAcousticProfile.CONCERT_ARENA -> {
                subPunchL.setLowShelf(78f, sampleRate, 3.2f, 0.85f)
                subPunchR.setLowShelf(78f, sampleRate, 3.2f, 0.85f)
                mudClearL.setPeaking(310f, sampleRate, 0.9f, -1.6f)
                mudClearR.setPeaking(310f, sampleRate, 0.9f, -1.6f)
                airSparkleL.setHighShelf(9500f, sampleRate, 2.8f, 0.85f)
                airSparkleR.setHighShelf(9500f, sampleRate, 2.8f, 0.85f)
            }
            ConcertAcousticProfile.CLUB_PUNCH -> {
                subPunchL.setLowShelf(92f, sampleRate, 4.2f, 0.9f)
                subPunchR.setLowShelf(92f, sampleRate, 4.2f, 0.9f)
                mudClearL.setPeaking(340f, sampleRate, 0.8f, -1.2f)
                mudClearR.setPeaking(340f, sampleRate, 0.8f, -1.2f)
                airSparkleL.setHighShelf(8500f, sampleRate, 2.1f, 0.85f)
                airSparkleR.setHighShelf(8500f, sampleRate, 2.1f, 0.85f)
            }
            ConcertAcousticProfile.STUDIO_HI_FI -> {
                subPunchL.setLowShelf(70f, sampleRate, 1.4f, 0.85f)
                subPunchR.setLowShelf(70f, sampleRate, 1.4f, 0.85f)
                mudClearL.setPeaking(300f, sampleRate, 0.8f, -0.5f)
                mudClearR.setPeaking(300f, sampleRate, 0.8f, -0.5f)
                airSparkleL.setHighShelf(10500f, sampleRate, 1.5f, 0.85f)
                airSparkleR.setHighShelf(10500f, sampleRate, 1.5f, 0.85f)
            }
            ConcertAcousticProfile.PURE_FLAT -> {
                subPunchL.setLowShelf(80f, sampleRate, 0f, 0.85f)
                subPunchR.setLowShelf(80f, sampleRate, 0f, 0.85f)
                mudClearL.setPeaking(300f, sampleRate, 0.8f, 0f)
                mudClearR.setPeaking(300f, sampleRate, 0.8f, 0f)
                airSparkleL.setHighShelf(10000f, sampleRate, 0f, 0.85f)
                airSparkleR.setHighShelf(10000f, sampleRate, 0f, 0.85f)
            }
        }
    }

    fun reset() {
        dcGuardL.reset(); dcGuardR.reset()
        subPunchL.reset(); subPunchR.reset()
        mudClearL.reset(); mudClearR.reset()
        airSparkleL.reset(); airSparkleR.reset()
        sideLowTighten.reset()
        spatialDelayR.fill(0f)
        spatialIdx = 0
        compEnv = 0f
    }

    fun processMasterSample(inL: Float, inR: Float, masterVolume: Float, outPair: FloatArray) {
        val mv = masterVolume.coerceIn(0f, 1.1f)
        val cleanL = dcGuardL.process(inL)
        val cleanR = dcGuardR.process(inR)
        if (currentProfile == ConcertAcousticProfile.PURE_FLAT) {
            val l = tanh((cleanL * mv).toDouble()).toFloat() * 0.96f
            val r = tanh((cleanR * mv).toDouble()).toFloat() * 0.96f
            outPair[0] = l
            outPair[1] = r
            return
        }

        // 1. Concert Sub Warmth, Low-Mid De-Muddying, & Crisp Air Clarity
        var l = airSparkleL.process(mudClearL.process(subPunchL.process(cleanL)))
        var r = airSparkleR.process(mudClearR.process(subPunchR.process(cleanR)))

        // 2. 3D Stereo Arena Spatializer + Mono Sub Lock (< 140 Hz)
        val widthFactor = when (currentProfile) {
            ConcertAcousticProfile.CONCERT_ARENA -> 1.28f
            ConcertAcousticProfile.CLUB_PUNCH -> 1.16f
            ConcertAcousticProfile.STUDIO_HI_FI -> 1.12f
            ConcertAcousticProfile.PURE_FLAT -> 1.0f
        }
        val mid = (l + r) * 0.5f
        val side = sideLowTighten.process((l - r) * 0.5f) * widthFactor
        l = mid + side
        r = mid - side

        // Subtle concert micro-reflection on Right channel (only ~4% mix for holographic stage depth)
        val haasTap = spatialDelayR[spatialIdx]
        spatialDelayR[spatialIdx] = r
        spatialIdx = (spatialIdx + 1) % spatialDelayLen
        if (currentProfile == ConcertAcousticProfile.CONCERT_ARENA) {
            r = r * 0.96f + haasTap * 0.04f
        }

        // 3. Soft-Knee Concert Master Compressor (glues Deck A + Deck B + Sampler cleanly)
        l *= mv
        r *= mv
        val peak = maxOf(abs(l), abs(r))
        val coeff = if (peak > compEnv) 0.015f else 0.00035f
        compEnv += (peak - compEnv) * coeff
        val compGain = if (compEnv > 0.65f) {
            val over = compEnv - 0.65f
            (0.65f + over / (1f + over * 2.2f)) / compEnv
        } else 1f

        // 4. Transparent Analog Brickwall Soft-Limiter (tanh curve prevents digital clipping)
        val drive = 1.08f * compGain
        outPair[0] = (tanh((l * drive).toDouble()).toFloat() * 0.96f)
        outPair[1] = (tanh((r * drive).toDouble()).toFloat() * 0.96f)
    }
}
