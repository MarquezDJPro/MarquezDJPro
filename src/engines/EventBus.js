// BAGO: Maliit na EventBus para makapag-usap ang mga engine nang hindi tumatawag sa DOM ng isa't isa

export function createEventBus() {
  var listeners = {};

  function on(eventName, handler) {
    if (!listeners[eventName]) {
      listeners[eventName] = [];
    }
    listeners[eventName].push(handler);
    return function unsubscribe() {
      off(eventName, handler);
    };
  }

  function off(eventName, handler) {
    var list = listeners[eventName];
    if (!list) return;
    var next = [];
    for (var i = 0; i < list.length; i++) {
      if (list[i] !== handler) {
        next.push(list[i]);
      }
    }
    listeners[eventName] = next;
  }

  function emit(eventName, payload) {
    var list = listeners[eventName];
    if (!list || list.length === 0) return;
    var snapshot = list.slice();
    for (var i = 0; i < snapshot.length; i++) {
      try {
        snapshot[i](payload);
      } catch (err) {
        if (typeof console !== 'undefined' && console.warn) {
          console.warn('EventBus handler error on ' + eventName, err);
        }
      }
    }
  }

  function clear() {
    listeners = {};
  }

  return {
    on: on,
    off: off,
    emit: emit,
    clear: clear
  };
}
