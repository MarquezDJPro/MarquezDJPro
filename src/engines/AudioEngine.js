// BAGO: AudioEngine na humahawak ng iisang AudioContext, master bus, PFL split cue, at output routing

export function createAudioEngine(eventBus) {
  var ctx = null;
  var masterBusInput = null;
  var masterFxInput = null;
  var masterFxOutput = null;
  var masterGain = null;
  var masterMonoMerger = null;
  var masterAnalyser = null;
  var masterOutputGain = null;
  var boothGain = null;
  var cueBusInput = null;
  var headphoneGain = null;
  var cueMixNode = null;
  var masterToCueNode = null;
  var splitMerger = null;
  var normalOutputMerger = null;
  var headphoneOutputGain = null;
  var recordingTap = null;
  var isMonoMaster = false;
  var splitCueEnabled = false;
  var headphoneMix = 0.5;
  var currentSinkId = '';

  function init(options) {
    if (ctx) return ctx;
    var AudioCtx = typeof window !== 'undefined' && (window.AudioContext || window.webkitAudioContext);
    if (!AudioCtx) {
      if (eventBus) {
        eventBus.emit('audio:unsupported', { message: 'Hindi suportado ng browser ang Web Audio API.' });
      }
      return null;
    }

    var opts = {};
    if (options && options.latencyHint) {
      opts.latencyHint = options.latencyHint;
    } else {
      opts.latencyHint = 'interactive';
    }

    try {
      ctx = new AudioCtx(opts);
    } catch (e) {
      ctx = new AudioCtx();
    }

    masterBusInput = ctx.createGain();
    masterFxInput = ctx.createGain();
    masterFxOutput = ctx.createGain();
    masterGain = ctx.createGain();
    masterGain.gain.value = 0.85;

    masterAnalyser = ctx.createAnalyser();
    masterAnalyser.fftSize = 256;
    masterAnalyser.smoothingTimeConstant = 0.72;

    masterOutputGain = ctx.createGain();
    masterOutputGain.gain.value = 1.0;

    boothGain = ctx.createGain();
    boothGain.gain.value = 0.85;

    cueBusInput = ctx.createGain();
    headphoneGain = ctx.createGain();
    headphoneGain.gain.value = 0.8;

    cueMixNode = ctx.createGain();
    cueMixNode.gain.value = 0.5;
    masterToCueNode = ctx.createGain();
    masterToCueNode.gain.value = 0.5;

    splitMerger = ctx.createChannelMerger(2);
    normalOutputMerger = ctx.createGain();
    headphoneOutputGain = ctx.createGain();
    headphoneOutputGain.gain.value = 0.0; // Kept muted until user plugs headphones or enables PFL/Cue monitor

    recordingTap = ctx.createGain();
    recordingTap.gain.value = 1.0;

    // Master chain: MasterBusInput -> MasterGain -> MasterFxInput -> MasterFxOutput -> MasterAnalyser -> MasterOutputGain -> destination
    masterBusInput.connect(masterGain);
    masterGain.connect(masterFxInput);
    masterFxInput.connect(masterFxOutput);
    masterFxOutput.connect(masterAnalyser);
    masterAnalyser.connect(masterOutputGain);
    masterAnalyser.connect(boothGain);
    masterAnalyser.connect(recordingTap);

    masterOutputGain.connect(ctx.destination);

    // PFL / Split Cue routing
    cueBusInput.connect(cueMixNode);
    masterAnalyser.connect(masterToCueNode);
    cueMixNode.connect(normalOutputMerger);
    masterToCueNode.connect(normalOutputMerger);
    normalOutputMerger.connect(headphoneGain);
    headphoneGain.connect(headphoneOutputGain);
    headphoneOutputGain.connect(ctx.destination);

    ctx.onstatechange = function () {
      if (eventBus) {
        eventBus.emit('audio:state', { state: ctx ? ctx.state : 'closed' });
      }
    };

    if (eventBus) {
      eventBus.emit('audio:ready', { sampleRate: ctx.sampleRate, state: ctx.state });
    }
    return ctx;
  }

  function destroy() {
    if (ctx) {
      try {
        ctx.close();
      } catch (e) {
        // Ignore close errors during teardown
      }
      ctx = null;
    }
    masterBusInput = null;
    masterFxInput = null;
    masterFxOutput = null;
    masterGain = null;
    masterAnalyser = null;
    masterOutputGain = null;
    boothGain = null;
    cueBusInput = null;
    headphoneGain = null;
    recordingTap = null;
  }

  function resumeIfNeeded() {
    if (!ctx) init();
    if (ctx && ctx.state === 'suspended') {
      return ctx.resume().then(function () {
        if (eventBus) eventBus.emit('audio:state', { state: ctx.state });
      }).catch(function () {
        // Suspended until user gesture
      });
    }
    return Promise.resolve();
  }

  function getContext() {
    return ctx;
  }

  function getState() {
    return ctx ? ctx.state : 'uninitialized';
  }

  function getMasterInput() {
    return masterBusInput;
  }

  function getMasterFxInput() {
    return masterFxInput;
  }

  function getMasterFxOutput() {
    return masterFxOutput;
  }

  function getMasterAnalyser() {
    return masterAnalyser;
  }

  function getRecordingTap() {
    return recordingTap;
  }

  function getCueBusInput() {
    return cueBusInput;
  }

  function setMasterVolume(val) {
    if (!masterGain || !ctx) return;
    var v = Math.max(0, Math.min(1, val));
    masterGain.gain.setTargetAtTime(v, ctx.currentTime, 0.015);
  }

  function setBoothVolume(val) {
    if (!boothGain || !ctx) return;
    boothGain.gain.setTargetAtTime(Math.max(0, Math.min(1, val)), ctx.currentTime, 0.015);
  }

  function setHeadphoneVolume(val, hasActivePfl) {
    if (!headphoneGain || !headphoneOutputGain || !ctx) return;
    var v = Math.max(0, Math.min(1, val));
    headphoneGain.gain.setTargetAtTime(v, ctx.currentTime, 0.015);
    headphoneOutputGain.gain.setTargetAtTime(hasActivePfl ? 0.55 : 0.0, ctx.currentTime, 0.02);
  }

  function setHeadphoneMix(cueToMasterRatio) {
    headphoneMix = Math.max(0, Math.min(1, cueToMasterRatio));
    if (!cueMixNode || !masterToCueNode || !ctx) return;
    cueMixNode.gain.setTargetAtTime(1.0 - headphoneMix, ctx.currentTime, 0.015);
    masterToCueNode.gain.setTargetAtTime(headphoneMix, ctx.currentTime, 0.015);
  }

  function setSplitCue(enabled) {
    splitCueEnabled = !!enabled;
    if (!ctx || !cueBusInput || !masterAnalyser || !headphoneGain || !splitMerger || !normalOutputMerger) return;
    try {
      cueMixNode.disconnect();
      masterToCueNode.disconnect();
      normalOutputMerger.disconnect();
      splitMerger.disconnect();
    } catch (e) {
      // Safe disconnect
    }
    if (splitCueEnabled) {
      // Cue on Left (0), Master on Right (1)
      var cueMono = ctx.createGain();
      var masterMono = ctx.createGain();
      cueMono.channelCount = 1;
      cueMono.channelCountMode = 'explicit';
      masterMono.channelCount = 1;
      masterMono.channelCountMode = 'explicit';
      cueBusInput.connect(cueMono);
      masterAnalyser.connect(masterMono);
      cueMono.connect(splitMerger, 0, 0);
      masterMono.connect(splitMerger, 0, 1);
      splitMerger.connect(headphoneGain);
    } else {
      cueBusInput.connect(cueMixNode);
      masterAnalyser.connect(masterToCueNode);
      cueMixNode.connect(normalOutputMerger);
      masterToCueNode.connect(normalOutputMerger);
      normalOutputMerger.connect(headphoneGain);
    }
  }

  function setMasterMono(enabled) {
    isMonoMaster = !!enabled;
    if (!masterOutputGain) return;
    if (isMonoMaster) {
      masterOutputGain.channelCount = 1;
      masterOutputGain.channelCountMode = 'explicit';
    } else {
      masterOutputGain.channelCount = 2;
      masterOutputGain.channelCountMode = 'max';
    }
    if (eventBus) {
      eventBus.emit('audio:monoChanged', { isMono: isMonoMaster });
    }
  }

  function setOutputDevice(deviceId) {
    if (!ctx) return Promise.resolve({ ok: false, message: 'AudioContext hindi pa handa.' });
    if (typeof ctx.setSinkId !== 'function') {
      return Promise.resolve({
        ok: false,
        message: 'Hindi suportado ang setSinkId output switching sa WebView/browser na ito.'
      });
    }
    return ctx.setSinkId(deviceId).then(function () {
      currentSinkId = deviceId;
      return { ok: true, sinkId: currentSinkId };
    }).catch(function (err) {
      return { ok: false, message: 'Hindi napalitan ang output device: ' + String(err) };
    });
  }

  return {
    init: init,
    destroy: destroy,
    resumeIfNeeded: resumeIfNeeded,
    getContext: getContext,
    getState: getState,
    getMasterInput: getMasterInput,
    getMasterFxInput: getMasterFxInput,
    getMasterFxOutput: getMasterFxOutput,
    getMasterAnalyser: getMasterAnalyser,
    getRecordingTap: getRecordingTap,
    getCueBusInput: getCueBusInput,
    setMasterVolume: setMasterVolume,
    setBoothVolume: setBoothVolume,
    setHeadphoneVolume: setHeadphoneVolume,
    setHeadphoneMix: setHeadphoneMix,
    setSplitCue: setSplitCue,
    setMasterMono: setMasterMono,
    setOutputDevice: setOutputDevice
  };
}
