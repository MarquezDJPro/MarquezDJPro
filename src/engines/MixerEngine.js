// BAGO: MixerEngine — crossfader curves, routing, auto-mix, smart crossfade, metronome, mic talkover/auto-duck, line input, at Camelot wheel

var CAMELOT_WHEEL = [
  '1A', '2A', '3A', '4A', '5A', '6A', '7A', '8A', '9A', '10A', '11A', '12A',
  '1B', '2B', '3B', '4B', '5B', '6B', '7B', '8B', '9B', '10B', '11B', '12B'
];

export function getCompatibleCamelotKeys(keyStr) {
  if (!keyStr || keyStr === '--') return [];
  var num = parseInt(keyStr, 10);
  var letter = keyStr.slice(-1).toUpperCase();
  if (isNaN(num) || (letter !== 'A' && letter !== 'B')) return [];
  var prev = num === 1 ? 12 : num - 1;
  var next = num === 12 ? 1 : num + 1;
  var otherLetter = letter === 'A' ? 'B' : 'A';
  return [num + letter, prev + letter, next + letter, num + otherLetter];
}

export function createMixerEngine(audioEngine, deckEngines, eventBus) {
  var crossfaderValue = 0.5; // 0 = full Left, 1 = full Right
  var crossfaderCurve = 'smooth'; // 'smooth' | 'sharp' | 'cut'
  var crossfaderReverse = false;
  var deckAssignments = { A: 'left', B: 'right', C: 'left', D: 'right' };

  var masterVolume = 0.85;
  var boothVolume = 0.85;
  var headphoneVolume = 0.8;
  var headphoneMix = 0.5;
  var splitCue = false;
  var masterMono = false;

  var metronomeTimer = null;
  var metronomeEnabled = false;
  var metronomeBpm = 120;

  var autoMixTimer = null;
  var autoMixActive = false;
  var autoMixBeats = 16;

  var micStream = null;
  var micSource = null;
  var micGain = null;
  var micTalkover = false;
  var micAutoDuck = true;

  var lineStream = null;
  var lineSource = null;
  var lineGain = null;

  function init() {
    applyCrossfader();
  }

  function destroy() {
    stopMetronome();
    stopAutoMix();
    disableMic();
    disableLineInput();
  }

  function computeCurveGains(pos) {
    var x = crossfaderReverse ? 1 - pos : pos;
    var left = 1;
    var right = 1;

    if (crossfaderCurve === 'cut') {
      left = x < 0.94 ? 1.0 : 0.0;
      right = x > 0.06 ? 1.0 : 0.0;
    } else if (crossfaderCurve === 'sharp') {
      left = x <= 0.15 ? 1.0 : Math.max(0, 1 - (x - 0.15) / 0.85);
      right = x >= 0.85 ? 1.0 : Math.max(0, x / 0.85);
    } else {
      // Equal power smooth curve
      left = Math.cos(x * Math.PI * 0.5);
      right = Math.sin(x * Math.PI * 0.5);
    }
    return { left: left, right: right };
  }

  function applyCrossfader() {
    var gains = computeCurveGains(crossfaderValue);
    var ids = ['A', 'B', 'C', 'D'];
    for (var i = 0; i < ids.length; i++) {
      var id = ids[i];
      var deck = deckEngines[id];
      if (!deck) continue;
      var assign = deckAssignments[id] || 'thru';
      var g = assign === 'left' ? gains.left : assign === 'right' ? gains.right : 1.0;
      deck.setCrossfaderGain(g);
    }
  }

  function setCrossfader(val) {
    crossfaderValue = Math.max(0, Math.min(1, val));
    applyCrossfader();
    emitMixerState();
  }

  function setCrossfaderCurve(curve) {
    if (curve === 'smooth' || curve === 'sharp' || curve === 'cut') {
      crossfaderCurve = curve;
      applyCrossfader();
      emitMixerState();
    }
  }

  function setCrossfaderReverse(rev) {
    crossfaderReverse = !!rev;
    applyCrossfader();
    emitMixerState();
  }

  function setDeckAssignment(deckId, side) {
    if (side === 'left' || side === 'right' || side === 'thru') {
      deckAssignments[deckId] = side;
      applyCrossfader();
      emitMixerState();
    }
  }

  function setMasterVolume(val) {
    masterVolume = Math.max(0, Math.min(1, val));
    audioEngine.setMasterVolume(masterVolume);
    emitMixerState();
  }

  function setBoothVolume(val) {
    boothVolume = Math.max(0, Math.min(1, val));
    audioEngine.setBoothVolume(boothVolume);
    emitMixerState();
  }

  function setHeadphoneVolume(val) {
    headphoneVolume = Math.max(0, Math.min(1, val));
    refreshPflMonitor();
    emitMixerState();
  }

  function setHeadphoneMix(val) {
    headphoneMix = Math.max(0, Math.min(1, val));
    audioEngine.setHeadphoneMix(headphoneMix);
    emitMixerState();
  }

  function setSplitCue(enabled) {
    splitCue = !!enabled;
    audioEngine.setSplitCue(splitCue);
    emitMixerState();
  }

  function setMasterMono(enabled) {
    masterMono = !!enabled;
    audioEngine.setMasterMono(masterMono);
    emitMixerState();
  }

  function refreshPflMonitor() {
    var hasPfl = false;
    var ids = ['A', 'B', 'C', 'D'];
    for (var i = 0; i < ids.length; i++) {
      var d = deckEngines[ids[i]];
      if (d && d.getState().pflActive) {
        hasPfl = true;
        break;
      }
    }
    audioEngine.setHeadphoneVolume(headphoneVolume, hasPfl);
  }

  function playMetronomeClick() {
    var ctx = audioEngine.getContext();
    var target = audioEngine.getMasterInput();
    if (!ctx || !target) return;
    var osc = ctx.createOscillator();
    var gain = ctx.createGain();
    osc.type = 'triangle';
    osc.frequency.value = 1150;
    gain.gain.setValueAtTime(0.18, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.045);
    osc.connect(gain);
    gain.connect(target);
    osc.start(ctx.currentTime);
    osc.stop(ctx.currentTime + 0.05);
  }

  function startMetronome(bpm) {
    stopMetronome();
    metronomeBpm = Math.max(50, Math.min(220, Number(bpm) || 120));
    metronomeEnabled = true;
    var intervalMs = Math.round(60000 / metronomeBpm);
    playMetronomeClick();
    metronomeTimer = setInterval(playMetronomeClick, intervalMs);
    emitMixerState();
  }

  function stopMetronome() {
    if (metronomeTimer) {
      clearInterval(metronomeTimer);
      metronomeTimer = null;
    }
    metronomeEnabled = false;
    emitMixerState();
  }

  function startAutoMix(fromDeckId, toDeckId, beatCount) {
    stopAutoMix();
    var fromDeck = deckEngines[fromDeckId];
    var toDeck = deckEngines[toDeckId];
    if (!fromDeck || !toDeck) return;

    autoMixBeats = beatCount || 16;
    autoMixActive = true;

    var fromSt = fromDeck.getState();
    var toSt = toDeck.getState();

    // Sync target BPM to source BPM if available
    if (fromSt.bpm > 0 && toSt.bpm > 0) {
      toDeck.syncToMaster(fromSt.bpm);
    }

    // Smart Crossfade point: high energy starts nearer intro/drop, lower energy allows smooth blend
    if (!toSt.isPlaying) {
      var startPos = 0;
      if (toSt.duration > 30 && toSt.energy >= 7) {
        startPos = Math.min(toSt.duration * 0.12, 16);
      }
      toDeck.seek(startPos);
      toDeck.play();
    }

    var bpm = fromSt.bpm || toSt.bpm || 120;
    var durationMs = Math.max(2000, Math.round((60 / bpm) * autoMixBeats * 1000));
    var startTime = Date.now();
    var startXf = crossfaderValue;
    var targetSide = deckAssignments[toDeckId] === 'right' ? 1.0 : 0.0;

    autoMixTimer = setInterval(function () {
      var elapsed = Date.now() - startTime;
      var t = Math.min(1, elapsed / durationMs);
      crossfaderValue = startXf + (targetSide - startXf) * t;
      applyCrossfader();
      if (t >= 1) {
        fromDeck.pause();
        stopAutoMix();
      } else {
        emitMixerState();
      }
    }, 60);

    emitMixerState();
  }

  function stopAutoMix() {
    if (autoMixTimer) {
      clearInterval(autoMixTimer);
      autoMixTimer = null;
    }
    autoMixActive = false;
    emitMixerState();
  }

  function enableMic() {
    if (typeof navigator === 'undefined' || !navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
      return Promise.resolve({ ok: false, message: 'Hindi suportado ang Mic input sa WebView na ito.' });
    }
    return navigator.mediaDevices.getUserMedia({ audio: true }).then(function (stream) {
      audioEngine.resumeIfNeeded();
      var ctx = audioEngine.getContext();
      if (!ctx) return { ok: false, message: 'AudioContext hindi handa.' };
      disableMic();
      micStream = stream;
      micSource = ctx.createMediaStreamSource(stream);
      micGain = ctx.createGain();
      micGain.gain.value = 0.8;
      micSource.connect(micGain);
      micGain.connect(audioEngine.getMasterInput());
      emitMixerState();
      return { ok: true };
    }).catch(function () {
      return { ok: false, message: 'Tinanggihan o hindi available ang microphone permission.' };
    });
  }

  function disableMic() {
    if (micSource) {
      try { micSource.disconnect(); } catch (e) {}
      micSource = null;
    }
    if (micStream) {
      var tracks = micStream.getTracks();
      for (var i = 0; i < tracks.length; i++) tracks[i].stop();
      micStream = null;
    }
    setTalkover(false);
    emitMixerState();
  }

  function setTalkover(active) {
    micTalkover = !!active;
    if (micAutoDuck) {
      var duckFactor = micTalkover ? 0.35 : 1.0;
      audioEngine.setMasterVolume(masterVolume * duckFactor);
    }
    emitMixerState();
  }

  function setMicAutoDuck(enabled) {
    micAutoDuck = !!enabled;
    if (!micAutoDuck) {
      audioEngine.setMasterVolume(masterVolume);
    }
    emitMixerState();
  }

  function enableLineInput() {
    if (typeof navigator === 'undefined' || !navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
      return Promise.resolve({ ok: false, message: 'Hindi suportado ang Line Input capture sa device na ito.' });
    }
    return navigator.mediaDevices.getUserMedia({
      audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false }
    }).then(function (stream) {
      audioEngine.resumeIfNeeded();
      var ctx = audioEngine.getContext();
      if (!ctx) return { ok: false, message: 'AudioContext hindi handa.' };
      disableLineInput();
      lineStream = stream;
      lineSource = ctx.createMediaStreamSource(stream);
      lineGain = ctx.createGain();
      lineGain.gain.value = 0.85;
      lineSource.connect(lineGain);
      lineGain.connect(audioEngine.getMasterInput());
      emitMixerState();
      return { ok: true };
    }).catch(function () {
      return { ok: false, message: 'Walang external Line Input permission/hardware.' };
    });
  }

  function disableLineInput() {
    if (lineSource) {
      try { lineSource.disconnect(); } catch (e) {}
      lineSource = null;
    }
    if (lineStream) {
      var tracks = lineStream.getTracks();
      for (var i = 0; i < tracks.length; i++) tracks[i].stop();
      lineStream = null;
    }
    emitMixerState();
  }

  function getState() {
    return {
      crossfaderValue: crossfaderValue,
      crossfaderCurve: crossfaderCurve,
      crossfaderReverse: crossfaderReverse,
      deckAssignments: Object.assign({}, deckAssignments),
      masterVolume: masterVolume,
      boothVolume: boothVolume,
      headphoneVolume: headphoneVolume,
      headphoneMix: headphoneMix,
      splitCue: splitCue,
      masterMono: masterMono,
      metronomeEnabled: metronomeEnabled,
      metronomeBpm: metronomeBpm,
      autoMixActive: autoMixActive,
      autoMixBeats: autoMixBeats,
      micEnabled: !!micStream,
      micTalkover: micTalkover,
      micAutoDuck: micAutoDuck,
      lineEnabled: !!lineStream
    };
  }

  function emitMixerState() {
    if (eventBus) eventBus.emit('mixer:state', getState());
  }

  return {
    init: init,
    destroy: destroy,
    setCrossfader: setCrossfader,
    setCrossfaderCurve: setCrossfaderCurve,
    setCrossfaderReverse: setCrossfaderReverse,
    setDeckAssignment: setDeckAssignment,
    setMasterVolume: setMasterVolume,
    setBoothVolume: setBoothVolume,
    setHeadphoneVolume: setHeadphoneVolume,
    setHeadphoneMix: setHeadphoneMix,
    setSplitCue: setSplitCue,
    setMasterMono: setMasterMono,
    refreshPflMonitor: refreshPflMonitor,
    startMetronome: startMetronome,
    stopMetronome: stopMetronome,
    startAutoMix: startAutoMix,
    stopAutoMix: stopAutoMix,
    enableMic: enableMic,
    disableMic: disableMic,
    setTalkover: setTalkover,
    setMicAutoDuck: setMicAutoDuck,
    enableLineInput: enableLineInput,
    disableLineInput: disableLineInput,
    getCompatibleCamelotKeys: getCompatibleCamelotKeys,
    getCamelotWheel: function () { return CAMELOT_WHEEL.slice(); },
    getState: getState
  };
}
