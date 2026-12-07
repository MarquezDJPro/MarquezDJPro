// BAGO: SettingsHelpModal — settings para sa buffer/key/scratch/soundwave/themes/AI stem model/MIDI + searchable Help guide

import React, { useState, useEffect, useRef } from 'react';

var HELP_TOPICS = [
  {
    title: 'Controls at Mga Gesture',
    body: 'I-tap ang PLAY/CUE/SYNC para kontrolin ang deck. Double-tap sa overview waveform para mag-set ng cue; two-finger tap sa detail waveform para 4-beat loop; pinch para mag-zoom; swipe/drag sa vinyl platter para mag-scratch.'
  },
  {
    title: 'Soundwave at Low Performance Mode',
    body: 'Gumagamit ng iisang 30 FPS requestAnimationFrame loop ang VisualEngine. Puwedeng piliin ang Waveform, Bars, o Off. Kapag naka-ON ang Low Performance Mode, naka-off ang live soundwave para makatipid sa CPU/baterya sa Android 8.'
  },
  {
    title: 'Scratch Engine Limits',
    body: 'Sa lumang WebView (Android 8), hindi sinusuportahan ang tunay na reverse audio playback. Kapag pabalik ang galaw ng daliri sa platter, naka-pause pansamantala ang audio at magre-resume kapag umabante ulit o binitawan.'
  },
  {
    title: 'Stem Reduction vs Opsyonal na AI Stems',
    body: 'Ang realtime Stems (Bass LP 150Hz, Drums HP 2kHz/BP 4kHz + transient, Center Cut L-R) ay approximate lang at hindi AI vocal isolation. Ang Center Cut ay hindi gagana sa mono tracks at nagbabawas ng nakasentrong bass/kick/snare. Para sa AI Stems, pumili ng sariling ONNX/TFJS model file (desktop muna ang rekomendado).'
  },
  {
    title: 'Key Lock at Web MIDI sa Android 8',
    body: 'Ang independent pitch/time key lock at Web MIDI API ay naka-disable o hindi suportado sa karamihan ng Android 8 Oreo WebView builds.'
  }
];

export default function SettingsHelpModal(props) {
  var engines = props.engines;
  var settings = props.settings;
  var onUpdateSetting = props.onUpdateSetting;

  var [tab, setTab] = useState('settings'); // 'settings' | 'ai' | 'midi' | 'help'
  var [helpQuery, setHelpQuery] = useState('');
  var [aiModelFile, setAiModelFile] = useState(null);
  var [aiProgress, setAiProgress] = useState(0);
  var [aiStatus, setAiStatus] = useState('');
  var [aiTargetDeck, setAiTargetDeck] = useState('A');
  var [midiStatus, setMidiStatus] = useState({ supported: engines.midi.isSupported(), connectedCount: 0 });
  var [outputDevices, setOutputDevices] = useState([]);
  var [outputMsg, setOutputMsg] = useState('');
  var modelInputRef = useRef(null);

  useEffect(function () {
    if (typeof navigator !== 'undefined' && navigator.mediaDevices && typeof navigator.mediaDevices.enumerateDevices === 'function') {
      navigator.mediaDevices.enumerateDevices().then(function (list) {
        var outs = [];
        for (var i = 0; i < list.length; i++) {
          if (list[i].kind === 'audiooutput') outs.push(list[i]);
        }
        setOutputDevices(outs);
      }).catch(function () {});
    }
    var unsubMidi = engines.eventBus.on('midi:status', function (st) {
      if (st) setMidiStatus(st);
    });
    return unsubMidi;
  }, []);

  var filteredHelp = HELP_TOPICS.filter(function (h) {
    var q = helpQuery.trim().toLowerCase();
    if (!q) return true;
    return h.title.toLowerCase().indexOf(q) !== -1 || h.body.toLowerCase().indexOf(q) !== -1;
  });

  function startOptionalAiStem() {
    var deck = engines.deck(aiTargetDeck);
    var buf = deck ? deck.getBuffer() : null;
    if (!buf) {
      setAiStatus('Mag-load muna ng track sa Deck ' + aiTargetDeck + '.');
      return;
    }
    if (!aiModelFile) {
      setAiStatus('Pumili muna ng open-source ONNX/TFJS model file mula sa iyong device.');
      return;
    }
    setAiStatus('Pinoproseso sa Web Worker...');
    setAiProgress(0);
    engines.stem.runOptionalAiStemSeparation(
      aiTargetDeck,
      buf,
      aiModelFile,
      function onProg(p) { setAiProgress(Math.round((p || 0) * 100)); },
      function onDone() {
        setAiProgress(100);
        setAiStatus('Tapos ang worker separation (RAM cache only; hindi naka-save sa storage).');
      },
      function onErr(msg) { setAiStatus(msg); }
    );
  }

  return (
    <div className="flex flex-col gap-3 text-xs">
      <div className="flex flex-wrap gap-1.5">
        {[
          { id: 'settings', label: 'Audio & Display Settings' },
          { id: 'ai', label: 'AI Stem (Optional)' },
          { id: 'midi', label: 'MIDI & Shortcuts' },
          { id: 'help', label: 'Help & Guide' }
        ].map(function (t) {
          return (
            <button
              key={t.id}
              type="button"
              onClick={function () { setTab(t.id); }}
              className={'tap-target px-3 rounded-lg border font-bold ' + (tab === t.id ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-djPanel border-djBorder text-slate-200')}
            >
              {t.label}
            </button>
          );
        })}
      </div>

      {tab === 'settings' ? (
        <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-3">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <label className="flex flex-col gap-1">
              <span className="font-bold text-slate-200">Scratch / Jog Sensitivity: {settings.scratchSensitivity.toFixed(1)}x</span>
              <input
                type="range" min={0.5} max={2.0} step={0.1}
                value={settings.scratchSensitivity}
                onChange={function (e) { onUpdateSetting('scratchSensitivity', parseFloat(e.target.value)); }}
                className="w-full h-11"
              />
            </label>

            <label className="flex flex-col gap-1">
              <span className="font-bold text-slate-200">Soundwave Visualizer Mode</span>
              <select
                value={settings.soundwaveMode}
                onChange={function (e) { onUpdateSetting('soundwaveMode', e.target.value); }}
                className="h-11 px-2.5 rounded bg-djBg border border-djBorder text-slate-100"
              >
                <option value="waveform">Waveform (Single-Path)</option>
                <option value="bars">Spectrum Bars (28 Bins)</option>
                <option value="off">Off</option>
              </select>
            </label>

            <label className="flex flex-col gap-1">
              <span className="font-bold text-slate-200">Key Notation</span>
              <select
                value={settings.keyNotation}
                onChange={function (e) { onUpdateSetting('keyNotation', e.target.value); }}
                className="h-11 px-2.5 rounded bg-djBg border border-djBorder text-slate-100"
              >
                <option value="camelot">Camelot (8A, 8B)</option>
                <option value="standard">Standard (A Min, C Maj)</option>
              </select>
            </label>

            <label className="flex flex-col gap-1">
              <span className="font-bold text-slate-200">Theme</span>
              <select
                value={settings.theme}
                onChange={function (e) { onUpdateSetting('theme', e.target.value); }}
                className="h-11 px-2.5 rounded bg-djBg border border-djBorder text-slate-100"
              >
                <option value="dark-neon">Dark Neon</option>
                <option value="light">Light Studio</option>
                <option value="minimal">Minimal</option>
              </select>
            </label>

            <label className="flex flex-col gap-1">
              <span className="font-bold text-slate-200">Audio Latency Hint (Next Restart)</span>
              <select
                value={settings.latencyHint}
                onChange={function (e) { onUpdateSetting('latencyHint', e.target.value); }}
                className="h-11 px-2.5 rounded bg-djBg border border-djBorder text-slate-100"
              >
                <option value="interactive">Interactive (Low Latency)</option>
                <option value="balanced">Balanced (Android 8 Safe)</option>
                <option value="playback">Playback (High Buffer)</option>
              </select>
            </label>

            <label className="flex flex-col gap-1">
              <span className="font-bold text-slate-200">Audio Output Device (setSinkId)</span>
              <select
                onChange={function (e) {
                  engines.audio.setOutputDevice(e.target.value).then(function (res) {
                    setOutputMsg(res.ok ? 'Napalitan ang output.' : res.message);
                  });
                }}
                className="h-11 px-2.5 rounded bg-djBg border border-djBorder text-slate-100"
              >
                <option value="">Default System Output</option>
                {outputDevices.map(function (d) {
                  return <option key={d.deviceId} value={d.deviceId}>{d.label || d.deviceId}</option>;
                })}
              </select>
              {outputMsg ? <span className="text-amber-300">{outputMsg}</span> : null}
            </label>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-djBorder">
            <div>
              <div className="font-bold text-amber-300">Low Performance Mode (Android 8 Oreo Saver)</div>
              <div className="text-slate-400">Pinapatay ang live soundwave at pinapababa ang visual load para iwas lag.</div>
            </div>
            <button
              type="button"
              onClick={function () { onUpdateSetting('lowPerformanceMode', !settings.lowPerformanceMode); }}
              className={'tap-target px-4 rounded-lg border font-bold ' + (settings.lowPerformanceMode ? 'bg-amber-500 text-slate-950 border-amber-300' : 'bg-slate-800 border-slate-700 text-slate-200')}
            >
              {settings.lowPerformanceMode ? 'ON' : 'OFF'}
            </button>
          </div>
        </div>
      ) : null}

      {tab === 'ai' ? (
        <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2.5">
          <div className="text-sm font-bold text-amber-300">OPSYONAL NA AI STEM SEPARATION (Desktop / High-RAM First)</div>
          <div className="text-slate-300 bg-slate-900 border border-amber-700 rounded-lg p-2.5">
            Paalala: Walang naka-bundle na AI model file sa app upang manatiling magaan at 100% offline. Maaaring hindi suportado o mabagal sa Android 8 phones na may mababang RAM (&lt;= 2GB).
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <select
              value={aiTargetDeck}
              onChange={function (e) { setAiTargetDeck(e.target.value); }}
              className="h-11 px-2.5 rounded bg-djBg border border-djBorder text-slate-100"
            >
              <option value="A">Deck A</option>
              <option value="B">Deck B</option>
              <option value="C">Deck C</option>
              <option value="D">Deck D</option>
            </select>
            <input
              ref={modelInputRef}
              type="file"
              accept=".onnx,.bin,.tflite,.json"
              className="hidden"
              onChange={function (e) {
                setAiModelFile(e.target.files && e.target.files[0] ? e.target.files[0] : null);
              }}
            />
            <button
              type="button"
              onClick={function () { if (modelInputRef.current) modelInputRef.current.click(); }}
              className="tap-target px-3 rounded-lg bg-slate-800 border border-slate-600 text-slate-100 font-semibold"
            >
              {aiModelFile ? ('Model: ' + aiModelFile.name) : 'Choose Model File (.onnx)'}
            </button>
            <button
              type="button"
              onClick={startOptionalAiStem}
              className="tap-target px-3 rounded-lg bg-cyan-500 text-slate-950 font-bold"
            >
              Start AI Worker
            </button>
            <button
              type="button"
              onClick={function () { engines.stem.cancelAiProcessing(); setAiStatus('Kinansela.'); }}
              className="tap-target px-3 rounded-lg bg-rose-700 text-white font-bold"
            >
              Cancel
            </button>
          </div>
          {aiProgress > 0 ? (
            <div className="w-full h-3 rounded bg-slate-800 overflow-hidden">
              <div className="h-full bg-cyan-400" style={{ width: aiProgress + '%' }}></div>
            </div>
          ) : null}
          {aiStatus ? <div className="text-amber-300">{aiStatus}</div> : null}
        </div>
      ) : null}

      {tab === 'midi' ? (
        <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2.5">
          <div className="font-bold text-cyan-300">WEB MIDI & KEYBOARD SHORTCUTS</div>
          {!midiStatus.supported ? (
            <div className="p-2.5 rounded bg-slate-900 border border-amber-700 text-amber-300">
              {midiStatus.message || 'Hindi suportado ang Web MIDI API sa Android 8 WebView na ito.'}
            </div>
          ) : (
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-emerald-300">Connected MIDI inputs: {midiStatus.connectedCount || 0}</span>
              <button type="button" onClick={function () { engines.midi.startLearn('deckA:play'); }} className="tap-target px-3 rounded bg-slate-800 border border-slate-600">Learn Deck A Play</button>
              <button type="button" onClick={function () { engines.midi.startLearn('deckB:play'); }} className="tap-target px-3 rounded bg-slate-800 border border-slate-600">Learn Deck B Play</button>
              <button type="button" onClick={function () { engines.midi.clearMappings(); }} className="tap-target px-3 rounded bg-rose-800 text-white">Clear MIDI</button>
            </div>
          )}
          <div className="bg-djCard border border-djBorder rounded-lg p-2.5 grid grid-cols-1 sm:grid-cols-2 gap-1.5 text-slate-300">
            <div><span className="text-cyan-300 font-bold">Q / W</span> — Deck A Play / Cue</div>
            <div><span className="text-pink-400 font-bold">O / P</span> — Deck B Play / Cue</div>
            <div><span className="text-cyan-300 font-bold">1–4</span> — Deck A Hot Cues 1–4</div>
            <div><span className="text-pink-400 font-bold">7–0</span> — Deck B Hot Cues 1–4</div>
            <div><span className="text-amber-300 font-bold">Left / Right Arrow</span> — Crossfader Nudge</div>
            <div><span className="text-emerald-300 font-bold">Space</span> — Tap BPM (Deck A)</div>
          </div>
        </div>
      ) : null}

      {tab === 'help' ? (
        <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2.5">
          <input
            type="text"
            value={helpQuery}
            onChange={function (e) { setHelpQuery(e.target.value); }}
            placeholder="Maghanap sa Help guide (stem, scratch, midi, battery...)"
            className="h-11 px-3 rounded bg-djBg border border-djBorder text-slate-100"
          />
          {filteredHelp.map(function (item, idx) {
            return (
              <div key={idx} className="p-2.5 rounded-lg bg-djCard border border-djBorder flex flex-col gap-1">
                <div className="font-bold text-cyan-300">{item.title}</div>
                <div className="text-slate-300 leading-relaxed">{item.body}</div>
              </div>
            );
          })}
        </div>
      ) : null}
    </div>
  );
}
