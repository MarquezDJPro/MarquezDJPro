package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.annotation.RequiresApi
import com.example.model.CrossoverMode
import com.example.model.DeckState
import com.example.model.EffectType
import com.example.model.MixerState
import com.example.model.StemFxTarget
import com.example.model.StemsState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Real-time per-deck Android Audio DSP processor attached to MediaPlayer.audioSessionId.
 * Turns 3-Band EQ, EQ Kills, resonant LPF/HPF Filter, Crossover, Stems 2.0 isolation + clarity makeup,
 * Gain Trim, live LFO Audio FX (Reverb / Filter Sweep / Echo shimmer / Flanger comb sweep),
 * and Master Anti-Clip Limiter into audible studio-grade audio shaping.
 */
class DeckAudioDspEngine {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: Any? = null

    private var eqBandCount: Int = 0
    private var eqBandCentersHz: IntArray = IntArray(0)
    private var eqMinLevelMb: Short = -1500
    private var eqMaxLevelMb: Short = 1500

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (currentSessionId == audioSessionId && equalizer != null) return
        release()
        currentSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId).apply { enabled = true }
            val bands = eq.numberOfBands.toInt().coerceAtLeast(0)
            val range = eq.bandLevelRange
            eqMinLevelMb = range.getOrElse(0) { (-1500).toShort() }
            eqMaxLevelMb = range.getOrElse(1) { 1500.toShort() }
            eqBandCount = bands
            eqBandCentersHz = IntArray(bands) { b ->
                runCatching { eq.getCenterFreq(b.toShort()) / 1000 }.getOrDefault(1000)
            }
            equalizer = eq
        }

        runCatching {
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = true
                if (strengthSupported) setStrength(180)
            }
        }

        runCatching {
            virtualizer = Virtualizer(0, audioSessionId).apply {
                enabled = true
                if (strengthSupported) setStrength(160)
            }
        }

        runCatching {
            presetReverb = PresetReverb(0, audioSessionId).apply {
                preset = PresetReverb.PRESET_NONE
                enabled = false
            }
        }

        runCatching {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                setTargetGain(0)
                enabled = true
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing = Api28LimiterHelper.createAntiClipLimiter(audioSessionId)
        }
    }

    fun applyDeckAndMixDsp(deck: DeckState, mixer: MixerState) {
        if (currentSessionId <= 0) return

        // 1. 5-Band Hardware Equalizer: 3-Band EQ + Kills + Filter + Stems 2.0 + Crossover + FX
        equalizer?.let { eq ->
            val minMb = eqMinLevelMb.toFloat()
            val maxMb = eqMaxLevelMb.toFloat().coerceAtLeast(300f)

            for (bandIdx in 0 until eqBandCount) {
                val freqHz = eqBandCentersHz.getOrElse(bandIdx) { 1000 }
                val targetMb = computeBandMillibels(
                    freqHz = freqHz,
                    deck = deck,
                    mixer = mixer,
                    minMb = minMb,
                    maxMb = maxMb
                )
                runCatching {
                    eq.setBandLevel(
                        bandIdx.toShort(),
                        targetMb.roundToInt().coerceIn(eqMinLevelMb.toInt(), eqMaxLevelMb.toInt()).toShort()
                    )
                }
            }
        }

        // 2. BassBoost: tight sub punch when Bass stem & Low EQ are active
        bassBoost?.let { bb ->
            if (bb.strengthSupported) {
                val lowStrength = if (deck.eqLowKill || deck.stems.bassMuted) {
                    0
                } else {
                    val eqFactor = ((deck.eqLow - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    val bassFactor = deck.stems.bassLevel.coerceIn(0f, 1f)
                    val fltAtten = if (deck.filter > 0.56f) (1f - (deck.filter - 0.56f) * 2.2f).coerceIn(0f, 1f) else 1f
                    (110f + eqFactor * 440f * bassFactor * fltAtten).roundToInt().coerceIn(0, 650)
                }
                runCatching { bb.setStrength(lowStrength.toShort()) }
            }
        }

        // 3. Stereo Stage Virtualizer (subtle club width + wider during Flanger / Reverb / Echo)
        virtualizer?.let { virt ->
            if (virt.strengthSupported) {
                val fxWide = if (mixer.effectActive &&
                    (mixer.selectedEffect == EffectType.FLANGER || mixer.selectedEffect == EffectType.REVERB || mixer.selectedEffect == EffectType.ECHO)
                ) {
                    (220f + mixer.effectWetDry * 500f).roundToInt()
                } else {
                    150
                }
                runCatching { virt.setStrength(fxWide.coerceIn(0, 800).toShort()) }
            }
        }

        // 4. Real-Time Reverb FX when REVERB or ECHO shimmer is active
        presetReverb?.let { rev ->
            runCatching {
                val reverbNeed = mixer.effectActive &&
                    (mixer.selectedEffect == EffectType.REVERB || mixer.selectedEffect == EffectType.ECHO) &&
                    mixer.effectWetDry > 0.08f
                if (reverbNeed) {
                    val preset = when {
                        mixer.selectedEffect == EffectType.ECHO && mixer.effectWetDry > 0.5f -> PresetReverb.PRESET_LARGEHALL
                        mixer.selectedEffect == EffectType.ECHO -> PresetReverb.PRESET_LARGEROOM
                        mixer.effectWetDry > 0.72f -> PresetReverb.PRESET_LARGEHALL
                        mixer.effectWetDry > 0.42f -> PresetReverb.PRESET_MEDIUMHALL
                        else -> PresetReverb.PRESET_SMALLROOM
                    }
                    if (rev.preset != preset) rev.preset = preset
                    if (!rev.enabled) rev.enabled = true
                } else if (rev.enabled) {
                    rev.enabled = false
                }
            }
        }

        // 5. Gain / Trim + Vocal Acapella Presence Makeup + Anti-Clip Club Headroom
        loudnessEnhancer?.let { le ->
            runCatching {
                val gainBoostMb = if (deck.gain > 0.52f) {
                    ((deck.gain - 0.5f) * 1100f).roundToInt().coerceIn(0, 550)
                } else {
                    0
                }
                val masterPunchMb = if (mixer.masterVolume > 0.85f) {
                    ((mixer.masterVolume - 0.85f) * 800f).roundToInt().coerceIn(0, 140)
                } else 0
                val acapellaMakeupMb = if (deck.stems.isAcapella) 180 else 0
                le.setTargetGain(gainBoostMb + masterPunchMb + acapellaMakeupMb)
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { presetReverb?.release() }
        runCatching { loudnessEnhancer?.release() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Api28LimiterHelper.release(dynamicsProcessing)
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
        presetReverb = null
        loudnessEnhancer = null
        dynamicsProcessing = null
        currentSessionId = 0
        eqBandCount = 0
        eqBandCentersHz = IntArray(0)
    }

    companion object {
        /**
         * Computes a channel output multiplier from active stems so muting ALL 4 stems
         * (or lowering all stem faders) silences the channel cleanly instead of leaking
         * residual audio through -15 dB equalizer floor.
         */
        fun computeStemOutputMultiplier(stems: StemsState): Float {
            val v = if (stems.vocalMuted) 0f else stems.vocalLevel.coerceIn(0f, 1f)
            val i = if (stems.instrumentsMuted) 0f else stems.instrumentsLevel.coerceIn(0f, 1f)
            val b = if (stems.bassMuted) 0f else stems.bassLevel.coerceIn(0f, 1f)
            val d = if (stems.drumsMuted) 0f else stems.drumsLevel.coerceIn(0f, 1f)

            val maxActive = maxOf(v, i, b, d)
            if (maxActive <= 0.01f) return 0f

            val weightedEnergy = v * 0.28f + i * 0.26f + b * 0.23f + d * 0.23f
            return (weightedEnergy * 0.45f + maxActive * 0.55f).coerceIn(0f, 1f)
        }

        /**
         * Computes deterministic hardware EQ millibels for any center frequency given deck EQ,
         * Filter, Stems 2.0 isolation, Crossover mode, and live LFO XY FX pad parameters.
         */
        fun computeBandMillibels(
            freqHz: Int,
            deck: DeckState,
            mixer: MixerState,
            minMb: Float,
            maxMb: Float
        ): Float {
            var dbOffset = 0f
            val stems = deck.stems

            // 3-Band EQ & Kill
            when {
                freqHz <= 280 -> {
                    dbOffset += if (deck.eqLowKill) -15f else ((deck.eqLow - 0.5f) * 2f) * if (deck.eqLow < 0.5f) 14f else 6f
                }
                freqHz <= 2400 -> {
                    dbOffset += if (deck.eqMidKill) -15f else ((deck.eqMid - 0.5f) * 2f) * if (deck.eqMid < 0.5f) 14f else 5.5f
                }
                else -> {
                    dbOffset += if (deck.eqHighKill) -15f else ((deck.eqHigh - 0.5f) * 2f) * if (deck.eqHigh < 0.5f) 14f else 6f
                }
            }

            // Channel Filter (bipolar at 0.5: < 0.46 = LPF cutting highs, > 0.54 = HPF cutting lows)
            val fltDelta = deck.filter - 0.5f
            if (fltDelta < -0.04f) {
                val depth = ((-fltDelta - 0.04f) / 0.46f).coerceIn(0f, 1f)
                val cutoffHz = 16000f * (1f - depth * 0.94f)
                if (freqHz > cutoffHz) {
                    val ratio = ((freqHz - cutoffHz) / (16000f - cutoffHz).coerceAtLeast(100f)).coerceIn(0f, 1f)
                    dbOffset -= 15f * ratio * depth.coerceAtLeast(0.35f)
                } else if (abs(freqHz - cutoffHz) < cutoffHz * 0.45f) {
                    dbOffset += 2.8f * depth
                }
            } else if (fltDelta > 0.04f) {
                val depth = ((fltDelta - 0.04f) / 0.46f).coerceIn(0f, 1f)
                val cutoffHz = 60f + depth * 4400f
                if (freqHz < cutoffHz) {
                    val ratio = ((cutoffHz - freqHz) / cutoffHz.coerceAtLeast(60f)).coerceIn(0f, 1f)
                    dbOffset -= 15f * ratio * depth.coerceAtLeast(0.35f)
                } else if (abs(freqHz - cutoffHz) < cutoffHz * 0.45f) {
                    dbOffset += 2.8f * depth
                }
            }

            // Stems 2.0 Frequency Shaping (Vocal / Instruments / Bass / Drums) with Acapella formant focus
            when {
                freqHz <= 180 -> {
                    val bassW = if (stems.bassMuted) 0f else stems.bassLevel
                    val drumKickW = if (stems.drumsMuted) 0f else stems.drumsLevel * 0.30f
                    val level = maxOf(bassW, drumKickW).coerceIn(0f, 1f)
                    dbOffset -= (1f - level) * 15f
                }
                freqHz <= 750 -> {
                    val instW = if (stems.instrumentsMuted) 0f else stems.instrumentsLevel
                    val vocalWarmth = if (stems.vocalMuted) 0f else stems.vocalLevel * 0.22f
                    val level = (instW * 0.85f + vocalWarmth).coerceIn(0f, 1f)
                    dbOffset -= (1f - level) * 14f
                }
                freqHz <= 4200 -> {
                    val vocalW = if (stems.vocalMuted) 0f else stems.vocalLevel
                    val instW = if (stems.instrumentsMuted) 0f else stems.instrumentsLevel
                    val combined = (vocalW * 0.78f + instW * 0.22f).coerceIn(0f, 1f)
                    dbOffset -= (1f - combined) * 14.5f
                    if (stems.isAcapella && vocalW > 0.5f) {
                        dbOffset += 2.4f // Vocal clarity presence lift
                    }
                }
                else -> {
                    val drumW = if (stems.drumsMuted) 0f else stems.drumsLevel
                    val vocalAir = if (stems.vocalMuted) 0f else stems.vocalLevel
                    val combined = (drumW * 0.68f + vocalAir * 0.32f).coerceIn(0f, 1f)
                    dbOffset -= (1f - combined) * 13.5f
                }
            }

            // 3-Band Crossover Mode
            when (mixer.crossoverMode) {
                CrossoverMode.FULL -> Unit
                CrossoverMode.HI_PASS -> {
                    if (freqHz < mixer.crossoverLowHz) dbOffset -= 11f
                }
                CrossoverMode.LOW_SWAP -> {
                    if (freqHz < mixer.crossoverLowHz && deck.eqLow < 0.45f) dbOffset -= 6f
                }
                CrossoverMode.THREE_WAY -> {
                    if (freqHz in mixer.crossoverLowHz.toInt()..mixer.crossoverHighHz.toInt()) {
                        dbOffset += 0.6f
                    }
                }
            }

            // Active XY FX Pad Modulation (Filter Sweep / Echo shimmer / Flanger comb notch)
            if (mixer.effectActive) {
                val wet = mixer.effectWetDry.coerceIn(0f, 1f)
                val targetApplies = when (mixer.effectStemTarget) {
                    StemFxTarget.ALL -> true
                    StemFxTarget.VOCAL -> freqHz in 750..4500
                    StemFxTarget.DRUMS -> freqHz <= 200 || freqHz >= 4500
                }
                if (targetApplies) {
                    when (mixer.selectedEffect) {
                        EffectType.FILTER_SWEEP -> {
                            val center = 140f + mixer.effectParamX * 6800f
                            val distRatio = (abs(freqHz - center) / center.coerceAtLeast(150f)).coerceIn(0f, 1.5f)
                            dbOffset += (4.2f - distRatio * 9.0f) * wet
                        }
                        EffectType.ECHO -> {
                            if (freqHz >= 1200) dbOffset += 2.6f * wet
                        }
                        EffectType.FLANGER -> {
                            val sweepCenter = 350f + mixer.effectParamX * 4200f
                            val dist = abs(freqHz - sweepCenter)
                            if (dist < sweepCenter * 0.42f) {
                                dbOffset -= 5.8f * wet
                            } else if (dist < sweepCenter * 0.85f) {
                                dbOffset += 2.4f * wet
                            }
                        }
                        EffectType.REVERB -> {
                            if (freqHz >= 2000) dbOffset += 1.8f * wet
                        }
                    }
                }
            }

            // Convert dB (-15..+10 dB) into Android millibels (-1500..+1500 mB)
            val mb = dbOffset * 100f
            return mb.coerceIn(minMb, maxMb)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.P)
private object Api28LimiterHelper {
    fun createAntiClipLimiter(audioSessionId: Int): Any? {
        return runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                false, 0,
                false, 0,
                false, 0,
                true
            ).build()
            val dp = DynamicsProcessing(0, audioSessionId, config)
            val limiter = DynamicsProcessing.Limiter(
                true,
                true,
                0,
                2.5f,
                25f,
                4.0f,
                -1.0f,
                0.0f
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = true
            dp
        }.getOrNull()
    }

    fun release(instance: Any?) {
        runCatching {
            (instance as? DynamicsProcessing)?.release()
        }
    }
}
