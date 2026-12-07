// BAGO: LibrarySessionView — track library metadata, search/sort/filter, playlists/crates/setlists, LRC loader, Camelot guide, at exports

import React, { useState, useEffect, useRef } from 'react';
import { parseLrcText } from '../engines/SessionEngine.js';

export default function LibrarySessionView(props) {
  var engines = props.engines;
  var decksMap = props.decksMap;
  var keyNotation = props.keyNotation;

  var [sessionState, setSessionState] = useState(function () { return engines.session.getState(); });
  var [search, setSearch] = useState('');
  var [sortBy, setSortBy] = useState('dateAdded');
  var [minBpmFilter, setMinBpmFilter] = useState('');
  var [maxBpmFilter, setMaxBpmFilter] = useState('');
  var [viewTab, setViewTab] = useState('all'); // 'all' | 'recent' | 'playlists' | 'camelot' | 'recap'
  var [selectedPlId, setSelectedPlId] = useState('');
  var [newPlName, setNewPlName] = useState('');
  var [newPlType, setNewPlType] = useState('playlist');

  var folderInputRef = useRef(null);
  var multiFileInputRef = useRef(null);
  var lrcInputRef = useRef(null);
  var jsonImportRef = useRef(null);
  var [lrcTargetDeck, setLrcTargetDeck] = useState('A');

  useEffect(function () {
    var unsub = engines.eventBus.on('session:updated', function (st) {
      if (st) setSessionState(st);
    });
    return unsub;
  }, []);

  var dupMap = engines.session.findDuplicates();
  var tracks = sessionState.tracks || [];

  var visibleTracks = tracks.filter(function (t) {
    if (viewTab === 'recent') {
      return sessionState.recentIds.indexOf(t.id) !== -1;
    }
    if (viewTab === 'playlists' && selectedPlId) {
      var foundPl = null;
      for (var i = 0; i < sessionState.playlists.length; i++) {
        if (sessionState.playlists[i].id === selectedPlId) {
          foundPl = sessionState.playlists[i];
          break;
        }
      }
      if (foundPl && foundPl.trackIds.indexOf(t.id) === -1) return false;
    }
    var q = search.trim().toLowerCase();
    if (q) {
      var hay = (t.title + ' ' + t.artist + ' ' + t.genre + ' ' + t.musicalKey).toLowerCase();
      if (hay.indexOf(q) === -1) return false;
    }
    var minB = parseFloat(minBpmFilter);
    var maxB = parseFloat(maxBpmFilter);
    if (!isNaN(minB) && t.bpm && t.bpm < minB) return false;
    if (!isNaN(maxB) && t.bpm && t.bpm > maxB) return false;
    return true;
  });

  visibleTracks.sort(function (a, b) {
    if (sortBy === 'bpm') return (b.bpm || 0) - (a.bpm || 0);
    if (sortBy === 'duration') return (b.duration || 0) - (a.duration || 0);
    if (sortBy === 'title') return String(a.title || '').localeCompare(String(b.title || ''));
    if (sortBy === 'artist') return String(a.artist || '').localeCompare(String(b.artist || ''));
    if (sortBy === 'key') return String(a.musicalKey || '').localeCompare(String(b.musicalKey || ''));
    return (b.dateAdded || 0) - (a.dateAdded || 0);
  });

  var refDeck = decksMap.A.bpm > 0 ? decksMap.A : decksMap.B;
  var suggestions = engines.session.getSmartSuggestions(refDeck.bpm, refDeck.musicalKey);

  // Compute setlist summary totals
  var totalDurSec = 0;
  var bpmMin = 999;
  var bpmMax = 0;
  for (var k = 0; k < visibleTracks.length; k++) {
    totalDurSec += visibleTracks[k].duration || 0;
    if (visibleTracks[k].bpm > 0) {
      if (visibleTracks[k].bpm < bpmMin) bpmMin = visibleTracks[k].bpm;
      if (visibleTracks[k].bpm > bpmMax) bpmMax = visibleTracks[k].bpm;
    }
  }

  return (
    <div className="flex flex-col gap-3 text-xs">
      {/* Scanner & Export Bar */}
      <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-1.5">
          <input
            ref={multiFileInputRef}
            type="file"
            multiple
            accept=".mp3,.wav,.ogg,.m4a,.aac,audio/*"
            className="hidden"
            onChange={function (e) { engines.session.addFilesToLibrary(e.target.files, 'Device'); e.target.value = ''; }}
          />
          <input
            ref={folderInputRef}
            type="file"
            webkitdirectory=""
            multiple
            className="hidden"
            onChange={function (e) { engines.session.addFilesToLibrary(e.target.files, 'Folder'); e.target.value = ''; }}
          />
          <button
            type="button"
            onClick={function () { if (multiFileInputRef.current) multiFileInputRef.current.click(); }}
            className="tap-target px-3 rounded-lg bg-cyan-500 text-slate-950 font-bold"
          >
            + Add Tracks
          </button>
          <button
            type="button"
            onClick={function () { if (folderInputRef.current) folderInputRef.current.click(); }}
            className="tap-target px-3 rounded-lg bg-slate-800 border border-slate-600 text-slate-100 font-semibold"
          >
            Scan Folder
          </button>

          {/* .LRC Lyrics Loader */}
          <input
            ref={lrcInputRef}
            type="file"
            accept=".lrc,.txt"
            className="hidden"
            onChange={function (e) {
              var f = e.target.files && e.target.files[0];
              if (f) {
                var r = new FileReader();
                r.onload = function () {
                  engines.deck(lrcTargetDeck).setLrcLines(parseLrcText(r.result));
                };
                r.readAsText(f);
              }
              e.target.value = '';
            }}
          />
          <select
            value={lrcTargetDeck}
            onChange={function (e) { setLrcTargetDeck(e.target.value); }}
            className="h-11 px-2 rounded bg-djBg border border-djBorder text-slate-100"
          >
            <option value="A">LRC Deck A</option>
            <option value="B">LRC Deck B</option>
            <option value="C">LRC Deck C</option>
            <option value="D">LRC Deck D</option>
          </select>
          <button
            type="button"
            onClick={function () { if (lrcInputRef.current) lrcInputRef.current.click(); }}
            className="tap-target px-2.5 rounded-lg bg-slate-800 border border-slate-600 text-amber-300 font-semibold"
          >
            Load .LRC
          </button>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <button type="button" onClick={function () { engines.session.exportM3U(selectedPlId); }} className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700">Export M3U</button>
          <button type="button" onClick={function () { engines.session.exportLibraryJson(); }} className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700">Backup JSON</button>
          <input
            ref={jsonImportRef}
            type="file"
            accept=".json"
            className="hidden"
            onChange={function (e) {
              var f = e.target.files && e.target.files[0];
              if (f) {
                var r = new FileReader();
                r.onload = function () { engines.session.importLibraryJson(r.result); };
                r.readAsText(f);
              }
              e.target.value = '';
            }}
          />
          <button type="button" onClick={function () { if (jsonImportRef.current) jsonImportRef.current.click(); }} className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700">Restore JSON</button>
          <button type="button" onClick={function () { engines.session.exportTracklistTxt(); }} className="tap-target px-2.5 rounded bg-emerald-700 text-white font-bold">Tracklist .TXT</button>
        </div>
      </div>

      {/* View Sub-Tabs */}
      <div className="flex flex-wrap gap-1.5">
        {[
          { id: 'all', label: 'All Tracks (' + tracks.length + ')' },
          { id: 'recent', label: 'Recently Played' },
          { id: 'playlists', label: 'Playlists & Crates' },
          { id: 'camelot', label: 'Camelot Wheel Guide' },
          { id: 'recap', label: 'Session Recap (' + sessionState.sessionLog.length + ')' }
        ].map(function (t) {
          return (
            <button
              key={t.id}
              type="button"
              onClick={function () { setViewTab(t.id); }}
              className={'tap-target px-3 rounded-lg border font-bold ' + (viewTab === t.id ? 'bg-cyan-500 text-slate-950 border-cyan-300' : 'bg-djPanel border-djBorder text-slate-200')}
            >
              {t.label}
            </button>
          );
        })}
      </div>

      {viewTab === 'camelot' ? (
        <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2">
          <div className="font-bold text-cyan-300">CAMELOT HARMONIC MIXING GUIDE</div>
          <div className="text-slate-400">
            Para sa smooth harmonic transition, pumili ng kaparehong Camelot number (±1 o parehong number A↔B). Halimbawa para sa {refDeck.musicalKey || '8A'}:
            {' '}
            <span className="text-emerald-300 font-bold">
              {engines.mixer.getCompatibleCamelotKeys(refDeck.musicalKey || '8A').join(', ')}
            </span>
          </div>
          <div className="grid grid-cols-6 sm:grid-cols-12 gap-1.5 pt-1">
            {engines.mixer.getCamelotWheel().map(function (ck) {
              var compat = engines.mixer.getCompatibleCamelotKeys(refDeck.musicalKey || '8A').indexOf(ck) !== -1;
              return (
                <div
                  key={ck}
                  className={'p-2 rounded text-center font-bold border ' + (compat ? 'bg-emerald-600 text-slate-950 border-emerald-300' : 'bg-djCard text-slate-300 border-djBorder')}
                >
                  {ck}
                </div>
              );
            })}
          </div>
          <div className="font-bold text-slate-200 pt-2">Smart Suggestions ({suggestions.length}):</div>
          <div className="flex flex-wrap gap-1.5">
            {suggestions.map(function (s) {
              return (
                <button
                  key={s.id}
                  type="button"
                  onClick={function () {
                    var f = engines.session.getFileForTrack(s.id);
                    if (f) props.onLoadFileToDeck('B', f);
                  }}
                  className="tap-target px-2.5 rounded bg-slate-800 border border-slate-700 text-left"
                >
                  {s.title} ({s.bpm || '--'} / {s.musicalKey})
                </button>
              );
            })}
          </div>
        </div>
      ) : null}

      {viewTab === 'recap' ? (
        <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2">
          <div className="font-bold text-cyan-300">SESSION RECAP TIMELINE</div>
          {sessionState.sessionLog.length === 0 ? (
            <div className="text-slate-400">Wala pang na-record na track transition sa session na ito.</div>
          ) : (
            sessionState.sessionLog.map(function (item, idx) {
              return (
                <div key={idx} className="p-2 rounded bg-djCard border border-djBorder flex justify-between">
                  <span>[{item.timestamp}] Deck {item.deckId}: {item.artist} - {item.title}</span>
                  <span className="text-cyan-300">{item.bpm || '--'} BPM</span>
                </div>
              );
            })
          )}
        </div>
      ) : null}

      {viewTab === 'playlists' ? (
        <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2">
          <div className="flex flex-wrap items-center gap-1.5">
            <input
              type="text"
              value={newPlName}
              onChange={function (e) { setNewPlName(e.target.value); }}
              placeholder="Bagong playlist/crate..."
              className="h-11 px-2.5 rounded bg-djBg border border-djBorder text-slate-100"
            />
            <select
              value={newPlType}
              onChange={function (e) { setNewPlType(e.target.value); }}
              className="h-11 px-2 rounded bg-djBg border border-djBorder text-slate-100"
            >
              <option value="playlist">Playlist</option>
              <option value="crate">Crate</option>
              <option value="setlist">Setlist</option>
            </select>
            <button
              type="button"
              onClick={function () {
                if (newPlName.trim()) {
                  var created = engines.session.createPlaylist(newPlName.trim(), newPlType);
                  setSelectedPlId(created);
                  setNewPlName('');
                }
              }}
              className="tap-target px-3 rounded bg-cyan-500 text-slate-950 font-bold"
            >
              Create
            </button>
          </div>
          <div className="flex flex-wrap gap-1.5">
            {sessionState.playlists.map(function (pl) {
              return (
                <div key={pl.id} className="flex items-center gap-1">
                  <button
                    type="button"
                    onClick={function () { setSelectedPlId(pl.id); }}
                    className={'tap-target px-3 rounded border font-semibold ' + (selectedPlId === pl.id ? 'bg-pink-500 text-slate-950 border-pink-300' : 'bg-slate-800 border-slate-700')}
                  >
                    [{pl.type}] {pl.name} ({pl.trackIds.length})
                  </button>
                  <button
                    type="button"
                    onClick={function () { engines.session.deletePlaylist(pl.id); if (selectedPlId === pl.id) setSelectedPlId(''); }}
                    className="tap-target px-2 rounded bg-rose-900 text-rose-200"
                  >
                    ×
                  </button>
                </div>
              );
            })}
          </div>
        </div>
      ) : null}

      {/* Track Table & Filters */}
      {viewTab === 'all' || viewTab === 'recent' || viewTab === 'playlists' ? (
        <div className="bg-djPanel border border-djBorder rounded-xl p-3 flex flex-col gap-2">
          <div className="flex flex-wrap items-center gap-1.5">
            <input
              type="text"
              value={search}
              onChange={function (e) { setSearch(e.target.value); }}
              placeholder="Hanapin title, artist, key..."
              className="flex-1 min-w-[150px] h-11 px-3 rounded bg-djBg border border-djBorder text-slate-100"
            />
            <input
              type="number"
              value={minBpmFilter}
              onChange={function (e) { setMinBpmFilter(e.target.value); }}
              placeholder="Min BPM"
              className="w-24 h-11 px-2 rounded bg-djBg border border-djBorder text-slate-100"
            />
            <input
              type="number"
              value={maxBpmFilter}
              onChange={function (e) { setMaxBpmFilter(e.target.value); }}
              placeholder="Max BPM"
              className="w-24 h-11 px-2 rounded bg-djBg border border-djBorder text-slate-100"
            />
            <select
              value={sortBy}
              onChange={function (e) { setSortBy(e.target.value); }}
              className="h-11 px-2 rounded bg-djBg border border-djBorder text-slate-100"
            >
              <option value="dateAdded">Sort: Added</option>
              <option value="title">Sort: Title</option>
              <option value="artist">Sort: Artist</option>
              <option value="bpm">Sort: BPM</option>
              <option value="key">Sort: Key</option>
              <option value="duration">Sort: Duration</option>
            </select>
          </div>

          <div className="text-[11px] text-slate-400 flex flex-wrap justify-between">
            <span>Setlist Total: {Math.floor(totalDurSec / 60)}m {totalDurSec % 60}s</span>
            <span>BPM Range: {bpmMax > 0 ? (bpmMin.toFixed(0) + '–' + bpmMax.toFixed(0)) : '--'}</span>
          </div>

          <div className="max-h-72 overflow-y-auto flex flex-col gap-1.5">
            {visibleTracks.length === 0 ? (
              <div className="p-4 text-center text-slate-400 bg-djCard rounded-lg border border-djBorder">
                Walang track sa library. I-click ang "+ Add Tracks" o "Scan Folder" para pumili ng audio mula sa device.
              </div>
            ) : (
              visibleTracks.map(function (t) {
                var fileObj = engines.session.getFileForTrack(t.id);
                var isDup = !!dupMap[t.id];
                return (
                  <div
                    key={t.id}
                    onDoubleClick={function () { if (fileObj) props.onLoadFileToDeck('A', fileObj); }}
                    className="p-2 rounded-lg bg-djCard border border-djBorder flex flex-wrap items-center justify-between gap-2"
                  >
                    <div className="min-w-0 flex-1">
                      <div className="font-bold text-slate-100 truncate">
                        {t.title} {isDup ? <span className="text-amber-300">[DUP]</span> : null}
                      </div>
                      <div className="text-[11px] text-slate-400 truncate">
                        {t.artist} | {t.bpm ? t.bpm + ' BPM' : '-- BPM'} | {t.musicalKey || '--'} | {t.duration ? t.duration + 's' : '--'} | {fileObj ? 'Ready' : 'Re-pick file needed'}
                      </div>
                    </div>
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        disabled={!fileObj}
                        onClick={function () { if (fileObj) props.onLoadFileToDeck('A', fileObj); }}
                        className={'tap-target px-2.5 rounded font-bold ' + (fileObj ? 'bg-cyan-500 text-slate-950' : 'bg-slate-800 text-slate-500')}
                      >
                        Load A
                      </button>
                      <button
                        type="button"
                        disabled={!fileObj}
                        onClick={function () { if (fileObj) props.onLoadFileToDeck('B', fileObj); }}
                        className={'tap-target px-2.5 rounded font-bold ' + (fileObj ? 'bg-pink-500 text-slate-950' : 'bg-slate-800 text-slate-500')}
                      >
                        Load B
                      </button>
                      {selectedPlId ? (
                        <button
                          type="button"
                          onClick={function () { engines.session.addTrackToPlaylist(selectedPlId, t.id); }}
                          className="tap-target px-2 rounded bg-slate-800 border border-slate-600"
                        >
                          +List
                        </button>
                      ) : null}
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>
      ) : null}
    </div>
  );
}
