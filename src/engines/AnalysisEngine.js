// BAGO: AnalysisEngine para sa BPM, Key, Energy, Loudness, Tap Tempo, at Web Worker queue

export function createAnalysisEngine(eventBus) {
  var worker = null;
  var nextJobId = 1;
  var pendingJobs = {};
  var tapTimestamps = {};
  var keyNotation = 'camelot'; // 'camelot' | 'standard'
  var bpmRange = { min: 68, max: 178 };

  function init() {
    ensureWorker();
  }

  function ensureWorker() {
    if (worker) return worker;
    try {
      worker = new Worker(new URL('../workers/analysisWorker.js', import.meta.url));
      worker.onmessage = function (ev) {
        var data = ev.data;
        if (!data) return;
        var job = pendingJobs[data.jobId];
        if (data.type === 'progress') {
          if (eventBus) {
            eventBus.emit('analysis:progress', {
              jobId: data.jobId,
              deckId: job ? job.deckId : '',
              progress: data.progress
            });
          }
        } else if (data.type === 'result') {
          delete pendingJobs[data.jobId];
          if (job && job.onDone) job.onDone(data.result);
          if (eventBus) {
            eventBus.emit('analysis:complete', {
              deckId: data.deckId,
              trackId: data.trackId,
              result: data.result
            });
          }
        } else if (data.type === 'error') {
          delete pendingJobs[data.jobId];
          if (eventBus) {
            eventBus.emit('analysis:error', { message: data.message });
          }
        }
      };
    } catch (e) {
      worker = null;
    }
    return worker;
  }

  function destroy() {
    if (worker) {
      try { worker.terminate(); } catch (e) {}
      worker = null;
    }
    pendingJobs = {};
    tapTimestamps = {};
  }

  function analyzeBuffer(deckId, trackId, audioBuffer, onDone) {
    if (!audioBuffer) return;
    var w = ensureWorker();
    if (!w) {
      // Fallback light result if worker failed on ultra-restricted environment
      var fallback = {
        bpm: 120,
        bpmConfidence: 0.3,
        musicalKey: '8A',
        standardKey: 'A Min',
        camelotKey: '8A',
        energy: 5,
        lufs: -14,
        autoGainFactor: 1.0,
        overviewPeaks: { low: new Float32Array(260), mid: new Float32Array(260), high: new Float32Array(260) },
        detailedPeaks: { low: new Float32Array(1400), mid: new Float32Array(1400), high: new Float32Array(1400) }
      };
      if (onDone) onDone(fallback);
      return;
    }

    var jobId = nextJobId++;
    pendingJobs[jobId] = { deckId: deckId, trackId: trackId, onDone: onDone };

    var ch0 = audioBuffer.getChannelData(0).slice(0);
    var ch1 = audioBuffer.numberOfChannels > 1 ? audioBuffer.getChannelData(1).slice(0) : null;

    w.postMessage({
      type: 'analyze',
      jobId: jobId,
      deckId: deckId,
      trackId: trackId,
      sampleRate: audioBuffer.sampleRate,
      minBpm: bpmRange.min,
      maxBpm: bpmRange.max,
      left: ch0,
      right: ch1
    });
  }

  function tapTempo(deckId) {
    var now = Date.now();
    var list = tapTimestamps[deckId] || [];
    if (list.length > 0 && now - list[list.length - 1] > 2500) {
      list = [];
    }
    list.push(now);
    if (list.length > 8) list.shift();
    tapTimestamps[deckId] = list;
    if (list.length < 2) return 0;

    var totalDiff = 0;
    for (var i = 1; i < list.length; i++) {
      totalDiff += list[i] - list[i - 1];
    }
    var avgMs = totalDiff / (list.length - 1);
    var bpm = Math.round((60000 / Math.max(200, avgMs)) * 10) / 10;
    if (eventBus) {
      eventBus.emit('analysis:tapBpm', { deckId: deckId, bpm: bpm });
    }
    return bpm;
  }

  function adjustBpmMultiplier(currentBpm, multiplier) {
    if (!currentBpm) return 0;
    return Math.round(currentBpm * multiplier * 10) / 10;
  }

  function setKeyNotation(notation) {
    keyNotation = notation === 'standard' ? 'standard' : 'camelot';
    if (eventBus) eventBus.emit('analysis:notationChanged', { keyNotation: keyNotation });
  }

  function getKeyNotation() {
    return keyNotation;
  }

  function setBpmRange(minBpm, maxBpm) {
    bpmRange.min = Math.max(50, Number(minBpm) || 68);
    bpmRange.max = Math.min(220, Number(maxBpm) || 178);
  }

  return {
    init: init,
    destroy: destroy,
    analyzeBuffer: analyzeBuffer,
    tapTempo: tapTempo,
    adjustBpmMultiplier: adjustBpmMultiplier,
    setKeyNotation: setKeyNotation,
    getKeyNotation: getKeyNotation,
    setBpmRange: setBpmRange
  };
}
