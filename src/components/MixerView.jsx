// BAGO: MixerView UI — 3-band EQ, kill switches, filter knob, meters, crossfader curves, auto-mix, metronome, mic, line input, at Master FX

import React, { useState, useEffect, useRef } from 'react';
import { FX_TYPES } from '../engines/FXEngine.js';

export default function MixerView(props) {
  var engines = props.engines;
  var decksMap = props.decksMap;
  var mixerState = props.mixerState;
  var activeDeckIds = props.activeDeckIds;

  var [masterFx, setMasterFx] = useState([]);
  var [micMsg, setMicMsg] = useState('');
  var masterMeterRef = useRef(null);
  var deckMeterRefs = useRef({});
  var masterWaveRef = useRef(null);

  useEffect(function () {
    engines.visual.registerMeter('master', masterMeterRef.current);
    engines.visual.registerSoundwave('master', masterWaveRef.current, '#00E5FF');
    setMasterFx(engines.fx.getMasterSlots());

    var unsubMfx = engines.eventBus.on('fx:masterChanged', function (p) {
      if (p && p.slots) setMasterFx(p.slots);
    });

    return function () {
      engines.visual.registerMeter('master', null);
      engines.visual.registerSoundwave('master', null);
      unsubMfx();
    };
  }, []);

  useEffect(function () {
    for (var i = 0; i < activeDeckIds.length; i++) {
      var id = activeDeckIds[i];
      if (deckMeterRefs.current[id]) {
        engines.visual.registerMeter(id, deckMeterRefs.current[id]);
      }
    }
  }, [activeDeckIds]);

  return (
    <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-3">
      {/* Master Meters + Global Volumes */}
      <div className="flex flex-wrap items-center justify-between gap-2 bg-djCard border border-djBorder rounded-lg p-2.5">
        <div className="flex items-center gap-2">
          <canvas ref={masterMeterRef} width={16} height={64} className="rounded border border-djBorder bg-djBg" />
          <div className="flex flex-col gap-1 text-xs">
            <span className="font-bold text-cyan-300">MASTER MIXER</span>
            <canvas ref={masterWaveRef} width={160} height={26} className="rounded border border-djBorder bg-djBg" />
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <label className="flex flex-col gap-0.5">
            <span className="text-slate-300">Master {(mixerState.masterVolume * 100).toFixed(0)}%</span>
            <input
              type="range" min={0} max={1} step={0.01}
              value={mixerState.masterVolume}
              onChange={function (e) { engines.mixer.setMasterVolume(parseFloat(e.target.value)); }}
              className="w-28 h-11"
            />
          </label>
          <label className="flex flex-col gap-0.5">
            <span className="text-slate-300">Booth {(mixerState.boothVolume * 100).toFixed(0)}%</span>
            <input
              type="range" min={0} max={1} step={0.01}
              value={mixerState.boothVolume}
              onChange={function (e) { engines.mixer.setBoothVolume(parseFloat(e.target.value)); }}
              className="w-24 h-11"
            />
          </label>
          <label className="flex flex-col gap-0.5">
            <span className="text-slate-300">HP Vol {(mixerState.headphoneVolume * 100).toFixed(0)}%</span>
            <input
              type="range" min={0} max={1} step={0.01}
              value={mixerState.headphoneVolume}
              onChange={function (e) { engines.mixer.setHeadphoneVolume(parseFloat(e.target.value)); }}
              className="w-24 h-11"
            />
          </label>
          <label className="flex flex-col gap-0.5">
            <span className="text-slate-300">Cue/Mst</span>
            <input
              type="range" min={0} max={1} step={0.01}
              value={mixerState.headphoneMix}
              onChange={function (e) { engines.mixer.setHeadphoneMix(parseFloat(e.target.value)); }}
              className="w-20 h-11"
            />
          </label>
        </div>

        <div className="flex flex-wrap gap-1.5 text-xs">
          <button
            type="button"
            onClick={function () { engines.mixer.setSplitCue(!mixerState.splitCue); }}
            className={'tap-target px-2.5 rounded border font-bold ' + (mixerState.splitCue ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 border-slate-700')}
          >
            Split Cue
          </button>
          <button
            type="button"
            onClick={function () { engines.mixer.setMasterMono(!mixerState.masterMono); }}
            className={'tap-target px-2.5 rounded border font-bold ' + (mixerState.masterMono ? 'bg-amber-500 text-slate-950 border-amber-300' : 'bg-slate-800 border-slate-700')}
          >
            {mixerState.masterMono ? 'MONO' : 'STEREO'}
          </button>
          <button
            type="button"
            onClick={function () {
              if (mixerState.metronomeEnabled) engines.mixer.stopMetronome();
              else engines.mixer.startMetronome(decksMap.A.bpm || decksMap.B.bpm || 120);
            }}
            className={'tap-target px-2.5 rounded border font-bold ' + (mixerState.metronomeEnabled ? 'bg-emerald-500 text-slate-950 border-emerald-300' : 'bg-slate-800 border-slate-700')}
          >
            Metronome
          </button>
        </div>
      </div>

      {/* Per-Channel EQ, Filter, Kill Switches, PFL & Faders */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-2">
        {activeDeckIds.map(function (id) {
          var st = decksMap[id];
          var dEng = engines.deck(id);
          var xfSide = mixerState.deckAssignments[id] || 'thru';
          return (
            <div key={id} className="bg-djCard border border-djBorder rounded-lg p-2 flex flex-col gap-1.5 text-xs">
              <div className="flex items-center justify-between">
                <span className="font-bold" style={{ color: st.color }}>CH {id}</span>
                <div className="flex items-center gap-1">
                  {['left', 'thru', 'right'].map(function (side) {
                    var label = side === 'left' ? 'X-L' : side === 'right' ? 'X-R' : 'THRU';
                    return (
                      <button
                        key={side}
                        type="button"
                        onClick={function () { engines.mixer.setDeckAssignment(id, side); }}
                        className={'tap-target px-1.5 rounded text-[10px] font-bold ' + (xfSide === side ? 'bg-cyan-500 text-slate-950' : 'bg-slate-800 text-slate-400')}
                      >
                        {label}
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* High / Mid / Low EQ + Kill */}
              {[
                { key: 'high', killKey: 'killHigh', label: 'HI' },
                { key: 'mid', killKey: 'killMid', label: 'MID' },
                { key: 'low', killKey: 'killLow', label: 'LOW' }
              ].map(function (band) {
                return (
                  <div key={band.key} className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={function () { dEng.toggleEqKill(band.killKey); }}
                      className={'tap-target px-1.5 rounded text-[10px] font-bold border ' + (st.eq[band.killKey] ? 'bg-rose-600 text-white border-rose-300' : 'bg-slate-800 text-slate-300 border-slate-700')}
                    >
                      {band.label}
                    </button>
                    <input
                      type="range" min={-12} max={12} step={0.5}
                      value={st.eq[band.key]}
                      onChange={function (e) { dEng.setEq(band.key, parseFloat(e.target.value)); }}
                      className="flex-1 h-11"
                    />
                  </div>
                );
              })}

              {/* Filter Sweep */}
              <div className="flex items-center gap-1">
                <span className="text-[10px] text-cyan-300 w-9">FILT</span>
                <input
                  type="range" min={0} max={1} step={0.01}
                  value={st.filterValue}
                  onChange={function (e) { dEng.setFilterKnob(parseFloat(e.target.value)); }}
                  className="flex-1 h-11"
                />
              </div>

              {/* Channel Fader + Meter + PFL */}
              <div className="flex items-center gap-2 pt-1">
                <canvas
                  ref={function (el) { deckMeterRefs.current[id] = el; }}
                  width={12}
                  height={56}
                  className="rounded border border-djBorder bg-djBg"
                />
                <div className="flex-1 flex flex-col gap-1">
                  <div className="flex items-center justify-between text-[11px]">
                    <span>Vol {(st.channelVolume * 100).toFixed(0)}%</span>
                    <button
                      type="button"
                      onClick={function () {
                        dEng.setPfl(!st.pflActive, st.pflPostFader);
                        setTimeout(function () { engines.mixer.refreshPflMonitor(); }, 10);
                      }}
                      className={'tap-target px-2 rounded border font-bold ' + (st.pflActive ? 'bg-amber-400 text-slate-950 border-amber-200' : 'bg-slate-800 text-slate-300 border-slate-700')}
                    >
                      PFL
                    </button>
                  </div>
                  <input
                    type="range" min={0} max={1} step={0.01}
                    value={st.channelVolume}
                    onChange={function (e) { dEng.setChannelVolume(parseFloat(e.target.value)); }}
                    className="w-full h-11"
                  />
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Crossfader & Curves & Auto-Mix */}
      <div className="bg-djCard border border-djBorder rounded-lg p-2.5 flex flex-col gap-2 text-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="font-bold text-slate-200">CROSSFADER</span>
          <div className="flex flex-wrap items-center gap-1">
            {['smooth', 'sharp', 'cut'].map(function (c) {
              return (
                <button
                  key={c}
                  type="button"
                  onClick={function () { engines.mixer.setCrossfaderCurve(c); }}
                  className={'tap-target px-2.5 rounded border font-semibold ' + (mixerState.crossfaderCurve === c ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 border-slate-700')}
                >
                  {c}
                </button>
              );
            })}
            <button
              type="button"
              onClick={function () { engines.mixer.setCrossfaderReverse(!mixerState.crossfaderReverse); }}
              className={'tap-target px-2.5 rounded border font-semibold ' + (mixerState.crossfaderReverse ? 'bg-pink-500 text-slate-950 border-pink-300' : 'bg-slate-800 border-slate-700')}
            >
              REV
            </button>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <span className="font-bold text-cyan-300">L</span>
          <input
            type="range" min={0} max={1} step={0.01}
            value={mixerState.crossfaderValue}
            onChange={function (e) { engines.mixer.setCrossfader(parseFloat(e.target.value)); }}
            className="flex-1 h-11"
          />
          <span className="font-bold text-pink-400">R</span>
        </div>

        {/* Auto-Mix Controls */}
        <div className="flex flex-wrap items-center gap-1.5 pt-1 border-t border-djBorder">
          <span className="text-slate-300 font-semibold">Auto-Mix:</span>
          {[8, 16, 32].map(function (b) {
            return (
              <button
                key={b}
                type="button"
                onClick={function () {
                  var fromD = mixerState.crossfaderValue < 0.5 ? 'A' : 'B';
                  var toD = fromD === 'A' ? 'B' : 'A';
                  engines.mixer.startAutoMix(fromD, toD, b);
                }}
                className="tap-target px-2.5 rounded bg-emerald-700 border border-emerald-400 text-white font-bold"
              >
                {b} Beats
              </button>
            );
          })}
          {mixerState.autoMixActive ? (
            <button
              type="button"
              onClick={function () { engines.mixer.stopAutoMix(); }}
              className="tap-target px-2.5 rounded bg-rose-600 text-white font-bold"
            >
              Stop Auto-Mix
            </button>
          ) : null}
        </div>
      </div>

      {/* Master FX Rack + Mic Talkover + Line Input */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-2 text-xs">
        <div className="bg-djCard border border-djBorder rounded-lg p-2.5 flex flex-col gap-1.5">
          <div className="font-bold text-cyan-300">MASTER FX RACK (Default OFF)</div>
          {masterFx.map(function (slot, idx) {
            return (
              <div key={idx} className="flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={function () { engines.fx.setMasterFxSlot(idx, { enabled: !slot.enabled }); }}
                  className={'tap-target px-2 rounded font-bold border ' + (slot.enabled ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 border-slate-700')}
                >
                  M{idx + 1}
                </button>
                <select
                  value={slot.type}
                  onChange={function (e) { engines.fx.setMasterFxSlot(idx, { type: e.target.value }); }}
                  className="h-11 px-2 rounded bg-djBg border border-djBorder text-slate-100"
                >
                  {FX_TYPES.map(function (ft) {
                    return <option key={ft} value={ft}>{ft}</option>;
                  })}
                </select>
                <input
                  type="range" min={0} max={1} step={0.02}
                  value={slot.wet}
                  onChange={function (e) { engines.fx.setMasterFxSlot(idx, { wet: parseFloat(e.target.value) }); }}
                  className="flex-1 h-11"
                />
              </div>
            );
          })}
        </div>

        <div className="bg-djCard border border-djBorder rounded-lg p-2.5 flex flex-col gap-2">
          <div className="font-bold text-slate-200">MIC & LINE INPUT</div>
          <div className="flex flex-wrap gap-1.5">
            <button
              type="button"
              onClick={function () {
                if (mixerState.micEnabled) {
                  engines.mixer.disableMic();
                } else {
                  engines.mixer.enableMic().then(function (res) {
                    if (res && !res.ok) setMicMsg(res.message);
                    else setMicMsg('');
                  });
                }
              }}
              className={'tap-target px-3 rounded border font-bold ' + (mixerState.micEnabled ? 'bg-emerald-500 text-slate-950 border-emerald-300' : 'bg-slate-800 border-slate-700')}
            >
              {mixerState.micEnabled ? 'Mic ON' : 'Mic OFF'}
            </button>
            <button
              type="button"
              onClick={function () { engines.mixer.setTalkover(!mixerState.micTalkover); }}
              className={'tap-target px-3 rounded border font-bold ' + (mixerState.micTalkover ? 'bg-amber-500 text-slate-950 border-amber-300' : 'bg-slate-800 border-slate-700')}
            >
              Talkover {mixerState.micTalkover ? 'ON' : 'OFF'}
            </button>
            <button
              type="button"
              onClick={function () {
                if (mixerState.lineEnabled) {
                  engines.mixer.disableLineInput();
                } else {
                  engines.mixer.enableLineInput().then(function (res) {
                    if (res && !res.ok) setMicMsg(res.message);
                    else setMicMsg('');
                  });
                }
              }}
              className={'tap-target px-3 rounded border font-bold ' + (mixerState.lineEnabled ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-slate-800 border-slate-700')}
            >
              {mixerState.lineEnabled ? 'Line IN ON' : 'Line IN OFF'}
            </button>
          </div>
          {micMsg ? <div className="text-[11px] text-amber-300">{micMsg}</div> : null}
        </div>
      </div>
    </div>
  );
}
