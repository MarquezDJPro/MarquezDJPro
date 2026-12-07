package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.library.DiscoveredMediaFile
import com.example.library.PickerFileType
import com.example.model.LibraryTrack
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Generates and caches a zero-network, lossless 44.1 kHz 16-bit Stereo Concert Test Track
 * directly inside app storage so DJs can immediately audition Stems 2.0, Concert Audio Engine,
 * EQ/Filter/FX, and multi-band waveforms without needing external files on the device.
 */
object BuiltInTestAudioEngine {

    const val TEST_TRACK_ID = "builtin_marquez_concert_test_124bpm"
    const val TEST_TRACK_FILENAME = "Marquez_Concert_Test_124BPM.wav"
    const val TEST_TRACK_TITLE = "Concert Sound Check (Test Audio)"
    const val TEST_TRACK_ARTIST = "Marquez Audio Engine"
    const val TEST_TRACK_BPM = 124.0
    const val TEST_TRACK_KEY = "8A"
    const val TEST_TRACK_CRATE = "Test Audio"

    private const val SAMPLE_RATE = 44100
    private const val DURATION_BEATS = 32 // 8 bars @ 124 BPM (~15.48s)

    private val lock = Any()

    fun getTestTrackFile(context: Context): File {
        val dir = File(context.filesDir, "test_audio").apply { mkdirs() }
        return File(dir, TEST_TRACK_FILENAME)
    }

    fun ensureConcertTestTrackWav(context: Context): File = synchronized(lock) {
        val outFile = getTestTrackFile(context)
        if (outFile.exists() && outFile.length() > 100_000L) {
            return@synchronized outFile
        }

        val beatSec = 60.0 / TEST_TRACK_BPM
        val totalSeconds = DURATION_BEATS * beatSec
        val totalFrames = (totalSeconds * SAMPLE_RATE).roundToInt()

        val pcmBytes = ByteArray(totalFrames * 4) // 16-bit stereo = 4 bytes/frame
        val bassNotes = doubleArrayOf(55.0, 55.0, 43.65, 65.41) // A1, A1, F1, C2
        val chordRoots = doubleArrayOf(220.0, 174.61, 261.63, 196.0) // Am, F, C, G
        val vocalNotes = doubleArrayOf(
            440.0, 523.25, 659.25, 523.25,
            349.23, 440.0, 523.25, 440.0,
            523.25, 659.25, 783.99, 659.25,
            392.0, 493.88, 587.33, 493.88
        )

        var hatNoiseState = 0x13579BDF

        for (frame in 0 until totalFrames) {
            val t = frame / SAMPLE_RATE.toDouble()
            val beatPos = t / beatSec
            val beatIdx = beatPos.toInt()
            val beatPhase = beatPos - beatIdx // 0..1 within beat
            val timeInBeat = beatPhase * beatSec
            val barIdx = (beatIdx / 4) % 4
            val step16 = ((beatPos * 4.0).toInt()) % 16

            // 1. DRUMS (Transients): 4-on-floor kick, 2&4 clap/snare, offbeat hats
            var kick = 0.0
            if (timeInBeat < 0.22) {
                val kickFreq = 48.0 + 118.0 * exp(-36.0 * timeInBeat)
                val kickEnv = exp(-14.0 * timeInBeat) * (timeInBeat / 0.002).coerceIn(0.0, 1.0)
                kick = sin(2.0 * PI * kickFreq * timeInBeat) * kickEnv * 0.65
            }

            var snare = 0.0
            if ((beatIdx % 2 == 1) && timeInBeat < 0.16) {
                hatNoiseState = hatNoiseState * 1664525 + 1013904223
                val n = ((hatNoiseState shr 16) and 0xFFFF) / 32768.0 - 1.0
                val tone = sin(2.0 * PI * 195.0 * timeInBeat) * exp(-24.0 * timeInBeat)
                val crisp = n * exp(-22.0 * timeInBeat)
                snare = (tone * 0.28 + crisp * 0.34) * (timeInBeat / 0.0015).coerceIn(0.0, 1.0)
            }

            val eighthPhase = (beatPos * 2.0) % 1.0
            val timeInEighth = eighthPhase * (beatSec * 0.5)
            val isOffbeat = ((beatPos * 2.0).toInt() % 2 == 1)
            var hat = 0.0
            if (isOffbeat && timeInEighth < 0.075) {
                hatNoiseState = hatNoiseState * 1664525 + 1013904223
                val n = ((hatNoiseState shr 16) and 0xFFFF) / 32768.0 - 1.0
                val hpOsc = sin(2.0 * PI * 7600.0 * t)
                hat = (n * 0.55 + hpOsc * 0.45) * exp(-46.0 * timeInEighth) * 0.16
            }

            // 2. SUB-BASS (Low stem <165Hz): warm offbeat pump (ducked cleanly during kick)
            val bassFreq = bassNotes[barIdx]
            val sidechain = (1.0 - exp(-9.0 * timeInBeat)).coerceIn(0.15, 1.0)
            val bassFundamental = sin(2.0 * PI * bassFreq * t)
            val bassWarmth = sin(2.0 * PI * (bassFreq * 2.0) * t) * 0.22
            val bass = (bassFundamental + bassWarmth) * sidechain * 0.34

            // 3. WIDE STEREO CHORDS (Instruments stem): L/R detuned lush triad
            val root = chordRoots[barIdx]
            val thirdRatio = if (barIdx == 0) 1.1892 else 1.2599 // minor vs major
            val fifthRatio = 1.4983
            val chordEnv = (0.45 + 0.55 * sin(PI * beatPhase)).coerceIn(0.3, 1.0) * sidechain
            val chordL = (
                sin(2.0 * PI * (root * 0.996) * t) +
                    0.75 * sin(2.0 * PI * (root * thirdRatio * 1.003) * t) +
                    0.65 * sin(2.0 * PI * (root * fifthRatio * 0.998) * t)
                ) * 0.10 * chordEnv
            val chordR = (
                sin(2.0 * PI * (root * 1.004) * t) +
                    0.75 * sin(2.0 * PI * (root * thirdRatio * 0.997) * t) +
                    0.65 * sin(2.0 * PI * (root * fifthRatio * 1.002) * t)
                ) * 0.10 * chordEnv

            // 4. CENTER VOCAL-BAND MELODY (Exact center L==R in 400-2000Hz for clean Vocal/Acapella test)
            val stepPhase = (beatPos * 4.0) % 1.0
            val vFreq = vocalNotes[step16]
            val vEnv = (stepPhase / 0.08).coerceIn(0.0, 1.0) * exp(-2.8 * stepPhase)
            val vCenter = (
                sin(2.0 * PI * vFreq * t) * 0.65 +
                    sin(2.0 * PI * (vFreq * 2.0) * t) * 0.26 +
                    sin(2.0 * PI * (vFreq * 3.0) * t) * 0.10
                ) * vEnv * 0.22

            // Overall fade in/out for seamless loop boundaries
            val edgeEnv = when {
                frame < 441 -> frame / 441.0
                frame > totalFrames - 882 -> (totalFrames - frame) / 882.0
                else -> 1.0
            }

            val rawL = (kick + snare + hat + bass + chordL + vCenter) * edgeEnv
            val rawR = (kick + snare + hat + bass + chordR + vCenter) * edgeEnv

            val outL = (tanh(rawL) * 31000.0).roundToInt().coerceIn(-32767, 32767)
            val outR = (tanh(rawR) * 31000.0).roundToInt().coerceIn(-32767, 32767)

            val byteIdx = frame * 4
            pcmBytes[byteIdx] = (outL and 0xFF).toByte()
            pcmBytes[byteIdx + 1] = ((outL shr 8) and 0xFF).toByte()
            pcmBytes[byteIdx + 2] = (outR and 0xFF).toByte()
            pcmBytes[byteIdx + 3] = ((outR shr 8) and 0xFF).toByte()
        }

        writeWavFile(outFile, pcmBytes, SAMPLE_RATE, 2, 16)
        return@synchronized outFile
    }

    /**
     * Synthesizes a clean 44.1 kHz Stereo SFX Sound-Check preview (club chime + warm sub drop + sweep)
     * so users can test sampler audio output cleanly before placing any SFX.
     */
    fun buildSamplerSoundCheckPcm(): ShortArray {
        val durationSec = 2.6
        val frames = (SAMPLE_RATE * durationSec).roundToInt()
        val pcm = ShortArray(frames * 2)

        for (i in 0 until frames) {
            val t = i / SAMPLE_RATE.toDouble()
            val fadeIn = (t / 0.015).coerceIn(0.0, 1.0)
            val fadeOut = ((durationSec - t) / 0.25).coerceIn(0.0, 1.0)
            val edge = fadeIn * fadeOut

            // Warm sub drop (110 Hz -> 48 Hz)
            val subFreq = 48.0 + 62.0 * exp(-3.2 * t)
            val sub = sin(2.0 * PI * subFreq * t) * exp(-1.6 * t) * 0.42

            // Stereo Am9 studio chord chime (left & right subtly spread)
            val chordDecay = exp(-1.8 * t)
            val lChord = (
                sin(2.0 * PI * 220.0 * t) * 0.24 +
                    sin(2.0 * PI * 261.63 * t) * 0.18 +
                    sin(2.0 * PI * 329.63 * t) * 0.18 +
                    sin(2.0 * PI * 493.88 * t) * 0.14
                ) * chordDecay
            val rChord = (
                sin(2.0 * PI * 220.6 * t) * 0.24 +
                    sin(2.0 * PI * 262.1 * t) * 0.18 +
                    sin(2.0 * PI * 329.0 * t) * 0.18 +
                    sin(2.0 * PI * 494.5 * t) * 0.14
                ) * chordDecay

            // Gentle confirmation double-blip chime at t=0.45s and t=0.65s
            var chime = 0.0
            if (t >= 0.35) {
                val dt1 = t - 0.35
                chime += sin(2.0 * PI * 659.25 * dt1) * exp(-5.0 * dt1) * 0.16
            }
            if (t >= 0.55) {
                val dt2 = t - 0.55
                chime += sin(2.0 * PI * 880.0 * dt2) * exp(-4.5 * dt2) * 0.18
            }

            val l = (tanh((sub + lChord + chime) * edge) * 30500.0).roundToInt().coerceIn(-32767, 32767).toShort()
            val r = (tanh((sub + rChord + chime) * edge) * 30500.0).roundToInt().coerceIn(-32767, 32767).toShort()
            pcm[i * 2] = l
            pcm[i * 2 + 1] = r
        }
        return pcm
    }

    fun buildLibraryTrack(context: Context): LibraryTrack {
        val file = ensureConcertTestTrackWav(context)
        val durationSec = ((DURATION_BEATS * 60.0) / TEST_TRACK_BPM).roundToInt().coerceAtLeast(15)
        return LibraryTrack(
            id = TEST_TRACK_ID,
            title = TEST_TRACK_TITLE,
            artist = TEST_TRACK_ARTIST,
            bpm = TEST_TRACK_BPM,
            musicalKey = TEST_TRACK_KEY,
            energy = 8,
            durationSeconds = durationSec,
            crateName = TEST_TRACK_CRATE,
            filePath = file.absolutePath,
            mediaUri = Uri.fromFile(file).toString(),
            isVideo = false
        )
    }

    fun buildDiscoveredFile(context: Context): DiscoveredMediaFile {
        val file = ensureConcertTestTrackWav(context)
        val durationSec = ((DURATION_BEATS * 60.0) / TEST_TRACK_BPM).roundToInt().coerceAtLeast(15)
        return DiscoveredMediaFile(
            id = TEST_TRACK_ID,
            name = TEST_TRACK_FILENAME,
            title = TEST_TRACK_TITLE,
            artist = TEST_TRACK_ARTIST,
            uriString = Uri.fromFile(file).toString(),
            folderName = "Test Audio",
            parentPath = file.parent ?: "test_audio",
            sizeBytes = file.length(),
            durationSeconds = durationSec,
            bpm = TEST_TRACK_BPM,
            musicalKey = TEST_TRACK_KEY,
            energy = 8,
            type = PickerFileType.AUDIO,
            sourceTag = "Built-In",
            isPreAnalyzed = true
        )
    }

    private fun writeWavFile(
        outFile: File,
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        BufferedOutputStream(FileOutputStream(outFile), 16384).use { out ->
            // RIFF header
            out.write(byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte()))
            writeIntLe(out, chunkSize)
            out.write(byteArrayOf('W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte()))
            // fmt subchunk
            out.write(byteArrayOf('f'.code.toByte(), 'm'.code.toByte(), 't'.code.toByte(), ' '.code.toByte()))
            writeIntLe(out, 16)
            writeShortLe(out, 1) // PCM
            writeShortLe(out, channels)
            writeIntLe(out, sampleRate)
            writeIntLe(out, byteRate)
            writeShortLe(out, blockAlign)
            writeShortLe(out, bitsPerSample)
            // data subchunk
            out.write(byteArrayOf('d'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte()))
            writeIntLe(out, dataSize)
            out.write(pcmData)
            out.flush()
        }
    }

    private fun writeIntLe(out: BufferedOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write((value shr 16) and 0xFF)
        out.write((value shr 24) and 0xFF)
    }

    private fun writeShortLe(out: BufferedOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }
}
