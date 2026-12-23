/*
 * Lumo prototype — Android TV, step 4: Search (on-screen keyboard, dictation,
 * live results) and Ma bibliothèque (Ma liste, favourite channels that can be
 * reordered, history).
 */
(function () {
  'use strict';

  const D = window.LUMO;
  const A = window.ART;
  const T = window.TV;
  const { S, $, esc } = T;
  const V = T.vodApi;

  // ---- Shared: sections of horizontal tracks, scrolled like the home screen -------
  function sectionsHtml(sections, empty) {
    if (!sections.length) return empty || '';
    return sections.map((s) => `<section class="ls" data-sec="${s.id}">
      <div class="ls-h"><h2>${s.title}</h2>${s.count != null ? `<span class="count">${s.count}</span>` : ''}${s.note ? `<span class="note">${s.note}</span>` : ''}</div>
      <div class="ls-vp"><div class="ls-track${s.wrap ? ' wrap' : ''}" data-zone="sec:${s.id}" data-axis="x"${s.row ? ` data-row="${s.row}"` : ''}>${s.cards}</div></div></section>`).join('');
  }
  function scrollSections(el) {
    const sec = el.closest('.ls');
    const box = sec && sec.parentElement;
    if (!box) return;
    const secs = [...box.querySelectorAll(':scope > .ls')];
    const i = secs.indexOf(sec);
    box.style.transform = `translateY(${-(i > 0 ? sec.offsetTop - 30 : 0)}px)`;
    secs.forEach((s, j) => s.classList.toggle('is-past', j < i));
    const track = el.parentElement;
    if (!track.classList.contains('ls-track') || track.classList.contains('wrap')) return;
    const first = track.firstElementChild;
    const x = Math.max(0, el.offsetLeft - first.offsetLeft - (el.offsetWidth + 24));
    const max = Math.max(0, track.scrollWidth - track.parentElement.clientWidth + 40);
    track.style.transform = `translateX(${-Math.min(x, max)}px)`;
  }
  const poster = (it, prefix) => V.gridCard(it, prefix);
  function channelCard(ch, prefix, hit) {
    const p = D.nowOn(ch);
    const pct = p ? Math.round(((Date.now() - p.start) / (p.end - p.start)) * 100) : 0;
    return `<div class="card channel${S.offline ? ' is-dim' : ''}" data-f data-kind="channel" data-key="${prefix}:${ch.id}" data-id="${ch.id}" data-act="play:${ch.id}">
      <div class="frame"><div class="top">${A.logo(ch)}<div><div class="num">${ch.number}</div><div class="name">${esc(ch.name)}</div></div></div>
      <div class="prog">${p ? (hit ? `<b>${esc(p.title)}</b>` : esc(p.title)) : 'Pas de programme annoncé'}</div>${p ? `<div class="bar"><i style="width:${pct}%"></i></div>` : ''}</div></div>`;
  }
  const sourceChannels = () => (T.app.sourceId === 'src1' ? D.channels : D.channels.slice(0, T.source().counts.channels));

  // ---- Search engine: accents and case ignored, every word must start a word -----
  const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
  const words = (s) => norm(s).split(/[^a-z0-9]+/).filter(Boolean);
  function score(text, q) {
    const t = norm(text); const qs = words(q);
    if (!qs.length) return 0;
    const ws = words(text);
    if (!qs.every((x) => ws.some((w) => w.startsWith(x)))) return 0;
    return t.startsWith(norm(q).trim()) ? 3 : ws[0].startsWith(qs[0]) ? 2 : 1;
  }
  // Delivered: the text anywhere in the name, nothing else (contract, `q`).
  const within = (text, q) => (norm(text).includes(norm(q)) ? 1 : 0);
  function search(q) {
    const chans = sourceChannels();
    const vod = T.hasVod() && !S.syncing;
    const num = S.proposals && /^\d+$/.test(q.trim()) ? +q.trim() : null;
    const rank = (list, f) => list.map((i) => [(S.proposals ? score : within)(f(i), q), i]).filter((x) => x[0]).sort((a, b) => b[0] - a[0]).map((x) => x[1]);
    const channels = num != null ? chans.filter((c) => String(c.number).startsWith(String(num))) : rank(chans, (c) => c.name);
    const films = vod && num == null ? rank(D.films, (f) => (S.proposals ? `${f.title} ${f.genres.join(' ')}` : f.title)) : [];
    const series = vod && num == null ? rank(D.series, (s) => (S.proposals ? `${s.title} ${s.genres.join(' ')}` : s.title)) : [];
    const onNow = S.proposals && num == null ? chans.filter((c) => { const p = D.nowOn(c); return p && score(p.title, q); }) : [];
    return { channels, films, series, onNow };
  }

  // ---- Search screen -------------------------------------------------------------
  const srch = { q: '', recent: ['brigade', 'phare', 'sport'], timer: null, filter: 'all' };
  // Filters: chosen before or after typing, kept while typing. « Tout » shows short rows
  // ending with a « Tout voir » card; a type shows every match in a grid.
  const FILTERS = [['all', 'Tout'], ['ch', 'Chaînes'], ['fi', 'Films'], ['se', 'Séries'], ['now', 'À l\'antenne']];
  const ROW_MAX = { ch: 12, fi: 12, se: 12, now: 12 };
  const NOUN = { ch: ['chaîne', 'chaînes'], fi: ['film', 'films'], se: ['série', 'séries'], now: ['programme en cours', 'programmes en cours'] };
  const PH = { all: 'Titre ou chaîne…', ch: 'Nom de chaîne…', fi: 'Titre de film…', se: 'Titre de série…' };
  const PH_NEW = { all: 'Titre, chaîne, numéro, genre…', ch: 'Nom ou numéro de chaîne…', fi: 'Titre ou genre de film…', se: 'Titre ou genre de série…', now: 'Programme en cours…' };
  const KEYS = ['a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', 'j', 'k', 'l', 'm', 'n', 'o', 'p', 'q', 'r', 's', 't', 'u',
    'v', 'w', 'x', 'y', 'z', '\'', '-', '1', '2', '3', '4', '5', '6', '7', '8', '9', '0'];

  function renderSearch(screen) {
    screen.classList.add('search');
    screen.innerHTML = `
      <div class="s-left">
        <div class="s-field"><span class="s-ico">⌕</span><span class="s-q"></span><i class="caret"></i></div>
        <div class="kb" data-zone="kb" data-remember>${KEYS.map((k) => `<div class="key" data-f data-kind="kb" data-ch="${esc(k)}" data-key="kb:${esc(k)}">${esc(k)}</div>`).join('')}
          <div class="key wide" data-f data-kind="kb-act" data-act="kbspace" data-key="kb:space">Espace</div>
          <div class="key wide" data-f data-kind="kb-act" data-act="kbdel" data-key="kb:del" title="Effacer">⌫</div>
        </div>
        <div class="kb-row" data-zone="kb2" data-axis="x">
          <div class="btn" data-f data-kind="kb-act" data-act="kbvoice" data-key="kb:voice">🎤 Dicter</div>
          <div class="btn" data-f data-kind="kb-act" data-act="kbclear" data-key="kb:clear">Tout effacer</div>
        </div>
        <p class="s-scope">Dans <b>${esc(T.source().name)}</b> · les accents ne comptent pas</p>
      </div>
      <div class="s-res"><div class="s-filters" data-zone="sfil" data-axis="x" data-entry=".is-sel"></div><div class="s-res-vp"><div class="s-res-in"></div></div></div>`;
    updateQuery();
  }
  function updateQuery() {
    const q = $('.s-q');
    if (!q) return;
    q.innerHTML = srch.q ? esc(srch.q) : `<span class="ph">${(S.proposals ? PH_NEW : PH)[srch.filter]}</span>`;
    clearTimeout(srch.timer);
    srch.timer = setTimeout(renderResults, srch.q ? 350 : 0);
  }
  const cardsOf = (id, list) => list.map((i) => (id === 'ch' ? channelCard(i, 'sc') : id === 'now' ? channelCard(i, 'sn', true) : poster(i, id === 'fi' ? 'sf' : 'ss'))).join('');
  const noun = (id, n) => NOUN[id][n > 1 ? 1 : 0];
  function renderFilters(r) {
    const bar = $('.s-filters');
    if (!bar) return;
    const vod = T.hasVod();
    const n = r ? { all: r.channels.length + r.films.length + r.series.length + r.onNow.length, ch: r.channels.length, fi: r.films.length, se: r.series.length, now: r.onNow.length } : null;
    bar.innerHTML = FILTERS.filter(([id]) => S.proposals || id !== 'now').filter(([id]) => vod || (id !== 'fi' && id !== 'se')).map(([id, l]) =>
      `<div class="pill${srch.filter === id ? ' is-sel' : ''}${n && !n[id] ? ' is-zero' : ''}" data-f data-kind="s-filter" data-act="sfilter:${id}" data-key="sf:${id}" data-down=".s-res-in [data-f]">${l}${n ? ` <span class="n">${n[id]}</span>` : ''}${id === 'now' ? ` ${T.NB}` : ''}</div>`).join('');
  }
  function renderResults() {
    const box = $('.s-res-in');
    if (!box) return;
    box.style.transform = '';
    const q = srch.q.trim();
    const f = srch.filter;
    if (!q) {
      renderFilters(null);
      const kind = f === 'se' ? D.series : D.films;
      const top = kind.slice().sort((a, b) => b.rating - a.rating).slice(0, 12);
      box.innerHTML = sectionsHtml([
        { id: 'recent', title: 'Recherches récentes', cards: srch.recent.map((r) => `<div class="chip" data-f data-kind="s-chip" data-act="srecent:${esc(r)}" data-key="sr:${esc(r)}">↺ ${esc(r)}</div>`).join('') },
        ...(S.proposals && T.hasVod() && (f === 'all' || f === 'fi' || f === 'se') ? [{ id: 'top', title: `${f === 'se' ? 'Les séries les mieux notées' : 'Les films les mieux notés'} ${T.NB}`, cards: top.map((i) => poster(i, 'st')).join('') }] : []),
      ]);
      return;
    }
    const r = search(q);
    renderFilters(r);
    const lists = { ch: r.channels, fi: r.films, se: r.series, now: r.onNow };
    const titles = { ch: 'Chaînes', fi: 'Films', se: 'Séries', now: 'En ce moment à l\'antenne' };
    const partial = S.syncing && T.hasVod() && f !== 'ch' && f !== 'now' ? '<p class="s-note">Films et séries en cours de téléchargement : ils apparaîtront dans les résultats dès la fin.</p>' : '';
    const noneAt = `<div class="s-empty"><h2>Aucun résultat pour « ${esc(q)} »</h2>
      <p>Rien dans ${esc(T.source().name)} ne porte ce nom. Essayez moins de lettres, ou une autre orthographe.</p></div>`;
    if (f === 'all') {
      const secs = ['ch', 'fi', 'se', 'now'].filter((id) => lists[id].length).map((id) => {
        const all = lists[id]; const shown = all.slice(0, ROW_MAX[id]);
        const more = all.length > shown.length ? `<div class="card see-all${id === 'ch' || id === 'now' ? ' wide' : ''}" data-f data-kind="s-more" data-act="sfilter:${id}:${shown.length}" data-key="sm:${id}"><b>Tout voir</b><span>${all.length} résultats</span></div>` : '';
        return { id, title: titles[id], count: all.length, cards: cardsOf(id, shown) + more };
      });
      box.innerHTML = partial + sectionsHtml(secs, noneAt);
      return;
    }
    const list = lists[f];
    if (!list.length) {
      const others = ['ch', 'fi', 'se', 'now'].filter((id) => lists[id].length);
      box.innerHTML = partial + (others.length ? `<div class="s-empty"><h2>${{ ch: 'Aucune chaîne', fi: 'Aucun film', se: 'Aucune série', now: 'Aucun programme en cours' }[f]} pour « ${esc(q)} »</h2>
        <p>Mais ${others.map((id) => `${lists[id].length} ${noun(id, lists[id].length)}`).join(', ')} : choisissez « Tout » ou un autre filtre au-dessus.</p></div>` : noneAt);
      return;
    }
    box.innerHTML = partial + `<section class="ls s-grid-sec" data-sec="${f}"><div class="ls-h"><h2>${titles[f]}</h2><span class="count">${list.length}</span></div>
      <div class="ls-vp"><div class="ls-track wrap s-grid${f === 'ch' || f === 'now' ? ' chans' : ''}" data-zone="sgrid" data-row="sgrid">${cardsOf(f, list)}</div></div></section>`;
  }
  function type(ch) {
    if (srch.q.length >= 40) return;
    srch.q += ch;
    updateQuery();
  }
  function remember() {
    const q = srch.q.trim().toLowerCase();
    if (q.length < 2) return;
    srch.recent = [q, ...srch.recent.filter((x) => x !== q)].slice(0, 6);
  }

  T.SCREENS.search = {
    render: renderSearch,
    focus() { if (!FOCUS.to('.kb [data-key="kb:a"]')) FOCUS.first($('.screen')); },
    onFocus(el) {
      if (el.closest('.s-grid')) {
        // Grid of one type: scroll by rows so the focused row stays in view.
        const box = $('.s-res-in');
        box.style.transform = `translateY(${-Math.max(0, el.offsetTop - 120)}px)`;
      } else if (el.closest('.s-res-in')) scrollSections(el);
    },
    spec() {
      return { title: 'Rechercher', notes: [
        'Clavier alphabétique à gauche, résultats à droite qui se mettent à jour pendant la saisie (0,35 s après la dernière lettre) : pas de bouton « Valider ».',
        'Une recherche porte sur le nom des chaînes et le titre des films et des séries, dans la source active.',
        'Accents et majuscules ignorés : « ete » trouve « Été ».',
        '▶ depuis la dernière colonne du clavier mène aux résultats ; Retour depuis les résultats revient au clavier, la saisie est conservée.',
        'Filtres Tout · Chaînes · Films · Séries au-dessus des résultats, avec le nombre de résultats de chacun. On peut filtrer avant de taper (« Films », puis le titre) ou après ; le filtre reste pendant la saisie.',
        'En « Tout », chaque rangée est courte et finit par une carte « Tout voir » qui ouvre le filtre correspondant. Un filtre montre tous les résultats en grille.',
        T.NEW('filtre « À l\'antenne » (US-030), recherche par genre et par numéro de chaîne, « les mieux notés » avant la saisie (US-029), et « Tout voir » qui arrive sur le premier titre pas encore affiché.'),
        'Au retour d\'une fiche, la saisie, les résultats et le focus sont là où on les a laissés.',
        'Un clavier physique tape directement ; la touche de dictée de la télécommande est simulée par « Dicter ».',
      ] };
    },
  };

  // ---- Ma bibliothèque -----------------------------------------------------------
  const lib = { tab: 'list', filter: 'all', moving: null };
  const listItems = () => {
    const all = [...T.app.myList].reverse().map((id) => T.byId[id]).filter(Boolean);
    return lib.filter === 'all' ? all : all.filter((i) => (lib.filter === 'film' ? i.kind === 'film' : i.kind === 'series'));
  };
  const favChannels = () => [...T.app.favorites].map((id) => T.byId[id]).filter((c) => c && sourceChannels().includes(c));

  function libTabs() {
    const tab = (id, label, n) => `<div class="tab${lib.tab === id ? ' is-sel' : ''}" data-f data-kind="lib-tab" data-act="libtab:${id}" data-key="lt:${id}">${label}${n != null ? ` <span class="n">${n}</span>` : ''}</div>`;
    return `<div class="live-tabs lib-tabs" data-zone="lib-tabs" data-axis="x" data-entry=".is-sel">
      ${T.hasVod() ? tab('list', 'Ma liste', T.app.myList.size) : ''}${tab('fav', 'Chaînes favorites', favChannels().length)}${tab('hist', 'Historique')}</div>`;
  }

  function renderLibrary(screen) {
    if (!T.hasVod() && lib.tab === 'list') lib.tab = 'fav';
    screen.classList.add('library');
    let body = '';
    if (lib.tab === 'list') {
      const items = listItems();
      const pill = (id, l) => `<div class="pill${lib.filter === id ? ' is-sel' : ''}" data-f data-kind="lib-pill" data-act="libfilter:${id}" data-key="lp:${id}" data-down=".lib .vg-grid [data-f]">${l}</div>`;
      body = `<div class="lib-bar" data-zone="lib-bar" data-axis="x" data-entry=".is-sel">${pill('all', 'Tout')}${pill('film', 'Films')}${pill('series', 'Séries')}<span class="lib-note">Les derniers ajouts en premier · même liste sur tous vos appareils</span></div>
        <div class="vg-info"></div>
        ${items.length ? `<div class="vg-vp lib-vp"><div class="vg-grid" data-zone="libgrid" data-row="list">${items.map((i) => poster(i, 'll')).join('')}</div></div>`
          : `<div class="lib-empty"><h2>${lib.filter === 'all' ? 'Ma liste est vide' : 'Rien dans ce filtre'}</h2><p>Sur la fiche d'un film ou d'une série, « + Ma liste » l'enregistre ici. La touche Menu sur une affiche le propose aussi.</p>
            <div class="btn primary" data-f data-kind="lib-btn" data-act="nav:films">Parcourir les films</div></div>`}`;
    } else if (lib.tab === 'fav') {
      const favs = favChannels();
      body = `<div class="lib-bar"><span class="lib-note">${lib.moving ? '<b>Déplacement</b> : ▲ ▼ pour changer la place, OK pour la poser' : 'Cet ordre est celui de l\'accueil, de la catégorie Favoris et du zapping. Menu sur une chaîne pour la déplacer.'}</span></div>
        ${favs.length ? `<div class="fav-vp"><div class="fav-list" data-zone="favs" data-axis="y" data-remember>${favs.map((c, i) => favRow(c, i)).join('')}
          <div class="fav-add" data-f data-kind="lib-btn" data-act="nav:live" data-key="fav:add">+ Ajouter des chaînes depuis le Direct</div></div></div>`
          : `<div class="lib-empty"><h2>Aucune chaîne favorite</h2><p>Dans le Direct, la touche Menu sur une chaîne propose « Ajouter aux favoris ». Les favoris passent en tête de l'accueil et du zapping.</p>
            <div class="btn primary" data-f data-kind="lib-btn" data-act="nav:live">Ouvrir le Direct</div></div>`}`;
    } else {
      const cw = T.hasVod() ? T.app.cw : [];
      const seen = [...V.vod.seen].map((id) => T.byId[id]).filter((i) => i && i.kind === 'film');
      const recent = (T.liveState ? T.liveState.recent : []).map((id) => T.byId[id]).filter((c) => c && sourceChannels().includes(c));
      const secs = [];
      if (cw.length) secs.push({ id: 'cw', title: 'En cours', count: cw.length, cards: cw.map(cwCard).join('') });
      if (recent.length) secs.push({ id: 'rc', title: 'Chaînes regardées récemment', count: recent.length, cards: recent.map((c) => channelCard(c, 'hr')).join('') });
      if (seen.length) secs.push({ id: 'seen', title: 'Films vus', count: seen.length, cards: seen.map((i) => poster(i, 'hs')).join('') });
      body = `<div class="lib-bar" data-zone="lib-bar2" data-axis="x"><span class="lib-note">L'historique est propre à votre compte et suit la source active.</span>
          ${secs.length && S.proposals ? `<div class="btn small" data-f data-kind="lib-btn" data-act="histclear" data-key="hist:clear">Effacer l'historique ${T.NB}</div>` : ''}</div>
        ${secs.length ? `<div class="lib-secs"><div class="lib-secs-in">${sectionsHtml(secs)}</div></div>`
          : '<div class="lib-empty"><h2>Rien pour l\'instant</h2><p>Ce que vous regardez apparaît ici : films et épisodes en cours, chaînes récentes, films terminés.</p></div>'}`;
    }
    screen.innerHTML = libTabs() + body;
  }
  function favRow(c, i) {
    const p = D.nowOn(c);
    return `<div class="fav-row${lib.moving === c.id ? ' is-moving' : ''}" data-f data-kind="fav-row" data-id="${c.id}" data-key="fr:${c.id}" data-act="${lib.moving ? 'favdrop' : `play:${c.id}`}">
      <span class="pos mono">${i + 1}</span>${A.logo(c)}<span class="body"><span class="name">${esc(c.name)} <small class="mono">${c.number}</small></span>
      <span class="prog">${p ? esc(p.title) : 'Pas de programme annoncé'}</span></span>${lib.moving === c.id ? '<span class="mv">▲▼</span>' : ''}</div>`;
  }
  function cwCard(e) {
    const it = e.item;
    const total = e.episode ? e.episode.duration : it.duration;
    const pct = Math.round((e.positionMin / total) * 100);
    const sub = e.episode ? `${V.label(e.episode)} · ${e.positionMin ? `reste ${T.dur(total - e.positionMin)}` : 'épisode suivant'}` : `Reste ${T.dur(total - e.positionMin)}`;
    return `<div class="card cw" data-f data-kind="cw" data-key="hc:${it.id}" data-id="${it.id}" data-act="open:${it.id}">
      <div class="frame">${A.still(it)}<div class="meta"><div class="t">${esc(it.title)}</div><div class="s">${sub}</div>
      <div class="bar"><i style="width:${pct}%"></i></div></div></div></div>`;
  }
  function scrollFav(el) {
    const box = el.closest('.fav-list');
    if (!box) return;
    const rows = [...box.children];
    const i = rows.indexOf(el);
    const h = 104;
    const max = Math.max(0, rows.length * h - box.parentElement.clientHeight + 30);
    box.style.transform = `translateY(${-Math.min(max, Math.max(0, (i - 3) * h))}px)`;
  }
  function moveFav(dir) {
    const ids = [...T.app.favorites];
    const i = ids.indexOf(lib.moving);
    const j = i + dir;
    if (j < 0 || j >= ids.length) return;
    [ids[i], ids[j]] = [ids[j], ids[i]];
    T.app.favorites = new Set(ids);
    const box = $('.fav-list');
    const a = box.querySelector(`[data-key="fr:${ids[j]}"]`); const b = box.querySelector(`[data-key="fr:${ids[i]}"]`);
    if (dir < 0) box.insertBefore(a, b); else box.insertBefore(b, a);
    [...box.querySelectorAll('.fav-row .pos')].forEach((p, k) => { p.textContent = k + 1; });
    scrollFav(a);
  }

  T.SCREENS.library = {
    render: renderLibrary,
    focus() {
      if (lib.tab === 'fav' && FOCUS.to('.fav-list [data-f]')) return;
      if (!FOCUS.to('.vg-grid [data-f]') && !FOCUS.to('.lib-secs [data-f]') && !FOCUS.to('.lib-empty [data-f]')) FOCUS.to(`[data-key="lt:${lib.tab}"]`);
    },
    onFocus(el) {
      if (el.closest('.lib-secs')) scrollSections(el);
      if (el.dataset.kind === 'fav-row') scrollFav(el);
      const info = $('.library .vg-info');
      if (info) {
        if (el.closest('.vg-grid')) {
          const grid = el.parentElement;
          const row = Math.floor([...grid.children].indexOf(el) / 7);
          grid.style.transform = `translateY(${-Math.max(0, row - 1) * 338}px)`;
          const it = T.byId[el.dataset.id];
          info.innerHTML = `<b>${esc(it.title)}</b><span>${it.kind === 'film' ? 'Film' : 'Série'} · ${it.year} · ${it.genres.join(', ')}</span>`;
        } else info.innerHTML = '';
      }
    },
    spec() {
      const notes = {
        list: ['Ma liste : les derniers ajouts en premier, filtre Tout / Films / Séries.', 'Menu sur une affiche : « Retirer de Ma liste » ; le focus passe à l\'affiche voisine, la grille se resserre.'],
        fav: [T.NEW('une seule liste, numérotée. L\'application range les favoris en groupes : une colonne de groupes, une grille de chaînes, et des options pour les deux.'), 'Liste verticale numérotée : la place d\'une chaîne est celle qu\'elle a au zapping et sur l\'accueil.', 'Réorganiser sans glisser-déposer : Menu → Déplacer, puis ▲ ▼, puis OK (Retour annule).', 'Une chaîne retirée disparaît tout de suite, le focus reste à sa place.'],
        hist: ['En cours, chaînes récentes, films vus : ce qui sert à reprendre, pas un journal complet.', T.NEW('« Effacer l\'historique », qui demande confirmation et dit ce qui est effacé. Aucune opération du contrat ne le permet (H1, api-gaps.md).')],
      };
      return { title: 'Ma bibliothèque', notes: ['Trois onglets, et non trois destinations du menu latéral : tout ce que l\'on garde est au même endroit.', ...notes[lib.tab]] };
    },
  };

  // ---- Actions ---------------------------------------------------------------------------
  const A_ = T.ACTS;
  A_.kbspace = () => { if (srch.q && !srch.q.endsWith(' ')) type(' '); };
  A_.kbdel = () => { srch.q = srch.q.slice(0, -1); updateQuery(); };
  A_.kbclear = () => { srch.q = ''; updateQuery(); };
  A_.srecent = (q) => { srch.q = q; updateQuery(); };
  A_.sfilter = (arg) => {
    const [id, from] = arg.split(':');
    srch.filter = id;
    clearTimeout(srch.timer);
    updateQuery(); clearTimeout(srch.timer); renderResults();
    if (from != null && S.proposals) {
      // From « Tout voir »: land on the first title the row did not show.
      const cards = [...document.querySelectorAll('.s-grid [data-f]')];
      FOCUS.set(cards[+from] || cards[0]);
    } else FOCUS.to(`[data-key="sf:${id}"]`);
  };
  A_.kbvoice = () => {
    const phrases = ['brigade', 'le phare', 'sport', 'comédie'];
    const said = phrases[Math.floor(Math.random() * phrases.length)];
    const wrap = T.openLayer(`<div class="voice"><div class="mic"><i></i>🎤</div><h3>Parlez maintenant…</h3><p class="heard"></p><p class="detail">Simulation : la dictée de la télécommande (bouton micro) aboutit ici.</p>
      <div class="actions" data-zone="voice" data-axis="x"><div class="btn" data-f data-kind="dialog" data-act="close">Annuler</div></div></div>`);
    let i = 0;
    const t = setInterval(() => {
      if (!wrap.isConnected) { clearInterval(t); return; }
      i++;
      wrap.querySelector('.heard').textContent = said.slice(0, Math.min(said.length, i * 3));
      if (i * 3 >= said.length + 6) {
        clearInterval(t);
        T.closeLayer();
        srch.q = said; updateQuery();
        T.toast(`Recherche : « ${said} »`);
      }
    }, 220);
  };
  A_.libtab = (tab) => {
    lib.tab = tab; lib.moving = null;
    while (T.layers.length) T.closeLayer(false);
    if (T.app.dest !== 'library') { T.app.dest = 'library'; T.render(); } else T.render(`lt:${tab}`);
  };
  A_.libfilter = (f) => { lib.filter = f; T.render(`lp:${f}`); };
  A_.favmove = (id) => {
    T.closeLayer(false);
    lib.moving = id; lib.before = [...T.app.favorites];
    T.render(`fr:${id}`);
  };
  A_.favdrop = () => {
    const id = lib.moving;
    lib.moving = null;
    T.render(`fr:${id}`);
    T.toast('Ordre des favoris enregistré');
  };
  A_.favremove = (id) => {
    const el = $(`[data-key="fr:${id}"]`);
    const next = el && (el.nextElementSibling && el.nextElementSibling.dataset.kind === 'fav-row' ? el.nextElementSibling : el.previousElementSibling);
    T.app.favorites.delete(id);
    T.closeLayer(false);
    T.render(next ? next.dataset.key : null);
    T.toast(`${T.byId[id].name} retirée des favoris`);
  };
  A_.histclear = () => {
    T.openLayer(`<div class="dialog"><h3>Effacer l'historique ?</h3><p>Les films et épisodes en cours, les chaînes récentes et les films vus seront effacés sur tous vos appareils. Ma liste et vos favoris ne changent pas.</p>
      <div class="actions" data-zone="hc" data-axis="x"><div class="btn primary" data-f data-kind="dialog" data-act="close">Annuler</div><div class="btn" data-f data-kind="dialog" data-act="histclearok">Effacer</div></div></div>`);
  };
  A_.histclearok = () => {
    T.app.cw.length = 0;
    V.vod.seen.clear();
    Object.keys(V.vod.pos).forEach((k) => delete V.vod.pos[k]);
    if (T.liveState) T.liveState.recent = [];
    T.closeLayer(false);
    T.render('lt:hist');
    T.toast('Historique effacé');
  };

  // Typing: keys of the on-screen keyboard, and a physical keyboard on the search screen.
  document.addEventListener('f:ok', (e) => {
    const el = e.target;
    if (el.dataset && el.dataset.kind === 'kb') type(el.dataset.ch);
  });
  window.addEventListener('keydown', (e) => {
    if (T.app.dest !== 'search' || T.layers.length || e.ctrlKey || e.metaKey || e.altKey) return;
    if (/^[a-zA-Z0-9'\- ]$/.test(e.key) || /^[à-ÿÀ-ß]$/.test(e.key)) {
      e.preventDefault(); e.stopImmediatePropagation();
      if (e.key === ' ') A_.kbspace(); else type(e.key.toLowerCase());
    }
  }, true);
  // Opening a result remembers the query; Back from the results returns to the keyboard.
  document.addEventListener('f:ok', (e) => { if (e.target.closest && e.target.closest('.s-res') && e.target.dataset.kind !== 's-chip') remember(); }, true);
  document.addEventListener('f:back', (e) => {
    if (T.layers.length) return;
    const el = e.target;
    if (el.closest && el.closest('.s-res')) { e.preventDefault(); FOCUS.to('.kb [data-f].is-last') || FOCUS.to('.kb [data-key="kb:a"]'); return; }
    if (lib.moving && el.dataset && el.dataset.kind === 'fav-row') {
      e.preventDefault();
      T.app.favorites = new Set(lib.before);
      const id = lib.moving; lib.moving = null;
      T.render(`fr:${id}`);
      T.toast('Déplacement annulé');
    }
  });
  document.addEventListener('focus:changed', (e) => {
    const el = e.detail.el;
    if (el.dataset.kind === 'kb' || el.dataset.kind === 'kb-act') {
      document.querySelectorAll('.kb .is-last').forEach((k) => k.classList.remove('is-last'));
      el.classList.add('is-last');
    }
  });
  document.addEventListener('f:move', (e) => {
    const el = e.target;
    if (lib.moving && el.dataset.kind === 'fav-row') {
      e.preventDefault();
      if (e.detail === 'up' || e.detail === 'down') moveFav(e.detail === 'up' ? -1 : 1);
    }
  }, true);
  document.addEventListener('f:menu', (e) => {
    const el = e.target;
    if (!el.dataset || el.dataset.kind !== 'fav-row' || lib.moving) return;
    e.preventDefault();
    const c = T.byId[el.dataset.id];
    T.openLayer(`<div class="panel"><div class="detail kicker">Favori n° ${[...T.app.favorites].indexOf(c.id) + 1}</div><h3>${esc(c.name)}</h3>
      <div class="list" data-zone="fopts" data-axis="y">
        <div class="item" data-f data-kind="option" data-act="play:${c.id}"><span class="ic">▶</span>Regarder</div>
        <div class="item" data-f data-kind="option" data-act="favmove:${c.id}"><span class="ic">↕</span>Déplacer</div>
        <div class="item" data-f data-kind="option" data-act="favremove:${c.id}"><span class="ic">−</span>Retirer des favoris</div></div></div>`);
  });
  T.STATE_HOOKS.push((state, changed) => {
    if (!S.proposals && srch.filter === 'now') srch.filter = 'all';
    if (T.app.dest === 'search' && !T.layers.length) {
      updateQuery(); clearTimeout(srch.timer); renderResults();
      // A pill or a row may be gone with the proposals.
      if (!FOCUS.current || !FOCUS.current.isConnected) FOCUS.to('.kb [data-key="kb:a"]');
      return true;
    }
    return false;
  });

  Object.assign(T.HINTS, {
    kb: [['OK', 'Taper'], ['▶', 'Résultats'], ['Retour', 'Menu latéral']],
    'kb-act': [['OK', 'Valider'], ['Retour', 'Menu latéral']],
    's-chip': [['OK', 'Relancer cette recherche']],
    's-filter': [['OK', 'Filtrer'], ['▼', 'Résultats'], ['Retour', 'Clavier']],
    's-more': [['OK', 'Voir tous les résultats'], ['Retour', 'Clavier']],
    'lib-tab': [['OK', 'Afficher'], ['▼', 'Contenu']],
    'lib-pill': [['OK', 'Filtrer'], ['▼', 'Grille']],
    'fav-row': [['OK', 'Regarder'], ['Menu', 'Déplacer, retirer'], ['Retour', 'Menu latéral']],
    'lib-btn': [['OK', 'Valider']],
  });
  Object.assign(T.SPECS, {
    kb: { title: 'Touche du clavier', keys: { 'OK': 'tape la lettre', '◀ ▶ ▲ ▼': 'touche voisine', '▶ (dernière colonne)': 'résultats', 'Retour': 'menu latéral' }, notes: ['Ordre alphabétique en 7 colonnes : à la télécommande, l\'ordre AZERTY oblige à chercher chaque lettre.', 'Pas de touches accentuées : la recherche ignore les accents.'] },
    'kb-act': { title: 'Action du clavier', keys: { 'OK': 'valide' }, notes: ['« Effacer » retire la dernière lettre ; « Tout effacer » vide la saisie et rend les recherches récentes.'] },
    's-filter': { title: 'Filtre de la recherche', keys: { 'OK': 'filtre les résultats (le compte de chaque filtre se met à jour pendant la saisie)', '▼': 'résultats', 'Retour': 'clavier' }, notes: ['Un filtre sans résultat reste à sa place, grisé : la rangée ne bouge pas pendant la saisie.', 'Le texte d\'aide du champ suit le filtre (« Titre de film… »).'] },
    's-more': { title: 'Tout voir', keys: { 'OK': 'ouvre le filtre de cette rangée' }, notes: ['En fin de rangée, là où la flèche ▶ arrive naturellement.'] },
    's-chip': { title: 'Recherche récente', keys: { 'OK': 'relance la recherche' }, notes: ['Une recherche est retenue quand on ouvre l\'un de ses résultats, pas à chaque lettre.'] },
    'lib-tab': { title: 'Onglet de la bibliothèque', keys: { 'OK': 'affiche l\'onglet', '▼': 'contenu' } },
    'lib-pill': { title: 'Filtre de Ma liste', keys: { 'OK': 'filtre', '▼': 'première affiche' } },
    'fav-row': { title: 'Chaîne favorite', keys: { 'OK': 'regarde (ou pose la chaîne en déplacement)', 'Menu': 'regarder, déplacer, retirer', '▲ ▼': 'chaîne voisine — ou, en déplacement, change sa place', 'Retour': 'annule le déplacement' } },
  });
})();
