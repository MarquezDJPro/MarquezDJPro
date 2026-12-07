// BAGO: SessionEngine — track metadata library, playlists, crates, setlists, LRC lyrics, autosave, at tracklist recap export

export function parseLrcText(lrcText) {
  var lines = String(lrcText || '').split(/\r?\n/);
  var parsed = [];
  for (var i = 0; i < lines.length; i++) {
    var line = lines[i];
    var match = /^\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\](.*)$/.exec(line);
    if (match) {
      var min = parseInt(match[1], 10) || 0;
      var sec = parseInt(match[2], 10) || 0;
      var frac = match[3] ? parseInt(match[3], 10) / Math.pow(10, match[3].length) : 0;
      var text = String(match[4] || '').trim();
      if (text) {
        parsed.push({ timeSec: min * 60 + sec + frac, text: text });
      }
    }
  }
  parsed.sort(function (a, b) { return a.timeSec - b.timeSec; });
  return parsed;
}

export function createSessionEngine(storageEngine, mixerEngine, eventBus) {
  var LIBRARY_KEY = 'library_tracks';
  var PLAYLISTS_KEY = 'library_playlists';
  var RECENT_KEY = 'library_recent';
  var SESSION_KEY = 'session_autosave';

  var tracks = [];
  var playlists = []; // [{ id, name, type: 'playlist'|'crate'|'setlist', trackIds: [] }]
  var recentIds = [];
  var autoQueueIds = [];
  var sessionLog = []; // [{ timestamp, deckId, title, artist, bpm }]
  var fileRegistry = {}; // In-RAM File objects during current run (never persisted)

  function init() {
    tracks = storageEngine.getJson(LIBRARY_KEY, []);
    playlists = storageEngine.getJson(PLAYLISTS_KEY, [
      { id: 'pl_fav', name: 'Favorites', type: 'crate', trackIds: [] },
      { id: 'pl_set', name: 'Main Setlist', type: 'setlist', trackIds: [] }
    ]);
    recentIds = storageEngine.getJson(RECENT_KEY, []);
    emitUpdate();
  }

  function destroy() {}

  function persist() {
    storageEngine.setJson(LIBRARY_KEY, tracks);
    storageEngine.setJson(PLAYLISTS_KEY, playlists);
    storageEngine.setJson(RECENT_KEY, recentIds);
  }

  function emitUpdate() {
    if (eventBus) {
      eventBus.emit('session:updated', {
        tracks: tracks.slice(),
        playlists: playlists.slice(),
        recentIds: recentIds.slice(),
        autoQueueIds: autoQueueIds.slice(),
        sessionLog: sessionLog.slice()
      });
    }
  }

  function addFilesToLibrary(fileList, folderLabel) {
    if (!fileList || fileList.length === 0) return [];
    var added = [];
    for (var i = 0; i < fileList.length; i++) {
      var f = fileList[i];
      if (!f || !f.name) continue;
      if (!/\.(mp3|wav|ogg|m4a|aac)$/i.test(f.name)) continue;

      var baseName = f.name.replace(/\.[^.]+$/, '');
      var title = baseName;
      var artist = 'Unknown Artist';
      var dash = baseName.indexOf(' - ');
      if (dash > 0) {
        artist = baseName.slice(0, dash).trim();
        title = baseName.slice(dash + 3).trim();
      }

      var id = baseName.toLowerCase().replace(/[^a-z0-9]+/g, '_') + '_' + (f.size || 0);
      fileRegistry[id] = f;

      var existingIdx = -1;
      for (var j = 0; j < tracks.length; j++) {
        if (tracks[j].id === id) {
          existingIdx = j;
          break;
        }
      }

      if (existingIdx === -1) {
        var entry = {
          id: id,
          title: title,
          artist: artist,
          bpm: 0,
          musicalKey: '--',
          energy: 5,
          duration: 0,
          genre: folderLabel || 'Local Audio',
          folder: (f.webkitRelativePath ? f.webkitRelativePath.split('/')[0] : (folderLabel || 'Device')),
          fileSize: f.size || 0,
          dateAdded: Date.now()
        };
        tracks.unshift(entry);
        added.push(entry);
      }
    }
    persist();
    emitUpdate();
    return added;
  }

  function updateTrackAnalysis(trackId, title, artist, duration, analysis) {
    var found = false;
    for (var i = 0; i < tracks.length; i++) {
      if (tracks[i].id === trackId || (tracks[i].title === title && tracks[i].duration === 0)) {
        if (title) tracks[i].title = title;
        if (artist) tracks[i].artist = artist;
        if (duration) tracks[i].duration = Math.round(duration);
        if (analysis) {
          if (analysis.bpm) tracks[i].bpm = analysis.bpm;
          if (analysis.musicalKey) tracks[i].musicalKey = analysis.musicalKey;
          if (analysis.energy) tracks[i].energy = analysis.energy;
        }
        found = true;
        break;
      }
    }
    if (!found && title) {
      tracks.unshift({
        id: trackId || (title + '_' + Date.now()),
        title: title,
        artist: artist || 'Unknown Artist',
        bpm: analysis && analysis.bpm ? analysis.bpm : 0,
        musicalKey: analysis && analysis.musicalKey ? analysis.musicalKey : '--',
        energy: analysis && analysis.energy ? analysis.energy : 5,
        duration: Math.round(duration || 0),
        genre: 'Local Audio',
        folder: 'Device',
        fileSize: 0,
        dateAdded: Date.now()
      });
    }
    persist();
    emitUpdate();
  }

  function getFileForTrack(trackId) {
    return fileRegistry[trackId] || null;
  }

  function markRecentlyPlayed(trackId, deckId, title, artist, bpm) {
    if (trackId) {
      var next = [trackId];
      for (var i = 0; i < recentIds.length && next.length < 30; i++) {
        if (recentIds[i] !== trackId) next.push(recentIds[i]);
      }
      recentIds = next;
    }
    if (title) {
      sessionLog.push({
        timestamp: new Date().toLocaleTimeString(),
        deckId: deckId,
        title: title,
        artist: artist || '',
        bpm: bpm || 0
      });
    }
    persist();
    emitUpdate();
  }

  function createPlaylist(name, type) {
    var id = 'pl_' + Date.now();
    playlists.push({
      id: id,
      name: name || 'New List',
      type: type || 'playlist',
      trackIds: []
    });
    persist();
    emitUpdate();
    return id;
  }

  function renamePlaylist(id, newName) {
    for (var i = 0; i < playlists.length; i++) {
      if (playlists[i].id === id) {
        playlists[i].name = newName || playlists[i].name;
      }
    }
    persist();
    emitUpdate();
  }

  function deletePlaylist(id) {
    var next = [];
    for (var i = 0; i < playlists.length; i++) {
      if (playlists[i].id !== id) next.push(playlists[i]);
    }
    playlists = next;
    persist();
    emitUpdate();
  }

  function addTrackToPlaylist(playlistId, trackId) {
    for (var i = 0; i < playlists.length; i++) {
      if (playlists[i].id === playlistId) {
        if (playlists[i].trackIds.indexOf(trackId) === -1) {
          playlists[i].trackIds.push(trackId);
        }
      }
    }
    persist();
    emitUpdate();
  }

  function findDuplicates() {
    var seen = {};
    var dupIds = {};
    for (var i = 0; i < tracks.length; i++) {
      var sig = String(tracks[i].title || '').toLowerCase().trim() + '_' + Math.round((tracks[i].duration || 0) / 2);
      if (seen[sig]) {
        dupIds[tracks[i].id] = true;
        dupIds[seen[sig]] = true;
      } else {
        seen[sig] = tracks[i].id;
      }
    }
    return dupIds;
  }

  function getSmartSuggestions(refBpm, refKey) {
    var compatKeys = mixerEngine ? mixerEngine.getCompatibleCamelotKeys(refKey) : [];
    var res = [];
    for (var i = 0; i < tracks.length; i++) {
      var t = tracks[i];
      var bpmClose = !refBpm || !t.bpm || Math.abs(t.bpm - refBpm) <= 8;
      var keyMatch = compatKeys.length === 0 || compatKeys.indexOf(t.musicalKey) !== -1;
      if (bpmClose && keyMatch) {
        res.push(t);
      }
    }
    return res.slice(0, 10);
  }

  function exportM3U(playlistId) {
    var targetIds = null;
    for (var i = 0; i < playlists.length; i++) {
      if (playlists[i].id === playlistId) {
        targetIds = playlists[i].trackIds;
        break;
      }
    }
    var lines = ['#EXTM3U'];
    for (var j = 0; j < tracks.length; j++) {
      var t = tracks[j];
      if (targetIds && targetIds.indexOf(t.id) === -1) continue;
      lines.push('#EXTINF:' + (t.duration || 0) + ',' + t.artist + ' - ' + t.title);
      lines.push(t.title + '.mp3');
    }
    downloadTextFile('marquez-playlist.m3u', lines.join('\n'), 'audio/x-mpegurl');
  }

  function exportLibraryJson() {
    var payload = JSON.stringify({ tracks: tracks, playlists: playlists }, null, 2);
    downloadTextFile('marquez-library-backup.json', payload, 'application/json');
  }

  function importLibraryJson(jsonStr) {
    try {
      var data = JSON.parse(jsonStr);
      if (data && Array.isArray(data.tracks)) tracks = data.tracks;
      if (data && Array.isArray(data.playlists)) playlists = data.playlists;
      persist();
      emitUpdate();
      return true;
    } catch (e) {
      return false;
    }
  }

  function exportTracklistTxt() {
    var lines = ['Marquez DJ Pro — Session Tracklist', '=============================='];
    for (var i = 0; i < sessionLog.length; i++) {
      var row = sessionLog[i];
      lines.push('[' + row.timestamp + '] Deck ' + row.deckId + ': ' + row.artist + ' - ' + row.title + (row.bpm ? ' (' + row.bpm + ' BPM)' : ''));
    }
    downloadTextFile('marquez-session-tracklist.txt', lines.join('\n'), 'text/plain');
  }

  function saveAutosave(snapshot) {
    storageEngine.setJson(SESSION_KEY, snapshot);
  }

  function loadAutosave() {
    return storageEngine.getJson(SESSION_KEY, null);
  }

  function downloadTextFile(filename, content, mime) {
    if (typeof document === 'undefined') return;
    var blob = new Blob([content], { type: mime || 'text/plain' });
    var url = URL.createObjectURL(blob);
    var a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(function () {
      try { URL.revokeObjectURL(url); } catch (e) {}
    }, 1500);
  }

  function setAutoQueue(ids) {
    autoQueueIds = Array.isArray(ids) ? ids.slice() : [];
    emitUpdate();
  }

  function popNextAutoQueue() {
    if (autoQueueIds.length === 0) return null;
    var nextId = autoQueueIds.shift();
    emitUpdate();
    return nextId;
  }

  return {
    init: init,
    destroy: destroy,
    addFilesToLibrary: addFilesToLibrary,
    updateTrackAnalysis: updateTrackAnalysis,
    getFileForTrack: getFileForTrack,
    markRecentlyPlayed: markRecentlyPlayed,
    createPlaylist: createPlaylist,
    renamePlaylist: renamePlaylist,
    deletePlaylist: deletePlaylist,
    addTrackToPlaylist: addTrackToPlaylist,
    findDuplicates: findDuplicates,
    getSmartSuggestions: getSmartSuggestions,
    exportM3U: exportM3U,
    exportLibraryJson: exportLibraryJson,
    importLibraryJson: importLibraryJson,
    exportTracklistTxt: exportTracklistTxt,
    saveAutosave: saveAutosave,
    loadAutosave: loadAutosave,
    setAutoQueue: setAutoQueue,
    popNextAutoQueue: popNextAutoQueue,
    getState: function () {
      return {
        tracks: tracks.slice(),
        playlists: playlists.slice(),
        recentIds: recentIds.slice(),
        autoQueueIds: autoQueueIds.slice(),
        sessionLog: sessionLog.slice()
      };
    }
  };
}
