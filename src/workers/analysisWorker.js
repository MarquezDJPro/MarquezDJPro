// BAGO: Web Worker para sa BPM, Key, Energy, Loudness, at 3-band RGB waveform analysis nang hindi nagblo-block sa UI thread

var KEY_TO_CAMELOT = [
  '8B', '3B', '10B', '5B', '12B', '7B', '2B', '9B', '4B', '11B', '6B', '1B',
  '5A', '12A', '7A', '2A', '9A', '4A', '11A', '6A', '1A', '8A', '3A', '10A'
];

var KEY_NAMES = [
  'C Maj', 'C# Maj', 'D Maj', 'Eb Maj', 'E Maj', 'F Maj', 'F# Maj', 'G Maj', 'Ab Maj', 'A Maj', 'Bb Maj', 'B Maj',
  'C Min', 'C# Min', 'D Min', 'Eb Min', 'E Min', 'F Min', 'F# Min', 'G Min', 'Ab Min', 'A Min', 'Bb Min', 'B Min'
];

var MAJOR_PROFILE = [6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88];
var MINOR_PROFILE = [6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17];

function computeWaveformPeaks(left, right, sampleRate, bucketCount) {
  var len = left.length;
  var low = new Float32Array(bucketCount);
  var mid = new Float32Array(bucketCount);
  var high = new Float32Array(bucketCount);
  var blockSize = Math.max(1, Math.floor(len / bucketCount));

  // Simple 1-pole crossover filters for low (<220Hz), mid (220-2.8kHz), high (>2.8kHz)
  var lpAlpha = Math.min(0.45, (2 * Math.PI * 220) / Math.max(8000, sampleRate));
  var hpAlpha = Math.min(0.65, (2 * Math.PI * 2800) / Math.max(8000, sampleRate));

  var lp = 0;
  var prevIn = 0;
  var hp = 0;

  for (var b = 0; b < bucketCount; b++) {
    var start = b * blockSize;
    var end = Math.min(len, start + blockSize);
    var step = Math.max(1, Math.floor((end - start) / 48));
    var lMax = 0;
    var mMax = 0;
    var hMax = 0;

    for (var i = start; i < end; i += step) {
      var s = right ? (left[i] + right[i]) * 0.5 : left[i];
      lp = lp + lpAlpha * (s - lp);
      hp = hp * (1 - hpAlpha) + (s - prevIn) * (1 - hpAlpha);
      prevIn = s;
      var m = s - lp - hp * 0.65;

      var al = Math.abs(lp);
      var am = Math.abs(m);
      var ah = Math.abs(hp);
      if (al > lMax) lMax = al;
      if (am > mMax) mMax = am;
      if (ah > hMax) hMax = ah;
    }

    low[b] = Math.min(1, lMax * 1.45);
    mid[b] = Math.min(1, mMax * 1.45);
    high[b] = Math.min(1, hMax * 1.55);
  }

  return { low: low, mid: mid, high: high };
}

function estimateBpm(left, sampleRate, minBpm, maxBpm) {
  var minB = minBpm || 68;
  var maxB = maxBpm || 178;
  var hop = Math.max(256, Math.floor(sampleRate / 100)); // ~10ms energy frames
  var frameCount = Math.floor(left.length / hop);
  if (frameCount < 200) {
    return { bpm: 120, confidence: 0.2 };
  }

  var maxFrames = Math.min(frameCount, 6000); // Analyze up to ~60s for low-end speed
  var startFrame = Math.floor((frameCount - maxFrames) / 2);
  var onset = new Float32Array(maxFrames);

  var prevEnergy = 0;
  for (var f = 0; f < maxFrames; f++) {
    var idx = (startFrame + f) * hop;
    var e = 0;
    var subStep = Math.max(1, Math.floor(hop / 16));
    for (var k = 0; k < hop && idx + k < left.length; k += subStep) {
      var v = left[idx + k];
      e += v * v;
    }
    var diff = e - prevEnergy;
    onset[f] = diff > 0 ? diff : 0;
    prevEnergy = e;
  }

  var fps = sampleRate / hop;
  var minLag = Math.max(10, Math.floor((60 * fps) / maxB));
  var maxLag = Math.min(Math.floor(maxFrames / 2), Math.ceil((60 * fps) / minB));

  var bestLag = minLag;
  var bestScore = -1;
  var secondScore = -1;

  for (var lag = minLag; lag <= maxLag; lag++) {
    var sum = 0;
    var limit = maxFrames - lag;
    for (var i = 0; i < limit; i++) {
      sum += onset[i] * onset[i + lag];
    }
    var score = sum / Math.max(1, limit);
    if (score > bestScore) {
      secondScore = bestScore;
      bestScore = score;
      bestLag = lag;
    } else if (score > secondScore) {
      secondScore = score;
    }
  }

  var bpm = bestLag > 0 ? (60 * fps) / bestLag : 120;
  while (bpm < minB) bpm *= 2;
  while (bpm > maxB) bpm /= 2;
  bpm = Math.round(bpm * 10) / 10;

  var conf = bestScore > 0 ? Math.min(1, Math.max(0.15, (bestScore - Math.max(0, secondScore)) / bestScore + 0.45)) : 0.25;
  return { bpm: bpm, confidence: Math.round(conf * 100) / 100 };
}

function estimateKey(left, sampleRate) {
  // Lightweight Goertzel chroma probe across octave 3-4 pitches (C3..B4)
  var freqs = [
    130.81, 138.59, 146.83, 155.56, 164.81, 174.61, 185.00, 196.00, 207.65, 220.00, 233.08, 246.94
  ];
  var chroma = new Float32Array(12);
  var sliceLen = Math.min(left.length, sampleRate * 12);
  var start = Math.floor((left.length - sliceLen) / 2);
  var ds = Math.max(1, Math.floor(sampleRate / 4000));
  var effRate = sampleRate / ds;
  var win = 512;

  for (var offset = start; offset + win * ds < start + sliceLen; offset += win * ds * 2) {
    for (var pc = 0; pc < 12; pc++) {
      var freq = freqs[pc] * 2; // center around octave 4 for cleaner clarity
      var omega = (2 * Math.PI * freq) / effRate;
      var coeff = 2 * Math.cos(omega);
      var q0 = 0;
      var q1 = 0;
      var q2 = 0;
      for (var n = 0; n < win; n++) {
        q0 = coeff * q1 - q2 + left[offset + n * ds];
        q2 = q1;
        q1 = q0;
      }
      var power = q1 * q1 + q2 * q2 - q1 * q2 * coeff;
      chroma[pc] += Math.max(0, power);
    }
  }

  var bestIdx = 0;
  var bestCorr = -1e9;
  for (var mode = 0; mode < 2; mode++) {
    var prof = mode === 0 ? MAJOR_PROFILE : MINOR_PROFILE;
    for (var shift = 0; shift < 12; shift++) {
      var corr = 0;
      for (var j = 0; j < 12; j++) {
        corr += chroma[(j + shift) % 12] * prof[j];
      }
      if (corr > bestCorr) {
        bestCorr = corr;
        bestIdx = mode * 12 + shift;
      }
    }
  }

  return {
    standard: KEY_NAMES[bestIdx],
    camelot: KEY_TO_CAMELOT[bestIdx]
  };
}

function estimateLoudnessAndEnergy(left, right) {
  var step = Math.max(1, Math.floor(left.length / 24000));
  var sumSq = 0;
  var peak = 0;
  var count = 0;
  for (var i = 0; i < left.length; i += step) {
    var s = right ? (left[i] + right[i]) * 0.5 : left[i];
    var a = Math.abs(s);
    if (a > peak) peak = a;
    sumSq += s * s;
    count++;
  }
  var rms = count > 0 ? Math.sqrt(sumSq / count) : 0.1;
  var lufsApprox = Math.round((20 * Math.log(Math.max(0.0001, rms)) / Math.LN10 - 0.691) * 10) / 10;
  var targetRms = 0.22;
  var autoGain = rms > 0.005 ? Math.max(0.45, Math.min(1.5, targetRms / rms)) : 1.0;

  // Energy 1..10 combining RMS and crest factor density
  var energyScore = Math.max(1, Math.min(10, Math.round(rms * 30 + (peak > 0.7 ? 1 : 0))));
  return {
    lufs: lufsApprox,
    autoGainFactor: Math.round(autoGain * 100) / 100,
    energy: energyScore
  };
}

self.onmessage = function (ev) {
  var msg = ev.data;
  if (!msg || msg.type !== 'analyze') return;

  try {
    var jobId = msg.jobId;
    var left = msg.left;
    var right = msg.right;
    var sampleRate = msg.sampleRate || 44100;

    self.postMessage({ type: 'progress', jobId: jobId, progress: 0.15 });
    var overviewPeaks = computeWaveformPeaks(left, right, sampleRate, 260);
    self.postMessage({ type: 'progress', jobId: jobId, progress: 0.45 });

    var detailedPeaks = computeWaveformPeaks(left, right, sampleRate, 1400);
    self.postMessage({ type: 'progress', jobId: jobId, progress: 0.68 });

    var bpmRes = estimateBpm(left, sampleRate, msg.minBpm, msg.maxBpm);
    self.postMessage({ type: 'progress', jobId: jobId, progress: 0.82 });

    var keyRes = estimateKey(left, sampleRate);
    var loudRes = estimateLoudnessAndEnergy(left, right);
    self.postMessage({ type: 'progress', jobId: jobId, progress: 1.0 });

    self.postMessage({
      type: 'result',
      jobId: jobId,
      deckId: msg.deckId,
      trackId: msg.trackId,
      result: {
        bpm: bpmRes.bpm,
        bpmConfidence: bpmRes.confidence,
        musicalKey: keyRes.camelot,
        standardKey: keyRes.standard,
        camelotKey: keyRes.camelot,
        energy: loudRes.energy,
        lufs: loudRes.lufs,
        autoGainFactor: loudRes.autoGainFactor,
        overviewPeaks: overviewPeaks,
        detailedPeaks: detailedPeaks
      }
    });
  } catch (err) {
    self.postMessage({
      type: 'error',
      jobId: msg.jobId,
      message: err && err.message ? err.message : 'Analysis worker error'
    });
  }
};
