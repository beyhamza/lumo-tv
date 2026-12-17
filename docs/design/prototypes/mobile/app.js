/*
 * Lumo prototype — Android phone app, step 1: shell (bottom bar, header with the source
 * switcher, a stack of screens per tab, sheets, toasts, long press) and Accueil.
 *
 * Faithful to the app as built (LumoMobileNavHost, HomeMobileScreen, SourceSwitcherMobile):
 * four tabs Accueil · Explorer · Bibliothèque · Réglages; Explorer holds Direct · Films ·
 * Séries and the search access; Home has no hero and three rails (Continuer, Favoris,
 * Direct), shown only when they have content. Proposals are marked in the annotations.
 *
 * Extension API for the next steps: window.M = { app, S, D, A, esc, dur, hm, nf, TABS,
 * SCREENS, ACTS, NOTES, push, back, tab, render, sheet, closeSheet, toast }.
 */
(function () {
  'use strict';

  const D = window.LUMO;
  const A = window.ART;
  const S = window.PROTO.state;
  const esc = A.esc;
  const NEW = (t) => `<b style="color:var(--violet)">Proposition :</b> ${t}`;
  const hm = (t) => new Date(t).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  const nf = (n) => n.toLocaleString('fr-FR');
  function dur(min) { min = Math.round(min); const h = Math.floor(min / 60); const m = min % 60; return h ? `${h} h ${String(m).padStart(2, '0')}` : `${m} min`; }

  const app = {
    tab: 'home',
    stacks: { home: [{ id: 'home' }], explore: [{ id: 'explore' }], library: [{ id: 'library' }], settings: [{ id: 'settings' }] },
    sourceId: 'src1',
    myList: new Set(D.myList.map((i) => i.id)),
    favorites: new Set(D.favoriteChannels.map((c) => c.id)),
    recent: D.recentChannels.slice(),
    cw: D.continueWatching.slice(),
    sync: { done: 39800, total: 146550, timer: null },
  };
  const byId = {};
  D.films.concat(D.series, D.channels).forEach((i) => { byId[i.id] = i; });
  const NOSRC = { id: 'none', name: 'Aucune source', type: '', lastSync: '', counts: { channels: 0, films: 0, series: 0 } };
  const source = () => D.sources.find((s) => s.id === app.sourceId) || NOSRC;
  const hasVod = () => source().counts.films > 0;
  const chans = () => (app.sourceId === 'src1' ? D.channels : D.channels.slice(0, source().counts.channels));

  const ICON = {
    home: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M4 11l8-6 8 6v8a1 1 0 0 1-1 1h-4v-6h-6v6H5a1 1 0 0 1-1-1z"/></svg>',
    explore: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="3" y="5" width="18" height="12" rx="2"/><path d="M8 21h8M12 17v4"/></svg>',
    library: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M6 4h12v16l-6-4-6 4z"/></svg>',
    settings: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M4.9 19.1L7 17M17 7l2.1-2.1"/></svg>',
  };
  const TABS = [['home', 'Accueil'], ['explore', 'Explorer'], ['library', 'Bibliothèque'], ['settings', 'Réglages']];

  // ---- Shell -------------------------------------------------------------------------------
  const stage = document.querySelector('.stage.phone');
  stage.classList.add('m');
  stage.innerHTML = `<div class="ph-island"></div>
    <div class="ph-status"><span class="clk"></span><span class="ic">▂▄▆ ◔ ▮</span></div>
    <div class="m-main"></div>
    <nav class="m-tabs">${TABS.map(([id, l]) => `<button data-tap="tab:${id}" data-tab="${id}"><span class="ic">${ICON[id]}</span>${l}</button>`).join('')}</nav>
    <div class="ph-toast" role="status"></div><div class="ph-home"></div>`;
  const main = stage.querySelector('.m-main');
  const clk = () => { stage.querySelector('.clk').textContent = new Date().toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' }); };
  clk(); setInterval(clk, 15000);

  const SCREENS = {};
  const ACTS = {};
  const NOTES = {};
  const scrollMem = new Map();
  const AFTER = []; // hooks run after every render (cast bar, orientation…)

  function top() { const st = app.stacks[app.tab]; return st[st.length - 1]; }
  function render(anim) {
    const page = top();
    const scr = SCREENS[page.id];
    const old = main.querySelector('.m-screen');
    if (old) { const sc = old.querySelector('.m-scroll'); if (sc && old.dataset.key) scrollMem.set(old.dataset.key, sc.scrollTop); }
    const el = document.createElement('div');
    el.className = `m-screen${anim ? ` ${anim}` : ''}`;
    el.dataset.key = `${app.tab}/${app.stacks[app.tab].length}/${page.id}/${page.arg || ''}`;
    el.innerHTML = scr ? scr.render(page.arg, page) : `<div class="m-scroll"><div class="m-ph"><b>${page.id}</b>Écran à venir.</div></div>`;
    main.innerHTML = '';
    main.appendChild(el);
    const sc = el.querySelector('.m-scroll');
    if (sc && anim !== 'enter') sc.scrollTop = scrollMem.get(el.dataset.key) || 0;
    if (scr && scr.after) scr.after(el, page.arg, page);
    initRails(el);
    stage.querySelector('.m-tabs').hidden = !!(scr && scr.noTabs);
    stage.querySelectorAll('.m-tabs button').forEach((b) => b.classList.toggle('on', b.dataset.tab === app.tab));
    AFTER.forEach((f) => f(page));
    PROTO.refreshNotes();
  }
  function push(id, arg) { app.stacks[app.tab].push({ id, arg }); render('enter'); }
  function back() {
    const st = app.stacks[app.tab];
    if (closeSheet()) return true;
    if (st.length < 2) return false;
    const leaving = st.pop();
    scrollMem.delete(`${app.tab}/${st.length + 1}/${leaving.id}/${leaving.arg || ''}`);
    render('enter-back');
    return true;
  }
  function tab(id) {
    if (app.tab === id) {
      // Tapping the current tab goes back to its root, then to the top of it.
      const st = app.stacks[id];
      if (st.length > 1) { st.length = 1; render('fade'); return; }
      const sc = main.querySelector('.m-scroll');
      if (sc) sc.scrollTo({ top: 0, behavior: 'smooth' });
      return;
    }
    app.tab = id;
    render('fade');
  }

  function toast(text) {
    const t = stage.querySelector('.ph-toast');
    t.textContent = text; t.classList.add('is-in');
    clearTimeout(toast.t); toast.t = setTimeout(() => t.classList.remove('is-in'), 2600);
  }
  function sheet(html) {
    closeSheet();
    stage.insertAdjacentHTML('beforeend', `<div class="scrim-p" data-tap="sheetclose"></div><div class="sheet-p">${html}</div>`);
    PROTO.refreshNotes();
  }
  function closeSheet() {
    const s = stage.querySelectorAll('.scrim-p, .sheet-p');
    s.forEach((e) => e.remove());
    return s.length > 0;
  }

  // Taps, long presses (0,5 s) and mouse-drag scrolling of the rails.
  let longFired = false; let pressT = null; let dragMoved = false;
  stage.addEventListener('pointerdown', (e) => {
    longFired = false;
    const el = e.target.closest('[data-long]');
    clearTimeout(pressT);
    if (el) pressT = setTimeout(() => { longFired = true; if (navigator.vibrate) navigator.vibrate(10); run(el.dataset.long, el); }, 500);
  });
  ['pointerup', 'pointercancel', 'pointerleave'].forEach((t) => stage.addEventListener(t, () => clearTimeout(pressT)));
  stage.addEventListener('contextmenu', (e) => { if (e.target.closest('[data-long]')) e.preventDefault(); });
  stage.addEventListener('click', (e) => {
    if (longFired || dragMoved) { e.preventDefault(); e.stopPropagation(); longFired = false; dragMoved = false; return; }
    const el = e.target.closest('[data-tap]');
    if (!el || el.disabled) return;
    if (el.dataset.tap.split(':')[0] === 'kebab') e.stopPropagation();
    run(el.dataset.tap, el);
  });
  function run(spec, el) {
    const i = spec.indexOf(':');
    const verb = i < 0 ? spec : spec.slice(0, i);
    const arg = i < 0 ? undefined : spec.slice(i + 1);
    if (ACTS[verb]) ACTS[verb](arg, el);
    else {
      const later = { play: 'Lecteur du Direct : étape 2', chguide: 'Programme de la chaîne : étape 2', resume: 'Lecteur vidéo : étape 3', open: 'Fiches des films et séries : étape 3', search: 'Recherche : étape 4' };
      toast(later[verb] || `« ${verb} » : à venir dans une prochaine étape`);
    }
  }
  function initRails(root) {
    root.querySelectorAll('.rail-x').forEach((r) => {
      let x0 = null; let s0 = 0;
      r.addEventListener('pointerdown', (e) => { if (e.pointerType !== 'mouse') return; x0 = e.clientX; s0 = r.scrollLeft; dragMoved = false; });
      r.addEventListener('pointermove', (e) => {
        if (x0 == null) return;
        const dx = e.clientX - x0;
        if (Math.abs(dx) > 6) { dragMoved = true; r.classList.add('dragging'); clearTimeout(pressT); }
        if (dragMoved) r.scrollLeft = s0 - dx / scale();
      });
      const end = () => { x0 = null; r.classList.remove('dragging'); setTimeout(() => { dragMoved = false; }, 0); };
      r.addEventListener('pointerup', end); r.addEventListener('pointerleave', end);
      r.addEventListener('wheel', (e) => { if (Math.abs(e.deltaY) > Math.abs(e.deltaX)) { r.scrollLeft += e.deltaY; e.preventDefault(); } }, { passive: false });
    });
  }
  const scale = () => stage.getBoundingClientRect().width / 390;
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape' || (e.key === 'Backspace' && !/INPUT|TEXTAREA/.test(e.target.tagName))) { e.preventDefault(); back(); } });

  ACTS.tab = (id) => tab(id);
  ACTS.sheetclose = () => closeSheet();
  ACTS.back = () => back();

  // ---- Header and the source switcher -----------------------------------------------------
  function srcDot() { return S.sourceError ? 'err' : S.syncing ? 'sync' : ''; }
  function header() {
    return `<div class="m-head"><span class="logo-s">L</span><div class="grow"></div>
      <button class="src-pill tapc" data-tap="switcher" aria-label="Changer de source"><span class="dot ${srcDot()}"></span><span class="nm">${esc(source().name)}</span><span class="ch">▼</span></button></div>`;
  }
  const srcState = (s) => (s.id === 'src1' && S.sourceError ? ['err', 'En erreur'] : s.id === 'src1' && S.syncing ? ['sync', 'Actualisation en cours'] : ['', 'Prête']);
  ACTS.switcher = () => {
    const list = S.multiSource ? D.sources : D.sources.slice(0, 1);
    sheet(`<p class="sh-title">Source</p><p class="sh-sub">Ce choix ne concerne que cet appareil.</p>
      ${list.map((s) => { const [k, l] = srcState(s); return `<button class="sh-row" data-tap="usesrc:${s.id}"><span class="i"><span class="src-pill" style="padding:0;background:none"><span class="dot ${k}"></span></span></span>
        <span class="grow">${esc(s.name)}<small>${l} · ${nf(s.counts.channels)} chaînes${s.counts.films ? `, ${nf(s.counts.films + s.counts.series)} films et séries` : ''}</small></span>${s.id === app.sourceId ? '<span class="ok">✓</span>' : ''}</button>`; }).join('')}
      <button class="sh-row" data-tap="mysources"><span class="i">≡</span><span class="grow">Mes sources<small>Ajouter, renommer, actualiser</small></span><span>›</span></button>`);
  };
  ACTS.usesrc = (id) => {
    closeSheet();
    if (id === app.sourceId) return;
    app.sourceId = id;
    render('fade');
    toast(`Source : ${source().name}`);
  };
  ACTS.mysources = () => { closeSheet(); app.tab = 'settings'; app.stacks.settings = [{ id: 'settings' }, { id: 'sources' }]; render('fade'); };

  // ---- Cards ---------------------------------------------------------------------------------
  function cwCard(c, i) {
    const it = c.item; const ep = c.episode;
    const total = ep ? ep.duration : it.duration;
    const pct = Math.min(98, Math.round((c.positionMin / total) * 100));
    const left = Math.max(1, Math.round(total - c.positionMin));
    return `<div class="cw-card tapc" data-tap="resume:${i}" data-long="cwmenu:${i}">
      <div class="img">${A.still(it)}<span class="play">▶</span><span class="prog"><i style="width:${pct}%"></i></span></div>
      <div class="meta"><div class="grow"><b>${esc(it.title)}</b><small>${ep ? `S${ep.season} E${ep.number} · ` : ''}reste ${dur(left)}</small></div>
      <button class="kebab" data-tap="cwmenu:${i}" aria-label="Plus d'actions">⋮</button></div></div>`;
  }
  function chCard(ch, origin) {
    const p = D.nowOn(ch);
    const pct = p ? Math.round(((Date.now() - p.start) / (p.end - p.start)) * 100) : 0;
    return `<div class="ch-card tapc" data-tap="play:${ch.id}" data-long="chmenu:${ch.id}" data-origin="${origin || ''}">
      <div class="top">${A.logo(ch)}<div style="min-width:0"><div class="num">${ch.number}</div><div class="nm">${esc(ch.name)}</div></div></div>
      <div class="pg">${p ? esc(p.title) : 'Pas de programme annoncé'}</div>${p ? `<div class="bar"><i style="width:${pct}%"></i></div>` : ''}</div>`;
  }
  function poCard(it, badge) {
    return `<div class="po-card tapc" data-tap="open:${it.id}" data-long="itemmenu:${it.id}"><div class="img">${A.poster(it)}${badge ? `<span class="new">${badge}</span>` : ''}</div></div>`;
  }
  const rail = (title, cards, more) => `<section class="rail-sec"><div class="rail-h"><h2>${title}</h2>${more || ''}</div><div class="rail-x">${cards}</div></section>`;

  // ---- Accueil -------------------------------------------------------------------------------
  function notices() {
    let h = '';
    if (S.offline) h += '<div class="m-notice off"><div class="grow"><b>Hors ligne.</b> Vous voyez le catalogue enregistré sur ce téléphone ; la lecture reprendra avec la connexion.</div></div>';
    if (S.sourceError) h += `<div class="m-notice err"><div class="grow"><b>« ${esc(source().name)} » ne répond plus.</b> Le catalogue affiché date de la dernière actualisation.</div><button class="act" data-tap="mysources">Voir</button></div>`;
    if (S.syncing && hasVod()) {
      const s = app.sync;
      h += `<div class="m-notice"><div class="grow"><b>Premier téléchargement.</b> Le Direct est prêt ; films et séries arrivent.
        <div class="bar-p"><i style="width:${Math.round((s.done / s.total) * 100)}%"></i></div><span class="sync-n">${nf(s.done)} sur ${nf(s.total)}</span></div></div>`;
    }
    return h;
  }
  SCREENS.home = {
    render() {
      if (S.emptyAccount) {
        return `${header()}<div class="m-scroll">${notices()}<div class="m-empty"><div class="logo-p" style="margin:0 auto">L</div><h2>Rien ici pour l'instant</h2>
          <p>Ce que vous regardez, vos favoris et vos chaînes récentes apparaîtront ici.</p>
          <div class="row"><button class="pbtn" data-tap="explore:live">Direct</button>${hasVod() ? '<button class="pbtn" data-tap="explore:films">Films</button><button class="pbtn" data-tap="explore:series">Séries</button>' : ''}</div></div></div>`;
      }
      const cw = hasVod() && !S.syncing ? app.cw : [];
      const favs = [...app.favorites].map((id) => byId[id]).filter((c) => c && chans().includes(c));
      const rec = app.recent.filter((c) => chans().includes(c));
      const added = hasVod() && !S.syncing ? D.films.concat(D.series).slice().sort((a, b) => a.addedDaysAgo - b.addedDaysAgo).slice(0, 14) : [];
      let h = header() + '<div class="m-scroll">' + notices();
      if (cw.length) h += rail('Continuer', cw.map(cwCard).join(''));
      if (favs.length) h += rail('Favoris', favs.map((c) => chCard(c, 'fav')).join(''), '<button class="more" data-tap="libfav">Voir tout</button>');
      if (rec.length) {
        h += rail('Direct', rec.map((c) => chCard(c, 'recent')).join('')
          + '<div class="tile-more tapc" data-tap="explore:live"><span class="i">▦</span>Toutes les chaînes</div><div class="tile-more tapc" data-tap="guide"><span class="i">☰</span>Guide TV</div>');
      }
      if (added.length) h += rail('Ajoutés récemment', added.map((i) => poCard(i, i.addedDaysAgo < 7 ? 'Nouveau' : '')).join(''));
      return h + '</div>';
    },
  };
  NOTES.home = () => [
    'Pas de grande image en tête : sur un téléphone, on vient reprendre ou zapper ; les rangées commencent tout de suite.',
    'Rangées dans un ordre fixe — Continuer, Favoris, Direct — et seulement celles qui ont du contenu.',
    'Continuer : toucher la carte reprend la lecture. « ⋮ » ou un appui long ouvre les autres actions. ' + NEW('ces actions passent dans une feuille (Reprendre, Voir la fiche, Retirer de Continuer) au lieu du bouton « Voir la fiche » sous chaque carte : la rangée gagne en hauteur et reste lisible.'),
    'Favoris et Direct : le programme en cours et sa progression ; Direct finit par « Toutes les chaînes » et « Guide TV ».',
    NEW('une rangée « Ajoutés récemment » (absente aujourd\'hui), avec une pastille « Nouveau » pour la dernière semaine.'),
    'La pastille en haut à droite est la source active : son point dit son état (prête, actualisation, erreur). La toucher ouvre le changement de source.',
    'Toucher l\'onglet déjà ouvert remonte en haut de l\'écran, ou revient à sa racine.',
  ];

  ACTS.cwmenu = (i) => {
    const c = app.cw[+i]; const it = c.item; const ep = c.episode;
    sheet(`<div class="sh-head"><div class="thumb">${A.still(it)}</div><div><p class="sh-title" style="margin:0">${esc(it.title)}</p><p class="sh-sub" style="margin:0">${ep ? `S${ep.season} E${ep.number} · ${esc(ep.title)}` : `${it.year} · ${dur(it.duration)}`}</p></div></div>
      <button class="sh-row" data-tap="resume:${i}"><span class="i">▶</span><span class="grow">Reprendre à ${dur(c.positionMin).replace(' min', ' min')}</span></button>
      <button class="sh-row" data-tap="open:${it.id}"><span class="i">ⓘ</span><span class="grow">Voir la fiche</span></button>
      <button class="sh-row" data-tap="cwremove:${i}"><span class="i">✕</span><span class="grow">Retirer de Continuer<small>La position est oubliée ; le titre reste dans le catalogue.</small></span></button>`);
  };
  ACTS.cwremove = (i) => {
    const c = app.cw.splice(+i, 1)[0];
    closeSheet(); render();
    toast(`« ${c.item.title} » retiré de Continuer`);
  };
  ACTS.chmenu = (id) => {
    const c = byId[id]; const fav = app.favorites.has(id); const p = D.nowOn(c);
    sheet(`<div class="sh-head">${A.logo(c).replace('class="art art-logo"', 'class="art art-logo" style="width:48px;height:48px;border-radius:12px;flex:none"')}<div><p class="sh-title" style="margin:0">${c.number} · ${esc(c.name)}</p><p class="sh-sub" style="margin:0">${p ? `${esc(p.title)} · jusqu'à ${hm(p.end)}` : 'Pas de programme annoncé'}</p></div></div>
      <button class="sh-row" data-tap="play:${id}"><span class="i">▶</span><span class="grow">Regarder</span></button>
      <button class="sh-row" data-tap="chguide:${id}"><span class="i">☰</span><span class="grow">Programme de la chaîne</span></button>
      <button class="sh-row" data-tap="fav:${id}"><span class="i">${fav ? '♥' : '♡'}</span><span class="grow">${fav ? 'Retirer des favoris' : 'Ajouter aux favoris'}</span></button>`);
  };
  ACTS.fav = (id) => {
    const c = byId[id];
    if (app.favorites.has(id)) app.favorites.delete(id); else app.favorites.add(id);
    closeSheet(); render();
    toast(app.favorites.has(id) ? `${c.name} ajoutée aux favoris` : `${c.name} retirée des favoris`);
  };
  ACTS.itemmenu = (id) => {
    const it = byId[id]; const inList = app.myList.has(id);
    sheet(`<div class="sh-head"><div class="thumb">${A.still(it)}</div><div><p class="sh-title" style="margin:0">${esc(it.title)}</p><p class="sh-sub" style="margin:0">${it.kind === 'series' ? `Série · ${it.seasons.length} saison${it.seasons.length > 1 ? 's' : ''}` : `${it.year} · ${dur(it.duration)}`}</p></div></div>
      <button class="sh-row" data-tap="open:${id}"><span class="i">ⓘ</span><span class="grow">Voir la fiche</span></button>
      <button class="sh-row" data-tap="mylist:${id}"><span class="i">${inList ? '✓' : '＋'}</span><span class="grow">${inList ? 'Retirer de ma liste' : 'Ajouter à ma liste'}</span></button>`);
  };
  ACTS.mylist = (id) => {
    const it = byId[id];
    if (app.myList.has(id)) app.myList.delete(id); else app.myList.add(id);
    closeSheet(); render();
    toast(app.myList.has(id) ? `« ${it.title} » ajouté à ma liste` : `« ${it.title} » retiré de ma liste`);
  };
  ACTS.explore = (sec) => { app.tab = 'explore'; app.stacks.explore = [{ id: 'explore', arg: sec }]; render('fade'); };
  ACTS.libfav = () => { app.tab = 'library'; app.stacks.library = [{ id: 'library', arg: 'fav' }]; render('fade'); };
  ACTS.guide = () => { app.tab = 'explore'; app.stacks.explore = [{ id: 'explore', arg: 'live:guide' }]; render('fade'); };

  // ---- Other tabs: roots (filled by the next steps) ------------------------------------------
  const strip = (items, on, verb) => `<div class="m-strip">${items.map(([id, l]) => `<button class="${id === on ? 'on' : ''}" data-tap="${verb}:${id}">${l}</button>`).join('')}</div>`;
  SCREENS.explore = {
    render(arg) {
      const sec = (arg || 'live').split(':')[0];
      const secs = [['live', 'Direct'], ...(hasVod() ? [['films', 'Films'], ['series', 'Séries']] : [])];
      const body = SCREENS[`explore_${sec}`] ? SCREENS[`explore_${sec}`].render(arg) : `<div class="m-scroll"><div class="m-ph"><b>${{ live: 'Direct', films: 'Films', series: 'Séries' }[sec]}</b>Arrive à l'étape ${sec === 'live' ? 2 : 3}.</div></div>`;
      return `${header()}<button class="search-pill" data-tap="search"><span>⌕</span>Recherche</button>${strip(secs, sec, 'exsec')}${body}`;
    },
    after(el, arg) { const sec = (arg || 'live').split(':')[0]; const s = SCREENS[`explore_${sec}`]; if (s && s.after) s.after(el, arg); },
  };
  ACTS.exsec = (sec) => { app.stacks.explore[0].arg = sec; render(); };
  SCREENS.library = {
    render(arg) {
      const sec = arg || (hasVod() ? 'list' : 'fav');
      const body = SCREENS[`library_${sec}`] ? SCREENS[`library_${sec}`].render() : '<div class="m-scroll"><div class="m-ph"><b>Bibliothèque</b>Arrive à l\'étape 4.</div></div>';
      return `${header()}<h1 class="m-title">Bibliothèque</h1>${strip([['fav', 'Chaînes favorites'], ...(hasVod() ? [['list', 'Ma liste']] : [])], sec, 'libsec')}${body}`;
    },
  };
  ACTS.libsec = (sec) => { app.stacks.library[0].arg = sec; render(); };
  SCREENS.settings = { render() { return `${header()}<h1 class="m-title">Réglages</h1><div class="m-scroll"><div class="m-ph"><b>Réglages</b>Arrive à l'étape 5 : compte et appareils, mes sources, lecture, application, aide.</div></div>`; } };
  SCREENS.sources = { render() { return '<div class="ph-bar"><button class="ph-icon" data-tap="back">‹</button><div class="t">Mes sources</div></div><div class="m-scroll"><div class="m-ph"><b>Mes sources</b>Arrive à l\'étape 5. Le parcours d\'ajout existe déjà : Prototypes › Ajout d\'une source.</div></div>'; } };

  // ---- Harness ---------------------------------------------------------------------------------
  function syncTick() {
    clearInterval(app.sync.timer);
    if (!S.syncing) return;
    app.sync.timer = setInterval(() => {
      app.sync.done = Math.min(app.sync.total, app.sync.done + 2650);
      const n = stage.querySelector('.sync-n');
      if (n) { n.textContent = `${nf(app.sync.done)} sur ${nf(app.sync.total)}`; n.previousElementSibling.firstElementChild.style.width = `${Math.round((app.sync.done / app.sync.total) * 100)}%`; }
    }, 1000);
  }
  const M = { app, S, D, A, esc, dur, hm, nf, byId, source, hasVod, chans, TABS, SCREENS, ACTS, NOTES, NEW, AFTER, top, push, back, tab, render, sheet, closeSheet, toast, header, cards: { cwCard, chCard, poCard, rail } };
  window.M = M;

  document.addEventListener('DOMContentLoaded', () => setTimeout(() => {
    PROTO.init({
      width: 390, height: 844, maxScale: 1.15, remote: false,
      title: 'Android mobile — application complète (accueil, Direct, films et séries, recherche, bibliothèque, réglages)',
      states: [
        { id: 'multiSource', label: 'Deux sources sur le compte', group: 'Source' },
        { id: 'syncing', label: 'Premier téléchargement en cours', group: 'Source' },
        { id: 'sourceError', label: 'La source ne répond plus', group: 'Source' },
        { id: 'offline', label: 'Téléphone hors ligne', group: 'Réseau' },
        { id: 'emptyAccount', label: 'Rien regardé encore (accueil vide)', group: 'Compte' },
        ...(window.M_EXTRA_STATES || []),
      ],
      onState(state, changed) {
        if (changed === 'syncing' || !changed) syncTick();
        if (!changed) { if (window.M_RESET) window.M_RESET(); app.tab = 'home'; Object.keys(app.stacks).forEach((k) => { app.stacks[k] = [{ id: k }]; }); app.sourceId = 'src1'; app.cw = D.continueWatching.slice(); }
        if (changed === 'multiSource' && !state.multiSource) app.sourceId = 'src1';
        closeSheet(); render();
      },
      screenSpec() {
        const id = top().id;
        const n = NOTES[id] ? NOTES[id](top().arg) : [];
        const sh = stage.querySelector('.sheet-p') ? ['Une feuille monte du bas ; toucher le fond ou Retour (Échap) la ferme.'] : [];
        return { title: { home: 'Accueil', explore: 'Explorer', library: 'Bibliothèque', settings: 'Réglages' }[id] || id, notes: [...sh, ...n, 'Souris : un clic vaut un toucher, maintenir 0,5 s vaut un appui long, glisser fait défiler les rangées. Échap : retour.'] };
      },
    });
    render();
  }, 0));
})();
