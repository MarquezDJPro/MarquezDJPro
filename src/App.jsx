// BAGO: Pangunahing React UI shell na nag-uugnay sa lahat ng hiwalay na pure-JS engines ng Marquez DJ Pro

import React, { useState, useEffect, useRef } from 'react';
import { createEventBus } from './engines/EventBus.js';
import { createStorageEngine } from './engines/StorageEngine.js';
import { createAudioEngine } from './engines/AudioEngine.js';
import { createStemEngine } from './engines/StemEngine.js';
import { createScratchEngine } from './engines/ScratchEngine.js';
import { createFXEngine } from './engines/FXEngine.js';
import { createDeckEngine } from './engines/DeckEngine.js';
import { createMixerEngine } from './engines/MixerEngine.js';
import { createAnalysisEngine } from './engines/AnalysisEngine.js';
import { createLoopEngine } from './engines/LoopEngine.js';
import { createCueEngine } from './engines/CueEngine.js';
import { createVisualEngine } from './engines/VisualEngine.js';
import { createSamplerEngine } from './engines/SamplerEngine.js';
import { createRecordingEngine } from './engines/RecordingEngine.js';
import { createMIDIEngine } from './engines/MIDIEngine.js';
import { createSessionEngine } from './engines/SessionEngine.js';

import DeckView from './components/DeckView.jsx';
import MixerView from './components/MixerView.jsx';
import SamplerAndFxView from './components/SamplerAndFxView.jsx';
import LibrarySessionView from './components/LibrarySessionView.jsx';
import SettingsHelpModal from './components/SettingsHelpModal.jsx';

function buildEngineBundle() {
  var eventBus = createEventBus();
  var storage = createStorageEngine();
  var audio = createAudioEngine(eventBus);
  var stem = createStemEngine(audio, eventBus);
  var scratch = createScratchEngine(audio, storage, eventBus);
  var fx = createFXEngine(audio, storage, eventBus);

  var decks = {
    A: createDeckEngine('A', audio, stem, fx, scratch, eventBus),
    B: createDeckEngine('B', audio, stem, fx, scratch, eventBus),
    C: createDeckEngine('C', audio, stem, fx, scratch, eventBus),
    D: createDeckEngine('D', audio, stem, fx, scratch, eventBus)
  };

  var mixer = createMixerEngine(audio, decks, eventBus);
  var analysis = createAnalysisEngine(eventBus);
  var loop = createLoopEngine(decks, eventBus);
  var cue = createCueEngine(decks, storage, eventBus);
  var visual = createVisualEngine(audio, decks, loop, cue, scratch, eventBus);
  var sampler = createSamplerEngine(audio, eventBus);
  var recording = createRecordingEngine(audio, decks, eventBus);
  var midi = createMIDIEngine(storage, eventBus);
  var session = createSessionEngine(storage, mixer, eventBus);

  return {
    eventBus: eventBus,
    storage: storage,
    audio: audio,
    stem: stem,
    scratch: scratch,
    fx: fx,
    decks: decks,
    deck: function (id) { return decks[id]; },
    mixer: mixer,
    analysis: analysis,
    loop: loop,
    cue: cue,
    visual: visual,
    sampler: sampler,
    recording: recording,
    midi: midi,
    session: session
  };
}

export default function App() {
  var bundleRef = useRef(null);
  if (!bundleRef.current) {
    bundleRef.current = buildEngineBundle();
  }
  var engines = bundleRef.current;

  var [activeTab, setActiveTab] = useState('decks'); // 'decks' | 'sampler' | 'library' | 'settings'
  var [audioReadyOverlay, setAudioReadyOverlay] = useState(true);
  var [deckCOn, setDeckCOn] = useState(false);
  var [deckDOn, setDeckDOn] = useState(false);

  var [settings, setSettings] = useState(function () {
    return engines.storage.getJson('app_settings', {
      scratchSensitivity: 1.0,
      soundwaveMode: 'waveform',
      keyNotation: 'camelot',
      theme: 'dark-neon',
      latencyHint: 'balanced',
      lowPerformanceMode: false
    });
  });

  var [decksMap, setDecksMap] = useState(function () {
    return {
      A: engines.decks.A.getState(),
      B: engines.decks.B.getState(),
      C: engines.decks.C.getState(),
      D: engines.decks.D.getState()
    };
  });

  var [mixerState, setMixerState] = useState(function () {
    return engines.mixer.getState();
  });

  var [visualConfig, setVisualConfig] = useState(function () {
    return engines.visual.getVisualConfig();
  });

  useEffect(function () {
    engines.storage.init();
    engines.audio.init({ latencyHint: settings.latencyHint });
    engines.stem.init();
    engines.scratch.init();
    engines.fx.init();
    engines.decks.A.init();
    engines.decks.B.init();
    engines.decks.C.init();
    engines.decks.D.init();
    engines.mixer.init();
    engines.analysis.init();
    engines.loop.init();
    engines.cue.init();
    engines.visual.init();
    engines.visual.setSoundwaveMode(settings.soundwaveMode);
    engines.visual.setLowPerformanceMode(settings.lowPerformanceMode);
    engines.scratch.setSensitivity(settings.scratchSensitivity);
    engines.sampler.init();
    engines.recording.init();
    engines.session.init();

    engines.midi.init(function handleMidiAction(action) {
      if (action === 'deckA:play') {
        engines.decks.A.getState().isPlaying ? engines.decks.A.pause() : engines.decks.A.play();
      } else if (action === 'deckB:play') {
        engines.decks.B.getState().isPlaying ? engines.decks.B.pause() : engines.decks.B.play();
      }
    });

    var unsubDeck = engines.eventBus.on('deck:state', function (st) {
      if (!st || !st.deckId) return;
      setDecksMap(function (prev) {
        var next = Object.assign({}, prev);
        next[st.deckId] = st;
        return next;
      });
    });

    var unsubMixer = engines.eventBus.on('mixer:state', function (st) {
      if (st) setMixerState(st);
    });

    var unsubAudio = engines.eventBus.on('audio:state', function (st) {
      if (st && st.state === 'running') {
        setAudioReadyOverlay(false);
      }
    });

    var unsubVis1 = engines.eventBus.on('visual:modeChanged', function () {
      setVisualConfig(engines.visual.getVisualConfig());
    });
    var unsubVis2 = engines.eventBus.on('visual:lowPerfChanged', function () {
      setVisualConfig(engines.visual.getVisualConfig());
    });

    function onKeyDown(ev) {
      var tag = ev.target && ev.target.tagName ? ev.target.tagName.toUpperCase() : '';
      if (tag === 'INPUT' || tag === 'SELECT' || tag === 'TEXTAREA') return;

      var k = ev.key ? ev.key.toLowerCase() : '';
      if (k === 'q') {
        engines.decks.A.getState().isPlaying ? engines.decks.A.pause() : engines.decks.A.play();
      } else if (k === 'w') {
        engines.decks.A.cueTap();
      } else if (k === 'o') {
        engines.decks.B.getState().isPlaying ? engines.decks.B.pause() : engines.decks.B.play();
      } else if (k === 'p') {
        engines.decks.B.cueTap();
      } else if (k === '1' || k === '2' || k === '3' || k === '4') {
        engines.cue.triggerOrSetCue('A', parseInt(k, 10) - 1);
      } else if (k === '7' || k === '8' || k === '9' || k === '0') {
        var idxB = k === '0' ? 3 : parseInt(k, 10) - 7;
        engines.cue.triggerOrSetCue('B', idxB);
      } else if (ev.key === 'ArrowLeft') {
        engines.mixer.setCrossfader(engines.mixer.getState().crossfaderValue - 0.08);
      } else if (ev.key === 'ArrowRight') {
        engines.mixer.setCrossfader(engines.mixer.getState().crossfaderValue + 0.08);
      } else if (ev.key === ' ') {
        ev.preventDefault();
        var bpm = engines.analysis.tapTempo('A');
        if (bpm > 0) engines.decks.A.setManualBpm(bpm);
      }
    }

    if (typeof window !== 'undefined') {
      window.addEventListener('keydown', onKeyDown);
    }

    return function () {
      unsubDeck();
      unsubMixer();
      unsubAudio();
      unsubVis1();
      unsubVis2();
      if (typeof window !== 'undefined') {
        window.removeEventListener('keydown', onKeyDown);
      }
      engines.midi.destroy();
      engines.recording.destroy();
      engines.sampler.destroy();
      engines.visual.destroy();
      engines.cue.destroy();
      engines.loop.destroy();
      engines.analysis.destroy();
      engines.mixer.destroy();
      engines.decks.A.destroy();
      engines.decks.B.destroy();
      engines.decks.C.destroy();
      engines.decks.D.destroy();
      engines.fx.destroy();
      engines.scratch.destroy();
      engines.stem.destroy();
      engines.audio.destroy();
      engines.session.destroy();
      engines.storage.destroy();
    };
  }, []);

  function startAudioTap() {
    engines.audio.resumeIfNeeded().then(function () {
      engines.sampler.init();
      setAudioReadyOverlay(false);
    });
  }

  function handleLoadFileToDeck(deckId, file) {
    startAudioTap();
    var deck = engines.deck(deckId);
    if (!deck) return;
    deck.loadFile(file, function onDecoded(decodedBuffer, st) {
      engines.cue.loadCuesForDeck(deckId);
      engines.analysis.analyzeBuffer(deckId, file.name, decodedBuffer, function (res) {
        deck.setAnalysisResult(res);
        engines.visual.setDeckPeaks(deckId, res.overviewPeaks, res.detailedPeaks);
        engines.session.updateTrackAnalysis('', st.title, st.artist, st.duration, res);
        engines.session.markRecentlyPlayed('', deckId, st.title, st.artist, res.bpm);
        engines.session.saveAutosave({
          lastUpdated: Date.now(),
          deckA: engines.decks.A.getState().title,
          deckB: engines.decks.B.getState().title
        });
      });
    });
  }

  function handleSyncDeck(targetDeckId) {
    var masterDeckId = targetDeckId === 'A' ? 'B' : 'A';
    var masterSt = decksMap[masterDeckId];
    if (!masterSt || !masterSt.bpm) return;
    var masterCur = engines.deck(masterDeckId).getCurrentTimeSeconds();
    var masterBeatLen = 60 / masterSt.bpm;
    var masterPhase = masterCur % masterBeatLen;
    engines.deck(targetDeckId).syncToMaster(masterSt.bpm, masterPhase);
  }

  function handleUpdateSetting(key, value) {
    var next = Object.assign({}, settings);
    next[key] = value;
    setSettings(next);
    engines.storage.setJson('app_settings', next);

    if (key === 'scratchSensitivity') {
      engines.scratch.setSensitivity(value);
    } else if (key === 'soundwaveMode') {
      engines.visual.setSoundwaveMode(value);
    } else if (key === 'lowPerformanceMode') {
      engines.visual.setLowPerformanceMode(value);
    } else if (key === 'keyNotation') {
      engines.analysis.setKeyNotation(value);
    }
  }

  var activeDeckIds = ['A', 'B'];
  if (deckCOn) activeDeckIds.push('C');
  if (deckDOn) activeDeckIds.push('D');

  var rootBgClass = settings.theme === 'light'
    ? 'bg-slate-100 text-slate-900'
    : (settings.theme === 'minimal' ? 'bg-zinc-950 text-zinc-100' : 'bg-djBg text-slate-100');

  return (
    <div className={'w-full h-full flex flex-col overflow-hidden ' + rootBgClass}>
      {/* Tap-to-Start Audio Unlock Overlay */}
      {audioReadyOverlay ? (
        <div className="bg-cyan-950 border-b border-cyan-400 px-3 py-2 flex flex-wrap items-center justify-between gap-2 z-30">
          <div className="text-xs font-semibold text-cyan-100">
            I-tap para i-start ang Web Audio Engine sa Android 8 WebView (100% Offline, Libre, Walang Ads).
          </div>
          <button
            type="button"
            onClick={startAudioTap}
            className="tap-target px-4 rounded-lg bg-cyan-400 text-slate-950 font-extrabold text-xs"
          >
            Tap to Start Audio
          </button>
        </div>
      ) : null}

      {/* Top App Header */}
      <header className="bg-djPanel border-b border-djBorder px-3 py-2 flex flex-wrap items-center justify-between gap-2 flex-shrink-0">
        <div className="flex items-center gap-2">
          <span className="header-glow-text font-extrabold text-base tracking-wide">Marquez DJ Pro</span>
          <span className="text-[11px] px-2 py-0.5 rounded bg-slate-900 border border-slate-700 text-slate-300">
            Android 8 Offline
          </span>
        </div>

        <div className="flex flex-wrap items-center gap-1.5 text-xs">
          <button
            type="button"
            onClick={function () {
              var next = !deckCOn;
              setDeckCOn(next);
              engines.decks.C.setEnabled(next);
            }}
            className={'tap-target px-2.5 rounded-lg border font-bold ' + (deckCOn ? 'bg-amber-500 text-slate-950 border-amber-300' : 'bg-slate-900 border-djBorder text-slate-300')}
          >
            Deck C {deckCOn ? 'ON' : 'OFF'}
          </button>
          <button
            type="button"
            onClick={function () {
              var next = !deckDOn;
              setDeckDOn(next);
              engines.decks.D.setEnabled(next);
            }}
            className={'tap-target px-2.5 rounded-lg border font-bold ' + (deckDOn ? 'bg-lime-500 text-slate-950 border-lime-300' : 'bg-slate-900 border-djBorder text-slate-300')}
          >
            Deck D {deckDOn ? 'ON' : 'OFF'}
          </button>
        </div>
      </header>

      {/* Scrollable Workspace Content */}
      <main className="flex-1 overflow-y-auto p-3 flex flex-col gap-3">
        {activeTab === 'decks' ? (
          <div className="flex flex-col gap-3">
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-3">
              {activeDeckIds.map(function (id) {
                return (
                  <DeckView
                    key={id}
                    deckId={id}
                    engines={engines}
                    deckState={decksMap[id]}
                    visualConfig={visualConfig}
                    keyNotation={settings.keyNotation}
                    onLoadFileToDeck={handleLoadFileToDeck}
                    onSyncDeck={handleSyncDeck}
                  />
                );
              })}
            </div>
            <MixerView
              engines={engines}
              decksMap={decksMap}
              mixerState={mixerState}
              activeDeckIds={activeDeckIds}
            />
          </div>
        ) : null}

        {activeTab === 'sampler' ? (
          <SamplerAndFxView engines={engines} />
        ) : null}

        {activeTab === 'library' ? (
          <LibrarySessionView
            engines={engines}
            decksMap={decksMap}
            keyNotation={settings.keyNotation}
            onLoadFileToDeck={handleLoadFileToDeck}
          />
        ) : null}

        {activeTab === 'settings' ? (
          <SettingsHelpModal
            engines={engines}
            settings={settings}
            onUpdateSetting={handleUpdateSetting}
          />
        ) : null}
      </main>

      {/* Bottom Primary Navigation Tabs (44x44+ tap targets, no overlap) */}
      <nav className="bg-djPanel border-t border-djBorder px-2 py-1.5 grid grid-cols-4 gap-1.5 flex-shrink-0">
        {[
          { id: 'decks', label: 'Decks & Mixer' },
          { id: 'sampler', label: 'Sampler & REC' },
          { id: 'library', label: 'Library' },
          { id: 'settings', label: 'Settings & Help' }
        ].map(function (tab) {
          var active = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={function () { setActiveTab(tab.id); }}
              className={
                'tap-target rounded-lg text-xs font-bold border px-2 ' +
                (active
                  ? 'bg-cyan-500 text-slate-950 border-cyan-300'
                  : 'bg-djCard text-slate-200 border-djBorder')
              }
            >
              {tab.label}
            </button>
          );
        })}
      </nav>
    </div>
  );
}
