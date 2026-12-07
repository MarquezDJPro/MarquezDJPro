// BAGO: ScratchEngine para sa realtime Pointer Events jog wheel scratch (unwrap atan2, 800Hz-12kHz lowpass, 150ms release ramp)

export function createScratchEngine(audioEngine, storageEngine, eventBus) {
  var sensitivity = 1.0;
  var wheelStates = {};
  var cleanupFns = {};

  function init() {
    if (storageEngine) {
      var saved = storageEngine.get('scratchSensitivity', 1.0);
      if (typeof saved === 'number' && !isNaN(saved)) {
        sensitivity = Math.max(0.5, Math.min(2.0, saved));
      }
    }
  }

  function destroy() {
    var ids = Object.keys(cleanupFns);
    for (var i = 0; i < ids.length; i++) {
      try {
        cleanupFns[ids[i]]();
      } catch (e) {
        // Ignore teardown
      }
    }
    cleanupFns = {};
    wheelStates = {};
  }

  function setSensitivity(val) {
    sensitivity = Math.max(0.5, Math.min(2.0, Number(val) || 1.0));
    if (storageEngine) {
      storageEngine.set('scratchSensitivity', sensitivity);
    }
  }

  function getSensitivity() {
    return sensitivity;
  }

  function unwrapAngleDelta(delta) {
    var d = delta;
    while (d > Math.PI) d -= Math.PI * 2;
    while (d < -Math.PI) d += Math.PI * 2;
    return d;
  }

  function registerDeckHooks(deckId, hooks) {
    if (!wheelStates[deckId]) {
      wheelStates[deckId] = {
        activePointers: {},
        pointerCount: 0,
        isScratching: false,
        lastAngle: 0,
        lastTimeMs: 0,
        reversePaused: false,
        visualAngleDeg: 0,
        hooks: hooks
      };
    } else {
      wheelStates[deckId].hooks = hooks;
    }
  }

  function attachWheelElement(deckId, element) {
    if (!element) return function () {};
    if (cleanupFns[deckId]) {
      cleanupFns[deckId]();
    }

    var state = wheelStates[deckId] || {
      activePointers: {},
      pointerCount: 0,
      isScratching: false,
      lastAngle: 0,
      lastTimeMs: 0,
      reversePaused: false,
      visualAngleDeg: 0,
      hooks: null
    };
    wheelStates[deckId] = state;

    function getPointerAngle(ev) {
      var rect = element.getBoundingClientRect();
      var cx = rect.left + rect.width * 0.5;
      var cy = rect.top + rect.height * 0.5;
      return Math.atan2(ev.clientY - cy, ev.clientX - cx);
    }

    function applyScratchParams(rate, cutoffHz) {
      var ctx = audioEngine.getContext();
      var hooks = state.hooks;
      if (!ctx || !hooks) return;
      var source = hooks.getSourceNode ? hooks.getSourceNode() : null;
      var lp = hooks.getLowpassNode ? hooks.getLowpassNode() : null;
      var now = ctx.currentTime;
      if (source && source.playbackRate) {
        source.playbackRate.cancelScheduledValues(now);
        source.playbackRate.setValueAtTime(Math.max(0.0001, Math.min(4.0, rate)), now);
      }
      if (lp && lp.frequency) {
        lp.frequency.cancelScheduledValues(now);
        lp.frequency.setValueAtTime(Math.max(800, Math.min(12000, cutoffHz)), now);
      }
    }

    function onPointerDown(ev) {
      state.activePointers[ev.pointerId] = true;
      state.pointerCount = Object.keys(state.activePointers).length;

      // Multi-touch protection: do NOT scratch when > 1 pointer touches wheel
      if (state.pointerCount > 1) {
        if (state.isScratching) {
          releaseScratch(ev);
        }
        return;
      }

      if (typeof element.setPointerCapture === 'function') {
        try {
          element.setPointerCapture(ev.pointerId);
        } catch (e) {
          // Safe fallback
        }
      }

      audioEngine.resumeIfNeeded();
      state.isScratching = true;
      state.reversePaused = false;
      state.lastAngle = getPointerAngle(ev);
      state.lastTimeMs = typeof performance !== 'undefined' ? performance.now() : Date.now();
      applyScratchParams(0.0001, 2200);

      if (eventBus) {
        eventBus.emit('scratch:state', { deckId: deckId, active: true, reverseBlocked: false });
      }
    }

    function onPointerMove(ev) {
      if (!state.activePointers[ev.pointerId]) return;
      if (state.pointerCount > 1 || !state.isScratching) return;

      var angle = getPointerAngle(ev);
      var delta = unwrapAngleDelta(angle - state.lastAngle);
      var nowMs = typeof performance !== 'undefined' ? performance.now() : Date.now();
      var dtSec = Math.max(0.004, (nowMs - state.lastTimeMs) / 1000.0);

      state.lastAngle = angle;
      state.lastTimeMs = nowMs;
      state.visualAngleDeg = (state.visualAngleDeg + (delta * 180) / Math.PI) % 360;

      var hooks = state.hooks;
      var angularVel = delta / dtSec; // rad/s (nominal 33.3 RPM = 3.49 rad/s)
      var scaledRate = (angularVel / 3.49) * sensitivity;

      if (Math.abs(delta) < 0.002) {
        // Finger stopped -> pause audio rate
        applyScratchParams(0.0001, 800);
        return;
      }

      if (delta < 0) {
        // Reverse scratch is NOT supported natively on Android 8 WebView -> pause cleanly
        if (!state.reversePaused && hooks && hooks.pauseForReverse) {
          hooks.pauseForReverse();
        }
        state.reversePaused = true;
        applyScratchParams(0.0001, 950);
        if (eventBus) {
          eventBus.emit('scratch:state', { deckId: deckId, active: true, reverseBlocked: true });
        }
      } else {
        if (state.reversePaused && hooks && hooks.resumeFromReverse) {
          hooks.resumeFromReverse();
        }
        state.reversePaused = false;
        var clampedRate = Math.max(0.05, Math.min(3.5, scaledRate));
        var speedRatio = Math.min(1.0, clampedRate / 2.2);
        var cutoffHz = 800 + speedRatio * (12000 - 800);
        applyScratchParams(clampedRate, cutoffHz);
        if (eventBus) {
          eventBus.emit('scratch:state', { deckId: deckId, active: true, reverseBlocked: false });
        }
      }
    }

    function releaseScratch(ev) {
      delete state.activePointers[ev.pointerId];
      state.pointerCount = Object.keys(state.activePointers).length;
      if (!state.isScratching) return;

      state.isScratching = false;
      var hooks = state.hooks;
      var ctx = audioEngine.getContext();
      if (state.reversePaused && hooks && hooks.resumeFromReverse) {
        hooks.resumeFromReverse();
      }
      state.reversePaused = false;

      if (ctx && hooks) {
        var source = hooks.getSourceNode ? hooks.getSourceNode() : null;
        var lp = hooks.getLowpassNode ? hooks.getLowpassNode() : null;
        var targetRate = hooks.getNominalRate ? hooks.getNominalRate() : 1.0;
        var now = ctx.currentTime;
        var rampTime = 0.15; // 100..200 ms smooth release
        if (source && source.playbackRate) {
          source.playbackRate.cancelScheduledValues(now);
          source.playbackRate.setValueAtTime(Math.max(0.001, source.playbackRate.value), now);
          source.playbackRate.linearRampToValueAtTime(targetRate, now + rampTime);
        }
        if (lp && lp.frequency) {
          lp.frequency.cancelScheduledValues(now);
          lp.frequency.setValueAtTime(lp.frequency.value, now);
          lp.frequency.linearRampToValueAtTime(12000, now + rampTime);
        }
      }

      if (eventBus) {
        eventBus.emit('scratch:state', { deckId: deckId, active: false, reverseBlocked: false });
      }
    }

    element.addEventListener('pointerdown', onPointerDown);
    element.addEventListener('pointermove', onPointerMove);
    element.addEventListener('pointerup', releaseScratch);
    element.addEventListener('pointercancel', releaseScratch);

    var cleanup = function () {
      element.removeEventListener('pointerdown', onPointerDown);
      element.removeEventListener('pointermove', onPointerMove);
      element.removeEventListener('pointerup', releaseScratch);
      element.removeEventListener('pointercancel', releaseScratch);
    };
    cleanupFns[deckId] = cleanup;
    return cleanup;
  }

  function getVisualAngle(deckId) {
    var st = wheelStates[deckId];
    return st ? st.visualAngleDeg : 0;
  }

  function isDeckScratching(deckId) {
    var st = wheelStates[deckId];
    return !!(st && st.isScratching);
  }

  return {
    init: init,
    destroy: destroy,
    registerDeckHooks: registerDeckHooks,
    attachWheelElement: attachWheelElement,
    setSensitivity: setSensitivity,
    getSensitivity: getSensitivity,
    getVisualAngle: getVisualAngle,
    isDeckScratching: isDeckScratching
  };
}
