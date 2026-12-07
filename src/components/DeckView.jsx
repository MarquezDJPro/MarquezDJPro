// BAGO: DeckView UI — malinaw na vinyl platter, RGB waveforms, transport, stems (labeled approximate), cues, loops, at per-deck FX

import React, { useState, useEffect, useRef } from 'react';
import { FX_TYPES } from '../engines/FXEngine.js';

export default function DeckView(props) {
  var deckId = props.deckId;
  var engines = props.engines;
  var deckState = props.deckState;
  var visualConfig = props.visualConfig;
  var keyNotation = props.keyNotation;

  var [subPanel, setSubPanel] = useState('cues'); // 'cues' | 'loops' | 'stems' | 'fx'
  var [zoom, setZoom] = useState(1);
  var [manualBpmEdit, setManualBpmEdit] = useState(false);
  var [manualBpmVal, setManualBpmVal] = useState('');
  var [reverseNotice, setReverseNotice] = useState(false);
  var [stemState, setStemState] = useState({ bass: false, drums: false, centerCut: false, isMonoTrack: false });
  var [cues, setCues] = useState([]);
  var [quantize, setQuantize] = useState(true);
  var [loopState, setLoopState] = useState({ active: false, beats: 4, slipEnabled: false });
  var [fxSlots, setFxSlots] = useState([]);

  var platterElRef = useRef(null);
  var overviewRef = useRef(null);
  var detailRef = useRef(null);
  var soundwaveRef = useRef(null);
  var timeRef = useRef(null);
  var lyricRef = useRef(null);
  var fileInputRef = useRef(null);
  var pinchStartDistRef = useRef(0);
  var longPressTimerRef = useRef(null);

  useEffect(function () {
    engines.visual.registerPlatter(deckId, platterElRef.current);
    engines.visual.registerWaveforms(deckId, overviewRef.current, detailRef.current);
    engines.visual.registerSoundwave(deckId, soundwaveRef.current, deckState.color);
    engines.visual.registerTimeDisplay(deckId, timeRef.current, lyricRef.current);

    setCues(engines.cue.getDeckCues(deckId));
    setQuantize(engines.cue.getQuantize());
    setLoopState(engines.loop.getLoopState(deckId));
    setFxSlots(engines.fx.getDeckSlots(deckId));

    var unsubRev = engines.eventBus.on('scratch:reverseFallback', function (p) {
      if (p && p.deckId === deckId) {
        setReverseNotice(!!p.active);
      }
    });
    var unsubStem = engines.eventBus.on('stem:togglesChanged', function (p) {
      if (p && p.deckId === deckId) {
        setStemState({
          bass: p.toggles.bass,
          drums: p.toggles.drums,
          centerCut: p.toggles.centerCut,
          isMonoTrack: p.isMonoTrack
        });
      }
    });
    var unsubMono = engines.eventBus.on('stem:monoDetected', function (p) {
      if (p && p.deckId === deckId) {
        setStemState(function (prev) {
          return Object.assign({}, prev, { isMonoTrack: !!p.isMono });
        });
      }
    });
    var unsubCue = engines.eventBus.on('cue:updated', function (p) {
      if (p && p.deckId === deckId) {
        setCues(p.cues);
        setQuantize(p.quantize);
      }
    });
    var unsubQ = engines.eventBus.on('cue:quantizeChanged', function (p) {
      if (p) setQuantize(!!p.quantize);
    });
    var unsubLoop = engines.eventBus.on('loop:changed', function (p) {
      if (p && p.deckId === deckId) setLoopState(p.loop);
    });
    var unsubFx = engines.eventBus.on('fx:deckChanged', function (p) {
      if (p && p.deckId === deckId) setFxSlots(p.slots);
    });

    return function () {
      engines.visual.registerPlatter(deckId, null);
      engines.visual.registerWaveforms(deckId, null, null);
      engines.visual.registerSoundwave(deckId, null);
      engines.visual.registerTimeDisplay(deckId, null, null);
      unsubRev();
      unsubStem();
      unsubMono();
      unsubCue();
      unsubQ();
      unsubLoop();
      unsubFx();
    };
  }, [deckId, deckState.color]);

  function handleFilePicked(files) {
    if (!files || !files[0]) return;
    engines.session.addFilesToLibrary(files, 'Deck ' + deckId);
    props.onLoadFileToDeck(deckId, files[0]);
  }

  function handleDrop(ev) {
    ev.preventDefault();
    if (ev.dataTransfer && ev.dataTransfer.files && ev.dataTransfer.files.length > 0) {
      handleFilePicked(ev.dataTransfer.files);
    }
  }

  function handleOverviewSeek(ev) {
    if (!deckState.duration || !overviewRef.current) return;
    var rect = overviewRef.current.getBoundingClientRect();
    var ratio = Math.max(0, Math.min(1, (ev.clientX - rect.left) / Math.max(1, rect.width)));
    engines.deck(deckId).seek(ratio * deckState.duration);
  }

  function handleWaveformTouchStart(ev) {
    if (ev.touches && ev.touches.length === 2) {
      var dx = ev.touches[0].clientX - ev.touches[1].clientX;
      var dy = ev.touches[0].clientY - ev.touches[1].clientY;
      var dist = Math.sqrt(dx * dx + dy * dy);
      if (dist < 140) {
        // Two-finger tap -> toggle 4-beat loop
        engines.loop.triggerBeatLoop(deckId, 4);
      } else {
        pinchStartDistRef.current = dist;
      }
    }
  }

  function handleWaveformTouchMove(ev) {
    if (ev.touches && ev.touches.length === 2 && pinchStartDistRef.current > 0) {
      var dx = ev.touches[0].clientX - ev.touches[1].clientX;
      var dy = ev.touches[0].clientY - ev.touches[1].clientY;
      var dist = Math.sqrt(dx * dx + dy * dy);
      var ratio = dist / pinchStartDistRef.current;
      if (ratio > 1.2) {
        var nextIn = Math.min(8, zoom + 1);
        setZoom(nextIn);
        engines.visual.setDeckZoom(deckId, nextIn);
        pinchStartDistRef.current = dist;
      } else if (ratio < 0.8) {
        var nextOut = Math.max(1, zoom - 1);
        setZoom(nextOut);
        engines.visual.setDeckZoom(deckId, nextOut);
        pinchStartDistRef.current = dist;
      }
    }
  }

  function startCuePadPress(idx) {
    if (longPressTimerRef.current) clearTimeout(longPressTimerRef.current);
    var deleted = false;
    longPressTimerRef.current = setTimeout(function () {
      deleted = true;
      engines.cue.deleteCue(deckId, idx);
    }, 650);
    return function release() {
      if (longPressTimerRef.current) {
        clearTimeout(longPressTimerRef.current);
        longPressTimerRef.current = null;
      }
      if (!deleted) {
        engines.cue.triggerOrSetCue(deckId, idx);
      }
    };
  }

  var deckEngine = engines.deck(deckId);
  var displayKey = keyNotation === 'standard' && deckState.standardKey
    ? deckState.standardKey
    : (deckState.musicalKey || '--');

  return (
    <div
      onDragOver={function (e) { e.preventDefault(); }}
      onDrop={handleDrop}
      className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2.5"
      style={{ borderTopWidth: '3px', borderTopColor: deckState.color }}
    >
      {/* Header Row */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2.5 min-w-0 flex-1">
          <div
            className="w-12 h-12 rounded-lg bg-djCard border border-djBorder flex items-center justify-center overflow-hidden flex-shrink-0"
            style={{ borderColor: deckState.color }}
          >
            {deckState.artworkUrl ? (
              <img src={deckState.artworkUrl} alt="Track cover" className="w-12 h-12 object-cover" />
            ) : (
              <span className="font-bold text-lg" style={{ color: deckState.color }}>{deckId}</span>
            )}
          </div>
          <div className="min-w-0 flex-1">
            <div className="text-sm font-bold text-slate-100 truncate">
              {deckState.title || ('Deck ' + deckId + ' — Pumili ng track')}
            </div>
            <div className="text-xs text-slate-400 truncate">
              {deckState.artist || 'Walang naka-load na track'}
            </div>
            <div ref={lyricRef} className="text-xs text-amber-300 truncate h-4"></div>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <input
            ref={fileInputRef}
            type="file"
            accept=".mp3,.wav,.ogg,.m4a,.aac,audio/*"
            className="hidden"
            onChange={function (e) { handleFilePicked(e.target.files); e.target.value = ''; }}
          />
          <button
            type="button"
            onClick={function () { if (fileInputRef.current) fileInputRef.current.click(); }}
            className="tap-target px-3 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 border border-slate-600 text-xs font-semibold text-slate-100"
          >
            Load
          </button>
          <div className="px-2 py-1 rounded bg-djCard border border-djBorder text-center">
            <div className="text-xs font-mono font-bold text-cyan-300">
              {deckState.bpm ? deckState.bpm.toFixed(1) : '--'} BPM
            </div>
            <div className="text-[10px] text-slate-400">
              {displayKey} | E:{deckState.energy || '-'}/10
            </div>
          </div>
          <div ref={timeRef} className="px-2 py-1 rounded bg-djCard border border-djBorder text-xs font-mono text-slate-200">
            00:00 / 00:00
          </div>
        </div>
      </div>

      {/* BPM & Beat Offset Controls */}
      <div className="flex flex-wrap items-center gap-1.5 text-xs">
        <button
          type="button"
          onClick={function () {
            var tapped = engines.analysis.tapTempo(deckId);
            if (tapped > 0) deckEngine.setManualBpm(tapped);
          }}
          className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700 text-slate-200 font-semibold"
        >
          Tap BPM
        </button>
        <button
          type="button"
          onClick={function () { deckEngine.setManualBpm(engines.analysis.adjustBpmMultiplier(deckState.bpm || 120, 0.5)); }}
          className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700 text-slate-200"
        >
          ÷2
        </button>
        <button
          type="button"
          onClick={function () { deckEngine.setManualBpm(engines.analysis.adjustBpmMultiplier(deckState.bpm || 120, 2)); }}
          className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700 text-slate-200"
        >
          ×2
        </button>
        {manualBpmEdit ? (
          <div className="flex items-center gap-1">
            <input
              type="number"
              value={manualBpmVal}
              onChange={function (e) { setManualBpmVal(e.target.value); }}
              className="w-20 h-11 px-2 rounded bg-djBg border border-cyan-500 text-slate-100"
              placeholder="128"
            />
            <button
              type="button"
              onClick={function () { deckEngine.setManualBpm(manualBpmVal); setManualBpmEdit(false); }}
              className="tap-target px-2.5 rounded bg-cyan-600 text-slate-950 font-bold"
            >
              OK
            </button>
          </div>
        ) : (
          <button
            type="button"
            onClick={function () { setManualBpmVal(String(deckState.bpm || 120)); setManualBpmEdit(true); }}
            className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700 text-slate-300"
          >
            Edit BPM
          </button>
        )}
        <span className="px-2 py-1 rounded bg-slate-900 text-slate-400">
          Offset: {deckState.beatOffsetMs || 0}ms
        </span>
        <span className="px-2 py-1 rounded bg-slate-900 text-amber-300" title="Hindi gumagana sa lumang Android 8 WebView">
          Key Lock: Off (Android 8)
        </span>
      </div>

      {/* Waveforms (Overview + Zoomable Detail + Live Soundwave) */}
      <div className="flex flex-col gap-1.5">
        <canvas
          ref={overviewRef}
          width={560}
          height={34}
          onClick={handleOverviewSeek}
          onDoubleClick={function () { deckEngine.cueTap(); }}
          className="w-full h-9 rounded border border-djBorder bg-djBg cursor-pointer"
        />
        <div className="flex items-center gap-1.5">
          <canvas
            ref={detailRef}
            width={480}
            height={52}
            onTouchStart={handleWaveformTouchStart}
            onTouchMove={handleWaveformTouchMove}
            className="flex-1 h-14 rounded border border-djBorder bg-djBg"
          />
          <div className="flex flex-col gap-1">
            <button
              type="button"
              onClick={function () {
                var z = Math.min(8, zoom + 1);
                setZoom(z);
                engines.visual.setDeckZoom(deckId, z);
              }}
              className="tap-target px-2 rounded bg-slate-800 border border-slate-700 text-xs font-bold"
            >
              Z+
            </button>
            <button
              type="button"
              onClick={function () {
                var z = Math.max(1, zoom - 1);
                setZoom(z);
                engines.visual.setDeckZoom(deckId, z);
              }}
              className="tap-target px-2 rounded bg-slate-800 border border-slate-700 text-xs font-bold"
            >
              Z-
            </button>
          </div>
        </div>
        <div className="relative">
          <canvas
            ref={soundwaveRef}
            width={520}
            height={28}
            className="w-full h-7 rounded border border-djBorder bg-djBg"
          />
          {visualConfig.lowPerformanceMode ? (
            <div className="absolute inset-0 flex items-center justify-center text-[11px] text-amber-300 bg-djBg">
              Soundwave naka-off dahil sa Low Performance Mode
            </div>
          ) : null}
        </div>
      </div>

      {/* Platter + Transport + Pitch Section */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        {/* Vinyl Platter (Large touch scratch area) */}
        <div className="flex flex-col items-center gap-1">
          <div
            onPointerDown={function (e) { engines.scratch.handlePointerDown(deckId, e); }}
            onPointerMove={function (e) { engines.scratch.handlePointerMove(deckId, e); }}
            onPointerUp={function (e) { engines.scratch.handlePointerUpOrCancel(deckId, e); }}
            onPointerCancel={function (e) { engines.scratch.handlePointerUpOrCancel(deckId, e); }}
            className="w-40 h-40 rounded-full border-4 flex items-center justify-center bg-slate-950 select-none touch-none relative"
            style={{ borderColor: deckState.color }}
          >
            <div
              ref={platterElRef}
              className="platter-spin w-36 h-36 rounded-full border border-slate-700 bg-slate-900 flex items-center justify-center relative"
            >
              <div className="w-28 h-28 rounded-full border border-slate-800 flex items-center justify-center">
                <div
                  className="w-16 h-16 rounded-full overflow-hidden border-2 flex items-center justify-center bg-slate-950"
                  style={{ borderColor: deckState.color }}
                >
                  {deckState.artworkUrl ? (
                    <img src={deckState.artworkUrl} alt="Center label" className="w-16 h-16 object-cover pointer-events-none" />
                  ) : (
                    <span className="font-extrabold text-lg" style={{ color: deckState.color }}>{deckId}</span>
                  )}
                </div>
              </div>
              {/* Platter rotation indicator dot */}
              <div className="w-2.5 h-2.5 rounded-full bg-white absolute top-2 left-1/2 -ml-1"></div>
            </div>
          </div>
          {reverseNotice ? (
            <div className="text-[11px] text-amber-300 text-center max-w-[170px]">
              Reverse playback hindi suportado sa WebView; paused habang pabalik.
            </div>
          ) : (
            <div className="text-[11px] text-slate-400">I-drag para mag-scratch</div>
          )}
        </div>

        {/* Transport & Pitch Controls */}
        <div className="flex-1 min-w-[210px] flex flex-col gap-2">
          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={function () { deckState.isPlaying ? deckEngine.pause() : deckEngine.play(); }}
              className={
                'tap-target rounded-lg font-bold text-sm border ' +
                (deckState.isPlaying
                  ? 'bg-emerald-500 text-slate-950 border-emerald-300'
                  : 'bg-slate-800 text-slate-100 border-slate-600')
              }
            >
              {deckState.isPlaying ? 'PAUSE' : 'PLAY'}
            </button>
            <button
              type="button"
              onPointerDown={function () { deckEngine.cueHold(true); }}
              onPointerUp={function () { deckEngine.cueHold(false); }}
              onPointerLeave={function () { deckEngine.cueHold(false); }}
              onClick={function () { deckEngine.cueTap(); }}
              className="tap-target rounded-lg font-bold text-sm bg-amber-500 text-slate-950 border border-amber-300"
            >
              CUE
            </button>
            <button
              type="button"
              onClick={function () { deckEngine.stop(); }}
              className="tap-target rounded-lg font-semibold text-xs bg-slate-800 border border-slate-700 text-slate-200"
            >
              STOP
            </button>
            <button
              type="button"
              onClick={function () { props.onSyncDeck(deckId); }}
              className="tap-target rounded-lg font-bold text-xs bg-cyan-600 text-slate-950 border border-cyan-300"
            >
              SYNC
            </button>
          </div>

          {/* Pitch slider & Bend */}
          <div className="bg-djCard border border-djBorder rounded-lg p-2 flex flex-col gap-1.5">
            <div className="flex items-center justify-between text-xs">
              <span className="text-slate-300">Pitch: {deckState.pitchPercent.toFixed(1)}%</span>
              <div className="flex items-center gap-1">
                {[8, 16, 50].map(function (r) {
                  return (
                    <button
                      key={r}
                      type="button"
                      onClick={function () { deckEngine.setPitchRange(r); }}
                      className={
                        'tap-target px-2 rounded text-[11px] font-bold ' +
                        (deckState.pitchRangePercent === r ? 'bg-cyan-500 text-slate-950' : 'bg-slate-800 text-slate-300')
                      }
                    >
                      ±{r}%
                    </button>
                  );
                })}
              </div>
            </div>
            <input
              type="range"
              min={-deckState.pitchRangePercent}
              max={deckState.pitchRangePercent}
              step={0.1}
              value={deckState.pitchPercent}
              onChange={function (e) { deckEngine.setPitchPercent(parseFloat(e.target.value)); }}
              className="w-full h-11"
            />
            <div className="grid grid-cols-3 gap-1.5">
              <button
                type="button"
                onPointerDown={function () { deckEngine.pitchBend(-1, true); }}
                onPointerUp={function () { deckEngine.pitchBend(-1, false); }}
                onPointerLeave={function () { deckEngine.pitchBend(-1, false); }}
                className="tap-target rounded bg-slate-800 border border-slate-700 text-xs font-bold"
              >
                Bend -
              </button>
              <button
                type="button"
                onClick={function () { deckEngine.resetPitch(); }}
                className="tap-target rounded bg-slate-800 border border-slate-700 text-xs font-semibold"
              >
                0%
              </button>
              <button
                type="button"
                onPointerDown={function () { deckEngine.pitchBend(1, true); }}
                onPointerUp={function () { deckEngine.pitchBend(1, false); }}
                onPointerLeave={function () { deckEngine.pitchBend(1, false); }}
                className="tap-target rounded bg-slate-800 border border-slate-700 text-xs font-bold"
              >
                Bend +
              </button>
            </div>
          </div>

          {/* Gain knob / slider */}
          <div className="flex items-center gap-2 text-xs bg-djCard border border-djBorder rounded-lg px-2 py-1">
            <span className="text-slate-300 w-16">Gain {(deckState.manualGain * 100).toFixed(0)}%</span>
            <input
              type="range"
              min={0}
              max={1.5}
              step={0.02}
              value={deckState.manualGain}
              onChange={function (e) { deckEngine.setManualGain(parseFloat(e.target.value)); }}
              className="flex-1 h-11"
            />
          </div>
        </div>
      </div>

      {/* Sub-panel Switcher (Zero overlap) */}
      <div className="grid grid-cols-4 gap-1.5 pt-1 border-t border-djBorder">
        {[
          { id: 'cues', label: 'Hot Cues' },
          { id: 'loops', label: 'Loops' },
          { id: 'stems', label: 'Stems*' },
          { id: 'fx', label: 'Deck FX' }
        ].map(function (t) {
          var active = subPanel === t.id;
          return (
            <button
              key={t.id}
              type="button"
              onClick={function () { setSubPanel(t.id); }}
              className={
                'tap-target rounded-lg text-xs font-bold border ' +
                (active
                  ? 'bg-cyan-500 text-slate-950 border-cyan-300'
                  : 'bg-slate-900 text-slate-300 border-djBorder')
              }
            >
              {t.label}
            </button>
          );
        })}
      </div>

      {/* Hot Cues Panel */}
      {subPanel === 'cues' ? (
        <div className="flex flex-col gap-2">
          <div className="flex items-center justify-between text-xs">
            <span className="text-slate-400">Tap: Set/Jump | Hold: Delete</span>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={function () { engines.cue.setQuantize(!quantize); }}
                className={
                  'tap-target px-2.5 rounded border font-semibold ' +
                  (quantize ? 'bg-cyan-600 text-slate-950 border-cyan-300' : 'bg-slate-800 text-slate-300 border-slate-700')
                }
              >
                Quantize: {quantize ? 'ON' : 'OFF'}
              </button>
              <button
                type="button"
                onClick={function () { engines.cue.undo(deckId); }}
                className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700 text-slate-200"
              >
                Undo
              </button>
            </div>
          </div>
          <div className="grid grid-cols-4 gap-1.5">
            {cues.map(function (c, idx) {
              var hasTime = typeof c.timeSec === 'number';
              var relFn = null;
              return (
                <button
                  key={idx}
                  type="button"
                  onPointerDown={function () { relFn = startCuePadPress(idx); }}
                  onPointerUp={function () { if (relFn) relFn(); }}
                  className="tap-target rounded-lg border text-xs font-bold flex flex-col items-center justify-center p-1"
                  style={{
                    borderColor: c.color,
                    backgroundColor: hasTime ? c.color : '#111622',
                    color: hasTime ? '#090B10' : '#E2E8F0'
                  }}
                >
                  <span>C{idx + 1}</span>
                  <span className="text-[10px]">{hasTime ? c.timeSec.toFixed(1) + 's' : 'Empty'}</span>
                </button>
              );
            })}
          </div>
        </div>
      ) : null}

      {/* Loops / Roll / Stutter / Censor Panel */}
      {subPanel === 'loops' ? (
        <div className="flex flex-col gap-2 text-xs">
          <div className="grid grid-cols-5 gap-1.5">
            <button type="button" onClick={function () { engines.loop.setLoopIn(deckId); }} className="tap-target rounded bg-slate-800 border border-slate-700 font-bold">IN</button>
            <button type="button" onClick={function () { engines.loop.setLoopOut(deckId); }} className="tap-target rounded bg-slate-800 border border-slate-700 font-bold">OUT</button>
            <button
              type="button"
              onClick={function () { engines.loop.toggleLoop(deckId); }}
              className={'tap-target rounded border font-bold ' + (loopState.active ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 border-slate-700')}
            >
              {loopState.active ? 'EXIT' : 'LOOP'}
            </button>
            <button type="button" onClick={function () { engines.loop.scaleLoop(deckId, 0.5); }} className="tap-target rounded bg-slate-800 border border-slate-700 font-bold">1/2x</button>
            <button type="button" onClick={function () { engines.loop.scaleLoop(deckId, 2); }} className="tap-target rounded bg-slate-800 border border-slate-700 font-bold">2x</button>
          </div>

          <div className="grid grid-cols-5 gap-1.5">
            {[1, 2, 4, 8, 16].map(function (b) {
              return (
                <button
                  key={b}
                  type="button"
                  onClick={function () { engines.loop.triggerBeatLoop(deckId, b); }}
                  className="tap-target rounded bg-slate-900 border border-slate-700 font-semibold text-cyan-300"
                >
                  {b}B
                </button>
              );
            })}
          </div>

          <div className="grid grid-cols-4 gap-1.5">
            <button type="button" onClick={function () { engines.loop.beatJump(deckId, -4); }} className="tap-target rounded bg-slate-800 border border-slate-700">Jump -4</button>
            <button type="button" onClick={function () { engines.loop.beatJump(deckId, -1); }} className="tap-target rounded bg-slate-800 border border-slate-700">Jump -1</button>
            <button type="button" onClick={function () { engines.loop.beatJump(deckId, 1); }} className="tap-target rounded bg-slate-800 border border-slate-700">Jump +1</button>
            <button type="button" onClick={function () { engines.loop.beatJump(deckId, 4); }} className="tap-target rounded bg-slate-800 border border-slate-700">Jump +4</button>
          </div>

          <div className="grid grid-cols-4 gap-1.5">
            <button
              type="button"
              onPointerDown={function () { engines.loop.holdLoopRoll(deckId, 0.5, true); }}
              onPointerUp={function () { engines.loop.holdLoopRoll(deckId, 0.5, false); }}
              onPointerLeave={function () { engines.loop.holdLoopRoll(deckId, 0.5, false); }}
              className="tap-target rounded bg-indigo-700 border border-indigo-400 font-bold text-white"
            >
              Roll 1/2
            </button>
            <button
              type="button"
              onPointerDown={function () { engines.loop.holdStutter(deckId, 0.25, true); }}
              onPointerUp={function () { engines.loop.holdStutter(deckId, 0.25, false); }}
              onPointerLeave={function () { engines.loop.holdStutter(deckId, 0.25, false); }}
              className="tap-target rounded bg-purple-700 border border-purple-400 font-bold text-white"
            >
              Stutter 1/4
            </button>
            <button
              type="button"
              onPointerDown={function () { engines.loop.holdCensor(deckId, true); }}
              onPointerUp={function () { engines.loop.holdCensor(deckId, false); }}
              onPointerLeave={function () { engines.loop.holdCensor(deckId, false); }}
              className="tap-target rounded bg-rose-700 border border-rose-400 font-bold text-white"
            >
              Censor
            </button>
            <button
              type="button"
              onClick={function () { engines.loop.setSlipMode(deckId, !loopState.slipEnabled); }}
              className={'tap-target rounded border font-bold ' + (loopState.slipEnabled ? 'bg-amber-500 text-slate-950 border-amber-300' : 'bg-slate-800 border-slate-700')}
            >
              Slip {loopState.slipEnabled ? 'ON' : 'OFF'}
            </button>
          </div>
        </div>
      ) : null}

      {/* Approximate Stem Reduction Panel */}
      {subPanel === 'stems' ? (
        <div className="flex flex-col gap-2 text-xs">
          <div className="text-[11px] text-amber-300 bg-slate-900 border border-amber-700 rounded p-2">
            Approximate stem reduction (hindi AI / hindi isolated vocal). Ang Center Cut (L-R) ay nag-aalis ng lahat ng nakasentrong tunog (vocal, kick, bass, snare) kaya maaaring bumaba ang volume.
          </div>
          {stemState.isMonoTrack ? (
            <div className="text-[11px] text-rose-300 bg-rose-950 border border-rose-700 rounded p-2">
              Babala: Mono ang track na ito — hindi gagana ang Center Cut (L at R magkapareho).
            </div>
          ) : null}
          <div className="grid grid-cols-3 gap-2">
            <button
              type="button"
              onClick={function () { engines.stem.setRealtimeStemToggle(deckId, 'bass', !stemState.bass); }}
              className={'tap-target rounded-lg border font-bold ' + (stemState.bass ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 text-slate-200 border-slate-700')}
            >
              Bass (Approx)
            </button>
            <button
              type="button"
              onClick={function () { engines.stem.setRealtimeStemToggle(deckId, 'drums', !stemState.drums); }}
              className={'tap-target rounded-lg border font-bold ' + (stemState.drums ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 text-slate-200 border-slate-700')}
            >
              Drums (Approx)
            </button>
            <button
              type="button"
              disabled={stemState.isMonoTrack}
              onClick={function () { engines.stem.setRealtimeStemToggle(deckId, 'centerCut', !stemState.centerCut); }}
              className={
                'tap-target rounded-lg border font-bold ' +
                (stemState.isMonoTrack
                  ? 'bg-slate-900 text-slate-600 border-slate-800'
                  : (stemState.centerCut ? 'bg-pink-500 text-slate-950 border-pink-300' : 'bg-slate-800 text-slate-200 border-slate-700'))
              }
            >
              Center Cut
            </button>
          </div>
        </div>
      ) : null}

      {/* Per-Deck 3-Slot FX Rack */}
      {subPanel === 'fx' ? (
        <div className="flex flex-col gap-2 text-xs">
          {fxSlots.map(function (slot, idx) {
            return (
              <div key={idx} className="flex flex-wrap items-center gap-1.5 bg-djCard border border-djBorder rounded-lg p-1.5">
                <button
                  type="button"
                  onClick={function () { engines.fx.setDeckFxSlot(deckId, idx, { enabled: !slot.enabled }); }}
                  className={'tap-target px-2.5 rounded font-bold border ' + (slot.enabled ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 text-slate-300 border-slate-700')}
                >
                  FX{idx + 1} {slot.enabled ? 'ON' : 'OFF'}
                </button>
                <select
                  value={slot.type}
                  onChange={function (e) { engines.fx.setDeckFxSlot(deckId, idx, { type: e.target.value }); }}
                  className="h-11 px-2 rounded bg-djBg border border-djBorder text-slate-100"
                >
                  {FX_TYPES.map(function (ft) {
                    return <option key={ft} value={ft}>{ft}</option>;
                  })}
                </select>
                <input
                  type="range"
                  min={0}
                  max={1}
                  step={0.02}
                  value={slot.wet}
                  onChange={function (e) { engines.fx.setDeckFxSlot(deckId, idx, { wet: parseFloat(e.target.value) }); }}
                  className="flex-1 min-w-[80px] h-11"
                />
                {idx > 0 ? (
                  <button
                    type="button"
                    onClick={function () { engines.fx.reorderDeckFxSlots(deckId, idx, idx - 1); }}
                    className="tap-target px-2 rounded bg-slate-800 border border-slate-700"
                  >
                    ↑
                  </button>
                ) : null}
              </div>
            );
          })}
        </div>
      ) : null}
    </div>
  );
}
