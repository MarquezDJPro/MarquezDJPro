// BAGO: MIDIEngine — Web MIDI API learn mode & persistent mappings; hindi ni-lo-load kung hindi suportado sa WebView

export function createMIDIEngine(storageEngine, eventBus) {
  var supported = typeof navigator !== 'undefined' && typeof navigator.requestMIDIAccess === 'function';
  var midiAccess = null;
  var learnTarget = '';
  var mappings = {};
  var STORAGE_KEY = 'midi_mappings';
  var actionDispatcher = null;

  function init(onActionDispatch) {
    actionDispatcher = onActionDispatch || null;
    mappings = storageEngine.getJson(STORAGE_KEY, {});
    if (!supported) {
      if (eventBus) {
        eventBus.emit('midi:status', {
          supported: false,
          connectedCount: 0,
          message: 'Hindi suportado ang Web MIDI API sa Android 8 WebView na ito.'
        });
      }
      return;
    }

    navigator.requestMIDIAccess().then(function (access) {
      midiAccess = access;
      attachInputs();
      midiAccess.onstatechange = attachInputs;
    }).catch(function () {
      if (eventBus) {
        eventBus.emit('midi:status', {
          supported: false,
          connectedCount: 0,
          message: 'Walang MIDI permission o device support.'
        });
      }
    });
  }

  function attachInputs() {
    if (!midiAccess) return;
    var count = 0;
    midiAccess.inputs.forEach(function (input) {
      count++;
      input.onmidimessage = handleMidiMessage;
    });
    if (eventBus) {
      eventBus.emit('midi:status', {
        supported: true,
        connectedCount: count,
        learnTarget: learnTarget,
        mappings: Object.assign({}, mappings)
      });
    }
  }

  function handleMidiMessage(ev) {
    if (!ev || !ev.data || ev.data.length < 2) return;
    var status = ev.data[0] & 0xf0;
    var noteOrCc = ev.data[1];
    var val = ev.data.length > 2 ? ev.data[2] : 127;
    var key = status + ':' + noteOrCc;

    if (learnTarget) {
      mappings[key] = learnTarget;
      storageEngine.setJson(STORAGE_KEY, mappings);
      var assigned = learnTarget;
      learnTarget = '';
      if (eventBus) {
        eventBus.emit('midi:learned', { key: key, target: assigned, mappings: Object.assign({}, mappings) });
      }
      return;
    }

    var action = mappings[key];
    if (action && actionDispatcher) {
      actionDispatcher(action, val / 127);
    }
  }

  function destroy() {
    if (midiAccess) {
      midiAccess.inputs.forEach(function (input) {
        input.onmidimessage = null;
      });
      midiAccess.onstatechange = null;
      midiAccess = null;
    }
  }

  function startLearn(actionName) {
    if (!supported) return;
    learnTarget = actionName || '';
    if (eventBus) {
      eventBus.emit('midi:learnMode', { learnTarget: learnTarget });
    }
  }

  function clearMappings() {
    mappings = {};
    storageEngine.setJson(STORAGE_KEY, mappings);
    if (eventBus) {
      eventBus.emit('midi:learned', { mappings: {} });
    }
  }

  return {
    init: init,
    destroy: destroy,
    isSupported: function () { return supported; },
    startLearn: startLearn,
    clearMappings: clearMappings,
    getMappings: function () { return Object.assign({}, mappings); }
  };
}
