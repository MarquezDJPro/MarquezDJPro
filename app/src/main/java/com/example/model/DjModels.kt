package com.example.model

enum class DeckId(val vdjIndex: Int, val label: String) {
    A(1, "A"),
    B(2, "B")
}

enum class JogMode(val label: String) {
    SCRATCH("SCRATCH"),
    PITCH_BEND("NUDGE")
}

enum class PadMode(val label: String) {
    HOT_CUE("HOT CUE"),
    LOOP("LOOP"),
    BEAT_ROLL("BEAT ROLL")
}

enum class MixerChannelMode(val label: String) {
    EQ("3-BAND EQ"),
    FX("FX PAD"),
    CROSSOVER("X-OVER")
}

enum class CenterBayMode(val label: String) {
    WAVEFORMS("Waveforms"),
    LOOP_TOOLS("Loop / Slip"),
    EQ_MIXER("EQ & Master"),
    FX_CROSSOVER("FX Pad")
}

enum class BottomPadDockMode(val label: String) {
    SPLIT("SPLIT 4+4"),
    SAMPLER_8("SAMPLER"),
    HOT_CUES_8("HOT CUES")
}

enum class CrossoverMode(val label: String, val vdjValue: String) {
    FULL("FULL", "full"),
    LOW_SWAP("LOW SWAP", "low_swap"),
    HI_PASS("HI-PASS", "hi_pass"),
    THREE_WAY("3-WAY", "3way")
}

enum class VideoMixMode(val label: String, val vdjName: String) {
    BLEND("BLEND", "fade"),
    WIPE_LR("WIPE L/R", "wipe"),
    SPLIT("SPLIT", "split"),
    ZOOM("ZOOM", "zoom")
}

data class SamplerPadInfo(
    val slot: Int,
    val name: String = "EMPTY",
    val isLoaded: Boolean = false,
    val isPlaying: Boolean = false,
    val filePath: String = ""
)

enum class ExtensionCategory(val label: String) {
    MAPPINGS("MIDI Mappings"),
    SAMPLER("Sampler Pack"),
    MACROS("VDJ Macros"),
    VIDEO_FX("Video FX")
}

data class ExtensionItem(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val category: ExtensionCategory,
    val sizeLabel: String,
    val downloadUrl: String = "",
    val isInstalled: Boolean = false,
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val localPath: String = ""
)

enum class StemType(val label: String, val shortLabel: String, val vdjName: String) {
    VOCAL("Vocal", "VOX", "Vocal"),
    INSTRUMENTS("Instruments", "INST", "Instru"),
    BASS("Bass", "BASS", "Bass"),
    DRUMS("Drums", "DRUM", "Drums")
}

data class StemsState(
    val vocalLevel: Float = 1f,
    val instrumentsLevel: Float = 1f,
    val bassLevel: Float = 1f,
    val drumsLevel: Float = 1f,
    val vocalMuted: Boolean = false,
    val instrumentsMuted: Boolean = false,
    val bassMuted: Boolean = false,
    val drumsMuted: Boolean = false
) {
    fun levelOf(type: StemType): Float = when (type) {
        StemType.VOCAL -> vocalLevel
        StemType.INSTRUMENTS -> instrumentsLevel
        StemType.BASS -> bassLevel
        StemType.DRUMS -> drumsLevel
    }

    fun isMuted(type: StemType): Boolean = when (type) {
        StemType.VOCAL -> vocalMuted
        StemType.INSTRUMENTS -> instrumentsMuted
        StemType.BASS -> bassMuted
        StemType.DRUMS -> drumsMuted
    }

    val isAcapella: Boolean
        get() = !vocalMuted && instrumentsMuted && bassMuted && drumsMuted

    val isInstrumental: Boolean
        get() = vocalMuted && !instrumentsMuted && !bassMuted && !drumsMuted
}

enum class StemFxTarget(val label: String, val vdjTarget: String) {
    ALL("ALL", ""),
    VOCAL("VOX", "stemfx:vocal"),
    DRUMS("DRUM", "stemfx:drums")
}

enum class CrossfaderCurve(val label: String, val vdjValue: String) {
    SMOOTH("Smooth", "smooth"),
    SHARP("Sharp", "linear"),
    CUT("Cut", "scratch")
}

enum class EffectType(val label: String, val vdjName: String) {
    ECHO("Echo", "echo"),
    REVERB("Reverb", "reverb"),
    FLANGER("Flanger", "flanger"),
    FILTER_SWEEP("Filter Sweep", "filter")
}

enum class LibrarySortMode(val label: String) {
    TITLE("Title"),
    BPM("BPM"),
    KEY("Key"),
    ENERGY("Energy")
}

data class HotCuePad(
    val index: Int, // 1..8
    val label: String = "CUE $index",
    val isSet: Boolean = false,
    val positionSeconds: Double = 0.0
)

data class DeckState(
    val deckId: DeckId,
    val title: String = "",
    val artist: String = "",
    val bpm: Double = 0.0,
    val musicalKey: String = "--",
    val keyShiftSemitones: Int = 0,
    val elapsedSeconds: Double = 0.0,
    val totalSeconds: Double = 0.0,
    val isPlaying: Boolean = false,
    val isCueing: Boolean = false,
    val isSyncEnabled: Boolean = false,
    val isKeyLockEnabled: Boolean = true,
    val isSlipModeEnabled: Boolean = false,
    val pitchPercent: Float = 0f, // -16f..+16f
    val loopActive: Boolean = false,
    val loopSizeBeats: Float = 4f,
    val loopStartSeconds: Double = 0.0,
    val loopEndSeconds: Double = 0.0,
    val loopInSet: Boolean = false,
    val loopOutSet: Boolean = false,
    val padMode: PadMode = PadMode.HOT_CUE,
    val hotCues: List<HotCuePad> = (1..8).map { HotCuePad(it) },
    val jogMode: JogMode = JogMode.SCRATCH,
    val jogAngleDegrees: Float = 0f,
    val eqHigh: Float = 0.5f,
    val eqMid: Float = 0.5f,
    val eqLow: Float = 0.5f,
    val eqHighKill: Boolean = false,
    val eqMidKill: Boolean = false,
    val eqLowKill: Boolean = false,
    val filter: Float = 0.5f,
    val gain: Float = 0.5f,
    val volume: Float = 0.85f,
    val stems: StemsState = StemsState(),
    val waveformPeaks: List<Float> = emptyList(),
    val waveProfile: com.example.audio.waveform.TrackMultiWaveProfile? = null,
    val mediaUri: String? = null,
    val isVideo: Boolean = false,
    val isPflActive: Boolean = false,
    val stepGatePreset: com.example.audio.StepGatePreset = com.example.audio.StepGatePreset.OFF,
    val customGateSteps: List<Float> = listOf(1f, 0.18f, 1f, 0.18f, 1f, 1f, 0.18f, 0.85f),
    val stepGateDepth: Float = 0.85f,
    val isVinylBraking: Boolean = false
) {
    val effectiveBpm: Double
        get() = if (bpm > 0.0) bpm * (1.0 + pitchPercent / 100.0) else 0.0

    val remainingSeconds: Double
        get() = (totalSeconds - elapsedSeconds).coerceAtLeast(0.0)

    val progressFraction: Float
        get() = if (totalSeconds > 0.0) (elapsedSeconds / totalSeconds).toFloat().coerceIn(0f, 1f) else 0f
}

data class MixerState(
    val channelMode: MixerChannelMode = MixerChannelMode.EQ,
    val centerBayMode: CenterBayMode = CenterBayMode.WAVEFORMS,
    val bottomPadDockMode: BottomPadDockMode = BottomPadDockMode.SPLIT,
    val autoMixEnabled: Boolean = false,
    val crossfader: Float = 0.5f, // 0f = full Deck A, 1f = full Deck B
    val crossfaderCurve: CrossfaderCurve = CrossfaderCurve.SMOOTH,
    val masterVolume: Float = 0.85f,
    val samplerVolume: Float = 0.85f,
    val crossoverMode: CrossoverMode = CrossoverMode.THREE_WAY,
    val crossoverLowHz: Float = 250f,
    val crossoverHighHz: Float = 3200f,
    val videoMixMode: VideoMixMode = VideoMixMode.BLEND,
    val videoLinkCrossfader: Boolean = true,
    val videoCrossfader: Float = 0.5f,
    val selectedEffect: EffectType = EffectType.ECHO,
    val effectActive: Boolean = false,
    val effectWetDry: Float = 0.45f,
    val effectParamX: Float = 0.5f,
    val effectBeatSync: String = "1/2",
    val effectStemTarget: StemFxTarget = StemFxTarget.ALL,
    val concertProfile: com.example.audio.ConcertAcousticProfile = com.example.audio.ConcertAcousticProfile.CONCERT_ARENA,
    val isAutoFading: Boolean = false
)

sealed class ConnectionState {
    data class Disconnected(val reason: String? = null) : ConnectionState()
    data object Discovering : ConnectionState()
    data class Connecting(val host: String, val port: Int) : ConnectionState()
    data class Connected(
        val host: String,
        val port: Int,
        val latencyMs: Long,
        val serverInfo: String = "VirtualDJ Network Control"
    ) : ConnectionState()

    data class Reconnecting(
        val host: String,
        val port: Int,
        val attempt: Int,
        val lastError: String
    ) : ConnectionState()

    data class Lost(
        val host: String,
        val port: Int,
        val errorMessage: String
    ) : ConnectionState()
}

data class DiscoveredHost(
    val name: String,
    val ip: String,
    val port: Int,
    val source: String
)

data class LibraryTrack(
    val id: String,
    val title: String,
    val artist: String,
    val bpm: Double,
    val musicalKey: String,
    val energy: Int, // 1..10
    val durationSeconds: Int,
    val crateName: String,
    val filePath: String,
    val lastLoadedAt: Long = 0L,
    val mediaUri: String = "",
    val isVideo: Boolean = false
)

data class SessionLogEntry(
    val id: Long = 0L,
    val timestampMillis: Long,
    val deckId: DeckId,
    val title: String,
    val artist: String,
    val bpm: Double,
    val musicalKey: String,
    val notes: String = ""
)

enum class RecordingTarget(val label: String) {
    PHONE("Phone (WAV)"),
    COMPUTER("Computer (VDJ)")
}

sealed class RecordingState {
    data object Idle : RecordingState()
    data class RecordingPhone(
        val filePath: String,
        val fileName: String,
        val elapsedSeconds: Long,
        val peakLevel: Float
    ) : RecordingState()

    data class RecordingComputer(
        val elapsedSeconds: Long
    ) : RecordingState()

    data class Error(val message: String) : RecordingState()
}

data class RecordingInfo(
    val id: Long = 0L,
    val fileName: String,
    val filePath: String,
    val target: RecordingTarget,
    val durationSeconds: Long,
    val createdAtMillis: Long,
    val sizeBytes: Long
)

enum class ControllerTransport(val label: String) {
    USB_OTG("USB OTG"),
    ANDROID_MIDI_USB("USB MIDI"),
    ANDROID_MIDI_BLE("Bluetooth MIDI")
}

data class ControllerDeviceInfo(
    val id: String,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val transport: ControllerTransport,
    val isConnected: Boolean,
    val hasPermission: Boolean = true
)

enum class MidiMessageType(val label: String) {
    NOTE_ON("Note"),
    CONTROL_CHANGE("CC"),
    PITCH_BEND("Pitch Bend")
}

enum class DeckTarget(val label: String) {
    DECK_A("Deck A"),
    DECK_B("Deck B"),
    MASTER("Master / Global")
}

enum class VdjAction(val label: String, val isContinuous: Boolean = false) {
    PLAY_PAUSE("Play / Pause"),
    CUE("Cue"),
    SYNC("Sync"),
    KEY_LOCK("Key Lock"),
    SLIP_MODE("Slip Mode"),
    INSTANT_DOUBLE("Instant Double"),
    KEY_SHIFT_UP("Key Shift +1"),
    KEY_SHIFT_DOWN("Key Shift -1"),
    PITCH_FADER("Tempo / Pitch Fader", true),
    JOG_WHEEL("Jog Wheel", true),
    JOG_TOUCH("Jog Touch"),
    LOOP_IN("Loop In"),
    LOOP_OUT("Loop Out"),
    LOOP_TOGGLE("Loop Toggle"),
    LOOP_HALF("Loop Halve"),
    LOOP_DOUBLE("Loop Double"),
    BEAT_JUMP_BACK("Beat Jump -4"),
    BEAT_JUMP_FWD("Beat Jump +4"),
    HOT_CUE_1("Hot Cue 1"),
    HOT_CUE_2("Hot Cue 2"),
    HOT_CUE_3("Hot Cue 3"),
    HOT_CUE_4("Hot Cue 4"),
    HOT_CUE_5("Hot Cue 5"),
    HOT_CUE_6("Hot Cue 6"),
    HOT_CUE_7("Hot Cue 7"),
    HOT_CUE_8("Hot Cue 8"),
    STEM_VOCAL_LEVEL("Stem Vocal Level", true),
    STEM_INST_LEVEL("Stem Instruments Level", true),
    STEM_BASS_LEVEL("Stem Bass Level", true),
    STEM_DRUMS_LEVEL("Stem Drums Level", true),
    STEM_VOCAL_MUTE("Stem Vocal Mute"),
    STEM_INST_MUTE("Stem Instruments Mute"),
    STEM_BASS_MUTE("Stem Bass Mute"),
    STEM_DRUMS_MUTE("Stem Drums Mute"),
    STEM_ACAPELLA("Stem Acapella"),
    STEM_INSTRUMENTAL("Stem Instrumental"),
    EQ_HIGH("EQ High", true),
    EQ_MID("EQ Mid", true),
    EQ_LOW("EQ Low", true),
    EQ_HIGH_KILL("EQ High Kill"),
    EQ_MID_KILL("EQ Mid Kill"),
    EQ_LOW_KILL("EQ Low Kill"),
    FILTER("Channel Filter", true),
    GAIN("Channel Gain", true),
    VOLUME("Channel Volume", true),
    CROSSFADER("Crossfader", true),
    MASTER_VOLUME("Master Volume", true),
    AUTO_FADE_A("Auto-Fade to A"),
    AUTO_FADE_B("Auto-Fade to B"),
    FX_TOGGLE("FX Active Toggle"),
    FX_WET_DRY("FX Wet / Dry", true),
    BROWSER_SCROLL_UP("Browser Scroll Up"),
    BROWSER_SCROLL_DOWN("Browser Scroll Down"),
    LOAD_TRACK("Load Selected Track"),
    PFL_CUE("Headphone Cue (PFL)")
}

data class MidiMappingEntry(
    val id: String,
    val messageType: MidiMessageType,
    val channel: Int, // 0..15
    val data1: Int,   // note or CC number (0..127)
    val action: VdjAction,
    val deckTarget: DeckTarget,
    val isRelative: Boolean = false
)

data class ControllerMappingProfile(
    val id: String,
    val name: String,
    val devicePattern: String,
    val vendorId: Int? = null,
    val productId: Int? = null,
    val description: String = "",
    val isBuiltIn: Boolean = false,
    val entries: List<MidiMappingEntry> = emptyList()
)

data class MidiEventLog(
    val timestampMillis: Long,
    val messageType: MidiMessageType,
    val channel: Int,
    val data1: Int,
    val data2: Int,
    val mappedActionLabel: String?
)

data class AppSettings(
    val nightMode: Boolean = false,
    val highContrastMode: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val leftHandedLayout: Boolean = false,
    val autoReconnect: Boolean = true,
    val lastHostIp: String = "",
    val lastHostPort: Int = 80,
    val bearerToken: String = "",
    val activeMappingId: String = "pioneer_ddj_400",
    val pitchRangePercent: Float = 8f,
    val installedExtensions: Set<String> = emptySet(),
    val hasSeenTutorial: Boolean = false,
    val legalAcknowledged: Boolean = false,
    val legalAcknowledgedAtMillis: Long = 0L
)

enum class FeedbackCategory(val label: String) {
    LAYOUT("Layout / UI"),
    AUDIO_DSP("Sound / DSP"),
    STEMS("Stems 2.0"),
    SAMPLER("Sampler / SFX"),
    VIDEO("MP4 Video"),
    MIDI("USB / BLE MIDI"),
    BUG("Bug / Crash")
}

data class BetaFeedbackEntry(
    val id: String,
    val timestampMillis: Long,
    val rating: Int, // 1..5
    val category: FeedbackCategory,
    val message: String,
    val deviceSummary: String
)

data class GeniusStudioState(
    val morphActive: Boolean = false,
    val morphStyle: com.example.audio.MorphTransitionStyle = com.example.audio.MorphTransitionStyle.BASS_SWAP_DROP,
    val morphFromDeck: DeckId = DeckId.A,
    val morphProgress: Float = 0f,
    val morphStatusText: String = "Ready for Autonomous Phrase-Synced Stem Morph",
    val energyTarget: com.example.audio.EnergyFlowTarget = com.example.audio.EnergyFlowTarget.PEAK_HOUR,
    val micEnabled: Boolean = false,
    val micAutoDuck: Boolean = true,
    val micGain: Float = 1.0f,
    val micLevel: Float = 0f,
    val micIsDucking: Boolean = false
)
