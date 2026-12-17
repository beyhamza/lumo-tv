/*
 * Lumo prototype — web, step 3: Direct (/fr/app/sources/:id/channels).
 *
 * Faithful to the channels page, DirectViews, EpgGrid, ProgrammeSheet, ChannelPlayer,
 * TrackMenus, PipButton, CastPanel and PlaybackRefusalMessage. Every state lives in the
 * URL like the real page (?view, ?category, ?q, ?page, ?day, ?play, ?prog). The player is
 * the browser's own, as today; the proposed Lumo player is one state away. Proposals marked.
 */
(function () {
  'use strict';

  const W = window.WEBAPP; const D = window.LUMO; const A = window.ART; const S = PROTO.state; const { ACTS } = WEB;
  const { esc, nf, hm, NEW, NB } = W;
  const PER = 50; const HOUR = 3600e3; const PX = 128;
  let viewMemory = 'channels';
  const lp = { tracks: { audio: 'Français', subs: 'Désactivés', quality: 'Automatique' }, pip: false, cast: null, castPaused: false, vol: 60, muted: false, paused: false, hideT: null, full: false };

  // ---- URL helpers ----------------------------------------------------------------------------
  const KEYS = ['view', 'category', 'q', 'page', 'day', 'play', 'prog'];
  function href(c, over) {
    const p = new URLSearchParams();
    KEYS.forEach((k) => { const v = k in over ? over[k] : c.q.get(k); if (v != null && v !== '' && v !== false) p.set(k, v); });
    const s = p.toString();
    return `${c.path}${s ? `?${s}` : ''}`;
  }
  const dayStart = (off) => { const d = new Date(); d.setHours(0, 0, 0, 0); d.setDate(d.getDate() + off); return d.getTime(); };
  const DAYS = ['dim.', 'lun.', 'mar.', 'mer.', 'jeu.', 'ven.', 'sam.'];
  const dayLabel = (off) => { if (off === 0) return 'Aujourd\'hui'; const d = new Date(dayStart(off)); return `${DAYS[d.getDay()]} ${d.getDate()}`; };

  function listOf(c) {
    const all = W.chans(); const cat = c.q.get('category'); const q = (c.q.get('q') || '').trim().toLowerCase();
    let list = cat ? all.filter((x) => x.group === cat) : all;
    if (q) list = list.filter((x) => x.name.toLowerCase().includes(q));
    return list;
  }
  const isFav = (ch) => W.app().favs.includes(ch);
  const noGuide = (ch) => S.noGuideSource || !ch.hasGuide;
  const nowOf = (ch) => (noGuide(ch) ? null : D.nowOn(ch));

  // ---- Page --------------------------------------------------------------------------------
  function render(c) {
    const src = W.active();
    if (!src || src.id !== c.params.id) {
      if (!W.sources().find((s) => s.id === c.params.id)) return '<h1>Chaînes</h1><div class="w-empty big"><h2>Cette source n\'existe plus</h2><p class="mut">Elle a été supprimée, peut-être depuis un autre appareil. Son catalogue et les données qui s\'y rattachaient sont partis avec elle.</p><a class="wb sec" href="/fr/app/sources">Mes sources</a></div>';
    }
    if (S.notReady) return `${head(c, 0)}<div class="w-empty big"><h2>Cette source n'a pas encore de catalogue.</h2><p class="mut">Le catalogue apparaîtra ici dès qu'un premier import aura abouti.</p><a class="wb sec" href="/fr/app/sources/${c.params.id}">Ouvrir la page de la source</a></div>`;
    const explicit = c.q.get('view'); const view = explicit === 'guide' || (!explicit && viewMemory === 'guide') ? 'guide' : 'channels';
    viewMemory = view;
    const list = listOf(c);
    return `${head(c, W.chans().length)}
      <nav class="tabs" aria-label="Direct"><a class="tab${view === 'channels' ? ' on' : ''}" href="${href(c, { view: 'channels', day: null, prog: null })}">Chaînes</a><a class="tab${view === 'guide' ? ' on' : ''}" href="${href(c, { view: 'guide', prog: null })}">Guide</a></nav>
      ${c.q.get('play') ? player(c) : ''}
      ${view === 'channels' ? railsHtml(c) : ''}
      <form class="cat-search" data-form="dsearch" role="search"><label for="f-dq">Rechercher</label><div class="row"><input id="f-dq" name="q" type="search" value="${esc(c.q.get('q') || '')}" maxlength="100"><button class="wb sec" type="submit">Chercher</button></div><p class="hint mut small">La recherche porte sur le nom de la chaîne, sans tenir compte des majuscules.</p></form>
      <div class="cat-cols">${cats(c)}<div class="cat-main">${view === 'guide' ? guide(c, list) : rows(c, list)}</div></div>
      ${c.q.get('prog') ? sheet(c) : ''}`;
  }
  function head(c, n) {
    const ago = S.epgFailed ? '<span class="warn-t">Le dernier import du guide a échoué.</span>' : 'Dernier import du guide : il y a 2 h';
    return `<a class="back" href="/fr/app/sources/${c.params.id}">‹ Revenir à la source</a><h1>Chaînes</h1><p class="mut sub">${nf(n)} chaînes${S.noGuideSource ? '' : ` · ${ago}`}</p>
      <nav class="ctabs" aria-label="Cette source"><a class="on" href="/fr/app/sources/${c.params.id}/channels" aria-current="page">Chaînes</a>${W.hasVod() ? `<a href="/fr/app/sources/${c.params.id}/vod">Films</a><a href="/fr/app/sources/${c.params.id}/series">Séries</a>` : ''}</nav>`;
  }
  function railsHtml(c) {
    const app = W.app(); const ch = W.chans();
    const rec = app.recent.filter((x) => ch.includes(x)); const fav = app.favs.filter((x) => ch.includes(x));
    const card = (x) => `<a class="rc${c.q.get('play') === x.id ? ' on' : ''}" href="${href(c, { play: x.id, prog: null })}">${A.logo(x)}<span><b>${esc(x.name)}</b><small class="mut">${nowOf(x) ? esc(nowOf(x).title) : 'Pas de programme annoncé'}</small></span></a>`;
    return `${rec.length ? `<section class="rl"><div class="rl-h"><h2>Regardées récemment</h2></div><div class="rl-x">${rec.slice(0, 8).map(card).join('')}</div></section>` : ''}
      ${fav.length ? `<section class="rl"><div class="rl-h"><h2>Favoris</h2><span class="grow"></span><a class="wl small" href="/fr/app/favorites">Voir tous les favoris</a></div><div class="rl-x">${fav.slice(0, 12).map(card).join('')}</div></section>` : ''}`;
  }
  function cats(c) {
    const all = W.chans(); const cur = c.q.get('category');
    const groups = D.groups.map((g) => [g, all.filter((x) => x.group === g.id).length]).filter((x) => x[1]);
    return `<nav class="cats" aria-label="Catégories"><a class="${cur ? '' : 'on'}" href="${href(c, { category: null, page: null })}"><span>Toutes les catégories</span><span class="n">${all.length}</span></a>
      ${groups.map(([g, n]) => `<a class="${cur === g.id ? 'on' : ''}" href="${href(c, { category: g.id, page: null })}"><span>${g.name}</span><span class="n">${n}</span></a>`).join('')}</nav>`;
  }
  function pager(c, total) {
    const pages = Math.max(1, Math.ceil(total / PER)); const p = Math.min(pages, Math.max(1, +(c.q.get('page') || 1)));
    if (pages < 2) return { p, html: '' };
    return { p, html: `<nav class="pager-w">${p > 1 ? `<a class="wb out sm" href="${href(c, { page: p - 1 === 1 ? null : p - 1 })}">Page précédente</a>` : '<span></span>'}<span class="mut small">Page ${p} sur ${pages}</span>${p < pages ? `<a class="wb out sm" href="${href(c, { page: p + 1 })}">Page suivante</a>` : '<span></span>'}</nav>` };
  }
  function empty(c) {
    return c.q.get('q') ? `<div class="w-empty"><h2>Aucune chaîne ne correspond</h2><p class="mut">Essayez un autre mot, ou une orthographe différente.</p></div>`
      : '<div class="w-empty"><h2>Aucune chaîne dans cette catégorie</h2><p class="mut">Choisissez une autre catégorie, ou revenez à la liste complète.</p></div>';
  }

  // ---- Channels view ---------------------------------------------------------------------------
  function rows(c, list) {
    if (S.listFailed) return '<div class="w-empty"><h2>Cette liste n\'a pas pu être chargée.</h2><p class="mut">Elle n\'est pas vide : le service n\'a pas répondu. Rechargez la page dans un instant.</p></div>';
    if (!list.length) return empty(c);
    const { p, html } = pager(c, list.length);
    return `<ul class="chl">${list.slice((p - 1) * PER, p * PER).map((ch) => {
      const pr = nowOf(ch); const pct = pr ? Math.round(((Date.now() - pr.start) / (pr.end - pr.start)) * 100) : 0;
      return `<li class="chr${c.q.get('play') === ch.id ? ' on' : ''}"><a class="grow" href="${href(c, { play: ch.id, prog: null })}"><span class="num mono">${ch.number}</span>${A.logo(ch)}<span class="txt"><b>${esc(ch.name)}</b>
        <small class="mut">${pr ? `${esc(pr.title)} · Jusqu'à ${hm(pr.end)}` : 'Pas de programme annoncé'}</small>${pr && S.nowBars ? `<span class="bar thin"><i style="width:${pct}%"></i></span>` : ''}</span></a>
        ${ch.hd ? '<span class="q">HD</span>' : ''}${star(ch)}</li>`;
    }).join('')}</ul>${html}`;
  }
  function star(ch) {
    const on = isFav(ch);
    return `<span class="st-w"><button class="star${on ? ' on' : ''}" data-act="star:${ch.id}" aria-pressed="${on}" aria-label="${on ? 'Retirer des favoris' : 'Ajouter aux favoris'}" title="${on ? 'Retirer des favoris' : 'Ajouter aux favoris'}">${on ? '★' : '☆'}</button></span>`;
  }
  const GROUPS = ['Favoris', 'Sport du week-end', 'Enfants'];
  const member = {};
  ACTS.star = (id, btn) => {
    const ch = W.byId[id]; const favs = W.app().favs;
    if (S.favGroups) {
      document.querySelectorAll('.st-pop').forEach((x) => x.remove());
      const m = member[id] || (member[id] = new Set(isFav(ch) ? ['Favoris'] : []));
      btn.parentElement.insertAdjacentHTML('beforeend', `<div class="st-pop" role="menu" aria-label="Groupes de ${esc(ch.name)}">${GROUPS.map((g) => `<button role="menuitemcheckbox" aria-checked="${m.has(g)}" data-act="stg:${id}:${g}">${m.has(g) ? `✓ Retirer de « ${g} »` : `Ajouter à « ${g} »`}</button>`).join('')}</div>`);
      return;
    }
    const i = favs.indexOf(ch); if (i >= 0) favs.splice(i, 1); else favs.push(ch);
    btn.outerHTML = star(ch).replace(/^<span class="st-w">|<\/span>$/g, '');
    WEB.toast(i >= 0 ? `${esc(ch.name)} retirée des favoris` : `${esc(ch.name)} ajoutée aux favoris`);
  };
  ACTS.stg = (a) => {
    const [id, g] = a.split(':'); const ch = W.byId[id]; const m = member[id];
    if (m.has(g)) m.delete(g); else m.add(g);
    const favs = W.app().favs; const i = favs.indexOf(ch);
    if (m.size && i < 0) favs.push(ch); if (!m.size && i >= 0) favs.splice(i, 1);
    document.querySelectorAll('.st-pop').forEach((x) => x.remove());
    const b = document.querySelector(`[data-act="star:${id}"]`); if (b) b.outerHTML = star(ch).replace(/^<span class="st-w">|<\/span>$/g, '');
    WEB.toast(m.has(g) ? `Ajoutée à « ${g} »` : `Retirée de « ${g} »`);
  };
  ACTS.dsearch = (_, f) => WEB.go(href(WEB.ctx, { q: f.q.value.trim() || null, page: null, prog: null }));

  // ---- Guide view ----------------------------------------------------------------------------
  function guide(c, list) {
    if (S.noGuideSource) return '<div class="w-empty"><h2>Cette source n\'a pas de guide des programmes.</h2><p class="mut">Ajoutez l\'adresse d\'un guide XMLTV dans la source pour afficher la grille.</p><a class="wb sec" href="' + href(c, { view: 'channels' }) + '">Voir les chaînes</a></div>';
    if (S.guideError) return `<div class="w-empty"><h2>Le guide n'a pas pu être chargé.</h2><p class="mut">Ce n'est pas un guide vide : le service n'a pas répondu. Réessayez dans un instant.</p><div class="row"><button class="wb sec" data-act="guideretry">Réessayer</button><a class="wb out" href="${href(c, { view: 'channels' })}">Voir les chaînes</a></div></div>`;
    if (!list.length) return empty(c);
    const off = Math.max(0, Math.min(6, +(c.q.get('day') || 0)));
    const from = dayStart(off); const to = from + 24 * HOUR;
    const { p, html } = pager(c, list.length);
    const page = list.slice((p - 1) * PER, p * PER);
    const now = Date.now(); const nowX = ((now - from) / HOUR) * PX;
    const hours = Array.from({ length: 24 }, (_, h) => `<span style="left:${h * PX}px">${String(h).padStart(2, '0')}:00</span>`).join('');
    const rowsH = page.map((ch) => {
      const progs = noGuide(ch) ? [] : D.guideFor(ch).filter((x) => x.end > from && x.start < to);
      let t = from; let cells = '';
      progs.forEach((x) => {
        const s = Math.max(x.start, from); const e = Math.min(x.end, to);
        if (s > t) cells += gap(t, s, from);
        const live = x.start <= now && x.end > now; const past = x.end <= now;
        cells += `<a class="pg${live ? ' live' : ''}${past ? ' past' : ''}" style="left:${((s - from) / HOUR) * PX}px;width:${((e - s) / HOUR) * PX}px" href="${href(c, { prog: `${ch.id}~${x.start}` })}" title="${esc(x.title)} · ${hm(x.start)} – ${hm(x.end)}"><b>${esc(x.title)}</b><small>${hm(x.start)} – ${hm(x.end)}</small></a>`;
        t = e;
      });
      if (t < to) cells += gap(t, to, from);
      return `<div class="gr"><a class="gch" href="${href(c, { play: ch.id, prog: null })}">${A.logo(ch)}<span>${esc(ch.name)}</span></a><div class="gline">${cells}</div></div>`;
    }).join('');
    return `<div class="g-bar"><nav class="days" aria-label="Jours">${Array.from({ length: 7 }, (_, i) => `<a class="${i === off ? 'on' : ''}" href="${href(c, { day: i || null, prog: null })}">${dayLabel(i)}</a>`).join('')}</nav><span class="grow"></span>
        <a class="wb out sm" href="${href(c, { day: null, prog: null })}" data-act="gnow">Maintenant</a><a class="wb out sm" href="${href(c, { view: 'channels', day: null, prog: null })}">Voir les chaînes</a></div>
      <div class="grid-w" aria-label="Grille des programmes"><div class="grid-in" style="width:${24 * PX + 180}px"><div class="axis"><span class="corner"></span><div class="ticks">${hours}</div></div>
        ${rowsH}${off === 0 ? `<span class="nowline" style="left:${180 + nowX}px"><i>${hm(now)}</i></span>` : ''}</div></div>${html}`;
  }
  const gap = (a, b, from) => `<span class="pg gap" style="left:${((a - from) / HOUR) * PX}px;width:${((b - a) / HOUR) * PX}px">${b - a >= HOUR ? 'Aucun programme disponible sur ce créneau' : ''}</span>`;
  function scrollGuideToNow(el, smooth) {
    const g = el.querySelector('.grid-w'); if (!g) return;
    const off = +(WEB.ctx.q.get('day') || 0);
    const x = off === 0 ? ((Date.now() - dayStart(0)) / HOUR) * PX - 60 : 18 * PX;
    g.scrollTo({ left: Math.max(0, x), behavior: smooth ? 'smooth' : 'auto' });
  }
  ACTS.gnow = () => { if (+(WEB.ctx.q.get('day') || 0) === 0) scrollGuideToNow(document, true); else WEB.go(href(WEB.ctx, { day: null })); };
  ACTS.guideretry = () => PROTO.setState('guideError', false);

  // ---- Programme sheet --------------------------------------------------------------------------
  function sheet(c) {
    const [id, st] = c.q.get('prog').split('~'); const ch = W.byId[id]; if (!ch) return '';
    const x = D.guideFor(ch).find((p) => String(p.start) === st); if (!x) return '';
    const live = x.start <= Date.now() && x.end > Date.now();
    const d = new Date(x.start);
    return `<div class="scrim" data-act="sheetclose"></div><aside class="psheet" role="dialog" aria-label="Fiche du programme"><div class="ps-ch">${A.logo(ch)}<span><b>${esc(ch.name)}</b><small class="mut">${ch.number} · ${ch.groupName}</small></span></div>
      <h2>${esc(x.title)}</h2><p class="mut">${d.getDay() === new Date().getDay() ? 'Aujourd\'hui' : `${DAYS[d.getDay()]} ${d.getDate()}`} · ${hm(x.start)} – ${hm(x.end)}${live ? ' · <b class="live-t">En cours</b>' : ''}</p>
      <p>${esc(x.desc)}</p><div class="ps-act">${live ? `<a class="wb pri" href="${href(c, { play: ch.id, prog: null })}">Regarder en direct</a>` : ''}<a class="wb out" href="${href(c, { prog: null })}" data-act="sheetclose">Fermer</a></div></aside>`;
  }
  ACTS.sheetclose = () => WEB.go(href(WEB.ctx, { prog: null }), { keepScroll: true });

  // ---- Player ---------------------------------------------------------------------------------
  function refusal(ch) {
    const fix = `<a class="wb out sm" href="/fr/app/sources/${WEB.ctx.params.id}">Corriger la source</a>`;
    if (S.sourceDeleted) return { t: '', html: '<p>Cette source a été supprimée de votre compte.</p><a class="wb sec sm" href="/fr/app">Continuer</a>' };
    if (S.syncing) return { html: `<p>Cette source est en cours d'actualisation. La lecture sera de nouveau possible dès qu'elle sera terminée.</p><a class="wb out sm" href="/fr/app/sources/${WEB.ctx.params.id}">Suivre l'actualisation</a>` };
    const m = S.mixedContent ? 'Votre fournisseur diffuse ce flux en clair (http), et un navigateur refuse de le charger depuis une page sécurisée. Ce n\'est pas contournable côté site.'
      : S.blocked ? 'Votre fournisseur n\'autorise pas la lecture depuis un navigateur : il refuse la requête ou ne répond pas.'
        : S.unplayable ? 'Le flux a été atteint mais n\'a pas pu être décodé par ce navigateur.'
          : S.unsupported ? 'Ce navigateur ne sait pas lire ce type de flux.' : null;
    if (!m) return null;
    return { html: `<p>${m}</p><p class="mut">Les applications Android et Android TV n'ont pas cette limite : elles ouvrent le flux directement.</p>${S.blocked ? '<p class="mut small">Votre abonnement autorise 1 lecture(s) simultanée(s).</p>' : ''}${S.blocked || S.unplayable ? fix : ''}` };
  }
  function player(c) {
    const ch = W.byId[c.q.get('play')]; if (!ch) return '';
    const app = W.app(); const i = app.recent.indexOf(ch); if (i !== 0) { if (i > 0) app.recent.splice(i, 1); app.recent.unshift(ch); }
    const pr = nowOf(ch); const nx = noGuide(ch) ? null : D.nextOn(ch);
    const ref = refusal(ch);
    const lumo = S.lumoPlayer;
    const box = ref ? `<div class="pl-ref" role="alert"><h3>La lecture n'a pas pu démarrer</h3>${ref.html}</div>`
      : lp.pip ? '<div class="pl-pipph"><p>Lecture en fenêtre flottante</p><button class="wb sec sm" data-act="pip">Revenir dans la page</button></div>'
        : lp.cast ? `<div class="pl-pipph"><p>En diffusion sur ${lp.cast}</p></div>`
          : `<video class="pl-v" ${lumo ? '' : 'controls'} autoplay muted playsinline></video>${lumo ? lumoChrome(ch, pr) : ''}${S.noAudio ? '<p class="pl-noaudio">Ce navigateur ne sait décoder aucune des pistes audio de cette vidéo : l\'image passe, le son non. C\'est presque toujours du Dolby Digital (AC-3 ou E-AC-3), que Chrome, Edge et Firefox n\'embarquent pas.</p>' : ''}`;
    return `<section class="pl${lp.full ? ' full' : ''}${lumo ? ' lumo' : ''}" aria-label="Lecteur" tabindex="-1"><div class="pl-h"><b>${esc(ch.name)}</b>${ch.hd ? '<span class="q">HD</span>' : ''}<span class="mut small">${pr ? `${esc(pr.title)} · ${hm(pr.start)} – ${hm(pr.end)}` : ''}</span><span class="grow"></span><a class="pl-x" href="${href(c, { play: null })}" aria-label="Fermer le lecteur">✕</a></div>
      <div class="pl-box">${box}</div>
      ${ref ? '' : `<div class="pl-row">${trackBtns()}${S.noCast ? '' : `<button class="wb out sm" data-act="cast">${lp.cast ? `En diffusion sur ${lp.cast}` : 'Diffuser sur un appareil'}</button>`}
        <span class="grow"></span>${lumo ? '' : '<span class="mut small kb-h"><kbd>f</kbd> plein écran · <kbd>m</kbd> son</span>'}</div>${lp.cast ? castPanel() : ''}
        ${S.nowNext || lumo ? `<div class="pl-nn">${NB}<span><small class="mut">En cours</small><b>${pr ? esc(pr.title) : '—'}</b></span><span><small class="mut">Ensuite</small><b>${nx ? `${hm(nx.start)} · ${esc(nx.title)}` : '—'}</b></span></div>` : ''}`}
      ${lumo ? '' : `<p class="pl-try">${NB} <button class="wl lk" data-act="trylumo">Voir le lecteur aux commandes Lumo</button></p>`}</section>`;
  }
  const trackBtns = () => `<span class="tm"><button class="wb out sm" data-act="tracks:audio" aria-haspopup="true">Audio et sous-titres</button><button class="wb out sm" data-act="tracks:quality" aria-haspopup="true">Qualité</button>
    <button class="wb out sm" data-act="pip">${lp.pip ? 'Revenir dans la page' : 'Fenêtre flottante'}</button></span>`;
  function lumoChrome(ch, pr) {
    const pct = pr ? ((Date.now() - pr.start) / (pr.end - pr.start)) * 100 : 0;
    return `<div class="lc" data-lc><div class="lc-top"><span class="live-b">EN DIRECT</span><b>${esc(ch.number)} · ${esc(ch.name)}</b></div>
      <div class="lc-bot"><div class="lc-prog"><i style="width:${pct}%"></i></div><div class="lc-row">
        <button data-act="lcplay" aria-label="Lecture ou pause (espace)">${lp.paused ? '▶' : '❚❚'}</button><button data-act="zap:-1" aria-label="Chaîne précédente (Page précédente)">⏮</button><button data-act="zap:1" aria-label="Chaîne suivante (Page suivante)">⏭</button>
        <button data-act="lcmute" aria-label="Son (m)">${lp.muted ? '🔇' : '🔊'}</button><input type="range" min="0" max="100" value="${lp.muted ? 0 : lp.vol}" class="lc-vol" aria-label="Volume">
        <span class="mono small">${pr ? `${hm(pr.start)} – ${hm(pr.end)}` : ''}</span><span class="grow"></span>
        <button data-act="tracks:audio" aria-label="Audio et sous-titres (c)">CC</button><button data-act="tracks:quality" aria-label="Qualité">HD</button><button data-act="pip" aria-label="Fenêtre flottante (p)">⧉</button><button data-act="keys" aria-label="Raccourcis (?)">?</button><button data-act="full" aria-label="Plein écran (f)">⛶</button></div></div></div>`;
  }
  ACTS.trylumo = () => PROTO.setState('lumoPlayer', true);
  function attach(el) {
    const v = el.querySelector('.pl-v'); if (!v) return;
    const ch = W.byId[WEB.ctx.q.get('play')]; const pr = nowOf(ch);
    MEDIA.attach(v, { hue: ch.hue, seed: ch.number, label: ch.name, sub: pr ? pr.title : '', frozen: () => lp.paused });
    v.play().catch(() => {});
    v.addEventListener('pause', () => { if (!S.lumoPlayer) lp.paused = true; });
    v.addEventListener('play', () => { lp.paused = false; });
    const box = el.querySelector('.pl');
    if (S.lumoPlayer) { const show = () => { box.classList.add('ui'); clearTimeout(lp.hideT); lp.hideT = setTimeout(() => box.classList.remove('ui'), 3000); }; box.addEventListener('mousemove', show); show(); }
    const r = el.querySelector('.lc-vol'); if (r) r.addEventListener('input', () => { lp.vol = +r.value; lp.muted = lp.vol === 0; });
  }
  const rerenderPlayer = () => { keep = true; WEB.render(); };
  let keep = false;
  ACTS.lcplay = () => { lp.paused = !lp.paused; const b = document.querySelector('[data-act="lcplay"]'); if (b) b.textContent = lp.paused ? '▶' : '❚❚'; flash(lp.paused ? '❚❚' : '▶'); };
  ACTS.lcmute = () => { lp.muted = !lp.muted; const b = document.querySelector('[data-act="lcmute"]'); if (b) b.textContent = lp.muted ? '🔇' : '🔊'; const r = document.querySelector('.lc-vol'); if (r) r.value = lp.muted ? 0 : lp.vol; flash(lp.muted ? 'Son coupé' : `Volume ${lp.vol} %`); };
  ACTS.full = () => {
    const vv = document.querySelector('.vpl'); if (vv) { vv.classList.toggle('full'); return; } lp.full = !lp.full; rerenderPlayer(); if (lp.full) WEB.toast('Plein écran (simulé dans le cadre) · Échap pour sortir'); };
  ACTS.zap = (d) => {
    const list = listOf(WEB.ctx); const ch = W.byId[WEB.ctx.q.get('play')]; let i = list.indexOf(ch); if (i < 0) i = 0;
    const n = list[(i + +d + list.length) % list.length]; WEB.go(href(WEB.ctx, { play: n.id }), { replace: true, keepScroll: true });
  };
  ACTS.keys = () => WEB.toast('<b>Raccourcis</b> · espace lecture/pause · m son · ↑ ↓ volume · Page préc./suiv. chaîne · c sous-titres · p fenêtre flottante · f plein écran · Échap sortir');
  function flash(t) { const pl = document.querySelector('.pl .pl-box'); if (!pl) return; let f = pl.querySelector('.flash'); if (!f) { pl.insertAdjacentHTML('beforeend', '<span class="flash"></span>'); f = pl.querySelector('.flash'); } f.textContent = t; f.classList.remove('in'); void f.offsetWidth; f.classList.add('in'); }

  // Tracks and quality menus
  ACTS.tracks = (kind, btn) => {
    const open = document.querySelector('.tpop'); if (open) { const same = open.dataset.k === kind; open.remove(); if (same) return; }
    const t = lp.tracks; const opt = (k, v) => `<button role="menuitemradio" aria-checked="${t[k] === v}" data-act="trk:${k}:${v}">${t[k] === v ? '✓ ' : ''}${v}</button>`;
    const html = kind === 'audio'
      ? `<fieldset><legend>Audio</legend>${['Français', 'Anglais'].map((v) => opt('audio', v)).join('')}</fieldset><fieldset><legend>Sous-titres</legend>${['Désactivés', 'Français'].map((v) => opt('subs', v)).join('')}</fieldset><p class="mut small">« Désactivés » ne retire pas des sous-titres incrustés dans l'image.</p><p class="mut small">Une langue choisie ici devient votre préférence sur ce navigateur, pour ce compte.</p>`
      : `<fieldset><legend>Qualité</legend>${['Automatique', '1080p', '720p', '480p'].map((v) => opt('quality', v)).join('')}</fieldset><p class="mut small">Un choix manuel vaut pour cette lecture uniquement ; le contenu suivant repart en Automatique.</p>`;
    const host = document.querySelector('.pl, .vpl');
    host.insertAdjacentHTML('beforeend', `<div class="tpop" data-k="${kind}" role="menu">${html}</div>`);
    const r = btn.getBoundingClientRect(); const hr = host.getBoundingClientRect(); const sc = hr.width / host.offsetWidth;
    const p = host.querySelector('.tpop'); p.style.left = `${Math.min((r.left - hr.left) / sc, host.offsetWidth - 330)}px`; p.style.top = `${(r.bottom - hr.top) / sc + 6}px`;
    if (S.lumoPlayer) { p.style.top = 'auto'; p.style.bottom = '70px'; }
  };
  ACTS.trk = (a) => {
    const [k, v] = a.split(':'); const p = document.querySelector('.tpop');
    p.innerHTML = '<p class="small"><span class="spin-w"></span> Changement en cours…</p>';
    setTimeout(() => {
      if (S.switchFails) { p.innerHTML = '<p class="small err-t">Ce changement n\'a pas pu être appliqué. La sélection précédente est conservée.</p>'; setTimeout(() => p.remove(), 2200); return; }
      lp.tracks[k] = v; p.remove(); WEB.toast(`${{ audio: 'Audio', subs: 'Sous-titres', quality: 'Qualité' }[k]} : ${v}`);
    }, 600);
  };

  // Picture in picture (simulated inside the frame) and cast
  ACTS.pip = () => {
    document.querySelector('.tpop')?.remove();
    if (document.querySelector('.vpl')) { WEB.toast('Fenêtre flottante : la vidéo continue dans un coin de l\'écran, comme dans le Direct.'); return; }
    if (S.pipRefused && !lp.pip) { WEB.toast('Le navigateur a refusé d\'ouvrir la fenêtre flottante. Réessayez une fois l\'image affichée.'); return; }
    lp.pip = !lp.pip; rerenderPlayer(); pipWindow();
  };
  function pipWindow() {
    document.querySelector('.pipw')?.remove();
    if (!lp.pip) return;
    const ch = W.byId[WEB.ctx.q.get('play')] || W.chans()[0];
    document.querySelector('.br').insertAdjacentHTML('beforeend', `<div class="pipw"><video autoplay muted playsinline></video><div class="pipw-b"><span>${esc(ch.name)}</span><button data-pipback>⤶</button><button data-pipclose>✕</button></div></div>`);
    const w = document.querySelector('.pipw');
    MEDIA.attach(w.querySelector('video'), { hue: ch.hue, seed: ch.number, label: ch.name });
    w.querySelector('video').play().catch(() => {});
    w.querySelector('[data-pipback]').onclick = () => { lp.pip = false; w.remove(); if (WEB.ctx.q.get('play')) rerenderPlayer(); };
    w.querySelector('[data-pipclose]').onclick = () => { lp.pip = false; w.remove(); if (WEB.ctx.q.get('play')) rerenderPlayer(); };
  }
  ACTS.cast = () => {
    if (document.querySelector('.vpl')) { WEB.toast('Diffusion : même panneau que dans le Direct, avec ±10 s qui servent vraiment ici.'); return; }
    if (lp.cast) return;
    const host = document.querySelector('.pl'); document.querySelector('.tpop')?.remove();
    host.insertAdjacentHTML('beforeend', '<div class="tpop cast-pop" role="dialog"><p class="small mut">Appareils trouvés sur ce réseau</p><button data-act="caston:Salon">▭ Salon <small class="mut">Chromecast</small></button><button data-act="caston:Chambre">▭ Chambre <small class="mut">Chromecast</small></button></div>');
    const b = host.querySelector('[data-act="cast"]'); const r = b.getBoundingClientRect(); const hr = host.getBoundingClientRect(); const sc = hr.width / host.offsetWidth;
    const p = host.querySelector('.cast-pop'); p.style.left = `${(r.left - hr.left) / sc}px`; p.style.top = `${(r.bottom - hr.top) / sc + 6}px`;
  };
  ACTS.caston = (d) => {
    const p = document.querySelector('.cast-pop'); p.innerHTML = `<p class="small"><span class="spin-w"></span> Envoi vers ${d}…</p>`;
    setTimeout(() => {
      p.remove();
      if (S.castRefused) { WEB.toast('Ce flux ne peut pas être envoyé sur ce Chromecast. La lecture continue ici.'); return; }
      lp.cast = d; rerenderPlayer();
    }, 900);
  };
  const castPanel = () => `<div class="castp" aria-label="Télécommande de ${lp.cast}"><b>En diffusion sur ${lp.cast}</b><button class="wb out sm" data-act="cseek:-10">Reculer de 10 s</button><button class="wb out sm" data-act="cpp">${lp.castPaused ? 'Lecture' : 'Pause'}</button><button class="wb out sm" data-act="cseek:10">Avancer de 10 s</button>
    <label class="small">Volume <input type="range" min="0" max="100" value="${lp.vol}"></label><button class="wb sec sm" data-act="cstop">Arrêter la diffusion</button></div>`;
  ACTS.cpp = () => { lp.castPaused = !lp.castPaused; rerenderPlayer(); };
  ACTS.cseek = (s) => WEB.toast(`${+s > 0 ? 'Avance' : 'Recul'} de 10 s sur ${lp.cast}`);
  ACTS.cstop = () => { lp.cast = null; lp.castPaused = false; rerenderPlayer(); WEB.toast('La diffusion est arrêtée.'); };

  // Keyboard: f and m today; the full set with the proposed player.
  document.addEventListener('keydown', (e) => {
    if (!WEB.ctx || !/\/channels$/.test(WEB.ctx.path) || !WEB.ctx.q.get('play')) return;
    if (/INPUT|TEXTAREA|SELECT/.test(e.target.tagName) || (e.target.closest && e.target.closest('.proto-bar'))) return;
    const k = e.key; const lumo = S.lumoPlayer;
    if (k === 'f') { e.preventDefault(); ACTS.full(); return; }
    if (k === 'm') { e.preventDefault(); if (lumo) ACTS.lcmute(); else { const v = document.querySelector('.pl-v'); if (v) { lp.muted = !lp.muted; flash(lp.muted ? 'Son coupé' : 'Son'); } } return; }
    if (!lumo) return;
    if (k === ' ' || k === 'k') { e.preventDefault(); ACTS.lcplay(); }
    if (k === 'PageDown') { e.preventDefault(); ACTS.zap(1); }
    if (k === 'PageUp') { e.preventDefault(); ACTS.zap(-1); }
    if (k === 'ArrowUp' || k === 'ArrowDown') { e.preventDefault(); lp.vol = Math.max(0, Math.min(100, lp.vol + (k === 'ArrowUp' ? 10 : -10))); lp.muted = false; const r = document.querySelector('.lc-vol'); if (r) r.value = lp.vol; flash(`Volume ${lp.vol} %`); }
    if (k === 'c') { lp.tracks.subs = lp.tracks.subs === 'Désactivés' ? 'Français' : 'Désactivés'; flash(`Sous-titres : ${lp.tracks.subs}`); }
    if (k === 'p') ACTS.pip();
    if (k === '?') ACTS.keys();
  });
  const prevEsc = ACTS.escape;
  ACTS.escape = () => {
    if (document.querySelector('.tpop')) { document.querySelector('.tpop').remove(); return; }
    if (document.querySelector('.st-pop')) { document.querySelectorAll('.st-pop').forEach((x) => x.remove()); return; }
    if (lp.full) { ACTS.full(); return; }
    if (WEB.ctx && WEB.ctx.q.get('prog')) { ACTS.sheetclose(); return; }
    if (prevEsc) prevEsc();
  };
  document.addEventListener('click', (e) => {
    if (!e.target.closest('.tpop, [data-act^="tracks"], [data-act="cast"], .st-w')) { document.querySelectorAll('.tpop, .st-pop').forEach((x) => x.remove()); }
  });

  W.page('/fr/app/sources/:id/channels', {
    title: 'Chaînes',
    render,
    after(el, c) {
      attach(el);
      if (el.querySelector('.grid-w')) scrollGuideToNow(el);
      if (keep) keep = false;
      else if (c.q.get('play') && !lp.pip) { const pl = el.querySelector('.pl'); const mn = el.querySelector('.mn'); if (pl && mn && !c.hash) mn.scrollTop = Math.max(0, pl.offsetTop - 20); }
      if (!c.q.get('play')) { lp.cast = null; lp.full = false; }
      pipWindow();
    },
    notes: (c) => {
      const view = c.q.get('view') === 'guide' || (!c.q.get('view') && viewMemory === 'guide') ? 'guide' : 'channels';
      const n = [
        'Tout l\'état est dans l\'adresse (vue, catégorie, recherche, page, jour, chaîne lue, programme ouvert) : un lien copié rouvre exactement la même page, et le bouton Retour du navigateur défait chaque clic.',
        'Onglets Chaînes · Films · Séries de la source, puis Chaînes | Guide. Sans ?view=, la page rouvre la dernière vue utilisée sur ce navigateur.',
        'Catégories à gauche avec leur nombre, recherche par nom (« Chercher »), 50 chaînes par page.',
      ];
      if (view === 'channels') n.push('Liste : numéro, logo, nom, programme en cours « · Jusqu\'à hh:mm », HD, étoile. Avec des groupes de favoris (état « Groupes de favoris »), l\'étoile ouvre « Ajouter à « … » ».');
      else n.push('Guide : un jour à la fois (Aujourd\'hui + 6 jours), 128 px par heure, « Maintenant », « Voir les chaînes ». Un trou dit « Aucun programme disponible sur ce créneau » ; un guide qui ne répond pas n\'est jamais présenté comme vide.', 'Un programme ouvre sa fiche dans un panneau à droite (Échap ferme) ; « Regarder en direct » seulement s\'il est à l\'antenne.', NEW('le trait « maintenant » sur la grille, et les programmes passés grisés.'));
      if (c.q.get('play')) {
        n.push('Lecteur au-dessus de la liste : le lecteur du navigateur et, dessous, Audio et sous-titres, Qualité, Fenêtre flottante, Diffuser sur un appareil. Clavier : f plein écran, m son.',
          'Refus (états du groupe Lecture) : « La lecture n\'a pas pu démarrer », la raison, et le rappel que les applications Android n\'ont pas cette limite.');
        n.push(NEW(S.lumoPlayer ? 'le lecteur aux commandes Lumo : barre qui se cache après 3 s, EN DIRECT, progression du programme, chaîne précédente / suivante, volume, CC, qualité, fenêtre flottante, plein écran ; clavier complet (espace, m, ↑ ↓, Page préc./suiv., c, p, f, ?) ; « En cours / Ensuite » sous l\'image.' : 'un lecteur aux commandes Lumo plutôt que celles du navigateur (lien sous le lecteur, ou état « Lecteur proposé »).'));
      }
      return n;
    },
  });

  window.WEB_STATES.push(
    { id: 'lumoPlayer', label: 'Lecteur proposé (commandes Lumo)', group: 'Lecture' },
    { id: 'nowNext', label: 'En cours / Ensuite sous le lecteur', group: 'Lecture' },
    { id: 'mixedContent', label: 'Refus : flux en http', group: 'Lecture' },
    { id: 'blocked', label: 'Refus : fournisseur bloque le navigateur', group: 'Lecture' },
    { id: 'unplayable', label: 'Refus : flux indécodable', group: 'Lecture' },
    { id: 'unsupported', label: 'Refus : type de flux non pris en charge', group: 'Lecture' },
    { id: 'noAudio', label: 'Image sans son (Dolby Digital)', group: 'Lecture' },
    { id: 'sourceDeleted', label: 'Source supprimée pendant la lecture', group: 'Lecture' },
    { id: 'switchFails', label: 'Changement de piste refusé', group: 'Lecture' },
    { id: 'pipRefused', label: 'Fenêtre flottante refusée', group: 'Lecture' },
    { id: 'castRefused', label: 'Chromecast refuse le flux', group: 'Lecture' },
    { id: 'noCast', label: 'Pas de diffusion possible', group: 'Lecture' },
    { id: 'favGroups', label: 'Groupes de favoris', group: 'Direct' },
    { id: 'nowBars', label: 'Barre de progression dans la liste', group: 'Direct' },
    { id: 'guideError', label: 'Le guide ne répond pas', group: 'Direct' },
    { id: 'noGuideSource', label: 'Source sans guide', group: 'Direct' },
    { id: 'epgFailed', label: 'Dernier import du guide échoué', group: 'Direct' },
    { id: 'listFailed', label: 'La liste ne répond pas', group: 'Direct' },
    { id: 'notReady', label: 'Pas encore de catalogue', group: 'Direct' },
  );
  const prevOn = window.WEB_ONSTATE;
  window.WEB_ONSTATE = (state, changed) => {
    prevOn(state, changed);
    if (!changed) { viewMemory = 'channels'; Object.assign(lp, { pip: false, cast: null, full: false, paused: false }); document.querySelector('.pipw')?.remove(); }
  };
})();
