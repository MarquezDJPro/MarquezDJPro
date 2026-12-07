package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Real-time low-latency hardware Club Mic Booth monitor + Talkover Auto-Ducker.
 * Reads live microphone PCM via [AudioRecord], calculates RMS level for automatic deck ducking,
 * and monitors amplified vocals safely through [AudioTrack] behind runtime RECORD_AUDIO checks.
 */
class ClubMicBoothEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _isDuckingMusic = MutableStateFlow(false)
    val isDuckingMusic: StateFlow<Boolean> = _isDuckingMusic.asStateFlow()

    @Volatile
    var autoDuckEnabled: Boolean = true

    @Volatile
    var micGain: Float = 1.0f

    private var workerJob: Job? = null

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun start(onError: (String) -> Unit, onDuckStateChanged: (Boolean) -> Unit): Boolean {
        if (_isRunning.value) return true
        if (!hasMicPermission()) {
            onError("Microphone permission is required for Live Club Mic.")
            return false
        }

        _isRunning.value = true
        workerJob = scope.launch(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            var player: AudioTrack? = null
            try {
                val sampleRates = intArrayOf(44100, 16000)
                var chosenRate = 44100
                var minBuf = AudioRecord.getMinBufferSize(
                    44100,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                for (rate in sampleRates) {
                    val candidateBuf = AudioRecord.getMinBufferSize(
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )
                    if (candidateBuf > 0) {
                        val rec = runCatching {
                            AudioRecord(
                                MediaRecorder.AudioSource.MIC,
                                rate,
                                AudioFormat.CHANNEL_IN_MONO,
                                AudioFormat.ENCODING_PCM_16BIT,
                                candidateBuf * 2
                            )
                        }.getOrNull()
                        if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                            recorder = rec
                            chosenRate = rate
                            minBuf = candidateBuf
                            break
                        } else {
                            runCatching { rec?.release() }
                        }
                    }
                }

                if (recorder == null) {
                    _isRunning.value = false
                    onError("Could not initialize device microphone hardware.")
                    return@launch
                }

                val outBuf = AudioTrack.getMinBufferSize(
                    chosenRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(minBuf)

                player = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(chosenRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(outBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                val pcm = ShortArray((minBuf / 2).coerceIn(256, 2048))
                recorder.startRecording()
                player.play()

                var lastSpeechMillis = 0L
                var lastDuck = false

                while (isActive && _isRunning.value) {
                    val read = recorder.read(pcm, 0, pcm.size)
                    if (read <= 0) continue

                    var sumSq = 0.0
                    val gain = micGain.coerceIn(0f, 2f)
                    for (i in 0 until read) {
                        val raw = pcm[i].toDouble()
                        sumSq += raw * raw
                        val boosted = (raw * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = boosted.toShort()
                    }
                    player.write(pcm, 0, read)

                    val rms = sqrt(sumSq / read) / 32767.0
                    val normLevel = (rms * 4.5).toFloat().coerceIn(0f, 1f)
                    _micLevel.value = normLevel

                    val now = System.currentTimeMillis()
                    if (normLevel >= 0.14f) {
                        lastSpeechMillis = now
                    }
                    val shouldDuck = autoDuckEnabled && (now - lastSpeechMillis) < 480L
                    if (shouldDuck != lastDuck) {
                        lastDuck = shouldDuck
                        _isDuckingMusic.value = shouldDuck
                        onDuckStateChanged(shouldDuck)
                    }
                }
            } catch (sec: SecurityException) {
                onError("Microphone permission denied: ${sec.localizedMessage ?: ""}".trim())
            } catch (t: Throwable) {
                onError("Club Mic error: ${t.localizedMessage ?: "Audio hardware busy"}")
            } finally {
                _isRunning.value = false
                _micLevel.value = 0f
                if (_isDuckingMusic.value) {
                    _isDuckingMusic.value = false
                    onDuckStateChanged(false)
                }
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                runCatching { player?.stop() }
                runCatching { player?.release() }
            }
        }
        return true
    }

    fun stop() {
        _isRunning.value = false
        workerJob?.cancel()
        workerJob = null
        _micLevel.value = 0f
        _isDuckingMusic.value = false
    }
}
