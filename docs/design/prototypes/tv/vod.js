/*
 * Lumo prototype — Android TV, step 3: Films and Séries (grids and filters),
 * film and series sheets (seasons, episodes, progress) and the video player
 * (timeline, seeking, tracks, episodes, next episode).
 */
(function () {
  'use strict';

  const D = window.LUMO;
  const A = window.ART;
  const T = window.TV;
  const { S, $, esc, dur } = T;

  window.TV_EXTRA_STATES = (window.TV_EXTRA_STATES || []).concat([
    { id: 'shortMedia', label: 'Lecture accélérée : un film ou un épisode dure 90 s', group: 'Lecture', help: 'Pour voir la fin d\'un épisode et l\'enchaînement sans attendre' },
  ]);

  // ---- Watching state ----------------------------------------------------------------
  const vod = {
    films: { genre: 'all', sort: 'recent' },
    series: { genre: 'all', sort: 'recent' },
    pos: {},          // film or episode id -> minutes watched
    seen: new Set(),  // film or episode ids
    audio: {}, subs: {}, // item id -> chosen track
  };
  const COLS = 7;
  const epsOf = (s) => s.seasons.flatMap((x) => x.episodes);
  const epById = {};
  D.series.forEach((s) => epsOf(s).forEach((e) => { epById[e.id] = e; }));
  const seriesOf = (ep) => T.byId[ep.id.split('-')[0]];
  T.app.cw.forEach((c) => {
    if (c.episode) {
      vod.pos[c.episode.id] = c.positionMin;
      for (const e of epsOf(c.item)) { if (e === c.episode) break; vod.seen.add(e.id); }
    } else vod.pos[c.item.id] = c.positionMin;
  });

  const label = (ep) => `S${ep.season} · É${ep.number}`;
  const nextEp = (ep) => { const l = epsOf(seriesOf(ep)); return l[l.indexOf(ep) + 1] || null; };
  function seriesTarget(s) {
    const cw = T.app.cw.find((c) => c.item.id === s.id && c.episode);
    if (cw) return { ep: cw.episode, pos: cw.positionMin };
    const list = epsOf(s);
    const last = list.map((e) => vod.seen.has(e.id)).lastIndexOf(true);
    const ep = list[last + 1] || list[0];
    return { ep, pos: vod.pos[ep.id] || 0, again: last === list.length - 1 };
  }
  const tracksOf = (it) => (it.kind === 'film'
    ? { audio: it.audio, subs: it.subtitles }
    : { audio: it.hue % 2 ? ['Français', 'Anglais'] : ['Français'], subs: ['Français', 'Anglais'] });
  const clock = (sec) => {
    sec = Math.max(0, Math.round(sec));
    const h = Math.floor(sec / 3600); const m = Math.floor((sec % 3600) / 60); const s = sec % 60;
    return (h ? `${h}:${String(m).padStart(2, '0')}` : `${m}`) + `:${String(s).padStart(2, '0')}`;
  };

  // Re-render what sits under the layers (home rows, grids) after a change of state.
  function refreshBehind() {
    if (['home', 'films', 'series'].includes(T.app.dest)) {
      const cur = FOCUS.current;
      T.render();
      if (cur && cur.isConnected) FOCUS.set(cur);
    }
  }

  // ---- Grids ---------------------------------------------------------------------------
  const SORTS = {
    recent: ['Ajoutés récemment', (a, b) => a.addedDaysAgo - b.addedDaysAgo],
    rating: ['Les mieux notés', (a, b) => b.rating - a.rating],
    year: ['Les plus récents', (a, b) => b.year - a.year],
    title: ['Titre de A à Z', (a, b) => a.title.localeCompare(b.title, 'fr')],
  };
  const allOf = (kind) => (kind === 'films' ? D.films : D.series);
  const listFor = (kind) => {
    const st = vod[kind];
    return allOf(kind).filter((i) => st.genre === 'all' || i.genres.includes(st.genre)).slice()
      .sort(S.proposals ? SORTS[st.sort][1] : () => 0); // delivered: the order of the source (US-029)
  };
  function progressBar(it) {
    if (it.kind === 'film') {
      const p = vod.pos[it.id];
      return p ? `<div class="bar mini"><i style="width:${Math.round((p / it.duration) * 100)}%"></i></div>` : '';
    }
    const cw = T.app.cw.find((c) => c.item.id === it.id && c.episode);
    return cw ? `<div class="bar mini"><i style="width:${Math.max(4, Math.round((cw.positionMin / cw.episode.duration) * 100))}%"></i></div>` : '';
  }
  function gridCard(it, keyPrefix) {
    return `<div class="card poster" data-f data-kind="poster" data-key="${keyPrefix}:${it.id}" data-id="${it.id}" data-act="open:${it.id}">
      <div class="frame">${A.poster(it, { noBadge: true })}${T.app.myList.has(it.id) ? '<span class="in-list">✓</span>' : ''}
      ${it.kind === 'film' && vod.seen.has(it.id) && (S.proposals || keyPrefix === 'hs') ? '<span class="seen-tag">Vu</span>' : ''}${progressBar(it)}</div></div>`;
  }
  function metaLine(it) {
    if (it.kind === 'film') return `${it.year} · ${dur(it.duration)} · ${it.genres.join(', ')} · ★ ${it.rating}`;
    const n = it.seasons.length; const e = epsOf(it).length;
    return `${it.year} · ${n} saison${n > 1 ? 's' : ''} · ${e} épisodes · ${it.genres.join(', ')} · ★ ${it.rating}`;
  }

  function gridScreen(kind) {
    return {
      render(screen) {
        const st = vod[kind];
        const list = listFor(kind);
        const word = kind === 'films' ? 'films' : 'séries';
        screen.classList.add('vod-grid');
        screen.innerHTML = `<div class="vg-head"><h1>${kind === 'films' ? 'Films' : 'Séries'}</h1>
          <div class="vg-filters" data-zone="vgf" data-axis="x">
            <div class="pill" data-f data-kind="vg-filter" data-down=".vg-grid [data-f]" data-act="vgenre:${kind}" data-key="vg:genre">${st.genre === 'all' ? 'Toutes les catégories' : esc(st.genre)} <span>▾</span></div>
            ${S.proposals ? `<div class="pill" data-f data-kind="vg-filter" data-down=".vg-grid [data-f]" data-act="vsort:${kind}" data-key="vg:sort">${SORTS[st.sort][0]} <span>▾</span> ${T.NB}</div>` : ''}</div>
          <span class="vg-count mono">${list.length} ${word}</span></div>
          <div class="vg-info"></div>
          <div class="vg-vp"><div class="vg-grid" data-zone="vgrid">${list.map((i) => gridCard(i, 'g')).join('')}</div></div>`;
      },
      focus() { if (!FOCUS.to('.vg-grid [data-f]')) FOCUS.first($('.screen')); },
      onFocus(el) {
        const info = $('.vg-info');
        if (!el.closest('.vg-grid')) { if (info) info.innerHTML = ''; return; }
        const grid = el.parentElement;
        const row = Math.floor([...grid.children].indexOf(el) / COLS);
        grid.style.transform = `translateY(${-Math.max(0, row - 1) * 338}px)`;
        [...grid.children].forEach((c, i) => c.classList.toggle('is-past', Math.floor(i / COLS) < row - 1));
        const it = T.byId[el.dataset.id];
        info.innerHTML = `<b>${esc(it.title)}</b><span>${metaLine(it)}</span>`;
      },
      spec() {
        return { title: kind === 'films' ? 'Films' : 'Séries', notes: [
          'Grille de 7 affiches ; la rangée active reste en 2e position, la précédente reste visible au-dessus.',
          'Le titre et les infos de l\'affiche sous le focus s\'affichent en haut : l\'affiche n\'a pas à tout porter.',
          'Un filtre, au-dessus de la grille : la catégorie. ▲ depuis la première rangée y mène.',
          'Une barre sous l\'affiche indique un film commencé.',
          T.NEW('l\'ordre de la grille (US-029 : le contrat n\'a pas de tri), et « Vu » sur les films terminés.'),
        ] };
      },
    };
  }
  T.vodApi = { vod, gridCard, epById, label, seriesTarget, epsOf, openSheet: (id) => openSheet(id), refreshSheets: () => refreshSheets() };
  T.SCREENS.films = gridScreen('films');
  T.SCREENS.series = gridScreen('series');

  // ---- Sheets (film and series) ----------------------------------------------------
  const btn = (key, act, text, primary) => `<div class="btn${primary ? ' primary' : ''}" data-f data-kind="sp-btn" data-key="sp:${key}" data-act="${act}">${text}</div>`;

  function sheetHtml(it) {
    const film = it.kind === 'film';
    const inList = T.app.myList.has(it.id);
    let actions = ''; let prog = ''; let low = '';
    if (film) {
      const p = vod.pos[it.id];
      const seen = vod.seen.has(it.id);
      if (p) {
        actions = btn('play', `vplay:${it.id}:resume`, `▶ Reprendre à ${clock(p * 60)}`, true) + btn('restart', `vplay:${it.id}:start`, '↺ Recommencer');
        prog = `<div class="sp-prog"><span class="bar"><i style="width:${Math.round((p / it.duration) * 100)}%"></i></span>Reste ${dur(it.duration - p)}</div>`;
      } else actions = btn('play', `vplay:${it.id}:start`, seen ? '▶ Revoir' : '▶ Lecture', true);
      actions += btn('list', `dlist:${it.id}`, inList ? '✓ Dans Ma liste' : '+ Ma liste');
      if (!seen) actions += btn('seen', `dseen:${it.id}`, '✓ Marquer comme vu');
      else if (S.proposals) actions += btn('seen', `dseen:${it.id}`, `Marquer comme non vu ${T.NB}`);
      if (seen && !p) prog = '<div class="sp-prog">Vu</div>';
      const sim = D.films.filter((f) => f !== it && f.genres.some((g) => it.genres.includes(g))).slice(0, 14);
      low = `<div class="sp-low"><div class="sp-low-h">Dans le même genre</div>
        <div class="sp-track-vp"><div class="sp-track" data-zone="sim" data-axis="x">${sim.map((f) => gridCard(f, 'sim')).join('')}</div></div></div>`;
    } else {
      const t = seriesTarget(it);
      const started = epsOf(it).some((e) => vod.seen.has(e.id) || vod.pos[e.id]);
      const text = t.pos ? `▶ Reprendre ${label(t.ep)}` : t.again ? `▶ Revoir depuis ${label(t.ep)}` : `▶ ${started ? 'Lire' : 'Commencer'} ${label(t.ep)}`;
      actions = btn('play', `vep:${t.ep.id}:${t.pos ? 'resume' : 'start'}`, text, true) + btn('list', `dlist:${it.id}`, inList ? '✓ Dans Ma liste' : '+ Ma liste');
      if (t.pos) prog = `<div class="sp-prog"><span class="bar"><i style="width:${Math.round((t.pos / t.ep.duration) * 100)}%"></i></span>${label(t.ep)} · « ${esc(t.ep.title)} » · reste ${dur(t.ep.duration - t.pos)}</div>`;
      else if (started && !t.again) prog = `<div class="sp-prog">Prochain épisode : ${label(t.ep)} · « ${esc(t.ep.title)} »</div>`;
      low = `<div class="sp-low">
        <div class="sp-seasons" data-zone="seasons" data-axis="x" data-entry=".is-sel">${it.seasons.map((s) => `
          <div class="pill${s.number === t.ep.season ? ' is-sel' : ''}" data-f data-kind="season" data-season="${s.number}" data-key="season:${s.number}">Saison ${s.number}</div>`).join('')}</div>
        <div class="sp-track-vp"><div class="sp-track eps" data-zone="eps" data-axis="x" data-entry=".is-next">${epCards(it, t.ep.season, t.ep)}</div></div>
        <div class="sp-epinfo"></div></div>`;
    }
    const tr = tracksOf(it);
    return `<div class="sp-bg">${A.backdrop(it)}</div>
      <div class="sp-body">
        <div class="sp-top">
          <div class="detail kicker">${film ? 'Film' : 'Série'}</div>
          <h1>${esc(it.title)}</h1>
          <div class="sp-meta">${metaLine(it)}</div>
          <p class="sp-syn">${esc(it.synopsis)}</p>
          ${S.proposals ? `<div class="sp-tracks">Audio : ${tr.audio.join(', ')} · Sous-titres : ${tr.subs.length ? tr.subs.join(', ') : 'aucun'} ${T.NB}</div>` : ''}
          ${prog}
          <div class="sp-actions" data-zone="sp-actions" data-axis="x">${actions}</div>
        </div>${low}
      </div>`;
  }
  function epCards(s, season, target) {
    const list = s.seasons.find((x) => x.number === season).episodes;
    const next = list.includes(target) ? target : list[0];
    return list.map((e) => {
      const p = vod.pos[e.id]; const seen = vod.seen.has(e.id);
      return `<div class="card ep${e === next ? ' is-next' : ''}" data-f data-kind="episode" data-id="${s.id}" data-ep="${e.id}" data-key="ep:${e.id}" data-act="vep:${e.id}:auto">
        <div class="frame">${A.still({ hue: (s.hue + e.number * 23) % 360, shape: (s.shape + e.number) % 4 })}
          <span class="ep-n mono">${e.number}</span>${seen ? '<span class="seen-tag">Vu</span>' : ''}
          ${p && !seen ? `<div class="bar mini"><i style="width:${Math.round((p / e.duration) * 100)}%"></i></div>` : ''}</div>
        <div class="ep-t">${esc(e.title)}</div><div class="ep-s">${dur(e.duration)}${p && !seen ? ` · reste ${dur(e.duration - p)}` : ''}</div></div>`;
    }).join('');
  }

  function openSheet(id) {
    const it = T.byId[id];
    T.openLayer(`<div class="sheet-page" data-sheet="${id}">${sheetHtml(it)}</div>`, {
      className: 'is-sheet',
      focus: '.sp-actions .primary',
      spec: () => (it.kind === 'film'
        ? { title: 'Fiche film', notes: ['S\'ouvre par OK sur une affiche, le bouton principal déjà sous le focus : OK OK suffit pour lancer.', 'Le bouton principal dit ce qu\'il fera : Lecture, Reprendre à 52:00, Revoir. Pas de question « Reprendre ? » dans le lecteur : la décision est prise ici, et « Recommencer » est à côté.', T.NEW('annoncer l\'audio et les sous-titres avant de lancer (absents du contrat), et « Marquer comme non vu ».'), '▼ descend vers « Dans le même genre » ; le haut de la fiche remonte pour faire de la place.'] }
        : { title: 'Fiche série', notes: ['Le bouton principal vise toujours le bon épisode : celui en cours, sinon le suivant du dernier vu.', 'Saisons en onglets : la liste des épisodes suit dès que le focus passe sur une saison.', 'En descendant, le focus arrive sur l\'épisode à regarder, pas sur le premier de la saison.', 'Menu sur un épisode : lire depuis le début, marquer comme vu, marquer la saison comme vue.'] }),
    });
  }
  function refreshSheets() {
    document.querySelectorAll('.sheet-page').forEach((page) => {
      const cur = FOCUS.current;
      const key = cur && page.contains(cur) ? cur.dataset.key : null;
      page.innerHTML = sheetHtml(T.byId[page.dataset.sheet]);
      // The focused element may be gone (another season is shown): fall back on the episode to watch.
      if (key && !FOCUS.to(`[data-key="${key}"]`, page) && !FOCUS.to('.sp-track.eps .is-next', page)) FOCUS.to('.sp-actions .primary', page);
    });
  }

  let seasonTimer = null;
  function selectSeason(el) {
    const page = el.closest('.sheet-page');
    const s = T.byId[page.dataset.sheet];
    const n = +el.dataset.season;
    if (el.classList.contains('is-sel')) return;
    page.querySelectorAll('.sp-seasons .pill').forEach((p) => p.classList.toggle('is-sel', p === el));
    const track = page.querySelector('.sp-track.eps');
    track.innerHTML = epCards(s, n, seriesTarget(s).ep);
    track.style.transform = '';
  }
  function scrollTrack(el) {
    const track = el.parentElement;
    const first = track.firstElementChild;
    const x = Math.max(0, el.offsetLeft - first.offsetLeft - (el.offsetWidth + 28));
    const max = Math.max(0, track.scrollWidth - track.parentElement.clientWidth);
    track.style.transform = `translateX(${-Math.min(x, max)}px)`;
  }

  // ---- Options on an episode ---------------------------------------------------------
  function episodeOptions(el) {
    const e = epById[el.dataset.ep];
    const p = vod.pos[e.id]; const seen = vod.seen.has(e.id);
    const items = [['▶', p && !seen ? `Reprendre à ${clock(p * 60)}` : 'Lecture', `vep:${e.id}:${p && !seen ? 'resume' : 'start'}`]];
    if (p && !seen) items.push(['↺', 'Lire depuis le début', `vep:${e.id}:start`]);
    if (!seen) items.push(['✓', 'Marquer comme vu', `epseen:${e.id}`]);
    else if (S.proposals) items.push(['−', `Marquer comme non vu ${T.NB}`, `epseen:${e.id}`]);
    items.push(['✓', `Marquer la saison ${e.season} comme vue`, `seasonseen:${e.id}`]);
    const wrap = T.openLayer(`<div class="panel"><div class="detail kicker">${label(e)}</div><h3>${esc(e.title)}</h3>
      <div class="list" data-zone="epopts" data-axis="y">${items.map(([ic, l, a]) => `<div class="item" data-f data-kind="option" data-act="${a}"><span class="ic">${ic}</span>${l}</div>`).join('')}</div></div>`,
    { className: 'is-opts' });
    return wrap;
  }
  const closeOpts = () => {
    const top = T.layers[T.layers.length - 1];
    if (top && top.el.classList.contains('is-opts')) T.closeLayer();
  };

  // ---- The video player ------------------------------------------------------------
  const vp = { open: false };
  const surf = () => vp.el.querySelector('.vp-surface');
  const seekEl = () => vp.el.querySelector('.vp-seek');
  const realSec = () => vp.minutes * 60;              // the length the timeline shows
  const toReal = (sim) => (sim / vp.dur) * realSec();  // simulated seconds -> shown seconds
  const SUBS = ['— Tu as entendu ça ?', '— Le signal revient toutes les nuits, à la même heure.', '— Alors quelqu\'un l\'allume.', '— Personne n\'a mis les pieds là-bas depuis dix ans.', '(sous-titres simulés)'];

  function playerHtml() {
    const it = vp.item; const ep = vp.ep;
    const hasNext = ep && nextEp(ep);
    return `<div class="vplayer show-ctl">
      <video class="vp-video" muted playsinline></video>
      <div class="vp-surface" data-f data-kind="vp-surface" data-key="vp-surface"></div>
      <div class="vp-flash"></div>
      <div class="vp-subs" hidden></div>
      <div class="vp-ctl">
        <div class="vp-top"><div class="detail kicker">${ep ? `${esc(it.title)} · ${label(ep)}` : 'Film'}</div><h2>${esc(ep ? ep.title : it.title)}</h2></div>
        <div class="vp-bottom">
          <div class="vp-seek" data-f data-kind="vp-seek" data-key="vp-seek"><div class="vp-track"><i class="vp-fill"></i><i class="vp-knob"><span class="vp-bubble mono"></span></i></div></div>
          <div class="vp-times mono"><span class="vp-pos"></span><span class="vp-end"></span><span class="vp-rem"></span></div>
          <div class="vp-btns" data-zone="vp-btns" data-axis="x">
            <div class="btn" data-f data-kind="vp-btn" data-key="vp:toggle" data-act="vtoggle">❚❚ Pause</div>
            <div class="btn" data-f data-kind="vp-btn" data-key="vp:tracks" data-act="vtracks">Audio et sous-titres</div>
            ${ep && S.proposals ? `<div class="btn" data-f data-kind="vp-btn" data-key="vp:eps" data-act="veps">Épisodes ${T.NB}</div>` : ''}
            ${hasNext && S.proposals ? `<div class="btn" data-f data-kind="vp-btn" data-key="vp:next" data-act="vnext">Épisode suivant ▶▶ ${T.NB}</div>` : ''}
            <div class="btn" data-f data-kind="vp-btn" data-key="vp:start" data-act="vfromstart">↺ Depuis le début</div>
          </div>
        </div>
      </div>
      <div class="vp-next" hidden></div>
      <div class="vp-msg" hidden></div>
      <div class="pl-loading" hidden><i></i></div>
    </div>`;
  }

  function load(item, ep, startMin) {
    vp.item = item; vp.ep = ep;
    vp.minutes = ep ? ep.duration : item.duration;
    vp.dur = S.shortMedia ? 90 : vp.minutes * 60;
    vp.pos = (startMin / vp.minutes) * vp.dur;
    vp.playing = true; vp.nextShown = false; vp.nextDismissed = false; vp.failed = false;
    vp.startMin = startMin;
    if (vp.audio === undefined) {
      // Defaults come from Réglages → Lecture; a choice made in the player wins for that title.
      const tr = tracksOf(item); const P = T.prefs || {};
      vp.audio = vod.audio[item.id] || (tr.audio.includes(P.audio) ? P.audio : tr.audio[0]);
      vp.subs = vod.subs[item.id] || (P.subsOn && tr.subs.includes(P.subsLang) ? P.subsLang : 'Désactivés');
    }
  }

  function startPicture() {
    const v = vp.el.querySelector('.vp-video');
    window.MEDIA.detach(v);
    const loading = vp.el.querySelector('.pl-loading');
    vp.buffering = true;
    loading.hidden = false;
    setMsg(null);
    clearTimeout(vp.loadT);
    vp.loadT = setTimeout(() => {
      if (!vp.open) return;
      if (S.offline) { loading.hidden = true; setMsg('offline'); return; }
      if (S.streamError) { loading.hidden = true; vp.failed = true; setMsg('error'); return; }
      loading.hidden = true;
      vp.buffering = false;
      window.MEDIA.attach(v, {
        hue: vp.ep ? (vp.item.hue + vp.ep.number * 23) % 360 : vp.item.hue, seed: vp.item.hue + 3,
        label: vp.ep ? vp.ep.title : vp.item.title, sub: vp.ep ? `${vp.item.title} · ${label(vp.ep)}` : String(vp.item.year),
        frozen: () => !vp.playing || vp.buffering, clock: () => vp.pos,
      });
    }, 700);
  }

  function setMsg(kind) {
    const box = vp.el.querySelector('.vp-msg');
    if (!kind) { box.hidden = true; box.innerHTML = ''; return; }
    const title = vp.ep ? `${vp.item.title} · ${label(vp.ep)}` : vp.item.title;
    box.innerHTML = kind === 'offline'
      ? '<div class="pl-err-box"><div class="spin"></div><h3>Connexion perdue</h3><p>La lecture est en pause et reprendra toute seule, au même endroit, dès que la connexion revient.</p></div>'
      : `<div class="pl-err-box"><div class="pl-err-ico">!</div><h3>Impossible de lire « ${esc(title)} »</h3><p>Votre source n'envoie pas la vidéo. Cela peut venir d'un titre retiré chez le fournisseur ; réessayez plus tard ou choisissez un autre titre.</p>
        <div class="actions" data-zone="vp-err" data-axis="x"><div class="btn primary" data-f data-kind="vp-errbtn" data-act="vretry">Réessayer</div><div class="btn" data-f data-kind="vp-errbtn" data-act="vquit">Retour à la fiche</div></div></div>`;
    box.hidden = false;
    vp.el.classList.remove('show-ctl');
    if (kind !== 'offline') setTimeout(() => FOCUS.first(box), 0);
  }

  function updateTime() {
    if (!vp.open) return;
    const pct = (vp.pos / vp.dur) * 100;
    vp.el.querySelector('.vp-fill').style.width = `${pct}%`;
    vp.el.querySelector('.vp-knob').style.left = `${pct}%`;
    vp.el.querySelector('.vp-pos').textContent = clock(toReal(vp.pos));
    vp.el.querySelector('.vp-rem').textContent = `−${clock(realSec() - toReal(vp.pos))}`;
    const end = Date.now() + (realSec() - toReal(vp.pos)) * 1000;
    vp.el.querySelector('.vp-end').textContent = `Fin à ${T.hm(end)}`;
    const tg = vp.el.querySelector('[data-key="vp:toggle"]');
    const want = vp.playing ? '❚❚ Pause' : '▶ Lecture';
    if (tg.textContent !== want) tg.textContent = want;
    vp.el.classList.toggle('is-paused', !vp.playing);
  }

  function isTop() { const top = T.layers[T.layers.length - 1]; return top && top.el === vp.wrap; }
  function showCtl() { vp.el.classList.add('show-ctl'); poke(); }
  function hideCtl() {
    vp.el.classList.remove('show-ctl');
    if (FOCUS.current && FOCUS.current.closest('.vp-ctl')) FOCUS.set(surf());
  }
  function poke() {
    clearTimeout(vp.hideT);
    if (vp.playing) vp.hideT = setTimeout(() => { if (vp.open && vp.playing && isTop()) hideCtl(); }, 5000);
  }
  function flash(sym) {
    const f = vp.el.querySelector('.vp-flash');
    f.textContent = sym; f.classList.remove('is-in'); void f.offsetWidth; f.classList.add('is-in');
  }
  function togglePlay() {
    if (vp.failed) return;
    vp.playing = !vp.playing;
    flash(vp.playing ? '▶' : '❚❚');
    updateTime();
    showCtl();
  }
  function seek(dir) {
    const now = Date.now();
    vp.acc = now - (vp.lastSeek || 0) < 700 ? (vp.acc || 0) + 1 : 0;
    vp.lastSeek = now;
    const stepReal = [10, 10, 10, 30, 30, 60, 60, 120, 300][Math.min(vp.acc, 8)];
    const stepSim = (stepReal / realSec()) * vp.dur;
    vp.pos = Math.max(0, Math.min(vp.dur - 1, vp.pos + dir * stepSim));
    const b = vp.el.querySelector('.vp-bubble');
    b.textContent = `${dir > 0 ? '+' : '−'}${stepReal >= 60 ? `${stepReal / 60} min` : `${stepReal} s`}`;
    b.classList.remove('is-in'); void b.offsetWidth; b.classList.add('is-in');
    if (vp.nextShown && vp.dur - vp.pos > nextWindow()) hideNext();
    updateTime();
    showCtl();
  }

  // Next episode: a card in the last seconds (the credits), counting down to the end.
  const autoNext = () => !T.prefs || T.prefs.autoNext;
  const nextWindow = () => Math.max(10, Math.min(30, vp.dur * 0.03));
  function showNext() {
    const n = nextEp(vp.ep);
    vp.nextShown = true;
    const box = vp.el.querySelector('.vp-next');
    box.innerHTML = `<div class="vp-next-art">${A.still({ hue: (vp.item.hue + n.number * 23) % 360, shape: (vp.item.shape + n.number) % 4 })}</div>
      <div class="vp-next-body"><div class="detail kicker">${autoNext() ? 'Épisode suivant · dans <b class="cd"></b> s' : 'Épisode suivant'}</div>
        <div class="vp-next-t">${label(n)} · ${esc(n.title)}</div>
        <div class="actions" data-zone="vp-next" data-axis="x">
          <div class="btn primary" data-f data-kind="vp-nextbtn" data-act="vnext" data-key="vn:play">▶ Lire maintenant</div>
          ${S.proposals ? `<div class="btn" data-f data-kind="vp-nextbtn" data-act="vnextno" data-key="vn:no">Voir le générique ${T.NB}</div>` : ''}</div></div>`;
    box.hidden = false;
    hideCtl();
    FOCUS.set(box.querySelector('.primary'));
  }
  function hideNext() {
    const box = vp.el.querySelector('.vp-next');
    box.hidden = true; box.innerHTML = '';
    vp.nextShown = false;
    if (!FOCUS.current || !FOCUS.current.isConnected) FOCUS.set(surf());
  }

  // Position saved on every exit and every change of episode.
  function savePos() {
    const id = vp.ep ? vp.ep.id : vp.item.id;
    const frac = vp.pos / vp.dur;
    const min = frac * vp.minutes; // kept to the second, rounded only for display
    const cw = T.app.cw;
    const idx = cw.findIndex((c) => c.item.id === vp.item.id);
    const old = idx >= 0 ? cw.splice(idx, 1)[0] : null;
    if (frac >= 0.95) {
      vod.seen.add(id); delete vod.pos[id];
      const n = vp.ep && nextEp(vp.ep);
      if (n) cw.unshift({ item: vp.item, episode: n, positionMin: 0 });
      return 'done';
    }
    if (min >= 1 && (Math.abs(min - vp.startMin) > 0.01 || old)) {
      vod.pos[id] = min; vod.seen.delete(id);
      cw.unshift(vp.ep ? { item: vp.item, episode: vp.ep, positionMin: min } : { item: vp.item, positionMin: min });
      return 'saved';
    }
    if (old) cw.splice(idx, 0, old);
    return 'none';
  }

  function onEnd() {
    const r = savePos();
    const n = vp.ep && nextEp(vp.ep);
    if (n && !vp.nextDismissed && autoNext()) {
      hideNext();
      load(vp.item, n, 0);
      vp.el.querySelector('.vp-top').innerHTML = `<div class="detail kicker">${esc(vp.item.title)} · ${label(n)}</div><h2>${esc(n.title)}</h2>`;
      if (!nextEp(n)) { const b = vp.el.querySelector('[data-key="vp:next"]'); if (b) b.remove(); }
      showCtl(); FOCUS.set(surf());
      startPicture();
      return;
    }
    vp.ended = r;
    T.closeLayer();
    T.toast(vp.ep ? (n ? `${label(vp.ep)} terminé` : `${vp.item.title} : série terminée`) : 'Film terminé, marqué comme vu');
  }

  function openPlayer(item, ep, mode) {
    if (S.offline) { T.toast('La lecture demande une connexion.'); return; }
    const id = ep ? ep.id : item.id;
    const p = vod.pos[id] || 0;
    const startMin = mode === 'start' ? 0 : mode === 'auto' ? (vod.seen.has(id) ? 0 : p) : p;
    vp.audio = undefined;
    load(item, ep, startMin);
    vp.open = true;
    vp.wrap = T.openLayer(playerHtml(), {
      className: 'is-player',
      focus: '.vp-surface',
      onClose: () => {
        vp.open = false;
        clearInterval(vp.timer); clearTimeout(vp.hideT); clearTimeout(vp.loadT); clearInterval(vp.subT);
        window.MEDIA.detach(vp.el.querySelector('.vp-video'));
        const r = vp.ended || savePos();
        vp.ended = null;
        if (r === 'saved') T.toast(`Position enregistrée : ${clock(toReal(vp.pos))}`);
        refreshBehind();
        refreshSheets();
      },
      spec: () => ({ title: 'Lecteur vidéo', notes: [
        'L\'image seule tant qu\'on ne touche à rien ; une touche fait apparaître les commandes, qui se masquent après 5 s de lecture (jamais en pause).',
        '◀ ▶ avancent ou reculent de 10 s ; en appuyant plusieurs fois de suite, le pas grandit (30 s, 1 min, 2 min, 5 min) et s\'affiche au-dessus du curseur.',
        'Retour masque d\'abord les commandes, puis quitte : on ne sort pas d\'un film par accident. La position est enregistrée à chaque sortie.',
        'Fin d\'épisode : une carte « Épisode suivant » apparaît pendant le générique avec un décompte ; Retour l\'écarte.',
        T.NEW('« Épisodes » et « Épisode suivant » dans les commandes, « Voir le générique » sur la carte.'),
        'Un titre que la source n\'envoie pas a son écran à lui, avec « Réessayer » et « Retour à la fiche ».',
      ] }),
    });
    vp.el = vp.wrap.querySelector('.vplayer');
    updateTime(); poke(); startPicture(); setSubs();
    vp.timer = setInterval(() => {
      if (!vp.open || !vp.playing || vp.buffering || vp.failed) return;
      vp.pos = Math.min(vp.dur, vp.pos + 0.25);
      updateTime();
      // The card waits while the user is seeking, so that their next presses do not land on it.
      if (vp.ep && nextEp(vp.ep) && !vp.nextShown && !vp.nextDismissed && vp.dur - vp.pos <= nextWindow() && Date.now() - (vp.lastSeek || 0) > 1500) showNext();
      if (vp.nextShown) { const cd = vp.el.querySelector('.vp-next .cd'); if (cd) cd.textContent = Math.ceil(vp.dur - vp.pos); }
      if (vp.pos >= vp.dur) onEnd();
    }, 250);
  }

  function setSubs() {
    const box = vp.el.querySelector('.vp-subs');
    clearInterval(vp.subT);
    if (vp.subs === 'Désactivés') { box.hidden = true; return; }
    let i = 0;
    const show = () => { if (vp.playing) { box.textContent = SUBS[i % SUBS.length]; i++; } };
    box.hidden = false; show();
    vp.subT = setInterval(show, 3500);
  }

  function tracksPanel() {
    const tr = tracksOf(vp.item);
    const subs = ['Désactivés', ...tr.subs];
    const html = () => `<div class="detail kicker">Lecture</div><h3>Audio et sous-titres</h3>
      <div class="list" data-zone="vtr" data-axis="y">
        <div class="list-h">Audio</div>${tr.audio.map((a) => `<div class="item" data-f data-kind="option" data-act="vtrack:audio:${a}" data-key="tr:a:${a}"><span class="ic">${vp.audio === a ? '✓' : ''}</span>${a}</div>`).join('')}
        <div class="list-h">Sous-titres</div>${subs.map((a) => `<div class="item" data-f data-kind="option" data-act="vtrack:subs:${a}" data-key="tr:s:${a}"><span class="ic">${vp.subs === a ? '✓' : ''}</span>${a}</div>`).join('')}
      </div>${tr.subs.length ? '' : '<p class="panel-note">Ce titre n\'a pas de sous-titres dans votre source.</p>'}
      <p class="panel-note">Le choix est retenu pour ce titre${vp.ep ? ' et les épisodes suivants' : ''}.</p>`;
    const wrap = T.openLayer(`<div class="panel tracks">${html()}</div>`, { focus: `[data-key="tr:a:${vp.audio}"]` });
    vp.tracksHtml = html; vp.tracksWrap = wrap;
  }
  function episodesPanel() {
    const s = vp.item;
    T.openLayer(`<div class="panel wide"><div class="detail kicker">${esc(s.title)}</div><h3>Épisodes</h3>
      <div class="sched-vp"><div class="list" data-zone="veps" data-axis="y">${s.seasons.map((se) => `<div class="list-h">Saison ${se.number}</div>${se.episodes.map((e) => `
        <div class="item pl-ep${e === vp.ep ? ' is-cur' : ''}" data-f data-kind="option" data-act="vswitch:${e.id}" data-key="pe:${e.id}">
          <span class="mono ic">${e.number}</span><span class="tt">${esc(e.title)}</span><span class="sub">${vod.seen.has(e.id) ? 'Vu' : e === vp.ep ? 'En cours' : dur(e.duration)}</span></div>`).join('')}`).join('')}</div></div></div>`,
    { focus: `[data-key="pe:${vp.ep.id}"]` });
  }

  // ---- Actions -----------------------------------------------------------------------
  const A_ = T.ACTS;
  A_.detail = (id) => openSheet(id);
  A_.vod = (id, el, ctx) => {
    const it = T.byId[id];
    if (it.kind === 'film') { openPlayer(it, null, ctx.verb === 'resume' ? 'resume' : 'auto'); return; }
    if (ctx.verb === 'playvod') { openPlayer(it, it.seasons[0].episodes[0], 'start'); return; }
    const t = seriesTarget(it);
    openPlayer(it, t.ep, 'resume');
  };
  A_.markSeen = (id) => {
    const it = T.byId[id];
    if (it.kind === 'film') { vod.seen.add(id); delete vod.pos[id]; return; }
    const cw = T.app.cw.find((c) => c.item.id === id && c.episode);
    if (cw) { vod.seen.add(cw.episode.id); delete vod.pos[cw.episode.id]; }
  };
  A_.vplay = (arg) => { const [id, mode] = arg.split(':'); openPlayer(T.byId[id], null, mode); };
  A_.vep = (arg) => {
    closeOpts();
    const [id, mode] = arg.split(':');
    const e = epById[id];
    openPlayer(seriesOf(e), e, mode);
  };
  A_.dlist = (id) => {
    const added = !T.app.myList.has(id);
    if (added) T.app.myList.add(id); else T.app.myList.delete(id);
    T.toast(added ? 'Ajouté à Ma liste' : 'Retiré de Ma liste');
    refreshBehind(); refreshSheets();
  };
  A_.dseen = (id) => {
    const was = vod.seen.has(id);
    if (was) vod.seen.delete(id); else { vod.seen.add(id); delete vod.pos[id]; T.app.cw = T.app.cw.filter((c) => c.item.id !== id); }
    T.toast(was ? 'Marqué comme non vu' : 'Marqué comme vu');
    refreshBehind(); refreshSheets();
  };
  A_.epseen = (id) => {
    closeOpts();
    const e = epById[id]; const s = seriesOf(e);
    const was = vod.seen.has(id);
    if (was) vod.seen.delete(id); else { vod.seen.add(id); delete vod.pos[id]; }
    const cw = T.app.cw.findIndex((c) => c.item.id === s.id);
    if (cw >= 0 && T.app.cw[cw].episode === e && !was) { const n = nextEp(e); if (n) T.app.cw[cw] = { item: s, episode: n, positionMin: 0 }; else T.app.cw.splice(cw, 1); }
    T.toast(was ? `${label(e)} marqué comme non vu` : `${label(e)} marqué comme vu`);
    refreshBehind(); refreshSheets();
  };
  A_.seasonseen = (id) => {
    closeOpts();
    const e = epById[id]; const s = seriesOf(e);
    const season = s.seasons.find((x) => x.number === e.season);
    season.episodes.forEach((x) => { vod.seen.add(x.id); delete vod.pos[x.id]; });
    const cw = T.app.cw.findIndex((c) => c.item.id === s.id);
    const last = season.episodes[season.episodes.length - 1];
    const n = nextEp(last);
    if (cw >= 0) T.app.cw.splice(cw, 1);
    if (n) T.app.cw.unshift({ item: s, episode: n, positionMin: 0 });
    T.toast(`Saison ${e.season} marquée comme vue`);
    refreshBehind(); refreshSheets();
  };
  A_.vgenre = (kind) => {
    const all = allOf(kind); const st = vod[kind];
    const opts = [['all', 'Toutes les catégories', all.length], ...D.genres.map((g) => [g, g, all.filter((i) => i.genres.includes(g)).length]).filter((x) => x[2])];
    T.openLayer(`<div class="panel"><div class="detail kicker">${kind === 'films' ? 'Films' : 'Séries'}</div><h3>Catégorie</h3>
      <div class="sched-vp"><div class="list" data-zone="vgenres" data-axis="y">${opts.map(([id, l, n]) => `
        <div class="item" data-f data-kind="option" data-act="vsetgenre:${kind}:${id}" data-key="gn:${id}"><span class="ic">${st.genre === id ? '✓' : ''}</span>${esc(l)}<span class="sub">${n}</span></div>`).join('')}</div></div></div>`,
    { focus: `[data-key="gn:${st.genre}"]` });
  };
  A_.vsort = (kind) => {
    const st = vod[kind];
    T.openLayer(`<div class="panel"><div class="detail kicker">${kind === 'films' ? 'Films' : 'Séries'}</div><h3>Trier</h3>
      <div class="list" data-zone="vsorts" data-axis="y">${Object.entries(SORTS).map(([id, [l]]) => `
        <div class="item" data-f data-kind="option" data-act="vsetsort:${kind}:${id}" data-key="so:${id}"><span class="ic">${st.sort === id ? '✓' : ''}</span>${l}</div>`).join('')}</div></div>`,
    { focus: `[data-key="so:${st.sort}"]` });
  };
  A_.vsetgenre = (arg) => {
    const [kind, g] = arg.split(/:(.*)/s);
    vod[kind].genre = g;
    T.closeLayer(false);
    T.render('vg:genre');
    T.toast(`${listFor(kind).length} ${kind === 'films' ? 'films' : 'séries'}`);
  };
  A_.vsetsort = (arg) => { const [kind, s] = arg.split(':'); vod[kind].sort = s; T.closeLayer(false); T.render('vg:sort'); };
  A_.vtoggle = () => togglePlay();
  A_.vtracks = () => tracksPanel();
  A_.veps = () => episodesPanel();
  A_.vnext = () => { vp.pos = vp.dur; vp.nextDismissed = false; onEnd(); };
  A_.vnextno = () => { vp.nextDismissed = true; hideNext(); FOCUS.set(surf()); };
  A_.vfromstart = () => { vp.pos = 0; hideNext(); updateTime(); showCtl(); flash('↺'); };
  A_.vretry = () => { vp.failed = false; FOCUS.set(surf()); startPicture(); };
  A_.vquit = () => T.closeLayer();
  A_.vswitch = (id) => {
    T.closeLayer(false);
    const e = epById[id];
    if (e === vp.ep) { FOCUS.set(surf()); return; }
    savePos();
    hideNext();
    const p = vod.seen.has(e.id) ? 0 : (vod.pos[e.id] || 0);
    load(vp.item, e, p);
    vp.wrap.querySelector('.vp-top').innerHTML = `<div class="detail kicker">${esc(vp.item.title)} · ${label(e)}</div><h2>${esc(e.title)}</h2>`;
    FOCUS.set(surf()); showCtl(); startPicture(); updateTime();
  };
  A_.vtrack = (arg) => {
    const [which, v] = arg.split(/:(.*)/s);
    vp[which] = v;
    (which === 'audio' ? vod.audio : vod.subs)[vp.item.id] = v;
    const panel = vp.tracksWrap.querySelector('.panel');
    panel.innerHTML = vp.tracksHtml();
    FOCUS.to(`[data-key="tr:${which === 'audio' ? 'a' : 's'}:${v}"]`, panel);
    setSubs();
    T.toast(`${which === 'audio' ? 'Audio' : 'Sous-titres'} : ${v}`);
  };

  // ---- Keys ------------------------------------------------------------------------------
  document.addEventListener('f:move', (e) => {
    const el = e.target; const k = el.dataset.kind; const d = e.detail;
    if (vp.open && isTop()) {
      if (k === 'vp-surface') {
        e.preventDefault();
        showCtl(); FOCUS.set(seekEl());
        if (d === 'left' || d === 'right') seek(d === 'right' ? 1 : -1);
        return;
      }
      if (k === 'vp-seek') {
        e.preventDefault();
        if (d === 'left' || d === 'right') seek(d === 'right' ? 1 : -1);
        else if (d === 'down') { FOCUS.set(vp.el.querySelector('[data-key="vp:toggle"]')); poke(); }
        return;
      }
      if (k === 'vp-btn') { poke(); if (d === 'down') e.preventDefault(); }
      return;
    }
    if (k === 'poster' && d === 'up' && el.closest('.vg-grid')) {
      const i = [...el.parentElement.children].indexOf(el);
      if (i < COLS) { e.preventDefault(); FOCUS.to('[data-key="vg:genre"]'); }
    }
  }, true);
  document.addEventListener('f:ok', (e) => {
    const el = e.target;
    if (!vp.open || !el.dataset) return;
    if (el.dataset.kind === 'vp-surface' || el.dataset.kind === 'vp-seek') { togglePlay(); if (el.dataset.kind === 'vp-surface') FOCUS.set(seekEl()); }
  });
  document.addEventListener('f:back', (e) => {
    if (!vp.open || !isTop()) return;
    if (vp.nextShown) { e.preventDefault(); A_.vnextno(); return; }
    if (vp.el.classList.contains('show-ctl') && vp.el.querySelector('.vp-msg').hidden) { e.preventDefault(); hideCtl(); }
  });
  document.addEventListener('f:menu', (e) => {
    const el = e.target;
    if (vp.open && isTop() && el.closest('.vplayer')) { e.preventDefault(); tracksPanel(); return; }
    if (el.dataset && el.dataset.kind === 'episode') { e.preventDefault(); episodeOptions(el); }
  });
  document.addEventListener('f:long', (e) => {
    if (e.target.dataset && e.target.dataset.kind === 'episode') { e.preventDefault(); episodeOptions(e.target); }
  });
  document.addEventListener('keydown', () => { if (vp.open && vp.el.classList.contains('show-ctl')) poke(); }, true);

  // Focus inside the sheets: lower part, seasons, episode info.
  document.addEventListener('focus:changed', (e) => {
    const el = e.detail.el;
    const page = el.closest('.sheet-page');
    if (!page) return;
    page.classList.toggle('is-low', !!el.closest('.sp-low'));
    if (el.dataset.kind === 'season') { clearTimeout(seasonTimer); seasonTimer = setTimeout(() => selectSeason(el), 200); }
    if (el.closest('.sp-track')) scrollTrack(el);
    const info = page.querySelector('.sp-epinfo');
    if (info) {
      if (el.dataset.kind === 'episode') {
        const ep = epById[el.dataset.ep];
        info.innerHTML = `<b>${label(ep)} · ${esc(ep.title)}</b><span>${esc(ep.synopsis)}</span>`;
      } else info.innerHTML = '';
    }
  });

  // Simulated states while the player is open.
  T.STATE_HOOKS.push((state, changed) => {
    if (!vp.open) return changed === 'shortMedia'; // nothing on screen depends on it

    if (changed === 'offline') {
      if (S.offline) { vp.playing = false; setMsg('offline'); } else { setMsg(null); vp.playing = true; updateTime(); FOCUS.set(surf()); showCtl(); }
    }
    if (changed === 'streamError' && S.streamError) { vp.failed = true; setMsg('error'); }
    if (changed === 'shortMedia') {
      const frac = vp.pos / vp.dur;
      vp.dur = S.shortMedia ? 90 : vp.minutes * 60;
      vp.pos = frac * vp.dur;
    }
    return true;
  });

  Object.assign(T.HINTS, {
    'vg-filter': [['OK', 'Choisir'], ['▼', 'Grille']],
    'sp-btn': [['OK', 'Valider'], ['▼', 'Plus bas'], ['Retour', 'Fermer la fiche']],
    season: [['◀▶', 'Saison'], ['▼', 'Épisodes']],
    episode: [['OK', 'Lire'], ['Menu', 'Options'], ['▲', 'Saisons']],
  });
  Object.assign(T.SPECS, {
    'vg-filter': { title: 'Filtre de la grille', keys: { 'OK': 'ouvre la liste des choix (panneau latéral)', '▼': 'grille' }, notes: ['Le filtre choisi reste quand on quitte et revient sur l\'écran.'] },
    'sp-btn': { title: 'Action de la fiche', keys: { 'OK': 'valide', '◀ ▶': 'action voisine', '▼': 'plus bas (même genre, saisons)', 'Retour': 'ferme la fiche, le focus revient sur l\'affiche' } },
    season: { title: 'Onglet de saison', keys: { '◀ ▶': 'saison voisine, les épisodes suivent', '▼': 'épisodes, sur celui à regarder' } },
    episode: { title: 'Épisode', keys: { 'OK': 'lit (reprend s\'il est commencé)', 'Menu / OK long': 'depuis le début, marquer comme vu, saison vue', '▲': 'saisons' }, notes: ['La barre indique un épisode commencé, « Vu » un épisode terminé. Le résumé s\'affiche sous la rangée.'] },
    'vp-surface': { title: 'Image du lecteur', keys: { 'OK': 'pause / lecture et commandes', '◀ ▶': 'recule / avance de 10 s', '▲ ▼': 'commandes', 'Menu': 'audio et sous-titres', 'Retour': 'quitte (position enregistrée)' } },
    'vp-seek': { title: 'Barre de lecture', keys: { '◀ ▶': '±10 s, le pas grandit si on insiste', 'OK': 'pause / lecture', '▼': 'boutons', 'Retour': 'masque les commandes' }, notes: ['« Fin à 23:12 » : l\'heure de fin compte plus qu\'un temps restant pour décider de lancer un épisode de plus.'] },
    'vp-btn': { title: 'Bouton du lecteur', keys: { 'OK': 'valide', '▲': 'barre de lecture', 'Retour': 'masque les commandes' } },
    'vp-nextbtn': { title: 'Épisode suivant', keys: { 'OK': 'lance tout de suite', 'Retour': 'écarte la carte' }, notes: ['Sans action, l\'épisode suivant démarre à la fin du décompte.'] },
    'vp-errbtn': { title: 'Action sur une erreur de lecture', keys: { 'OK': 'valide' } },
  });
})();
