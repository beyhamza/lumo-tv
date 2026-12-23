/*
 * Lumo prototype — Android TV, full application with a signed-in account (step 1:
 * shell, rail, home). Destinations not built yet show what the next steps will bring.
 */
(function () {
  'use strict';

  const D = window.LUMO;
  const A = window.ART;
  const S = window.PROTO.state;
  const esc = A.esc;
  const $ = (sel, root) => (root || document).querySelector(sel);

  // ---- Application state ---------------------------------------------------------
  const app = {
    dest: 'home',
    sourceId: 'src1',
    myList: new Set(D.myList.map((i) => i.id)),
    favorites: new Set(D.favoriteChannels.map((c) => c.id)),
    cw: D.continueWatching.slice(),
    sync: { done: 39800, total: 146550, timer: null },
    closed: false,
  };
  const byId = {};
  D.films.concat(D.series, D.channels).forEach((i) => { byId[i.id] = i; });

  const source = () => D.sources.find((s) => s.id === app.sourceId);
  const hasVod = () => source().counts.films > 0;
  const sourceChannels = () => (app.sourceId === 'src1' ? D.channels : D.channels.slice(0, source().counts.channels));

  // ---- Formatting ----------------------------------------------------------------
  const hm = (t) => new Date(t).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  function dur(min) {
    min = Math.round(min);
    const h = Math.floor(min / 60); const m = min % 60;
    return h ? `${h} h ${String(m).padStart(2, '0')}` : `${m} min`;
  }
  const count = (n) => n.toLocaleString('fr-FR');

  const ICONS = {
    search: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-4-4"/>',
    home: '<path d="M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"/>',
    live: '<rect x="3" y="6" width="18" height="13" rx="2"/><path d="M8 2l4 4 4-4"/>',
    films: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4"/>',
    series: '<rect x="2" y="8" width="15" height="12" rx="2"/><path d="M6 4h13a3 3 0 0 1 3 3v9"/>',
    library: '<path d="M6 3h12v18l-6-4-6 4z"/>',
    settings: '<circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M2 12h3M19 12h3M4.9 19.1L7 17M17 7l2.1-2.1"/>',
  };
  const icon = (n) => `<svg viewBox="0 0 24 24" aria-hidden="true">${ICONS[n]}</svg>`;

  const DESTS = [
    { id: 'search', label: 'Rechercher', icon: 'search' },
    { id: 'home', label: 'Accueil', icon: 'home' },
    { id: 'live', label: 'Direct', icon: 'live' },
    { id: 'films', label: 'Films', icon: 'films', vod: true },
    { id: 'series', label: 'Séries', icon: 'series', vod: true },
    { id: 'library', label: 'Ma bibliothèque', icon: 'library' },
  ];

  // ---- Rail ------------------------------------------------------------------------
  function renderRail() {
    const src = source();
    const multi = S.multiSource;
    const items = DESTS.filter((d) => !d.vod || hasVod()).map((d) => `
      <div class="rail-item${app.dest === d.id ? ' is-active' : ''}" data-f data-kind="rail" data-act="nav:${d.id}" data-key="rail:${d.id}">
        ${icon(d.icon)}<span class="label">${d.label}</span></div>`).join('');
    $('.rail').innerHTML = `
      <div class="rail-logo"><div class="mark">L</div><div class="word">Lumo</div></div>
      <div class="rail-items" data-zone="rail-items" data-axis="y">${items}</div>
      <div class="rail-sep"></div>
      <div class="rail-items" data-zone="rail-foot" data-axis="y">
        <div class="rail-item${app.dest === 'settings' ? ' is-active' : ''}" data-f data-kind="rail" data-act="nav:settings" data-key="rail:settings">
          ${icon('settings')}<span class="label">Réglages</span></div>
        <div class="rail-source${S.sourceError ? ' is-error' : ''}" ${multi ? 'data-f data-kind="switcher" data-act="switcher" data-key="rail:source"' : ''}>
          <span class="dot"></span><span class="txt">${esc(src.name)}<small>${multi ? 'Changer de source' : esc(src.type)}</small></span></div>
      </div>`;
  }

  // What the application does not do is behind the « propositions » state, and badged.
  const NB = '<span class="tv-new">proposition</span>';

  // ---- Home: which rows, in which order ------------------------------------------
  function homeRows() {
    const rows = [];
    const channels = sourceChannels();
    const vod = hasVod();
    if (S.newAccount) {
      if (S.proposals) rows.push({ id: 'start', title: `Pour commencer ${NB}`, cards: [
        { type: 'start', act: 'nav:live', t: 'Regarder le direct', s: `${count(channels.length)} chaînes, guide des programmes` },
        ...(vod ? [{ type: 'start', act: 'nav:films', t: 'Parcourir les films', s: `${count(source().counts.films)} films` },
          { type: 'start', act: 'nav:series', t: 'Parcourir les séries', s: `${count(source().counts.series)} séries` }] : []),
        { type: 'start', act: 'nav:search', t: 'Rechercher', s: 'Une chaîne, un film, une série' },
      ] });
    } else {
      const cw = app.cw.filter((c) => vod);
      if (cw.length) rows.push({ id: 'cw', title: 'Continuer', cards: cw.map((c) => ({ type: 'cw', entry: c })) });
      const list = [...app.myList].map((id) => byId[id]).filter((i) => i && vod);
      if (list.length) {
        rows.push({ id: 'list', title: 'Ma liste', count: list.length, cards: list.map((i) => ({ type: 'poster', item: i }))
          .concat([{ type: 'tile', act: 'libtab:list', t: 'Voir tout' }]) });
      }
      // Favourites keep the order the account gave them (Ma bibliothèque → Chaînes favorites).
      const favs = [...app.favorites].map((id) => byId[id]).filter((c) => c && channels.includes(c));
      if (favs.length) {
        rows.push({ id: 'fav', title: 'Favoris', count: favs.length, cards: favs.map((c) => ({ type: 'channel', item: c }))
          .concat([{ type: 'tile', wide: true, act: 'libtab:fav', t: 'Voir tout' }]) });
      }
    }
    // The channels watched recently, then those with a programme on air that are neither
    // watched nor favourites (16 in all); without a guide, the watched ones alone.
    const recent = (window.TV.liveState && !S.newAccount ? window.TV.liveState.recent : []).map((id) => byId[id]).filter((c) => c && channels.includes(c));
    const onNow = channels.filter((c) => D.nowOn(c) && !recent.includes(c) && (S.newAccount || !app.favorites.has(c.id))).slice(0, 16 - recent.length);
    rows.push({ id: 'live', title: onNow.length ? 'En direct maintenant' : 'Direct', cards: [...recent, ...onNow].map((c) => ({ type: 'channel', item: c })).concat([
      { type: 'tile', wide: true, act: 'nav:live', t: 'Toutes les chaînes' }, { type: 'tile', wide: true, act: 'openguide', t: 'Guide TV' }]) });
    if (!vod) return rows;
    const posters = (list) => list.slice(0, 16).map((i) => ({ type: 'poster', item: i }));
    if (S.syncing) {
      // Delivered: a row that has nothing yet does not exist; the banner says why.
      if (S.proposals) {
        rows.push({ id: 'sync-films', title: `Films ${NB}`, note: 'téléchargement en cours', skeleton: 8 });
        rows.push({ id: 'sync-series', title: `Séries ${NB}`, note: 'téléchargement en cours', skeleton: 8 });
      }
      return rows;
    }
    // The order of the source: the contract has no sort (US-029).
    rows.push({ id: 'films', title: 'Films', cards: posters(D.films).concat([{ type: 'tile', act: 'nav:films', t: 'Tous les films' }]) });
    rows.push({ id: 'series', title: 'Séries', cards: posters(D.series).concat([{ type: 'tile', act: 'nav:series', t: 'Toutes les séries' }]) });
    if (S.proposals) {
      rows.push({ id: 'new', title: `Films ajoutés récemment ${NB}`, cards: posters(D.films.slice().sort((x, y) => x.addedDaysAgo - y.addedDaysAgo)) });
      rows.push({ id: 'top', title: `Les mieux notés ${NB}`, cards: posters(D.films.slice().sort((x, y) => y.rating - x.rating)) });
    }
    return rows;
  }

  function cardHtml(row, c, i) {
    const key = `${row.id}:${c.item ? c.item.id : c.entry ? c.entry.item.id : 'x' + i}`;
    if (c.type === 'cw') {
      const e = c.entry; const it = e.item;
      const total = e.episode ? e.episode.duration : it.duration;
      const pct = Math.round((e.positionMin / total) * 100);
      const sub = e.episode ? `S${e.episode.season} · É${e.episode.number} · ${e.positionMin ? `reste ${dur(total - e.positionMin)}` : 'épisode suivant'}` : `Reste ${dur(total - e.positionMin)}`;
      return `<div class="card cw" data-f data-kind="cw" data-key="${key}" data-id="${it.id}" data-act="open:${it.id}">
        <div class="frame">${A.still(it)}<div class="meta"><div class="t">${esc(it.title)}</div><div class="s">${sub}</div>
        <div class="bar"><i style="width:${pct}%"></i></div></div></div></div>`;
    }
    if (c.type === 'poster') {
      const it = c.item;
      return `<div class="card poster" data-f data-kind="poster" data-key="${key}" data-id="${it.id}" data-act="open:${it.id}">
        <div class="frame">${A.poster(it)}${app.myList.has(it.id) && row.id !== 'list' ? '<span class="in-list" title="Dans Ma liste">✓</span>' : ''}</div></div>`;
    }
    if (c.type === 'channel') {
      const ch = c.item; const p = D.nowOn(ch);
      const pct = p ? Math.round(((Date.now() - p.start) / (p.end - p.start)) * 100) : 0;
      return `<div class="card channel${S.offline ? ' is-dim' : ''}" data-f data-kind="channel" data-key="${key}" data-id="${ch.id}" data-act="play:${ch.id}">
        <div class="frame"><div class="top">${A.logo(ch)}<div><div class="num">${ch.number}</div><div class="name">${esc(ch.name)}</div></div></div>
        <div class="prog">${p ? esc(p.title) : 'Pas de programme annoncé'}</div>${p ? `<div class="bar"><i style="width:${pct}%"></i></div>` : ''}</div></div>`;
    }
    if (c.type === 'start') {
      return `<div class="card start" data-f data-kind="start" data-key="${row.id}:${i}" data-act="${c.act}"><b>${c.t}</b><span>${c.s}</span></div>`;
    }
    const shape = c.wide ? ' wide' : row.id === 'cw' ? ' land' : '';
    return `<div class="card tile${shape}" data-f data-kind="tile" data-key="${row.id}:tile" data-act="${c.act}"><div><span class="arrow">→</span>${c.t}</div></div>`;
  }

  function bannerHtml() {
    if (S.sourceError) {
      return `<div class="banner error"><span class="ico">!</span><div class="txt"><b>« ${esc(source().name)} » ne répond plus.</b>
        Le catalogue enregistré reste consultable ; la dernière actualisation a échoué il y a 20 min.</div>
        <div class="btn" data-f data-kind="banner" data-act="stsec:sources" data-key="banner:src">Voir la source</div></div>`;
    }
    if (S.offline) {
      return `<div class="banner warn"><span class="ico">↯</span><div class="txt"><b>Hors ligne.</b>
        Lumo affiche ce qu'il a enregistré ; le direct et la lecture reprendront avec la connexion.</div></div>`;
    }
    if (S.syncing && hasVod()) {
      const pct = Math.round((app.sync.done / app.sync.total) * 100);
      return `<div class="banner info"><span class="ico">↓</span><div class="txt"><b>Premier téléchargement du catalogue.</b>
        Le direct est déjà disponible ; films et séries arrivent.</div>
        <div class="bar"><i style="width:${pct}%"></i></div><span class="count">${count(app.sync.done)} / ${count(app.sync.total)} films</span></div>`;
    }
    return '';
  }

  function renderHome() {
    const rows = homeRows();
    const banner = bannerHtml();
    const screen = $('.screen');
    screen.className = 'screen home' + (banner ? ' has-banner' : '');
    screen.innerHTML = `
      <div class="preview"><div class="preview-bg"></div><div class="preview-info"></div></div>
      ${banner}
      <div class="rows-vp"><div class="rows">${rows.map((r) => `
        <section class="row" data-row="${r.id}">
          <div class="row-head detail"><h2>${r.title}</h2>${r.count ? `<span class="count">${r.count}</span>` : ''}${r.note ? `<span class="count">${r.note}</span>` : ''}</div>
          <div class="track" data-zone="row:${r.id}" data-axis="x">${r.skeleton
            ? Array.from({ length: r.skeleton }, () => '<div class="card poster skeleton"></div>').join('')
            : r.cards.map((c, i) => cardHtml(r, c, i)).join('')}</div>
        </section>`).join('')}</div></div>`;
  }

  // ---- Preview zone: describes whatever has the focus ----------------------------
  let previewTimer = null;
  let previewKey = null;
  function previewFor(el) {
    const kind = el.dataset.kind;
    const id = el.dataset.id;
    if (kind === 'cw') {
      const e = app.cw.find((c) => c.item.id === id);
      const it = e.item;
      const total = e.episode ? e.episode.duration : it.duration;
      const pct = Math.round((e.positionMin / total) * 100);
      return { item: it, html: `
        <div class="preview-kicker detail">${it.kind === 'film' ? 'Film' : 'Série'} · ${it.year} · ${it.genres.join(', ')}</div>
        <h1 class="preview-title">${esc(it.title)}</h1>
        ${e.episode ? `<div class="preview-line">Saison ${e.episode.season}, épisode ${e.episode.number} — ${esc(e.episode.title)}</div>` : ''}
        <div class="preview-progress"><div class="bar"><i style="width:${pct}%"></i></div><span>Reprendre à ${dur(e.positionMin)} · reste ${dur(total - e.positionMin)}</span></div>
        <p class="preview-syn">${esc(e.episode ? e.episode.synopsis : it.synopsis)}</p>` };
    }
    if (kind === 'poster') {
      const it = byId[id];
      const meta = it.kind === 'film' ? `Film · ${it.year} · ${dur(it.duration)}` : `Série · ${it.seasons.length} saison${it.seasons.length > 1 ? 's' : ''} · ${it.year}`;
      return { item: it, html: `
        <div class="preview-kicker detail">${meta}</div>
        <h1 class="preview-title">${esc(it.title)}</h1>
        <div class="preview-line"><span class="rating">★ ${it.rating}</span><span>${it.genres.join(', ')}</span>${app.myList.has(it.id) ? '<span>✓ Dans Ma liste</span>' : ''}</div>
        <p class="preview-syn">${esc(it.synopsis)}</p>` };
    }
    if (kind === 'channel') {
      const ch = byId[id]; const p = D.nowOn(ch); const n = D.nextOn(ch);
      const pct = p ? Math.round(((Date.now() - p.start) / (p.end - p.start)) * 100) : 0;
      return { item: { hue: ch.hue, shape: 2 }, html: `
        <div class="preview-kicker detail"><span class="live">Direct</span>${ch.number} · ${esc(ch.name)} · ${ch.groupName}${ch.hd ? ' · HD' : ''}</div>
        <h1 class="preview-title">${p ? esc(p.title) : esc(ch.name)}</h1>
        ${p ? `<div class="preview-progress"><div class="bar"><i style="width:${pct}%"></i></div><span class="mono">${hm(p.start)} – ${hm(p.end)}</span></div>
          <p class="preview-syn">${esc(p.desc)}</p>
          ${n ? `<div class="preview-next">Ensuite <b>${hm(n.start)} · ${esc(n.title)}</b></div>` : ''}`
          : '<p class="preview-syn">Cette chaîne n\'annonce pas ses programmes.</p>'}
        ${S.offline ? '<div class="preview-next">Indisponible hors ligne.</div>' : ''}` };
    }
    if (kind === 'tile' || kind === 'start' || kind === 'banner') {
      const label = el.textContent.replace('→', '').trim();
      return { item: null, html: `<div class="preview-kicker detail">Raccourci</div><h1 class="preview-title">${esc(label)}</h1>` };
    }
    return null;
  }
  function updatePreview(el) {
    const info = $('.preview-info'); const bg = $('.preview-bg');
    if (!info) return;
    const key = el.dataset.key;
    if (key === previewKey) return;
    previewKey = key;
    const p = previewFor(el);
    if (!p) return;
    info.classList.add('is-out');
    const changeBg = p.item;
    if (changeBg) bg.classList.add('is-out');
    clearTimeout(previewTimer);
    previewTimer = setTimeout(() => {
      info.innerHTML = p.html;
      info.classList.remove('is-out');
      if (changeBg) { bg.innerHTML = A.backdrop(p.item); bg.classList.remove('is-out'); }
    }, 140);
  }

  // ---- Scrolling rows so the focused card stays in a fixed place ----------------
  function scrollTo(el) {
    const track = el.closest('.track');
    if (!track) return;
    const vpWidth = 1920;
    const max = Math.max(0, track.scrollWidth - vpWidth + 96);
    const card = el;
    const x = Math.min(Math.max(0, card.offsetLeft - parseInt(getComputedStyle(track).paddingLeft, 10)), max);
    track.style.transform = `translateX(${-x}px)`;
    const row = el.closest('.row');
    const rows = row.parentElement;
    rows.style.transform = `translateY(${-row.offsetTop}px)`;
    rows.querySelectorAll('.row').forEach((r) => {
      r.classList.toggle('is-current', r === row);
      r.classList.toggle('is-past', r.offsetTop < row.offsetTop);
    });
  }

  // ---- Screens other than Home (later steps) --------------------------------------
  const TODO = {
    search: { step: 4, title: 'Rechercher', items: ['Clavier à l\'écran pensé pour la télécommande, et dictée vocale', 'Résultats en direct pendant la saisie : chaînes, films, séries', 'Recherches récentes et suggestions', 'Retour de fiche avec la saisie et la position conservées'] },
    live: { step: 2, title: 'Direct et guide', items: ['Liste des chaînes par catégories, aperçu du programme en cours', 'Guide des programmes en grille horaire, navigation jour par jour', 'Fiche programme, rappels, retour au direct', 'Lecteur direct : zapping haut/bas, bandeau d\'infos, liste des chaînes en surimpression'] },
    films: { step: 3, title: 'Films', items: ['Grille d\'affiches avec filtres (genre, année, ordre)', 'Fiche : Lecture / Reprendre / Recommencer, Ma liste, bande d\'infos', 'Lecteur : barre de lecture, avance rapide, pistes audio et sous-titres, qualité'] },
    series: { step: 3, title: 'Séries', items: ['Grille d\'affiches et filtres', 'Fiche série : saisons et épisodes, progression par épisode', 'Enchaînement de l\'épisode suivant avec décompte'] },
    library: { step: 4, title: 'Ma bibliothèque', items: ['Ma liste : films et séries enregistrés', 'Favoris : chaînes, groupes, réordonnancement', 'Historique de lecture'] },
    settings: { step: 5, title: 'Réglages', items: ['Compte et appareils, déconnexion de ce téléviseur, suppression du compte', 'Sources : actualiser, ajouter (parcours dédié), supprimer', 'Lecture : langues préférées, sous-titres, enchaînement', 'Interface : langue', 'Aide et confidentialité'] },
    sources: { step: 5, title: 'Mes sources', items: ['État de chaque source et dernière actualisation', 'Actualiser maintenant, voir l\'erreur en clair', 'Ajouter une source (parcours dédié)'] },
  };
  function renderTodo(id) {
    const t = TODO[id];
    const screen = $('.screen');
    screen.className = 'screen';
    screen.innerHTML = `<div class="todo"><div class="kicker detail">Étape ${t.step} du prototype</div><h1>${t.title}</h1>
      <p>Cet écran sera construit à l'étape ${t.step}. Il contiendra :</p><ul>${t.items.map((i) => `<li>${i}</li>`).join('')}</ul>
      <div class="btn primary" data-f data-kind="todo" data-act="nav:home" data-key="todo:home">Revenir à l'accueil</div></div>`;
  }

  // ---- Extension points used by the other files of the prototype (live.js, …) --
  const SCREENS = {}; // dest -> { render(screenEl), focus(), onFocus(el), spec() }
  const ACTS = {};    // verb -> function (arg, el, ctx)
  const SPECS = {};   // data-kind -> annotation
  const STATE_HOOKS = [];

  // ---- Rendering and focus restoration ------------------------------------------
  function render(focusKey) {
    if (!hasVod() && (app.dest === 'films' || app.dest === 'series')) app.dest = 'home';
    renderRail();
    previewKey = null;
    if (app.dest === 'home') renderHome();
    else if (SCREENS[app.dest]) { const sc = $('.screen'); sc.className = 'screen'; SCREENS[app.dest].render(sc); }
    else renderTodo(app.dest);
    updateHints();
    if (focusKey && FOCUS.to(`[data-key="${focusKey}"]`)) return;
    focusContent();
  }
  function focusContent() {
    if (SCREENS[app.dest] && SCREENS[app.dest].focus) { SCREENS[app.dest].focus(); return; }
    if (app.dest === 'home') {
      const first = $('.screen .track [data-f]') || $('.screen [data-f]');
      if (first) { FOCUS.set(first); return; }
    }
    FOCUS.first($('.screen'));
  }

  function nav(dest) {
    if (dest === app.dest) { focusContent(); return; }
    app.dest = dest;
    render();
  }

  // ---- Layers: options panel, dialogs, placeholder detail -------------------------
  const layers = [];
  function openLayer(html, opts) {
    const o = opts || {};
    const wrap = document.createElement('div');
    wrap.setAttribute('data-layer', '');
    wrap.className = 'layer' + (o.className ? ' ' + o.className : '');
    wrap.innerHTML = `<div class="layer-scrim"></div>${html}`;
    $('#layers').appendChild(wrap);
    const opener = FOCUS.current;
    layers.push({ el: wrap, opener, openerKey: opener && opener.dataset.key, onClose: o.onClose, spec: o.spec });
    updateHints();
    setTimeout(() => { if (!o.focus || !FOCUS.to(o.focus, wrap)) FOCUS.first(wrap); }, 0);
    return wrap;
  }
  function closeLayer(restore) {
    const l = layers.pop();
    if (!l) return;
    l.el.remove();
    if (l.onClose) l.onClose();
    // The opener may have been re-rendered meanwhile (after playback, for example):
    // it is then found again by its key, in the layer now on top or in the screen.
    const scope = layers.length ? layers[layers.length - 1].el : $('.stage');
    if (restore === false) { /* the caller moves the focus */ } else if (l.opener && l.opener.isConnected) FOCUS.set(l.opener);
    else if (l.openerKey && FOCUS.to(`[data-key="${l.openerKey}"]`, scope)) { /* restored by key */ } else focusContent();
    updateHints();
  }

  function optionsFor(el) {
    const kind = el.dataset.kind; const id = el.dataset.id;
    const it = byId[id];
    if (kind === 'cw') {
      return { kicker: 'Continuer', title: it.title, items: [
        ...(S.proposals ? [['▶', `Reprendre la lecture ${NB}`, `resume:${id}`]] : []),
        ['i', 'Voir la fiche', `open:${id}`],
        ...(S.proposals ? [['✓', `Marquer comme vu ${NB}`, `seen:${id}`]] : []),
        ['−', 'Retirer de Continuer', `uncw:${id}`, 'sur tous vos appareils'],
      ] };
    }
    if (kind === 'poster') {
      const inList = app.myList.has(id);
      return { kicker: it.kind === 'film' ? 'Film' : 'Série', title: it.title, items: [
        ['i', 'Voir la fiche', `open:${id}`],
        ...(S.proposals ? [['▶', `${it.kind === 'film' ? 'Lecture' : 'Lire le premier épisode'} ${NB}`, `playvod:${id}`]] : []),
        [inList ? '−' : '+', inList ? 'Retirer de Ma liste' : 'Ajouter à Ma liste', `list:${id}`],
      ] };
    }
    if (kind === 'channel' || kind === 'live-row') {
      const fav = app.favorites.has(id);
      return { kicker: `Chaîne ${it.number}`, title: it.name, items: [
        ['▶', 'Regarder', `play:${id}`],
        ['≡', 'Programme de la chaîne', `guide:${id}`],
        [fav ? '−' : '★', fav ? 'Retirer des favoris' : 'Ajouter aux favoris', `fav:${id}`],
      ] };
    }
    return null;
  }
  function openOptions(el) {
    const o = optionsFor(el);
    if (!o) return;
    const wrap = openLayer(`<div class="panel"><div class="kicker detail">${o.kicker}</div><h3>${esc(o.title)}</h3>
      <div class="list" data-zone="opts" data-axis="y">${o.items.map(([ic, label, act, sub]) => `
        <div class="item" data-f data-kind="option" data-act="${act}"><span class="ic">${ic}</span>${label}${sub ? `<span class="sub">${sub}</span>` : ''}</div>`).join('')}</div></div>`);
    wrap.dataset.optionsFor = el.dataset.key;
  }

  function placeholderDetail(it, mode) {
    const isLive = it.kind === 'channel';
    const p = isLive ? D.nowOn(it) : null;
    const step = isLive ? 2 : 3;
    const title = isLive ? (p ? p.title : it.name) : it.title;
    const what = mode === 'player' ? (isLive ? 'Lecteur direct' : 'Lecteur') : 'Fiche';
    const cw = app.cw.find((c) => c.item.id === it.id);
    const primary = mode === 'player' ? 'Lecture (simulée)' : cw ? `Reprendre à ${dur(cw.positionMin)}` : it.kind === 'series' ? 'Lire S1 · É1' : 'Lecture';
    openLayer(`<div style="position:absolute;inset:0;background:var(--bg)">
      <div class="preview-bg" style="inset:0 0 0 25%">${A.backdrop(isLive ? { hue: it.hue, shape: 2 } : it)}</div>
      <div class="todo" style="top:180px"><div class="kicker detail">${what} · étape ${step} du prototype</div><h1>${esc(title)}</h1>
        <p>${mode === 'player' ? 'Le lecteur complet (barre de lecture, pistes, épisode suivant, bandeau du direct) arrive à l\'étape ' + step + '.' : 'La fiche complète arrive à l\'étape ' + step + '. Le bouton principal est déjà sous le focus à l\'ouverture : un seul OK pour lancer ou reprendre.'}</p>
        <div style="display:flex;gap:20px">
          <div class="btn primary" data-f data-kind="todo" data-act="toast:Lecture simulée — lecteur à l'étape ${step}">▶ ${primary}</div>
          <div class="btn" data-f data-kind="todo" data-act="close">Retour</div></div></div></div>`);
  }

  function sourceSwitcher() {
    openLayer(`<div class="dialog"><h3>Choisir la source</h3><p>Le catalogue, l'accueil et la recherche suivent la source choisie, sur ce téléviseur seulement.</p>
      <div class="list" data-zone="srcs" data-axis="y">${D.sources.map((s) => `
        <div class="item" data-f data-kind="source" data-act="source:${s.id}" data-key="src:${s.id}"><span class="ic">${s.id === app.sourceId ? '✓' : ''}</span>${esc(s.name)}
          <span class="sub">${s.type} · ${count(s.counts.channels)} chaînes${s.counts.films ? ' · films, séries' : ''}</span></div>`).join('')}
        <div class="item" data-f data-kind="source" data-act="stsec:sources"><span class="ic">≡</span>Mes sources</div></div></div>`,
    { focus: `[data-key="src:${app.sourceId}"]` });
  }

  function quitDialog() {
    openLayer(`<div class="dialog"><h3>Quitter Lumo ?</h3><p>La lecture et vos positions sont enregistrées.</p>
      <div class="actions" data-zone="quit" data-axis="x"><div class="btn primary" data-f data-kind="dialog" data-act="close">Rester</div>
      <div class="btn" data-f data-kind="dialog" data-act="quit">Quitter</div></div></div>`);
  }

  // ---- Toast -------------------------------------------------------------------------
  let toastTimer = null;
  function toast(msg) {
    const t = $('.toast');
    t.textContent = msg;
    t.classList.add('is-in');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => t.classList.remove('is-in'), 2600);
  }

  // ---- Actions ---------------------------------------------------------------------
  function neighbourKey(el) {
    const next = el.nextElementSibling && el.nextElementSibling.matches('[data-f]') ? el.nextElementSibling : el.previousElementSibling;
    return next ? next.dataset.key : null;
  }

  function act(action, el) {
    const [verb, arg] = action.split(/:(.*)/s);
    const it = arg && byId[arg];
    const fromOptions = layers.length && layers[layers.length - 1].el.dataset.optionsFor;
    const origin = fromOptions ? $(`[data-key="${fromOptions}"]`) : null;
    switch (verb) {
      case 'nav':
        while (layers.length) closeLayer(false);
        if (TODO[arg] || SCREENS[arg] || arg === 'home') nav(arg);
        break;
      case 'open':
        if (fromOptions) closeLayer(false);
        if (ACTS.detail) ACTS.detail(arg, el, { origin }); else placeholderDetail(it, 'detail');
        break;
      case 'resume': case 'playvod':
        if (fromOptions) closeLayer(false);
        if (S.offline) { toast('La lecture demande une connexion.'); if (origin) FOCUS.set(origin); break; }
        if (origin) FOCUS.set(origin);
        if (ACTS.vod) ACTS.vod(arg, el, { origin, verb }); else placeholderDetail(it, 'player');
        break;
      case 'play':
        if (fromOptions) closeLayer(false);
        if (S.offline) { toast('Le direct demande une connexion.'); if (origin) FOCUS.set(origin); break; }
        if (ACTS.play) ACTS.play(arg, el, { origin }); else placeholderDetail(it, 'player');
        break;
      case 'guide':
        closeLayer(false);
        if (ACTS.guide) ACTS.guide(arg, el, { origin }); else toast('Programme de la chaîne : étape 2.');
        break;
      case 'list': {
        const added = !app.myList.has(arg);
        if (added) app.myList.add(arg); else app.myList.delete(arg);
        const keep = origin && origin.closest('[data-row="list"]') && !added ? neighbourKey(origin) : fromOptions;
        closeLayer(false);
        render(keep);
        toast(added ? 'Ajouté à Ma liste' : 'Retiré de Ma liste');
        break;
      }
      case 'fav': {
        const added = !app.favorites.has(arg);
        if (added) app.favorites.add(arg); else app.favorites.delete(arg);
        closeLayer(false);
        render(added ? `fav:${arg}` : origin ? neighbourKey(origin) : null);
        toast(added ? `${it.name} ajoutée aux favoris` : `${it.name} retirée des favoris`);
        break;
      }
      case 'uncw': case 'seen': {
        const keep = origin ? neighbourKey(origin) : null;
        if (verb === 'seen' && ACTS.markSeen) ACTS.markSeen(arg);
        app.cw = app.cw.filter((c) => c.item.id !== arg);
        closeLayer(false);
        render(keep);
        toast(verb === 'seen' ? 'Marqué comme vu' : 'Retiré de Continuer sur tous vos appareils');
        break;
      }
      case 'switcher': sourceSwitcher(); break;
      case 'source':
        app.sourceId = arg;
        closeLayer(false);
        app.dest = 'home';
        render('rail:source');
        toast(`Source active : ${source().name}`);
        break;
      case 'close': closeLayer(); break;
      case 'quit':
        while (layers.length) closeLayer(false);
        app.closed = true;
        $('#closed').hidden = false;
        FOCUS.set($('#closed [data-f]'));
        break;
      case 'relaunch':
        app.closed = false;
        $('#closed').hidden = true;
        app.dest = 'home';
        render();
        break;
      case 'toast': toast(arg); break;
      default:
        if (ACTS[verb]) ACTS[verb](arg, el, { origin, fromOptions });
        break;
    }
  }

  // ---- Hints at the bottom of the screen ------------------------------------------
  const HINTS = {
    rail: [['▲▼', 'Choisir'], ['OK', 'Ouvrir'], ['▶', 'Revenir au contenu']],
    cw: [['OK', 'Fiche'], ['Menu', 'Options'], ['Retour', 'Menu latéral']],
    poster: [['OK', 'Fiche'], ['Menu', 'Options'], ['Retour', 'Menu latéral']],
    channel: [['OK', 'Regarder'], ['Menu', 'Options'], ['Retour', 'Menu latéral']],
    option: [['OK', 'Valider'], ['Retour', 'Fermer']],
    source: [['OK', 'Choisir'], ['Retour', 'Fermer']],
    dialog: [['◀ ▶', 'Choisir'], ['OK', 'Valider']],
    switcher: [['OK', 'Changer de source']],
  };
  function updateHints() {
    const f = FOCUS.current;
    const h = (f && (HINTS[f.dataset.kind] || (f.dataset.hints && JSON.parse(f.dataset.hints)))) || [['OK', 'Ouvrir'], ['Retour', 'Revenir']];
    $('.hints').hidden = !!(f && f.closest('.player, .vplayer'));
    $('.hints').innerHTML = h.map(([k, t]) => `<span><span class="k">${k}</span>${t}</span>`).join('');
  }

  // ---- Annotations ---------------------------------------------------------------------
  const NEW = (t) => `<b style="color:var(--violet)">Proposition :</b> ${t}`;
  function spec(el) {
    const k = el.dataset.kind;
    const specs = {
      rail: { title: 'Entrée du menu latéral', keys: { '▲ ▼': 'entrée précédente / suivante — le contenu ne change pas (focus ≠ sélection)', 'OK': 'ouvre la destination et entre dans son contenu', '▶': 'revient au contenu, sur la dernière carte quittée', 'Retour': 'hors Accueil : ouvre l\'Accueil ; sur l\'Accueil : propose de quitter' },
        notes: ['Replié en icônes, il s\'ouvre avec ses libellés dès qu\'il a le focus ; le contenu s\'assombrit.', 'Rechercher est en tête du menu.', NEW('Films et Séries disparaissent du menu si la source active n\'en a pas (essayer « Plusieurs sources » puis la playlist de secours). L\'application les garde : décision à prendre.')] },
      cw: { title: 'Carte Continuer', keys: { 'OK': 'ouvre la fiche, avec « Reprendre » déjà sous le focus (OK une seconde fois = lecture)', 'Menu / OK long': 'options : fiche, retirer de Continuer', '◀ ▶': 'carte voisine ; en début de rangée ◀ ouvre le menu latéral', '▲ ▼': 'rangée voisine, carte la plus proche', 'Retour': 'menu latéral' },
        notes: ['Chaque carte se comporte pareil : OK = fiche, Menu = options.', NEW('« Reprendre la lecture » et « Marquer comme vu » dans les options.'), 'La zone d\'aperçu en haut décrit la carte : épisode, position, temps restant.', '« Retirer de Continuer » vaut pour tous les appareils du compte (ADR 0012).'] },
      poster: { title: 'Affiche de film ou de série', keys: { 'OK': 'ouvre la fiche', 'Menu / OK long': 'options : fiche, ajouter ou retirer de Ma liste', '◀ ▶': 'affiche voisine', '▲ ▼': 'rangée voisine', 'Retour': 'menu latéral' },
        notes: ['Un ✓ en coin signale un titre déjà dans Ma liste.', 'L\'aperçu affiche note, genres, durée ou nombre de saisons et le synopsis.', NEW('lancer la lecture depuis les options, sans passer par la fiche.')] },
      channel: { title: 'Carte de chaîne', keys: { 'OK': 'lance le direct', 'Menu / OK long': 'options : regarder, programme de la chaîne, favoris', '◀ ▶': 'chaîne voisine', 'Retour': 'menu latéral' },
        notes: [NEW('un seul panneau d\'options. Dans l\'application, sur une chaîne du Direct, Menu ouvre le programme de la chaîne et OK maintenu les groupes de favoris ; les cartes de l\'accueil n\'ont pas d\'options.'), 'La carte montre le programme en cours et sa progression ; l\'aperçu ajoute l\'horaire et le programme suivant.', 'Hors ligne, les chaînes sont grisées et OK l\'explique au lieu d\'ouvrir un lecteur noir.'] },
      tile: { title: 'Tuile de fin de rangée', keys: { 'OK': 'ouvre la destination correspondante', '◀': 'dernière carte' }, notes: ['En fin de rangée plutôt qu\'en bouton d\'en-tête : pas de ligne de focus supplémentaire entre deux rangées.'] },
      start: { title: 'Raccourci de départ (compte neuf)', keys: { 'OK': 'ouvre la destination' }, notes: [NEW('des cartes avec le nombre de chaînes et de titres, et Rechercher. L\'application affiche « Rien ici pour l\'instant » et trois boutons : Direct, Films, Séries.'), 'Remplace Continuer, Ma liste et les favoris tant qu\'il n\'y a rien à y mettre : un accueil vide ne doit jamais être une impasse.'] },
      banner: { title: 'Action du bandeau', keys: { 'OK': 'ouvre Mes sources' }, notes: ['Seul cas où le bandeau est un arrêt : quand il propose une action. Un bandeau d\'information n\'est jamais focalisable.'] },
      switcher: { title: 'Source active', keys: { 'OK': 'ouvre le choix de la source' }, notes: ['Avec une seule source, c\'est un texte, pas un arrêt.', 'Changer de source revient à l\'accueil de la nouvelle source.'] },
      option: { title: 'Option du panneau', keys: { '▲ ▼': 'option voisine', 'OK': 'exécute et ferme', 'Retour': 'ferme, le focus revient sur la carte' } },
      source: { title: 'Source dans le choix', keys: { 'OK': 'rend la source active', 'Retour': 'ferme sans rien changer' } },
      dialog: { title: 'Bouton de dialogue', keys: { '◀ ▶': 'bouton voisin', 'OK': 'valide' }, notes: ['Le focus s\'ouvre sur l\'action sans risque (« Rester »).'] },
      todo: { title: 'Bouton', keys: { 'OK': 'active', 'Retour': 'ferme' } },
    };
    return specs[k] || (SPECS[k] ? (typeof SPECS[k] === 'function' ? SPECS[k](el) : SPECS[k]) : null);
  }
  function screenSpec() {
    const top = layers[layers.length - 1];
    if (top && top.spec) return top.spec();
    if (layers.length) return { title: 'Couche modale', notes: ['Le focus ne peut pas en sortir ; Retour la ferme et rend le focus à l\'élément qui l\'a ouverte.'] };
    if (SCREENS[app.dest] && SCREENS[app.dest].spec) return SCREENS[app.dest].spec();
    if (app.dest !== 'home') return { title: TODO[app.dest].title, notes: ['Écran prévu à une étape suivante.'] };
    return { title: 'Accueil', notes: [
      'La zone d\'aperçu, en haut, décrit en permanence la carte sous le focus : on sait ce qu\'on va ouvrir avant d\'appuyer.',
      'La rangée qui a le focus remonte toujours au même endroit, juste sous l\'aperçu ; la suivante dépasse pour montrer qu\'il y a une suite.',
      'Ordre : Continuer, Ma liste, Favoris, En direct maintenant (les chaînes regardées, puis celles qui ont un programme en cours), Films, Séries. Une rangée vide n\'existe pas.',
      NEW('« Films ajoutés récemment », « Les mieux notés » (US-029) et « Pour commencer » : cocher « Montrer ce qui n\'est pas livré » dans les états simulés.'),
      'Retour depuis le contenu ouvre le menu latéral ; depuis le menu, il propose de quitter.',
    ] };
  }

  // ---- Simulated states -------------------------------------------------------------
  function onState(state, changed) {
    if (changed === 'syncing') {
      clearInterval(app.sync.timer);
      if (state.syncing) {
        app.sync.done = 39800;
        app.sync.timer = setInterval(() => {
          app.sync.done = Math.min(app.sync.total, app.sync.done + 2650);
          const b = $('.banner.info');
          if (b) {
            b.querySelector('.bar i').style.width = Math.round((app.sync.done / app.sync.total) * 100) + '%';
            b.querySelector('.count').textContent = `${count(app.sync.done)} / ${count(app.sync.total)} films`;
          }
          if (app.sync.done >= app.sync.total) {
            clearInterval(app.sync.timer);
            PROTO.setState('syncing', false);
            toast('Catalogue prêt : films et séries sont disponibles.');
          }
        }, 400);
      }
    }
    if (changed === 'multiSource' && !state.multiSource) app.sourceId = 'src1';
    let handled = false;
    STATE_HOOKS.forEach((h) => { if (h(state, changed)) handled = true; });
    if (app.closed || handled) return;
    const key = FOCUS.current && FOCUS.current.dataset.key;
    while (layers.length) closeLayer(false);
    render(key);
  }

  window.TV = {
    app, byId, NB, NEW, S, $, esc, hm, dur, count, icon, hasVod, source,
    SCREENS, ACTS, SPECS, HINTS, STATE_HOOKS,
    openLayer, closeLayer, layers, toast, render, nav, focusContent, optionsFor,
  };

  // ---- Wiring ------------------------------------------------------------------------
  function init() {
    PROTO.init({
      width: 1920, height: 1080, title: 'Android TV — application complète (étapes 1-5 : toute l\'application)',
      states: [
        { id: 'proposals', label: 'Montrer ce qui n\'est pas livré', group: 'Propositions', help: 'Tris, « À l\'antenne », « Les mieux notés », « Effacer l\'historique »… Décoché : l\'application telle qu\'elle est' },
        ...(window.TV_EXTRA_STATES || []),
        { id: 'newAccount', label: 'Compte neuf (rien regardé, rien enregistré)', group: 'Compte' },
        { id: 'multiSource', label: 'Plusieurs sources sur le compte', group: 'Compte' },
        { id: 'syncing', label: 'Premier téléchargement du catalogue', group: 'Source', help: 'Le direct est prêt, films et séries arrivent' },
        { id: 'sourceError', label: 'La source ne répond plus', group: 'Source' },
        { id: 'offline', label: 'Téléviseur hors ligne', group: 'Réseau' },
      ],
      onState,
      spec,
      screenSpec,
    });
    FOCUS.init($('.stage'));
    FOCUS.onBack = (el) => {
      if (app.closed) return;
      if (layers.length) { closeLayer(); return; }
      if (el && el.closest('.rail')) {
        if (app.dest !== 'home') { app.dest = 'home'; render('rail:home'); } else quitDialog();
        return;
      }
      const active = $(`.rail [data-key="rail:${app.dest}"]`) || $('.rail [data-f]');
      FOCUS.set(active);
    };
    const stage = $('.stage');
    stage.addEventListener('f:ok', (e) => {
      const el = e.target.closest('[data-act]');
      if (el) act(el.dataset.act, el);
    });
    const openMenu = (e) => {
      const el = e.target.closest('[data-kind]');
      if (el && optionsFor(el)) { e.preventDefault(); openOptions(el); }
    };
    window.TV.openOptions = openOptions;
    stage.addEventListener('f:long', openMenu);
    stage.addEventListener('f:menu', openMenu);
    document.addEventListener('focus:changed', (e) => {
      const el = e.detail.el;
      $('.rail').classList.toggle('is-open', !!el.closest('.rail'));
      if (el.closest('.screen.home')) {
        scrollTo(el);
        updatePreview(el);
      }
      if (SCREENS[app.dest] && SCREENS[app.dest].onFocus && el.closest('.screen')) SCREENS[app.dest].onFocus(el);
      updateHints();
    });
    const tick = () => { $('.clock').textContent = hm(Date.now()); };
    tick(); setInterval(tick, 15000);
    render();
  }
  // Other files register their screens on DOMContentLoaded too; init runs after them.
  document.addEventListener('DOMContentLoaded', () => setTimeout(init, 0));
})();
