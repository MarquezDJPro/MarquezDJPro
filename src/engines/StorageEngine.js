// BAGO: StorageEngine para sa lahat ng localStorage access na may try/catch (walang audio o video file)

export function createStorageEngine(eventBus) {
  var prefix = 'marquez_dj_pro_v1_';
  var initialized = false;

  function init() {
    initialized = true;
  }

  function destroy() {
    initialized = false;
  }

  function get(key, fallback) {
    if (!initialized) init();
    try {
      if (typeof window === 'undefined' || !window.localStorage) {
        return fallback;
      }
      var raw = window.localStorage.getItem(prefix + key);
      if (raw === null || raw === undefined) {
        return fallback;
      }
      return JSON.parse(raw);
    } catch (err) {
      if (eventBus) {
        eventBus.emit('storage:error', { key: key, message: String(err) });
      }
      return fallback;
    }
  }

  function set(key, value) {
    if (!initialized) init();
    try {
      if (typeof window === 'undefined' || !window.localStorage) {
        return false;
      }
      window.localStorage.setItem(prefix + key, JSON.stringify(value));
      return true;
    } catch (err) {
      if (eventBus) {
        eventBus.emit('storage:error', { key: key, message: String(err) });
      }
      return false;
    }
  }

  function remove(key) {
    try {
      if (typeof window !== 'undefined' && window.localStorage) {
        window.localStorage.removeItem(prefix + key);
      }
    } catch (err) {
      if (eventBus) {
        eventBus.emit('storage:error', { key: key, message: String(err) });
      }
    }
  }

  return {
    init: init,
    destroy: destroy,
    get: get,
    set: set,
    remove: remove
  };
}
