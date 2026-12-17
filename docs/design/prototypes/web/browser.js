/*
 * Lumo prototypes — a simulated browser for the web prototypes (lumo-tv.com).
 *
 *   WEB.mount(stage, { routes: [['/fr/guides/:slug', { title, theme, render(ctx), after(el, ctx), notes(ctx) }], …],
 *                      start: '/fr', notFound: def })
 *
 * The frame (tab, ← → ↻, address bar) is part of the picture, not of the design: it shows
 * the URL each page really has, and the address bar can be typed in. Links are plain
 * <a href="/fr/…">; <a href="#id"> scrolls inside the page; [data-act="verb:arg"] runs
 * WEB.ACTS[verb](arg, el). The view is a CSS container, so pages respond to its width.
 */
(function () {
  'use strict';

  const ACTS = {};
  let stage; let opts; let view;
  const hist = []; let at = -1;

  function match(path) {
    for (const [pat, def] of opts.routes) {
      const ks = []; const re = new RegExp(`^${pat.replace(/:(\w+)/g, (_, k) => { ks.push(k); return '([^/]+)'; })}/?$`);
      const m = path.match(re);
      if (m) return { def, params: Object.fromEntries(ks.map((k, i) => [k, decodeURIComponent(m[i + 1])])) };
    }
    return { def: opts.notFound, params: {} };
  }
  const parse = (url) => { const u = new URL(url, 'https://lumo-tv.com'); return { path: u.pathname, q: u.searchParams, hash: u.hash.slice(1), url: u.pathname + u.search + u.hash }; };
  const cur = () => parse(hist[at]);

  function render(keepScroll) {
    const loc = cur(); const { def, params } = match(loc.path);
    const ctx = { ...loc, params };
    (WEB.beforeRender || []).forEach((f) => f(ctx));
    WEB.ctx = ctx; WEB.def = def;
    const sc = () => view.querySelector('.mn') || view;
    const y = sc().scrollTop;
    view.className = `br-view t-${def.theme || 'dark'}`;
    view.innerHTML = def.render(ctx);
    stage.querySelector('.br-url input').value = `lumo-tv.com${loc.url}`;
    const t = typeof def.title === 'function' ? def.title(ctx) : def.title;
    stage.querySelector('.br-tab .tt').textContent = t ? (t.includes('Lumo TV') ? t : `${t} — Lumo TV`) : 'Lumo TV';
    stage.querySelector('[data-br="back"]').disabled = at <= 0;
    stage.querySelector('[data-br="fwd"]').disabled = at >= hist.length - 1;
    if (def.after) def.after(view, ctx);
    if (keepScroll) sc().scrollTop = y;
    else if (loc.hash) { const tg = view.querySelector(`#${CSS.escape(loc.hash)}`); sc().scrollTop = tg ? tg.offsetTop - 12 : 0; } else { sc().scrollTop = 0; view.scrollTop = 0; }
    WEB.ctx = ctx; WEB.def = def;
    if (window.PROTO) PROTO.refreshNotes();
  }
  function go(url, o = {}) {
    if (url.startsWith('#')) { const p = cur(); url = p.path + (p.q.toString() ? `?${p.q}` : '') + url; }
    const next = parse(url).url;
    if (o.replace) hist[at] = next; else { hist.splice(at + 1); hist.push(next); at += 1; }
    render(o.keepScroll);
  }
  function toast(text) {
    const t = stage.querySelector('.w-toast');
    t.innerHTML = text; t.classList.add('is-in');
    clearTimeout(toast.t); toast.t = setTimeout(() => t.classList.remove('is-in'), 2800);
  }

  function mount(st, o) {
    stage = st; opts = o;
    stage.innerHTML = `<div class="br">
      <div class="br-tabs"><div class="br-tab"><span class="fav"></span><span class="tt"></span><span class="x">✕</span></div><span class="br-new">＋</span></div>
      <div class="br-bar"><button data-br="back" aria-label="Précédente">←</button><button data-br="fwd" aria-label="Suivante">→</button><button data-br="reload" aria-label="Actualiser">↻</button>
        <form class="br-url"><span class="lock">🔒︎</span><input spellcheck="false" autocomplete="off"></form><span class="br-menu">⋮</span></div>
      <div class="br-view"></div><div class="w-toast"></div></div>`;
    view = stage.querySelector('.br-view');
    stage.querySelector('.br-bar').addEventListener('click', (e) => {
      const b = e.target.closest('[data-br]'); if (!b || b.disabled) return;
      if (b.dataset.br === 'back' && at > 0) { at -= 1; render(); }
      if (b.dataset.br === 'fwd' && at < hist.length - 1) { at += 1; render(); }
      if (b.dataset.br === 'reload') render(true);
    });
    stage.querySelector('.br-url').addEventListener('submit', (e) => {
      e.preventDefault();
      let v = e.target.querySelector('input').value.trim().replace(/^https?:\/\//, '').replace(/^lumo-tv\.com/, '');
      if (!v.startsWith('/')) v = `/${v}`;
      go(v); e.target.querySelector('input').blur();
    });
    view.addEventListener('click', (e) => {
      const act = e.target.closest('[data-act]');
      if (act && !act.disabled) {
        e.preventDefault();
        const [verb, ...rest] = act.dataset.act.split(':');
        if (ACTS[verb]) ACTS[verb](rest.join(':'), act); else toast(`« ${verb} » : à venir`);
        return;
      }
      const a = e.target.closest('a[href]');
      if (!a) return;
      const h = a.getAttribute('href');
      if (a.target === '_blank') return;
      e.preventDefault();
      if (h.startsWith('mailto:')) { toast(`Ouvre la messagerie : ${h.slice(7)}`); return; }
      if (h.startsWith('#')) { const tg = view.querySelector(`#${CSS.escape(h.slice(1))}`); if (tg) view.scrollTo({ top: tg.offsetTop - 12, behavior: 'smooth' }); return; }
      if (h.startsWith('/')) go(h);
    });
    view.addEventListener('submit', (e) => {
      const f = e.target.closest('form[data-form]'); if (!f) return;
      e.preventDefault();
      const [verb, ...rest] = f.dataset.form.split(':');
      if (ACTS[verb]) ACTS[verb](rest.join(':'), f);
    });
    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && ACTS.escape && !e.target.closest('.proto-bar')) ACTS.escape();
    });
    go(o.start);
  }

  const WEB = { mount, go, render: () => render(true), toast, ACTS, cur, get history() { return hist.slice(0, at + 1); } };
  window.WEB = WEB;
})();
