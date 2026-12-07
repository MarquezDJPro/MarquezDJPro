// BAGO: VisualEngine — nag-iisang 30 FPS requestAnimationFrame loop para sa waveforms, soundwave, meters, at platter spin

export function createVisualEngine(audioEngine, deckEngines, loopEngine, cueEngine, scratchEngine, eventBus) {
  var rafId = 0;
  var lastRenderMs = 0;
  var soundwaveMode = 'waveform'; // 'waveform' | 'bars' | 'off'
  var lowPerformanceMode = false;
  var isPageHidden = false;

  // Pre-allocated typed buffers to prevent per-frame GC spikes on Android 8
  var freqBuffer = new Uint8Array(128);
  var timeBuffer = new Uint8Array(128);

  // Registered DOM targets (never stored in React state)
  var platterEls = {};
  var platterAngles = { A: 0, B: 0, C: 0, D: 0 };
  var meterEls = {};
  var peakHolds = { master: 0, A: 0, B: 0, C: 0, D: 0 };
  var peakHoldDecay = { master: 0, A: 0, B: 0, C: 0, D: 0 };
  var soundwaveCanvases = {};
  var overviewCanvases = {};
  var detailCanvases = {};
  var timeEls = {};
  var lyricEls = {};
  var zoomFactors = { A: 1, B: 1, C: 1, D: 1 };
  var deckPeaks = {};
  var worker = null;
  var offscreenIds = {};

  function formatSec(sec) {
    var s = Math.max(0, Math.floor(sec || 0));
    var m = Math.floor(s / 60);
    var r = s % 60;
    return (m < 10 ? '0' + m : '' + m) + ':' + (r < 10 ? '0' + r : '' + r);
  }

  function findActiveLyric(lrcLines, curSec) {
    if (!lrcLines || lrcLines.length === 0) return '';
    var active = '';
    for (var i = 0; i < lrcLines.length; i++) {
      if (lrcLines[i].timeSec <= curSec) active = lrcLines[i].text;
      else break;
    }
    return active;
  }

  function onVisibilityChange() {
    isPageHidden = typeof document !== 'undefined' && !!document.hidden;
  }

  function init() {
    if (typeof document !== 'undefined') {
      document.addEventListener('visibilitychange', onVisibilityChange);
    }
    try {
      if (typeof OffscreenCanvas !== 'undefined') {
        worker = new Worker(new URL('../workers/visualWorker.js', import.meta.url));
      }
    } catch (e) {
      worker = null;
    }
    startLoop();
  }

  function destroy() {
    if (rafId) {
      cancelAnimationFrame(rafId);
      rafId = 0;
    }
    if (typeof document !== 'undefined') {
      document.removeEventListener('visibilitychange', onVisibilityChange);
    }
    if (worker) {
      try { worker.terminate(); } catch (e) {}
      worker = null;
    }
    platterEls = {};
    meterEls = {};
    soundwaveCanvases = {};
    overviewCanvases = {};
    detailCanvases = {};
    offscreenIds = {};
  }

  function startLoop() {
    if (rafId) return;
    function tick(nowMs) {
      rafId = requestAnimationFrame(tick);
      if (isPageHidden) return;
      // Strict 30 FPS throttle (~33.3 ms minimum interval)
      if (nowMs - lastRenderMs < 33) return;
      var dtSec = lastRenderMs > 0 ? Math.min(0.1, (nowMs - lastRenderMs) / 1000) : 0.033;
      lastRenderMs = nowMs;
      renderFrame(dtSec);
    }
    rafId = requestAnimationFrame(tick);
  }

  function drawMeterCanvas(id, analyser) {
    var canvas = meterEls[id];
    if (!canvas || !analyser) return;
    var ctx = canvas.getContext('2d');
    if (!ctx) return;

    analyser.getByteTimeDomainData(timeBuffer);
    var peak = 0;
    for (var i = 0; i < timeBuffer.length; i++) {
      var v = Math.abs(timeBuffer[i] - 128) / 128;
      if (v > peak) peak = v;
    }
    var level = Math.min(1, peak * 1.65);

    if (level >= (peakHolds[id] || 0)) {
      peakHolds[id] = level;
      peakHoldDecay[id] = 18;
    } else if (peakHoldDecay[id] > 0) {
      peakHoldDecay[id]--;
    } else {
      peakHolds[id] = Math.max(0, (peakHolds[id] || 0) - 0.04);
    }

    var w = canvas.width;
    var h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    ctx.fillStyle = '#1E2536';
    ctx.fillRect(0, 0, w, h);

    var fillH = Math.round(level * h);
    ctx.fillStyle = level > 0.85 ? '#EF4444' : level > 0.62 ? '#F59E0B' : '#22C55E';
    ctx.fillRect(0, h - fillH, w, fillH);

    // Peak hold bar
    var holdY = Math.max(0, h - Math.round((peakHolds[id] || 0) * h));
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, holdY, w, 2);
  }

  function drawSoundwaveCanvas(id, analyser, color) {
    var canvas = soundwaveCanvases[id];
    if (!canvas) return;

    var effMode = lowPerformanceMode ? 'off' : soundwaveMode;
    if (effMode === 'off') {
      if (!offscreenIds[id]) {
        var ctxOff = canvas.getContext('2d');
        if (ctxOff) {
          ctxOff.clearRect(0, 0, canvas.width, canvas.height);
        }
      }
      return;
    }

    if (!analyser) return;

    if (effMode === 'bars') {
      analyser.getByteFrequencyData(freqBuffer);
    } else {
      analyser.getByteTimeDomainData(timeBuffer);
    }

    var bins = effMode === 'bars' ? freqBuffer : timeBuffer;

    if (offscreenIds[id] && worker) {
      worker.postMessage({
        type: 'draw',
        id: id,
        bins: bins,
        color: color,
        mode: effMode
      });
      return;
    }

    var ctx = canvas.getContext('2d');
    if (!ctx) return;
    var w = canvas.width;
    var h = canvas.height;
    ctx.clearRect(0, 0, w, h);
    ctx.fillStyle = color;
    ctx.strokeStyle = color;
    ctx.lineWidth = 2;

    if (effMode === 'bars') {
      var barCount = 28;
      var step = Math.max(1, Math.floor(bins.length / barCount));
      var barW = w / barCount;
      ctx.beginPath();
      for (var i = 0; i < barCount; i++) {
        var val = bins[Math.min(bins.length - 1, i * step)] / 255;
        var bh = Math.max(2, val * (h - 4));
        ctx.rect(i * barW + 1, h - bh, Math.max(1, barW - 2), bh);
      }
      ctx.fill();
    } else {
      ctx.beginPath();
      var sliceW = w / Math.max(1, bins.length - 1);
      for (var j = 0; j < bins.length; j++) {
        var amp = (bins[j] - 128) / 128;
        var y = h * 0.5 + amp * (h * 0.42);
        if (j === 0) ctx.moveTo(0, y);
        else ctx.lineTo(j * sliceW, y);
      }
      ctx.stroke();
    }
  }

  function drawRgbPeaks(ctx, w, h, peaks, startIdx, count, duration, curTime, deckId) {
    ctx.clearRect(0, 0, w, h);
    ctx.fillStyle = '#0D111A';
    ctx.fillRect(0, 0, w, h);

    if (!peaks || !peaks.low || peaks.low.length === 0) return;

    var midY = h * 0.5;
    var barW = w / Math.max(1, count);

    // Draw Low (Red), Mid (Green), High (Blue) in grouped solid paths for Android 8 efficiency
    ctx.fillStyle = '#EF4444';
    ctx.beginPath();
    for (var i = 0; i < count; i++) {
      var idx = startIdx + i;
      if (idx < 0 || idx >= peaks.low.length) continue;
      var lh = peaks.low[idx] * (h * 0.46);
      ctx.rect(i * barW, midY - lh, Math.max(1, barW - 0.3), lh * 2);
    }
    ctx.fill();

    ctx.fillStyle = '#22C55E';
    ctx.beginPath();
    for (var j = 0; j < count; j++) {
      var idx2 = startIdx + j;
      if (idx2 < 0 || idx2 >= peaks.mid.length) continue;
      var mh = peaks.mid[idx2] * (h * 0.34);
      ctx.rect(j * barW, midY - mh, Math.max(1, barW - 0.3), mh * 2);
    }
    ctx.fill();

    ctx.fillStyle = '#3B82F6';
    ctx.beginPath();
    for (var k = 0; k < count; k++) {
      var idx3 = startIdx + k;
      if (idx3 < 0 || idx3 >= peaks.high.length) continue;
      var hh = peaks.high[idx3] * (h * 0.22);
      ctx.rect(k * barW, midY - hh, Math.max(1, barW - 0.3), hh * 2);
    }
    ctx.fill();

    // Hot Cues markers
    if (cueEngine && duration > 0) {
      var cues = cueEngine.getDeckCues(deckId);
      for (var c = 0; c < cues.length; c++) {
        if (!cues[c] || typeof cues[c].timeSec !== 'number') continue;
        var cueNorm = (cues[c].timeSec / duration);
        var cueIdx = cueNorm * peaks.low.length;
        if (cueIdx >= startIdx && cueIdx <= startIdx + count) {
          var cx = ((cueIdx - startIdx) / count) * w;
          ctx.fillStyle = cues[c].color || '#FACC15';
          ctx.fillRect(cx - 1, 0, 2, h);
        }
      }
    }

    // Active Loop region highlight
    if (loopEngine && duration > 0) {
      var loop = loopEngine.getLoopState(deckId);
      if (loop && loop.active && loop.outSec > loop.inSec) {
        var inIdx = (loop.inSec / duration) * peaks.low.length;
        var outIdx = (loop.outSec / duration) * peaks.low.length;
        if (outIdx >= startIdx && inIdx <= startIdx + count) {
          var lx1 = Math.max(0, ((inIdx - startIdx) / count) * w);
          var lx2 = Math.min(w, ((outIdx - startIdx) / count) * w);
          ctx.fillStyle = 'rgba(0, 229, 255, 0.22)';
          ctx.fillRect(lx1, 0, Math.max(2, lx2 - lx1), h);
        }
      }
    }

    // Playhead cursor
    if (duration > 0) {
      var curIdx = (curTime / duration) * peaks.low.length;
      if (curIdx >= startIdx && curIdx <= startIdx + count) {
        var px = ((curIdx - startIdx) / count) * w;
        ctx.fillStyle = '#FFFFFF';
        ctx.fillRect(px - 1, 0, 2, h);
      }
    }
  }

  function renderDeckWaveforms(deckId, deck) {
    var st = deck.getState();
    var p = deckPeaks[deckId];
    var curTime = deck.getCurrentTimeSeconds();

    var ov = overviewCanvases[deckId];
    if (ov && p && p.overview) {
      var ovCtx = ov.getContext('2d');
      if (ovCtx) {
        drawRgbPeaks(ovCtx, ov.width, ov.height, p.overview, 0, p.overview.low.length, st.duration, curTime, deckId);
      }
    }

    var det = detailCanvases[deckId];
    if (det && p && p.detailed) {
      var detCtx = det.getContext('2d');
      if (detCtx) {
        var total = p.detailed.low.length;
        var zoom = Math.max(1, Math.min(8, zoomFactors[deckId] || 1));
        var visibleCount = Math.max(48, Math.floor(total / zoom));
        var curBucket = st.duration > 0 ? Math.floor((curTime / st.duration) * total) : 0;
        var startBucket = Math.max(0, Math.min(total - visibleCount, curBucket - Math.floor(visibleCount * 0.3)));
        drawRgbPeaks(detCtx, det.width, det.height, p.detailed, startBucket, visibleCount, st.duration, curTime, deckId);
      }
    }
  }

  function renderFrame(dtSec) {
    var ids = ['A', 'B', 'C', 'D'];
    for (var i = 0; i < ids.length; i++) {
      var id = ids[i];
      var deck = deckEngines[id];
      if (!deck) continue;
      var st = deck.getState();
      if (!st.enabled) continue;

      // Update vinyl platter transform directly via style.transform (GPU accelerated)
      var platter = platterEls[id];
      if (platter) {
        if (scratchEngine && scratchEngine.isDeckScratching(id)) {
          platterAngles[id] = scratchEngine.getDeckVisualAngleDeg(id);
        } else if (st.isPlaying) {
          var rate = (1 + st.pitchPercent / 100) * st.pitchBendFactor;
          platterAngles[id] = (platterAngles[id] + dtSec * 198 * rate) % 360;
        }
        platter.style.transform = 'rotate(' + platterAngles[id].toFixed(1) + 'deg) translateZ(0)';
      }

      drawMeterCanvas(id, deck.getAnalyser());
      drawSoundwaveCanvas(id, deck.getAnalyser(), st.color);
      renderDeckWaveforms(id, deck);

      var curTime = deck.getCurrentTimeSeconds();
      var tEl = timeEls[id];
      if (tEl) {
        tEl.textContent = formatSec(curTime) + ' / ' + formatSec(st.duration);
      }
      var lEl = lyricEls[id];
      if (lEl) {
        lEl.textContent = st.lrcLines && st.lrcLines.length > 0
          ? (findActiveLyric(st.lrcLines, curTime) || '...')
          : '';
      }
    }

    if (audioEngine && audioEngine.getMasterAnalyser()) {
      drawMeterCanvas('master', audioEngine.getMasterAnalyser());
      drawSoundwaveCanvas('master', audioEngine.getMasterAnalyser(), '#00E5FF');
    }
  }

  function registerPlatter(deckId, el) {
    if (el) platterEls[deckId] = el;
    else delete platterEls[deckId];
  }

  function registerMeter(id, canvas) {
    if (canvas) meterEls[id] = canvas;
    else delete meterEls[id];
  }

  function registerSoundwave(id, canvas, color) {
    if (!canvas) {
      delete soundwaveCanvases[id];
      if (offscreenIds[id] && worker) {
        worker.postMessage({ type: 'unregister', id: id });
        delete offscreenIds[id];
      }
      return;
    }
    soundwaveCanvases[id] = canvas;
    if (worker && typeof canvas.transferControlToOffscreen === 'function' && !offscreenIds[id]) {
      try {
        var off = canvas.transferControlToOffscreen();
        offscreenIds[id] = true;
        worker.postMessage({ type: 'register', id: id, canvas: off, color: color }, [off]);
      } catch (e) {
        delete offscreenIds[id];
      }
    }
  }

  function registerWaveforms(deckId, overviewCanvas, detailCanvas) {
    if (overviewCanvas) overviewCanvases[deckId] = overviewCanvas;
    else delete overviewCanvases[deckId];
    if (detailCanvas) detailCanvases[deckId] = detailCanvas;
    else delete detailCanvases[deckId];
  }

  function registerTimeDisplay(deckId, timeEl, lyricEl) {
    if (timeEl) timeEls[deckId] = timeEl;
    else delete timeEls[deckId];
    if (lyricEl) lyricEls[deckId] = lyricEl;
    else delete lyricEls[deckId];
  }

  function setDeckPeaks(deckId, overviewPeaks, detailedPeaks) {
    deckPeaks[deckId] = { overview: overviewPeaks, detailed: detailedPeaks };
  }

  function setDeckZoom(deckId, zoom) {
    zoomFactors[deckId] = Math.max(1, Math.min(8, zoom));
  }

  function setSoundwaveMode(mode) {
    if (mode === 'waveform' || mode === 'bars' || mode === 'off') {
      soundwaveMode = mode;
      if (eventBus) eventBus.emit('visual:modeChanged', { mode: mode, lowPerformanceMode: lowPerformanceMode });
    }
  }

  function setLowPerformanceMode(enabled) {
    lowPerformanceMode = !!enabled;
    if (eventBus) {
      eventBus.emit('visual:lowPerfChanged', { lowPerformanceMode: lowPerformanceMode });
    }
  }

  return {
    init: init,
    destroy: destroy,
    registerPlatter: registerPlatter,
    registerMeter: registerMeter,
    registerSoundwave: registerSoundwave,
    registerWaveforms: registerWaveforms,
    registerTimeDisplay: registerTimeDisplay,
    setDeckPeaks: setDeckPeaks,
    setDeckZoom: setDeckZoom,
    setSoundwaveMode: setSoundwaveMode,
    setLowPerformanceMode: setLowPerformanceMode,
    getVisualConfig: function () {
      return { soundwaveMode: soundwaveMode, lowPerformanceMode: lowPerformanceMode };
    }
  };
}
