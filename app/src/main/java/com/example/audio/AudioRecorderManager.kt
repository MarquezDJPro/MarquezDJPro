package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Environment
import androidx.core.content.ContextCompat
import com.example.model.RecordingInfo
import com.example.model.RecordingState
import com.example.model.RecordingTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sqrt

/**
 * Records master audio either locally on the phone (44.1 kHz 16-bit PCM WAV via AudioRecord,
 * compatible with Android 5.0+ API 21) or remotely on the VirtualDJ host computer.
 * Safely drains buffers and finalizes WAV headers before closing files.
 */
class AudioRecorderManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onSendComputerRecordCommand: (start: Boolean) -> Unit,
    private val onRecordingSaved: (RecordingInfo) -> Unit
) {
    companion object {
        private const val SAMPLE_RATE = 44100
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private val _recordingState = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val recordingState: StateFlow<RecordingState> = _recordingState.asStateFlow()

    private var recordJob: Job? = null
    private var timerJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var currentFile: File? = null
    private var recordingStartMs: Long = 0L

    @Volatile
    private var isPhoneRecordingActive: Boolean = false

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startRecording(target: RecordingTarget, isVdjConnected: Boolean) {
        if (_recordingState.value is RecordingState.RecordingPhone ||
            _recordingState.value is RecordingState.RecordingComputer
        ) {
            return
        }

        when (target) {
            RecordingTarget.COMPUTER -> {
                if (!isVdjConnected) {
                    _recordingState.value = RecordingState.Error(
                        "Connect to VirtualDJ first to record on the computer, or switch target to Phone (WAV)."
                    )
                    return
                }
                recordingStartMs = System.currentTimeMillis()
                onSendComputerRecordCommand(true)
                _recordingState.value = RecordingState.RecordingComputer(elapsedSeconds = 0L)
                timerJob?.cancel()
                timerJob = scope.launch {
                    while (isActive && _recordingState.value is RecordingState.RecordingComputer) {
                        val elapsed = (System.currentTimeMillis() - recordingStartMs) / 1000L
                        _recordingState.value = RecordingState.RecordingComputer(elapsedSeconds = elapsed)
                        delay(500L)
                    }
                }
            }
            RecordingTarget.PHONE -> startPhoneWavRecording()
        }
    }

    private fun startPhoneWavRecording() {
        if (!hasRecordAudioPermission()) {
            _recordingState.value = RecordingState.Error(
                "Microphone / Audio Line-In permission is required to record on the phone."
            )
            return
        }

        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBuf <= 0) {
            _recordingState.value = RecordingState.Error(
                "Audio input hardware is unavailable on this device."
            )
            return
        }

        val bufferSize = (minBuf * 2).coerceAtLeast(4096)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            )
        } catch (_: SecurityException) {
            _recordingState.value = RecordingState.Error("Audio recording permission was denied.")
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            _recordingState.value = RecordingState.Error(
                "Could not initialize audio recorder. Check if another app is using the microphone."
            )
            return
        }

        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
            ?: File(context.filesDir, "recordings")
        if (!dir.exists()) dir.mkdirs()

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Marquez_Set_$stamp.wav"
        val outFile = File(dir, fileName)

        audioRecord = recorder
        currentFile = outFile
        recordingStartMs = System.currentTimeMillis()
        isPhoneRecordingActive = true

        _recordingState.value = RecordingState.RecordingPhone(
            filePath = outFile.absolutePath,
            fileName = fileName,
            elapsedSeconds = 0L,
            peakLevel = 0f
        )

        recordJob = scope.launch(Dispatchers.IO) {
            var fos: FileOutputStream? = null
            var totalAudioBytes = 0L
            try {
                fos = FileOutputStream(outFile)
                writeWavHeader(fos, totalAudioBytes)
                recorder.startRecording()
                val shortBuf = ShortArray(bufferSize / 2)
                val byteBuf = ByteArray(shortBuf.size * 2)

                while (isActive && isPhoneRecordingActive) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read > 0 && isPhoneRecordingActive) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val sample = shortBuf[i]
                            sumSq += sample * sample.toDouble()
                            byteBuf[i * 2] = (sample.toInt() and 0xFF).toByte()
                            byteBuf[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
                        }
                        fos.write(byteBuf, 0, read * 2)
                        totalAudioBytes += read * 2L

                        val rms = sqrt(sumSq / read) / 32768.0
                        val level = (rms * 3.5).toFloat().coerceIn(0f, 1f)
                        val elapsed = (System.currentTimeMillis() - recordingStartMs) / 1000L
                        if (isPhoneRecordingActive) {
                            _recordingState.value = RecordingState.RecordingPhone(
                                filePath = outFile.absolutePath,
                                fileName = fileName,
                                elapsedSeconds = elapsed,
                                peakLevel = level
                            )
                        }
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (e: Exception) {
                if (isPhoneRecordingActive) {
                    _recordingState.value = RecordingState.Error(
                        "Recording stopped unexpectedly: ${e.localizedMessage ?: "I/O error"}"
                    )
                }
            } finally {
                isPhoneRecordingActive = false
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { fos?.flush() }
                runCatching { fos?.close() }
                audioRecord = null
                if (outFile.exists() && totalAudioBytes > 0) {
                    runCatching { finalizeWavHeader(outFile, totalAudioBytes) }
                    val durationSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).coerceAtLeast(1L)
                    onRecordingSaved(
                        RecordingInfo(
                            fileName = fileName,
                            filePath = outFile.absolutePath,
                            target = RecordingTarget.PHONE,
                            durationSeconds = durationSec,
                            createdAtMillis = recordingStartMs,
                            sizeBytes = outFile.length()
                        )
                    )
                }
            }
        }
    }

    fun stopRecording() {
        val current = _recordingState.value
        when (current) {
            is RecordingState.RecordingComputer -> {
                timerJob?.cancel()
                onSendComputerRecordCommand(false)
                val durationSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).coerceAtLeast(1L)
                onRecordingSaved(
                    RecordingInfo(
                        fileName = "VirtualDJ Master Recording",
                        filePath = "Saved in VirtualDJ Recordings folder on PC/Mac",
                        target = RecordingTarget.COMPUTER,
                        durationSeconds = durationSec,
                        createdAtMillis = recordingStartMs,
                        sizeBytes = 0L
                    )
                )
                _recordingState.value = RecordingState.Idle
            }
            is RecordingState.RecordingPhone -> {
                isPhoneRecordingActive = false
                _recordingState.value = RecordingState.Idle
                // Unblock AudioRecord.read gently so finally block flushes & finalizes WAV header cleanly
                runCatching { audioRecord?.stop() }
            }
            else -> {
                isPhoneRecordingActive = false
                _recordingState.value = RecordingState.Idle
            }
        }
    }

    fun clearError() {
        if (_recordingState.value is RecordingState.Error) {
            _recordingState.value = RecordingState.Idle
        }
    }

    private fun writeWavHeader(out: FileOutputStream, totalAudioLen: Long) {
        val byteRate = SAMPLE_RATE * 16 / 8L
        val totalDataLen = totalAudioLen + 36
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalDataLen.toInt())
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16)
        writeShortLE(header, 20, 1) // PCM
        writeShortLE(header, 22, 1) // Mono
        writeIntLE(header, 24, SAMPLE_RATE)
        writeIntLE(header, 28, byteRate.toInt())
        writeShortLE(header, 32, 2) // Block align
        writeShortLE(header, 34, 16) // Bits per sample
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, totalAudioLen.toInt())
        out.write(header, 0, 44)
    }

    private fun finalizeWavHeader(file: File, totalAudioLen: Long) {
        RandomAccessFile(file, "rw").use { raf ->
            val buf4 = ByteArray(4)
            writeIntLE(buf4, 0, (totalAudioLen + 36).toInt())
            raf.seek(4)
            raf.write(buf4)
            writeIntLE(buf4, 0, totalAudioLen.toInt())
            raf.seek(40)
            raf.write(buf4)
        }
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
}
