/*
 * Lumo prototype — web, step 2: the application shell (/fr/app), the source switcher and
 * its states, the home page, and /fr/activate.
 *
 * Faithful to apps/web/src/app/[locale]/app/layout.tsx, SourceSwitcher, SourceNotice,
 * ContinueRail, ChannelRail and the activate page; wording from messages/fr.json (App,
 * Activate, Errors). Later steps add their pages through WEBAPP.page(). Proposals are marked.
 */
(function () {
  'use strict';

  const D = window.LUMO; const A = window.ART; const S = PROTO.state; const { ACTS } = WEB;
  const esc = A.esc;
  const NEW = (t) => `<b style="color:var(--violet)">Proposition :</b> ${t}`;
  const NB = '<span class="new-b">proposition</span>';
  const byId = {}; [...D.films, ...D.series, ...D.channels].forEach((x) => { byId[x.id] = x; });
  const nf = (n) => n.toLocaleString('fr-FR');
  const hm = (t) => new Date(t).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  const dur = (m) => (m >= 60 ? `${Math.floor(m / 60)} h ${String(Math.round(m % 60)).padStart(2, '0')}` : `${Math.round(m)} min`);

  const fresh = () => ({ activeId: 'src1', cw: D.continueWatching.slice(), favs: D.favoriteChannels.slice(), recent: D.recentChannels.slice(), removed: null, menu: false, drawer: false, devices: 3, added: [], deleted: new Set(), st: {} });
  let app = fresh();
  const session = () => window.SITE.session;

  // ---- Sources --------------------------------------------------------------------------------
  function sources() {
    if (S.noSource) return [];
    return [...(S.multiSource ? D.sources : D.sources.slice(0, 1)), ...app.added].filter((s) => !app.deleted.has(s.id));
  }
  const active = () => (S.needsChoice && S.multiSource ? null : sources().find((s) => s.id === app.activeId) || null);
  const statusOf = (s) => { const x = app.st[s.id]; if (x === 'sync' || (s.id === 'src1' && S.syncing)) return ['sync', 'Synchronisation…']; if (x === 'err' || (s.id === 'src1' && S.sourceError && x !== 'ok')) return ['err', 'Erreur']; return ['', 'Prête']; };
  const hasVod = () => { const a = active(); return a && a.counts.films > 0; };
  const chans = () => { const a = active(); return !a ? [] : a.id === 'src1' ? D.channels : D.channels.slice(0, a.counts.channels); };
  const base = () => `/fr/app/sources/${(active() || { id: 'src1' }).id}`;

  function switcher() {
    const list = sources();
    if (S.sourcesUnavailable) return '<div class="sw"><p class="cap">Source active</p><p class="mut small">Sources indisponibles pour le moment</p></div>';
    if (!list.length) return '<div class="sw"><p class="cap">Source active</p><p class="small">Aucune source pour l\'instant</p><a class="wl small" href="/fr/app/sources/new">Ajouter ma première source</a></div>';
    const a = active();
    if (list.length === 1) {
      const [k] = statusOf(list[0]);
      return `<div class="sw"><p class="cap">Source active</p><p class="sw-one"><span class="dot ${k}"></span>${esc(list[0].name)}</p></div>`;
    }
    return `<div class="sw"><p class="cap">Source active</p><button class="sw-btn${a ? '' : ' choose'}" data-act="swopen" aria-expanded="${app.menu}">${a ? `<span class="dot ${statusOf(a)[0]}"></span>${esc(a.name)}` : 'Choisir une source'}<span class="chev">▾</span></button>
      ${!a && !app.menu ? '<p class="mut small" style="margin:6px 0 0">Votre compte a plusieurs sources. Choisissez celle que vous parcourez sur cet appareil.</p>' : ''}
      ${app.menu ? `<div class="sw-pop" role="menu" aria-label="Changer de source">${list.map((s) => { const [k, l] = statusOf(s); return `<button class="sw-it" data-act="usesrc:${s.id}" role="menuitemradio" aria-checked="${a && a.id === s.id}"><span class="grow">${esc(s.name)}<small class="${k}">${l} · ${nf(s.counts.channels)} chaînes${s.counts.films ? `, ${nf(s.counts.films + s.counts.series)} films et séries` : ''}</small></span>${a && a.id === s.id ? '<span class="ok">✓</span>' : ''}</button>`; }).join('')}
        <p class="mut small sw-note">Ce choix ne vaut que pour cet appareil.</p><a class="wl small" href="/fr/app/sources">Mes sources</a></div>` : ''}</div>`;
  }
  ACTS.swopen = () => { app.menu = !app.menu; WEB.render(); };
  ACTS.usesrc = (id) => {
    app.menu = false; if (S.needsChoice) PROTO.setState('needsChoice', false);
    const was = app.activeId; app.activeId = id; WEB.render();
    if (was !== id || S.needsChoice === false) WEB.toast(`Source active : ${esc(D.sources.find((s) => s.id === id).name)}`);
  };
  ACTS.escape = () => { if (app.menu || app.drawer) { app.menu = false; app.drawer = false; WEB.render(); } };

  // ---- Shell ---------------------------------------------------------------------------------
  function nav(cur) {
    const a = active(); const it = (href, label, on, extra = '') => `<a class="nv${on ? ' on' : ''}" href="${href}" ${on ? 'aria-current="page"' : ''}>${label}${extra}</a>`;
    const p = cur.path;
    return `<nav aria-label="Navigation principale" class="nv-g">
        ${it('/fr/app', 'Accueil', p === '/fr/app')}${it('/fr/app/search', 'Recherche', p.startsWith('/fr/app/search'), '<kbd class="kb">/</kbd>')}
        ${a ? `${it(`${base()}/channels`, 'Direct', /\/channels/.test(p))}${hasVod() ? `${it(`${base()}/vod`, 'Films', /\/vod/.test(p))}${it(`${base()}/series`, 'Séries', /\/series/.test(p))}` : ''}` : ''}
        ${it('/fr/app/favorites', 'Ma bibliothèque', p.startsWith('/fr/app/favorites'))}${it('/fr/app/watchlist', 'Ma liste', p.startsWith('/fr/app/watchlist'))}</nav>
      <hr><nav aria-label="Compte et sources" class="nv-g">
        ${it('/fr/app/sources', 'Sources', /^\/fr\/app\/sources(\/new|\/[^/]+)?$/.test(p) || p === '/fr/app/sources', S.sourceError ? '<span class="nv-bad" title="Une source est en erreur">!</span>' : '')}
        ${it('/fr/app/settings', 'Réglages', p.startsWith('/fr/app/settings'))}
        ${it('/fr/activate', 'Activer une TV', false, NB)}
        ${S.admin ? it('/fr/app/admin', 'Administration', p.startsWith('/fr/app/admin')) : ''}</nav>`;
  }
  function account() {
    const s = session();
    return `<div class="acc"><span class="orb">${esc((s.name || s.email || '?')[0].toUpperCase())}</span><div class="grow"><b>${esc(s.name || s.email.split('@')[0])}</b><small>${esc(s.email)}</small>
      <a class="wl small" href="/fr/app/settings/account?confirm=signout#signout">Se déconnecter</a></div></div>`;
  }
  function notice() {
    const a = active(); if (!a || a.id !== 'src1') return '';
    if (S.syncing) return `<div class="sn"><span class="spin-w"></span><div class="grow"><b>Synchronisation de ${esc(a.name)} en cours</b><p>Lecture du catalogue de films · ${nf(app.syncN || 41200)} sur 146 550. Le catalogue déjà importé reste consultable pendant la mise à jour.</p></div><a class="wb out sm" href="/fr/app/sources/${a.id}">Suivre la synchronisation</a></div>`;
    if (S.sourceError) return `<div class="sn err"><span class="ic">!</span><div class="grow"><b>${esc(a.name)} n'a pas pu être synchronisée</b><p>Le dernier catalogue importé reste consultable. Ce catalogue peut être ancien.</p></div><a class="wb out sm" href="/fr/app/sources/${a.id}">Corriger ou réessayer</a></div>`;
    return '';
  }
  function shell(cur, body, o = {}) {
    if (!session().email) { setTimeout(() => WEB.go(`/fr/login?next=${encodeURIComponent(cur.url)}`, { replace: true }), 0); return ''; }
    if (S.offline && !o.static) body = '<div class="w-empty"><h2>Données indisponibles</h2><p class="mut">Le service ne répond pas pour le moment. Réessayez dans un instant.</p><button class="wb sec" data-act="reload">Réessayer</button></div>';
    const a = active();
    return `<div class="ap${app.drawer ? ' drawer' : ''}">
      <aside class="side"><div class="side-top"><a class="wm" href="/fr/app">lum<i></i></a>
        <button class="m-src" data-act="drawer" aria-label="Menu">${a ? `<span class="dot ${statusOf(a)[0]}"></span>${esc(a.name)}` : 'Menu'} ☰</button></div>
        <div class="side-body">${switcher()}${nav(cur)}<div class="grow"></div>${account()}</div></aside>
      <main id="main" class="mn">${o.noNotice ? '' : notice()}${body}</main></div>`;
  }
  ACTS.drawer = () => { app.drawer = !app.drawer; WEB.render(); };
  ACTS.reload = () => { PROTO.setState('offline', false); };

  /** A page of the app: WEBAPP.page('/fr/app/x', { title, render(ctx) -> body, notes }). */
  function page(pat, def) {
    const i = window.WEB_ROUTES.findIndex((r) => r[0] === pat);
    const entry = [pat, { theme: 'dark', title: def.title, after: (el, c) => { app.drawer = false; if (def.after) def.after(el, c); }, notes: def.notes, render: (c) => shell(c, def.render(c), def) }];
    if (i >= 0) window.WEB_ROUTES[i] = entry; else window.WEB_ROUTES.push(entry);
  }
  window.WEB_ROUTES = window.WEB_ROUTES || [];
  const soon = (step, what) => `<div class="w-empty"><h2>Arrive à l'étape ${step}</h2><p class="mut">${what}</p></div>`;

  // ---- Home ---------------------------------------------------------------------------------
  function cwCard(c, i) {
    const it = c.item; const ep = c.episode; const total = ep ? ep.duration : it.duration;
    const pct = Math.min(98, Math.round((c.positionMin / total) * 100));
    const gone = S.cwGone && i === 1;
    const href = it.kind === 'film' ? `${base()}/vod/${it.id}` : `${base()}/series/${it.id}`;
    if (gone) return `<div class="cw gone"><div class="po"><div class="ph-hatch">—</div></div><b>Contenu indisponible</b><small class="mut">Ce contenu n'est plus dans le catalogue de cette source. Sa progression est conservée.</small><button class="wl small lk" data-act="cwrm:${i}">Retirer de Continuer</button></div>`;
    return `<div class="cw"><a class="po" href="${href}?play=1" aria-label="Reprendre ${esc(it.title)}">${A.poster(it, { noBadge: true })}<span class="pl">▶</span><span class="bar"><i style="width:${pct}%"></i></span></a>
      <b>${esc(it.title)}</b><small class="mut">${ep ? `S${ep.season} E${ep.number} · ` : ''}reste ${dur(Math.max(1, total - c.positionMin))}</small>
      <span class="lks"><a class="wl small" href="${href}">Voir la fiche</a><button class="wl small lk" data-act="cwrm:${i}" aria-label="Retirer ${esc(it.title)} de Continuer">Retirer de Continuer</button></span></div>`;
  }
  ACTS.cwrm = (i) => {
    const [r] = app.cw.splice(+i, 1); app.removed = { r, i: +i };
    WEB.render();
    WEB.toast(`Retiré de Continuer. La progression est conservée et reste disponible depuis la fiche. <button class="wl undo" data-undo>Annuler</button>${NB}`);
    const t = document.querySelector('.w-toast'); t.style.pointerEvents = 'auto';
    t.querySelector('[data-undo]').onclick = () => { app.cw.splice(app.removed.i, 0, app.removed.r); app.removed = null; t.classList.remove('is-in'); WEB.render(); };
    setTimeout(() => { t.style.pointerEvents = ''; }, 2800);
  };
  function chip(c) {
    const p = D.nowOn(c); const pct = p ? Math.round(((Date.now() - p.start) / (p.end - p.start)) * 100) : 0;
    return `<a class="chp" href="${base()}/channels?play=${c.id}">${A.logo(c)}<span class="grow"><b>${esc(c.name)}</b><small class="mut">${p ? `${esc(p.title)} · Jusqu'à ${hm(p.end)}` : 'Pas de programme annoncé'}</small>${p ? `<span class="bar thin"><i style="width:${pct}%"></i></span>` : ''}</span></a>`;
  }
  const rail = (title, inner, links = '', fail) => `<section class="rl"><div class="rl-h"><h2>${title}</h2><span class="grow"></span>${links}</div>
    ${fail ? `<div class="rl-fail"><span>Impossible de charger cette section pour le moment.</span><button class="wb sec sm" data-act="railretry">Réessayer</button></div>` : `<div class="rl-x">${inner}</div>`}</section>`;
  ACTS.railretry = () => PROTO.setState('railFailed', false);
  function home(c) {
    const a = active();
    if (!sources().length && !S.sourcesUnavailable) return `<h1>Accueil</h1><div class="w-empty big"><h2>Ajoutez votre première source</h2><p class="mut">Une playlist M3U ou un compte Xtream Codes : Lumo vérifie tout avant d'enregistrer.</p><a class="wb pri" href="/fr/app/sources/new">Ajouter une source</a></div>`;
    if (!a) return '<h1>Accueil</h1><div class="w-empty big"><h2>Choisissez une source</h2><p class="mut">L\'accueil suit une source à la fois. Choisissez celle à parcourir dans le menu, sous « Source active ».</p></div>';
    const ch = chans(); const favs = app.favs.filter((x) => ch.includes(x)); const rec = app.recent.filter((x) => ch.includes(x));
    const cw = hasVod() && !S.emptyHome ? app.cw : [];
    if (S.emptyHome || (!cw.length && !favs.length && !rec.length)) {
      return `<h1>Accueil</h1><p class="mut sub">Source active : ${esc(a.name)}</p><div class="w-empty dashed"><h2>Rien à reprendre pour l'instant</h2><p class="mut">Vos lectures en cours, vos chaînes favorites et récentes apparaîtront ici. En attendant, explorez les catalogues de cette source.</p>
        <nav class="row" aria-label="Catalogues de la source"><a class="wb sec" href="${base()}/channels">Direct</a>${hasVod() ? `<a class="wb sec" href="${base()}/vod">Films</a><a class="wb sec" href="${base()}/series">Séries</a>` : ''}</nav></div>`;
    }
    return `<h1>Accueil</h1><p class="mut sub">Source active : ${esc(a.name)}</p>
      ${cw.length ? rail('Continuer', cw.slice(0, 12).map(cwCard).join(''), '', S.railFailed) : ''}
      ${favs.length ? rail('Favoris', `<div class="chp-grid">${favs.slice(0, 12).map(chip).join('')}</div>`, '<a class="wl small" href="/fr/app/favorites">Voir tous les favoris</a>') : ''}
      ${rail('Direct', `<div class="chp-grid">${(rec.length ? rec : ch.slice(0, 6)).slice(0, 12).map(chip).join('')}</div>`, `<a class="wl small" href="${base()}/channels">Toutes les chaînes</a><a class="wl small" href="${base()}/channels?view=guide">Guide TV</a>`)}`;
  }
  page('/fr/app', { title: 'Accueil', render: home, notes: () => [
    'Barre latérale de 250 px : logo, « Source active », navigation principale (Accueil, Recherche, Direct, Films, Séries — ces trois-là seulement avec une source —, Ma bibliothèque, Ma liste), puis Sources et Réglages, la carte du compte en bas.',
    'Accueil d\'une source à la fois : Continuer (affiches avec progression), Favoris, Direct (chaînes récentes), 12 éléments au plus par rangée.',
    'Une rangée qui échoue affiche son message et « Réessayer » sans casser les autres (état « Une rangée échoue »).',
    'États sans source, plusieurs sources sans choix (« Choisissez une source »), rien à reprendre.',
    NEW('« Retirer » se rattrape avec « Annuler » dans le message ; la progression d\'un favori en cours se lit sur une barre fine.'),
    NEW('« Activer une TV » dans la barre latérale, la touche / pour la recherche, et sous 720 px une barre en haut avec la source et un menu ☰ au lieu de la barre latérale empilée.'),
  ] });

  // Placeholders for the pages of later steps (the sidebar links lead somewhere real).
  [['/fr/app/search', 'Recherche', 4, 'Recherche avec filtres Tous · Chaînes · Films · Séries.'],
    ['/fr/app/sources/:id/channels', 'Chaînes', 3, 'Liste par catégories, guide des programmes, lecteur.'],
    ['/fr/app/sources/:id/vod', 'Films', 4, 'Grille, catégories, recherche.'], ['/fr/app/sources/:id/vod/:fid', 'Film', 4, 'Fiche et lecteur.'],
    ['/fr/app/sources/:id/series', 'Séries', 4, 'Grille, catégories, recherche.'], ['/fr/app/sources/:id/series/:sid', 'Série', 4, 'Fiche, saisons, épisodes.'],
    ['/fr/app/favorites', 'Favoris', 5, 'Favoris en groupes.'], ['/fr/app/watchlist', 'Ma liste', 5, 'Films et séries gardés pour plus tard.'],
    ['/fr/app/sources', 'Sources', 5, 'Liste des sources, ajout, fiche avec l\'import étape par étape.'], ['/fr/app/sources/new', 'Ajouter une source', 5, 'M3U ou Xtream Codes.'], ['/fr/app/sources/:id', 'Source', 5, 'Import, correction, gestion.'],
    ['/fr/app/settings', 'Réglages', 6, 'Compte et appareils, lecture, application, aide.'], ['/fr/app/settings/:section', 'Réglages', 6, 'Compte et appareils, lecture, application, aide.'],
    ['/fr/app/admin', 'Administration', 6, 'Documents légaux, configuration, Google Play.'],
  ].forEach(([p, t, n, w]) => page(p, { title: t, render: (c) => {
    if (p === '/fr/app/settings/:section' && c.q.get('confirm') === 'logout') return logoutConfirm();
    return `<h1>${t}</h1>${soon(n, w)}`;
  } }));
  function logoutConfirm() {
    return `<h1>Réglages</h1><div class="w-box"><h2>Se déconnecter de ce navigateur ?</h2><p class="mut">Vos sources, favoris et positions restent sur le compte. Vos autres appareils restent connectés.</p>
      <div class="row"><button class="wb pri" data-act="signout">Se déconnecter</button><a class="wb out" href="/fr/app">Annuler</a></div><p class="mut small">Le reste des réglages arrive à l'étape 6.</p></div>`;
  }

  // ---- Activate -------------------------------------------------------------------------------
  const ALPHA = /[ABCDEFGHJKMNPQRSTUVWXYZ23456789]/;
  const act = { code: '', state: null, pending: false };
  const ERRS = {
    expired: ['Code expiré', 'Ce code a expiré. Votre téléviseur en affiche déjà un nouveau.'],
    notFound: ['Code inconnu', 'Ce code n\'existe pas. Vérifiez les huit caractères affichés sur votre téléviseur.'],
    used: ['Code déjà utilisé', 'Ce code a déjà été utilisé.'],
    rate: ['Trop de tentatives', 'Trop de tentatives. Patientez un instant avant de réessayer.'],
    limit: ['Activation impossible', 'Ce compte a atteint son nombre maximal d\'appareils.'],
  };
  function cells(code, err) {
    return `<div class="cells${err ? ' err' : ''}" aria-hidden="true">${Array.from({ length: 8 }, (_, i) => `${i === 4 ? '<span class="dash">–</span>' : ''}<span class="cell${i === code.length && !err ? ' cur' : ''}">${code[i] || ''}</span>`).join('')}</div>`;
  }
  function activate(c) {
    const s = session();
    if (c.q.get('code') && !act.code && !act.state) act.code = c.q.get('code').toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 8);
    const card = (inner) => `<div class="w-page act-pg"><main id="main" class="act-main"><div class="act-card"><a class="wm" href="/fr">lum<i></i></a>${inner}</div>
      <section class="act-help"><h2>Le code n'apparaît pas ?</h2><p class="mut">Ouvrez l'application Lumo TV sur votre téléviseur. Le code s'affiche sur le premier écran et se renouvelle tout seul lorsqu'il expire.</p></section></main></div>`;
    if (!s.email) {
      const next = `/fr/activate${act.code ? `?code=${act.code}` : ''}`;
      return card(`<h1>Entrez le code affiché sur votre télé</h1>${act.code ? cells(act.code) : ''}<div class="w-alert">Connectez-vous pour activer un téléviseur. Le code affiché sur votre télé sera conservé.</div><a class="wb pri full" href="/fr/login?next=${encodeURIComponent(next)}">Se connecter</a>`);
    }
    if (act.state === 'ok') {
      return card(`<div class="a-ic ok big">✓</div><h1>Télé associée</h1><p class="mut">Votre télé est maintenant reliée à votre compte. Vos chaînes s'y chargent — regardez l'écran. <span class="mock">[mock] données manquantes</span></p>
        <div class="act-dev">${NB}<span class="i">▭</span><span class="grow"><b>Téléviseur du salon</b><small class="mut">Android TV · associé à l'instant · ${app.devices} appareils sur le compte</small></span></div>
        <a class="wb pri full" href="/fr/app/settings/account">Gérer mes appareils</a><button class="wb out full" data-act="actagain" style="margin-top:10px">Activer un autre téléviseur</button>${NB}`);
    }
    if (act.state) {
      const [t, m] = ERRS[act.state];
      return card(`<h1>${t}</h1>${cells(act.code, true)}<div class="w-alert err" role="alert">${m}</div>${act.state === 'limit' ? `<a class="wb out full" href="/fr/app/settings/account" style="margin-bottom:10px">Gérer mes appareils</a>${NB}` : ''}<button class="wb pri full" data-act="actagain">Saisir le nouveau code</button>`);
    }
    return card(`<h1>Entrez le code affiché sur votre télé</h1><form data-form="actsubmit" class="act-form" novalidate><label for="f-code" class="sr">Code d'activation</label>
      <div class="cells-wrap">${cells(act.code)}<input id="f-code" class="code-in" value="${act.code}" maxlength="9" autocomplete="one-time-code" autocapitalize="characters" spellcheck="false" inputmode="text"></div>
      <p class="hint mut small">Huit caractères. Le tiret se place tout seul, et la casse n'a aucune importance.</p><p class="hint err small" hidden></p>
      <button class="wb pri full" type="submit" ${act.code.length === 8 ? '' : 'disabled'}>${act.pending ? '<span class="spin-w"></span> Activer' : 'Activer'}</button></form>
      <p class="mut small act-ex">Exemples : <code>AAAA-AAAA</code> inconnu, <code>EXPR-2345</code> expiré, <code>USED-2345</code> déjà utilisé.</p>`);
  }
  function activateAfter(el) {
    const i = el.querySelector('#f-code'); if (!i) return;
    i.focus(); i.setSelectionRange(i.value.length, i.value.length);
    const bad = el.querySelector('.hint.err');
    i.addEventListener('input', () => {
      const raw = i.value.toUpperCase().replace(/[^A-Z0-9]/g, '');
      const odd = [...raw].find((ch) => !ALPHA.test(ch));
      act.code = raw.slice(0, 8);
      i.value = act.code;
      el.querySelector('.cells').outerHTML = cells(act.code);
      bad.hidden = !odd; if (odd) bad.innerHTML = `« ${odd} » n'apparaît jamais dans un code : le téléviseur n'utilise ni I, L, O, ni 0 ou 1.${NB}`;
      el.querySelector('button[type="submit"]').disabled = act.code.length !== 8 || !!odd;
      if (act.code.length === 8 && !odd && S.autoSubmit) el.querySelector('form').requestSubmit();
    });
  }
  ACTS.actsubmit = (_, f) => {
    act.pending = true; WEB.render();
    setTimeout(() => {
      act.pending = false;
      const c = act.code;
      act.state = S.rateLimited ? 'rate' : S.deviceLimit ? 'limit' : c === 'AAAAAAAA' ? 'notFound' : c.startsWith('EXPR') ? 'expired' : c.startsWith('USED') ? 'used' : 'ok';
      if (act.state === 'ok') app.devices += 1;
      WEB.go('/fr/activate', { replace: true });
    }, 800);
  };
  ACTS.actagain = () => { act.code = ''; act.state = null; WEB.go('/fr/activate', { replace: true }); };
  window.WEB_ROUTES.push(['/fr/activate', { theme: 'dark', title: 'Activer un téléviseur', render: activate, after: activateAfter, notes: () => [
    'Page à part, sombre, carte centrée : 8 cases, le tiret après la 4e, un seul champ invisible par-dessus. Majuscules automatiques.',
    'Déconnecté : « Connectez-vous… », et le code est gardé à travers la connexion (lien ?code= du QR du téléviseur, essayez /fr/activate?code=ABCD2345 après vous être déconnecté).',
    'Erreurs : code inconnu, expiré, déjà utilisé, trop de tentatives, limite d\'appareils ; les cases restent rouges avec le code, puis « Saisir le nouveau code ».',
    'Succès : « Télé associée » ; le badge [mock] signale ce qui manque encore côté serveur.',
    NEW('un caractère impossible (I, L, O, 0, 1) signalé tout de suite ; le téléviseur associé et le nombre d\'appareils sur la page de succès ; « Gérer mes appareils » quand la limite est atteinte ; l\'envoi automatique à 8 caractères (état « Envoi automatique »).'),
  ] }]);

  // ---- Keyboard and states ---------------------------------------------------------------------
  document.addEventListener('keydown', (e) => {
    if (e.key === '/' && !/INPUT|TEXTAREA/.test(e.target.tagName) && WEB.ctx && WEB.ctx.path.startsWith('/fr/app') && !(e.target.closest && e.target.closest('.proto-bar'))) { e.preventDefault(); WEB.go('/fr/app/search'); }
  });
  let syncT = null;
  window.WEB_STATES = [
    { id: 'multiSource', label: 'Deux sources sur le compte', group: 'Source' },
    { id: 'needsChoice', label: 'Plusieurs sources, aucune choisie', group: 'Source' },
    { id: 'noSource', label: 'Aucune source', group: 'Source' },
    { id: 'syncing', label: 'Synchronisation en cours', group: 'Source' },
    { id: 'sourceError', label: 'La source n\'a pas pu être synchronisée', group: 'Source' },
    { id: 'sourcesUnavailable', label: 'Sources indisponibles', group: 'Source' },
    { id: 'emptyHome', label: 'Rien à reprendre (accueil vide)', group: 'Accueil' },
    { id: 'railFailed', label: 'Une rangée échoue', group: 'Accueil' },
    { id: 'cwGone', label: 'Un titre de Continuer a disparu', group: 'Accueil' },
    { id: 'deviceLimit', label: 'Limite d\'appareils atteinte', group: 'Activation' },
    { id: 'autoSubmit', label: 'Envoi automatique à 8 caractères', group: 'Activation' },
    { id: 'admin', label: 'Compte administrateur', group: 'Compte' },
  ];
  window.WEB_ONSTATE = (state, changed) => {
    if (!changed) { app = fresh(); act.code = ''; act.state = null; }
    if (changed === 'needsChoice' && state.needsChoice) PROTO.setState('multiSource', true);
    if (changed === 'multiSource' && !state.multiSource) app.activeId = 'src1';
    clearInterval(syncT);
    if (state.syncing) { app.syncN = 41200; syncT = setInterval(() => { app.syncN = Math.min(146550, app.syncN + 2650); const p = document.querySelector('.sn p'); if (p) p.textContent = `Lecture du catalogue de films · ${nf(app.syncN)} sur 146 550. Le catalogue déjà importé reste consultable pendant la mise à jour.`; }, 1000); }
    app.menu = false;
  };
  window.WEBAPP = { statusOf, page, app: () => app, active, sources, hasVod, chans, base, byId, esc, nf, hm, dur, NEW, NB, shell, soon };
})();
