/*
 * Lumo prototype — Android phone, step 3: Explorer › Films and Séries (grids with
 * categories and search), film and series pages, and the video player (play/pause,
 * scrubber, ±10 s, tracks, next episode, saved position, cast, floating window).
 *
 * Faithful to VodMobileScreen, VodDetailMobileScreen, SeriesDetailMobileScreen,
 * VodPlayerMobileScreen: category chips, "Regarder" / "Reprendre à …" + "Recommencer" /
 * "Revoir", "Ajouter à ma liste", season chips hidden with one season, next episode
 * "À suivre dans 10 s" with "Lire" and "Retour à la série". Proposals are marked.
 */
(function () {
  'use strict';

  const M = window.M;
  const { app, S, D, A, esc, dur, nf, ACTS, SCREENS, NOTES, NEW, byId } = M;

  app.seen = new Set([D.films[2].id, D.films[9].id, D.series[1].seasons[0].episodes[0].id, D.series[1].seasons[0].episodes[1].id, D.series[1].seasons[0].episodes[2].id]);
  const epById = {};
  D.series.forEach((s) => s.seasons.forEach((se) => se.episodes.forEach((e) => { epById[e.id] = { s, e }; })));
  const mmss = (sec) => { sec = Math.max(0, Math.floor(sec)); const h = Math.floor(sec / 3600); const m = Math.floor((sec % 3600) / 60); const s = sec % 60; return h ? `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}` : `${m}:${String(s).padStart(2, '0')}`; };
  const cwOf = (id) => app.cw.find((c) => (c.episode ? c.episode.id === id : c.item.id === id));
  const cwSeries = (sid) => app.cw.find((c) => c.episode && c.item.id === sid);
  const epArt = (s, e) => ({ ...s, hue: (s.hue + e.season * 40 + e.number * 17) % 360, shape: (s.shape + e.number) % 4 });
  const allEps = (s) => s.seasons.flatMap((se) => se.episodes);
  const nextEp = (s, e) => { const l = allEps(s); return l[l.indexOf(e) + 1] || null; };

  // ---- Grids ------------------------------------------------------------------------------------
  const gs = { films: { cat: 'all', q: '', searching: false, sort: 'recent' }, series: { cat: 'all', q: '', searching: false, sort: 'recent' } };
  const norm = (t) => t.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
  function items(kind) {
    const g = gs[kind];
    let list = (kind === 'films' ? D.films : D.series).filter((i) => g.cat === 'all' || i.genres.includes(g.cat));
    if (g.q.trim()) { const q = norm(g.q.trim()); list = list.filter((i) => norm(i.title).split(/[^a-z0-9]+/).some((w) => w.startsWith(q))); }
    const by = { recent: (a, b) => a.addedDaysAgo - b.addedDaysAgo, rating: (a, b) => b.rating - a.rating, az: (a, b) => a.title.localeCompare(b.title, 'fr') }[g.sort];
    return list.slice().sort(by);
  }
  function card(i) {
    const c = i.kind === 'film' ? cwOf(i.id) : cwSeries(i.id);
    const pct = c ? Math.round((c.positionMin / (c.episode ? c.episode.duration : i.duration)) * 100) : 0;
    return `<div class="g-card tapc" data-tap="open:${i.id}" data-long="itemmenu:${i.id}"><div class="img">${A.poster(i, { noBadge: true })}
      ${app.seen.has(i.id) ? '<span class="seen">✓</span>' : ''}${c ? `<span class="prog"><i style="width:${pct}%"></i></span>` : ''}</div></div>`;
  }
  function gridBody(kind) {
    const list = items(kind); const g = gs[kind];
    if (S.syncing) {
      return `<div class="m-notice"><div class="grow"><b>Premier téléchargement.</b> ${kind === 'films' ? 'Les films' : 'Les séries'} arrivent au fil de l'eau.<div class="bar-p"><i style="width:${Math.round((app.sync.done / app.sync.total) * 100)}%"></i></div><span class="sync-n">${nf(app.sync.done)} sur ${nf(app.sync.total)}</span></div></div>
        <div class="g-grid">${list.slice(0, 18).map(card).join('')}</div>`;
    }
    if (!list.length) return `<div class="m-empty" style="padding-top:30px"><h2>Aucun ${kind === 'films' ? 'film' : 'titre'} pour « ${esc(g.q)} »</h2><p>Essayez le début d'un mot du titre${g.cat !== 'all' ? ', ou la catégorie « Tous »' : ''}.</p></div>`;
    return `<div class="g-count">${nf(list.length)} ${kind === 'films' ? `film${list.length > 1 ? 's' : ''}` : `série${list.length > 1 ? 's' : ''}`}</div><div class="g-grid">${list.map(card).join('')}</div>`;
  }
  function gridScreen(kind) {
    return {
      render() {
        const g = gs[kind];
        const cats = [['all', 'Tous'], ...D.genres.map((x) => [x, x]).filter(([x]) => (kind === 'films' ? D.films : D.series).some((i) => i.genres.includes(x)))];
        const sortL = { recent: 'Ajoutés récemment', rating: 'Mieux notés', az: 'De A à Z' };
        return `<div class="lv-tools"><button class="sort-b" data-tap="gsort:${kind}">⇅ ${sortL[g.sort]}</button><div class="grow"></div>
            <button class="ph-icon sm${g.searching || g.q ? ' on' : ''}" data-tap="gsearch:${kind}" aria-label="Rechercher ${kind === 'films' ? 'un film' : 'une série'}">⌕</button></div>
          ${g.searching || g.q ? `<div class="lv-find"><input type="search" placeholder="${kind === 'films' ? 'Rechercher un film' : 'Rechercher une série'}" value="${esc(g.q)}" autocomplete="off"><button class="ph-link" data-tap="gsearchoff:${kind}">Annuler</button></div>` : ''}
          <div class="rail-x chips-x">${cats.map(([id, l]) => `<button class="chip-m${g.cat === id ? ' on' : ''}" data-tap="gcat:${kind}:${id}">${l}</button>`).join('')}</div>
          <div class="m-scroll g-body">${gridBody(kind)}</div>`;
      },
      after(el) {
        const i = el.querySelector('.lv-find input');
        if (i) {
          if (gs[kind].searching) setTimeout(() => { i.focus(); }, 0);
          i.addEventListener('input', () => { gs[kind].q = i.value; el.querySelector('.g-body').innerHTML = gridBody(kind); });
        }
        const on = el.querySelector('.chips-x .on'); if (on) on.scrollIntoView({ inline: 'nearest', block: 'nearest' });
      },
    };
  }
  SCREENS.explore_films = gridScreen('films');
  SCREENS.explore_series = gridScreen('series');
  const prevNotes = NOTES.explore;
  NOTES.explore = (arg) => {
    const sec = (arg || 'live').split(':')[0];
    if (sec === 'live') return prevNotes(arg);
    return [
      'Catégories en pastilles (« Tous » puis les genres présents) ; ⌕ cherche dans le titre sans quitter la grille.',
      NEW('trois affiches par ligne au lieu de deux : un tiers de titres en plus à l\'écran, l\'affiche reste lisible (titre dans l\'image).'),
      NEW('un tri « Ajoutés récemment · Mieux notés · De A à Z » ; aujourd\'hui l\'ordre est celui de la source.'),
      'Sur l\'affiche : ✓ si c\'est vu, une barre si c\'est commencé. Appui long : fiche, ma liste.',
      'Pendant le premier téléchargement, la progression s\'affiche au-dessus des titres déjà arrivés.',
    ];
  };
  ACTS.gcat = (a) => { const [k, c] = a.split(':'); gs[k].cat = c; M.render(); };
  ACTS.gsearch = (k) => { gs[k].searching = true; M.render(); };
  ACTS.gsearchoff = (k) => { gs[k].searching = false; gs[k].q = ''; M.render(); };
  ACTS.gsort = (k) => {
    const o = (v, l) => `<button class="sh-row" data-tap="gsortset:${k}:${v}"><span class="grow">${l}</span>${gs[k].sort === v ? '<span class="ok">✓</span>' : ''}</button>`;
    M.sheet(`<p class="sh-title">Trier</p>${o('recent', 'Ajoutés récemment')}${o('rating', 'Mieux notés')}${o('az', 'De A à Z')}`);
  };
  ACTS.gsortset = (a) => { const [k, v] = a.split(':'); gs[k].sort = v; M.closeSheet(); M.render(); };

  // ---- Film and series pages -----------------------------------------------------------------
  function hero(i) {
    return `<div class="dt-hero">${A.backdrop(i)}<button class="ph-icon dt-back" data-tap="back" aria-label="Retour">‹</button>
      <button class="ph-icon dt-more" data-tap="itemmenu:${i.id}" aria-label="Plus">⋮</button></div>
      <div class="dt-top"><div class="dt-po">${A.poster(i, { noBadge: true })}</div><div class="grow"><h1>${esc(i.title)}</h1>
      <p class="meta">${i.year} · ${i.kind === 'film' ? dur(i.duration) : `${i.seasons.length} saison${i.seasons.length > 1 ? 's' : ''}`} · ★ ${i.rating}</p><p class="meta">${i.genres.join(' · ')}</p></div></div>`;
  }
  const listBtn = (i) => `<button class="pbtn ${app.myList.has(i.id) ? 'in' : ''}" data-tap="mylistd:${i.id}">${app.myList.has(i.id) ? '✓ Dans ma liste' : '＋ Ajouter à ma liste'}</button>`;
  function filmBody(f) {
    const c = cwOf(f.id); const seen = app.seen.has(f.id);
    const main = c ? `<button class="pbtn primary" data-tap="playvod:${f.id}::resume">▶ Reprendre à ${mmss(c.positionMin * 60)}</button>
        <div class="dt-prog"><div class="bar"><i style="width:${Math.round((c.positionMin / f.duration) * 100)}%"></i></div><span>reste ${dur(f.duration - c.positionMin)}</span></div>
        <div class="dt-row">${listBtn(f)}<button class="pbtn" data-tap="playvod:${f.id}::start">↺ Recommencer</button></div>`
      : `<button class="pbtn primary" data-tap="playvod:${f.id}::start">▶ ${seen ? 'Revoir' : 'Regarder'}</button><div class="dt-row">${listBtn(f)}</div>`;
    const sim = D.films.filter((x) => x !== f && x.genres.some((g) => f.genres.includes(g))).slice(0, 12);
    return `<div class="dt-acts">${main}</div>
      <p class="dt-syn" data-tap="synmore">${esc(f.synopsis)}</p>
      <p class="dt-tracks"><span>Audio</span> ${f.audio.join(', ')}${f.subtitles.length ? ` · <span>Sous-titres</span> ${f.subtitles.join(', ')}` : ''}</p>
      ${sim.length ? M.cards.rail('Dans le même genre', sim.map((x) => M.cards.poCard(x)).join('')) : ''}`;
  }
  function seriesBody(s, page) {
    const c = cwSeries(s.id);
    const target = c ? c.episode : allEps(s).find((e) => !app.seen.has(e.id)) || allEps(s)[0];
    page.season = page.season || target.season;
    const se = s.seasons[page.season - 1];
    const avg = Math.round(allEps(s).reduce((t, e) => t + e.duration, 0) / allEps(s).length);
    const main = c ? `<button class="pbtn primary" data-tap="playvod:${s.id}:${target.id}:resume">▶ Reprendre S${target.season} E${target.number} à ${mmss(c.positionMin * 60)}</button>`
      : `<button class="pbtn primary" data-tap="playvod:${s.id}:${target.id}:start">▶ ${app.seen.has(allEps(s)[0].id) ? 'Continuer' : 'Regarder'} S${target.season} E${target.number}</button>`;
    return `<div class="dt-acts">${main}<div class="dt-row">${listBtn(s)}</div></div>
      <p class="dt-syn" data-tap="synmore">${esc(s.synopsis)}</p>
      ${s.seasons.length > 1 ? `<div class="rail-x chips-x" style="margin-top:6px">${s.seasons.map((x) => `<button class="chip-m${x.number === page.season ? ' on' : ''}" data-tap="season:${x.number}">Saison ${x.number}</button>`).join('')}</div>` : '<div class="rail-h" style="margin-top:8px"><h2>Épisodes</h2></div>'}
      <p class="ph-small" style="margin:0 var(--px) 6px">${se.episodes.length} épisodes · ~${avg} min par épisode</p>
      <div class="eps">${se.episodes.map((e) => epRow(s, e, target)).join('')}</div>`;
  }
  function epRow(s, e, target) {
    const c = cwOf(e.id); const seen = app.seen.has(e.id);
    return `<div class="ep-row tapc${e === target ? ' next' : ''}" data-tap="playvod:${s.id}:${e.id}:${c ? 'resume' : 'start'}" data-long="epmenu:${s.id}:${e.id}">
      <div class="th">${A.still(epArt(s, e))}<span class="pl">▶</span>${c ? `<span class="prog"><i style="width:${Math.round((c.positionMin / e.duration) * 100)}%"></i></span>` : ''}</div>
      <div class="grow"><b>${e.number}. ${esc(e.title)}</b><small>${seen ? '<span class="ok">✓ Vu</span> · ' : ''}${c ? `reste ${dur(e.duration - c.positionMin)}` : `${e.duration} min`}</small><p>${esc(e.synopsis)}</p></div>
      <button class="kebab" data-tap="epmenu:${s.id}:${e.id}" aria-label="Plus">⋮</button></div>`;
  }
  SCREENS.detail = {
    noTabs: false,
    render(id, page) { const i = byId[id]; return `<div class="m-scroll dt">${hero(i)}${i.kind === 'film' ? filmBody(i) : seriesBody(i, page)}</div>`; },
    after(el, id, page) {
      if (page.scrollNext) { const n = el.querySelector('.ep-row.next'); if (n) el.querySelector('.dt').scrollTop = n.offsetTop - 200; page.scrollNext = false; }
    },
  };
  NOTES.detail = (id) => {
    const i = byId[id];
    return i.kind === 'film' ? [
      'Une seule action principale : « Regarder », « Reprendre à … » (avec ce qu\'il reste) ou « Revoir ». « Recommencer » à côté quand c\'est commencé.',
      '« Ajouter à ma liste » / « ✓ Dans ma liste » ; ni distribution ni bande-annonce, par choix.',
      'Langues audio et sous-titres annoncées avant de lancer.',
      NEW('une rangée « Dans le même genre » en bas de fiche.'),
      '⋮ en haut : ma liste ; plus tard, marquer comme vu.',
    ] : [
      'Le bouton principal reprend l\'épisode commencé, ou lance le premier pas encore vu.',
      'Pastilles de saison, cachées s\'il n\'y en a qu\'une ; la saison de l\'épisode à reprendre est ouverte.',
      'Chaque épisode : image, titre, durée ou temps restant, ✓ s\'il est vu. Toucher le lance ; ⋮ ou appui long : lire, marquer vu ou non vu.',
      NEW('l\'épisode à reprendre est souligné dans la liste.'),
    ];
  };
  ACTS.open = (id) => { M.closeSheet(); const i = byId[id]; if (!i || i.kind === 'channel') return; M.push('detail', id); };
  ACTS.season = (n) => { M.top().season = +n; const y = document.querySelector('.dt').scrollTop; M.render(); document.querySelector('.dt').scrollTop = y; };
  ACTS.synmore = (a, el) => el.classList.toggle('open');
  ACTS.mylistd = (id) => { const y = document.querySelector('.dt').scrollTop; ACTS.mylist(id); document.querySelector('.dt').scrollTop = y; };
  ACTS.epmenu = (a) => {
    const [sid, eid] = a.split(':'); const { s, e } = epById[eid]; const seen = app.seen.has(eid);
    M.sheet(`<div class="sh-head"><div class="thumb">${A.still(epArt(s, e))}</div><div><p class="sh-title" style="margin:0">S${e.season} E${e.number} · ${esc(e.title)}</p><p class="sh-sub" style="margin:0">${esc(s.title)} · ${e.duration} min</p></div></div>
      <button class="sh-row" data-tap="playvod:${sid}:${eid}:start"><span class="i">▶</span><span class="grow">Lire</span></button>
      <button class="sh-row" data-tap="seen:${eid}"><span class="i">${seen ? '○' : '✓'}</span><span class="grow">${seen ? 'Marquer comme non vu' : 'Marquer comme vu'}</span></button>
      <button class="sh-row" data-tap="seenup:${sid}:${eid}"><span class="i">✓✓</span><span class="grow">Marquer vus jusqu'à celui-ci</span></button>`);
  };
  ACTS.seen = (eid) => {
    if (app.seen.has(eid)) app.seen.delete(eid); else { app.seen.add(eid); app.cw = app.cw.filter((c) => !(c.episode && c.episode.id === eid)); }
    M.closeSheet(); const y = document.querySelector('.dt').scrollTop; M.render(); document.querySelector('.dt').scrollTop = y;
    M.toast(app.seen.has(eid) ? 'Épisode marqué comme vu' : 'Épisode marqué comme non vu');
  };
  ACTS.seenup = (a) => {
    const [sid, eid] = a.split(':'); const s = byId[sid]; const l = allEps(s);
    l.slice(0, l.indexOf(epById[eid].e) + 1).forEach((e) => app.seen.add(e.id));
    app.cw = app.cw.filter((c) => !(c.item.id === sid && app.seen.has(c.episode.id)));
    M.closeSheet(); M.render(); M.toast(`${l.indexOf(epById[eid].e) + 1} épisodes marqués comme vus`);
  };

  // ---- Video player ---------------------------------------------------------------------------
  const vp = { item: null, ep: null, pos: 0, len: 0, playing: true, ui: true, uiT: null, timer: null, land: false, audio: null, subs: 'Désactivés', quality: 'Automatique', nextDismissed: false, seeking: false };
  function load(item, ep, mode) {
    vp.item = item; vp.ep = ep;
    vp.len = S.shortMedia ? 90 : (ep ? ep.duration : item.duration) * 60;
    const c = cwOf(ep ? ep.id : item.id);
    vp.pos = mode === 'resume' && c ? Math.min(vp.len - 5, c.positionMin * 60) : 0;
    if (S.shortMedia && mode === 'resume') vp.pos = 60;
    vp.playing = true; vp.ui = true; vp.nextDismissed = false;
    vp.audio = (item.audio || ['Français'])[0];
  }
  ACTS.playvod = (a) => {
    M.closeSheet();
    const [id, eid, mode] = a.split(':');
    const item = byId[id]; const ep = eid ? epById[eid].e : null;
    if (vp.pip) ACTS.vpipclose();
    load(item, ep, mode);
    if (M.top().id === 'vplayer') M.render(); else M.push('vplayer', id);
    start();
  };
  ACTS.resume = (i) => { const c = app.cw[+i]; M.closeSheet(); ACTS.playvod(`${c.item.id}:${c.episode ? c.episode.id : ''}:resume`); };
  function start() {
    clearInterval(vp.timer);
    vp.timer = setInterval(() => {
      if (M.top().id !== 'vplayer' && !vp.pip) { clearInterval(vp.timer); return; }
      if (!vp.playing || errorFor()) return;
      vp.pos = Math.min(vp.len, vp.pos + 0.25);
      paint();
      if (vp.pos >= vp.len) end();
    }, 250);
  }
  function save() {
    const id = vp.ep ? vp.ep.id : vp.item.id;
    app.cw = app.cw.filter((c) => (c.episode ? c.episode.id : c.item.id) !== id && !(vp.ep && c.item.id === vp.item.id));
    const ratio = vp.pos / vp.len;
    if (ratio > 0.95) { app.seen.add(id); return 'seen'; }
    if (vp.pos < 30) return 'none';
    const total = vp.ep ? vp.ep.duration : vp.item.duration;
    app.cw.unshift({ item: vp.item, episode: vp.ep || undefined, positionMin: ratio * total });
    return 'saved';
  }
  function end() {
    vp.playing = false;
    const n = vp.ep && nextEp(vp.item, vp.ep);
    save();
    if (n && !vp.nextDismissed && (!M.prefs || M.prefs.autoNext !== false)) { load(vp.item, n, 'start'); M.render(); start(); M.toast(`S${n.season} E${n.number} · ${n.title}`); return; }
    M.render();
  }
  function errorFor() {
    if (S.offline) return { t: 'Pas de connexion', d: 'La lecture reprendra dès que le téléphone sera de nouveau connecté. Votre position est gardée.' };
    if (S.wifiOnly) return { t: 'Wi-Fi requis', d: 'Vous avez choisi de ne lire qu\'en Wi-Fi. Connectez-vous à un réseau Wi-Fi, ou autorisez la lecture sur données mobiles.' };
    if (S.streamError) return { t: 'Ce titre ne se lance pas', d: 'Le serveur de votre source ne le renvoie pas pour l\'instant. Réessayez dans un moment.' };
    return null;
  }
  const pctPos = () => (vp.len ? (vp.pos / vp.len) * 100 : 0);
  function paint() {
    const el = document.querySelector('.m-screen');
    if (!el) return;
    const sc = el.querySelector('.scrub');
    if (sc && !vp.seeking) { sc.value = vp.pos; sc.style.setProperty('--p', `${pctPos()}%`); }
    const t = el.querySelector('.vt-pos'); if (t && !vp.seeking) t.textContent = mmss(vp.pos);
    const r = el.querySelector('.vt-left'); if (r) r.textContent = `-${mmss(vp.len - vp.pos)}`;
    // Next episode card: the last 10 s of an episode that has a next one.
    const n = vp.ep && nextEp(vp.item, vp.ep);
    const left = vp.len - vp.pos;
    let card = el.querySelector('.nx-card');
    if (n && left <= 10 && !vp.nextDismissed && !vp.seeking) {
      const auto = !M.prefs || M.prefs.autoNext !== false;
      if (!card) {
        el.querySelector('.pv-box, .pv.land').insertAdjacentHTML('beforeend', `<div class="nx-card"><small class="k"></small><b>S${n.season} E${n.number} · ${esc(n.title)}</b>
          <div class="row"><button class="pbtn primary sm" data-tap="vnext">▶ Lire</button><button class="pbtn sm" data-tap="vtoseries">Retour à la série</button></div></div>`);
        card = el.querySelector('.nx-card');
      }
      card.querySelector('.k').textContent = auto ? `À suivre dans ${Math.ceil(left)} s` : 'À suivre';
    } else if (card) card.remove();
    const pp = el.querySelector('.pp'); if (pp) pp.textContent = vp.playing ? '❚❚' : '▶';
  }
  function videoBox() {
    const err = errorFor();
    if (M.castName && M.castName()) return `<div class="pv-cast">${A.still(vp.ep ? epArt(vp.item, vp.ep) : vp.item)}<div class="cv"><b>Lecture sur ${esc(M.castName())}</b><small>Le téléphone sert de télécommande.</small></div></div>`;
    if (err) return `<div class="pv-err"><b>${err.t}</b><p>${err.d}</p><div class="row"><button class="pbtn" data-tap="pretry">Réessayer</button>${S.wifiOnly ? '<button class="pbtn ghost" data-tap="wifiset">Réglages de lecture</button>' : ''}</div></div>`;
    if (vp.pos >= vp.len && !vp.playing) return `<div class="pv-err"><b>${vp.ep ? 'Fin de la série' : 'Fin du film'}</b><p>${vp.ep ? 'C\'était le dernier épisode disponible.' : 'Marqué comme vu.'}</p><div class="row"><button class="pbtn" data-tap="vreplay">↺ Revoir</button><button class="pbtn ghost" data-tap="vclose">Fermer</button></div></div>`;
    return '<video class="pv-video" muted playsinline autoplay></video><div class="tapzone l" data-tap="dbl:-1"></div><div class="tapzone r" data-tap="dbl:1"></div><div class="seek-fb"></div>';
  }
  function controls() {
    const title = vp.ep ? `S${vp.ep.season} E${vp.ep.number} · ${esc(vp.ep.title)}` : esc(vp.item.title);
    return `<div class="pv-ui${vp.ui ? '' : ' off'}">
      <div class="pv-top"><button class="ph-icon" data-tap="vclose" aria-label="Fermer">${vp.land ? '‹' : '⌄'}</button>
        <div class="grow">${vp.land ? `<b>${vp.ep ? esc(vp.item.title) : title}</b>${vp.ep ? `<small>${title}</small>` : ''}` : ''}</div>
        <button class="ph-icon" data-tap="castsheet" aria-label="Diffuser">⧉</button><button class="ph-icon" data-tap="vpip" aria-label="Fenêtre flottante">▣</button><button class="ph-icon" data-tap="vtracks" aria-label="Audio, sous-titres et qualité">⚙</button></div>
      <div class="pv-mid vmid"><button class="ph-icon big" data-tap="vseek:-10" aria-label="Reculer de 10 s">↺<small>10</small></button><button class="ph-icon big pp" data-tap="vpp" aria-label="Pause ou lecture">${vp.playing ? '❚❚' : '▶'}</button><button class="ph-icon big" data-tap="vseek:10" aria-label="Avancer de 10 s">↻<small>10</small></button></div>
      <div class="pv-scrub"><span class="t vt-pos">${mmss(vp.pos)}</span><input class="scrub" type="range" min="0" max="${vp.len}" step="1" value="${vp.pos}" style="--p:${pctPos()}%" aria-label="Position"><span class="t vt-left">-${mmss(vp.len - vp.pos)}</span>
        <button class="ph-icon" data-tap="vrotate" aria-label="${vp.land ? 'Quitter le plein écran' : 'Plein écran'}">${vp.land ? '⤡' : '⤢'}</button></div>
      ${vp.subs !== 'Désactivés' ? `<div class="pv-subs">— Sous-titres simulés (${vp.subs}) —</div>` : ''}</div>`;
  }
  SCREENS.vplayer = {
    noTabs: true,
    render() {
      const i = vp.item; const e = vp.ep;
      if (vp.land) return `<div class="pv land" data-tap="vui">${videoBox()}${controls()}</div>`;
      const n = e && nextEp(i, e);
      return `<div class="pv port"><div class="pv-box" data-tap="vui">${videoBox()}${controls()}</div></div>
        <div class="m-scroll pv-info">
          <div class="vi-h"><b>${esc(i.title)}</b><small>${e ? `S${e.season} E${e.number} · ${esc(e.title)} · ${e.duration} min` : `${i.year} · ${dur(i.duration)} · ★ ${i.rating}`}</small></div>
          <p class="vi-syn">${esc(e ? e.synopsis : i.synopsis)}</p>
          ${e ? `<div class="rail-h" style="margin:18px var(--px) 6px"><h2>Saison ${e.season}</h2><button class="more" data-tap="vtoseries">Fiche de la série</button></div>
            <div class="eps compact">${i.seasons[e.season - 1].episodes.map((x) => `<div class="ep-row tapc${x === e ? ' on' : ''}" data-tap="playvod:${i.id}:${x.id}:start"><div class="th">${A.still(epArt(i, x))}</div><div class="grow"><b>${x.number}. ${esc(x.title)}</b><small>${app.seen.has(x.id) ? '✓ Vu · ' : ''}${x.duration} min</small></div>${x === e ? '<span class="eq">▮▮▮</span>' : ''}</div>`).join('')}</div>
            ${n && n.season !== e.season ? `<p class="ph-small" style="margin:10px var(--px)">Ensuite : saison ${n.season}</p>` : ''}`
            : `<div class="dt-row" style="margin:14px var(--px)">${listBtn(i)}<button class="pbtn" data-tap="vtoseries">ⓘ Fiche</button></div>`}
        </div>`;
    },
    after(el) {
      const v = el.querySelector('.pv-video');
      if (v) window.MEDIA.attach(v, { hue: vp.item.hue + (vp.ep ? vp.ep.number * 17 : 0), seed: vp.item.year, label: vp.item.title, sub: vp.ep ? `S${vp.ep.season} E${vp.ep.number}` : '', frozen: () => !vp.playing, clock: () => vp.pos });
      const sc = el.querySelector('.scrub');
      if (sc) {
        sc.addEventListener('input', () => { vp.seeking = true; sc.style.setProperty('--p', `${(sc.value / vp.len) * 100}%`); el.querySelector('.vt-pos').textContent = mmss(+sc.value); armHide(); });
        sc.addEventListener('change', () => { vp.pos = +sc.value; vp.seeking = false; vp.nextDismissed = false; paint(); });
        sc.addEventListener('click', (e) => e.stopPropagation());
      }
      const on = el.querySelector('.eps .ep-row.on'); if (on) on.scrollIntoView({ block: 'nearest' });
      paint(); armHide();
    },
  };
  NOTES.vplayer = () => [
    'Pause au centre, ±10 s de part et d\'autre, barre de lecture avec temps écoulé et restant. Les commandes se masquent après 4 s de lecture.',
    NEW('toucher deux fois à gauche ou à droite de l\'image recule ou avance de 10 s (geste absent aujourd\'hui).'),
    vp.land ? 'Paysage : plein écran, mêmes commandes.' : NEW('en portrait, sous la vidéo : le titre, le résumé, et pour une série les épisodes de la saison pour passer au suivant d\'un toucher.'),
    'Épisode : dans les 10 dernières secondes, une carte « À suivre dans 10 s » avec « Lire » et « Retour à la série ». Sans rien toucher, l\'épisode suivant démarre.',
    'Fermer garde la position : le titre apparaît dans Continuer, et la fiche propose « Reprendre à … ». Au-delà de 95 %, il est marqué vu.',
    'États simulés : titre court (90 s) pour voir la fin et l\'épisode suivant ; titre qui ne se lance pas ; hors ligne.',
  ];
  function armHide() {
    clearTimeout(vp.uiT);
    if (!vp.ui || !vp.playing) return;
    vp.uiT = setTimeout(() => { vp.ui = false; const u = document.querySelector('.pv-ui'); if (u) u.classList.add('off'); }, 4000);
  }
  ACTS.vui = () => { vp.ui = !vp.ui; const u = document.querySelector('.pv-ui'); if (u) u.classList.toggle('off', !vp.ui); armHide(); };
  ACTS.vpp = () => { vp.playing = !vp.playing; if (vp.playing && vp.pos >= vp.len) vp.pos = 0; paint(); armHide(); };
  ACTS.vseek = (d) => { vp.pos = Math.max(0, Math.min(vp.len - 1, vp.pos + +d)); vp.nextDismissed = false; paint(); armHide(); flash(+d); };
  let lastTap = { side: 0, t: 0 };
  ACTS.dbl = (d) => {
    const now = Date.now();
    if (lastTap.side === +d && now - lastTap.t < 350) { ACTS.vseek(+d * 10); lastTap = { side: 0, t: 0 }; return; }
    lastTap = { side: +d, t: now };
    setTimeout(() => { if (lastTap.t === now) ACTS.vui(); }, 360);
  };
  function flash(d) {
    const f = document.querySelector('.seek-fb'); if (!f) return;
    f.className = `seek-fb ${d < 0 ? 'l' : 'r'} on`; f.textContent = `${d < 0 ? '−' : '+'}${Math.abs(d)} s`;
    clearTimeout(flash.t); flash.t = setTimeout(() => { f.className = 'seek-fb'; }, 600);
  }
  ACTS.vnext = () => { const n = nextEp(vp.item, vp.ep); save(); load(vp.item, n, 'start'); M.render(); start(); };
  ACTS.vtoseries = () => {
    const id = vp.item.id; if (vp.land) vRotate(false);
    vp.nextDismissed = true;
    M.back();
    if (M.top().id !== 'detail' || M.top().arg !== id) M.push('detail', id); else { M.top().scrollNext = true; M.render(); }
  };
  ACTS.vclose = () => {
    if (vp.land) { vRotate(false); return; }
    vp.playing = false;
    M.back();
  };
  ACTS.vreplay = () => { vp.pos = 0; vp.playing = true; M.render(); start(); };
  ACTS.vrotate = () => vRotate(!vp.land);
  function vRotate(land) {
    vp.land = land; vp.ui = true;
    document.querySelector('.stage.phone').classList.toggle('land', land);
    PROTO.resize(land ? 844 : 390, land ? 390 : 844);
    M.render();
  }
  M.AFTER.push((t) => {
    if (t.id === 'vplayer') vp.open = true;
    else if (vp.open) { vp.open = false; if (!vp.pip) { const r = save(); clearInterval(vp.timer); if (r === 'saved' && !vp.quiet) M.toast(`Position gardée : ${mmss(vp.pos)}`); } vp.quiet = false; }
    if (t.id !== 'vplayer' && vp.land) { vp.land = false; document.querySelector('.stage.phone').classList.remove('land'); PROTO.resize(390, 844); }
  });
  ACTS.vtracks = () => {
    const i = vp.item;
    const opt = (k, v) => `<button class="sh-row" data-tap="vtrk:${k}:${v}"><span class="grow">${v}</span>${vp[k] === v ? '<span class="ok">✓</span>' : ''}</button>`;
    M.sheet(`<p class="sh-title">Audio, sous-titres et qualité</p><p class="sh-sub">Pour cette lecture ; les préférences sont dans Réglages › Lecture</p>
      ${(i.audio || ['Français']).length > 1 ? `<p class="ph-kicker" style="margin:10px 0 0">Audio</p>${i.audio.map((v) => opt('audio', v)).join('')}` : ''}
      ${(i.subtitles || []).length ? `<p class="ph-kicker" style="margin:10px 0 0">Sous-titres</p>${['Désactivés', ...i.subtitles].map((v) => opt('subs', v)).join('')}` : ''}
      <p class="ph-kicker" style="margin:10px 0 0">Qualité</p>${['Automatique', '1080p', '720p'].map((v) => opt('quality', v)).join('')}`);
  };
  ACTS.vtrk = (a) => { const [k, v] = a.split(':'); vp[k] = v; M.closeSheet(); M.render(); };
  // Floating window: playback goes on in a corner while the app is used.
  ACTS.vpip = () => {
    if (vp.land) vRotate(false);
    vp.pip = true;
    M.back();
    vp.pip = true;
    document.querySelectorAll('.pip').forEach((p) => p.remove());
    const stage = document.querySelector('.stage.phone');
    stage.insertAdjacentHTML('beforeend', `<div class="pip" data-tap="pipui"><video muted playsinline autoplay></video><div class="pip-bar"><i></i></div>
      <div class="pip-ui"><button class="ph-icon" data-tap="vpipopen" aria-label="Agrandir">⤢</button><button class="ph-icon" data-tap="vpipplay" aria-label="Pause ou lecture">${vp.playing ? '❚❚' : '▶'}</button><button class="ph-icon" data-tap="vpipclose" aria-label="Fermer">✕</button></div></div>`);
    window.MEDIA.attach(stage.querySelector('.pip video'), { hue: vp.item.hue + (vp.ep ? vp.ep.number * 17 : 0), seed: vp.item.year, label: vp.item.title, sub: '', frozen: () => !vp.playing, clock: () => vp.pos });
    const tick = setInterval(() => { const b = stage.querySelector('.pip-bar i'); if (!b || !vp.pip) { clearInterval(tick); return; } b.style.width = `${pctPos()}%`; }, 500);
  };
  function closeVpip() { vp.pip = false; document.querySelectorAll('.pip').forEach((p) => p.remove()); }
  ACTS.vpipopen = () => { closeVpip(); M.push('vplayer', vp.item.id); start(); };
  ACTS.vpipplay = (a, el) => { vp.playing = !vp.playing; el.textContent = vp.playing ? '❚❚' : '▶'; };
  ACTS.vpipclose = () => { const r = save(); closeVpip(); clearInterval(vp.timer); if (r === 'saved') M.toast(`Position gardée : ${mmss(vp.pos)}`); };

  // Keep the mylist sheet action usable from the player page too.
  const origMylist = ACTS.mylist;
  ACTS.mylist = (id) => { const sc = document.querySelector('.m-screen .m-scroll'); const y = sc ? sc.scrollTop : 0; origMylist(id); const sc2 = document.querySelector('.m-screen .m-scroll'); if (sc2) sc2.scrollTop = y; if (M.top().id === 'vplayer') start(); };

  window.M_EXTRA_STATES = (window.M_EXTRA_STATES || []).concat([
    { id: 'shortMedia', label: 'Titres de 90 s (voir la fin et l\'épisode suivant)', group: 'Films et séries' },
  ]);
})();
