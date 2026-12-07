package com.example.network

import com.example.model.CrossfaderCurve
import com.example.model.DeckId
import com.example.model.EffectType
import com.example.model.StemFxTarget
import com.example.model.StemType
import java.util.Locale

/**
 * Generates verified VDJScript commands and queries for the official VirtualDJ
 * Network Control Plugin HTTP API (/execute and /query), including VirtualDJ Stems 2.0.
 */
object VdjScriptBuilder {

    fun deckPrefix(deckId: DeckId): String = "deck ${deckId.vdjIndex}"

    fun playPause(deckId: DeckId): String = "${deckPrefix(deckId)} play_pause"

    fun cue(deckId: DeckId): String = "${deckPrefix(deckId)} cue"

    fun seekPosition(deckId: DeckId, fraction: Float): String {
        val pct = (fraction.coerceIn(0f, 1f) * 100f)
        return String.format(Locale.US, "%s goto %.1f%%", deckPrefix(deckId), pct)
    }

    fun sync(deckId: DeckId): String = "${deckPrefix(deckId)} sync"

    fun keyLock(deckId: DeckId, enabled: Boolean): String =
        "${deckPrefix(deckId)} pitch_lock ${if (enabled) "on" else "off"}"

    fun keyShift(deckId: DeckId, deltaSemitones: Int): String {
        val sign = if (deltaSemitones >= 0) "+" else ""
        return "${deckPrefix(deckId)} key_move $sign$deltaSemitones"
    }

    fun slipMode(deckId: DeckId, enabled: Boolean): String =
        "${deckPrefix(deckId)} slip_mode ${if (enabled) "on" else "off"}"

    fun cloneDeck(targetDeck: DeckId, sourceDeck: DeckId): String =
        "${deckPrefix(targetDeck)} clone_deck ${sourceDeck.vdjIndex}"

    fun pitchPercent(deckId: DeckId, percent: Float): String {
        val clamped = percent.coerceIn(-50f, 50f)
        val formatted = String.format(Locale.US, "%.2f", clamped)
        val sign = if (clamped >= 0f) "+" else ""
        return "${deckPrefix(deckId)} pitch $sign$formatted%"
    }

    fun nudge(deckId: DeckId, delta: Float): String {
        val formatted = String.format(Locale.US, "%.3f", delta)
        return "${deckPrefix(deckId)} jog $formatted"
    }

    fun jogTouch(deckId: DeckId, touched: Boolean): String =
        "${deckPrefix(deckId)} touchwheel_touch ${if (touched) 1 else 0}"

    fun jogWheel(deckId: DeckId, delta: Float, scratchMode: Boolean): String {
        val formatted = String.format(Locale.US, "%.4f", delta)
        return if (scratchMode) {
            "${deckPrefix(deckId)} touchwheel $formatted"
        } else {
            "${deckPrefix(deckId)} jog $formatted"
        }
    }

    fun loopIn(deckId: DeckId): String = "${deckPrefix(deckId)} loop_in"

    fun loopOut(deckId: DeckId): String = "${deckPrefix(deckId)} loop_out"

    fun loopToggle(deckId: DeckId): String = "${deckPrefix(deckId)} loop toggle"

    fun loopBeats(deckId: DeckId, beats: Float): String {
        val beatText = if (beats >= 1f) beats.toInt().toString() else String.format(Locale.US, "%.2f", beats)
        return "${deckPrefix(deckId)} loop $beatText"
    }

    fun loopHalf(deckId: DeckId): String = "${deckPrefix(deckId)} loop 50%"

    fun loopDouble(deckId: DeckId): String = "${deckPrefix(deckId)} loop 200%"

    fun hotCue(deckId: DeckId, padIndex: Int): String =
        "${deckPrefix(deckId)} hot_cue ${padIndex.coerceIn(1, 8)}"

    fun beatJump(deckId: DeckId, beats: Float): String {
        val sign = if (beats >= 0f) "+" else ""
        val beatText = if (beats % 1f == 0f) beats.toInt().toString() else String.format(Locale.US, "%.2f", beats)
        return "${deckPrefix(deckId)} beatjump $sign$beatText"
    }

    fun beatRoll(deckId: DeckId, padIndex: Int): String {
        val rollBeats = when (padIndex) {
            1 -> "1"
            2 -> "0.5"
            3 -> "0.25"
            4 -> "0.125"
            5 -> "2"
            6 -> "0.75"
            7 -> "0.33"
            else -> "0.0625"
        }
        return "${deckPrefix(deckId)} loop_roll $rollBeats"
    }

    fun samplerTrigger(slot: Int): String = "sampler_play_stop ${slot.coerceIn(1, 8)}"

    // --- Real-Time Stems 2.0 Commands ---
    fun stemLevel(deckId: DeckId, stem: StemType, value: Float): String {
        val pct = (value.coerceIn(0f, 1f) * 100).toInt()
        return "${deckPrefix(deckId)} stem '${stem.vdjName}' $pct%"
    }

    fun stemMute(deckId: DeckId, stem: StemType, muted: Boolean): String =
        "${deckPrefix(deckId)} mute_stem '${stem.vdjName}' ${if (muted) "on" else "off"}"

    fun stemIsolateAcapella(deckId: DeckId): String =
        "${deckPrefix(deckId)} stem_pad 'Vocal' isolate"

    fun stemInstrumental(deckId: DeckId): String {
        val p = deckPrefix(deckId)
        return "$p mute_stem 'Vocal' on & $p mute_stem 'Instru' off & $p mute_stem 'Bass' off & $p mute_stem 'Drums' off"
    }

    fun stemVocalEchoOut(deckId: DeckId): String =
        "${deckPrefix(deckId)} padfx 'echo out' 100% 1bt 'stemfx:vocal' & ${deckPrefix(deckId)} mute_stem 'Vocal' on"

    fun stemResetAll(deckId: DeckId): String {
        val p = deckPrefix(deckId)
        return "$p mute_stem 'Vocal' off & $p mute_stem 'Instru' off & $p mute_stem 'Bass' off & $p mute_stem 'Drums' off & " +
            "$p stem 'Vocal' 100% & $p stem 'Instru' 100% & $p stem 'Bass' 100% & $p stem 'Drums' 100%"
    }

    fun eqHigh(deckId: DeckId, value: Float): String =
        "${deckPrefix(deckId)} eq_high ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun eqMid(deckId: DeckId, value: Float): String =
        "${deckPrefix(deckId)} eq_mid ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun eqLow(deckId: DeckId, value: Float): String =
        "${deckPrefix(deckId)} eq_low ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun eqKill(deckId: DeckId, band: String): String =
        "${deckPrefix(deckId)} eq_kill $band"

    fun filter(deckId: DeckId, value: Float): String =
        "${deckPrefix(deckId)} filter ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun gain(deckId: DeckId, value: Float): String =
        "${deckPrefix(deckId)} gain ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun volume(deckId: DeckId, value: Float): String =
        "${deckPrefix(deckId)} level ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun crossfader(value: Float): String =
        "crossfader ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun crossfaderCurve(curve: CrossfaderCurve): String =
        "crossfader_curve ${curve.vdjValue}"

    fun masterVolume(value: Float): String =
        "master_volume ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun effectToggle(effect: EffectType, active: Boolean, stemTarget: StemFxTarget = StemFxTarget.ALL): String {
        val base = "effect_active '${effect.vdjName}' ${if (active) "on" else "off"}"
        return if (stemTarget == StemFxTarget.ALL) {
            base
        } else {
            "$base '${stemTarget.vdjTarget}'"
        }
    }

    fun effectWetDry(effect: EffectType, value: Float): String =
        "effect_slider '${effect.vdjName}' 1 ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun effectParamX(effect: EffectType, value: Float): String =
        "effect_slider '${effect.vdjName}' 2 ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun effectBeatSync(effect: EffectType, beatLabel: String): String =
        "effect_slider '${effect.vdjName}' 2 '$beatLabel'"

    fun loadTrack(deckId: DeckId, filePath: String): String {
        val escaped = filePath.replace("\"", "\\\"")
        return "${deckPrefix(deckId)} load \"$escaped\""
    }

    fun loadSelected(deckId: DeckId): String = "${deckPrefix(deckId)} load"

    fun browserScroll(delta: Int): String {
        val sign = if (delta >= 0) "+" else ""
        return "browser_scroll $sign$delta"
    }

    fun samplerVolume(value: Float): String =
        "sampler_volume ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun pfl(deckId: DeckId, enabled: Boolean): String =
        "${deckPrefix(deckId)} pfl ${if (enabled) "on" else "off"}"

    fun crossover(mode: com.example.model.CrossoverMode, lowHz: Float, highHz: Float): String =
        "eq_mode '${mode.vdjValue}' & param_equal ${lowHz.toInt()} ${highHz.toInt()}"

    fun videoCrossfader(value: Float): String =
        "video_crossfader ${(value.coerceIn(0f, 1f) * 100).toInt()}%"

    fun videoTransition(mode: com.example.model.VideoMixMode): String =
        "video_transition '${mode.vdjName}'"

    fun recordControl(start: Boolean): String =
        if (start) "record start" else "record stop"

    fun queryClock(): String = "get_clock"
}
