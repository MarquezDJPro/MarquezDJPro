package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.view.Surface
import androidx.annotation.RequiresApi
import com.example.audio.ConcertAcousticProfile
import com.example.audio.ConcertPcmAudioEngine
import com.example.audio.DeckAudioDspEngine
import com.example.model.CrossfaderCurve
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.MixerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class LocalMediaMeta(
    val title: String,
    val artist: String,
    val durationSeconds: Int,
    val isVideo: Boolean
)

/**
 * Dual-Deck Concert Media & Video Playback Manager:
 * - Routes ALL decodable audio tracks (and MP4 audio) through ConcertPcmAudioEngine:
 *   44.1 kHz Stereo 32-bit Float DSP (True Phase-Coherent 4-Stem Separation, Concert Arena Mastering,
 *   Live Echo / Schroeder Reverb / Flanger / Filter Sweep, OLA Key-Lock).
 * - Keeps MediaPlayer silently attached ONLY to video TextureView Surfaces when MP4 video is loaded
 *   (or automatically falls back to MediaPlayer + DeckAudioDspEngine for exotic codecs).
 */
class DeckVideoPlayerManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val lock = Any()
    val pcmEngine = ConcertPcmAudioEngine(context, scope)

    private val players = ConcurrentHashMap<DeckId, MediaPlayer>()
    private val prepared = ConcurrentHashMap<DeckId, Boolean>().apply {
        put(DeckId.A, false)
        put(DeckId.B, false)
    }
    private val videoPresent = ConcurrentHashMap<DeckId, Boolean>().apply {
        put(DeckId.A, false)
        put(DeckId.B, false)
    }
    private val surfaces = ConcurrentHashMap<DeckId, Surface>()
    private val wantsPlay = ConcurrentHashMap<DeckId, Boolean>().apply {
        put(DeckId.A, false)
        put(DeckId.B, false)
    }
    private val currentUris = ConcurrentHashMap<DeckId, String>()
    private val tempBrakeFactors = ConcurrentHashMap<DeckId, Float>().apply {
        put(DeckId.A, 1f)
        put(DeckId.B, 1f)
    }
    private val lastMixGain = ConcurrentHashMap<DeckId, Float>().apply {
        put(DeckId.A, 0.85f)
        put(DeckId.B, 0.85f)
    }
    private val dspEngines = mapOf(
        DeckId.A to DeckAudioDspEngine(),
        DeckId.B to DeckAudioDspEngine()
    )

    fun setConcertProfile(profile: ConcertAcousticProfile) {
        pcmEngine.setConcertProfile(profile)
    }

    fun getConcertProfile(): ConcertAcousticProfile = pcmEngine.getConcertProfile()

    fun attachSurface(deckId: DeckId, surface: Surface?) {
        synchronized(lock) {
            if (surface == null) {
                surfaces.remove(deckId)
                runCatching { players[deckId]?.setSurface(null) }
                return
            }
            if (!surface.isValid) return
            surfaces[deckId] = surface
            runCatching { players[deckId]?.setSurface(surface) }
        }
    }

    fun detachSurfaceIfMatches(deckId: DeckId, expectedSurface: Surface?) {
        if (expectedSurface == null) return
        synchronized(lock) {
            val current = surfaces[deckId]
            if (current === expectedSurface) {
                surfaces.remove(deckId)
                runCatching { players[deckId]?.setSurface(null) }
            }
        }
    }

    fun loadUri(
        deckId: DeckId,
        uriString: String,
        initialGain: Float,
        seekFraction: Float = 0f,
        autoPlay: Boolean = false,
        onPrepared: (durationSec: Double, hasVideo: Boolean) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
        if (uri == null) {
            onError("Invalid media URI.")
            return
        }

        synchronized(lock) {
            releaseDeckInternal(deckId)
            prepared[deckId] = false
            videoPresent[deckId] = false
            wantsPlay[deckId] = autoPlay
            currentUris[deckId] = uriString
            lastMixGain[deckId] = initialGain
        }

        // Probe briefly on IO thread whether stream contains a video track
        scope.launch(Dispatchers.IO) {
            val hasVideoTrack = detectVideoTrack(uri)
            withContext(Dispatchers.Main) {
                if (currentUris[deckId] != uriString) return@withContext
                videoPresent[deckId] = hasVideoTrack

                // 1. Primary Studio Audio Path: ConcertPcmAudioEngine
                pcmEngine.loadUri(
                    deckId = deckId,
                    uriString = uriString,
                    seekFraction = seekFraction,
                    autoPlay = autoPlay,
                    onPrepared = { durSec ->
                        if (currentUris[deckId] != uriString) return@loadUri
                        prepared[deckId] = true
                        onPrepared(durSec, hasVideoTrack)
                    },
                    onCompleted = {
                        if (currentUris[deckId] != uriString) return@loadUri
                        wantsPlay[deckId] = false
                        onCompleted()
                    },
                    onFallbackRequired = {
                        if (currentUris[deckId] != uriString) return@loadUri
                        // Fallback cleanly to MediaPlayer + DeckAudioDspEngine
                        prepareMediaPlayer(
                            deckId = deckId,
                            uri = uri,
                            uriString = uriString,
                            mutedForVideoSync = false,
                            initialGain = initialGain,
                            seekFraction = seekFraction,
                            autoPlay = autoPlay,
                            onPrepared = onPrepared,
                            onCompleted = onCompleted,
                            onError = onError
                        )
                    }
                )

                // 2. If MP4/MKV Video track is present, keep muted MediaPlayer synced on TextureView Surface
                if (hasVideoTrack) {
                    prepareMediaPlayer(
                        deckId = deckId,
                        uri = uri,
                        uriString = uriString,
                        mutedForVideoSync = true,
                        initialGain = 0f,
                        seekFraction = seekFraction,
                        autoPlay = autoPlay,
                        onPrepared = { durSec, _ ->
                            if (!pcmEngine.isDeckReady(deckId)) {
                                prepared[deckId] = true
                                onPrepared(durSec, true)
                            }
                        },
                        onCompleted = {
                            if (!pcmEngine.isDeckReady(deckId)) {
                                wantsPlay[deckId] = false
                                onCompleted()
                            }
                        },
                        onError = { msg ->
                            if (!pcmEngine.isDeckReady(deckId)) {
                                onError(msg)
                            }
                        }
                    )
                }
            }
        }
    }

    private fun detectVideoTrack(uri: Uri): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            var found = false
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) {
                    found = true
                    break
                }
            }
            found
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun prepareMediaPlayer(
        deckId: DeckId,
        uri: Uri,
        uriString: String,
        mutedForVideoSync: Boolean,
        initialGain: Float,
        seekFraction: Float,
        autoPlay: Boolean,
        onPrepared: (durationSec: Double, hasVideo: Boolean) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    ) {
        val mp = MediaPlayer()
        players[deckId] = mp

        runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
            )
            mp.setDataSource(context, uri)
            surfaces[deckId]?.takeIf { it.isValid }?.let { mp.setSurface(it) }

            mp.setOnPreparedListener { player ->
                if (players[deckId] !== player || currentUris[deckId] != uriString) {
                    runCatching { player.release() }
                    return@setOnPreparedListener
                }
                val durSec = runCatching { (player.duration.coerceAtLeast(0)) / 1000.0 }.getOrDefault(0.0)
                val hasVideo = runCatching { player.videoWidth > 0 && player.videoHeight > 0 }.getOrDefault(false)
                if (mutedForVideoSync && pcmEngine.isDeckReady(deckId)) {
                    runCatching { player.setVolume(0f, 0f) }
                } else {
                    runCatching { dspEngines[deckId]?.attachToSession(player.audioSessionId) }
                    runCatching { player.setVolume(initialGain, initialGain) }
                    prepared[deckId] = true
                }
                if (seekFraction > 0f && durSec > 0.0) {
                    runCatching {
                        val ms = (durSec * 1000.0 * seekFraction.coerceIn(0f, 1f)).toInt()
                        player.seekTo(ms)
                    }
                }
                onPrepared(durSec, hasVideo)
                if (wantsPlay[deckId] == true || autoPlay) {
                    runCatching { player.start() }
                }
            }
            mp.setOnCompletionListener {
                if (!pcmEngine.isDeckReady(deckId)) {
                    wantsPlay[deckId] = false
                    onCompleted()
                }
            }
            mp.setOnErrorListener { player, what, extra ->
                if (players[deckId] === player && !pcmEngine.isDeckReady(deckId)) {
                    prepared[deckId] = false
                    wantsPlay[deckId] = false
                    onError("Video/audio decoder error ($what/$extra).")
                }
                true
            }
            mp.prepareAsync()
        }.onFailure { err ->
            synchronized(lock) {
                if (players[deckId] === mp) players.remove(deckId)
            }
            runCatching { mp.release() }
            if (!pcmEngine.isDeckReady(deckId)) {
                onError(err.localizedMessage ?: "Could not open media file.")
            }
        }
    }

    fun setPlaying(deckId: DeckId, play: Boolean) {
        wantsPlay[deckId] = play
        if (pcmEngine.isDeckReady(deckId)) {
            pcmEngine.setPlaying(deckId, play)
        }
        val mp = players[deckId] ?: return
        runCatching {
            if (pcmEngine.isDeckReady(deckId)) mp.setVolume(0f, 0f)
            if (play && !mp.isPlaying) {
                mp.start()
            } else if (!play && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    fun pauseForBackground() {
        DeckId.entries.forEach { deckId ->
            if (pcmEngine.isDeckReady(deckId)) {
                pcmEngine.setPlaying(deckId, false)
            }
            val mp = players[deckId] ?: return@forEach
            runCatching {
                if (mp.isPlaying) mp.pause()
            }
        }
    }

    fun cueToStart(deckId: DeckId) {
        wantsPlay[deckId] = false
        if (pcmEngine.isDeckReady(deckId)) {
            pcmEngine.setPlaying(deckId, false)
            pcmEngine.seekToSeconds(deckId, 0.0)
        }
        val mp = players[deckId] ?: return
        runCatching {
            if (mp.isPlaying) mp.pause()
            mp.seekTo(0)
        }
    }

    fun seekToFraction(deckId: DeckId, fraction: Float) {
        if (pcmEngine.isDeckReady(deckId)) {
            pcmEngine.seekToFraction(deckId, fraction)
        }
        val mp = players[deckId] ?: return
        runCatching {
            val dur = mp.duration
            if (dur > 0) {
                mp.seekTo((dur * fraction.coerceIn(0f, 1f)).toInt())
            }
        }
    }

    fun seekToSeconds(deckId: DeckId, seconds: Double) {
        if (pcmEngine.isDeckReady(deckId)) {
            pcmEngine.seekToSeconds(deckId, seconds)
        }
        val mp = players[deckId] ?: return
        runCatching {
            val dur = mp.duration
            if (dur > 0) {
                val targetMs = (seconds * 1000.0).toInt().coerceIn(0, dur)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    mp.seekTo(targetMs.toLong(), MediaPlayer.SEEK_CLOSEST)
                } else {
                    mp.seekTo(targetMs)
                }
            }
        }
    }

    fun setPitchPercent(deckId: DeckId, pitchPercent: Float) {
        applyPlaybackRateAndKey(deckId, pitchPercent, keyShiftSemitones = 0, isKeyLockEnabled = true)
    }

    fun applyPlaybackRateAndKey(
        deckId: DeckId,
        pitchPercent: Float,
        keyShiftSemitones: Int,
        isKeyLockEnabled: Boolean
    ) {
        val baseSpeed = (1f + pitchPercent / 100f).coerceIn(0.5f, 2f)
        val brakeFactor = (tempBrakeFactors[deckId] ?: 1f).coerceIn(0.25f, 1f)
        val effectiveSpeed = (baseSpeed * brakeFactor).coerceIn(0.25f, 2f)

        // Keep video MediaPlayer tempo matched when MP4 video is playing
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            players[deckId]?.let { mp ->
                val semitoneMult = Math.pow(2.0, keyShiftSemitones.coerceIn(-12, 12) / 12.0).toFloat()
                val effectivePitch = (if (isKeyLockEnabled) {
                    semitoneMult * brakeFactor
                } else {
                    effectiveSpeed * semitoneMult
                }).coerceIn(0.25f, 2f)
                Api23SpeedHelper.applySpeedAndPitch(mp, effectiveSpeed, effectivePitch)
            }
        }
    }

    fun setTempBrakeFactor(
        deckId: DeckId,
        factor: Float,
        pitchPercent: Float,
        keyShiftSemitones: Int,
        isKeyLockEnabled: Boolean
    ) {
        tempBrakeFactors[deckId] = factor.coerceIn(0.25f, 1f)
        applyPlaybackRateAndKey(deckId, pitchPercent, keyShiftSemitones, isKeyLockEnabled)
    }

    fun clearTempBrakeFactor(deckId: DeckId) {
        tempBrakeFactors[deckId] = 1f
    }

    fun updateMixGain(
        deckId: DeckId,
        deckVolume: Float,
        crossfader: Float,
        masterVolume: Float,
        curve: CrossfaderCurve,
        deckGain: Float = 0.5f,
        extraGainMultiplier: Float = 1f
    ) {
        val xfGain = computeCrossfaderGain(deckId, crossfader, curve)
        val trimMult = if (deckGain < 0.5f) (deckGain * 2f).coerceIn(0f, 1f) else 1f
        val channelGain = (deckVolume * xfGain * extraGainMultiplier.coerceIn(0f, 1f)).coerceIn(0f, 1.25f)
        lastMixGain[deckId] = channelGain

        val mp = players[deckId] ?: return
        if (pcmEngine.isDeckReady(deckId)) {
            runCatching { mp.setVolume(0f, 0f) }
        } else {
            val mpGain = (channelGain * masterVolume * trimMult).coerceIn(0f, 1f)
            runCatching { mp.setVolume(mpGain, mpGain) }
        }
    }

    fun applyDeckDsp(deck: DeckState, mixer: MixerState) {
        if (pcmEngine.isDeckReady(deck.deckId)) {
            val brake = tempBrakeFactors[deck.deckId] ?: 1f
            val channelGain = lastMixGain[deck.deckId]
                ?: (deck.volume * computeCrossfaderGain(deck.deckId, mixer.crossfader, mixer.crossfaderCurve))
            pcmEngine.updateDeckState(deck, mixer, channelGain, brake)
        } else {
            if (prepared[deck.deckId] != true) return
            dspEngines[deck.deckId]?.applyDeckAndMixDsp(deck, mixer)
        }
    }

    fun getCurrentPositionSeconds(deckId: DeckId): Double? {
        if (pcmEngine.isDeckReady(deckId)) {
            val pcmPos = pcmEngine.getCurrentPositionSeconds(deckId)
            // Keep video MediaPlayer smoothly aligned if drifted > 220ms
            if (pcmPos != null && videoPresent[deckId] == true) {
                players[deckId]?.let { mp ->
                    runCatching {
                        val vidPos = mp.currentPosition / 1000.0
                        if (abs(vidPos - pcmPos) > 0.22 && mp.isPlaying) {
                            mp.seekTo((pcmPos * 1000.0).toInt())
                        }
                    }
                }
            }
            return pcmPos
        }
        val mp = players[deckId] ?: return null
        if (prepared[deckId] != true) return null
        return runCatching { mp.currentPosition / 1000.0 }.getOrNull()
    }

    fun isLoaded(deckId: DeckId): Boolean =
        pcmEngine.isDeckReady(deckId) || prepared[deckId] == true

    suspend fun extractArtworkBitmap(uriString: String, isVideoHint: Boolean): Bitmap? =
        withContext(Dispatchers.IO) {
            val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val embedded = retriever.embeddedPicture
                if (embedded != null && embedded.isNotEmpty()) {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(embedded, 0, embedded.size, opts)
                    var sampleSize = 1
                    val maxDim = maxOf(opts.outWidth, opts.outHeight)
                    while (maxDim / sampleSize > 320) {
                        sampleSize *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val bmp = BitmapFactory.decodeByteArray(embedded, 0, embedded.size, decodeOpts)
                    if (bmp != null) return@withContext bmp
                }

                val hasVideo = isVideoHint ||
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
                if (hasVideo) {
                    val frame = retriever.getFrameAtTime(2_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(0L)
                    if (frame != null) {
                        val scale = 256f / maxOf(frame.width, frame.height).coerceAtLeast(1)
                        return@withContext if (scale < 1f) {
                            val w = (frame.width * scale).toInt().coerceAtLeast(1)
                            val h = (frame.height * scale).toInt().coerceAtLeast(1)
                            val scaled = Bitmap.createScaledBitmap(frame, w, h, true)
                            if (scaled !== frame) frame.recycle()
                            scaled
                        } else {
                            frame
                        }
                    }
                }
                null
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    fun probeMetadata(uri: Uri, fallbackName: String, onResult: (LocalMediaMeta) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            var title = fallbackName.substringBeforeLast('.').ifBlank { "Local Media" }
            var artist = "Local Device"
            var durationSec = 0
            var hasVideo = false
            runCatching {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                durationSec = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.div(1000L) ?: 0L).toInt()
                hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            }
            runCatching { retriever.release() }
            withContext(Dispatchers.Main) {
                onResult(
                    LocalMediaMeta(
                        title = title,
                        artist = artist,
                        durationSeconds = durationSec,
                        isVideo = hasVideo
                    )
                )
            }
        }
    }

    fun releaseDeck(deckId: DeckId) {
        synchronized(lock) {
            releaseDeckInternal(deckId)
        }
    }

    private fun releaseDeckInternal(deckId: DeckId) {
        prepared[deckId] = false
        videoPresent[deckId] = false
        wantsPlay[deckId] = false
        currentUris.remove(deckId)
        pcmEngine.releaseDeck(deckId)
        dspEngines[deckId]?.release()
        players.remove(deckId)?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    fun releaseAll() {
        releaseDeck(DeckId.A)
        releaseDeck(DeckId.B)
        pcmEngine.releaseAll()
        synchronized(lock) {
            surfaces.clear()
        }
    }

    companion object {
        fun computeCrossfaderGain(deckId: DeckId, crossfader: Float, curve: CrossfaderCurve): Float {
            val x = crossfader.coerceIn(0f, 1f)
            return when (curve) {
                CrossfaderCurve.SMOOTH -> {
                    val angle = x * (Math.PI / 2.0)
                    if (deckId == DeckId.A) cos(angle).toFloat() else sin(angle).toFloat()
                }
                CrossfaderCurve.SHARP -> {
                    if (deckId == DeckId.A) (1f - x) else x
                }
                CrossfaderCurve.CUT -> {
                    if (deckId == DeckId.A) {
                        if (x > 0.92f) 0f else 1f
                    } else {
                        if (x < 0.08f) 0f else 1f
                    }
                }
            }.coerceIn(0f, 1f)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.M)
private object Api23SpeedHelper {
    fun applySpeedAndPitch(player: MediaPlayer, speed: Float, pitch: Float) {
        runCatching {
            val wasPlaying = player.isPlaying
            val params: PlaybackParams = player.playbackParams
            params.speed = speed.coerceIn(0.25f, 2.0f)
            params.pitch = pitch.coerceIn(0.25f, 2.0f)
            player.playbackParams = params
            if (!wasPlaying && player.isPlaying) {
                player.pause()
            }
        }
    }
}
