package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.CrossfaderCurve
import com.example.model.CrossoverMode
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.EffectType
import com.example.model.HotCuePad
import com.example.model.JogMode
import com.example.model.MixerChannelMode
import com.example.model.MixerState
import com.example.model.PadMode
import com.example.model.StemFxTarget
import com.example.model.StemsState
import com.example.model.VideoMixMode
import org.json.JSONArray
import org.json.JSONObject

data class SavedBoothSession(
    val deckA: DeckState,
    val deckB: DeckState,
    val mixer: MixerState,
    val setTimerSeconds: Long,
    val isSetTimerRunning: Boolean,
    val savedAtMillis: Long
)

/**
 * Automatically persists and restores the complete dual-deck booth state (decks, cue points,
 * stems, EQ, crossover, video mode, crossfader, MP4/audio URIs, and set timer) whenever the user
 * switches to the phone Home screen or the OS reclaims background memory.
 */
class SessionStateRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("marquez_dj_pro_session", Context.MODE_PRIVATE)

    fun save(session: SavedBoothSession, synchronous: Boolean = false) {
        val json = serialize(session)
        val editor = prefs.edit().putString(KEY_SESSION_JSON, json)
        if (synchronous) {
            editor.commit()
        } else {
            editor.apply()
        }
    }

    fun load(): SavedBoothSession? {
        val raw = prefs.getString(KEY_SESSION_JSON, null) ?: return null
        return deserialize(raw)
    }

    fun clear() {
        prefs.edit().remove(KEY_SESSION_JSON).apply()
    }

    companion object {
        private const val KEY_SESSION_JSON = "saved_booth_session_v1"

        fun serialize(session: SavedBoothSession): String = encodeSession(session)

        fun deserialize(raw: String): SavedBoothSession? =
            runCatching { decodeSession(raw) }.getOrNull()

        private fun encodeSession(session: SavedBoothSession): String {
        return JSONObject().apply {
            put("deckA", encodeDeck(session.deckA))
            put("deckB", encodeDeck(session.deckB))
            put("mixer", encodeMixer(session.mixer))
            put("setTimerSeconds", session.setTimerSeconds)
            put("isSetTimerRunning", session.isSetTimerRunning)
            put("savedAtMillis", session.savedAtMillis)
        }.toString()
    }

    private fun decodeSession(raw: String): SavedBoothSession {
        val obj = JSONObject(raw)
        return SavedBoothSession(
            deckA = decodeDeck(DeckId.A, obj.getJSONObject("deckA")),
            deckB = decodeDeck(DeckId.B, obj.getJSONObject("deckB")),
            mixer = decodeMixer(obj.getJSONObject("mixer")),
            setTimerSeconds = obj.optLong("setTimerSeconds", 0L),
            isSetTimerRunning = obj.optBoolean("isSetTimerRunning", false),
            savedAtMillis = obj.optLong("savedAtMillis", 0L)
        )
    }

    private fun encodeDeck(d: DeckState): JSONObject {
        val cuesArr = JSONArray().apply {
            d.hotCues.forEach { c ->
                put(JSONObject().apply {
                    put("index", c.index)
                    put("label", c.label)
                    put("isSet", c.isSet)
                    put("pos", c.positionSeconds)
                })
            }
        }
        val peaksArr = JSONArray().apply {
            d.waveformPeaks.forEach { put(it.toDouble()) }
        }
        return JSONObject().apply {
            put("title", d.title)
            put("artist", d.artist)
            put("bpm", d.bpm)
            put("musicalKey", d.musicalKey)
            put("keyShiftSemitones", d.keyShiftSemitones)
            put("elapsedSeconds", d.elapsedSeconds)
            put("totalSeconds", d.totalSeconds)
            put("isPlaying", d.isPlaying)
            put("isSyncEnabled", d.isSyncEnabled)
            put("isKeyLockEnabled", d.isKeyLockEnabled)
            put("isSlipModeEnabled", d.isSlipModeEnabled)
            put("pitchPercent", d.pitchPercent.toDouble())
            put("loopActive", d.loopActive)
            put("loopSizeBeats", d.loopSizeBeats.toDouble())
            put("loopInSet", d.loopInSet)
            put("loopOutSet", d.loopOutSet)
            put("padMode", d.padMode.name)
            put("hotCues", cuesArr)
            put("jogMode", d.jogMode.name)
            put("eqHigh", d.eqHigh.toDouble())
            put("eqMid", d.eqMid.toDouble())
            put("eqLow", d.eqLow.toDouble())
            put("eqHighKill", d.eqHighKill)
            put("eqMidKill", d.eqMidKill)
            put("eqLowKill", d.eqLowKill)
            put("filter", d.filter.toDouble())
            put("gain", d.gain.toDouble())
            put("volume", d.volume.toDouble())
            put("vocalLevel", d.stems.vocalLevel.toDouble())
            put("instLevel", d.stems.instrumentsLevel.toDouble())
            put("bassLevel", d.stems.bassLevel.toDouble())
            put("drumsLevel", d.stems.drumsLevel.toDouble())
            put("vocalMuted", d.stems.vocalMuted)
            put("instMuted", d.stems.instrumentsMuted)
            put("bassMuted", d.stems.bassMuted)
            put("drumsMuted", d.stems.drumsMuted)
            put("peaks", peaksArr)
            put("mediaUri", d.mediaUri.orEmpty())
            put("isVideo", d.isVideo)
            put("isPflActive", d.isPflActive)
        }
    }

    private fun decodeDeck(deckId: DeckId, o: JSONObject): DeckState {
        val cuesArr = o.optJSONArray("hotCues")
        val hotCues = if (cuesArr != null && cuesArr.length() == 8) {
            (0 until 8).map { idx ->
                val c = cuesArr.getJSONObject(idx)
                HotCuePad(
                    index = c.optInt("index", idx + 1),
                    label = c.optString("label", "CUE ${idx + 1}"),
                    isSet = c.optBoolean("isSet", false),
                    positionSeconds = c.optDouble("pos", 0.0)
                )
            }
        } else {
            (1..8).map { HotCuePad(it) }
        }
        val peaksArr = o.optJSONArray("peaks")
        val peaks = if (peaksArr != null) {
            (0 until peaksArr.length()).map { peaksArr.optDouble(it, 0.25).toFloat() }
        } else emptyList()

        return DeckState(
            deckId = deckId,
            title = o.optString("title", ""),
            artist = o.optString("artist", ""),
            bpm = o.optDouble("bpm", 0.0),
            musicalKey = o.optString("musicalKey", "--"),
            keyShiftSemitones = o.optInt("keyShiftSemitones", 0),
            elapsedSeconds = o.optDouble("elapsedSeconds", 0.0),
            totalSeconds = o.optDouble("totalSeconds", 0.0),
            isPlaying = o.optBoolean("isPlaying", false),
            isSyncEnabled = o.optBoolean("isSyncEnabled", false),
            isKeyLockEnabled = o.optBoolean("isKeyLockEnabled", true),
            isSlipModeEnabled = o.optBoolean("isSlipModeEnabled", false),
            pitchPercent = o.optDouble("pitchPercent", 0.0).toFloat(),
            loopActive = o.optBoolean("loopActive", false),
            loopSizeBeats = o.optDouble("loopSizeBeats", 4.0).toFloat(),
            loopInSet = o.optBoolean("loopInSet", false),
            loopOutSet = o.optBoolean("loopOutSet", false),
            padMode = runCatching { PadMode.valueOf(o.optString("padMode")) }.getOrDefault(PadMode.HOT_CUE),
            hotCues = hotCues,
            jogMode = runCatching { JogMode.valueOf(o.optString("jogMode")) }.getOrDefault(JogMode.SCRATCH),
            eqHigh = o.optDouble("eqHigh", 0.5).toFloat(),
            eqMid = o.optDouble("eqMid", 0.5).toFloat(),
            eqLow = o.optDouble("eqLow", 0.5).toFloat(),
            eqHighKill = o.optBoolean("eqHighKill", false),
            eqMidKill = o.optBoolean("eqMidKill", false),
            eqLowKill = o.optBoolean("eqLowKill", false),
            filter = o.optDouble("filter", 0.5).toFloat(),
            gain = o.optDouble("gain", 0.5).toFloat(),
            volume = o.optDouble("volume", 0.85).toFloat(),
            stems = StemsState(
                vocalLevel = o.optDouble("vocalLevel", 1.0).toFloat(),
                instrumentsLevel = o.optDouble("instLevel", 1.0).toFloat(),
                bassLevel = o.optDouble("bassLevel", 1.0).toFloat(),
                drumsLevel = o.optDouble("drumsLevel", 1.0).toFloat(),
                vocalMuted = o.optBoolean("vocalMuted", false),
                instrumentsMuted = o.optBoolean("instMuted", false),
                bassMuted = o.optBoolean("bassMuted", false),
                drumsMuted = o.optBoolean("drumsMuted", false)
            ),
            waveformPeaks = peaks,
            mediaUri = o.optString("mediaUri", "").takeIf { it.isNotBlank() },
            isVideo = o.optBoolean("isVideo", false),
            isPflActive = o.optBoolean("isPflActive", false)
        )
    }

    private fun encodeMixer(m: MixerState): JSONObject {
        return JSONObject().apply {
            put("channelMode", m.channelMode.name)
            put("crossfader", m.crossfader.toDouble())
            put("crossfaderCurve", m.crossfaderCurve.name)
            put("masterVolume", m.masterVolume.toDouble())
            put("samplerVolume", m.samplerVolume.toDouble())
            put("crossoverMode", m.crossoverMode.name)
            put("crossoverLowHz", m.crossoverLowHz.toDouble())
            put("crossoverHighHz", m.crossoverHighHz.toDouble())
            put("videoMixMode", m.videoMixMode.name)
            put("videoLinkCrossfader", m.videoLinkCrossfader)
            put("videoCrossfader", m.videoCrossfader.toDouble())
            put("selectedEffect", m.selectedEffect.name)
            put("effectActive", m.effectActive)
            put("effectWetDry", m.effectWetDry.toDouble())
            put("effectParamX", m.effectParamX.toDouble())
            put("effectBeatSync", m.effectBeatSync)
            put("effectStemTarget", m.effectStemTarget.name)
            put("concertProfile", m.concertProfile.name)
        }
    }

    private fun decodeMixer(o: JSONObject): MixerState {
        return MixerState(
            channelMode = runCatching { MixerChannelMode.valueOf(o.optString("channelMode")) }.getOrDefault(MixerChannelMode.EQ),
            crossfader = o.optDouble("crossfader", 0.5).toFloat(),
            crossfaderCurve = runCatching { CrossfaderCurve.valueOf(o.optString("crossfaderCurve")) }.getOrDefault(CrossfaderCurve.SMOOTH),
            masterVolume = o.optDouble("masterVolume", 0.85).toFloat(),
            samplerVolume = o.optDouble("samplerVolume", 0.85).toFloat(),
            crossoverMode = runCatching { CrossoverMode.valueOf(o.optString("crossoverMode")) }.getOrDefault(CrossoverMode.THREE_WAY),
            crossoverLowHz = o.optDouble("crossoverLowHz", 250.0).toFloat(),
            crossoverHighHz = o.optDouble("crossoverHighHz", 3200.0).toFloat(),
            videoMixMode = runCatching { VideoMixMode.valueOf(o.optString("videoMixMode")) }.getOrDefault(VideoMixMode.BLEND),
            videoLinkCrossfader = o.optBoolean("videoLinkCrossfader", true),
            videoCrossfader = o.optDouble("videoCrossfader", 0.5).toFloat(),
            selectedEffect = runCatching { EffectType.valueOf(o.optString("selectedEffect")) }.getOrDefault(EffectType.ECHO),
            effectActive = o.optBoolean("effectActive", false),
            effectWetDry = o.optDouble("effectWetDry", 0.45).toFloat(),
            effectParamX = o.optDouble("effectParamX", 0.5).toFloat(),
            effectBeatSync = o.optString("effectBeatSync", "1/2"),
            effectStemTarget = runCatching { StemFxTarget.valueOf(o.optString("effectStemTarget")) }.getOrDefault(StemFxTarget.ALL),
            concertProfile = runCatching {
                com.example.audio.ConcertAcousticProfile.valueOf(o.optString("concertProfile"))
            }.getOrDefault(com.example.audio.ConcertAcousticProfile.CONCERT_ARENA)
        )
    }
    }
}
