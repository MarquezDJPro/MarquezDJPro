// BAGO: LoopEngine — manual loop, beat-loop, beat-jump, roll, stutter, censor, slip mode, at undo stack

export function createLoopEngine(deckEngines, eventBus) {
  var loops = {};
  var slipTimers = {};
  var pollTimer = null;

  var deckIds = ['A', 'B', 'C', 'D'];
  for (var i = 0; i < deckIds.length; i++) {
    loops[deckIds[i]] = {
      inSec: 0,
      outSec: 0,
      active: false,
      beats: 4,
      slipEnabled: false,
      rollActive: false,
      stutterActive: false,
      censorActive: false,
      slipAnchorCtxMs: 0,
      slipAnchorTrackSec: 0,
      savedVolumeBeforeCensor: 0.85,
      history: []
    };
  }

  function init() {}

  function destroy() {
    if (pollTimer) {
      clearInterval(pollTimer);
      pollTimer = null;
    }
    slipTimers = {};
  }

  function ensurePoll() {
    if (pollTimer) return;
    pollTimer = setInterval(function () {
      var anyActive = false;
      for (var i = 0; i < deckIds.length; i++) {
        var id = deckIds[i];
        var st = loops[id];
        var deck = deckEngines[id];
        if (!deck || !st) continue;
        var dSt = deck.getState();
        if (st.active && st.outSec > st.inSec && dSt.isPlaying) {
          anyActive = true;
          var pos = deck.getCurrentTimeSeconds();
          if (pos >= st.outSec || pos < st.inSec - 0.05) {
            deck.seek(st.inSec);
          }
        }
        if (st.rollActive || st.stutterActive || st.censorActive) {
          anyActive = true;
        }
      }
      if (!anyActive) {
        clearInterval(pollTimer);
        pollTimer = null;
      }
    }, 24);
  }

  function pushHistory(deckId) {
    var st = loops[deckId];
    if (!st) return;
    st.history.push({
      inSec: st.inSec,
      outSec: st.outSec,
      active: st.active,
      beats: st.beats
    });
    if (st.history.length > 20) st.history.shift();
  }

  function emitLoop(deckId) {
    if (eventBus) {
      eventBus.emit('loop:changed', {
        deckId: deckId,
        loop: Object.assign({}, loops[deckId])
      });
    }
  }

  function getBeatSeconds(deckId) {
    var deck = deckEngines[deckId];
    if (!deck) return 0.5;
    var bpm = deck.getState().bpm || 120;
    return 60 / Math.max(40, bpm);
  }

  function setLoopIn(deckId) {
    var deck = deckEngines[deckId];
    if (!deck) return;
    pushHistory(deckId);
    var st = loops[deckId];
    st.inSec = deck.getCurrentTimeSeconds();
    if (st.outSec <= st.inSec) {
      st.outSec = st.inSec + getBeatSeconds(deckId) * 4;
    }
    emitLoop(deckId);
  }

  function setLoopOut(deckId) {
    var deck = deckEngines[deckId];
    if (!deck) return;
    pushHistory(deckId);
    var st = loops[deckId];
    var pos = deck.getCurrentTimeSeconds();
    if (pos > st.inSec + 0.05) {
      st.outSec = pos;
      st.active = true;
      ensurePoll();
    }
    emitLoop(deckId);
  }

  function toggleLoop(deckId) {
    var st = loops[deckId];
    var deck = deckEngines[deckId];
    if (!st || !deck) return;
    pushHistory(deckId);
    if (!st.active && st.outSec <= st.inSec) {
      var cur = deck.getCurrentTimeSeconds();
      st.inSec = cur;
      st.outSec = cur + getBeatSeconds(deckId) * st.beats;
    }
    st.active = !st.active;
    if (st.active) {
      ensurePoll();
    } else if (st.slipEnabled && st.slipAnchorCtxMs > 0) {
      var slipped = st.slipAnchorTrackSec + (Date.now() - st.slipAnchorCtxMs) / 1000;
      deck.seek(slipped);
      st.slipAnchorCtxMs = 0;
    }
    emitLoop(deckId);
  }

  function triggerBeatLoop(deckId, beats) {
    var deck = deckEngines[deckId];
    if (!deck) return;
    pushHistory(deckId);
    var st = loops[deckId];
    var cur = deck.getCurrentTimeSeconds();
    var beatLen = getBeatSeconds(deckId);
    st.beats = beats;
    st.inSec = cur;
    st.outSec = cur + beatLen * beats;
    st.active = true;
    if (st.slipEnabled) {
      st.slipAnchorCtxMs = Date.now();
      st.slipAnchorTrackSec = cur;
    }
    ensurePoll();
    emitLoop(deckId);
  }

  function scaleLoop(deckId, factor) {
    var st = loops[deckId];
    if (!st || st.outSec <= st.inSec) return;
    pushHistory(deckId);
    var len = st.outSec - st.inSec;
    var nextLen = Math.max(0.06, Math.min(64, len * factor));
    st.outSec = st.inSec + nextLen;
    st.beats = Math.round(st.beats * factor * 100) / 100;
    ensurePoll();
    emitLoop(deckId);
  }

  function beatJump(deckId, deltaBeats) {
    var deck = deckEngines[deckId];
    if (!deck) return;
    var cur = deck.getCurrentTimeSeconds();
    var beatLen = getBeatSeconds(deckId);
    var target = Math.max(0, cur + deltaBeats * beatLen);
    deck.seek(target);
  }

  function holdLoopRoll(deckId, beats, isDown) {
    var st = loops[deckId];
    var deck = deckEngines[deckId];
    if (!st || !deck) return;
    var cur = deck.getCurrentTimeSeconds();
    if (isDown) {
      pushHistory(deckId);
      st.slipAnchorCtxMs = Date.now();
      st.slipAnchorTrackSec = cur;
      st.rollActive = true;
      st.inSec = cur;
      st.outSec = cur + getBeatSeconds(deckId) * beats;
      st.active = true;
      ensurePoll();
    } else if (st.rollActive) {
      st.rollActive = false;
      st.active = false;
      var elapsedSec = (Date.now() - st.slipAnchorCtxMs) / 1000;
      deck.seek(st.slipAnchorTrackSec + elapsedSec);
      st.slipAnchorCtxMs = 0;
    }
    emitLoop(deckId);
  }

  function holdStutter(deckId, divisionBeats, isDown) {
    var st = loops[deckId];
    var deck = deckEngines[deckId];
    if (!st || !deck) return;
    var cur = deck.getCurrentTimeSeconds();
    if (isDown) {
      pushHistory(deckId);
      st.slipAnchorCtxMs = Date.now();
      st.slipAnchorTrackSec = cur;
      st.stutterActive = true;
      st.inSec = cur;
      st.outSec = cur + Math.max(0.04, getBeatSeconds(deckId) * divisionBeats);
      st.active = true;
      ensurePoll();
    } else if (st.stutterActive) {
      st.stutterActive = false;
      st.active = false;
      deck.seek(st.slipAnchorTrackSec + (Date.now() - st.slipAnchorCtxMs) / 1000);
      st.slipAnchorCtxMs = 0;
    }
    emitLoop(deckId);
  }

  function holdCensor(deckId, isDown) {
    var st = loops[deckId];
    var deck = deckEngines[deckId];
    if (!st || !deck) return;
    if (isDown) {
      st.slipAnchorCtxMs = Date.now();
      st.slipAnchorTrackSec = deck.getCurrentTimeSeconds();
      st.savedVolumeBeforeCensor = deck.getState().channelVolume;
      st.censorActive = true;
      deck.setChannelVolume(0);
      ensurePoll();
    } else if (st.censorActive) {
      st.censorActive = false;
      deck.setChannelVolume(st.savedVolumeBeforeCensor);
      var target = st.slipAnchorTrackSec + (Date.now() - st.slipAnchorCtxMs) / 1000;
      deck.seek(target);
      st.slipAnchorCtxMs = 0;
    }
    emitLoop(deckId);
  }

  function setSlipMode(deckId, enabled) {
    var st = loops[deckId];
    var deck = deckEngines[deckId];
    if (!st || !deck) return;
    st.slipEnabled = !!enabled;
    if (st.slipEnabled && st.active) {
      st.slipAnchorCtxMs = Date.now();
      st.slipAnchorTrackSec = deck.getCurrentTimeSeconds();
    }
    emitLoop(deckId);
  }

  function undo(deckId) {
    var st = loops[deckId];
    if (!st || st.history.length === 0) return;
    var prev = st.history.pop();
    st.inSec = prev.inSec;
    st.outSec = prev.outSec;
    st.active = prev.active;
    st.beats = prev.beats;
    if (st.active) ensurePoll();
    emitLoop(deckId);
  }

  function getLoopState(deckId) {
    return Object.assign({}, loops[deckId] || {});
  }

  return {
    init: init,
    destroy: destroy,
    setLoopIn: setLoopIn,
    setLoopOut: setLoopOut,
    toggleLoop: toggleLoop,
    triggerBeatLoop: triggerBeatLoop,
    scaleLoop: scaleLoop,
    beatJump: beatJump,
    holdLoopRoll: holdLoopRoll,
    holdStutter: holdStutter,
    holdCensor: holdCensor,
    setSlipMode: setSlipMode,
    undo: undo,
    getLoopState: getLoopState
  };
}
