package com.example.audio

import com.example.BuildConfig

data class RegisteredEngineInfo(
    val id: String,
    val name: String,
    val category: String,
    val version: String,
    val summary: String
)

/**
 * Central Engine Registry wired directly to BuildConfig.VERSION_NAME & VERSION_CODE
 * so every DSP, Analysis, Visual, Sampler, Media, MIDI, and Library engine automatically
 * stays stamped and updated in sync on every version release.
 */
object MarquezEngineRegistry {

    val activeEngineVersion: String
        get() = "v${BuildConfig.VERSION_NAME} (rev.${BuildConfig.VERSION_CODE})"

    fun getAllEngines(): List<RegisteredEngineInfo> {
        val ver = activeEngineVersion
        return listOf(
            RegisteredEngineInfo(
                id = "stem_engine",
                name = "Real-Time 4-Stem Separation Engine",
                category = "DSP / Stems",
                version = ver,
                summary = "LR4 24dB/oct phase-coherent 4-band split (145/360/4400Hz) + M/S vocal sibilance guard & transient drum mask"
            ),
            RegisteredEngineInfo(
                id = "concert_master",
                name = "Concert Master Acoustic Bus Engine",
                category = "Mastering DSP",
                version = ver,
                summary = "18Hz sub-clean DC blocker, Arena/Club/Studio profiles, M/S sub-mono spatializer & soft-knee brickwall limiter"
            ),
            RegisteredEngineInfo(
                id = "channel_strip",
                name = "32-bit Concert Deck Channel Strip",
                category = "Per-Deck DSP",
                version = ver,
                summary = "3-Band Isolator EQ + kills, resonant 24dB LPF/HPF filter, 3-way crossover & BPM-synced stereo FX"
            ),
            RegisteredEngineInfo(
                id = "pcm_audio",
                name = "Stereo Concert PCM Audio Engine",
                category = "Audio Playback",
                version = ver,
                summary = "44.1kHz dual-deck decoded PCM ring-buffer mixer with realtime pitch/varispeed & vinyl scratch physics"
            ),
            RegisteredEngineInfo(
                id = "session_dsp",
                name = "Android AudioFX Session DSP Engine",
                category = "Hardware FX",
                version = ver,
                summary = "Zero-latency Equalizer, BassBoost, Virtualizer, PresetReverb & API 28+ DynamicsProcessing limiter"
            ),
            RegisteredEngineInfo(
                id = "wave_analysis",
                name = "Multi-Band Wave, BPM, Key & Energy Engine",
                category = "MIR Analysis",
                version = ver,
                summary = "160-slice audio decoder, onset BPM autocorrelation, 12-bin Camelot chromagram key & E1-E10 loudness meter"
            ),
            RegisteredEngineInfo(
                id = "master_scope",
                name = "Concert Master 16-Band Oscilloscope Engine",
                category = "Visual Telemetry",
                version = ver,
                summary = "Realtime 16-band spectrum, stereo L/R RMS VU, and dual waveform phase monitor"
            ),
            RegisteredEngineInfo(
                id = "sampler_engine",
                name = "Zero-Static Custom Audio Sampler Engine",
                category = "Performance Pads",
                version = ver,
                summary = "44.1kHz 8-pad AudioTrack mixer with click-free soft envelope & pre-assign TEST AUDIO check"
            ),
            RegisteredEngineInfo(
                id = "test_audio",
                name = "Built-In Concert Test Audio Synthesizer",
                category = "Sound Check",
                version = ver,
                summary = "100% original zero-copyright 124 BPM stereo concert loop & speaker sweep for instant sound testing"
            ),
            RegisteredEngineInfo(
                id = "genius_engine",
                name = "Genius Morph, Harmonic & Step-Gate Engine",
                category = "Autonomous DJ",
                version = ver,
                summary = "Phrase-synced Stem Morph transitions, Camelot energy flow recommender, trance step-gate & vinyl brake"
            ),
            RegisteredEngineInfo(
                id = "club_mic",
                name = "Live Club Mic & Auto-Ducker Engine",
                category = "Vocal Booth",
                version = ver,
                summary = "Low-latency MC microphone capture with automatic talkover music ducking"
            ),
            RegisteredEngineInfo(
                id = "auto_scanner",
                name = "Zero-Folder Auto-Find Media Engine",
                category = "In-App Explorer",
                version = ver,
                summary = "Automatic in-app audio/MP4/crate indexer with pre-play BPM, Key & Energy enrichment"
            ),
            RegisteredEngineInfo(
                id = "video_engine",
                name = "MP4 Video Mix & Dual-Surface Engine",
                category = "Video DJ",
                version = ver,
                summary = "Dual MediaPlayer surface composer with blend, wipe, split, zoom & crossfader video linking"
            ),
            RegisteredEngineInfo(
                id = "midi_engine",
                name = "USB OTG & Bluetooth MIDI Learn Engine",
                category = "Hardware Control",
                version = ver,
                summary = "Class-compliant USB & BLE MIDI packet parser, live MIDI Learn & JSON profile import/export"
            ),
            RegisteredEngineInfo(
                id = "recorder_engine",
                name = "Studio WAV Set Recorder & Cloud Sync",
                category = "Recording & Cloud",
                version = ver,
                summary = "Live WAV recording with timer/log export & optional Google Cloud project/crate backup"
            )
        )
    }
}
