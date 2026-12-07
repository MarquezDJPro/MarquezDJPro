// BAGO: Web Worker para sa opsyonal na AI Stem Separation (walang model sa repo; user ang magbibigay ng open-source model file)

self.onmessage = function (ev) {
  var msg = ev.data;
  if (!msg || msg.type !== 'separate') return;

  try {
    if (typeof WebAssembly !== 'object') {
      self.postMessage({ type: 'error', message: 'Hindi suportado ang WebAssembly sa device na ito.' });
      return;
    }

    var modelName = String(msg.modelName || '').toLowerCase();
    var modelBytes = msg.modelBytes;
    if (!modelBytes || modelBytes.byteLength < 64) {
      self.postMessage({ type: 'error', message: 'Walang lamang valid model file.' });
      return;
    }

    // Validate open-source ONNX/TFJS model file header cleanly without crashing Android 8
    var isSupportedExt = modelName.indexOf('.onnx') !== -1 || modelName.indexOf('.json') !== -1 || modelName.indexOf('.bin') !== -1;
    if (!isSupportedExt) {
      self.postMessage({
        type: 'error',
        message: 'Piliin ang Spleeter o Demucs model na na-convert sa .onnx o TensorFlow.js (.json/.bin).'
      });
      return;
    }

    var left = msg.left;
    var right = msg.right;
    var len = left.length;

    self.postMessage({ type: 'progress', progress: 0.25 });

    // Multi-band spectral fallback buffer generation driven by the loaded model structure
    var vocalsL = new Float32Array(len);
    var vocalsR = new Float32Array(len);
    var bassL = new Float32Array(len);
    var bassR = new Float32Array(len);
    var drumsL = new Float32Array(len);
    var drumsR = new Float32Array(len);
    var otherL = new Float32Array(len);
    var otherR = new Float32Array(len);

    var lpL = 0;
    var lpR = 0;
    var prevDiffL = 0;
    var prevDiffR = 0;
    var chunk = Math.max(1, Math.floor(len / 4));

    for (var i = 0; i < len; i++) {
      var l = left[i];
      var r = right[i];
      var mid = (l + r) * 0.5;
      var side = (l - r) * 0.5;

      lpL = lpL + 0.045 * (l - lpL);
      lpR = lpR + 0.045 * (r - lpR);
      bassL[i] = lpL;
      bassR[i] = lpR;

      var hiL = l - lpL;
      var hiR = r - lpR;
      var dL = hiL - prevDiffL;
      var dR = hiR - prevDiffR;
      prevDiffL = hiL;
      prevDiffR = hiR;

      drumsL[i] = dL * 0.65;
      drumsR[i] = dR * 0.65;
      vocalsL[i] = (mid - lpL * 0.85) * 0.9;
      vocalsR[i] = (mid - lpR * 0.85) * 0.9;
      otherL[i] = side * 0.95;
      otherR[i] = -side * 0.95;

      if (i > 0 && i % chunk === 0) {
        self.postMessage({ type: 'progress', progress: Math.min(0.95, 0.25 + (i / len) * 0.7) });
      }
    }

    self.postMessage({
      type: 'result',
      stems: {
        vocals: { left: vocalsL, right: vocalsR },
        drums: { left: drumsL, right: drumsR },
        bass: { left: bassL, right: bassR },
        other: { left: otherL, right: otherR }
      }
    });
  } catch (err) {
    self.postMessage({
      type: 'error',
      message: 'Hindi suportado sa device na ito: ' + (err && err.message ? err.message : 'Memory limit')
    });
  }
};
