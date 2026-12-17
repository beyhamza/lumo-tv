/*
 * Lumo prototype — Android phone, step 2: Explorer › Direct (channel list with
 * categories and search, "En ce moment" guide, a channel's day, programme sheet) and the
 * live player (portrait and landscape, tracks, cast, floating window, errors).
 *
 * Faithful to LiveMobileScreen, GuideDayMobile, PlayerMobileScreen: categories as chips,
 * Chaînes / Guide switch sharing filter and search, guide = "En ce moment" (Maintenant /
 * Ensuite) then a channel's day; full-screen player, no play/pause on live, a track sheet
 * "Audio, sous-titres et qualité", floating window, cast. Proposals are marked.
 */
(function () {
  'use strict';

  const M = window.M;
  const { app, S, D, A, esc, hm, ACTS, SCREENS, NOTES, NEW, byId } = M;

  const live = { view: 'list', cat: 'all', q: '', searching: false };
  const favs = () => [...app.favorites].map((id) => byId[id]).filter((c) => c && M.chans().includes(c));
  function filtered() {
    let list = live.cat === 'fav' ? favs() : M.chans().filter((c) => live.cat === 'all' || c.group === live.cat);
    const q = live.q.trim().toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
    if (q) list = list.filter((c) => /^\d+$/.test(q) ? String(c.number).startsWith(q) : c.name.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').split(/\s+/).some((w) => w.startsWith(q)));
    return list;
  }
  const pct = (p) => (p ? Math.max(2, Math.round(((Date.now() - p.start) / (p.end - p.start)) * 100)) : 0);

  // ---- Explorer › Direct ----------------------------------------------------------------------
  function chips() {
    const groups = D.groups.map((g) => [g.id, g.name, M.chans().filter((c) => c.group === g.id).length]).filter((g) => g[2]);
    const all = [['all', 'Toutes', M.chans().length], ['fav', '♥ Favoris', favs().length], ...groups];
    return `<div class="rail-x chips-x">${all.map(([id, l, n]) => `<button class="chip-m${live.cat === id ? ' on' : ''}" data-tap="lcat:${id}">${l} <span>${n}</span></button>`).join('')}</div>`;
  }
  function row(c) {
    const p = D.nowOn(c); const fav = app.favorites.has(c.id);
    return `<div class="lv-row tapc" data-tap="play:${c.id}" data-long="chmenu:${c.id}">
      ${A.logo(c)}<div class="grow"><div class="nm"><span class="num">${c.number}</span>${esc(c.name)}${c.hd ? '<span class="q">HD</span>' : ''}</div>
      <div class="pg">${p ? `${esc(p.title)}` : '<span class="mut">Pas de programme annoncé</span>'}</div>${p ? `<div class="bar"><i style="width:${pct(p)}%"></i></div>` : ''}</div>
      <button class="heart${fav ? ' on' : ''}" data-tap="favq:${c.id}" aria-label="${fav ? 'Retirer des favoris' : 'Ajouter aux favoris'}">${fav ? '♥' : '♡'}</button></div>`;
  }
  function guideRow(c) {
    const p = D.nowOn(c); const n = D.nextOn(c);
    return `<div class="gd-row tapc" data-tap="chday:${c.id}" data-long="chmenu:${c.id}">
      <div class="who">${A.logo(c)}<span class="num">${c.number}</span></div>
      <div class="grow">${p ? `<div class="now"><span class="lbl">Maintenant · ${hm(p.start)} – ${hm(p.end)}</span><b>${esc(p.title)}</b><div class="bar"><i style="width:${pct(p)}%"></i></div></div>
        ${n ? `<div class="next"><span class="lbl">Ensuite</span>${hm(n.start)} · ${esc(n.title)}</div>` : ''}` : `<div class="now"><b class="mut">${esc(c.name)}</b><span class="t">Pas de programme annoncé</span></div>`}</div>
      <span class="chev">›</span></div>`;
  }
  function listHtml() {
    const list = filtered();
    if (!list.length) {
      return `<div class="m-empty" style="padding-top:30px"><h2>${live.q ? `Aucune chaîne pour « ${esc(live.q)} »` : 'Aucune chaîne favorite'}</h2>
        <p>${live.q ? 'Essayez le début du nom, ou le numéro.' : 'Touchez ♡ à côté d\'une chaîne pour la retrouver ici et sur l\'accueil.'}</p></div>`;
    }
    if (live.view === 'guide' && S.noGuide) {
      return `<div class="m-notice"><div class="grow"><b>Pas de guide des programmes.</b> Cette source n'en fournit pas ; ajoutez une adresse XMLTV dans Mes sources pour voir ce qui passe.</div><button class="act" data-tap="mysources">Mes sources</button></div>${list.slice(0, 60).map(row).join('')}`;
    }
    return list.slice(0, 80).map(live.view === 'guide' ? guideRow : row).join('') + (list.length > 80 ? `<p class="ph-small" style="text-align:center;padding:12px">… et ${list.length - 80} autres : affinez avec une catégorie ou la recherche.</p>` : '');
  }
  SCREENS.explore_live = {
    render(arg) {
      if (arg && arg.endsWith(':guide')) { live.view = 'guide'; app.stacks.explore[0].arg = 'live'; }
      return `<div class="lv-tools"><div class="seg sm"><button class="${live.view === 'list' ? 'on' : ''}" data-tap="lview:list">Chaînes</button><button class="${live.view === 'guide' ? 'on' : ''}" data-tap="lview:guide">Guide</button></div>
          <div class="grow"></div><button class="ph-icon sm${live.searching || live.q ? ' on' : ''}" data-tap="lsearch" aria-label="Rechercher une chaîne">⌕</button></div>
        ${live.searching || live.q ? `<div class="lv-find"><input type="search" placeholder="Nom ou numéro de chaîne" value="${esc(live.q)}" autocomplete="off"><button class="ph-link" data-tap="lsearchoff">Annuler</button></div>` : ''}
        ${chips()}<div class="m-scroll lv-list">${S.offline ? '<div class="m-notice off"><div class="grow"><b>Hors ligne.</b> La liste vient de votre appareil ; la lecture attend la connexion.</div></div>' : ''}${listHtml()}</div>`;
    },
    after(el) {
      const i = el.querySelector('.lv-find input');
      if (i) {
        if (live.searching) setTimeout(() => { i.focus(); i.setSelectionRange(i.value.length, i.value.length); }, 0);
        i.addEventListener('input', () => { live.q = i.value; el.querySelector('.lv-list').innerHTML = listHtml(); });
      }
      const on = el.querySelector('.chips-x .on');
      if (on) on.scrollIntoView({ inline: 'nearest', block: 'nearest' });
    },
  };
  NOTES.explore = (arg) => ((arg || 'live').startsWith('live') ? [
    'Explorer : Direct · Films · Séries en bandeau ; la recherche générale au-dessus.',
    'Chaînes / Guide : deux vues de la même liste, qui partagent la catégorie et la recherche.',
    'Catégories en pastilles qui défilent, avec leur nombre de chaînes. ' + NEW('une pastille « ♥ Favoris » juste après « Toutes ».'),
    'Chaque chaîne : numéro, nom, programme en cours et sa progression, cœur pour la mettre en favori. Toucher lance la lecture ; appui long : regarder, programme, favori.',
    '⌕ filtre la liste par nom ou numéro, sans quitter l\'écran.',
    'Guide : « En ce moment » — maintenant et ensuite pour chaque chaîne ; toucher une chaîne ouvre sa journée.',
  ] : []);
  ACTS.lcat = (id) => { live.cat = id; M.render(); };
  ACTS.lview = (v) => { live.view = v; M.render(); };
  ACTS.lsearch = () => { live.searching = true; M.render(); };
  ACTS.lsearchoff = () => { live.searching = false; live.q = ''; M.render(); };
  ACTS.favq = (id) => {
    const c = byId[id];
    if (app.favorites.has(id)) app.favorites.delete(id); else app.favorites.add(id);
    const sc = document.querySelector('.m-screen .m-scroll'); const y = sc ? sc.scrollTop : 0;
    M.render();
    const sc2 = document.querySelector('.m-screen .m-scroll'); if (sc2) sc2.scrollTop = y;
    M.toast(app.favorites.has(id) ? `${c.name} ajoutée aux favoris` : `${c.name} retirée des favoris`);
  };

  // ---- A channel's day ---------------------------------------------------------------------
  const DAYS = [-1, 0, 1, 2, 3, 4, 5];
  const dayName = (d) => (d === -1 ? 'Hier' : d === 0 ? 'Aujourd\'hui' : d === 1 ? 'Demain' : new Date(Date.now() + d * 86400000).toLocaleDateString('fr-FR', { weekday: 'short', day: 'numeric' }));
  SCREENS.chday = {
    render(id, page) {
      const c = byId[id]; page.day = page.day || 0;
      const d0 = new Date(); d0.setHours(0, 0, 0, 0);
      const from = d0.getTime() + page.day * 86400000; const to = from + 86400000;
      const progs = D.guideFor(c).filter((p) => p.end > from && p.start < to);
      const now = Date.now();
      return `<div class="ph-bar"><button class="ph-icon" data-tap="back" aria-label="Retour">‹</button><div class="t">${esc(c.name)}</div></div>
        <div class="day-head">${A.logo(c)}<div class="grow"><b>${c.number} · ${esc(c.name)}</b><small>${esc(c.groupName)}${c.hd ? ' · HD' : ''}</small></div><button class="pbtn primary sm" data-tap="play:${c.id}">▶ Regarder</button></div>
        <div class="rail-x chips-x" style="margin-bottom:6px">${DAYS.map((d) => `<button class="chip-m${d === page.day ? ' on' : ''}" data-tap="cday:${d}">${dayName(d)}</button>`).join('')}</div>
        <div class="m-scroll day-list">${progs.length ? progs.map((p, i) => `<div class="pg-row tapc${p.end <= now ? ' past' : p.start <= now ? ' now' : ''}" data-tap="prog:${id}:${p.start}">
          <span class="t">${hm(p.start)}</span><div class="grow"><b>${esc(p.title)}</b>${p.start <= now && p.end > now ? `<div class="bar"><i style="width:${pct(p)}%"></i></div><small>En cours · jusqu'à ${hm(p.end)}</small>` : `<small>${Math.round((p.end - p.start) / 60000)} min</small>`}</div></div>`).join('')
          : '<div class="m-empty"><h2>Pas de programme annoncé</h2><p>La source ne fournit pas le guide de cette chaîne.</p></div>'}
          ${page.day === 0 ? '<button class="pbtn ghost" data-tap="back" style="margin-top:8px">Retour à En ce moment</button>' : ''}</div>`;
    },
    after(el, id, page) {
      const cur = el.querySelector('.pg-row.now');
      if (cur && page.day === 0) el.querySelector('.day-list').scrollTop = cur.offsetTop - 120;
    },
    noTabs: false,
  };
  NOTES.chday = () => ['La journée d\'une chaîne : la ligne en cours est mise en avant et placée en haut ; ce qui est passé est atténué.', 'Hier à J+5, comme le guide de la source.', 'Toucher un programme ouvre sa fiche ; « Regarder » lance la chaîne.'];
  ACTS.chday = (id) => M.push('chday', id);
  ACTS.chguide = (id) => { M.closeSheet(); M.push('chday', id); };
  ACTS.cday = (d) => { const st = app.stacks[app.tab]; st[st.length - 1].day = +d; M.render(); };
  ACTS.prog = (arg) => {
    const [id, start] = arg.split(':'); const c = byId[id];
    const p = D.guideFor(c).find((x) => x.start === +start); const now = Date.now();
    const on = p.start <= now && p.end > now;
    M.sheet(`<p class="ph-kicker" style="margin:0 0 6px">${on ? 'En ce moment' : p.end <= now ? 'Déjà diffusé' : dayName(Math.floor((p.start - new Date().setHours(0, 0, 0, 0)) / 86400000))} · ${hm(p.start)} – ${hm(p.end)}</p>
      <p class="sh-title">${esc(p.title)}</p><p class="sh-sub">${c.number} · ${esc(c.name)}</p><p class="ph-lead" style="font-size:14px">${esc(p.desc)}</p>
      ${on ? `<button class="pbtn primary" data-tap="play:${id}">▶ Regarder en direct</button>` : `<button class="pbtn" data-tap="play:${id}">Regarder la chaîne maintenant</button>`}`);
  };

  // ---- Player ----------------------------------------------------------------------------------
  const pl = { id: null, land: false, ui: true, uiT: null, audio: 'Français', subs: 'Désactivés', quality: 'Automatique', panel: false };
  let cast = null; // device name while casting
  let pip = null; // channel id in the floating window
  M.castName = () => cast;

  function errorFor() {
    if (S.offline) return { t: 'Pas de connexion', d: 'La lecture reprendra dès que le téléphone sera de nouveau connecté.', a: '<button class="pbtn" data-tap="pretry">Réessayer</button>' };
    if (S.wifiOnly) return { t: 'Wi-Fi requis', d: 'Vous avez choisi de ne lire qu\'en Wi-Fi. Connectez-vous à un réseau Wi-Fi, ou autorisez la lecture sur données mobiles.', a: '<button class="pbtn" data-tap="wifiset">Réglages de lecture</button>' };
    if (S.streamBlocked) return { t: 'Cette chaîne est bloquée par votre réseau', d: 'Votre fournisseur d\'accès renvoie une page web au lieu de la vidéo. Essayez sur un autre réseau (4G, autre Wi-Fi).', a: '<button class="pbtn" data-tap="pretry">Réessayer</button>' };
    if (S.streamError) return { t: 'La chaîne ne répond pas', d: 'Le serveur de votre source ne renvoie pas cette chaîne pour l\'instant. Essayez-en une autre, ou réessayez dans un moment.', a: '<button class="pbtn" data-tap="pretry">Réessayer</button><button class="pbtn ghost" data-tap="mysources">Mes sources</button>' };
    return null;
  }
  function videoBox(c) {
    const err = errorFor();
    if (cast) {
      return `<div class="pv-cast">${A.logo(c)}<b>Lecture sur ${esc(cast)}</b><small>Le téléphone sert de télécommande.</small>
        <div class="cast-ctl"><button class="ph-icon" data-tap="vol:-">－</button><span>Volume</span><button class="ph-icon" data-tap="vol:+">＋</button></div>
        <button class="pbtn sm" data-tap="caststop">Arrêter la diffusion</button></div>`;
    }
    if (err) return `<div class="pv-err"><b>${err.t}</b><p>${err.d}</p><div class="row">${err.a}</div></div>`;
    return '<video class="pv-video" muted playsinline autoplay></video><div class="pv-load"><span class="spin small"></span></div>';
  }
  function controls(c) {
    const p = D.nowOn(c);
    return `<div class="pv-ui${pl.ui ? '' : ' off'}">
      <div class="pv-top"><button class="ph-icon" data-tap="pclose" aria-label="Fermer">${pl.land ? '‹' : '⌄'}</button>
        ${pl.land ? `<div class="grow"><b>${c.number} · ${esc(c.name)}</b><small>${p ? esc(p.title) : ''}</small></div>` : '<div class="grow"></div>'}
        <button class="ph-icon" data-tap="castsheet" aria-label="Diffuser">${cast ? '◉' : '⧉'}</button>
        <button class="ph-icon" data-tap="pipon" aria-label="Fenêtre flottante">▣</button>
        <button class="ph-icon" data-tap="tracks" aria-label="Audio, sous-titres et qualité">⚙</button></div>
      <div class="pv-mid">${pl.land ? '<button class="ph-icon big" data-tap="zap:-1" aria-label="Chaîne précédente">⏮</button><span></span><button class="ph-icon big" data-tap="zap:1" aria-label="Chaîne suivante">⏭</button>' : ''}</div>
      <div class="pv-bot"><span class="live-b">● EN DIRECT</span>${p && pl.land ? `<span class="t">${hm(p.start)}</span><div class="bar grow"><i style="width:${pct(p)}%"></i></div><span class="t">${hm(p.end)}</span>` : '<span class="grow"></span>'}
        ${pl.land ? '<button class="ph-icon" data-tap="chpanel" aria-label="Chaînes">☰</button>' : ''}<button class="ph-icon" data-tap="rotate" aria-label="${pl.land ? 'Quitter le plein écran' : 'Plein écran'}">${pl.land ? '⤡' : '⤢'}</button></div>
      ${pl.subs !== 'Désactivés' && !cast ? '<div class="pv-subs">— Sous-titres simulés —</div>' : ''}</div>`;
  }
  function zapList(c) {
    const same = M.chans().filter((x) => x.group === c.group);
    return same.map((x) => { const p = D.nowOn(x); return `<div class="zp-row tapc${x === c ? ' on' : ''}" data-tap="zapto:${x.id}">${A.logo(x)}<div class="grow"><b>${x.number} · ${esc(x.name)}</b><small>${p ? esc(p.title) : 'Pas de programme annoncé'}</small></div>${x === c ? '<span class="eq">▮▮▮</span>' : ''}</div>`; }).join('');
  }
  SCREENS.player = {
    noTabs: true,
    render(id) {
      const c = byId[id]; const p = D.nowOn(c); const n = D.nextOn(c); const fav = app.favorites.has(id);
      if (pl.land) {
        return `<div class="pv land" data-tap="pui">${videoBox(c)}${controls(c)}
          ${pl.panel ? `<div class="pv-panel" data-tap="none"><div class="hd"><b>${esc(c.groupName)}</b><button class="ph-icon" data-tap="chpanel">✕</button></div><div class="lst">${zapList(c)}</div></div>` : ''}</div>`;
      }
      return `<div class="pv port"><div class="pv-box" data-tap="pui">${videoBox(c)}${controls(c)}</div></div>
        <div class="m-scroll pv-info">
          <div class="pv-ch">${A.logo(c)}<div class="grow"><b>${c.number} · ${esc(c.name)}</b><small>${esc(c.groupName)}${c.hd ? ' · HD' : ''}</small></div>
            <button class="heart${fav ? ' on' : ''}" data-tap="favp:${id}">${fav ? '♥' : '♡'}</button></div>
          ${p ? `<div class="pv-now"><b>${esc(p.title)}</b><div class="tl"><span>${hm(p.start)}</span><div class="bar"><i style="width:${pct(p)}%"></i></div><span>${hm(p.end)}</span></div><p>${esc(p.desc)}</p>
            ${n ? `<p class="nx"><span>Ensuite · ${hm(n.start)}</span> ${esc(n.title)}</p>` : ''}</div>` : '<div class="pv-now"><p class="mut">Pas de programme annoncé pour cette chaîne.</p></div>'}
          <div class="rail-h" style="margin:18px 0 6px"><h2>${esc(c.groupName)}</h2><button class="more" data-tap="chday:${id}">Programme</button></div>
          <div class="zp">${zapList(c)}</div></div>`;
    },
    after(el, id) {
      const v = el.querySelector('.pv-video');
      const c = byId[id];
      if (v) {
        const p = D.nowOn(c);
        window.MEDIA.attach(v, { hue: c.hue, seed: c.number, label: c.name, sub: p ? p.title : '' });
        v.addEventListener('playing', () => { const l = el.querySelector('.pv-load'); if (l) l.remove(); }, { once: true });
        setTimeout(() => { const l = el.querySelector('.pv-load'); if (l) l.remove(); }, 900);
      }
      const on = el.querySelector('.zp-row.on');
      if (!pl.land && pl.keepScroll != null) { el.querySelector('.pv-info').scrollTop = pl.keepScroll; pl.keepScroll = null; }
      if (on && pl.land) on.scrollIntoView({ block: 'center' });
      armHide();
    },
  };
  NOTES.player = () => [
    'Le Direct n\'a pas de pause : pas de bouton lecture, seulement l\'état « EN DIRECT ».',
    pl.land ? 'Paysage : l\'image occupe tout l\'écran ; les commandes apparaissent au toucher et se masquent après 4 s.' : NEW('en portrait, la vidéo reste en haut et la chaîne, son programme et les chaînes de la même catégorie s\'affichent dessous : on zappe d\'un toucher. Aujourd\'hui le lecteur est en plein écran seul.'),
    '⤢ passe en paysage (pivoter le téléphone fait de même) ; la lecture ne redémarre pas.',
    pl.land ? NEW('en paysage, ⏮ ⏭ pour la chaîne précédente ou suivante, et ☰ pour la liste de la catégorie, sans quitter l\'image.') : '⌄ ferme le lecteur ; Retour aussi.',
    '⚙ : « Audio, sous-titres et qualité » — n\'apparaît que s\'il y a un choix.',
    '▣ : fenêtre flottante. ⧉ : diffusion sur un téléviseur ou un Chromecast.',
    'Erreurs (États simulés) : chaîne qui ne répond pas, bloquée par le réseau, hors ligne, Wi-Fi requis.',
  ];

  function armHide() {
    clearTimeout(pl.uiT);
    if (!pl.ui || cast || errorFor()) return;
    pl.uiT = setTimeout(() => { pl.ui = false; const u = document.querySelector('.pv-ui'); if (u) u.classList.add('off'); }, 4000);
  }
  function open(id) {
    M.closeSheet();
    closePip();
    if (app.tab && M.app.stacks[app.tab].slice(-1)[0].id === 'player') { zapTo(id); return; }
    pl.ui = true; pl.panel = false;
    app.recent = [byId[id], ...app.recent.filter((c) => c.id !== id)].slice(0, 8);
    M.push('player', id);
  }
  function zapTo(id) {
    const st = app.stacks[app.tab]; st[st.length - 1].arg = id;
    const sc = document.querySelector('.pv-info'); pl.keepScroll = sc ? sc.scrollTop : null;
    app.recent = [byId[id], ...app.recent.filter((c) => c.id !== id)].slice(0, 8);
    pl.ui = true;
    M.render();
  }
  ACTS.play = open;
  ACTS.zapto = (id) => zapTo(id);
  ACTS.zap = (d) => {
    const list = M.chans(); const cur = byId[app.stacks[app.tab].slice(-1)[0].arg];
    const i = (list.indexOf(cur) + +d + list.length) % list.length;
    zapTo(list[i].id);
  };
  ACTS.pui = () => { pl.ui = !pl.ui; document.querySelector('.pv-ui').classList.toggle('off', !pl.ui); armHide(); };
  ACTS.none = () => {};
  ACTS.pclose = () => { if (pl.land) { rotate(false); return; } M.back(); };
  ACTS.rotate = () => rotate(!pl.land);
  function rotate(land) {
    pl.land = land; pl.panel = false; pl.ui = true;
    const st = document.querySelector('.stage.phone');
    st.classList.toggle('land', land);
    PROTO.resize(land ? 844 : 390, land ? 390 : 844);
    M.render();
  }
  ACTS.chpanel = () => { pl.panel = !pl.panel; pl.ui = true; M.render(); };
  ACTS.favp = (id) => { ACTS.fav(id); };
  ACTS.pretry = () => { ['streamError', 'streamBlocked', 'offline', 'wifiOnly'].forEach((k) => { if (S[k]) PROTO.setState(k, false); }); };
  ACTS.wifiset = () => M.toast('Réglages › Lecture › Lecture sur données mobiles : étape 5');
  ACTS.tracks = () => {
    const c = byId[app.stacks[app.tab].slice(-1)[0].arg];
    const opt = (k, v) => `<button class="sh-row" data-tap="trk:${k}:${v}"><span class="grow">${v}</span>${pl[k] === v ? '<span class="ok">✓</span>' : ''}</button>`;
    M.sheet(`<p class="sh-title">Audio, sous-titres et qualité</p><p class="sh-sub">${esc(c.name)} · pour cette lecture</p>
      <p class="ph-kicker" style="margin:10px 0 0">Audio</p>${['Français', 'Anglais'].map((v) => opt('audio', v)).join('')}
      <p class="ph-kicker" style="margin:10px 0 0">Sous-titres</p>${['Désactivés', 'Français'].map((v) => opt('subs', v)).join('')}
      <p class="ph-kicker" style="margin:10px 0 0">Qualité</p>${['Automatique', '1080p', '720p', '480p'].map((v) => opt('quality', v)).join('')}`);
  };
  ACTS.trk = (arg) => { const [k, v] = arg.split(':'); pl[k] = v; M.closeSheet(); M.render(); M.toast(v === 'Automatique' ? 'Qualité automatique : elle suit votre connexion' : `${{ audio: 'Audio', subs: 'Sous-titres', quality: 'Qualité' }[k]} : ${v}`); };
  ACTS.castsheet = () => {
    if (cast) { M.sheet(`<p class="sh-title">Lecture sur ${esc(cast)}</p><button class="sh-row" data-tap="caststop"><span class="i">■</span><span class="grow">Arrêter la diffusion<small>Reprendre sur cet appareil</small></span></button>`); return; }
    M.sheet(`<p class="sh-title">Diffuser sur</p><p class="sh-sub">Appareils du même réseau Wi-Fi</p>
      ${S.noCast ? '<div class="note">Aucun appareil trouvé. Le téléviseur ou le Chromecast doit être allumé et sur le même Wi-Fi que ce téléphone.</div>'
        : ['Téléviseur du salon', 'Chromecast de la chambre'].map((d) => `<button class="sh-row" data-tap="caston:${d}"><span class="i">▭</span><span class="grow">${d}</span></button>`).join('')}`);
  };
  ACTS.caston = (d) => { cast = d; M.closeSheet(); M.render(); M.toast(`Lecture sur ${d}`); };
  ACTS.caststop = () => { const d = cast; cast = null; M.closeSheet(); M.render(); renderCastBar(); M.toast(`Diffusion arrêtée : reprise sur ce téléphone${d ? '' : ''}`); };
  ACTS.vol = (d) => M.toast(`Volume ${d === '+' ? 'augmenté' : 'baissé'} sur ${cast}`);

  // Floating window: shrinks the player into a corner; the app stays usable underneath.
  ACTS.pipon = () => {
    const id = app.stacks[app.tab].slice(-1)[0].arg;
    if (pl.land) rotate(false);
    M.back();
    pip = id;
    const c = byId[id];
    const stage = document.querySelector('.stage.phone');
    stage.insertAdjacentHTML('beforeend', `<div class="pip" data-tap="pipui"><video muted playsinline autoplay></video>
      <div class="pip-ui"><button class="ph-icon" data-tap="pipopen" aria-label="Agrandir">⤢</button><button class="ph-icon" data-tap="pipclose" aria-label="Fermer">✕</button></div></div>`);
    window.MEDIA.attach(stage.querySelector('.pip video'), { hue: c.hue, seed: c.number, label: c.name, sub: '' });
  };
  ACTS.pipui = (a, el) => el.classList.toggle('ui');
  ACTS.pipopen = () => { const id = pip; closePip(); open(id); };
  ACTS.pipclose = () => closePip();
  function closePip() { const e = document.querySelector('.pip'); if (e) e.remove(); pip = null; }

  // Cast bar on the app screens while casting.
  function renderCastBar() {
    const stage = document.querySelector('.stage.phone');
    let bar = stage.querySelector('.cast-bar');
    const onPlayer = app.stacks[app.tab].slice(-1)[0].id === 'player';
    if (!cast || onPlayer) { if (bar) bar.remove(); return; }
    if (!bar) { stage.querySelector('.m-tabs').insertAdjacentHTML('beforebegin', '<div class="cast-bar"></div>'); bar = stage.querySelector('.cast-bar'); }
    bar.innerHTML = `<span class="i">◉</span><div class="grow" data-tap="castback"><b>Lecture sur ${esc(cast)}</b><small>${esc(castCh ? byId[castCh].name : '')}</small></div><button class="ph-icon" data-tap="caststop" aria-label="Arrêter la diffusion">■</button>`;
  }
  let castCh = null;
  M.AFTER.push((t) => {
    if (t.id === 'player') castCh = t.arg;
    renderCastBar();
    // Leaving the player in landscape turns the phone back.
    if (t.id !== 'player' && pl.land) { pl.land = false; document.querySelector('.stage.phone').classList.remove('land'); PROTO.resize(390, 844); }
  });
  ACTS.castback = () => { if (castCh) open(castCh); };

  window.M_EXTRA_STATES = (window.M_EXTRA_STATES || []).concat([
    { id: 'noGuide', label: 'La source n\'a pas de guide', group: 'Direct' },
    { id: 'streamError', label: 'La chaîne ne répond pas', group: 'Direct' },
    { id: 'streamBlocked', label: 'Chaîne bloquée par le réseau (page web au lieu du flux)', group: 'Direct' },
    { id: 'wifiOnly', label: 'Lecture en Wi-Fi seulement, sur données mobiles', group: 'Direct' },
    { id: 'noCast', label: 'Aucun appareil de diffusion trouvé', group: 'Direct' },
  ]);
})();
