// BAGO: RecordingEngine — Master at Per-Deck PCM capture gamit ang ScriptProcessorNode at 16-bit WAV encoder

function writeStringToView(view, offset, str) {
  for (var i = 0; i < str.length; i++) {
    view.setUint8(offset + i, str.charCodeAt(i));
  }
}

function encodeStereoWav(leftChunks, rightChunks, totalSamples, sampleRate) {
  var buffer = new ArrayBuffer(44 + totalSamples * 4);
  var view = new DataView(buffer);

  writeStringToView(view, 0, 'RIFF');
  view.setUint32(4, 36 + totalSamples * 4, true);
  writeStringToView(view, 8, 'WAVE');
  writeStringToView(view, 12, 'fmt ');
  view.setUint32(16, 16, true); // PCM
  view.setUint16(20, 1, true); // linear PCM
  view.setUint16(22, 2, true); // stereo
  view.setUint32(24, sampleRate, true);
  view.setUint32(28, sampleRate * 4, true);
  view.setUint16(32, 4, true);
  view.setUint16(34, 16, true);
  writeStringToView(view, 36, 'data');
  view.setUint32(40, totalSamples * 4, true);

  var writeOffset = 44;
  for (var c = 0; c < leftChunks.length; c++) {
    var lArr = leftChunks[c];
    var rArr = rightChunks[c];
    for (var i = 0; i < lArr.length; i++) {
      var sl = Math.max(-1, Math.min(1, lArr[i]));
      var sr = Math.max(-1, Math.min(1, rArr[i]));
      view.setInt16(writeOffset, sl < 0 ? sl * 0x8000 : sl * 0x7fff, true);
      view.setInt16(writeOffset + 2, sr < 0 ? sr * 0x8000 : sr * 0x7fff, true);
      writeOffset += 4;
    }
  }

  return new Blob([buffer], { type: 'audio/wav' });
}

export function createRecordingEngine(audioEngine, deckEngines, eventBus) {
  var isRecording = false;
  var sourceTarget = 'master'; // 'master' | 'A' | 'B' | 'C' | 'D'
  var processorNode = null;
  var silentSink = null;
  var connectedTap = null;
  var leftChunks = [];
  var rightChunks = [];
  var totalSamples = 0;
  var startTimeMs = 0;
  var timerId = null;
  var lastRecordingUrl = '';
  var lastRecordingName = '';

  function init() {}

  function destroy() {
    stopRecording(false);
    if (lastRecordingUrl) {
      try { URL.revokeObjectURL(lastRecordingUrl); } catch (e) {}
      lastRecordingUrl = '';
    }
  }

  function startRecording(targetId) {
    if (isRecording) return;
    audioEngine.resumeIfNeeded();
    var ctx = audioEngine.getContext();
    if (!ctx || typeof ctx.createScriptProcessor !== 'function') {
      if (eventBus) {
        eventBus.emit('recording:error', { message: 'Hindi suportado ang ScriptProcessor recording sa WebView na ito.' });
      }
      return;
    }

    sourceTarget = targetId || 'master';
    var tapNode = sourceTarget === 'master'
      ? audioEngine.getRecordingTap()
      : (deckEngines[sourceTarget] ? deckEngines[sourceTarget].getOutputNode() : null);

    if (!tapNode) {
      if (eventBus) eventBus.emit('recording:error', { message: 'Walang active audio source para sa ' + sourceTarget + '.' });
      return;
    }

    leftChunks = [];
    rightChunks = [];
    totalSamples = 0;
    startTimeMs = Date.now();
    isRecording = true;

    processorNode = ctx.createScriptProcessor(4096, 2, 2);
    silentSink = ctx.createGain();
    silentSink.gain.value = 0.0;
    connectedTap = tapNode;

    processorNode.onaudioprocess = function (ev) {
      if (!isRecording) return;
      var inL = ev.inputBuffer.getChannelData(0);
      var inR = ev.inputBuffer.numberOfChannels > 1 ? ev.inputBuffer.getChannelData(1) : inL;
      leftChunks.push(new Float32Array(inL));
      rightChunks.push(new Float32Array(inR));
      totalSamples += inL.length;
    };

    connectedTap.connect(processorNode);
    processorNode.connect(silentSink);
    silentSink.connect(ctx.destination);

    timerId = setInterval(emitStatus, 500);
    emitStatus();
  }

  function stopRecording(triggerDownload) {
    if (!isRecording && !processorNode) return null;
    isRecording = false;
    if (timerId) {
      clearInterval(timerId);
      timerId = null;
    }
    if (processorNode) {
      try {
        if (connectedTap) connectedTap.disconnect(processorNode);
        processorNode.disconnect();
      } catch (e) {}
      processorNode = null;
      connectedTap = null;
    }
    if (silentSink) {
      try { silentSink.disconnect(); } catch (e) {}
      silentSink = null;
    }

    var blob = null;
    if (totalSamples > 0 && audioEngine.getContext()) {
      var sr = audioEngine.getContext().sampleRate || 44100;
      blob = encodeStereoWav(leftChunks, rightChunks, totalSamples, sr);
      if (lastRecordingUrl) {
        try { URL.revokeObjectURL(lastRecordingUrl); } catch (e) {}
      }
      lastRecordingUrl = URL.createObjectURL(blob);
      lastRecordingName = 'marquez-dj-' + sourceTarget.toLowerCase() + '-' + Date.now() + '.wav';
      if (triggerDownload !== false && typeof document !== 'undefined') {
        var a = document.createElement('a');
        a.href = lastRecordingUrl;
        a.download = lastRecordingName;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
      }
    }

    leftChunks = [];
    rightChunks = [];
    emitStatus();
    return { blob: blob, url: lastRecordingUrl, name: lastRecordingName };
  }

  function emitStatus() {
    if (!eventBus) return;
    eventBus.emit('recording:state', {
      isRecording: isRecording,
      target: sourceTarget,
      elapsedSeconds: isRecording ? Math.floor((Date.now() - startTimeMs) / 1000) : 0,
      lastRecordingUrl: lastRecordingUrl,
      lastRecordingName: lastRecordingName
    });
  }

  return {
    init: init,
    destroy: destroy,
    startRecording: startRecording,
    stopRecording: stopRecording,
    getState: function () {
      return {
        isRecording: isRecording,
        target: sourceTarget,
        elapsedSeconds: isRecording ? Math.floor((Date.now() - startTimeMs) / 1000) : 0,
        lastRecordingUrl: lastRecordingUrl,
        lastRecordingName: lastRecordingName
      };
    }
  };
}
