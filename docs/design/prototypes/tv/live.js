/*
 * Lumo prototype — Android TV, step 2: Direct (channel list, programme guide),
 * programme sheet, channel schedule and the live player.
 */
(function () {
  'use strict';

  const D = window.LUMO;
  const A = window.ART;
  const T = window.TV;
  const { S, $, esc, hm, dur, count } = T;

  window.TV_EXTRA_STATES = [
    { id: 'noGuide', label: 'La source ne fournit pas de guide des programmes', group: 'Source' },
    { id: 'streamError', label: 'Le flux de la chaîne ne répond pas', group: 'Lecture' },
    { id: 'streamBlocked', label: 'Le fournisseur d\'accès remplace le flux par une page web', group: 'Lecture', help: 'Blocage DNS : le serveur IPTV répond par une redirection vers une page HTML (S16B-10)' },
  ];

  const MIN = 60000;
  const SPAN = 120; // minutes visible in the guide
  const GRID_W = 1240;
  const PPM = GRID_W / SPAN;
  const ROWS = 7;

  const live = {
    view: 'channels',
    cat: 'all',
    day: 0,
    win: 0,
    gRow: 0,
    tRef: 0,
    rowStart: 0,
    recent: D.recentChannels.map((c) => c.id),
  };

  T.liveState = live; // read by Ma bibliothèque (recent channels)

  // ---- Data helpers ------------------------------------------------------------------
  const chans = () => (T.app.sourceId === 'src1' ? D.channels : D.channels.slice(0, 42));
  const nowOn = (ch, t) => (S.noGuide ? null : D.nowOn(ch, t));
  const nextOn = (ch, t) => (S.noGuide ? null : D.nextOn(ch, t));
  const guide = (ch) => (S.noGuide ? [] : D.guideFor(ch));
  const floor30 = (t) => Math.floor(t / (30 * MIN)) * 30 * MIN;
  const dayStart = (offset) => {
    const d = new Date(); d.setHours(0, 0, 0, 0); d.setDate(d.getDate() + offset); return d.getTime();
  };
  const pct = (p, t) => Math.max(0, Math.min(100, Math.round((((t || Date.now()) - p.start) / (p.end - p.start)) * 100)));

  function categories() {
    const all = chans();
    const cats = [
      { id: 'fav', name: 'Favoris', list: [...T.app.favorites].map((id) => T.byId[id]).filter((c) => c && all.includes(c)) },
      { id: 'recent', name: 'Récentes', list: live.recent.map((id) => T.byId[id]).filter((c) => c && all.includes(c)) },
      { id: 'all', name: 'Toutes les chaînes', list: all },
    ];
    D.groups.forEach((g) => {
      const list = all.filter((c) => c.group === g.id);
      if (list.length) cats.push({ id: g.id, name: g.name, list });
    });
    return cats.filter((c) => c.list.length || c.id === 'fav');
  }
  const catList = () => (categories().find((c) => c.id === live.cat) || categories()[2]).list;

  // ---- Screen: tabs shared by both views ------------------------------------------
  function tabs() {
    return `<div class="live-tabs" data-zone="live-tabs" data-axis="x" data-entry=".is-sel">
      <div class="tab${live.view === 'channels' ? ' is-sel' : ''}" data-f data-kind="live-tab" data-act="liveview:channels" data-key="tab:channels">Chaînes</div>
      <div class="tab${live.view === 'guide' ? ' is-sel' : ''}" data-f data-kind="live-tab" data-act="liveview:guide" data-key="tab:guide">Guide des programmes</div>
    </div>`;
  }

  function render(screen) {
    screen.classList.add('live');
    if (!categories().some((c) => c.id === live.cat)) live.cat = 'all';
    if (live.cat === 'fav' && !catList().length) live.cat = 'all';
    if (live.view === 'channels') renderChannels(screen); else renderGuide(screen);
  }

  // ---- View 1: channels ------------------------------------------------------------
  function rowHtml(ch) {
    const p = nowOn(ch);
    return `<div class="ch-row${S.offline ? ' is-dim' : ''}" data-f data-kind="live-row" data-id="${ch.id}" data-key="row:${ch.id}" data-act="play:${ch.id}">
      <span class="num">${ch.number}</span>${A.logo(ch)}
      <span class="body"><span class="name">${esc(ch.name)}${T.app.favorites.has(ch.id) ? ' <i class="star">★</i>' : ''}</span>
        <span class="prog">${p ? esc(p.title) : '<em>Pas de programme annoncé</em>'}</span>
        ${p ? `<span class="bar"><i style="width:${pct(p)}%"></i></span>` : ''}</span></div>`;
  }
  function renderChannels(screen) {
    const cats = categories();
    const list = catList();
    screen.innerHTML = `${tabs()}
      <div class="live-cats" data-zone="cats" data-axis="y" data-entry=".is-sel">${cats.map((c) => `
        <div class="cat${c.id === live.cat ? ' is-sel' : ''}" data-f data-kind="live-cat" data-cat="${c.id}" data-key="cat:${c.id}">
          <span>${c.name}</span><span class="n">${c.list.length}</span></div>`).join('')}</div>
      <div class="ch-vp"><div class="ch-list" data-zone="chlist" data-axis="y" data-remember>${list.length
        ? list.map(rowHtml).join('')
        : '<div class="ch-empty">Aucune chaîne favorite. Sur une chaîne, la touche Menu propose « Ajouter aux favoris ».</div>'}</div></div>
      <aside class="ch-preview"><div class="pv-video"></div><div class="pv-info"></div></aside>`;
  }

  let catTimer = null;
  function selectCat(id) {
    if (id === live.cat) return;
    live.cat = id;
    $('.live-cats .is-sel') && $('.live-cats .is-sel').classList.remove('is-sel');
    const el = $(`.live-cats [data-cat="${id}"]`);
    if (el) el.classList.add('is-sel');
    const list = catList();
    const box = $('.ch-list');
    box.style.transform = '';
    box.innerHTML = list.length ? list.map(rowHtml).join('')
      : '<div class="ch-empty">Aucune chaîne favorite. Sur une chaîne, la touche Menu propose « Ajouter aux favoris ».</div>';
    FOCUS.forget(box);
    if (list[0]) showPreview(list[0], false);
  }

  function scrollList(el) {
    const box = el.closest('.ch-list');
    const rows = [...box.children];
    const i = rows.indexOf(el);
    const h = el.offsetHeight + 8;
    const max = Math.max(0, rows.length * h - (box.parentElement.clientHeight - 20));
    box.style.transform = `translateY(${-Math.min(max, Math.max(0, (i - 3) * h))}px)`;
  }

  // Preview: details at once, the video only once the focus has rested on the channel.
  let pvTimer = null;
  function showPreview(ch, withVideo) {
    const info = $('.pv-info');
    const box = $('.pv-video');
    if (!info) return;
    const p = nowOn(ch); const n = nextOn(ch);
    const later = n ? nextOn(ch, n.end + 1) : null;
    info.innerHTML = `
      <div class="detail sub">${ch.number} · ${esc(ch.name)} · ${ch.groupName}${ch.hd ? ' · HD' : ''}</div>
      <h2>${p ? esc(p.title) : esc(ch.name)}</h2>
      ${p ? `<div class="when"><span class="mono">${hm(p.start)} – ${hm(p.end)}</span><span class="bar"><i style="width:${pct(p)}%"></i></span><span>reste ${dur(Math.round((p.end - Date.now()) / MIN))}</span></div>
        <p class="desc">${esc(p.desc)}</p>
        <div class="next">${n ? `<div><span class="mono">${hm(n.start)}</span>${esc(n.title)}</div>` : ''}${later ? `<div><span class="mono">${hm(later.start)}</span>${esc(later.title)}</div>` : ''}</div>`
        : '<p class="desc">Cette chaîne n\'annonce pas ses programmes.</p>'}`;
    clearTimeout(pvTimer);
    box.innerHTML = `<div class="pv-poster">${A.logo(ch)}</div>`;
    if (!withVideo || (T.prefs && !T.prefs.preview)) return;
    if (S.offline) { box.innerHTML = '<div class="pv-msg">Hors ligne : pas d\'aperçu</div>'; return; }
    pvTimer = setTimeout(() => {
      if (S.streamError || S.streamBlocked) { box.innerHTML = '<div class="pv-msg">Aperçu indisponible</div>'; return; }
      box.innerHTML = '<video muted playsinline loop></video><span class="pv-tag detail">Aperçu</span>';
      const v = box.querySelector('video');
      loadVideo(v, ch, () => { box.innerHTML = `<div class="pv-sim" style="--h:${ch.hue}">${A.logo(ch)}<span>Image simulée</span></div>`; });
    }, 900);
  }

  // ---- View 2: programme guide ----------------------------------------------------
  function dayLabel(offset) {
    if (offset === -1) return 'Hier';
    if (offset === 0) return 'Aujourd\'hui';
    if (offset === 1) return 'Demain';
    const d = new Date(dayStart(offset));
    return d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric' }).replace(/^./, (c) => c.toUpperCase());
  }
  function resetWindow() {
    if (live.day === 0) { live.win = floor30(Date.now()) - 30 * MIN; live.tRef = Date.now(); } else {
      live.win = dayStart(live.day) + 20 * 60 * MIN; live.tRef = live.win;
    }
  }
  function cellsFor(ch) {
    const end = live.win + SPAN * MIN;
    const list = guide(ch).filter((p) => p.end > live.win && p.start < end);
    if (!list.length) return [{ none: true, start: live.win, end, title: 'Pas de programme annoncé' }];
    return list;
  }
  function cellAt(ch, t) {
    const cells = cellsFor(ch);
    return cells.find((p) => p.start <= t && p.end > t) || cells[0];
  }
  function progState(p) {
    const now = Date.now();
    if (p.none) return 'none';
    if (p.start <= now && p.end > now) return 'now';
    return p.end <= now ? 'past' : 'future';
  }

  function renderGuide(screen) {
    if (!live.win) resetWindow();
    const list = catList();
    if (live.gRow >= list.length) live.gRow = Math.max(0, list.length - 1);
    if (live.gRow < live.rowStart) live.rowStart = live.gRow;
    if (live.gRow >= live.rowStart + ROWS) live.rowStart = live.gRow - ROWS + 1;
    live.rowStart = Math.max(0, Math.min(live.rowStart, Math.max(0, list.length - ROWS)));
    const rows = list.slice(live.rowStart, live.rowStart + ROWS);
    const cat = categories().find((c) => c.id === live.cat);
    const days = [-1, 0, 1, 2, 3, 4, 5];
    const ticks = [];
    for (let t = live.win; t < live.win + SPAN * MIN; t += 30 * MIN) ticks.push(t);
    const now = Date.now();
    const nowX = (now - live.win) / MIN * PPM;
    const showNow = nowX >= 0 && nowX <= GRID_W;
    const noGuide = S.noGuide;
    screen.innerHTML = `${tabs()}
      <div class="g-bar">
        <div class="g-days" data-zone="days" data-axis="x" data-entry=".is-sel">${days.map((d) => `
          <div class="pill${d === live.day ? ' is-sel' : ''}" data-f data-kind="g-day" data-act="gday:${d}" data-key="day:${d}">${dayLabel(d)}</div>`).join('')}
          <div class="pill now" data-f data-kind="g-now" data-act="gnow" data-key="day:now">Maintenant</div></div>
        <div class="pill cat" data-f data-kind="g-cat" data-act="gcat" data-key="g:cat">${cat ? cat.name : 'Toutes'} <span>▾</span></div>
      </div>
      <div class="g-info"></div>
      ${noGuide ? `<div class="g-none"><b>Votre source ne fournit pas de guide des programmes.</b><br>Les chaînes restent disponibles dans l'onglet Chaînes. Si votre fournisseur publie un guide (XMLTV), son adresse s'ajoute dans Réglages → Sources.</div>` : ''}
      <div class="g-grid${noGuide ? ' is-hidden' : ''}">
        <div class="g-head">${ticks.map((t) => `<span style="left:${(t - live.win) / MIN * PPM}px">${hm(t)}</span>`).join('')}</div>
        ${showNow ? `<div class="g-now" style="left:${nowX}px"><i></i></div>` : ''}
        <div class="g-rows">${rows.map((ch, i) => {
          const r = live.rowStart + i;
          return `<div class="g-row${r === live.gRow ? ' is-cur' : ''}">
            <div class="g-ch">${A.logo(ch)}<span class="num">${ch.number}</span><span class="name">${esc(ch.name)}</span></div>
            <div class="g-cells" data-zone="grow:${r}">${cellsFor(ch).map((p) => {
              const x = (Math.max(p.start, live.win) - live.win) / MIN * PPM;
              const w = (Math.min(p.end, live.win + SPAN * MIN) - Math.max(p.start, live.win)) / MIN * PPM;
              const st = progState(p);
              const cut = p.start < live.win ? ' cut-l' : '';
              return `<div class="cell ${st}${cut}" style="left:${x}px;width:${Math.max(w - 6, 8)}px" data-f data-kind="prog" data-row="${r}" data-ch="${ch.id}" data-start="${p.start}" data-key="prog:${ch.id}:${p.start}">
                <span class="t">${esc(p.title)}</span>${w > 150 && !p.none ? `<span class="h mono">${hm(p.start)}</span>` : ''}
                ${st === 'now' ? `<span class="pb" style="width:${pct(p)}%"></span>` : ''}</div>`;
            }).join('')}</div></div>`;
        }).join('')}</div>
        ${list.length > ROWS ? `<div class="g-scroll"><i style="top:${(live.rowStart / list.length) * 100}%;height:${(ROWS / list.length) * 100}%"></i></div>` : ''}
      </div>`;
  }

  function guideFocus() {
    const list = catList();
    const ch = list[live.gRow];
    if (!ch) return false;
    const p = cellAt(ch, Math.max(live.tRef, live.win));
    return FOCUS.to(`[data-key="prog:${ch.id}:${p.start}"]`);
  }

  function rerenderGuide() {
    const sc = $('.screen');
    renderGuide(sc);
    guideFocus();
  }

  // Arrow keys inside the grid: by time along a row, by channel across rows.
  function guideMove(el, dir) {
    const list = catList();
    const r = +el.dataset.row;
    const ch = T.byId[el.dataset.ch];
    const start = +el.dataset.start;
    const cells = cellsFor(ch);
    const cur = cells.find((p) => p.start === start) || cells[0];
    const all = cur.none ? [] : guide(ch);
    const dayBegin = dayStart(live.day);
    const dayEnd = dayBegin + 24 * 60 * MIN + 6 * 60 * MIN;
    if (dir === 'up' || dir === 'down') {
      const nr = r + (dir === 'up' ? -1 : 1);
      if (nr < 0) return false;
      if (nr >= list.length) return 'edge';
      live.gRow = nr;
      live.tRef = Math.max(cur.start, live.win);
      rerenderGuide();
      return true;
    }
    if (dir === 'right') {
      const next = cur.none ? null : all.find((p) => p.start >= cur.end);
      if (cur.none || !next || next.start >= dayEnd) {
        if (live.win + SPAN * MIN >= dayEnd) return 'edge';
        live.win += 30 * MIN; live.tRef = live.win + SPAN * MIN - 30 * MIN; rerenderGuide(); return true;
      }
      while (next.start >= live.win + (SPAN - 20) * MIN) live.win += 30 * MIN;
      live.tRef = next.start;
      rerenderGuide();
      return true;
    }
    // left
    const prev = cur.none ? null : [...all].reverse().find((p) => p.end <= cur.start);
    if (cur.none || !prev) {
      if (live.win <= dayBegin) return false;
      live.win -= 30 * MIN; live.tRef = live.win; rerenderGuide(); return true;
    }
    if (prev.end <= dayBegin) return false; // the day starts here: LEFT goes to the menu
    while (prev.start < live.win && live.win > dayBegin) live.win -= 30 * MIN;
    live.tRef = Math.max(prev.start, live.win);
    rerenderGuide();
    return true;
  }

  function guideInfo(el) {
    const info = $('.g-info');
    if (!info) return;
    if (el.dataset.kind !== 'prog') return;
    const ch = T.byId[el.dataset.ch];
    const start = +el.dataset.start;
    const p = cellsFor(ch).find((x) => x.start === start);
    const st = progState(p);
    const when = st === 'now' ? `En cours · reste ${dur(Math.round((p.end - Date.now()) / MIN))}`
      : st === 'future' ? `Dans ${dur(Math.round((p.start - Date.now()) / MIN))}` : st === 'past' ? 'Déjà diffusé' : '';
    info.innerHTML = p.none ? `<div class="detail sub">${ch.number} · ${esc(ch.name)}</div><h2>${esc(ch.name)}</h2><p class="desc">Cette chaîne n'annonce pas ses programmes. OK pour la regarder.</p>`
      : `<div class="detail sub">${ch.number} · ${esc(ch.name)} · ${new Date(p.start).toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' })}</div>
      <h2>${esc(p.title)}</h2>
      <div class="when"><span class="mono">${hm(p.start)} – ${hm(p.end)}</span><span>${dur(Math.round((p.end - p.start) / MIN))}</span><span class="st ${st}">${when}</span></div>
      <p class="desc">${esc(p.desc)}</p>`;
  }

  // ---- Programme sheet and channel schedule ---------------------------------------
  function programmeSheet(ch, p) {
    const st = progState(p);
    const actions = st === 'now'
      ? `<div class="btn primary" data-f data-kind="dialog" data-act="play:${ch.id}">▶ Regarder</div>`
      : `<div class="btn primary" data-f data-kind="dialog" data-act="play:${ch.id}">▶ Regarder ${esc(ch.name)} maintenant</div>`;
    const note = st === 'future' ? `Commence dans ${dur(Math.round((p.start - Date.now()) / MIN))}. Lumo ne propose ni rappel ni enregistrement.`
      : st === 'past' ? 'Déjà diffusé. Lumo ne propose pas de rattrapage (replay) : il dépend de chaque fournisseur et n\'est pas pris en charge.' : '';
    T.openLayer(`<div class="dialog sheet"><div class="detail sub">${ch.number} · ${esc(ch.name)}</div>
      <h3>${esc(p.title)}</h3>
      <div class="when"><span class="mono">${new Date(p.start).toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric' })} · ${hm(p.start)} – ${hm(p.end)}</span></div>
      <p>${esc(p.desc)}</p>${note ? `<p class="note">${note}</p>` : ''}
      <div class="actions" data-zone="sheet" data-axis="x">${actions}<div class="btn" data-f data-kind="dialog" data-act="close">Fermer</div></div></div>`,
    { spec: () => ({ title: 'Fiche programme', notes: ['S\'ouvre par OK sur un programme qui n\'est pas en cours ; un programme en cours se lance directement.', 'Ce qu\'on ne peut pas faire est dit (pas de rappel, pas de replay) plutôt que caché.'] }) });
  }

  function channelSchedule(id) {
    const ch = T.byId[id];
    const now = Date.now();
    const list = guide(ch).filter((p) => p.end > now - 60 * MIN && p.start < now + 12 * 60 * MIN);
    T.openLayer(`<div class="panel wide"><div class="detail kicker">${ch.number} · ${esc(ch.name)}</div><h3>Programme de la chaîne</h3>
      <div class="sched-vp"><div class="list sched" data-zone="sched" data-axis="y">${list.length ? list.map((p) => {
        const st = progState(p);
        return `<div class="item sched-item ${st}" data-f data-kind="sched" data-act="${st === 'now' ? `play:${ch.id}` : `sheet:${ch.id}:${p.start}`}" data-key="sched:${p.start}">
          <span class="mono tm">${hm(p.start)}</span><span class="tt">${esc(p.title)}</span>${st === 'now' ? '<span class="sub">En cours</span>' : ''}</div>`;
      }).join('') : '<div class="ch-empty">Cette chaîne n\'annonce pas ses programmes.</div>'}</div></div></div>`,
    { focus: '.sched-item.now', spec: () => ({ title: 'Programme de la chaîne', notes: ['Ouvert depuis Menu → « Programme de la chaîne » : le focus arrive sur le programme en cours.'] }) });
  }

  // ---- The live player ------------------------------------------------------------
  const pl = { open: false, list: [], i: 0, el: null, banner: null, bannerTimer: null, zapTimer: null, digits: '', digitTimer: null, audio: 'Français', subs: 'Désactivés', ratio: 'Automatique' };

  // The picture of a channel is drawn locally (shared/media.js): no network, no real content.
  function loadVideo(v, ch, onFail) {
    try {
      const p = nowOn(ch);
      window.MEDIA.attach(v, { hue: ch.hue, seed: ch.number, label: ch.name, sub: p ? p.title : '' });
    } catch (e) { if (onFail) onFail(); }
  }

  function playerHtml() {
    return `<div class="player">
      <video class="pl-video" playsinline></video>
      <div class="pl-sim" hidden></div>
      <div class="pl-surface" data-f data-kind="player" data-key="player"></div>
      <div class="pl-loading" hidden><i></i></div>
      <div class="pl-digits" hidden></div>
      <div class="pl-error" hidden></div>
      <div class="pl-banner"></div>
    </div>`;
  }

  const cur = () => pl.list[pl.i];

  function bannerHtml(ch) {
    const p = nowOn(ch); const n = nextOn(ch);
    return `<div class="pl-b-main">
      <div class="pl-b-logo">${A.logo(ch)}</div>
      <div class="pl-b-body">
        <div class="pl-b-ch"><span class="num mono">${ch.number}</span>${esc(ch.name)}${T.app.favorites.has(ch.id) ? ' <i class="star">★</i>' : ''}<span class="live-tag">Direct</span></div>
        <div class="pl-b-title">${p ? esc(p.title) : 'Pas de programme annoncé'}</div>
        ${p ? `<div class="pl-b-time"><span class="mono">${hm(p.start)}</span><span class="bar"><i style="width:${pct(p)}%"></i></span><span class="mono">${hm(p.end)}</span></div>` : ''}
        ${n ? `<div class="pl-b-next">Ensuite <b>${hm(n.start)} · ${esc(n.title)}</b></div>` : ''}
      </div>
      <div class="pl-b-side">
        ${ch.hd ? '<span class="tag">HD</span>' : ''}<span class="tag">Audio : ${pl.audio}</span><span class="tag">Sous-titres : ${pl.subs}</span>
      </div></div>
      <div class="pl-b-keys"><span><b>▲ ▼</b> Chaîne précédente / suivante</span><span><b>◀</b> Liste des chaînes</span><span><b>0-9</b> Numéro</span><span><b>Menu</b> Audio, sous-titres</span><span><b>Retour</b> Quitter le lecteur</span></div>`;
  }

  function showBanner(ms) {
    const b = pl.el.querySelector('.pl-banner');
    b.innerHTML = bannerHtml(cur());
    b.classList.add('is-in');
    clearTimeout(pl.bannerTimer);
    if (ms !== 0) pl.bannerTimer = setTimeout(() => b.classList.remove('is-in'), ms || 5000);
  }

  function setError(kind) {
    const box = pl.el.querySelector('.pl-error');
    if (!kind) { box.hidden = true; box.innerHTML = ''; return; }
    const ch = cur();
    const msgs = {
      offline: { t: 'Connexion perdue', p: 'Le téléviseur n\'est plus connecté à internet. La lecture reprendra toute seule dès que la connexion revient.', wait: true },
      error: { t: `${esc(ch.name)} ne répond pas`, p: 'Votre source n\'envoie pas d\'image pour cette chaîne. Cela arrive quand la chaîne est coupée chez le fournisseur ; les autres chaînes peuvent fonctionner.', retry: true },
      blocked: { t: 'Ce flux est bloqué par votre réseau', p: 'Votre fournisseur d\'accès à internet a remplacé ce flux par une page web. Lumo ne peut pas lire une page web : le blocage vient de votre réseau, pas de l\'application ni de votre source.' },
    };
    const m = msgs[kind];
    box.innerHTML = `<div class="pl-err-box">${m.wait ? '<div class="spin"></div>' : '<div class="pl-err-ico">!</div>'}
      <h3>${m.t}</h3><p>${m.p}</p>
      ${m.wait ? '' : `<div class="actions" data-zone="pl-err" data-axis="x">
        ${m.retry ? '<div class="btn primary" data-f data-kind="pl-btn" data-act="plretry">Réessayer</div>' : ''}
        <div class="btn${m.retry ? '' : ' primary'}" data-f data-kind="pl-btn" data-act="plnext">Chaîne suivante</div>
        <div class="btn" data-f data-kind="pl-btn" data-act="plquit">Quitter le lecteur</div></div>`}</div>`;
    box.hidden = false;
    if (!m.wait) setTimeout(() => FOCUS.first(box), 0);
  }

  function tune(immediate) {
    const ch = cur();
    const v = pl.el.querySelector('.pl-video');
    const sim = pl.el.querySelector('.pl-sim');
    const loading = pl.el.querySelector('.pl-loading');
    setError(null);
    clearTimeout(pl.zapTimer);
    v.pause();
    window.MEDIA.detach(v);
    sim.hidden = true;
    loading.hidden = false;
    if (!live.recent.includes(ch.id)) live.recent.unshift(ch.id); else { live.recent = [ch.id, ...live.recent.filter((x) => x !== ch.id)]; }
    live.recent = live.recent.slice(0, 12);
    pl.zapTimer = setTimeout(() => {
      if (!pl.open) return;
      if (S.offline) { loading.hidden = true; setError('offline'); return; }
      if (S.streamError || S.streamBlocked) {
        setTimeout(() => { if (!pl.open) return; loading.hidden = true; setError(S.streamBlocked ? 'blocked' : 'error'); FOCUS.first(pl.el.querySelector('.pl-error')); }, 1200);
        return;
      }
      v.addEventListener('playing', () => { loading.hidden = true; }, { once: true });
      loadVideo(v, ch, () => {
        loading.hidden = true;
        sim.hidden = false;
        sim.innerHTML = `<div class="pv-sim" style="--h:${ch.hue}">${A.logo(ch)}<span>Image simulée — vidéo de test indisponible</span></div>`;
      });
    }, immediate ? 0 : 650);
  }

  function zap(step) {
    pl.i = (pl.i + step + pl.list.length) % pl.list.length;
    showBanner(4000);
    tune(false);
    FOCUS.set(pl.el.querySelector('.pl-surface'));
  }

  function jumpTo(ch) {
    let i = pl.list.indexOf(ch);
    if (i < 0) { pl.list = chans(); i = pl.list.indexOf(ch); }
    pl.i = i;
    showBanner(4000);
    tune(true);
    FOCUS.set(pl.el.querySelector('.pl-surface'));
  }

  function digit(d) {
    pl.digits = (pl.digits + d).slice(0, 3);
    const box = pl.el.querySelector('.pl-digits');
    box.hidden = false;
    box.textContent = pl.digits.padEnd(3, '_');
    clearTimeout(pl.digitTimer);
    const go = () => {
      const n = +pl.digits;
      pl.digits = '';
      const ch = chans().find((c) => c.number === n);
      if (ch) { box.hidden = true; jumpTo(ch); } else { box.textContent = `Aucune chaîne ${n}`; setTimeout(() => { box.hidden = true; }, 1500); }
    };
    if (pl.digits.length === 3) go(); else pl.digitTimer = setTimeout(go, 1500);
  }

  function openPlayer(id, ctx) {
    const ch = T.byId[id];
    const fromRow = ctx && ctx.origin && ctx.origin.dataset.kind === 'live-row';
    const opener = FOCUS.current;
    pl.list = (fromRow || (opener && opener.dataset.kind === 'live-row')) ? catList() : chans();
    if (!pl.list.includes(ch)) pl.list = chans();
    pl.i = pl.list.indexOf(ch);
    pl.open = true;
    const wrap = T.openLayer(playerHtml(), {
      className: 'is-player',
      focus: '.pl-surface',
      onClose: () => {
        pl.open = false;
        const v = wrap.querySelector('.pl-video');
        v.pause(); window.MEDIA.detach(v);
        clearTimeout(pl.bannerTimer); clearTimeout(pl.zapTimer);
        // Back in the channel list, the focus lands on the channel being watched.
        const row = $(`.ch-list [data-key="row:${cur().id}"]`);
        if (row) setTimeout(() => FOCUS.set(row), 0);
      },
      spec: () => ({ title: 'Lecteur direct', notes: [
        'L\'image prend tout l\'écran ; le bandeau d\'infos apparaît 5 s à l\'ouverture, à chaque changement de chaîne et sur OK.',
        'Changer de chaîne affiche tout de suite le bandeau de la nouvelle chaîne ; le flux ne se charge qu\'une fois le zapping arrêté (0,65 s) : on traverse dix chaînes sans en charger dix.',
        'Une erreur est toujours nommée : connexion perdue, chaîne qui ne répond pas, flux remplacé par une page web. Jamais d\'écran noir silencieux.',
      ] }),
    });
    pl.el = wrap.querySelector('.player');
    showBanner(5000);
    tune(true);
  }

  function channelListOverlay() {
    const list = pl.list;
    T.openLayer(`<div class="pl-list">
      <div class="detail kicker">${esc((categories().find((c) => c.list === list) || { name: 'Chaînes' }).name)}</div>
      <div class="pl-list-vp"><div class="list" data-zone="pl-list" data-axis="y">${list.map((ch) => {
        const p = nowOn(ch);
        return `<div class="item pl-li${ch === cur() ? ' is-cur' : ''}" data-f data-kind="pl-li" data-act="pltune:${ch.id}" data-key="pli:${ch.id}" data-right="none">
          <span class="mono num">${ch.number}</span>${A.logo(ch)}<span class="tt"><b>${esc(ch.name)}</b><small>${p ? esc(p.title) : 'Pas de programme annoncé'}</small></span></div>`;
      }).join('')}</div></div></div>`,
    { className: 'is-pl-list', focus: `[data-key="pli:${cur().id}"]`,
      spec: () => ({ title: 'Liste des chaînes sur le lecteur', notes: ['◀ depuis l\'image l\'ouvre sur la chaîne en cours ; la vidéo continue derrière.', 'OK change de chaîne et ferme ; ▶ ou Retour ferment sans rien changer.'] }) });
  }

  function playerOptions() {
    const ch = cur();
    const fav = T.app.favorites.has(ch.id);
    T.openLayer(`<div class="panel"><div class="detail kicker">${ch.number} · ${esc(ch.name)}</div><h3>Options de lecture</h3>
      <div class="list" data-zone="plopts" data-axis="y">
        <div class="item" data-f data-kind="option" data-act="plpick:audio"><span class="ic">♪</span>Audio<span class="sub">${pl.audio}</span></div>
        <div class="item" data-f data-kind="option" data-act="plpick:subs"><span class="ic">▭</span>Sous-titres<span class="sub">${pl.subs}</span></div>
        ${S.proposals ? `<div class="item" data-f data-kind="option" data-act="plpick:ratio"><span class="ic">⤢</span>Format de l'image ${T.NB}<span class="sub">${pl.ratio}</span></div>
        <div class="item" data-f data-kind="option" data-act="plfav"><span class="ic">${fav ? '−' : '★'}</span>${fav ? 'Retirer des favoris' : 'Ajouter aux favoris'} ${T.NB}</div>` : ''}
        <div class="item" data-f data-kind="option" data-act="plsched"><span class="ic">≡</span>Programme de la chaîne</div>
      </div></div>`);
  }
  const CHOICES = {
    audio: { title: 'Audio', key: 'audio', list: ['Français', 'Anglais'] },
    subs: { title: 'Sous-titres', key: 'subs', list: ['Désactivés', 'Français', 'Anglais'] },
    ratio: { title: 'Format de l\'image', key: 'ratio', list: ['Automatique', 'Remplir l\'écran', '16:9', '4:3'] },
  };
  function pickList(which) {
    const c = CHOICES[which];
    T.closeLayer(false);
    T.openLayer(`<div class="panel"><div class="detail kicker">Options de lecture</div><h3>${c.title}</h3>
      <div class="list" data-zone="plpick" data-axis="y">${c.list.map((v) => `
        <div class="item" data-f data-kind="option" data-act="plset:${which}:${v}" data-key="pick:${v}"><span class="ic">${pl[c.key] === v ? '✓' : ''}</span>${v}</div>`).join('')}</div>
      ${which === 'subs' ? '<p class="panel-note">Seules les pistes que le flux annonce sont proposées.</p>' : ''}</div>`,
    { focus: `[data-key="pick:${pl[c.key]}"]` });
  }

  // ---- Wiring into the application ------------------------------------------------
  T.SCREENS.live = {
    render,
    focus() {
      if (live.view === 'channels') {
        const r = $(`.ch-list [data-key="row:${(catList()[0] || {}).id}"]`);
        if (r) { FOCUS.set(r); return; }
        FOCUS.first($('.screen'));
      } else if (!guideFocus()) FOCUS.first($('.screen'));
    },
    onFocus(el) {
      const k = el.dataset.kind;
      if (k === 'live-cat') { clearTimeout(catTimer); catTimer = setTimeout(() => selectCat(el.dataset.cat), 220); }
      if (k === 'live-row') { scrollList(el); showPreview(T.byId[el.dataset.id], true); }
      if (k === 'prog') guideInfo(el);
    },
    spec() {
      return live.view === 'channels'
        ? { title: 'Direct — Chaînes', notes: ['Trois colonnes : catégories, chaînes, aperçu. On sait ce qui passe avant de lancer.', 'Les catégories filtrent dès qu\'elles ont le focus : c\'est un filtre, pas une destination, donc rien de lourd à ouvrir (exception assumée à « focus ≠ sélection »).', 'L\'aperçu vidéo démarre quand le focus reste 0,9 s sur une chaîne, son coupé.'] }
        : { title: 'Direct — Guide des programmes', notes: ['◀ ▶ avancent de programme en programme et font défiler le temps par demi-heure ; ▲ ▼ changent de chaîne en gardant l\'heure visée.', 'La ligne cyan marque l\'heure actuelle ; le programme en cours porte sa progression.', 'Au début de la journée, ◀ ouvre le menu latéral ; ▲ depuis la première chaîne mène aux jours.', 'OK : un programme en cours se lance ; un autre ouvre sa fiche.'] };
    },
  };

  const A_ = T.ACTS;
  A_.openguide = () => { live.view = 'guide'; resetWindow(); T.nav('live'); };
  A_.liveview = (v) => { if (live.view === v) return; live.view = v; if (v === 'guide') resetWindow(); T.render(`tab:${v}`); };
  A_.play = (id, el, ctx) => {
    if (pl.open) { jumpTo(T.byId[id]); while (T.layers.length && !T.layers[T.layers.length - 1].el.classList.contains('is-player')) T.closeLayer(false); FOCUS.set(pl.el.querySelector('.pl-surface')); return; }
    while (T.layers.length) T.closeLayer(false);
    if (ctx && ctx.origin) FOCUS.set(ctx.origin);
    openPlayer(id, ctx);
  };
  A_.guide = (id, el, ctx) => { if (ctx && ctx.origin) FOCUS.set(ctx.origin); channelSchedule(id); };
  A_.sheet = (arg) => {
    const [id, start] = arg.split(':');
    const ch = T.byId[id];
    const p = guide(ch).find((x) => x.start === +start);
    programmeSheet(ch, p);
  };
  A_.gday = (d) => { live.day = +d; resetWindow(); renderGuide($('.screen')); FOCUS.to(`[data-key="day:${d}"]`); };
  A_.gnow = () => { live.day = 0; resetWindow(); rerenderGuide(); };
  A_.gcat = () => {
    T.openLayer(`<div class="dialog"><h3>Catégorie</h3><div class="list" data-zone="gcats" data-axis="y">${categories().map((c) => `
      <div class="item" data-f data-kind="source" data-act="gsetcat:${c.id}" data-key="gc:${c.id}"><span class="ic">${c.id === live.cat ? '✓' : ''}</span>${c.name}<span class="sub">${c.list.length}</span></div>`).join('')}</div></div>`,
    { focus: `[data-key="gc:${live.cat}"]` });
  };
  A_.gsetcat = (id) => { live.cat = id; live.gRow = 0; live.rowStart = 0; T.closeLayer(false); rerenderGuide(); };
  A_.pltune = (id) => { T.closeLayer(false); jumpTo(T.byId[id]); };
  A_.plretry = () => { FOCUS.set(pl.el.querySelector('.pl-surface')); tune(true); };
  A_.plnext = () => zap(1);
  A_.plquit = () => T.closeLayer();
  A_.plpick = (w) => pickList(w);
  A_.plset = (arg) => {
    const [w, v] = arg.split(/:(.*)/s);
    pl[CHOICES[w].key] = v;
    T.closeLayer(false);
    FOCUS.set(pl.el.querySelector('.pl-surface'));
    showBanner(3000);
    T.toast(`${CHOICES[w].title} : ${v}`);
  };
  A_.plfav = () => {
    const ch = cur();
    const added = !T.app.favorites.has(ch.id);
    if (added) T.app.favorites.add(ch.id); else T.app.favorites.delete(ch.id);
    T.closeLayer(false);
    FOCUS.set(pl.el.querySelector('.pl-surface'));
    T.toast(added ? `${ch.name} ajoutée aux favoris` : `${ch.name} retirée des favoris`);
  };
  A_.plsched = () => { T.closeLayer(false); channelSchedule(cur().id); };

  // Player and guide keys.
  document.addEventListener('f:move', (e) => {
    const el = e.target;
    const k = el.dataset.kind;
    // The day bar and the grid are linked explicitly: DOWN enters the grid at the
    // current channel and time, UP from the first channel goes back to the days.
    if ((k === 'g-day' || k === 'g-now' || k === 'g-cat') && e.detail === 'down' && !S.noGuide) {
      e.preventDefault(); guideFocus(); return;
    }
    if (k === 'prog' && e.detail === 'up' && +el.dataset.row === 0) {
      e.preventDefault(); FOCUS.to('.g-days .is-sel'); return;
    }
    if (el.dataset.kind === 'prog') {
      const r = guideMove(el, e.detail);
      if (r === true || r === 'edge') e.preventDefault();
      if (r === 'edge') { el.classList.remove('bump'); void el.offsetWidth; el.classList.add('bump'); }
      return;
    }
    if (el.dataset.kind === 'player') {
      e.preventDefault();
      if (e.detail === 'up') zap(-1);
      else if (e.detail === 'down') zap(1);
      else if (e.detail === 'left') channelListOverlay();
      else showBanner(5000);
      return;
    }
    if (el.dataset.kind === 'pl-btn' && (e.detail === 'up' || e.detail === 'down')) { e.preventDefault(); zap(e.detail === 'up' ? -1 : 1); return; }
    if (el.dataset.kind === 'pl-li' && e.detail === 'right') { e.preventDefault(); T.closeLayer(); }
  }, true);
  document.addEventListener('f:ok', (e) => {
    const el = e.target;
    if (el.dataset && el.dataset.kind === 'player') { const b = pl.el.querySelector('.pl-banner'); if (b.classList.contains('is-in')) b.classList.remove('is-in'); else showBanner(6000); }
    if (el.dataset && el.dataset.kind === 'prog') {
      const ch = T.byId[el.dataset.ch];
      const p = cellsFor(ch).find((x) => x.start === +el.dataset.start);
      const st = progState(p);
      if (st === 'now' || st === 'none') { if (S.offline) T.toast('Le direct demande une connexion.'); else openPlayer(ch.id, { origin: el }); } else programmeSheet(ch, p);
    }
  });
  document.addEventListener('f:menu', (e) => {
    const el = e.target;
    if (el.dataset && (el.dataset.kind === 'player' || el.dataset.kind === 'pl-btn')) { e.preventDefault(); playerOptions(); }
  });
  document.addEventListener('f:digit', (e) => {
    if (pl.open) { digit(e.detail); return; }
    if (T.app.dest === 'live' && live.view === 'channels') {
      const ch = chans().find((c) => String(c.number).startsWith(e.detail));
      if (ch) T.toast('Les numéros de chaîne se tapent sur le lecteur.');
    }
  });

  // Long lists inside layers keep the focused item in the middle of their viewport.
  document.addEventListener('focus:changed', (e) => {
    const el = e.detail.el;
    const vp = el.closest('.sched-vp, .pl-list-vp');
    if (!vp) return;
    const list = vp.firstElementChild;
    const y = Math.max(0, Math.min(el.offsetTop - vp.clientHeight / 2 + el.offsetHeight / 2, list.scrollHeight - vp.clientHeight));
    list.style.transition = 'transform var(--base) var(--ease)';
    list.style.transform = `translateY(${-y}px)`;
  });

  // Simulated states that change the player or this screen without re-rendering home.
  T.STATE_HOOKS.push((state, changed) => {
    if (pl.open) {
      if (['offline', 'streamError', 'streamBlocked'].includes(changed)) { tune(true); FOCUS.set(pl.el.querySelector('.pl-surface')); }
      return true;
    }
    if (changed === 'noGuide' || changed === 'multiSource') { live.win = 0; live.gRow = 0; live.rowStart = 0; }
    return false;
  });

  Object.assign(T.HINTS, {
    'live-tab': [['OK', 'Afficher'], ['▼', 'Contenu']],
    'live-cat': [['▲▼', 'Catégorie'], ['▶', 'Chaînes']],
    'live-row': [['OK', 'Regarder'], ['Menu', 'Options'], ['Retour', 'Menu latéral']],
    prog: [['◀▶', 'Heure'], ['▲▼', 'Chaîne'], ['OK', 'Regarder / fiche']],
    'g-day': [['OK', 'Afficher ce jour'], ['▼', 'Grille']],
    'g-now': [['OK', 'Revenir à maintenant']],
    'g-cat': [['OK', 'Choisir la catégorie']],
    sched: [['OK', 'Regarder / fiche'], ['Retour', 'Fermer']],
    'pl-li': [['OK', 'Regarder'], ['▶', 'Fermer']],
    'pl-btn': [['OK', 'Valider'], ['▲▼', 'Changer de chaîne']],
  });
  Object.assign(T.SPECS, {
    'live-tab': { title: 'Onglet du Direct', keys: { 'OK': 'affiche la vue', '◀ ▶': 'onglet voisin', '▼': 'contenu' }, notes: ['Deux vues du même Direct, la catégorie choisie est partagée.'] },
    'live-cat': { title: 'Catégorie de chaînes', keys: { '▲ ▼': 'catégorie voisine — la liste suit après 0,2 s', '▶': 'entre dans la liste des chaînes', 'Retour': 'menu latéral' }, notes: ['Favoris et Récentes en tête ; les groupes viennent de la source.'] },
    'live-row': { title: 'Chaîne de la liste', keys: { 'OK': 'lance le direct en plein écran', 'Menu / OK long': 'options : regarder, programme, favoris', '▲ ▼': 'chaîne voisine', '◀': 'catégories', 'Retour': 'menu latéral' }, notes: ['La liste garde la chaîne en cours en 4e position pour voir ce qui vient au-dessus et en dessous.', 'En revenant du lecteur, le focus est sur la chaîne regardée, même après un zapping.'] },
    prog: { title: 'Programme dans la grille', keys: { '◀ ▶': 'programme précédent / suivant, la grille défile par demi-heure', '▲ ▼': 'même heure, chaîne voisine', 'OK': 'en cours : regarder ; sinon : fiche du programme' }, notes: ['Un programme coupé par le bord gauche garde son titre lisible.', 'Une chaîne sans guide a une seule case « Pas de programme annoncé », toujours lançable.'] },
    'g-day': { title: 'Jour du guide', keys: { 'OK': 'affiche ce jour (à partir de 20 h, aujourd\'hui à partir de maintenant)', '◀ ▶': 'jour voisin', '▼': 'grille' } },
    'g-now': { title: 'Maintenant', keys: { 'OK': 'revient à aujourd\'hui, à l\'heure actuelle' } },
    'g-cat': { title: 'Catégorie du guide', keys: { 'OK': 'choisir la catégorie' }, notes: ['Même catégorie que la vue Chaînes.'] },
    player: { title: 'Image du lecteur', keys: { '▲ ▼': 'chaîne précédente / suivante de la liste d\'où l\'on vient', '◀': 'liste des chaînes en surimpression', 'OK / ▶': 'affiche ou masque le bandeau d\'infos', '0-9': 'numéro de chaîne (3 chiffres ou 1,5 s)', 'Menu': 'audio, sous-titres, programme de la chaîne', 'Retour': 'quitte le lecteur' }, notes: [T.NEW('format de l\'image et favoris dans les options.'), '▲ = numéro inférieur, comme dans la liste qui s\'ouvre à gauche : le geste et l\'image disent la même chose.'] },
    'pl-btn': { title: 'Action sur une erreur de lecture', keys: { 'OK': 'valide', '▲ ▼': 'change de chaîne sans quitter' }, notes: ['« Réessayer » n\'est proposé que quand un nouvel essai peut réussir : pas pour un flux remplacé par une page web.'] },
    'pl-li': { title: 'Chaîne de la liste du lecteur', keys: { 'OK': 'change de chaîne', '▶ / Retour': 'ferme' } },
    sched: { title: 'Programme de la chaîne', keys: { 'OK': 'en cours : regarder ; sinon : fiche' } },
  });
})();
