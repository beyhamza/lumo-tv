/*
 * Lumo prototypes — harness around the simulated screen.
 *
 * Draws a toolbar outside the device (never part of the design): simulated states,
 * annotations, an on-screen remote. The device itself is a fixed-size stage
 * (1920 x 1080 for TV) scaled to fit the window.
 *
 *   PROTO.init({ width, height, title, states: [{ id, label, help, group }],
 *                onState(state), spec(el) -> { title, keys: {OK: '…'}, notes: [] } })
 *
 *   Two devices side by side (journeys that go from the TV to the phone):
 *   PROTO.init({ devices: [{ sel: '.stage.tv', width: 1920, height: 1080 },
 *                          { sel: '.stage.phone', width: 390, height: 844 }], … })
 *   The remote drives the TV (focus engine); the phone is used with the mouse.
 */
(function () {
  'use strict';

  const state = {};
  let options = null;
  let stage = null;
  let notesOpen = false;

  function el(tag, attrs, html) {
    const e = document.createElement(tag);
    Object.entries(attrs || {}).forEach(([k, v]) => e.setAttribute(k, v));
    if (html != null) e.innerHTML = html;
    return e;
  }

  function fitDevices(wrap) {
    const pad = 24; const gap = 40;
    const W = wrap.clientWidth - pad * 2; const H = wrap.clientHeight - pad * 2 - 30;
    const [tv, ph] = options.devices;
    // The phone takes the full height (up to its real size), the TV the rest of the width.
    const sp = Math.min(H / ph.height, 1.1);
    const pw = ph.width * sp;
    const st = Math.min((W - pw - gap) / tv.width, H / tv.height);
    [[tv, st], [ph, sp]].forEach(([d, sc]) => {
      const elx = document.querySelector(d.sel);
      elx.style.width = d.width + 'px'; elx.style.height = d.height + 'px';
      elx.style.transform = `scale(${sc})`;
      elx.parentElement.style.width = d.width * sc + 'px';
      elx.parentElement.style.height = d.height * sc + 'px';
    });
  }

  function fit() {
    const wrap = document.querySelector('.proto-viewport');
    if (wrap && options && options.devices) { fitDevices(wrap); return; }
    if (!wrap || !stage) return;
    const pad = 24;
    const w = wrap.clientWidth - pad * 2;
    const h = wrap.clientHeight - pad * 2;
    const s = Math.min(w / options.width, h / options.height, options.maxScale || Infinity);
    stage.style.transform = `scale(${s})`;
    stage.parentElement.style.width = options.width * s + 'px';
    stage.parentElement.style.height = options.height * s + 'px';
  }

  function renderNotes() {
    const panel = document.querySelector('.proto-notes');
    if (!panel) return;
    panel.hidden = !notesOpen;
    document.body.classList.toggle('notes-open', notesOpen);
    fit();
    if (!notesOpen) return;
    const f = window.FOCUS && FOCUS.current;
    const s = (f && options.spec && options.spec(f)) || null;
    const screen = options.screenSpec ? options.screenSpec() : null;
    let html = '';
    if (screen) {
      html += `<section><h3>Écran</h3><p class="n-title">${screen.title}</p>${(screen.notes || []).map((n) => `<p>${n}</p>`).join('')}</section>`;
    }
    if (s) {
      html += `<section><h3>Élément sous le focus</h3><p class="n-title">${s.title}</p>`;
      if (s.keys) {
        html += '<table>' + Object.entries(s.keys).map(([k, v]) => `<tr><th><kbd>${k}</kbd></th><td>${v}</td></tr>`).join('') + '</table>';
      }
      (s.notes || []).forEach((n) => { html += `<p>${n}</p>`; });
      html += '</section>';
    } else {
      html += '<section><p>Déplace le focus pour voir la règle de chaque élément.</p></section>';
    }
    panel.querySelector('.proto-notes-body').innerHTML = html;
  }

  function buildToolbar() {
    const bar = el('header', { class: 'proto-bar' });
    const groups = {};
    (options.states || []).forEach((s) => { (groups[s.group || 'États'] = groups[s.group || 'États'] || []).push(s); });
    bar.innerHTML = `
      <a class="proto-home" href="${options.home || '../index.html'}" title="Tous les prototypes">◂ Prototypes</a>
      <strong class="proto-name">${options.title}</strong>
      <div class="proto-spacer"></div>
      <div class="proto-menu">
        <button type="button" class="proto-btn" data-open="states">États simulés ▾</button>
        <div class="proto-pop" data-pop="states" hidden>
          ${Object.entries(groups).map(([g, list]) => `<fieldset><legend>${g}</legend>${list.map((s) => `
            <label title="${s.help || ''}"><input type="checkbox" data-state="${s.id}"> ${s.label}</label>`).join('')}</fieldset>`).join('')}
          <button type="button" class="proto-btn small" data-reset>Tout remettre à zéro</button>
        </div>
      </div>
      <button type="button" class="proto-btn" data-notes>Annotations</button>
      ${options.remote === false ? '' : `<div class="proto-remote" aria-label="Télécommande">
        <button type="button" data-k="up" title="Haut (flèche)">▲</button>
        <button type="button" data-k="left" title="Gauche (flèche)">◀</button>
        <button type="button" data-k="ok" title="OK (Entrée, maintenir = appui long)">OK</button>
        <button type="button" data-k="right" title="Droite (flèche)">▶</button>
        <button type="button" data-k="down" title="Bas (flèche)">▼</button>
        <button type="button" data-k="long" title="Appui long sur OK">OK long</button>
        <button type="button" data-k="back" title="Retour (Échap ou Retour arrière)">Retour</button>
        <button type="button" data-k="menu" title="Menu (touche M)">Menu</button>
      </div>`}`;
    bar.addEventListener('click', (e) => {
      const open = e.target.closest('[data-open]');
      if (open) {
        const pop = bar.querySelector(`[data-pop="${open.dataset.open}"]`);
        pop.hidden = !pop.hidden;
        return;
      }
      if (e.target.closest('[data-notes]')) { notesOpen = !notesOpen; renderNotes(); return; }
      if (e.target.closest('[data-reset]')) {
        bar.querySelectorAll('[data-state]').forEach((c) => { c.checked = false; state[c.dataset.state] = false; });
        options.onState && options.onState(state);
        return;
      }
      const k = e.target.closest('[data-k]');
      if (k && window.FOCUS) {
        const map = { up: () => FOCUS.move('up'), down: () => FOCUS.move('down'), left: () => FOCUS.move('left'), right: () => FOCUS.move('right'), ok: () => FOCUS.ok(), long: () => FOCUS.long(), back: () => FOCUS.back(), menu: () => FOCUS.menu() };
        map[k.dataset.k]();
      }
    });
    bar.addEventListener('change', (e) => {
      const c = e.target.closest('[data-state]');
      if (!c) return;
      state[c.dataset.state] = c.checked;
      options.onState && options.onState(state, c.dataset.state);
    });
    document.addEventListener('click', (e) => {
      if (!e.target.closest('.proto-menu')) bar.querySelectorAll('.proto-pop').forEach((p) => { p.hidden = true; });
    });
    return bar;
  }

  const PROTO = {
    state,
    init(opts) {
      options = opts;
      stage = document.querySelector(opts.devices ? opts.devices[0].sel : '.stage');
      if (!opts.devices) {
        stage.style.width = opts.width + 'px';
        stage.style.height = opts.height + 'px';
      }
      const viewport = document.querySelector('.proto-viewport');
      document.body.insertBefore(buildToolbar(), document.body.firstChild);
      const notes = el('aside', { class: 'proto-notes', hidden: '' }, '<h2>Annotations</h2><div class="proto-notes-body"></div>');
      viewport.after(notes);
      window.addEventListener('resize', fit);
      document.addEventListener('focus:changed', renderNotes);
      document.addEventListener('keydown', (e) => {
        if (e.key === 'F2') { e.preventDefault(); notesOpen = !notesOpen; renderNotes(); }
      });
      fit();
    },
    refreshNotes: renderNotes,
    /** Resize the (single) device, e.g. a phone turned to landscape. */
    resize(w, h) {
      options.width = w; options.height = h;
      stage.style.width = w + 'px'; stage.style.height = h + 'px';
      fit();
    },
    setState(id, value) {
      state[id] = value;
      const c = document.querySelector(`[data-state="${id}"]`);
      if (c) c.checked = !!value;
      options.onState && options.onState(state, id);
    },
  };
  window.PROTO = PROTO;
})();
