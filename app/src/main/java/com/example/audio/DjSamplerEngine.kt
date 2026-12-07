package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.model.SamplerPadInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * High-precision 44.1 kHz 16-bit Stereo AudioTrack Polyphonic Sampler Engine.
 * Eliminates SoundPool's 1 MB truncation crackle/static by decoding user audio files into
 * de-clicked, soft-limited 44.1 kHz Stereo PCM buffers (up to 15s per pad, 8 simultaneous voices),
 * with safe MediaPlayer fallback for exotic codecs.
 *
 * Ships with ZERO pre-loaded SFX pads — every slot starts EMPTY until the DJ adds their own audio.
 */
class DjSamplerEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    companion object {
        const val BUILTIN_TEST_ID = "builtin_sfx_soundcheck"
        private const val SAMPLE_RATE = 44100
        private const val MAX_PAD_SECONDS = 15
        private const val MAX_STEREO_SHORTS = SAMPLE_RATE * 2 * MAX_PAD_SECONDS
        private const val MIX_FRAME_SHORTS = 2048 // 1024 stereo frames (~23ms per buffer)
    }

    private data class VoicePlayback(
        val pcm: ShortArray,
        var cursor: Int = 0,
        val volume: Float = 0.85f
    )

    private val samplerDir = File(context.filesDir, "user_sampler").apply { mkdirs() }
    private val prefs = context.applicationContext
        .getSharedPreferences("marquez_user_sampler", Context.MODE_PRIVATE)

    private val pcmBuffers = arrayOfNulls<ShortArray>(8)
    private val filePaths = arrayOfNulls<String>(8)
    private val activeVoices = CopyOnWriteArrayList<VoicePlayback>()
    private val fallbackPlayers = CopyOnWriteArrayList<MediaPlayer>()

    @Volatile
    private var introPcm: ShortArray? = null
    @Volatile
    private var testCheckPcm: ShortArray? = null
    @Volatile
    private var introPlayPending: Boolean = false
    @Volatile
    private var introAlreadyPlayedOnce: Boolean = false

    @Volatile
    private var activePreviewVoice: VoicePlayback? = null
    @Volatile
    private var previewPlayer: MediaPlayer? = null
    private var previewJob: Job? = null

    @Volatile
    private var isReleased: Boolean = false
    private var mixerJob: Job? = null
    private var audioTrack: AudioTrack? = null

    private val _pads = MutableStateFlow(
        (1..8).map { slot ->
            SamplerPadInfo(slot = slot, name = "EMPTY", isLoaded = false, isPlaying = false)
        }
    )
    val pads: StateFlow<List<SamplerPadInfo>> = _pads.asStateFlow()

    private val _previewingId = MutableStateFlow<String?>(null)
    val previewingId: StateFlow<String?> = _previewingId.asStateFlow()

    init {
        prepareIntroAndRestoreUserSlots()
    }

    private fun ensureMixerLoopRunning() {
        if (isReleased) return
        if (mixerJob?.isActive == true) return
        mixerJob = scope.launch(Dispatchers.IO) {
            val minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(MIX_FRAME_SHORTS * 4)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            audioTrack = track
            runCatching { track.play() }

            val mixFloat = FloatArray(MIX_FRAME_SHORTS)
            val mixOut = ShortArray(MIX_FRAME_SHORTS)

            try {
                while (isActive && !isReleased) {
                    if (activeVoices.isEmpty()) {
                        delay(14L)
                        continue
                    }

                    mixFloat.fill(0f)
                    val finished = ArrayList<VoicePlayback>()

                    for (voice in activeVoices) {
                        val src = voice.pcm
                        val vol = voice.volume
                        var c = voice.cursor
                        var i = 0
                        while (i < MIX_FRAME_SHORTS && c < src.size) {
                            mixFloat[i] += (src[c] / 32768f) * vol
                            c++
                            i++
                        }
                        voice.cursor = c
                        if (c >= src.size) {
                            finished.add(voice)
                        }
                    }

                    if (finished.isNotEmpty()) {
                        activeVoices.removeAll(finished.toSet())
                    }

                    for (i in 0 until MIX_FRAME_SHORTS) {
                        // Smooth soft-clipper prevents digital static/wrap-around distortion
                        val shaped = tanh(mixFloat[i].toDouble()).toFloat()
                        mixOut[i] = (shaped * 32767f).roundToInt().coerceIn(-32767, 32767).toShort()
                    }

                    val written = runCatching {
                        track.write(mixOut, 0, MIX_FRAME_SHORTS, AudioTrack.WRITE_BLOCKING)
                    }.getOrDefault(-1)
                    if (written < 0) break
                }
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                if (audioTrack === track) audioTrack = null
            }
        }
    }

    private fun prepareIntroAndRestoreUserSlots() {
        scope.launch(Dispatchers.IO) {
            runCatching {
                File(context.filesDir, "sampler_pack").deleteRecursively()
            }

            // Synthesize crystal-clear 44.1kHz Stereo Startup Harmonic Chime (ZERO white noise)
            introPcm = buildWarmStartupChimeStereo()
            if (introPlayPending && !introAlreadyPlayedOnce) {
                introPlayPending = false
                introAlreadyPlayedOnce = true
                playPcmVoice(introPcm!!, 0.72f)
            }

            // Restore ONLY audio samples explicitly added by the user
            for (slot in 1..8) {
                val savedPath = prefs.getString("slot_${slot}_path", null)
                val savedName = prefs.getString("slot_${slot}_name", null)
                if (!savedPath.isNullOrBlank()) {
                    val file = File(savedPath)
                    if (file.exists() && file.length() > 0L) {
                        val decoded = decodeFileToStereoPcm44k(file)
                        filePaths[slot - 1] = file.absolutePath
                        pcmBuffers[slot - 1] = decoded
                        val label = savedName?.takeIf { it.isNotBlank() } ?: "AUDIO $slot"
                        _pads.update { list ->
                            list.mapIndexed { idx, p ->
                                if (idx == slot - 1) {
                                    p.copy(name = label, isLoaded = true, filePath = file.absolutePath)
                                } else p
                            }
                        }
                    }
                }
            }
        }
    }

    fun playStartupIntroFx() {
        if (introAlreadyPlayedOnce || isReleased) return
        val pcm = introPcm
        if (pcm != null) {
            introAlreadyPlayedOnce = true
            introPlayPending = false
            playPcmVoice(pcm, 0.72f)
        } else {
            introPlayPending = true
        }
    }

    private fun playPcmVoice(pcm: ShortArray, volume: Float) {
        if (isReleased || pcm.isEmpty()) return
        ensureMixerLoopRunning()
        while (activeVoices.size >= 8) {
            activeVoices.removeFirstOrNull()
        }
        activeVoices.add(VoicePlayback(pcm = pcm, cursor = 0, volume = volume.coerceIn(0f, 1.2f)))
    }

    fun trigger(slot: Int, volume: Float = 0.85f): Boolean {
        if (isReleased) return false
        val idx = (slot - 1).coerceIn(0, 7)
        val pad = _pads.value.getOrNull(idx) ?: return false
        if (!pad.isLoaded) return false

        val v = volume.coerceIn(0f, 1f)
        val pcm = pcmBuffers[idx]
        if (pcm != null && pcm.isNotEmpty()) {
            playPcmVoice(pcm, v)
        } else {
            val path = filePaths[idx] ?: pad.filePath
            if (path.isBlank() || !File(path).exists()) return false
            playViaFallbackMediaPlayer(path, v)
        }

        _pads.update { list ->
            list.mapIndexed { i, p -> if (i == idx) p.copy(isPlaying = true) else p }
        }
        scope.launch {
            delay(300L)
            _pads.update { list ->
                list.mapIndexed { i, p -> if (i == idx) p.copy(isPlaying = false) else p }
            }
        }
        return true
    }

    private fun playViaFallbackMediaPlayer(path: String, volume: Float) {
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(path)
                setVolume(volume, volume)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { player ->
                    fallbackPlayers.remove(player)
                    runCatching { player.release() }
                }
                setOnErrorListener { player, _, _ ->
                    fallbackPlayers.remove(player)
                    runCatching { player.release() }
                    true
                }
                prepareAsync()
            }
            fallbackPlayers.add(mp)
        }
    }

    fun loadCustomSample(slot: Int, uri: Uri, displayName: String? = null) {
        val clampedSlot = slot.coerceIn(1, 8)
        val idx = clampedSlot - 1
        scope.launch(Dispatchers.IO) {
            runCatching {
                pcmBuffers[idx] = null
                filePaths[idx] = null

                samplerDir.listFiles()?.filter { it.name.startsWith("user_slot_${clampedSlot}_") }?.forEach {
                    runCatching { it.delete() }
                }

                val nameFromExt = displayName?.substringAfterLast('.', "")
                    ?.takeIf { it.isNotBlank() && it.length <= 5 && !it.contains('/') }
                val mimeExt = context.contentResolver.getType(uri)?.let { mime ->
                    MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                }?.takeIf { it.isNotBlank() }
                val ext = nameFromExt ?: mimeExt ?: "m4a"

                val dest = File(samplerDir, "user_slot_${clampedSlot}_${System.currentTimeMillis()}.$ext")
                val copied = if (uri.scheme == "file" && uri.path != null) {
                    val src = File(uri.path!!)
                    if (src.exists()) {
                        src.inputStream().use { inp -> FileOutputStream(dest).use { out -> inp.copyTo(out) } }
                        true
                    } else false
                } else {
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        FileOutputStream(dest).use { out -> inp.copyTo(out) }
                        true
                    } ?: false
                }

                if (!copied || !dest.exists() || dest.length() == 0L) return@runCatching

                val decoded = decodeFileToStereoPcm44k(dest)
                filePaths[idx] = dest.absolutePath
                pcmBuffers[idx] = decoded

                val cleanName = displayName
                    ?.substringBeforeLast('.')
                    ?.ifBlank { displayName }
                    ?.take(14)
                    ?.uppercase() ?: "SFX $clampedSlot"

                prefs.edit()
                    .putString("slot_${clampedSlot}_path", dest.absolutePath)
                    .putString("slot_${clampedSlot}_name", cleanName)
                    .apply()

                _pads.update { list ->
                    list.mapIndexed { i, p ->
                        if (i == idx) p.copy(name = cleanName, isLoaded = true, filePath = dest.absolutePath) else p
                    }
                }
            }
        }
    }

    fun clearSlot(slot: Int) {
        val clampedSlot = slot.coerceIn(1, 8)
        val idx = clampedSlot - 1
        pcmBuffers[idx] = null
        filePaths[idx] = null
        prefs.edit()
            .remove("slot_${clampedSlot}_path")
            .remove("slot_${clampedSlot}_name")
            .apply()
        scope.launch(Dispatchers.IO) {
            samplerDir.listFiles()?.filter { it.name.startsWith("user_slot_${clampedSlot}_") }?.forEach {
                runCatching { it.delete() }
            }
        }
        _pads.update { list ->
            list.mapIndexed { i, p ->
                if (i == idx) SamplerPadInfo(slot = clampedSlot, name = "EMPTY", isLoaded = false, isPlaying = false, filePath = "") else p
            }
        }
    }

    /**
     * Decodes any Android-supported audio file into a clean 44.1 kHz Stereo PCM ShortArray
     * with de-click fade envelopes at the edges so playback NEVER clicks or produces static.
     */
    private fun decodeFileToStereoPcm44k(file: File): ShortArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return null

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var srcRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else SAMPLE_RATE
            var srcChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2

            extractor.selectTrack(audioTrackIndex)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false

            // Accumulate stereo shorts
            val collected = ArrayList<Short>(SAMPLE_RATE * 2 * 4)

            while (!sawOutputEOS && collected.size < MAX_STEREO_SHORTS) {
                if (!sawInputEOS) {
                    val inIdx = codec.dequeueInputBuffer(8000L)
                    if (inIdx >= 0) {
                        val inputBuf = codec.getInputBuffer(inIdx)
                        if (inputBuf != null) {
                            val sampleSize = extractor.readSampleData(inputBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEOS = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 8000L)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)

                            val byteCount = info.size
                            val sampleCount = byteCount / 2
                            val tempSrc = ShortArray(sampleCount)
                            for (s in 0 until sampleCount) {
                                val lo = outBuf.get().toInt() and 0xFF
                                val hi = outBuf.get().toInt()
                                tempSrc[s] = ((hi shl 8) or lo).toShort()
                            }

                            appendResampledStereo(
                                src = tempSrc,
                                srcChannels = srcChannels.coerceAtLeast(1),
                                srcRate = srcRate.coerceAtLeast(8000),
                                dest = collected
                            )
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEOS = true
                        }
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                }
            }

            if (collected.isEmpty()) return null
            val out = collected.toShortArray()

            // Trim trailing silence if buffer > 4410 frames
            applyDeclickEnvelope(out)
            return out
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun appendResampledStereo(
        src: ShortArray,
        srcChannels: Int,
        srcRate: Int,
        dest: ArrayList<Short>
    ) {
        val srcFrames = src.size / srcChannels
        if (srcFrames <= 0) return
        if (srcRate == SAMPLE_RATE && srcChannels == 2) {
            val remaining = MAX_STEREO_SHORTS - dest.size
            val take = minOf(src.size, remaining)
            for (i in 0 until take) dest.add(src[i])
            return
        }

        val ratio = srcRate.toDouble() / SAMPLE_RATE.toDouble()
        val outFrames = ((srcFrames.toDouble() / ratio).roundToInt()).coerceAtLeast(1)
        for (of in 0 until outFrames) {
            if (dest.size + 2 > MAX_STEREO_SHORTS) break
            val srcPos = (of * ratio).coerceIn(0.0, (srcFrames - 1).toDouble())
            val idx0 = srcPos.toInt()
            val idx1 = minOf(idx0 + 1, srcFrames - 1)
            val frac = (srcPos - idx0).toFloat()

            val l0 = src[idx0 * srcChannels].toFloat()
            val l1 = src[idx1 * srcChannels].toFloat()
            val left = (l0 + (l1 - l0) * frac).roundToInt().coerceIn(-32767, 32767).toShort()

            val r0 = if (srcChannels >= 2) src[idx0 * srcChannels + 1].toFloat() else l0
            val r1 = if (srcChannels >= 2) src[idx1 * srcChannels + 1].toFloat() else l1
            val right = (r0 + (r1 - r0) * frac).roundToInt().coerceIn(-32767, 32767).toShort()

            dest.add(left)
            dest.add(right)
        }
    }

    private fun applyDeclickEnvelope(pcm: ShortArray) {
        val totalFrames = pcm.size / 2
        if (totalFrames < 16) return
        val fadeFrames = minOf(350, totalFrames / 8) // ~8ms fade edges
        for (f in 0 until fadeFrames) {
            val gIn = f / fadeFrames.toFloat()
            pcm[f * 2] = (pcm[f * 2] * gIn).roundToInt().toShort()
            pcm[f * 2 + 1] = (pcm[f * 2 + 1] * gIn).roundToInt().toShort()

            val tailIdx = totalFrames - 1 - f
            val gOut = f / fadeFrames.toFloat()
            pcm[tailIdx * 2] = (pcm[tailIdx * 2] * gOut).roundToInt().toShort()
            pcm[tailIdx * 2 + 1] = (pcm[tailIdx * 2 + 1] * gOut).roundToInt().toShort()
        }
    }

    /**
     * Synthesizes a smooth, clean 44.1 kHz Stereo Harmonic Club Power-On Chime (zero static/noise).
     */
    private fun buildWarmStartupChimeStereo(): ShortArray {
        val durationSec = 1.25f
        val frames = (SAMPLE_RATE * durationSec).toInt()
        val pcm = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val t = i / SAMPLE_RATE.toDouble()
            val fadeIn = (t / 0.03).coerceIn(0.0, 1.0)
            val env = fadeIn * exp(-2.4 * t)
            val sub = sin(2.0 * PI * 110.0 * t) * 0.34
            val root = sin(2.0 * PI * 220.0 * t) * 0.28
            val fifth = sin(2.0 * PI * 329.63 * t) * 0.20
            val octave = sin(2.0 * PI * 440.0 * t) * 0.16
            val shimmer = sin(2.0 * PI * 659.25 * t) * 0.10 * exp(-3.5 * t)
            val sampleVal = ((sub + root + fifth + octave + shimmer) * env * 0.65).coerceIn(-0.92, 0.92)
            val s = (sampleVal * 32767.0).roundToInt().toShort()
            pcm[i * 2] = s
            pcm[i * 2 + 1] = s
        }
        return pcm
    }

    fun toggleBuiltinTestAudioPreview(volume: Float = 0.85f) {
        if (isReleased) return
        if (_previewingId.value == BUILTIN_TEST_ID) {
            stopPreview()
            return
        }
        stopPreview()
        _previewingId.value = BUILTIN_TEST_ID
        previewJob = scope.launch(Dispatchers.IO) {
            val pcm = testCheckPcm ?: BuiltInTestAudioEngine.buildSamplerSoundCheckPcm().also {
                testCheckPcm = it
            }
            if (_previewingId.value != BUILTIN_TEST_ID || isReleased) return@launch
            ensureMixerLoopRunning()
            while (activeVoices.size >= 8) {
                activeVoices.removeFirstOrNull()
            }
            val voice = VoicePlayback(pcm = pcm, cursor = 0, volume = volume.coerceIn(0f, 1f))
            activePreviewVoice = voice
            activeVoices.add(voice)

            while (isActive && _previewingId.value == BUILTIN_TEST_ID && voice.cursor < pcm.size) {
                delay(40L)
            }
            if (_previewingId.value == BUILTIN_TEST_ID) {
                _previewingId.value = null
            }
            if (activePreviewVoice === voice) {
                activePreviewVoice = null
            }
        }
    }

    fun toggleUriPreview(id: String, uri: Uri, volume: Float = 0.85f) {
        if (isReleased) return
        if (_previewingId.value == id) {
            stopPreview()
            return
        }
        stopPreview()
        _previewingId.value = id
        previewJob = scope.launch(Dispatchers.IO) {
            val v = volume.coerceIn(0f, 1f)
            var tempFileToDelete: File? = null
            try {
                val targetFile: File? = if (uri.scheme == "file" && uri.path != null) {
                    File(uri.path!!).takeIf { it.exists() }
                } else {
                    val tmp = File(context.cacheDir, "preview_${System.currentTimeMillis()}.tmp")
                    val copied = context.contentResolver.openInputStream(uri)?.use { inp ->
                        FileOutputStream(tmp).use { out -> inp.copyTo(out) }
                        true
                    } ?: false
                    if (copied && tmp.exists() && tmp.length() > 0L) {
                        tempFileToDelete = tmp
                        tmp
                    } else {
                        runCatching { tmp.delete() }
                        null
                    }
                }

                if (targetFile == null || _previewingId.value != id || isReleased) {
                    if (_previewingId.value == id) _previewingId.value = null
                    return@launch
                }

                val decoded = decodeFileToStereoPcm44k(targetFile)
                if (_previewingId.value != id || isReleased) return@launch

                if (decoded != null && decoded.isNotEmpty()) {
                    ensureMixerLoopRunning()
                    while (activeVoices.size >= 8) {
                        activeVoices.removeFirstOrNull()
                    }
                    val voice = VoicePlayback(pcm = decoded, cursor = 0, volume = v)
                    activePreviewVoice = voice
                    activeVoices.add(voice)
                    while (isActive && _previewingId.value == id && voice.cursor < decoded.size) {
                        delay(45L)
                    }
                    if (_previewingId.value == id) {
                        _previewingId.value = null
                    }
                    if (activePreviewVoice === voice) {
                        activePreviewVoice = null
                    }
                } else {
                    // Fallback MediaPlayer preview
                    val mp = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        setDataSource(context, uri)
                        setVolume(v, v)
                        setOnPreparedListener { it.start() }
                        setOnCompletionListener {
                            if (_previewingId.value == id) _previewingId.value = null
                        }
                        setOnErrorListener { _, _, _ ->
                            if (_previewingId.value == id) _previewingId.value = null
                            true
                        }
                        prepareAsync()
                    }
                    previewPlayer = mp
                }
            } catch (_: Throwable) {
                if (_previewingId.value == id) _previewingId.value = null
            } finally {
                tempFileToDelete?.let { runCatching { it.delete() } }
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        activePreviewVoice?.let { activeVoices.remove(it) }
        activePreviewVoice = null
        previewPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        previewPlayer = null
        _previewingId.value = null
    }

    fun release() {
        isReleased = true
        stopPreview()
        activeVoices.clear()
        mixerJob?.cancel()
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
        fallbackPlayers.forEach { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        fallbackPlayers.clear()
    }
}
