package com.example

import com.example.controller.MidiMappingEngine
import com.example.controller.ParsedMidiMessage
import com.example.controller.UsbMidiPacketParser
import com.example.data.BuiltInMappings
import com.example.library.DjMediaAutoScanner
import com.example.library.PickerFileType
import com.example.media.DeckVideoPlayerManager
import com.example.model.CrossfaderCurve
import com.example.model.CrossoverMode
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.DeckTarget
import com.example.model.EffectType
import com.example.model.MidiMessageType
import com.example.model.StemFxTarget
import com.example.model.StemType
import com.example.model.StemsState
import com.example.model.VdjAction
import com.example.model.VideoMixMode
import com.example.network.VdjConnectionManager
import com.example.network.VdjScriptBuilder
import com.example.util.CamelotKeyHelper
import com.example.util.HarmonicMatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VdjCoreUnitTest {

    @Test
    fun `vdj script builder produces official network control and stems 2_0 commands`() {
        assertEquals("deck 1 play_pause", VdjScriptBuilder.playPause(DeckId.A))
        assertEquals("deck 2 sync", VdjScriptBuilder.sync(DeckId.B))
        assertEquals("deck 1 pitch_lock on", VdjScriptBuilder.keyLock(DeckId.A, true))
        assertEquals("crossfader 50%", VdjScriptBuilder.crossfader(0.5f))
        assertEquals("effect_active 'echo' on 'stemfx:vocal'", VdjScriptBuilder.effectToggle(EffectType.ECHO, true, StemFxTarget.VOCAL))
        assertEquals("deck 1 stem 'Vocal' 75%", VdjScriptBuilder.stemLevel(DeckId.A, StemType.VOCAL, 0.75f))
        assertEquals("deck 2 mute_stem 'Drums' on", VdjScriptBuilder.stemMute(DeckId.B, StemType.DRUMS, true))
        assertEquals("deck 1 stem_pad 'Vocal' isolate", VdjScriptBuilder.stemIsolateAcapella(DeckId.A))
        assertEquals("deck 2 clone_deck 1", VdjScriptBuilder.cloneDeck(DeckId.B, DeckId.A))
        assertEquals("deck 1 slip_mode on", VdjScriptBuilder.slipMode(DeckId.A, true))
        assertEquals("deck 1 key_move +2", VdjScriptBuilder.keyShift(DeckId.A, 2))
        assertEquals("deck 1 goto 50.0%", VdjScriptBuilder.seekPosition(DeckId.A, 0.5f))
        assertEquals("deck 1 pfl on", VdjScriptBuilder.pfl(DeckId.A, true))
        assertEquals("deck 2 pfl off", VdjScriptBuilder.pfl(DeckId.B, false))
        assertEquals("eq_mode '3way' & param_equal 250 3200", VdjScriptBuilder.crossover(CrossoverMode.THREE_WAY, 250f, 3200f))
        assertEquals("video_crossfader 75%", VdjScriptBuilder.videoCrossfader(0.75f))
        assertEquals("video_transition 'wipe'", VdjScriptBuilder.videoTransition(VideoMixMode.WIPE_LR))
        assertEquals("sampler_volume 80%", VdjScriptBuilder.samplerVolume(0.8f))
        assertEquals(185.0, VdjConnectionManager.parseVdjTimeToSeconds("03:05"), 0.01)
    }

    @Test
    fun `crossfader audio gain curves compute smooth sharp and cut levels`() {
        assertEquals(1f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.A, 0f, CrossfaderCurve.SMOOTH), 0.001f)
        assertEquals(0f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.B, 0f, CrossfaderCurve.SMOOTH), 0.001f)
        assertEquals(0.707f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.A, 0.5f, CrossfaderCurve.SMOOTH), 0.01f)
        assertEquals(0.707f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.B, 0.5f, CrossfaderCurve.SMOOTH), 0.01f)

        assertEquals(0.5f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.A, 0.5f, CrossfaderCurve.SHARP), 0.001f)
        assertEquals(0.5f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.B, 0.5f, CrossfaderCurve.SHARP), 0.001f)

        assertEquals(1f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.A, 0.5f, CrossfaderCurve.CUT), 0.001f)
        assertEquals(0f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.A, 0.96f, CrossfaderCurve.CUT), 0.001f)
        assertEquals(0f, DeckVideoPlayerManager.computeCrossfaderGain(DeckId.B, 0.04f, CrossfaderCurve.CUT), 0.001f)
    }

    @Test
    fun `stems state and camelot harmonic key matching work accurately`() {
        val acapella = StemsState(vocalMuted = false, instrumentsMuted = true, bassMuted = true, drumsMuted = true)
        assertTrue(acapella.isAcapella)
        assertFalse(acapella.isInstrumental)

        val instrumental = StemsState(vocalMuted = true, instrumentsMuted = false, bassMuted = false, drumsMuted = false)
        assertTrue(instrumental.isInstrumental)
        assertFalse(instrumental.isAcapella)

        assertEquals(HarmonicMatchStatus.EXACT, CamelotKeyHelper.evaluateMatch("8A", "Am"))
        assertEquals(HarmonicMatchStatus.RELATIVE, CamelotKeyHelper.evaluateMatch("8A", "8B"))
        assertEquals(HarmonicMatchStatus.ADJACENT, CamelotKeyHelper.evaluateMatch("12A", "1A"))
        assertEquals(HarmonicMatchStatus.CLASH, CamelotKeyHelper.evaluateMatch("8A", "3B"))
    }

    @Test
    fun `deck state computes effective bpm and remaining time`() {
        val deck = DeckState(
            deckId = DeckId.A,
            bpm = 125.0,
            pitchPercent = 4f,
            elapsedSeconds = 60.0,
            totalSeconds = 240.0
        )
        assertEquals(130.0, deck.effectiveBpm, 0.001)
        assertEquals(180.0, deck.remainingSeconds, 0.001)
        assertEquals(0.25f, deck.progressFraction, 0.001f)
    }

    @Test
    fun `usb midi packet parser decodes usb packets and raw midi streams`() {
        val packets = byteArrayOf(
            0x09, 0x90.toByte(), 11, 127,
            0x0B, 0xB6.toByte(), 31, 64
        )
        val parsedUsb = UsbMidiPacketParser.parseUsbMidiPackets(packets, packets.size)
        assertEquals(2, parsedUsb.size)
        assertEquals(MidiMessageType.NOTE_ON, parsedUsb[0].type)
        assertEquals(0, parsedUsb[0].channel)
        assertEquals(11, parsedUsb[0].data1)
        assertEquals(MidiMessageType.CONTROL_CHANGE, parsedUsb[1].type)
        assertEquals(6, parsedUsb[1].channel)
        assertEquals(31, parsedUsb[1].data1)

        val rawStream = byteArrayOf(0x91.toByte(), 12, 100, 0xB0.toByte(), 19, 80)
        val parsedRaw = UsbMidiPacketParser.parseMidiStream(rawStream, 0, rawStream.size)
        assertEquals(2, parsedRaw.size)
        assertEquals(MidiMessageType.NOTE_ON, parsedRaw[0].type)
        assertEquals(1, parsedRaw[0].channel)
        assertEquals(MidiMessageType.CONTROL_CHANGE, parsedRaw[1].type)
        assertEquals(19, parsedRaw[1].data1)
    }

    @Test
    fun `midi mapping engine dispatches actions and supports midi learn`() {
        var learnedName: String? = null
        var dispatchedAction: VdjAction? = null
        var dispatchedDeck: DeckTarget? = null
        val engine = MidiMappingEngine(
            onMappedAction = { entry, _, _ ->
                dispatchedAction = entry.action
                dispatchedDeck = entry.deckTarget
            },
            onLearnCompleted = { profile -> learnedName = profile.name }
        )
        engine.setActiveProfile(BuiltInMappings.genericClassCompliant)

        engine.processMidiMessage(ParsedMidiMessage(MidiMessageType.NOTE_ON, 0, 36, 127))
        assertEquals(VdjAction.PLAY_PAUSE, dispatchedAction)
        assertEquals(DeckTarget.DECK_A, dispatchedDeck)

        engine.startMidiLearn(VdjAction.STEM_ACAPELLA, DeckTarget.DECK_B)
        engine.processMidiMessage(ParsedMidiMessage(MidiMessageType.NOTE_ON, 3, 42, 127))
        assertNotNull(learnedName)

        engine.processMidiMessage(ParsedMidiMessage(MidiMessageType.NOTE_ON, 3, 42, 127))
        assertEquals(VdjAction.STEM_ACAPELLA, dispatchedAction)
        assertEquals(DeckTarget.DECK_B, dispatchedDeck)
    }

    @Test
    fun `mixer and deck defaults remain valid across resets`() {
        val mixer = com.example.model.MixerState()
        val deckA = DeckState(DeckId.A)
        val samplerPad = com.example.model.SamplerPadInfo(slot = 1)
        assertEquals(0.5f, mixer.crossfader, 0.001f)
        assertEquals(0.85f, mixer.masterVolume, 0.001f)
        assertEquals(EffectType.ECHO, mixer.selectedEffect)
        assertEquals(com.example.model.MixerChannelMode.EQ, mixer.channelMode)
        assertEquals(3, com.example.model.MixerChannelMode.entries.size)
        assertEquals(com.example.model.PadMode.HOT_CUE, deckA.padMode)
        assertEquals(3, com.example.model.PadMode.entries.size)
        assertFalse(samplerPad.isLoaded)
        assertEquals("EMPTY", samplerPad.name)
        assertEquals("record start", VdjScriptBuilder.recordControl(true))
        assertEquals("record stop", VdjScriptBuilder.recordControl(false))
    }

    @Test
    fun `serato binary crate parser decodes ptrk utf16be entries`() {
        fun buildPtrkChunk(path: String): ByteArray {
            val pathBytes = path.toByteArray(java.nio.charset.StandardCharsets.UTF_16BE)
            val len = pathBytes.size
            return byteArrayOf(
                'p'.code.toByte(), 't'.code.toByte(), 'r'.code.toByte(), 'k'.code.toByte(),
                ((len ushr 24) and 0xFF).toByte(),
                ((len ushr 16) and 0xFF).toByte(),
                ((len ushr 8) and 0xFF).toByte(),
                (len and 0xFF).toByte()
            ) + pathBytes
        }

        val crateBytes = buildPtrkChunk("/Music/DJ Marquez - Sunset Drop 126bpm 8A.mp3") +
            buildPtrkChunk("/Movies/Club Visuals - Neon 128bpm.mp4")

        val parsed = DjMediaAutoScanner.parseSeratoCrateBytes(crateBytes, "Peak Hour")
        assertEquals(2, parsed.size)
        assertEquals("Sunset Drop 126bpm 8A", parsed[0].title)
        assertEquals("DJ Marquez", parsed[0].artist)
        assertEquals(126.0, parsed[0].bpm, 0.01)
        assertEquals("8A", parsed[0].musicalKey)
        assertFalse(parsed[0].isVideo)
        assertEquals("Peak Hour", parsed[0].crateName)

        assertTrue(parsed[1].isVideo)
        assertEquals(128.0, parsed[1].bpm, 0.01)
    }

    @Test
    fun `virtualdj xml parser decodes database songs and metadata`() {
        val xml = """
            <VirtualDJ_Database Version="8.5">
              <Song FilePath="C:\Music\Calvin - Night Bass.mp3" Title="Night Bass" Author="Calvin" Bpm="124.5" Key="9A" SongLength="215.4" />
              <Song FilePath="/Videos/Live Intro.mp4" />
            </VirtualDJ_Database>
        """.trimIndent()

        val parsed = DjMediaAutoScanner.parseVdjXml(xml, "VDJ Crate")
        assertEquals(2, parsed.size)
        assertEquals("Night Bass", parsed[0].title)
        assertEquals("Calvin", parsed[0].artist)
        assertEquals(124.5, parsed[0].bpm, 0.01)
        assertEquals("9A", parsed[0].musicalKey)
        assertEquals(215, parsed[0].durationSeconds)
        assertFalse(parsed[0].isVideo)

        assertEquals("Live Intro", parsed[1].title)
        assertTrue(parsed[1].isVideo)
    }

    @Test
    fun `media file classifier and filename heuristics identify dj formats`() {
        assertEquals(PickerFileType.AUDIO, DjMediaAutoScanner.classifyMediaFile("warmup_122bpm.flac"))
        assertEquals(PickerFileType.VIDEO, DjMediaAutoScanner.classifyMediaFile("stage_visual.mp4"))
        assertEquals(PickerFileType.PLAYLIST_CRATE, DjMediaAutoScanner.classifyMediaFile("Subcrate.crate"))
        assertEquals(PickerFileType.PLAYLIST_CRATE, DjMediaAutoScanner.classifyMediaFile("database.xml"))
        assertEquals(PickerFileType.PLAYLIST_CRATE, DjMediaAutoScanner.classifyMediaFile("setlist.vdjfolder"))
        assertEquals(PickerFileType.PLAYLIST_CRATE, DjMediaAutoScanner.classifyMediaFile("party.m3u8"))
        assertEquals(PickerFileType.MIDI_JSON, DjMediaAutoScanner.classifyMediaFile("ddj_flx4.json"))
        assertEquals(128.0, DjMediaAutoScanner.extractBpmFromName("Artist - Club Hit 128bpm 11B.mp3"), 0.01)
        assertEquals("11B", DjMediaAutoScanner.extractKeyFromName("Artist - Club Hit 128bpm 11B.mp3"))
    }

    @Test
    fun `audio dsp engine computes accurate eq kill lpf hpf and stem attenuations`() {
        val neutralDeck = DeckState(DeckId.A)
        val neutralMixer = com.example.model.MixerState()
        assertEquals(
            0f,
            com.example.audio.DeckAudioDspEngine.computeBandMillibels(
                freqHz = 100,
                deck = neutralDeck,
                mixer = neutralMixer,
                minMb = -1500f,
                maxMb = 1500f
            ),
            0.1f
        )

        val bassKilled = neutralDeck.copy(eqLowKill = true)
        assertEquals(
            -1500f,
            com.example.audio.DeckAudioDspEngine.computeBandMillibels(
                freqHz = 90,
                deck = bassKilled,
                mixer = neutralMixer,
                minMb = -1500f,
                maxMb = 1500f
            ),
            0.1f
        )

        val lpfDeck = neutralDeck.copy(filter = 0.05f)
        val highBandLpf = com.example.audio.DeckAudioDspEngine.computeBandMillibels(
            freqHz = 8000,
            deck = lpfDeck,
            mixer = neutralMixer,
            minMb = -1500f,
            maxMb = 1500f
        )
        val topAirLpf = com.example.audio.DeckAudioDspEngine.computeBandMillibels(
            freqHz = 14000,
            deck = lpfDeck,
            mixer = neutralMixer,
            minMb = -1500f,
            maxMb = 1500f
        )
        assertTrue(highBandLpf < -400f)
        assertTrue(topAirLpf < -900f)

        val bassStemMuted = neutralDeck.copy(stems = StemsState(bassMuted = true))
        val subBandMuted = com.example.audio.DeckAudioDspEngine.computeBandMillibels(
            freqHz = 80,
            deck = bassStemMuted,
            mixer = neutralMixer,
            minMb = -1500f,
            maxMb = 1500f
        )
        assertTrue(subBandMuted < -1000f)
    }

    @Test
    fun `beta feedback model categories and defaults behave cleanly`() {
        assertEquals(7, com.example.model.FeedbackCategory.entries.size)
        val entry = com.example.model.BetaFeedbackEntry(
            id = "fb-1",
            timestampMillis = 1700000000000L,
            rating = 5,
            category = com.example.model.FeedbackCategory.AUDIO_DSP,
            message = "Clean punchy bass and zero layout overlap.",
            deviceSummary = "Android 15"
        )
        assertEquals(5, entry.rating)
        assertEquals("Sound / DSP", entry.category.label)
    }

    @Test
    fun `genius mix engine harmonizes camelot keys scores tracks and computes step gate envelopes`() {
        // 8A -> 3A is exactly +1 semitone (Am -> Bbm) on the Camelot clock
        assertEquals(1, com.example.audio.GeniusMixEngine.computeOptimalSemitoneShift("8A", "3A"))
        assertEquals(0, com.example.audio.GeniusMixEngine.computeOptimalSemitoneShift("8A", "8B"))

        val masterDeck = DeckState(
            deckId = DeckId.A,
            title = "Main Peak",
            bpm = 128.0,
            musicalKey = "8A"
        )
        val exactMatch = com.example.model.LibraryTrack(
            id = "t1",
            title = "Harmonic Match",
            artist = "DJ Test",
            bpm = 128.0,
            musicalKey = "8A",
            energy = 9,
            durationSeconds = 220,
            crateName = "Club",
            filePath = "/music/match.mp3"
        )
        val mismatch = com.example.model.LibraryTrack(
            id = "t2",
            title = "Slow Offkey",
            artist = "DJ Test",
            bpm = 92.0,
            musicalKey = "11B",
            energy = 2,
            durationSeconds = 200,
            crateName = "Chill",
            filePath = "/music/slow.mp3"
        )

        val goodRec = com.example.audio.GeniusMixEngine.scoreTrackForMaster(
            exactMatch,
            masterDeck,
            com.example.audio.EnergyFlowTarget.PEAK_HOUR
        )
        val weakRec = com.example.audio.GeniusMixEngine.scoreTrackForMaster(
            mismatch,
            masterDeck,
            com.example.audio.EnergyFlowTarget.PEAK_HOUR
        )
        assertTrue(goodRec.score >= 95)
        assertTrue(goodRec.score > weakRec.score + 25)

        // Step-gate ON beats OFF and alternates open/ducked cleanly at 120 BPM (0.5s/beat, 2.0s/bar)
        val offEnv = com.example.audio.GeniusMixEngine.computeGateEnvelope(
            elapsedSec = 0.25,
            bpm = 120.0,
            preset = com.example.audio.StepGatePreset.OFF,
            customSteps = emptyList(),
            depth = 1f
        )
        assertEquals(1f, offEnv, 0.001f)

        val openStep = com.example.audio.GeniusMixEngine.computeGateEnvelope(
            elapsedSec = 0.05,
            bpm = 120.0,
            preset = com.example.audio.StepGatePreset.TRANCE_8TH,
            customSteps = emptyList(),
            depth = 1f
        )
        val gatedStep = com.example.audio.GeniusMixEngine.computeGateEnvelope(
            elapsedSec = 0.30,
            bpm = 120.0,
            preset = com.example.audio.StepGatePreset.TRANCE_8TH,
            customSteps = emptyList(),
            depth = 1f
        )
        assertEquals(1f, openStep, 0.001f)
        assertTrue(gatedStep < 0.2f)

        assertEquals(1f, com.example.audio.GeniusMixEngine.computeVinylBrakeMultiplier(0f), 0.001f)
        assertEquals(0f, com.example.audio.GeniusMixEngine.computeVinylBrakeMultiplier(1f), 0.001f)
    }

    @Test
    fun `engine registry stays synchronized with current build version`() {
        val engines = com.example.audio.MarquezEngineRegistry.getAllEngines()
        assertEquals(15, engines.size)
        assertTrue(engines.all { it.engineVersion == BuildConfig.VERSION_NAME })
        assertTrue(engines.all { it.buildCode == BuildConfig.VERSION_CODE })
        assertTrue(com.example.audio.RealTimeStemSeparationEngine.ENGINE_VERSION == BuildConfig.VERSION_NAME)
    }

    @Test
    fun `pre-play audio analysis estimates camelot key and energy rating from pcm`() {
        val sampleRate = 22050
        val count = sampleRate
        val pcm = ShortArray(count) { i ->
            // A4 (440 Hz) harmonic-rich tone to trigger A minor / C major Camelot bin
            val t = i.toDouble() / sampleRate.toDouble()
            val sample = kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * t) * 0.65 +
                kotlin.math.sin(2.0 * kotlin.math.PI * 659.25 * t) * 0.25
            (sample * Short.MAX_VALUE * 0.7).toInt().toShort()
        }
        val estimatedKey = com.example.audio.waveform.TrackWaveAnalysisEngine.estimateKeyFromPcmSamples(pcm, sampleRate)
        assertTrue("Expected valid Camelot key, got $estimatedKey", estimatedKey.endsWith("A") || estimatedKey.endsWith("B"))

        val highEnergy = com.example.audio.waveform.TrackWaveAnalysisEngine.computeEnergyRating(pcm, bpm = 132.0)
        assertTrue("Expected energy in 1..10, got $highEnergy", highEnergy in 1..10)
        assertTrue(highEnergy >= 6)

        assertTrue(DjMediaAutoScanner.estimateEnergyHint("Hardwell - Festival Anthem 130bpm.mp3", 130.0) >= 7)
        assertTrue(DjMediaAutoScanner.estimateEnergyHint("Lofi Ambient Chill 88bpm.mp3", 88.0) <= 5)
    }
}
