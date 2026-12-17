/*
 * Lumo prototypes — D-pad focus engine.
 *
 * Keyboard mapping: arrows = D-pad, Enter = OK (hold 0.6 s = long press),
 * Backspace or Escape = BACK, M = MENU.
 *
 * Markup contract:
 *   data-f                   the element can take the focus
 *   data-zone="name"         a group of focusable elements
 *   data-axis="x" | "y"      inside this zone, the arrow along the axis moves to the
 *                            next / previous element in DOM order (rows, lists)
 *   data-remember            re-entering the zone returns to the last focused element
 *   data-entry="selector"    entering the zone from outside lands on this element
 *   data-layer               a modal layer: while open, focus cannot leave it
 *   data-left / data-right / data-up / data-down
 *                            "none" blocks the move, a CSS selector forces the target
 *
 * Events, dispatched on the focused element and bubbling:
 *   f:focus, f:blur, f:ok, f:long, f:back, f:menu, f:edge (detail = direction),
 *   f:move (cancelable, detail = direction: a screen that drives its own grid cancels it),
 *   f:digit (detail = '0'…'9', number keys of the remote)
 *   An f:back that nobody handles (preventDefault) reaches FOCUS.onBack.
 */
(function () {
  'use strict';

  const DIRS = { ArrowLeft: 'left', ArrowRight: 'right', ArrowUp: 'up', ArrowDown: 'down' };
  const LONG_MS = 600;

  let current = null;
  let root = document;
  let enterTimer = null;
  let enterLong = false;
  const memory = new Map(); // zone element -> last focused element

  function visible(el) {
    if (!el.isConnected) return false;
    if (el.closest('[hidden], [data-inert]')) return false;
    const r = el.getBoundingClientRect();
    return r.width > 0 && r.height > 0;
  }

  function topLayer() {
    const layers = [...root.querySelectorAll('[data-layer]')].filter((l) => !l.closest('[hidden]'));
    return layers.length ? layers[layers.length - 1] : root;
  }

  function candidates() {
    const scope = topLayer();
    return [...scope.querySelectorAll('[data-f]')].filter((el) => {
      if (!visible(el)) return false;
      // An element inside a nested layer is not part of the scope's own candidates.
      const layer = el.closest('[data-layer]');
      return scope === root ? !layer : layer === scope;
    });
  }

  function set(el, opts) {
    if (!el || el === current) return;
    const prev = current;
    if (prev) {
      prev.classList.remove('is-focus');
      prev.dispatchEvent(new CustomEvent('f:blur', { bubbles: true }));
    }
    current = el;
    el.classList.add('is-focus');
    let z = el.parentElement && el.parentElement.closest('[data-zone]');
    while (z) {
      if (z.hasAttribute('data-remember')) memory.set(z, el);
      z = z.parentElement && z.parentElement.closest('[data-zone]');
    }
    el.dispatchEvent(new CustomEvent('f:focus', { bubbles: true, detail: { from: prev, silent: opts && opts.silent } }));
    document.dispatchEvent(new CustomEvent('focus:changed', { detail: { el, prev } }));
  }

  function rectOf(el) { return el.getBoundingClientRect(); }

  function geometric(from, dir, list) {
    const a = rectOf(from);
    const ax = a.left + a.width / 2;
    const ay = a.top + a.height / 2;
    let best = null;
    let bestScore = Infinity;
    list.forEach((el) => {
      if (el === from) return;
      const b = rectOf(el);
      const bx = b.left + b.width / 2;
      const by = b.top + b.height / 2;
      let main; let cross; let overlap;
      if (dir === 'left') { main = a.left - b.right; cross = Math.abs(ay - by); overlap = !(b.bottom < a.top || b.top > a.bottom); if (bx >= ax - 1) return; }
      if (dir === 'right') { main = b.left - a.right; cross = Math.abs(ay - by); overlap = !(b.bottom < a.top || b.top > a.bottom); if (bx <= ax + 1) return; }
      if (dir === 'up') { main = a.top - b.bottom; cross = Math.abs(ax - bx); overlap = !(b.right < a.left || b.left > a.right); if (by >= ay - 1) return; }
      if (dir === 'down') { main = b.top - a.bottom; cross = Math.abs(ax - bx); overlap = !(b.right < a.left || b.left > a.right); if (by <= ay + 1) return; }
      const score = Math.max(main, 0) + cross * (overlap ? 0.4 : 2.2);
      if (score < bestScore) { bestScore = score; best = el; }
    });
    return best;
  }

  function zoneOf(el) { return el.closest('[data-zone]'); }

  function enterZone(target) {
    // Returning to a remembering zone gives back its last focused element.
    let z = zoneOf(target);
    let chosen = target;
    while (z) {
      if (z.hasAttribute('data-entry') && !z.contains(current)) {
        const e = z.querySelector(z.getAttribute('data-entry'));
        if (e && candidates().includes(e)) return e;
      }
      if (z.hasAttribute('data-remember') && !z.contains(current)) {
        const m = memory.get(z);
        if (m && visible(m) && candidates().includes(m)) chosen = m;
      }
      z = z.parentElement && z.parentElement.closest('[data-zone]');
    }
    return chosen;
  }

  function move(dir) {
    if (current && current.isConnected) {
      const ev = new CustomEvent('f:move', { bubbles: true, cancelable: true, detail: dir });
      current.dispatchEvent(ev);
      if (ev.defaultPrevented) return;
    }
    const list = candidates();
    if (!current || !list.includes(current)) { set(list[0]); return; }
    const forced = current.getAttribute('data-' + dir);
    if (forced === 'none') { edge(dir); return; }
    if (forced) {
      const t = root.querySelector(forced);
      if (t && visible(t)) { set(enterZone(t)); return; }
    }
    const zone = zoneOf(current);
    const axis = zone && zone.getAttribute('data-axis');
    if (axis && ((axis === 'x' && (dir === 'left' || dir === 'right')) || (axis === 'y' && (dir === 'up' || dir === 'down')))) {
      const inZone = list.filter((el) => zoneOf(el) === zone);
      const i = inZone.indexOf(current);
      const next = inZone[i + (dir === 'left' || dir === 'up' ? -1 : 1)];
      if (next) { set(next); return; }
      // At the end of the row, fall through to the geometric search (e.g. LEFT to the rail).
      const outside = list.filter((el) => zoneOf(el) !== zone);
      const t = geometric(current, dir, outside);
      if (t) { set(enterZone(t)); return; }
      edge(dir);
      return;
    }
    const t = geometric(current, dir, list);
    if (t) set(enterZone(t)); else edge(dir);
  }

  function edge(dir) {
    if (!current) return;
    current.dispatchEvent(new CustomEvent('f:edge', { bubbles: true, detail: dir }));
    current.classList.remove('bump');
    void current.offsetWidth;
    current.classList.add('bump');
  }

  function fire(name) {
    const target = current || root;
    const ev = new CustomEvent(name, { bubbles: true, cancelable: true });
    target.dispatchEvent(ev);
    return ev.defaultPrevented;
  }

  function back() {
    const handled = fire('f:back');
    if (!handled && FOCUS.onBack) FOCUS.onBack(current);
  }

  function onKey(e) {
    if (FOCUS.paused) return;
    const t = e.target;
    const typing = t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA') && !t.hasAttribute('data-f');
    if (typing) return;
    if (DIRS[e.key]) { e.preventDefault(); if (!e.repeat || FOCUS.allowRepeat) move(DIRS[e.key]); return; }
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      if (e.repeat) return;
      enterLong = false;
      clearTimeout(enterTimer);
      if (current) current.classList.add('is-press');
      enterTimer = setTimeout(() => {
        enterLong = true;
        if (current) current.classList.remove('is-press');
        if (!fire('f:long')) fire('f:ok');
      }, LONG_MS);
      return;
    }
    if (e.key === 'Backspace' || e.key === 'Escape') { e.preventDefault(); back(); return; }
    if (e.key === 'm' || e.key === 'M' || e.key === 'ContextMenu') { e.preventDefault(); fire('f:menu'); return; }
    if (/^[0-9]$/.test(e.key)) {
      e.preventDefault();
      (current || root).dispatchEvent(new CustomEvent('f:digit', { bubbles: true, detail: e.key }));
    }
  }
  function onKeyUp(e) {
    if (e.key !== 'Enter' && e.key !== ' ') return;
    if (current) current.classList.remove('is-press');
    if (enterTimer && !enterLong) { clearTimeout(enterTimer); enterTimer = null; fire('f:ok'); }
    enterTimer = null;
  }

  // Mouse support: a click focuses and presses OK, so the prototype works without a keyboard.
  function onClick(e) {
    if (FOCUS.paused) return;
    const el = e.target.closest('[data-f]');
    if (!el || !candidates().includes(el)) return;
    set(el);
    fire('f:ok');
  }

  const FOCUS = {
    init(r) {
      root = r || document;
      document.addEventListener('keydown', onKey, true);
      document.addEventListener('keyup', onKeyUp, true);
      root.addEventListener('click', onClick);
    },
    set,
    get current() { return current; },
    move,
    back,
    ok() { fire('f:ok'); },
    long() { if (!fire('f:long')) fire('f:ok'); },
    menu() { fire('f:menu'); },
    first(scope) {
      const list = candidates().filter((el) => !scope || scope.contains(el));
      if (list[0]) set(list[0]);
    },
    /** Focus the first candidate matching a selector, else the first in scope. */
    to(selector, scope) {
      const list = candidates();
      const el = (scope || root).querySelector(selector);
      if (el && list.includes(el)) { set(el); return true; }
      return false;
    },
    remember(zoneEl, el) { memory.set(zoneEl, el); },
    forget(zoneEl) { memory.delete(zoneEl); },
    candidates,
    onBack: null,
    paused: false,
    allowRepeat: true,
  };
  window.FOCUS = FOCUS;
})();
