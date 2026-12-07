// BAGO: StemEngine para sa realtime approximate stem reduction (Bass, Drums, Center Cut) at opsyonal na AI Stem Web Worker

export function createStemEngine(audioEngine, eventBus) {
  var deckChains = {};
  var aiCache = {}; // RAM cache only: deckKey -> { vocals, drums, bass, other }
  var activeWorker = null;

  function init() {}

  function destroy() {
    cancelAiProcessing();
    var ids = Object.keys(deckChains);
    for (var i = 0; i < ids.length; i++) {
      disposeDeckChain(ids[i]);
    }
    aiCache = {};
  }

  function createDeckChain(deckId) {
    var ctx = audioEngine.getContext();
    if (!ctx) return null;

    disposeDeckChain(deckId);

    var input = ctx.createGain();
    var output = ctx.createGain();

    // Bypass path
    var dryGain = ctx.createGain();
    dryGain.gain.value = 1.0;

    // Bass approximate: lowpass at 150 Hz, Q 0.7
    var bassFilter = ctx.createBiquadFilter();
    bassFilter.type = 'lowpass';
    bassFilter.frequency.value = 150;
    bassFilter.Q.value = 0.7;
    var bassWetGain = ctx.createGain();
    bassWetGain.gain.value = 0.0;

    // Drums approximate: HPF 2 kHz -> BPF 4 kHz + transient emphasis envelope (2ms attack / 40ms release)
    var drumsHp = ctx.createBiquadFilter();
    drumsHp.type = 'highpass';
    drumsHp.frequency.value = 2000;
    drumsHp.Q.value = 0.7;
    var drumsBp = ctx.createBiquadFilter();
    drumsBp.type = 'bandpass';
    drumsBp.frequency.value = 4000;
    drumsBp.Q.value = 0.85;
    var drumsTransientComp = ctx.createDynamicsCompressor();
    drumsTransientComp.threshold.value = -24;
    drumsTransientComp.knee.value = 6;
    drumsTransientComp.ratio.value = 3.5;
    drumsTransientComp.attack.value = 0.002; // 2 ms attack
    drumsTransientComp.release.value = 0.04; // 40 ms release
    var drumsWetGain = ctx.createGain();
    drumsWetGain.gain.value = 0.0;

    // Center Cut approximate: phase cancellation (L - R)
    var splitter = ctx.createChannelSplitter(2);
    var leftPass = ctx.createGain();
    leftPass.gain.value = 0.5;
    var rightInvert = ctx.createGain();
    rightInvert.gain.value = -0.5;
    var sumNode = ctx.createGain();
    sumNode.channelCount = 1;
    sumNode.channelCountMode = 'explicit';
    var monoDuplicator = ctx.createChannelMerger(2);
    var centerCutWetGain = ctx.createGain();
    centerCutWetGain.gain.value = 0.0;

    // Wire Bypass
    input.connect(dryGain);
    dryGain.connect(output);

    // Wire Bass path
    input.connect(bassFilter);
    bassFilter.connect(bassWetGain);
    bassWetGain.connect(output);

    // Wire Drums path
    input.connect(drumsHp);
    drumsHp.connect(drumsBp);
    drumsBp.connect(drumsTransientComp);
    drumsTransientComp.connect(drumsWetGain);
    drumsWetGain.connect(output);

    // Wire Center Cut (L - R)
    input.connect(splitter);
    splitter.connect(leftPass, 0);
    splitter.connect(rightInvert, 1);
    leftPass.connect(sumNode);
    rightInvert.connect(sumNode);
    sumNode.connect(monoDuplicator, 0, 0);
    sumNode.connect(monoDuplicator, 0, 1);
    monoDuplicator.connect(centerCutWetGain);
    centerCutWetGain.connect(output);

    var chain = {
      input: input,
      output: output,
      dryGain: dryGain,
      bassWetGain: bassWetGain,
      drumsWetGain: drumsWetGain,
      centerCutWetGain: centerCutWetGain,
      toggles: { bass: false, drums: false, centerCut: false },
      isMonoTrack: false,
      aiGains: {
        vocals: ctx.createGain(),
        drums: ctx.createGain(),
        bass: ctx.createGain(),
        other: ctx.createGain()
      }
    };

    deckChains[deckId] = chain;
    return chain;
  }

  function disposeDeckChain(deckId) {
    var chain = deckChains[deckId];
    if (!chain) return;
    try {
      chain.input.disconnect();
      chain.output.disconnect();
    } catch (e) {
      // Safe teardown
    }
    delete deckChains[deckId];
  }

  function inspectMonoCompatibility(deckId, audioBuffer) {
    var chain = deckChains[deckId];
    if (!chain || !audioBuffer) return false;
    if (audioBuffer.numberOfChannels < 2) {
      chain.isMonoTrack = true;
      return true;
    }
    var chL = audioBuffer.getChannelData(0);
    var chR = audioBuffer.getChannelData(1);
    var step = Math.max(1, Math.floor(chL.length / 4096));
    var diffEnergy = 0;
    var count = 0;
    for (var i = 0; i < chL.length; i += step) {
      var d = chL[i] - chR[i];
      diffEnergy += d * d;
      count++;
    }
    var rmsDiff = count > 0 ? Math.sqrt(diffEnergy / count) : 0;
    var mono = rmsDiff < 0.0025;
    chain.isMonoTrack = mono;
    if (eventBus) {
      eventBus.emit('stem:monoDetected', { deckId: deckId, isMono: mono });
    }
    return mono;
  }

  function setRealtimeStemToggle(deckId, stemKey, enabled) {
    var ctx = audioEngine.getContext();
    var chain = deckChains[deckId];
    if (!ctx || !chain) return;

    chain.toggles[stemKey] = !!enabled;
    var now = ctx.currentTime;
    var rampEnd = now + 0.01; // 10 ms anti-click gain ramp

    var bassOn = chain.toggles.bass;
    var drumsOn = chain.toggles.drums;
    var centerOn = chain.toggles.centerCut;
    var anyOn = bassOn || drumsOn || centerOn;

    chain.dryGain.gain.cancelScheduledValues(now);
    chain.dryGain.gain.setValueAtTime(chain.dryGain.gain.value, now);
    chain.dryGain.gain.linearRampToValueAtTime(anyOn ? 0.0 : 1.0, rampEnd);

    chain.bassWetGain.gain.cancelScheduledValues(now);
    chain.bassWetGain.gain.setValueAtTime(chain.bassWetGain.gain.value, now);
    chain.bassWetGain.gain.linearRampToValueAtTime(bassOn ? 1.0 : 0.0, rampEnd);

    chain.drumsWetGain.gain.cancelScheduledValues(now);
    chain.drumsWetGain.gain.setValueAtTime(chain.drumsWetGain.gain.value, now);
    chain.drumsWetGain.gain.linearRampToValueAtTime(drumsOn ? 1.0 : 0.0, rampEnd);

    chain.centerCutWetGain.gain.cancelScheduledValues(now);
    chain.centerCutWetGain.gain.setValueAtTime(chain.centerCutWetGain.gain.value, now);
    chain.centerCutWetGain.gain.linearRampToValueAtTime(centerOn ? 1.0 : 0.0, rampEnd);

    if (eventBus) {
      eventBus.emit('stem:togglesChanged', {
        deckId: deckId,
        toggles: {
          bass: bassOn,
          drums: drumsOn,
          centerCut: centerOn
        },
        isMonoTrack: chain.isMonoTrack
      });
    }
  }

  function runOptionalAiStemSeparation(deckId, audioBuffer, modelFile, onProgress, onDone, onError) {
    if (typeof WebAssembly !== 'object') {
      if (onError) onError('Walang WebAssembly support sa device na ito para sa AI stem separation.');
      return;
    }
    if (!modelFile) {
      if (onError) onError('Pumili muna ng user-supplied ONNX/TFJS open-source model file sa Settings.');
      return;
    }
    var memGb = typeof navigator !== 'undefined' && navigator.deviceMemory ? navigator.deviceMemory : 2;
    if (memGb <= 2) {
      if (eventBus) {
        eventBus.emit('stem:aiWarning', {
          message: 'Hindi suportado o maaaring bumagal sa device na ito (<=2GB RAM / Android 8). Desktop muna ang target.'
        });
      }
    }

    cancelAiProcessing();
    try {
      activeWorker = new Worker(new URL('../workers/stemAiWorker.js', import.meta.url));
    } catch (e) {
      if (onError) onError('Hindi mabuksan ang AI Stem Web Worker sa WebView na ito.');
      return;
    }

    var channel0 = audioBuffer.getChannelData(0).slice(0);
    var channel1 = audioBuffer.numberOfChannels > 1 ? audioBuffer.getChannelData(1).slice(0) : channel0.slice(0);

    activeWorker.onmessage = function (ev) {
      var data = ev.data;
      if (!data) return;
      if (data.type === 'progress') {
        if (onProgress) onProgress(data.progress || 0);
      } else if (data.type === 'error') {
        cancelAiProcessing();
        if (onError) onError(data.message || 'AI stem worker error.');
      } else if (data.type === 'result') {
        var ctx = audioEngine.getContext();
        if (ctx && data.stems) {
          var names = ['vocals', 'drums', 'bass', 'other'];
          var buffers = {};
          for (var i = 0; i < names.length; i++) {
            var n = names[i];
            var raw = data.stems[n];
            if (raw) {
              var b = ctx.createBuffer(2, raw.left.length, audioBuffer.sampleRate);
              b.copyToChannel(raw.left, 0);
              b.copyToChannel(raw.right, 1);
              buffers[n] = b;
            }
          }
          aiCache[deckId] = buffers;
        }
        cancelAiProcessing();
        if (onDone) onDone(aiCache[deckId]);
      }
    };

    activeWorker.onerror = function (err) {
      cancelAiProcessing();
      if (onError) onError('Hindi suportado sa device na ito: ' + (err && err.message ? err.message : 'Worker crash'));
    };

    var reader = new FileReader();
    reader.onload = function () {
      if (!activeWorker) return;
      activeWorker.postMessage({
        type: 'separate',
        sampleRate: audioBuffer.sampleRate,
        modelName: modelFile.name,
        modelBytes: reader.result,
        left: channel0,
        right: channel1
      });
    };
    reader.onerror = function () {
      cancelAiProcessing();
      if (onError) onError('Hindi mabasa ang napiling model file.');
    };
    reader.readAsArrayBuffer(modelFile);
  }

  function cancelAiProcessing() {
    if (activeWorker) {
      try {
        activeWorker.terminate();
      } catch (e) {
        // Ignore terminate error
      }
      activeWorker = null;
    }
  }

  function setAiStemGain(deckId, stemName, level) {
    var chain = deckChains[deckId];
    var ctx = audioEngine.getContext();
    if (!chain || !ctx || !chain.aiGains[stemName]) return;
    chain.aiGains[stemName].gain.setTargetAtTime(Math.max(0, Math.min(1, level)), ctx.currentTime, 0.01);
  }

  return {
    init: init,
    destroy: destroy,
    createDeckChain: createDeckChain,
    disposeDeckChain: disposeDeckChain,
    inspectMonoCompatibility: inspectMonoCompatibility,
    setRealtimeStemToggle: setRealtimeStemToggle,
    runOptionalAiStemSeparation: runOptionalAiStemSeparation,
    cancelAiProcessing: cancelAiProcessing,
    setAiStemGain: setAiStemGain,
    getAiCachedStems: function (deckId) { return aiCache[deckId] || null; }
  };
}
