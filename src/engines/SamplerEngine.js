// BAGO: SamplerEngine — 32 empty pads (4x8), max 8 voices, retrospective capture buffer, at Web Audio Synth Sound FX pads

export function createSamplerEngine(audioEngine, eventBus) {
  var pads = [];
  for (var i = 0; i < 32; i++) {
    pads.push({
      id: i,
      bank: Math.floor(i / 8),
      slot: i % 8,
      name: 'Empty',
      hasAudio: false,
      buffer: null,
      mode: 'one-shot', // 'one-shot' | 'loop' | 'hold'
      pitch: 1.0,
      volume: 0.9
    });
  }

  var activeVoices = [];
  var MAX_VOICES = 8;

  // Retrospective Capture ring buffer (3 seconds stereo in RAM)
  var captureProcessor = null;
  var captureLeft = null;
  var captureRight = null;
  var captureWriteIdx = 0;
  var captureSampleRate = 44100;
  var captureSeconds = 3;

  function init() {
    setupRetroCapture();
  }

  function setupRetroCapture() {
    var ctx = audioEngine.getContext();
    var tap = audioEngine.getRecordingTap();
    if (!ctx || !tap || captureProcessor) return;

    captureSampleRate = ctx.sampleRate || 44100;
    var totalSamples = Math.floor(captureSampleRate * captureSeconds);
    captureLeft = new Float32Array(totalSamples);
    captureRight = new Float32Array(totalSamples);
    captureWriteIdx = 0;

    if (typeof ctx.createScriptProcessor === 'function') {
      captureProcessor = ctx.createScriptProcessor(2048, 2, 2);
      var silentZero = ctx.createGain();
      silentZero.gain.value = 0.0;

      captureProcessor.onaudioprocess = function (ev) {
        if (!captureLeft || !captureRight) return;
        var inL = ev.inputBuffer.getChannelData(0);
        var inR = ev.inputBuffer.numberOfChannels > 1 ? ev.inputBuffer.getChannelData(1) : inL;
        var len = captureLeft.length;
        for (var k = 0; k < inL.length; k++) {
          captureLeft[captureWriteIdx] = inL[k];
          captureRight[captureWriteIdx] = inR[k];
          captureWriteIdx = (captureWriteIdx + 1) % len;
        }
      };

      tap.connect(captureProcessor);
      captureProcessor.connect(silentZero);
      silentZero.connect(ctx.destination);
    }
  }

  function destroy() {
    stopAllVoices();
    if (captureProcessor) {
      try { captureProcessor.disconnect(); } catch (e) {}
      captureProcessor = null;
    }
    captureLeft = null;
    captureRight = null;
    for (var i = 0; i < pads.length; i++) {
      pads[i].buffer = null;
      pads[i].hasAudio = false;
      pads[i].name = 'Empty';
    }
  }

  function stopAllVoices() {
    for (var i = 0; i < activeVoices.length; i++) {
      try {
        activeVoices[i].source.stop();
        activeVoices[i].source.disconnect();
      } catch (e) {}
    }
    activeVoices = [];
  }

  function loadPadFile(padIndex, file) {
    if (!file || padIndex < 0 || padIndex >= 32) return;
    audioEngine.resumeIfNeeded();
    setupRetroCapture();
    var reader = new FileReader();
    reader.onload = function () {
      var ctx = audioEngine.getContext();
      if (!ctx) return;
      ctx.decodeAudioData(
        reader.result.slice(0),
        function (decoded) {
          var p = pads[padIndex];
          p.buffer = decoded;
          p.hasAudio = true;
          p.name = String(file.name || 'Pad ' + (padIndex + 1)).replace(/\.[^.]+$/, '').slice(0, 18);
          emitPads();
        },
        function () {
          if (eventBus) eventBus.emit('sampler:error', { message: 'Hindi ma-decode ang pad audio: ' + file.name });
        }
      );
    };
    reader.readAsArrayBuffer(file);
  }

  function captureMasterToPad(padIndex) {
    if (padIndex < 0 || padIndex >= 32) return false;
    var ctx = audioEngine.getContext();
    if (!ctx || !captureLeft || !captureRight) {
      setupRetroCapture();
      return false;
    }
    var len = captureLeft.length;
    var buf = ctx.createBuffer(2, len, captureSampleRate);
    var outL = buf.getChannelData(0);
    var outR = buf.getChannelData(1);

    for (var i = 0; i < len; i++) {
      var srcIdx = (captureWriteIdx + i) % len;
      outL[i] = captureLeft[srcIdx];
      outR[i] = captureRight[srcIdx];
    }

    var p = pads[padIndex];
    p.buffer = buf;
    p.hasAudio = true;
    p.name = 'Retro ' + captureSeconds + 's';
    emitPads();
    return true;
  }

  function clearPad(padIndex) {
    if (padIndex < 0 || padIndex >= 32) return;
    stopVoicesForPad(padIndex);
    var p = pads[padIndex];
    p.buffer = null;
    p.hasAudio = false;
    p.name = 'Empty';
    emitPads();
  }

  function stopVoicesForPad(padIndex) {
    var next = [];
    for (var i = 0; i < activeVoices.length; i++) {
      var v = activeVoices[i];
      if (v.padIndex === padIndex) {
        try {
          v.source.stop();
          v.source.disconnect();
        } catch (e) {}
      } else {
        next.push(v);
      }
    }
    activeVoices = next;
  }

  function triggerPad(padIndex, isDown) {
    var p = pads[padIndex];
    if (!p || !p.hasAudio || !p.buffer) return;
    audioEngine.resumeIfNeeded();
    setupRetroCapture();
    var ctx = audioEngine.getContext();
    var target = audioEngine.getMasterInput();
    if (!ctx || !target) return;

    if (p.mode === 'hold' && !isDown) {
      stopVoicesForPad(padIndex);
      return;
    }

    if (p.mode === 'loop' && isDown) {
      // Toggle off if already looping
      for (var j = 0; j < activeVoices.length; j++) {
        if (activeVoices[j].padIndex === padIndex) {
          stopVoicesForPad(padIndex);
          return;
        }
      }
    }

    if (!isDown) return;

    while (activeVoices.length >= MAX_VOICES) {
      var oldest = activeVoices.shift();
      try {
        oldest.source.stop();
        oldest.source.disconnect();
      } catch (e) {}
    }

    var src = ctx.createBufferSource();
    src.buffer = p.buffer;
    src.loop = p.mode === 'loop' || p.mode === 'hold';
    src.playbackRate.value = Math.max(0.5, Math.min(2.0, p.pitch));

    var gain = ctx.createGain();
    gain.gain.value = Math.max(0, Math.min(1.5, p.volume));

    src.connect(gain);
    gain.connect(target);

    var voiceObj = { padIndex: padIndex, source: src, gain: gain };
    activeVoices.push(voiceObj);

    src.onended = function () {
      var filtered = [];
      for (var k = 0; k < activeVoices.length; k++) {
        if (activeVoices[k] !== voiceObj) filtered.push(activeVoices[k]);
      }
      activeVoices = filtered;
    };

    src.start(0);
  }

  function setPadConfig(padIndex, updates) {
    var p = pads[padIndex];
    if (!p || !updates) return;
    if (updates.mode === 'one-shot' || updates.mode === 'loop' || updates.mode === 'hold') {
      p.mode = updates.mode;
    }
    if (typeof updates.pitch === 'number') {
      p.pitch = Math.max(0.5, Math.min(2.0, updates.pitch));
    }
    if (typeof updates.volume === 'number') {
      p.volume = Math.max(0, Math.min(1.5, updates.volume));
    }
    emitPads();
  }

  // Synthesized Master Sound Effect Pads (zero audio files!)
  function triggerSynthFx(fxName) {
    audioEngine.resumeIfNeeded();
    setupRetroCapture();
    var ctx = audioEngine.getContext();
    var target = audioEngine.getMasterInput();
    if (!ctx || !target) return;

    var now = ctx.currentTime;

    if (fxName === 'airhorn') {
      var freqs = [440, 554.37, 659.25];
      for (var i = 0; i < freqs.length; i++) {
        var osc = ctx.createOscillator();
        var g = ctx.createGain();
        osc.type = 'sawtooth';
        osc.frequency.setValueAtTime(freqs[i] * 0.96, now);
        osc.frequency.linearRampToValueAtTime(freqs[i], now + 0.05);
        g.gain.setValueAtTime(0.16, now);
        g.gain.exponentialRampToValueAtTime(0.001, now + 0.65);
        osc.connect(g);
        g.connect(target);
        osc.start(now);
        osc.stop(now + 0.68);
      }
    } else if (fxName === 'siren') {
      var sOsc = ctx.createOscillator();
      var lfo = ctx.createOscillator();
      var lfoGain = ctx.createGain();
      var sGain = ctx.createGain();
      sOsc.type = 'triangle';
      sOsc.frequency.value = 720;
      lfo.type = 'sine';
      lfo.frequency.value = 5.5;
      lfoGain.gain.value = 220;
      sGain.gain.setValueAtTime(0.24, now);
      sGain.gain.exponentialRampToValueAtTime(0.001, now + 1.1);
      lfo.connect(lfoGain);
      lfoGain.connect(sOsc.frequency);
      sOsc.connect(sGain);
      sGain.connect(target);
      lfo.start(now);
      sOsc.start(now);
      lfo.stop(now + 1.12);
      sOsc.stop(now + 1.12);
    } else if (fxName === 'riser') {
      var rOsc = ctx.createOscillator();
      var rGain = ctx.createGain();
      rOsc.type = 'sawtooth';
      rOsc.frequency.setValueAtTime(160, now);
      rOsc.frequency.exponentialRampToValueAtTime(1800, now + 1.3);
      rGain.gain.setValueAtTime(0.03, now);
      rGain.gain.linearRampToValueAtTime(0.22, now + 1.2);
      rGain.gain.exponentialRampToValueAtTime(0.001, now + 1.35);
      rOsc.connect(rGain);
      rGain.connect(target);
      rOsc.start(now);
      rOsc.stop(now + 1.38);
    } else if (fxName === 'impact') {
      var iOsc = ctx.createOscillator();
      var iGain = ctx.createGain();
      iOsc.type = 'sine';
      iOsc.frequency.setValueAtTime(150, now);
      iOsc.frequency.exponentialRampToValueAtTime(34, now + 0.45);
      iGain.gain.setValueAtTime(0.45, now);
      iGain.gain.exponentialRampToValueAtTime(0.001, now + 0.55);
      iOsc.connect(iGain);
      iGain.connect(target);
      iOsc.start(now);
      iOsc.stop(now + 0.58);
    } else if (fxName === 'scratch') {
      // Pure Web Audio white-noise filtered chirp
      var nLen = Math.floor(ctx.sampleRate * 0.35);
      var nBuf = ctx.createBuffer(1, nLen, ctx.sampleRate);
      var ch = nBuf.getChannelData(0);
      for (var k = 0; k < nLen; k++) {
        ch[k] = Math.random() * 2 - 1;
      }
      var nSrc = ctx.createBufferSource();
      nSrc.buffer = nBuf;
      var bpf = ctx.createBiquadFilter();
      bpf.type = 'bandpass';
      bpf.Q.value = 4.5;
      bpf.frequency.setValueAtTime(900, now);
      bpf.frequency.linearRampToValueAtTime(2800, now + 0.14);
      bpf.frequency.linearRampToValueAtTime(650, now + 0.34);
      var nGain = ctx.createGain();
      nGain.gain.setValueAtTime(0.28, now);
      nGain.gain.exponentialRampToValueAtTime(0.001, now + 0.35);
      nSrc.connect(bpf);
      bpf.connect(nGain);
      nGain.connect(target);
      nSrc.start(now);
      nSrc.stop(now + 0.36);
    }
  }

  function emitPads() {
    if (eventBus) {
      var summary = [];
      for (var i = 0; i < pads.length; i++) {
        summary.push({
          id: pads[i].id,
          bank: pads[i].bank,
          slot: pads[i].slot,
          name: pads[i].name,
          hasAudio: pads[i].hasAudio,
          mode: pads[i].mode,
          pitch: pads[i].pitch,
          volume: pads[i].volume
        });
      }
      eventBus.emit('sampler:padsUpdated', { pads: summary });
    }
  }

  function getPadsSummary() {
    var out = [];
    for (var i = 0; i < pads.length; i++) {
      out.push({
        id: pads[i].id,
        bank: pads[i].bank,
        slot: pads[i].slot,
        name: pads[i].name,
        hasAudio: pads[i].hasAudio,
        mode: pads[i].mode,
        pitch: pads[i].pitch,
        volume: pads[i].volume
      });
    }
    return out;
  }

  return {
    init: init,
    destroy: destroy,
    loadPadFile: loadPadFile,
    captureMasterToPad: captureMasterToPad,
    clearPad: clearPad,
    triggerPad: triggerPad,
    setPadConfig: setPadConfig,
    triggerSynthFx: triggerSynthFx,
    getPadsSummary: getPadsSummary
  };
}
