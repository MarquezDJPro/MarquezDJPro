// BAGO: CueEngine — 8 color-coded hot cues per deck, quantize beat-snap, undo history, at storage metadata

var CUE_COLORS = [
  '#EF4444', '#F97316', '#EAB308', '#22C55E',
  '#06B6D4', '#3B82F6', '#A855F7', '#EC4899'
];

export function createCueEngine(deckEngines, storageEngine, eventBus) {
  var deckCues = { A: [], B: [], C: [], D: [] };
  var quantizeEnabled = true;
  var undoStacks = { A: [], B: [], C: [], D: [] };
  var STORAGE_KEY = 'cues_by_track';

  function init() {}

  function destroy() {}

  function makeTrackKey(deckId) {
    var deck = deckEngines[deckId];
    if (!deck) return '';
    var st = deck.getState();
    if (!st.title) return '';
    return st.title + '_' + (st.fileSize || 0);
  }

  function loadCuesForDeck(deckId) {
    var trackKey = makeTrackKey(deckId);
    var savedAll = storageEngine.getJson(STORAGE_KEY, {});
    var existing = trackKey && savedAll[trackKey] ? savedAll[trackKey] : null;
    var arr = [];
    for (var i = 0; i < 8; i++) {
      if (existing && existing[i]) {
        arr.push(existing[i]);
      } else {
        arr.push({ index: i, color: CUE_COLORS[i], timeSec: null, label: 'Cue ' + (i + 1) });
      }
    }
    deckCues[deckId] = arr;
    emitCues(deckId);
  }

  function persistDeckCues(deckId) {
    var trackKey = makeTrackKey(deckId);
    if (!trackKey) return;
    var savedAll = storageEngine.getJson(STORAGE_KEY, {});
    savedAll[trackKey] = deckCues[deckId];
    storageEngine.setJson(STORAGE_KEY, savedAll);
  }

  function pushUndo(deckId) {
    var copy = [];
    var src = deckCues[deckId] || [];
    for (var i = 0; i < src.length; i++) {
      copy.push(Object.assign({}, src[i]));
    }
    undoStacks[deckId].push(copy);
    if (undoStacks[deckId].length > 20) undoStacks[deckId].shift();
  }

  function quantizeTime(deckId, rawSec) {
    if (!quantizeEnabled) return rawSec;
    var deck = deckEngines[deckId];
    if (!deck) return rawSec;
    var bpm = deck.getState().bpm;
    if (!bpm || bpm <= 0) return rawSec;
    var beatLen = 60 / bpm;
    return Math.round(rawSec / beatLen) * beatLen;
  }

  function triggerOrSetCue(deckId, padIndex) {
    var deck = deckEngines[deckId];
    if (!deck || padIndex < 0 || padIndex >= 8) return;
    if (!deckCues[deckId] || deckCues[deckId].length !== 8) {
      loadCuesForDeck(deckId);
    }
    var cue = deckCues[deckId][padIndex];
    if (typeof cue.timeSec === 'number') {
      deck.seek(cue.timeSec);
    } else {
      pushUndo(deckId);
      var raw = deck.getCurrentTimeSeconds();
      cue.timeSec = Math.max(0, quantizeTime(deckId, raw));
      persistDeckCues(deckId);
      emitCues(deckId);
    }
  }

  function deleteCue(deckId, padIndex) {
    if (!deckCues[deckId] || padIndex < 0 || padIndex >= 8) return;
    pushUndo(deckId);
    deckCues[deckId][padIndex] = {
      index: padIndex,
      color: CUE_COLORS[padIndex],
      timeSec: null,
      label: 'Cue ' + (padIndex + 1)
    };
    persistDeckCues(deckId);
    emitCues(deckId);
  }

  function undo(deckId) {
    var stack = undoStacks[deckId];
    if (!stack || stack.length === 0) return;
    deckCues[deckId] = stack.pop();
    persistDeckCues(deckId);
    emitCues(deckId);
  }

  function setQuantize(enabled) {
    quantizeEnabled = !!enabled;
    if (eventBus) eventBus.emit('cue:quantizeChanged', { quantize: quantizeEnabled });
  }

  function emitCues(deckId) {
    if (eventBus) {
      eventBus.emit('cue:updated', {
        deckId: deckId,
        cues: (deckCues[deckId] || []).slice(),
        quantize: quantizeEnabled
      });
    }
  }

  function getDeckCues(deckId) {
    if (!deckCues[deckId] || deckCues[deckId].length !== 8) {
      var fallback = [];
      for (var i = 0; i < 8; i++) {
        fallback.push({ index: i, color: CUE_COLORS[i], timeSec: null, label: 'Cue ' + (i + 1) });
      }
      return fallback;
    }
    return deckCues[deckId];
  }

  return {
    init: init,
    destroy: destroy,
    loadCuesForDeck: loadCuesForDeck,
    triggerOrSetCue: triggerOrSetCue,
    deleteCue: deleteCue,
    undo: undo,
    setQuantize: setQuantize,
    getQuantize: function () { return quantizeEnabled; },
    getDeckCues: getDeckCues
  };
}
