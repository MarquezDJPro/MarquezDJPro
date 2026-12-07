// BAGO: FXEngine para sa bawat deck (hanggang 3 effects, reorderable, off by default) at Master FX rack

export var AVAILABLE_EFFECTS = [
  'echo',
  'reverb',
  'flanger',
  'phaser',
  'chorus',
  'delay',
  'gate',
  'roll',
  'bitcrusher',
  'distortion',
  'filter'
];

export function createFXEngine(audioEngine, storageEngine, eventBus) {
  var chains = {};
  var masterRackState = {
    bpm: 124,
    slots: [
      { id: 'm1', type: 'echo', active: false, wet: 0.4, param: 0.5, division: '1/2' },
      { id: 'm2', type: 'reverb', active: false, wet: 0.35, param: 0.5, division: '1' }
    ]
  };
  var presets = [];
  var sharedReverbBuffer = null;

  function init() {
    if (storageEngine) {
      presets = storageEngine.get('fxPresets', []);
    }
  }

  function destroy() {
    var ids = Object.keys(chains);
    for (var i = 0; i < ids.length; i++) {
      disposeChain(ids[i]);
    }
    sharedReverbBuffer = null;
  }

  function getOrBuildReverbImpulse(ctx) {
    if (sharedReverbBuffer && sharedReverbBuffer.sampleRate === ctx.sampleRate) {
      return sharedReverbBuffer;
    }
    var length = Math.floor(ctx.sampleRate * 1.4);
    var impulse = ctx.createBuffer(2, length, ctx.sampleRate);
    for (var ch = 0; ch < 2; ch++) {
      var data = impulse.getChannelData(ch);
      for (var i = 0; i < length; i++) {
        data[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / length, 2.6);
      }
    }
    sharedReverbBuffer = impulse;
    return sharedReverbBuffer;
  }

  function createDistortionCurve(amount) {
    var k = Math.max(1, amount * 80);
    var samples = 256;
    var curve = new Float32Array(samples);
    for (var i = 0; i < samples; i++) {
      var x = (i * 2) / samples - 1;
      curve[i] = ((3 + k) * x * 20 * (Math.PI / 180)) / (Math.PI + k * Math.abs(x));
    }
    return curve;
  }

  function createBitcrushCurve(bits) {
    var step = Math.pow(2, Math.max(2, Math.min(8, bits)));
    var samples = 256;
    var curve = new Float32Array(samples);
    for (var i = 0; i < samples; i++) {
      var x = (i * 2) / samples - 1;
      curve[i] = Math.round(x * step) / step;
    }
    return curve;
  }

  function buildSlotAudioNodes(ctx, type) {
    var input = ctx.createGain();
    var output = ctx.createGain();
    var dry = ctx.createGain();
    var wet = ctx.createGain();
    dry.gain.value = 1.0;
    wet.gain.value = 0.0;
    input.connect(dry);
    dry.connect(output);

    var delayNode = null;
    var feedback = null;
    var filterNode = null;
    var shaper = null;
    var lfo = null;
    var lfoGain = null;
    var convolver = null;

    if (type === 'echo' || type === 'delay' || type === 'roll') {
      delayNode = ctx.createDelay(2.0);
      delayNode.delayTime.value = type === 'roll' ? 0.125 : 0.25;
      feedback = ctx.createGain();
      feedback.gain.value = type === 'roll' ? 0.72 : 0.42;
      input.connect(delayNode);
      delayNode.connect(feedback);
      feedback.connect(delayNode);
      delayNode.connect(wet);
      wet.connect(output);
    } else if (type === 'reverb') {
      convolver = ctx.createConvolver();
      convolver.buffer = getOrBuildReverbImpulse(ctx);
      input.connect(convolver);
      convolver.connect(wet);
      wet.connect(output);
    } else if (type === 'flanger' || type === 'chorus') {
      delayNode = ctx.createDelay(0.1);
      delayNode.delayTime.value = type === 'flanger' ? 0.005 : 0.022;
      feedback = ctx.createGain();
      feedback.gain.value = type === 'flanger' ? 0.55 : 0.15;
      lfo = ctx.createOscillator();
      lfo.frequency.value = type === 'flanger' ? 0.45 : 1.1;
      lfoGain = ctx.createGain();
      lfoGain.gain.value = type === 'flanger' ? 0.003 : 0.006;
      lfo.connect(lfoGain);
      lfoGain.connect(delayNode.delayTime);
      lfo.start();
      input.connect(delayNode);
      delayNode.connect(feedback);
      feedback.connect(delayNode);
      delayNode.connect(wet);
      wet.connect(output);
    } else if (type === 'phaser' || type === 'filter') {
      filterNode = ctx.createBiquadFilter();
      filterNode.type = type === 'phaser' ? 'allpass' : 'lowpass';
      filterNode.frequency.value = type === 'phaser' ? 900 : 1800;
      filterNode.Q.value = type === 'filter' ? 4.5 : 2.0;
      lfo = ctx.createOscillator();
      lfo.frequency.value = 0.65;
      lfoGain = ctx.createGain();
      lfoGain.gain.value = type === 'phaser' ? 500 : 800;
      lfo.connect(lfoGain);
      lfoGain.connect(filterNode.frequency);
      lfo.start();
      input.connect(filterNode);
      filterNode.connect(wet);
      wet.connect(output);
    } else if (type === 'bitcrusher' || type === 'distortion') {
      shaper = ctx.createWaveShaper();
      shaper.curve = type === 'bitcrusher' ? createBitcrushCurve(4) : createDistortionCurve(0.5);
      input.connect(shaper);
      shaper.connect(wet);
      wet.connect(output);
    } else {
      // Gate: LFO amplitude modulation
      var gateGain = ctx.createGain();
      gateGain.gain.value = 0.5;
      lfo = ctx.createOscillator();
      lfo.type = 'square';
      lfo.frequency.value = 4.0;
      lfoGain = ctx.createGain();
      lfoGain.gain.value = 0.5;
      lfo.connect(lfoGain);
      lfoGain.connect(gateGain.gain);
      lfo.start();
      input.connect(gateGain);
      gateGain.connect(wet);
      wet.connect(output);
    }

    return {
      input: input,
      output: output,
      dry: dry,
      wet: wet,
      delayNode: delayNode,
      feedback: feedback,
      filterNode: filterNode,
      lfo: lfo,
      lfoGain: lfoGain
    };
  }

  function createDeckFxChain(deckId) {
    var ctx = audioEngine.getContext();
    if (!ctx) return null;
    disposeChain(deckId);

    var input = ctx.createGain();
    var output = ctx.createGain();
    var defaultTypes = ['echo', 'filter', 'reverb'];
    var slots = [];
    for (var i = 0; i < 3; i++) {
      slots.push({
        id: deckId + '_fx_' + i,
        type: defaultTypes[i],
        active: false, // All effects OFF by default
        wet: 0.4,
        param: 0.5,
        nodes: buildSlotAudioNodes(ctx, defaultTypes[i])
      });
    }

    rewireSlotOrder(input, output, slots);

    var chain = { input: input, output: output, slots: slots };
    chains[deckId] = chain;
    return chain;
  }

  function rewireSlotOrder(input, output, slots) {
    try {
      input.disconnect();
      for (var i = 0; i < slots.length; i++) {
        slots[i].nodes.output.disconnect();
      }
    } catch (e) {
      // Safe disconnect
    }
    var prev = input;
    for (var j = 0; j < slots.length; j++) {
      prev.connect(slots[j].nodes.input);
      prev = slots[j].nodes.output;
    }
    prev.connect(output);
  }

  function disposeChain(deckId) {
    var ch = chains[deckId];
    if (!ch) return;
    for (var i = 0; i < ch.slots.length; i++) {
      var n = ch.slots[i].nodes;
      if (n.lfo) {
        try {
          n.lfo.stop();
        } catch (e) {}
      }
      try {
        n.input.disconnect();
        n.output.disconnect();
      } catch (e) {}
    }
    delete chains[deckId];
  }

  function applySlotParams(slot) {
    var ctx = audioEngine.getContext();
    if (!ctx || !slot || !slot.nodes) return;
    var now = ctx.currentTime;
    var w = slot.active ? Math.max(0, Math.min(1, slot.wet)) : 0.0;
    slot.nodes.dry.gain.setTargetAtTime(slot.active ? 1.0 - w * 0.45 : 1.0, now, 0.015);
    slot.nodes.wet.gain.setTargetAtTime(w, now, 0.015);

    if (slot.nodes.delayNode) {
      var divSec = (60.0 / Math.max(60, masterRackState.bpm)) * (0.25 + slot.param * 1.25);
      slot.nodes.delayNode.delayTime.setTargetAtTime(Math.max(0.002, Math.min(1.5, divSec)), now, 0.02);
    }
    if (slot.nodes.filterNode) {
      var hz = 250 + slot.param * 8500;
      slot.nodes.filterNode.frequency.setTargetAtTime(hz, now, 0.02);
    }
  }

  function setDeckEffectSlot(deckId, slotIndex, patch) {
    var ch = chains[deckId];
    var ctx = audioEngine.getContext();
    if (!ch || !ctx || slotIndex < 0 || slotIndex >= ch.slots.length) return;
    var slot = ch.slots[slotIndex];

    if (patch.type && patch.type !== slot.type) {
      if (slot.nodes.lfo) {
        try { slot.nodes.lfo.stop(); } catch (e) {}
      }
      slot.type = patch.type;
      slot.nodes = buildSlotAudioNodes(ctx, patch.type);
      rewireSlotOrder(ch.input, ch.output, ch.slots);
    }
    if (typeof patch.active === 'boolean') slot.active = patch.active;
    if (typeof patch.wet === 'number') slot.wet = Math.max(0, Math.min(1, patch.wet));
    if (typeof patch.param === 'number') slot.param = Math.max(0, Math.min(1, patch.param));

    applySlotParams(slot);
    if (eventBus) {
      eventBus.emit('fx:updated', { deckId: deckId, slots: getDeckFxSummary(deckId) });
    }
  }

  function reorderDeckEffects(deckId, fromIdx, toIdx) {
    var ch = chains[deckId];
    if (!ch || fromIdx === toIdx) return;
    if (fromIdx < 0 || toIdx < 0 || fromIdx >= ch.slots.length || toIdx >= ch.slots.length) return;
    var item = ch.slots.splice(fromIdx, 1)[0];
    ch.slots.splice(toIdx, 0, item);
    rewireSlotOrder(ch.input, ch.output, ch.slots);
    if (eventBus) {
      eventBus.emit('fx:updated', { deckId: deckId, slots: getDeckFxSummary(deckId) });
    }
  }

  function getDeckFxSummary(deckId) {
    var ch = chains[deckId];
    if (!ch) return [];
    var out = [];
    for (var i = 0; i < ch.slots.length; i++) {
      var s = ch.slots[i];
      out.push({ id: s.id, type: s.type, active: s.active, wet: s.wet, param: s.param });
    }
    return out;
  }

  function setMasterBpm(bpm) {
    if (typeof bpm === 'number' && bpm > 40 && bpm < 240) {
      masterRackState.bpm = bpm;
    }
  }

  function savePreset(name, deckId) {
    var summary = getDeckFxSummary(deckId);
    var entry = { id: String(Date.now()), name: name || 'FX Preset', slots: summary };
    presets.push(entry);
    if (storageEngine) storageEngine.set('fxPresets', presets);
    return presets.slice();
  }

  function loadPreset(presetId, deckId) {
    for (var i = 0; i < presets.length; i++) {
      if (presets[i].id === presetId) {
        var list = presets[i].slots || [];
        for (var j = 0; j < list.length && j < 3; j++) {
          setDeckEffectSlot(deckId, j, list[j]);
        }
        return true;
      }
    }
    return false;
  }

  return {
    init: init,
    destroy: destroy,
    createDeckFxChain: createDeckFxChain,
    setDeckEffectSlot: setDeckEffectSlot,
    reorderDeckEffects: reorderDeckEffects,
    getDeckFxSummary: getDeckFxSummary,
    setMasterBpm: setMasterBpm,
    savePreset: savePreset,
    loadPreset: loadPreset,
    getPresets: function () { return presets.slice(); }
  };
}
