// BAGO: SamplerAndFxView — 32 empty pads (4x8) + 1-tap retro capture + hiwalay na Synth FX pads + WAV Recorder

import React, { useState, useEffect, useRef } from 'react';

export default function SamplerAndFxView(props) {
  var engines = props.engines;
  var [bank, setBank] = useState(0);
  var [pads, setPads] = useState(function () { return engines.sampler.getPadsSummary(); });
  var [selectedPad, setSelectedPad] = useState(0);
  var [recTarget, setRecTarget] = useState('master');
  var [recState, setRecState] = useState(function () { return engines.recording.getState(); });
  var [recError, setRecError] = useState('');
  var padFileInputRef = useRef(null);

  useEffect(function () {
    var unsubPads = engines.eventBus.on('sampler:padsUpdated', function (p) {
      if (p && p.pads) setPads(p.pads);
    });
    var unsubRec = engines.eventBus.on('recording:state', function (st) {
      if (st) setRecState(st);
    });
    var unsubRecErr = engines.eventBus.on('recording:error', function (e) {
      if (e && e.message) setRecError(e.message);
    });
    return function () {
      unsubPads();
      unsubRec();
      unsubRecErr();
    };
  }, []);

  var bankPads = pads.slice(bank * 8, bank * 8 + 8);
  var activePad = pads[selectedPad] || pads[0];

  return (
    <div className="flex flex-col gap-3">
      {/* 32-Pad Sampler (4 banks x 8 empty pads) */}
      <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2.5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <div className="text-sm font-bold text-cyan-300">SAMPLER (32 Pads — 4 Banks x 8, Max 8 Voices)</div>
            <div className="text-xs text-slate-400">Walang preloaded audio. Mag-load mula device o gamitin ang Retrospective Capture (3s RAM).</div>
          </div>
          <div className="flex items-center gap-1">
            {[0, 1, 2, 3].map(function (b) {
              return (
                <button
                  key={b}
                  type="button"
                  onClick={function () { setBank(b); setSelectedPad(b * 8); }}
                  className={'tap-target px-3 rounded-lg border text-xs font-bold ' + (bank === b ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 border-slate-700 text-slate-200')}
                >
                  Bank {b + 1}
                </button>
              );
            })}
          </div>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
          {bankPads.map(function (p) {
            var isSel = selectedPad === p.id;
            return (
              <div
                key={p.id}
                onDragOver={function (e) { e.preventDefault(); }}
                onDrop={function (e) {
                  e.preventDefault();
                  if (e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files[0]) {
                    engines.sampler.loadPadFile(p.id, e.dataTransfer.files[0]);
                  }
                }}
                className={
                  'rounded-lg border p-2 flex flex-col gap-1.5 ' +
                  (isSel ? 'border-cyan-400 bg-slate-900' : 'border-djBorder bg-djCard')
                }
              >
                <button
                  type="button"
                  onPointerDown={function () {
                    setSelectedPad(p.id);
                    if (p.hasAudio) engines.sampler.triggerPad(p.id, true);
                  }}
                  onPointerUp={function () {
                    if (p.hasAudio) engines.sampler.triggerPad(p.id, false);
                  }}
                  className={
                    'tap-target w-full rounded-lg border text-xs font-bold px-2 py-2 text-center truncate ' +
                    (p.hasAudio
                      ? 'bg-emerald-600 border-emerald-300 text-slate-950'
                      : 'bg-slate-800 border-slate-600 text-slate-300')
                  }
                >
                  Pad {p.slot + 1}: {p.name}
                </button>
                <div className="flex items-center justify-between gap-1 text-[10px]">
                  <span className="text-slate-400 uppercase">{p.mode}</span>
                  <button
                    type="button"
                    onClick={function () { engines.sampler.captureMasterToPad(p.id); }}
                    className="px-2 py-1 rounded bg-amber-600 text-slate-950 font-bold"
                  >
                    Retro Cap
                  </button>
                </div>
              </div>
            );
          })}
        </div>

        {/* Selected Pad Editor */}
        {activePad ? (
          <div className="bg-djCard border border-djBorder rounded-lg p-2.5 flex flex-wrap items-center gap-2 text-xs">
            <span className="font-bold text-slate-200">Pad {activePad.id + 1}:</span>
            <input
              ref={padFileInputRef}
              type="file"
              accept=".mp3,.wav,.ogg,.m4a,.aac,audio/*"
              className="hidden"
              onChange={function (e) {
                if (e.target.files && e.target.files[0]) {
                  engines.sampler.loadPadFile(activePad.id, e.target.files[0]);
                }
                e.target.value = '';
              }}
            />
            <button
              type="button"
              onClick={function () { if (padFileInputRef.current) padFileInputRef.current.click(); }}
              className="tap-target px-3 rounded bg-cyan-600 text-slate-950 font-bold"
            >
              Load Audio File
            </button>
            <button
              type="button"
              onClick={function () { engines.sampler.clearPad(activePad.id); }}
              className="tap-target px-3 rounded bg-rose-700 text-white font-bold"
            >
              Clear
            </button>
            <select
              value={activePad.mode}
              onChange={function (e) { engines.sampler.setPadConfig(activePad.id, { mode: e.target.value }); }}
              className="h-11 px-2 rounded bg-djBg border border-djBorder text-slate-100"
            >
              <option value="one-shot">One-Shot</option>
              <option value="loop">Loop</option>
              <option value="hold">Hold</option>
            </select>
            <label className="flex items-center gap-1">
              <span>Pitch {activePad.pitch.toFixed(2)}x</span>
              <input
                type="range" min={0.5} max={2.0} step={0.05}
                value={activePad.pitch}
                onChange={function (e) { engines.sampler.setPadConfig(activePad.id, { pitch: parseFloat(e.target.value) }); }}
                className="w-24 h-11"
              />
            </label>
            <label className="flex items-center gap-1">
              <span>Vol {(activePad.volume * 100).toFixed(0)}%</span>
              <input
                type="range" min={0} max={1.5} step={0.05}
                value={activePad.volume}
                onChange={function (e) { engines.sampler.setPadConfig(activePad.id, { volume: parseFloat(e.target.value) }); }}
                className="w-24 h-11"
              />
            </label>
          </div>
        ) : null}
      </div>

      {/* Separate Master Sound Effect Synth Pads (NO audio files!) */}
      <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2">
        <div className="text-sm font-bold text-pink-400">MASTER SOUND EFFECT PADS (Web Audio Synth — Zero Audio Files)</div>
        <div className="grid grid-cols-2 sm:grid-cols-5 gap-2">
          {[
            { id: 'airhorn', label: 'Air Horn' },
            { id: 'siren', label: 'Siren' },
            { id: 'riser', label: 'Riser' },
            { id: 'impact', label: 'Impact' },
            { id: 'scratch', label: 'Vinyl Scratch' }
          ].map(function (fx) {
            return (
              <button
                key={fx.id}
                type="button"
                onClick={function () { engines.sampler.triggerSynthFx(fx.id); }}
                className="tap-target rounded-lg bg-pink-600 hover:bg-pink-500 border border-pink-300 text-white font-bold text-xs px-3 py-2"
              >
                {fx.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Master & Per-Deck WAV Recording */}
      <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-wrap items-center justify-between gap-2 text-xs">
        <div className="flex flex-col gap-0.5">
          <div className="text-sm font-bold text-rose-400">SESSION & PER-DECK RECORDER (WAV)</div>
          <div className="text-slate-400">
            Status: {recState.isRecording ? ('Recording ' + recState.target + ' — ' + recState.elapsedSeconds + 's') : 'Handa mag-record'}
          </div>
          {recError ? <div className="text-amber-300">{recError}</div> : null}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <select
            value={recTarget}
            disabled={recState.isRecording}
            onChange={function (e) { setRecTarget(e.target.value); }}
            className="h-11 px-2.5 rounded bg-djBg border border-djBorder text-slate-100"
          >
            <option value="master">Master Mix</option>
            <option value="A">Deck A Only</option>
            <option value="B">Deck B Only</option>
            <option value="C">Deck C Only</option>
            <option value="D">Deck D Only</option>
          </select>

          {!recState.isRecording ? (
            <button
              type="button"
              onClick={function () { setRecError(''); engines.recording.startRecording(recTarget); }}
              className="tap-target px-4 rounded-lg bg-rose-600 border border-rose-300 text-white font-bold"
            >
              REC Start
            </button>
          ) : (
            <button
              type="button"
              onClick={function () { engines.recording.stopRecording(true); }}
              className="tap-target px-4 rounded-lg bg-slate-200 text-slate-950 font-bold"
            >
              STOP & Save WAV
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
