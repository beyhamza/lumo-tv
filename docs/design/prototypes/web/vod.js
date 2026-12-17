/*
 * Lumo prototype — web, step 4: Films and Séries (grids, detail pages, inline players,
 * next episode) and the search page.
 *
 * Faithful to sources/[id]/vod, vod/[filmId], series, series/[seriesId], FilmPlayer,
 * EpisodePlayer, WatchlistControls and SearchResults; wording from messages/fr.json.
 * State in the URL (?categoryId, ?q, ?page, ?season, ?play, ?from=search, ?type).
 * Proposals are marked.
 */
(function () {
  'use strict';

  const W = window.WEBAPP; const D = window.LUMO; const A = window.ART; const S = PROTO.state; const { ACTS } = WEB;
  const { esc, nf, NEW, NB } = W;
  const PER = 48;
  const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
  const clock = (sec) => { sec = Math.max(0, Math.round(sec)); const h = Math.floor(sec / 3600); const m = Math.floor((sec % 3600) / 60); const s = sec % 60; return h ? `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}` : `${m}:${String(s).padStart(2, '0')}`; };
  let wl; let seen;
  const resetData = () => { wl = new Set(D.myList.map((x) => x.id)); seen = new Set(); };
  resetData();
  window.WEBVOD = { wl: () => wl, seen: () => seen };
  const prefs = () => window.WEBPREFS || { autoNext: true };

  // ---- Helpers shared by the grids -------------------------------------------------------------
  function href(c, over, keys = ['categoryId', 'q', 'page']) {
    const p = new URLSearchParams();
    keys.forEach((k) => { const v = k in over ? over[k] : c.q.get(k); if (v != null && v !== '') p.set(k, v); });
    Object.keys(over).filter((k) => !keys.includes(k) && over[k] != null).forEach((k) => p.set(k, over[k]));
    const s = p.toString(); return `${over.path || c.path}${s ? `?${s}` : ''}`;
  }
  function ctabs(id, on) {
    return `<nav class="ctabs" aria-label="Cette source"><a href="/fr/app/sources/${id}/channels">Chaînes</a>${W.hasVod() ? `<a class="${on === 'vod' ? 'on' : ''}" href="/fr/app/sources/${id}/vod">Films</a><a class="${on === 'series' ? 'on' : ''}" href="/fr/app/sources/${id}/series">Séries</a>` : ''}</nav>`;
  }
  const cwOf = (it, ep) => W.app().cw.find((x) => x.item === it && (!ep || x.episode === ep));
  function cwSeries(it) { return W.app().cw.find((x) => x.item === it); }

  // ---- Grids -------------------------------------------------------------------------------
  function grid(kind) {
    return (c) => {
      const isF = kind === 'vod'; const all = isF ? D.films : D.series; const id = c.params.id;
      const T = isF ? { t: 'Films', n: 'films', s: 'Rechercher un film', h: 'La recherche porte sur le titre du film, sans tenir compte des majuscules.', none: 'Aucun film ne correspond', empty: 'Aucun film dans cette catégorie' }
        : { t: 'Séries', n: 'séries', s: 'Rechercher une série', h: 'La recherche porte sur le titre de la série, sans tenir compte des majuscules.', none: 'Aucune série ne correspond', empty: 'Aucune série' };
      const head = `<a class="back" href="/fr/app/sources/${id}">‹ Revenir à la source</a><h1>${T.t}</h1>`;
      if (!W.hasVod()) {
        return `${head}<p class="mut sub">0 ${T.n}</p>${ctabs(id, kind)}<div class="w-empty big"><h2>${isF ? 'Aucun film' : 'Aucune série'}</h2><p class="mut">${isF ? 'Ce fournisseur ne propose pas de films.' : 'Cette source est une playlist M3U. Le format ne déclare ni saison ni épisode, et Lumo n\'invente pas d\'arbre à partir des titres. Les séries sont disponibles sur les sources Xtream.'}</p></div>`;
      }
      const cat = c.q.get('categoryId'); const q = (c.q.get('q') || '').trim();
      let list = cat ? all.filter((x) => x.genres.includes(cat)) : all;
      if (q) list = list.filter((x) => norm(x.title).includes(norm(q)));
      if (S.sortProposal) list = sorted(list, c.q.get('sort'));
      const pages = Math.max(1, Math.ceil(list.length / PER)); const p = Math.min(pages, Math.max(1, +(c.q.get('page') || 1)));
      const resume = W.app().cw.filter((x) => (isF ? x.item.kind === 'film' : x.item.kind === 'series'));
      const cats = D.genres.map((g) => [g, all.filter((x) => x.genres.includes(g)).length]).filter((x) => x[1]);
      const base = `/fr/app/sources/${id}/${kind}`;
      const card = (x) => `<a class="pc" href="${base}/${x.id}${cat || q || p > 1 ? `?${new URLSearchParams(Object.entries({ categoryId: cat, q, page: p > 1 ? p : '' }).filter((e) => e[1])).toString()}` : ''}"><span class="po">${A.poster(x, { noBadge: true })}</span><b>${esc(x.title)}</b><small class="mut">${x.year}</small></a>`;
      return `${head}<p class="mut sub">${nf(all.length)} ${T.n}</p>${ctabs(id, kind)}
        ${resume.length ? `<section class="rl"><div class="rl-h"><h2>Reprendre</h2></div><div class="rl-x">${resume.map((x) => { const it = x.item; const tot = x.episode ? x.episode.duration : it.duration; return `<a class="rs" href="${base}/${it.id}${isF ? '' : `?play=${x.episode.id}`}"><span class="po">${A.still(it)}<span class="bar"><i style="width:${Math.min(98, Math.round((x.positionMin / tot) * 100))}%"></i></span></span><b>${esc(it.title)}</b><small class="mut">${x.episode ? `S${x.episode.season} E${x.episode.number} · ` : ''}Reprise à ${clock(x.positionMin * 60)}</small></a>`; }).join('')}</div></section>` : ''}
        <form class="cat-search" data-form="vsearch" role="search"><label for="f-vq">${T.s}</label><div class="row"><input id="f-vq" name="q" type="search" value="${esc(q)}" maxlength="100"><button class="wb sec" type="submit">Chercher</button></div><p class="hint mut small">${T.h}</p></form>
        <div class="cat-cols"><nav class="cats" aria-label="Catégories"><a class="${cat ? '' : 'on'}" href="${href(c, { categoryId: null, page: null })}"><span>Toutes les catégories</span><span class="n">${all.length}</span></a>${cats.map(([g, n]) => `<a class="${cat === g ? 'on' : ''}" href="${href(c, { categoryId: g, page: null })}"><span>${g}</span><span class="n">${n}</span></a>`).join('')}</nav>
        <div class="cat-main">${S.sortProposal ? sortBar(c) : ''}${list.length ? `<div class="pgrid">${list.slice((p - 1) * PER, p * PER).map(card).join('')}</div>${pages > 1 ? `<nav class="pager-w">${p > 1 ? `<a class="wb out sm" href="${href(c, { page: p - 1 === 1 ? null : p - 1 })}">Page précédente</a>` : '<span></span>'}<span class="mut small">Page ${p} sur ${pages}</span>${p < pages ? `<a class="wb out sm" href="${href(c, { page: p + 1 })}">Page suivante</a>` : '<span></span>'}</nav>` : ''}`
          : `<div class="w-empty"><h2>${q ? T.none : T.empty}</h2><p class="mut">${q ? 'Essayez un autre mot, ou une autre orthographe.' : 'Choisissez une autre catégorie, ou revenez à la liste complète.'}</p></div>`}</div></div>`;
    };
  }
  const SORTS = [['', 'Ajout récent'], ['title', 'Titre'], ['year', 'Année'], ['rating', 'Note']];
  function sorted(list, k) {
    const l = list.slice();
    if (!k) return l.sort((a, b) => a.addedDaysAgo - b.addedDaysAgo);
    if (k === 'title') return l.sort((a, b) => a.title.localeCompare(b.title, 'fr'));
    if (k === 'year') return l.sort((a, b) => b.year - a.year);
    return l.sort((a, b) => b.rating - a.rating);
  }
  const sortBar = (c) => `<div class="sortb">${NB}<span class="mut small">Trier par</span>${SORTS.map(([k, l]) => `<a class="chip-w${(c.q.get('sort') || '') === k ? ' on' : ''}" href="${href(c, { sort: k || null, page: null }, ['categoryId', 'q', 'page', 'sort'])}">${l}</a>`).join('')}</div>`;
  ACTS.vsearch = (_, f) => WEB.go(href(WEB.ctx, { q: f.q.value.trim() || null, page: null }));

  // ---- Watchlist toggle ------------------------------------------------------------------------
  const wlBtn = (it) => (S.wlUnknown ? '<p class="mut small">Impossible de savoir pour le moment si ce titre est dans votre liste.</p>'
    : `<button class="wb ${wl.has(it.id) ? 'sec on-wl' : 'out'}" data-act="wl:${it.id}" aria-pressed="${wl.has(it.id)}" ${wl.has(it.id) ? 'aria-label="Dans ma liste. Appuyer pour retirer de ma liste"' : ''}>${wl.has(it.id) ? '✓ Dans ma liste' : '＋ Ajouter à ma liste'}</button>`);
  ACTS.wl = (id, b) => { if (wl.has(id)) wl.delete(id); else wl.add(id); b.outerHTML = wlBtn(W.byId[id]); };

  // ---- Back link (list or search) --------------------------------------------------------------
  function backLink(c, kind) {
    if (c.q.get('from') === 'search') {
      const p = new URLSearchParams(Object.entries({ q: c.q.get('q'), type: c.q.get('type'), page: c.q.get('page') }).filter((e) => e[1]));
      return `<a class="back" href="/fr/app/search?${p}">‹ Retour à la recherche</a>`;
    }
    const p = new URLSearchParams(Object.entries({ categoryId: c.q.get('categoryId'), q: c.q.get('q'), page: c.q.get('page') }).filter((e) => e[1])).toString();
    return `<a class="back" href="/fr/app/sources/${c.params.id}/${kind}${p ? `?${p}` : ''}">‹ ${kind === 'vod' ? 'Retour aux films' : 'Retour aux séries'}</a>`;
  }

  // ---- Player (shared by films and episodes) -----------------------------------------------------
  const vp = { key: null, item: null, ep: null, pos: 0, dur: 0, playing: false, timer: null, next: null, countdown: 0, cancelled: false, ended: false };
  function load(item, ep, from) {
    const tot = (ep ? ep.duration : item.duration) * 60;
    vp.item = item; vp.ep = ep; vp.dur = S.shortMedia ? 40 : tot; vp.key = (ep || item).id;
    const cw = cwOf(item, ep);
    vp.pos = from === 'start' || S.noSeek ? 0 : cw ? Math.min(vp.dur - 1, (cw.positionMin * 60) * (vp.dur / tot)) : 0;
    vp.playing = false; vp.ended = false; vp.next = null; vp.cancelled = false; clearInterval(vp.timer);
  }
  function save() {
    if (!vp.item) return;
    const app = W.app(); const tot = (vp.ep ? vp.ep.duration : vp.item.duration);
    const i = app.cw.findIndex((x) => x.item === vp.item); if (i >= 0) app.cw.splice(i, 1);
    if (vp.pos / vp.dur > 0.95) { seen.add(vp.key); return; }
    if (vp.pos > 5) app.cw.unshift({ item: vp.item, episode: vp.ep || undefined, positionMin: (vp.pos / vp.dur) * tot });
  }
  function start() {
    vp.playing = true; clearInterval(vp.timer);
    vp.timer = setInterval(() => {
      if (!vp.playing) return;
      vp.pos = Math.min(vp.dur, vp.pos + 0.25 * (S.shortMedia ? 1 : 1));
      paint();
      if (vp.pos >= vp.dur) end();
    }, 250);
    paint(true);
  }
  function end() {
    vp.playing = false; clearInterval(vp.timer); vp.ended = true; save();
    if (vp.ep) {
      const n = nextEp(vp.item, vp.ep);
      if (n) { vp.next = n; vp.countdown = 5; if (prefs().autoNext !== false) tickNext(); }
    }
    renderPlayer();
  }
  function tickNext() {
    clearInterval(vp.nt);
    vp.nt = setInterval(() => {
      if (vp.cancelled || !vp.next) { clearInterval(vp.nt); return; }
      vp.countdown -= 1; const el = document.querySelector('.nx-cd'); if (el) el.textContent = `Lecture dans ${vp.countdown} seconde${vp.countdown > 1 ? 's' : ''}`;
      if (vp.countdown <= 0) { clearInterval(vp.nt); ACTS.nxplay(); }
    }, 1000);
  }
  function nextEp(it, ep) {
    const all = it.seasons.flatMap((s) => s.episodes); const i = all.indexOf(ep);
    if (S.nextMissing) return null;
    return all[i + 1] || null;
  }
  function paint(full) {
    const box = document.querySelector('.vpl'); if (!box) return;
    if (full) { renderPlayer(); return; }
    const pct = (vp.pos / vp.dur) * 100;
    const r = box.querySelector('.nc-scrub'); if (r) r.value = pct;
    const t = box.querySelector('.nc-t'); if (t) t.textContent = `${clock(vp.pos)} / ${clock(vp.dur)}`;
    const lp = box.querySelector('.lc-prog i'); if (lp) lp.style.width = `${pct}%`;
  }
  function playerHtml() {
    const it = vp.item; const ep = vp.ep;
    if (vp.ended && vp.next) {
      const n = vp.next; const cw = cwOf(it, n);
      return `<div class="vpl"><div class="nx">${A.still(it)}<div class="nx-in"><p class="mut small">Épisode suivant : S${n.season} E${n.number}</p><h3>${esc(n.title)}</h3>${cw ? `<p class="small">Reprise à ${clock(cw.positionMin * 60)}</p>` : ''}
        ${vp.cancelled ? '<p class="small mut">Lecture automatique annulée.</p>' : prefs().autoNext !== false ? `<p class="nx-cd small">Lecture dans ${vp.countdown} secondes</p>` : ''}
        <div class="row"><button class="wb pri" data-act="nxplay">${prefs().autoNext !== false && !vp.cancelled ? 'Lire maintenant' : 'Lire l\'épisode suivant'}</button>${prefs().autoNext !== false && !vp.cancelled ? '<button class="wb out" data-act="nxcancel">Annuler</button>' : ''}<a class="wb out" href="${WEB.ctx.path}${WEB.ctx.q.get('season') ? `?season=${WEB.ctx.q.get('season')}` : ''}" data-act="vclose">Retour à la série</a></div></div></div></div>`;
    }
    if (vp.ended && ep && !vp.next) return `<div class="vpl"><div class="nx">${A.still(it)}<div class="nx-in"><h3>${S.nextMissing ? 'L\'épisode suivant n\'est pas disponible.' : 'Fin de la série'}</h3><p class="small mut">Votre progression est conservée.</p><a class="wb out" href="${WEB.ctx.path}" data-act="vclose">Retour à la série</a></div></div></div>`;
    const pct = (vp.pos / vp.dur) * 100; const lumo = S.lumoPlayer;
    return `<div class="vpl${lumo ? ' lumo' : ''}"><div class="pl-box"><video class="pl-v" muted playsinline></video>${vp.playing ? '' : `<button class="vbig" data-act="vtoggle" aria-label="Lecture">▶</button>`}
      ${lumo ? `<div class="lc vis"><div class="lc-top"><b>${esc(it.title)}${ep ? ` · S${ep.season} E${ep.number}` : ''}</b></div><div class="lc-bot"><div class="lc-prog seek" data-seekbar><i style="width:${pct}%"></i></div><div class="lc-row">
        <button data-act="vtoggle">${vp.playing ? '❚❚' : '▶'}</button><button data-act="vseek:-10" aria-label="Reculer de 10 s (←)">↺10</button><button data-act="vseek:10" aria-label="Avancer de 10 s (→)">10↻</button><span class="mono small nc-t">${clock(vp.pos)} / ${clock(vp.dur)}</span><span class="grow"></span>
        ${ep && nextEp(it, ep) ? '<button data-act="vnext" aria-label="Épisode suivant (n)">⏭</button>' : ''}<button data-act="tracks:audio">CC</button><button data-act="pip">⧉</button><button data-act="full">⛶</button></div></div></div>`
        : `<div class="nc"><button data-act="vtoggle" aria-label="Lecture">${vp.playing ? '❚❚' : '▶'}</button><span class="nc-t mono">${clock(vp.pos)} / ${clock(vp.dur)}</span><input class="nc-scrub" type="range" min="0" max="100" step="0.1" value="${pct}" ${S.noSeek ? 'disabled' : ''} aria-label="Position"><span>🔊</span><span>⛶</span><span>⋮</span></div>`}</div>
      <div class="pl-row">${['<button class="wb out sm" data-act="tracks:audio">Audio et sous-titres</button>', '<button class="wb out sm" data-act="tracks:quality">Qualité</button>', '<button class="wb out sm" data-act="pip">Fenêtre flottante</button>', S.noCast ? '' : '<button class="wb out sm" data-act="cast">Diffuser sur un appareil</button>'].join('')}<span class="grow"></span>${lumo ? '<span class="mut small">espace · ← → · n · f</span>' : ''}</div>
      ${S.noSeek ? '<p class="note-w small">Votre fournisseur ne permet pas à un navigateur de se déplacer dans ce film : il renvoie le fichier entier quelle que soit la position demandée. La lecture part du début.</p>' : ''}</div>`;
  }
  function renderPlayer() {
    const host = document.querySelector('[data-vhost]'); if (!host) return;
    host.innerHTML = playerHtml();
    const v = host.querySelector('.pl-v');
    if (v) MEDIA.attach(v, { hue: vp.item.hue, seed: vp.item.year, label: vp.item.title, sub: vp.ep ? `S${vp.ep.season} E${vp.ep.number} · ${vp.ep.title}` : '', frozen: () => !vp.playing, clock: () => vp.pos });
    if (v) v.play().catch(() => {});
    const r = host.querySelector('.nc-scrub');
    if (r) r.addEventListener('input', () => { vp.pos = (r.value / 100) * vp.dur; paint(); });
    const sb = host.querySelector('[data-seekbar]');
    if (sb) sb.addEventListener('click', (e) => { const b = sb.getBoundingClientRect(); vp.pos = ((e.clientX - b.left) / b.width) * vp.dur; paint(); });
  }
  ACTS.vtoggle = () => { if (vp.playing) { vp.playing = false; save(); renderPlayer(); } else start(); };
  ACTS.vseek = (s) => { if (S.noSeek) return; vp.pos = Math.max(0, Math.min(vp.dur - 1, vp.pos + +s)); paint(); };
  ACTS.vnext = () => { save(); const n = nextEp(vp.item, vp.ep); WEB.go(`${WEB.ctx.path}?season=${n.season}&play=${n.id}`, { replace: true }); };
  ACTS.nxplay = () => { clearInterval(vp.nt); const n = vp.next; WEB.go(`${WEB.ctx.path}?season=${n.season}&play=${n.id}&auto=1`, { replace: true }); };
  ACTS.nxcancel = () => { vp.cancelled = true; clearInterval(vp.nt); renderPlayer(); };
  ACTS.vclose = () => { clearInterval(vp.nt); save(); vp.item = null; WEB.go(WEB.ctx.path + (WEB.ctx.q.get('season') ? `?season=${WEB.ctx.q.get('season')}` : '')); };
  // Film page buttons
  ACTS.fplay = (mode) => { const it = W.byId[WEB.ctx.params.fid]; load(it, null, mode); start(); document.querySelector('[data-vhost]').scrollIntoView({ block: 'center' }); };

  document.addEventListener('keydown', (e) => {
    if (!vp.item || !document.querySelector('.vpl') || /INPUT|TEXTAREA/.test(e.target.tagName) || (e.target.closest && e.target.closest('.proto-bar'))) return;
    if (!S.lumoPlayer) return;
    if (e.key === ' ' || e.key === 'k') { e.preventDefault(); ACTS.vtoggle(); }
    if (e.key === 'ArrowRight' || e.key === 'ArrowLeft') { e.preventDefault(); ACTS.vseek(e.key === 'ArrowRight' ? 10 : -10); }
    if (e.key === 'n' && vp.ep && nextEp(vp.item, vp.ep)) ACTS.vnext();
  }, true);

  // ---- Film detail -------------------------------------------------------------------------------
  function film(c) {
    const it = W.byId[c.params.fid];
    if (!it || it.kind !== 'film') return `${backLink(c, 'vod')}<div class="w-empty big"><h2>Ce film n'est plus dans votre catalogue.</h2><p class="mut">Actualisez la liste.</p></div>`;
    if (vp.key !== it.id) { save(); load(it, null); }
    const cw = cwOf(it); const done = seen.has(it.id);
    const acts = done ? '<button class="wb pri" data-act="fplay:start">▶ Revoir</button>'
      : cw && !S.noSeek ? `<button class="wb pri" data-act="fplay:resume">▶ Reprendre à ${clock(cw.positionMin * 60)}</button><button class="wb out" data-act="fplay:start">Recommencer</button>` : '<button class="wb pri" data-act="fplay:start">▶ Regarder</button>';
    return `<div class="dt">${backLink(c, 'vod')}<div class="dt-head"><span class="dt-po">${A.poster(it, { noBadge: true })}</span><div class="dt-meta"><h1>${esc(it.title)}</h1>
      <p class="mut">${it.year} · ${it.duration} min · ★ ${it.rating}</p><p class="mut small">${it.genres.join(', ')}</p><div class="row">${acts}${wlBtn(it)}</div>
      ${cw && !done ? `<div class="dt-prog"><span class="bar thin"><i style="width:${Math.round((cw.positionMin / it.duration) * 100)}%"></i></span><small class="mut">Reste ${Math.round(it.duration - cw.positionMin)} min</small>${NB}</div>` : ''}</div></div>
      <div data-vhost class="vhost"></div>
      <h2 class="dt-h2">Synopsis</h2><p class="dt-syn">${S.noSynopsis ? '<span class="mut">Cette source ne donne pas de synopsis pour ce film.</span>' : esc(it.synopsis)}</p>
      <p class="mut small">Audio : ${it.audio.join(', ')}${it.subtitles.length ? ` · Sous-titres : ${it.subtitles.join(', ')}` : ''}</p>
      ${S.similar ? `<h2 class="dt-h2">Dans le même genre ${NB}</h2><div class="rl-x">${D.films.filter((x) => x !== it && x.genres.includes(it.genres[0])).slice(0, 10).map((x) => `<a class="pc sm" href="/fr/app/sources/${c.params.id}/vod/${x.id}"><span class="po">${A.poster(x, { noBadge: true })}</span><b>${esc(x.title)}</b></a>`).join('')}</div>` : ''}</div>`;
  }

  // ---- Series detail ---------------------------------------------------------------------------
  function seriesPage(c) {
    const it = W.byId[c.params.sid];
    if (!it || it.kind !== 'series') return `${backLink(c, 'series')}<div class="w-empty big"><h2>Cette série n'est plus dans votre catalogue.</h2></div>`;
    const playId = c.q.get('play'); const all = it.seasons.flatMap((s) => s.episodes);
    const playing = playId ? all.find((e) => e.id === playId) : null;
    if (playing && vp.key !== playing.id) { save(); load(it, playing, c.q.get('auto') ? 'resume' : 'resume'); }
    if (!playing && vp.item && vp.ep) { save(); vp.item = null; vp.key = null; }
    const cw = cwSeries(it); const avg = Math.round(all.reduce((t, e) => t + e.duration, 0) / all.length);
    let cta;
    if (cw && cw.episode) cta = [`Reprendre S${cw.episode.season} E${cw.episode.number} à ${clock(cw.positionMin * 60)}`, cw.episode];
    else {
      const lastSeen = [...all].reverse().find((e) => seen.has(e.id));
      if (lastSeen) { const n = all[all.indexOf(lastSeen) + 1]; cta = n ? [`Regarder l'épisode suivant : S${n.season} E${n.number}`, n] : [`Revoir depuis S1 E1`, all[0]]; } else cta = ['Regarder S1 E1', all[0]];
    }
    const sN = Math.min(it.seasons.length, Math.max(1, +(c.q.get('season') || (playing ? playing.season : cta[1].season))));
    const season = it.seasons[sN - 1];
    const tree = S.treeFailed ? '<div class="w-empty"><p class="mut">Votre fournisseur n\'a pas répondu. La série est toujours là — réessayez dans un instant.</p><button class="wb sec" data-act="treeretry">Réessayer</button></div>'
      : S.noSeasons ? '<div class="w-empty"><h2>Aucun épisode listé</h2><p class="mut">Votre fournisseur liste cette série mais n\'a renvoyé aucune saison pour elle. Il ne manque rien de notre côté.</p></div>'
        : `<nav class="seasons" aria-label="Saisons">${it.seasons.map((s) => `<a class="chip-w${s.number === sN ? ' on' : ''}" href="${c.path}?season=${s.number}">Saison ${s.number}</a>`).join('')}</nav>
        ${S.countMismatch ? `<p class="note-w small">Votre fournisseur annonce ${season.episodes.length + 2} épisodes pour cette saison et en a listé ${season.episodes.length}.</p>` : ''}
        <ol class="eps" aria-label="Épisodes">${season.episodes.map((e) => { const ec = cwOf(it, e); const done = seen.has(e.id); const pct = ec ? Math.round((ec.positionMin / e.duration) * 100) : done ? 100 : 0;
          return `<li class="ep${playing === e ? ' on' : ''}"><a href="${c.path}?season=${sN}&play=${e.id}"><span class="en mono">${e.number}</span><span class="grow"><b>${esc(e.title)}</b><small class="mut">${done ? 'Vu' : ec ? `Reprise à ${clock(ec.positionMin * 60)}` : ''}</small>${pct ? `<span class="bar thin"><i style="width:${pct}%"></i></span>` : ''}</span><span class="mut small">${e.duration} min</span></a></li>`; }).join('')}</ol>`;
    return `<div class="dt">${backLink(c, 'series')}<div class="dt-head"><span class="dt-po">${A.poster(it, { noBadge: true })}</span><div class="dt-meta"><h1>${esc(it.title)}</h1>
      <p class="mut">${it.year} · ${it.seasons.length} saison${it.seasons.length > 1 ? 's' : ''} · ~${avg} min par épisode · ★ ${it.rating}</p><p class="dt-syn">${S.noSynopsis ? '<span class="mut">Cette source ne donne pas de synopsis pour cette série.</span>' : esc(it.synopsis)}</p>
      <div class="row">${S.noSeasons || S.treeFailed ? '' : `<a class="wb pri" href="${c.path}?season=${cta[1].season}&play=${cta[1].id}">▶ ${cta[0]}</a>`}${wlBtn(it)}</div></div></div>
      ${playing ? '<div data-vhost class="vhost"></div>' : ''}<h2 class="dt-h2">Épisodes</h2>${tree}</div>`;
  }
  ACTS.treeretry = () => PROTO.setState('treeFailed', false);

  // ---- Search -------------------------------------------------------------------------------
  let recent = ['brigade', 'phare'];
  function searchAll(q) {
    const n = norm(q); const has = (t) => norm(t).includes(n);
    const ch = W.chans();
    return { channels: ch.filter((x) => has(x.name)), films: W.hasVod() ? D.films.filter((x) => has(x.title)) : [], series: W.hasVod() ? D.series.filter((x) => has(x.title)) : [],
      now: S.searchNow ? ch.filter((x) => { const p = D.nowOn(x); return p && has(p.title); }) : [] };
  }
  const TT = { channels: 'Chaînes', films: 'Films', series: 'Séries', now: 'À l\'antenne' };
  function search(c) {
    const src = W.active();
    if (!src) return '<h1>Recherche</h1><div class="w-empty big"><h2>Choisissez d\'abord une source</h2><p class="mut">La recherche s\'effectue dans la source active. Choisissez la source à parcourir dans le menu, sous « Source active ».</p></div>';
    const q = (c.q.get('q') || '').trim(); const type = c.q.get('type') || 'all'; const page = Math.max(1, +(c.q.get('page') || 1));
    const types = ['channels', ...(W.hasVod() ? ['films', 'series'] : []), ...(S.searchNow ? ['now'] : [])];
    const r = q ? searchAll(q) : null;
    const tab = (t, l) => `<a class="tab${type === t ? ' on' : ''}" href="/fr/app/search?${new URLSearchParams({ q, ...(t === 'all' ? {} : { type: t }) })}">${l}${r && S.searchCounts ? ` <span class="cnt">${t === 'all' ? types.reduce((a, k) => a + r[k].length, 0) : r[t].length}</span>` : ''}</a>`;
    const form = `<form class="cat-search" data-form="ssubmit" role="search"><label for="f-sq">Rechercher</label><div class="row"><input id="f-sq" name="q" type="search" value="${esc(q)}" autocomplete="off"><button class="wb pri" type="submit">Rechercher</button></div>
      <p class="hint mut small" data-hint>La recherche porte sur les noms et les titres, sans tenir compte des majuscules.</p></form>`;
    let body;
    if (!q) {
      body = `<div class="w-empty"><h2>Saisissez une recherche</h2><p class="mut">Les chaînes, films et séries de la source active sont cherchés en même temps.</p></div>
        ${S.recentSearches && recent.length ? `<div class="recent">${NB}<span class="mut small">Recherches récentes</span>${recent.map((x) => `<a class="chip-w" href="/fr/app/search?q=${encodeURIComponent(x)}">↺ ${esc(x)}</a>`).join('')}<button class="wl lk small" data-act="srclear">Effacer</button></div>` : ''}`;
    } else {
      const ret = { q, ...(type !== 'all' ? { type } : {}), ...(page > 1 ? { page } : {}) };
      const link = (x) => (x.kind === 'channel' ? `/fr/app/sources/${src.id}/channels?play=${x.id}` : `/fr/app/sources/${src.id}/${x.kind === 'film' ? 'vod' : 'series'}/${x.id}?${new URLSearchParams({ from: 'search', ...ret })}`);
      const row = (x, k) => (x.kind === 'channel'
        ? `<a class="sres" href="${link(x)}">${A.logo(x)}<span><b>${esc(x.name)}</b><small class="mut">${k === 'now' ? `<span class="live-t">${esc(D.nowOn(x).title)}</span> · en ce moment` : `${x.number} · ${x.groupName}`}</small></span></a>`
        : `<a class="sres" href="${link(x)}"><span class="sres-po">${A.poster(x, { noBadge: true })}</span><span><b>${esc(x.title)}</b><small class="mut">${x.year}${x.kind === 'series' ? ` · ${x.seasons.length} saison${x.seasons.length > 1 ? 's' : ''}` : ` · ${x.duration} min`}</small></span></a>`);
      const failed = (k) => S.searchSectionFailed && k === 'films';
      const total = types.reduce((a, k) => a + r[k].length, 0);
      if (!total && !S.searchSectionFailed) body = `<div class="w-empty"><h2>Aucun résultat pour « ${esc(q)} » dans ${esc(src.name)}.</h2><p class="mut">Essayez un autre mot ou une autre orthographe.</p><a class="wb sec" href="/fr/app/search">Effacer la recherche</a></div>`;
      else if (type === 'all') {
        body = types.filter((k) => r[k].length || failed(k)).map((k) => `<section class="ss"><div class="rl-h"><h2>${TT[k]}${k === 'now' ? NB : ''}</h2><span class="grow"></span>${r[k].length > 4 && !failed(k) ? `<a class="wl small" href="/fr/app/search?${new URLSearchParams({ q, type: k })}">Voir tous</a>` : ''}</div>
          ${failed(k) ? '<div class="rl-fail"><span>Cette partie n\'a pas pu être chargée</span><button class="wb sec sm" data-act="sretry">Réessayer</button></div>' : `<div class="srl">${r[k].slice(0, 4).map((x) => row(x, k)).join('')}</div>`}</section>`).join('');
      } else {
        const l = r[type] || []; const pages = Math.max(1, Math.ceil(l.length / 20)); const p = Math.min(page, pages);
        body = l.length ? `<div class="srl">${l.slice((p - 1) * 20, p * 20).map((x) => row(x, type)).join('')}</div>${pages > 1 ? `<nav class="pager-w">${p > 1 ? `<a class="wb out sm" href="/fr/app/search?${new URLSearchParams({ q, type, ...(p - 1 > 1 ? { page: p - 1 } : {}) })}">Précédent</a>` : '<span></span>'}<span class="mut small">Page ${p} sur ${pages}</span>${p < pages ? `<a class="wb out sm" href="/fr/app/search?${new URLSearchParams({ q, type, page: p + 1 })}">Suivant</a>` : '<span></span>'}</nav>` : ''}`
          : `<div class="w-empty"><h2>Aucun résultat pour cette recherche</h2><p class="mut">Essayez un autre mot ou une autre orthographe.</p><a class="wb sec" href="/fr/app/search?q=${encodeURIComponent(q)}">Tous les résultats</a></div>`;
      }
    }
    return `<h1>Recherche</h1><p class="mut sub">Dans ${esc(src.name)}</p>${form}${q ? `<nav class="tabs" aria-label="Types de résultat">${tab('all', 'Tous')}${types.map((t) => tab(t, TT[t])).join('')}</nav>` : ''}<div class="s-body">${body}</div>`;
  }
  function searchAfter(el, c) {
    const i = el.querySelector('#f-sq'); if (!i) return;
    if (!c.q.get('q')) i.focus();
    const hint = el.querySelector('[data-hint]');
    let t = null;
    i.addEventListener('input', () => {
      const tooLong = i.value.length > 100;
      hint.classList.toggle('err-t', tooLong);
      hint.textContent = tooLong ? 'La recherche est limitée à 100 caractères. Raccourcissez-la pour continuer.' : 'La recherche porte sur les noms et les titres, sans tenir compte des majuscules.';
      el.querySelector('button[type="submit"]').disabled = tooLong;
      if (S.liveSearch && !tooLong) { clearTimeout(t); t = setTimeout(() => { const q = i.value.trim(); WEB.go(`/fr/app/search${q ? `?${new URLSearchParams({ q, ...(c.q.get('type') ? { type: c.q.get('type') } : {}) })}` : ''}`, { replace: true }); const n = document.querySelector('#f-sq'); n.focus(); n.setSelectionRange(n.value.length, n.value.length); }, 300); }
    });
  }
  ACTS.ssubmit = (_, f) => {
    const q = f.q.value.trim(); if (q.length > 100) return;
    if (q.length > 1) recent = [q.toLowerCase(), ...recent.filter((x) => x !== q.toLowerCase())].slice(0, 6);
    const type = WEB.ctx.q.get('type');
    WEB.go(`/fr/app/search${q ? `?${new URLSearchParams({ q, ...(type ? { type } : {}) })}` : ''}`);
  };
  ACTS.srclear = () => { recent = []; WEB.render(); };
  ACTS.sretry = (_, b) => { b.textContent = 'Nouvelle tentative…'; b.disabled = true; setTimeout(() => PROTO.setState('searchSectionFailed', false), 700); };

  // ---- Pages ---------------------------------------------------------------------------------
  const gridNotes = (k) => () => [
    `Grille de ${k === 'vod' ? 'films' : 'séries'} : affiches 2:3 avec titre et année, 2 à 4 colonnes selon la largeur, 48 par page. Catégories à gauche, recherche par titre, rangée « Reprendre » au-dessus.`,
    'Aucun tri aujourd\'hui (ordre de la source).', NEW('un tri Ajout récent · Titre · Année · Note (état « Tri des grilles »).'),
    'Source M3U (deuxième source) : les séries expliquent pourquoi il n\'y en a pas.',
  ];
  W.page('/fr/app/sources/:id/vod', { title: 'Films', render: grid('vod'), notes: gridNotes('vod') });
  W.page('/fr/app/sources/:id/series', { title: 'Séries', render: grid('series'), notes: gridNotes('series') });
  W.page('/fr/app/sources/:id/vod/:fid', { title: (c) => (W.byId[c.params.fid] || {}).title || 'Film', render: film,
    after(el, c) { if (el.querySelector('[data-vhost]')) { renderPlayer(); if (c.q.get('play') && !vp.playing) { load(W.byId[c.params.fid], null, 'resume'); start(); } } },
    notes: () => ['Fiche : affiche, titre, « année · durée · note », Ma liste, puis Regarder — ou Reprendre à hh:mm et Recommencer — ou Revoir après 95 %.',
      'Le lecteur est dans la page, sous les boutons ; la position est gardée à la pause et en quittant la page (Continuer la retrouve).',
      'Venu de la recherche : « Retour à la recherche » rouvre la même recherche, au même filtre et à la même page.',
      'États : synopsis absent, fournisseur qui empêche de se déplacer dans le film (« La lecture part du début »), liste inconnue.',
      NEW('le reste à regarder sous les boutons ; « Dans le même genre » (état) ; le lecteur aux commandes Lumo (état « Lecteur proposé ») avec ← → 10 s et espace.')] });
  W.page('/fr/app/sources/:id/series/:sid', { title: (c) => (W.byId[c.params.sid] || {}).title || 'Série', render: seriesPage,
    after(el, c) { if (el.querySelector('[data-vhost]')) { renderPlayer(); if (!vp.playing && !vp.ended) start(); el.querySelector('[data-vhost]').scrollIntoView({ block: 'center' }); } },
    notes: () => ['Fiche : affiche, « ~N min par épisode », synopsis, un bouton qui sait où vous en êtes : Reprendre S1 E3 à…, Regarder l\'épisode suivant…, Regarder S1 E1, Revoir depuis….',
      'Saisons en onglets (?season=), épisodes avec progression, « Reprise à… » ou « Vu ». Un épisode se lit dans la page (?play=).',
      'À la fin : « Épisode suivant : S1 E4 », « Lecture dans 5 secondes » si l\'épisode suivant automatique est activé (Réglages › Lecture), « Lire maintenant » ou « Retour à la série ». Activez « Films et épisodes courts » pour le voir vite.',
      'États : aucun épisode listé, nombre d\'épisodes annoncé différent, fournisseur qui ne répond pas, épisode suivant indisponible.',
      NEW('« Annuler » pendant le compte à rebours ; la touche n pour l\'épisode suivant avec le lecteur proposé.')] });
  W.page('/fr/app/search', { title: 'Recherche', render: search, after: searchAfter, notes: () => [
    '« Dans <source> », un champ et « Rechercher » : la recherche part à l\'envoi (formulaire classique, l\'adresse garde ?q=).',
    'Onglets Tous · Chaînes · Films · Séries (seulement les types de la source). « Tous » : 4 résultats par type et « Voir tous » ; un type : 20 par page.',
    'Une partie qui échoue le dit et propose « Réessayer » sans cacher les autres (état). Plus de 100 caractères : message et bouton grisé.',
    NEW('les mêmes améliorations que sur le téléviseur et le téléphone, chacune derrière un état : le nombre de résultats sur chaque onglet, « À l\'antenne », la recherche pendant la saisie, les recherches récentes.')] });

  window.WEB_STATES.push(
    { id: 'shortMedia', label: 'Films et épisodes courts (40 s)', group: 'Films et séries' },
    { id: 'noSeek', label: 'Fournisseur sans déplacement dans le film', group: 'Films et séries' },
    { id: 'noSynopsis', label: 'Pas de synopsis', group: 'Films et séries' },
    { id: 'wlUnknown', label: 'Ma liste inconnue', group: 'Films et séries' },
    { id: 'noSeasons', label: 'Série sans épisode', group: 'Films et séries' },
    { id: 'countMismatch', label: 'Nombre d\'épisodes différent', group: 'Films et séries' },
    { id: 'treeFailed', label: 'Épisodes : le fournisseur ne répond pas', group: 'Films et séries' },
    { id: 'nextMissing', label: 'Épisode suivant indisponible', group: 'Films et séries' },
    { id: 'sortProposal', label: 'Tri des grilles', group: 'Films et séries' },
    { id: 'similar', label: 'Dans le même genre', group: 'Films et séries' },
    { id: 'searchCounts', label: 'Nombres sur les onglets', group: 'Recherche' },
    { id: 'searchNow', label: 'Filtre « À l\'antenne »', group: 'Recherche' },
    { id: 'liveSearch', label: 'Recherche pendant la saisie', group: 'Recherche' },
    { id: 'recentSearches', label: 'Recherches récentes', group: 'Recherche' },
    { id: 'searchSectionFailed', label: 'Une partie échoue', group: 'Recherche' },
  );
  const prevOn = window.WEB_ONSTATE;
  window.WEB_ONSTATE = (state, changed) => {
    prevOn(state, changed);
    if (!changed) { resetData(); recent = ['brigade', 'phare']; clearInterval(vp.timer); clearInterval(vp.nt); vp.item = null; vp.key = null; }
    if (changed === 'shortMedia' || changed === 'noSeek') { clearInterval(vp.timer); vp.key = null; }
  };
  // Leaving a player page by any route keeps the position.
  (WEB.beforeRender = WEB.beforeRender || []).push((ctx) => {
    if (vp.item && WEB.ctx && ctx.path !== WEB.ctx.path) { vp.playing = false; clearInterval(vp.timer); clearInterval(vp.nt); save(); vp.item = null; vp.key = null; }
  });
})();
