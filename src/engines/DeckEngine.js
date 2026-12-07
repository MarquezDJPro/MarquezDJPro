// BAGO: DeckEngine — isang engine bawat deck (A/B default, C/D toggleable), sole owner ng play/pause/stop/seek at audio nodes

export var DECK_COLORS = {
  A: '#00E5FF',
  B: '#FF2E93',
  C: '#FFB300',
  D: '#76FF03'
};

// Shared decode concurrency queue across decks (max 2 large files decoded concurrently)
var activeDecodes = 0;
var decodeQueue = [];

function enqueueDecode(taskFn) {
  decodeQueue.push(taskFn);
  pumpDecodeQueue();
}

function pumpDecodeQueue() {
  if (activeDecodes >= 2 || decodeQueue.length === 0) return;
  var next = decodeQueue.shift();
  activeDecodes++;
  next(function done() {
    activeDecodes = Math.max(0, activeDecodes - 1);
    pumpDecodeQueue();
  });
}

function extractSimpleMetadataAndArt(arrayBuffer, fileName) {
  var title = String(fileName || 'Untitled').replace(/\.[^.]+$/, '');
  var artist = 'Unknown Artist';
  var artworkUrl = '';
  try {
    var bytes = new Uint8Array(arrayBuffer, 0, Math.min(arrayBuffer.byteLength, 262144));
    // Lightweight ID3v2 APIC cover detection (no external dependencies)
    if (bytes.length > 10 && bytes[0] === 0x49 && bytes[1] === 0x44 && bytes[2] === 0x33) {
      var marker = [0x41, 0x50, 0x49, 0x43]; // 'APIC'
      for (var i = 10; i < bytes.length - 32; i++) {
        if (
          bytes[i] === marker[0] &&
          bytes[i + 1] === marker[1] &&
          bytes[i + 2] === marker[2] &&
          bytes[i + 3] === marker[3]
        ) {
          var frameSize =
            ((bytes[i + 4] & 0xff) << 24) |
            ((bytes[i + 5] & 0xff) << 16) |
            ((bytes[i + 6] & 0xff) << 8) |
            (bytes[i + 7] & 0xff);
          if (frameSize > 32 && i + 10 + frameSize <= bytes.length) {
            // Find JPEG FF D8 or PNG 89 50 4E 47 start inside APIC payload
            var start = -1;
            var mime = 'image/jpeg';
            for (var p = i + 10; p < i + 10 + Math.min(frameSize, 128); p++) {
              if (bytes[p] === 0xff && bytes[p + 1] === 0xd8) {
                start = p;
                mime = 'image/jpeg';
                break;
              }
              if (bytes[p] === 0x89 && bytes[p + 1] === 0x50 && bytes[p + 2] === 0x4e && bytes[p + 3] === 0x47) {
                start = p;
                mime = 'image/png';
                break;
              }
            }
            if (start !== -1) {
              var slice = bytes.subarray(start, i + 10 + frameSize);
              var blob = new Blob([slice], { type: mime });
              artworkUrl = URL.createObjectURL(blob);
            }
          }
          break;
        }
      }
    }
    var dashIdx = title.indexOf(' - ');
    if (dashIdx > 0) {
      artist = title.slice(0, dashIdx).trim();
      title = title.slice(dashIdx + 3).trim();
    }
  } catch (e) {
    // Metadata parse is best-effort
  }
  return { title: title, artist: artist, artworkUrl: artworkUrl };
}

export function createDeckEngine(deckId, audioEngine, stemEngine, fxEngine, scratchEngine, eventBus) {
  var audioBuffer = null;
  var sourceNode = null;
  var stemChain = null;
  var scratchLowpass = null;
  var deckGainNode = null;
  var deckAnalyser = null;
  var eqLow = null;
  var eqMid = null;
  var eqHigh = null;
  var filterNode = null;
  var fxChain = null;
  var channelFaderNode = null;
  var crossfaderGainNode = null;
  var pflTapGain = null;

  var state = {
    deckId: deckId,
    color: DECK_COLORS[deckId] || '#00E5FF',
    enabled: deckId === 'A' || deckId === 'B',
    title: '',
    artist: '',
    artworkUrl: '',
    fileSize: 0,
    duration: 0,
    bpm: 0,
    musicalKey: '--',
    energy: 5,
    autoGainFactor: 1.0,
    manualGain: 0.75,
    isPlaying: false,
    playStartTimeCtx: 0,
    offsetSeconds: 0,
    cuePointSeconds: 0,
    isCuePreviewing: false,
    pitchRangePercent: 8,
    pitchPercent: 0,
    pitchBendFactor: 1.0,
    keyLockEnabled: false, // Disabled by default on Android 8 WebView
    channelVolume: 0.85,
    crossfaderGain: 0.75,
    eq: { low: 0, mid: 0, high: 0, killLow: false, killMid: false, killHigh: false },
    filterValue: 0.5,
    pflActive: false,
    pflPostFader: false,
    beatOffsetMs: 0,
    lrcLines: []
  };

  function emitUpdate() {
    if (eventBus) {
      eventBus.emit('deck:state', Object.assign({}, state));
    }
  }

  function ensureGraphBuilt() {
    var ctx = audioEngine.getContext();
    if (!ctx) return false;
    if (deckGainNode) return true;

    stemChain = stemEngine.createDeckChain(deckId);
    scratchLowpass = ctx.createBiquadFilter();
    scratchLowpass.type = 'lowpass';
    scratchLowpass.frequency.value = 12000;
    scratchLowpass.Q.value = 0.7;

    deckGainNode = ctx.createGain();
    deckGainNode.gain.value = state.manualGain * state.autoGainFactor;

    deckAnalyser = ctx.createAnalyser();
    deckAnalyser.fftSize = 256;
    deckAnalyser.smoothingTimeConstant = 0.72;

    eqLow = ctx.createBiquadFilter();
    eqLow.type = 'lowshelf';
    eqLow.frequency.value = 250;

    eqMid = ctx.createBiquadFilter();
    eqMid.type = 'peaking';
    eqMid.frequency.value = 1000;
    eqMid.Q.value = 0.8;

    eqHigh = ctx.createBiquadFilter();
    eqHigh.type = 'highshelf';
    eqHigh.frequency.value = 3500;

    filterNode = ctx.createBiquadFilter();
    filterNode.type = 'allpass';
    filterNode.frequency.value = 20000;

    fxChain = fxEngine.createDeckFxChain(deckId);

    channelFaderNode = ctx.createGain();
    channelFaderNode.gain.value = state.channelVolume;

    crossfaderGainNode = ctx.createGain();
    crossfaderGainNode.gain.value = state.crossfaderGain;

    pflTapGain = ctx.createGain();
    pflTapGain.gain.value = 0.0;

    // Exact Audio Graph:
    // source -> StemEngine -> ScratchEngine lowpass -> Deck Gain -> EQ -> Filter -> FX chain -> Channel Fader -> Crossfader Gain -> Master Bus
    stemChain.output.connect(scratchLowpass);
    scratchLowpass.connect(deckGainNode);

    // Separate tap after Deck Gain for deck analyser and pre-fader PFL
    deckGainNode.connect(deckAnalyser);
    deckGainNode.connect(pflTapGain);

    deckGainNode.connect(eqLow);
    eqLow.connect(eqMid);
    eqMid.connect(eqHigh);
    eqHigh.connect(filterNode);
    filterNode.connect(fxChain.input);
    fxChain.output.connect(channelFaderNode);
    channelFaderNode.connect(crossfaderGainNode);
    crossfaderGainNode.connect(audioEngine.getMasterInput());

    if (audioEngine.getCueBusInput()) {
      pflTapGain.connect(audioEngine.getCueBusInput());
    }

    scratchEngine.registerDeckHooks(deckId, {
      getSourceNode: function () { return sourceNode; },
      getLowpassNode: function () { return scratchLowpass; },
      getNominalRate: function () { return (1 + state.pitchPercent / 100) * state.pitchBendFactor; },
      pauseForReverse: function () {
        if (state.isPlaying) pause();
      },
      resumeFromReverse: function () {
        if (audioBuffer && !state.isPlaying) play();
      }
    });

    return true;
  }

  function init() {}

  function unloadTrack() {
    stopSourceOnly();
    if (state.artworkUrl) {
      try { URL.revokeObjectURL(state.artworkUrl); } catch (e) {}
    }
    audioBuffer = null;
    state.isPlaying = false;
    state.offsetSeconds = 0;
    state.cuePointSeconds = 0;
    state.title = '';
    state.artist = '';
    state.artworkUrl = '';
    state.duration = 0;
    state.bpm = 0;
    state.musicalKey = '--';
    state.lrcLines = [];
    emitUpdate();
  }

  function destroy() {
    unloadTrack();
    var nodes = [
      scratchLowpass,
      deckGainNode,
      deckAnalyser,
      eqLow,
      eqMid,
      eqHigh,
      filterNode,
      channelFaderNode,
      crossfaderGainNode,
      pflTapGain
    ];
    for (var i = 0; i < nodes.length; i++) {
      if (nodes[i]) {
        try { nodes[i].disconnect(); } catch (e) {}
      }
    }
    deckGainNode = null;
    deckAnalyser = null;
  }

  function stopSourceOnly() {
    if (sourceNode) {
      sourceNode.onended = null;
      try { sourceNode.stop(); } catch (e) {}
      try { sourceNode.disconnect(); } catch (e) {}
      sourceNode = null;
    }
  }

  function getCurrentTimeSeconds() {
    var ctx = audioEngine.getContext();
    if (!state.isPlaying || !ctx) {
      return state.offsetSeconds;
    }
    var rate = (1 + state.pitchPercent / 100) * state.pitchBendFactor;
    var elapsed = (ctx.currentTime - state.playStartTimeCtx) * rate;
    var pos = state.offsetSeconds + elapsed;
    if (state.duration > 0) {
      return Math.max(0, Math.min(state.duration, pos));
    }
    return Math.max(0, pos);
  }

  function loadFile(file, onDecoded) {
    if (!file) return;
    audioEngine.resumeIfNeeded();
    ensureGraphBuilt();

    enqueueDecode(function (done) {
      var reader = new FileReader();
      reader.onload = function () {
        var ctx = audioEngine.getContext();
        if (!ctx) {
          done();
          return;
        }
        var rawBuf = reader.result;
        var meta = extractSimpleMetadataAndArt(rawBuf, file.name);
        ctx.decodeAudioData(
          rawBuf.slice(0),
          function (decoded) {
            unloadTrack();
            audioBuffer = decoded;
            state.title = meta.title;
            state.artist = meta.artist;
            state.artworkUrl = meta.artworkUrl;
            state.fileSize = file.size || 0;
            state.duration = decoded.duration || 0;
            state.offsetSeconds = 0;
            state.cuePointSeconds = 0;
            stemEngine.inspectMonoCompatibility(deckId, decoded);
            emitUpdate();
            if (eventBus) {
              eventBus.emit('deck:trackLoaded', {
                deckId: deckId,
                buffer: decoded,
                title: state.title,
                artist: state.artist,
                fileSize: state.fileSize,
                duration: state.duration
              });
            }
            if (onDecoded) onDecoded(decoded, state);
            done();
          },
          function () {
            if (eventBus) {
              eventBus.emit('deck:error', { deckId: deckId, message: 'Hindi ma-decode ang file: ' + file.name });
            }
            done();
          }
        );
      };
      reader.onerror = function () {
        done();
      };
      reader.readAsArrayBuffer(file);
    });
  }

  function play() {
    if (!audioBuffer) return;
    audioEngine.resumeIfNeeded();
    ensureGraphBuilt();
    var ctx = audioEngine.getContext();
    if (!ctx) return;

    stopSourceOnly();
    var startPos = Math.max(0, Math.min(audioBuffer.duration - 0.01, state.offsetSeconds));
    var src = ctx.createBufferSource();
    src.buffer = audioBuffer;
    src.playbackRate.value = Math.max(0.25, (1 + state.pitchPercent / 100) * state.pitchBendFactor);
    src.connect(stemChain.input);

    src.onended = function () {
      if (sourceNode === src && state.isPlaying) {
        state.isPlaying = false;
        state.offsetSeconds = 0;
        emitUpdate();
      }
    };

    sourceNode = src;
    state.playStartTimeCtx = ctx.currentTime;
    state.isPlaying = true;
    src.start(0, startPos);
    emitUpdate();
  }

  function pause() {
    if (!state.isPlaying) return;
    state.offsetSeconds = getCurrentTimeSeconds();
    state.isPlaying = false;
    stopSourceOnly();
    emitUpdate();
  }

  function stop() {
    state.isPlaying = false;
    state.offsetSeconds = state.cuePointSeconds;
    stopSourceOnly();
    emitUpdate();
  }

  function seek(seconds) {
    if (!audioBuffer) return;
    var clamped = Math.max(0, Math.min(state.duration || 0, seconds));
    var wasPlaying = state.isPlaying;
    state.offsetSeconds = clamped;
    if (wasPlaying) {
      play();
    } else {
      emitUpdate();
    }
  }

  function cueTap() {
    if (!audioBuffer) return;
    if (!state.isPlaying) {
      state.cuePointSeconds = state.offsetSeconds;
    } else {
      pause();
      state.offsetSeconds = state.cuePointSeconds;
    }
    emitUpdate();
  }

  function cueHold(down) {
    if (!audioBuffer) return;
    if (down) {
      state.isCuePreviewing = true;
      state.offsetSeconds = state.cuePointSeconds;
      play();
    } else if (state.isCuePreviewing) {
      state.isCuePreviewing = false;
      pause();
      state.offsetSeconds = state.cuePointSeconds;
      emitUpdate();
    }
  }

  function setPitchRange(rangePct) {
    state.pitchRangePercent = rangePct;
    state.pitchPercent = Math.max(-rangePct, Math.min(rangePct, state.pitchPercent));
    updateSourceRate();
    emitUpdate();
  }

  function setPitchPercent(pct) {
    var r = state.pitchRangePercent;
    state.pitchPercent = Math.max(-r, Math.min(r, pct));
    updateSourceRate();
    emitUpdate();
  }

  function resetPitch() {
    state.pitchPercent = 0;
    state.pitchBendFactor = 1.0;
    updateSourceRate();
    emitUpdate();
  }

  function pitchBend(direction, active) {
    state.pitchBendFactor = active ? (direction > 0 ? 1.04 : 0.96) : 1.0;
    updateSourceRate();
  }

  function updateSourceRate() {
    var ctx = audioEngine.getContext();
    if (!sourceNode || !ctx || scratchEngine.isDeckScratching(deckId)) return;
    var target = Math.max(0.25, (1 + state.pitchPercent / 100) * state.pitchBendFactor);
    sourceNode.playbackRate.setTargetAtTime(target, ctx.currentTime, 0.015);
  }

  function syncToMaster(masterBpm, masterBeatPhaseSec) {
    if (!state.bpm || !masterBpm) return;
    var pct = ((masterBpm / state.bpm) - 1) * 100;
    state.pitchPercent = Math.max(-state.pitchRangePercent, Math.min(state.pitchRangePercent, pct));
    updateSourceRate();
    if (typeof masterBeatPhaseSec === 'number') {
      var cur = getCurrentTimeSeconds();
      var beatLen = 60 / masterBpm;
      var myPhase = cur % beatLen;
      var diff = masterBeatPhaseSec - myPhase;
      state.beatOffsetMs = Math.round(diff * 1000);
      if (Math.abs(diff) > 0.015 && audioBuffer) {
        seek(Math.max(0, cur + diff));
        state.beatOffsetMs = 0;
      }
    }
    emitUpdate();
  }

  function setChannelVolume(vol) {
    state.channelVolume = Math.max(0, Math.min(1, vol));
    var ctx = audioEngine.getContext();
    if (channelFaderNode && ctx) {
      channelFaderNode.gain.setTargetAtTime(state.channelVolume, ctx.currentTime, 0.012);
    }
    emitUpdate();
  }

  function setCrossfaderGain(gainVal) {
    state.crossfaderGain = Math.max(0, Math.min(1, gainVal));
    var ctx = audioEngine.getContext();
    if (crossfaderGainNode && ctx) {
      crossfaderGainNode.gain.setTargetAtTime(state.crossfaderGain, ctx.currentTime, 0.012);
    }
  }

  function setManualGain(val) {
    state.manualGain = Math.max(0, Math.min(1.5, val));
    var ctx = audioEngine.getContext();
    if (deckGainNode && ctx) {
      deckGainNode.gain.setTargetAtTime(state.manualGain * state.autoGainFactor, ctx.currentTime, 0.015);
    }
    emitUpdate();
  }

  function setEq(band, dbValue) {
    var db = Math.max(-12, Math.min(12, dbValue));
    state.eq[band] = db;
    applyEq();
    emitUpdate();
  }

  function toggleEqKill(bandKey) {
    state.eq[bandKey] = !state.eq[bandKey];
    applyEq();
    emitUpdate();
  }

  function applyEq() {
    var ctx = audioEngine.getContext();
    if (!ctx || !eqLow || !eqMid || !eqHigh) return;
    var now = ctx.currentTime;
    eqLow.gain.setTargetAtTime(state.eq.killLow ? -42 : state.eq.low, now, 0.012);
    eqMid.gain.setTargetAtTime(state.eq.killMid ? -42 : state.eq.mid, now, 0.012);
    eqHigh.gain.setTargetAtTime(state.eq.killHigh ? -42 : state.eq.high, now, 0.012);
  }

  function setFilterKnob(norm) {
    var v = Math.max(0, Math.min(1, norm));
    state.filterValue = v;
    var ctx = audioEngine.getContext();
    if (!filterNode || !ctx) return;
    var now = ctx.currentTime;
    if (v < 0.47) {
      filterNode.type = 'lowpass';
      var lpHz = 120 * Math.pow(120, v / 0.47);
      filterNode.frequency.setTargetAtTime(Math.min(18000, lpHz), now, 0.015);
      filterNode.Q.setTargetAtTime(2.2, now, 0.015);
    } else if (v > 0.53) {
      filterNode.type = 'highpass';
      var hpHz = 60 * Math.pow(120, (v - 0.53) / 0.47);
      filterNode.frequency.setTargetAtTime(Math.min(9000, hpHz), now, 0.015);
      filterNode.Q.setTargetAtTime(2.2, now, 0.015);
    } else {
      filterNode.type = 'allpass';
      filterNode.Q.setTargetAtTime(0.7, now, 0.015);
    }
    emitUpdate();
  }

  function setPfl(active, postFader) {
    state.pflActive = !!active;
    if (typeof postFader === 'boolean') {
      state.pflPostFader = postFader;
    }
    var ctx = audioEngine.getContext();
    if (pflTapGain && ctx) {
      var tapLevel = state.pflActive ? (state.pflPostFader ? state.channelVolume : 1.0) : 0.0;
      pflTapGain.gain.setTargetAtTime(tapLevel, ctx.currentTime, 0.015);
    }
    emitUpdate();
  }

  function setAnalysisResult(res) {
    if (!res) return;
    if (res.bpm) state.bpm = res.bpm;
    if (res.musicalKey) state.musicalKey = res.musicalKey;
    if (res.energy) state.energy = res.energy;
    if (typeof res.autoGainFactor === 'number') {
      state.autoGainFactor = res.autoGainFactor;
      setManualGain(state.manualGain);
    }
    emitUpdate();
  }

  return {
    init: init,
    destroy: destroy,
    loadFile: loadFile,
    unloadTrack: unloadTrack,
    play: play,
    pause: pause,
    stop: stop,
    seek: seek,
    cueTap: cueTap,
    cueHold: cueHold,
    setEnabled: function (en) { state.enabled = !!en; emitUpdate(); },
    setPitchRange: setPitchRange,
    setPitchPercent: setPitchPercent,
    resetPitch: resetPitch,
    pitchBend: pitchBend,
    syncToMaster: syncToMaster,
    setChannelVolume: setChannelVolume,
    setCrossfaderGain: setCrossfaderGain,
    setManualGain: setManualGain,
    setEq: setEq,
    toggleEqKill: toggleEqKill,
    setFilterKnob: setFilterKnob,
    setPfl: setPfl,
    setLrcLines: function (lines) { state.lrcLines = lines || []; emitUpdate(); },
    setAnalysisResult: setAnalysisResult,
    setManualBpm: function (bpm) { state.bpm = Number(bpm) || state.bpm; emitUpdate(); },
    getAnalyser: function () { return deckAnalyser; },
    getOutputNode: function () { return crossfaderGainNode; },
    getBuffer: function () { return audioBuffer; },
    getCurrentTimeSeconds: getCurrentTimeSeconds,
    getState: function () { return Object.assign({}, state); }
  };
}
