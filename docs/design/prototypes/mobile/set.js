/*
 * Lumo prototype — Android phone, step 5: Réglages.
 *
 * Faithful to the phone's settings: Compte et appareils (the phone can disconnect other
 * devices, pair a TV, sign out, delete the account with its password), Mes sources (use,
 * refresh, rename, delete, automatic refresh, add), Lecture, Application (language),
 * Aide et informations. No premium screen: entitlements are computed by the server.
 * Proposals are marked.
 */
(function () {
  'use strict';

  const M = window.M;
  const { app, S, D, esc, nf, ACTS, SCREENS, NOTES, NEW } = M;

  const orig = { sources: D.sources.map((s) => ({ ...s })), devices: D.account.devices.map((d) => ({ ...d })) };
  const fresh = () => ({
    devices: orig.devices.map((d) => ({ ...d, current: d.id === 'd2' })),
    auto: { src1: true, src2: false }, refreshing: null, refreshedAt: {},
    prefs: { audio: 'Langue d\'origine', subs: false, subsLang: 'Français', autoNext: true, pip: true, data: true, lang: 'Système (français)' },
  });
  let st = fresh();
  M.prefs = st.prefs;
  window.M_RESET = () => { D.sources.splice(0, D.sources.length, ...orig.sources.map((s) => ({ ...s }))); st = fresh(); M.prefs = st.prefs; };

  const bar = (t) => `<div class="ph-bar"><button class="ph-icon" data-tap="back" aria-label="Retour">‹</button><div class="t">${t}</div></div>`;
  const row = (o) => `<button class="st-row${o.danger ? ' danger' : ''}" ${o.tap ? `data-tap="${o.tap}"` : 'disabled'}>${o.i ? `<span class="i">${o.i}</span>` : ''}<span class="grow">${o.label}${o.sub ? `<small>${o.sub}</small>` : ''}</span>${o.end || (o.tap && !o.noChev ? '<span class="chev">›</span>' : '')}</button>`;
  const tg = (on, dis) => `<span class="tg${on ? ' on' : ''}${dis ? ' dis' : ''}"></span>`;
  const group = (title, rows) => `${title ? `<p class="st-h">${title}</p>` : ''}<div class="st-group">${rows.join('')}</div>`;
  const visible = () => (S.multiSource ? D.sources : D.sources.slice(0, 1));
  const stateOf = (s) => (st.refreshing === s.id ? ['sync', 'Actualisation en cours…'] : s.id === 'src1' && S.sourceError ? ['err', 'Ne répond plus · dernière actualisation ' + s.lastSync] : s.id === 'src1' && S.syncing ? ['sync', 'Premier téléchargement en cours'] : ['', `Actualisée ${s.lastSync}`]);

  // ---- Root -----------------------------------------------------------------------------------
  SCREENS.settings = {
    render() {
      const a = D.account; const src = visible();
      return `${M.header()}<h1 class="m-title">Réglages</h1><div class="m-scroll st-page">
        <button class="st-acc tapc" data-tap="go:account"><span class="av">${a.name[0]}</span><span class="grow"><b>${esc(a.name)}</b><small>${esc(a.email)}</small></span><span class="chev">›</span></button>
        ${group('', [
          row({ i: '▣', label: 'Compte et appareils', sub: `${st.devices.length} appareil${st.devices.length > 1 ? 's' : ''} connecté${st.devices.length > 1 ? 's' : ''}`, tap: 'go:account' }),
          row({ i: '≡', label: 'Mes sources', sub: src.length ? `${src.length} source${src.length > 1 ? 's' : ''} · ${esc(M.source() ? M.source().name : '—')} sur cet appareil` : 'Aucune source', tap: 'go:sources', end: S.sourceError ? '<span class="st-bad">!</span><span class="chev">›</span>' : '' }),
          row({ i: '▶', label: 'Lecture', sub: `Audio, sous-titres, épisode suivant${st.prefs.data ? '' : ' · Wi-Fi seulement'}`, tap: 'go:playback' }),
          row({ i: 'A', label: 'Application', sub: `Langue : ${esc(st.prefs.lang)}`, tap: 'go:appset' }),
          row({ i: '?', label: 'Aide et informations', sub: 'Guides, confidentialité, version', tap: 'go:help' }),
        ])}
        <p class="st-foot">Lumo 0.4.0 pour Android · prototype de l'interface</p></div>`;
    },
  };
  ACTS.go = (id) => M.push(id);
  NOTES.settings = () => [
    NEW('une page par rubrique, avec un résumé de son état sur la ligne (nombre d\'appareils, source active, Wi-Fi seulement) : la page Réglages tient sur un écran et dit l\'essentiel sans l\'ouvrir.'),
    'Pas d\'écran d\'abonnement : les droits sont calculés par le serveur, l\'application ne fait que les afficher.',
    'Un point rouge sur Mes sources quand la source ne répond plus (état « La source ne répond plus »).',
  ];

  // ---- Compte et appareils -------------------------------------------------------------------
  SCREENS.account = {
    render() {
      const a = D.account;
      return `${bar('Compte et appareils')}<div class="m-scroll st-page">
        ${group('Compte', [row({ label: 'Adresse e-mail', sub: esc(a.email) }), row({ label: 'Prénom', sub: esc(a.name) })])}
        <p class="st-h">Appareils connectés <span class="mut">${st.devices.length}</span></p><div class="st-group">
          ${st.devices.map((d) => `<div class="st-row dev"><span class="i">${{ 'Android TV': '▭', Android: '▯', Web: '◫' }[d.platform]}</span><span class="grow">${esc(d.name)}<small>${d.current ? '<b class="ok">Cet appareil</b> · ' : ''}${d.platform} · ${d.current ? 'actif maintenant' : `vu ${d.lastSeen}`}</small></span>${d.current ? '' : `<button class="ph-link" data-tap="devoff:${d.id}">Déconnecter</button>`}</div>`).join('')}
          ${row({ i: '+', label: 'Associer une télévision', sub: 'Saisir le code affiché sur le téléviseur', tap: 'pairtv' })}</div>
        ${group('', [row({ i: '⎋', label: 'Se déconnecter de cet appareil', tap: 'signout', noChev: true }), row({ i: '✕', label: 'Supprimer mon compte', tap: 'go:delacc', danger: true })])}</div>`;
    },
  };
  ACTS.devoff = (id) => {
    const d = st.devices.find((x) => x.id === id);
    M.sheet(`<p class="sh-title">Déconnecter ${esc(d.name)} ?</p><p class="sh-sub">La lecture s'arrête sur cet appareil. Pour l'utiliser de nouveau, il faudra l'activer${d.platform === 'Android TV' ? ' avec un nouveau code' : ' en vous reconnectant'}. Vos favoris, votre liste et vos positions de lecture restent sur le compte.</p>
      <button class="pbtn danger" data-tap="devok:${id}">Déconnecter</button><div style="height:10px"></div><button class="pbtn" data-tap="sheetclose">Annuler</button>`);
  };
  ACTS.devok = (id) => { const d = st.devices.find((x) => x.id === id); st.devices = st.devices.filter((x) => x.id !== id); M.closeSheet(); M.render(); M.toast(`${d.name} déconnecté`); };
  ACTS.pairtv = () => {
    M.sheet(`<p class="sh-title">Associer une télévision</p><p class="sh-sub">Ouvrez Lumo sur le téléviseur : il affiche un code de 8 caractères. Le code reste valable 10 minutes.</p>
      <div class="field" id="pairf"><input class="code" maxlength="9" placeholder="ABCD-EFGH" autocomplete="off" spellcheck="false"><p class="msg">Lettres et chiffres, sans I, L, O, 0 ni 1.</p></div>
      <button class="pbtn primary" data-tap="pairok" disabled>Associer</button>
      <p class="sh-sub" style="margin:14px 0 0">${NEW('« Scanner le QR code » ouvre l\'appareil photo, comme dans le parcours d\'activation.')}</p><button class="pbtn ghost" data-tap="pairqr">Scanner le QR code du téléviseur</button>`);
    const i = document.querySelector('#pairf input'); const b = document.querySelector('[data-tap="pairok"]');
    i.focus();
    i.addEventListener('input', () => {
      const raw = i.value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 8);
      i.value = raw.length > 4 ? `${raw.slice(0, 4)}-${raw.slice(4)}` : raw;
      document.querySelector('#pairf').classList.remove('err'); document.querySelector('#pairf .msg').textContent = 'Lettres et chiffres, sans I, L, O, 0 ni 1.';
      b.disabled = raw.length !== 8;
    });
  };
  ACTS.pairqr = () => M.toast('Appareil photo : voir Prototypes › Inscription et activation');
  ACTS.pairok = () => {
    const i = document.querySelector('#pairf input'); const raw = i.value.replace('-', ''); const f = document.querySelector('#pairf');
    const fail = (m) => { f.classList.add('err'); f.querySelector('.msg').textContent = m; };
    if (/[ILO01]/.test(raw)) return fail('Ce code contient un caractère que le téléviseur n\'affiche jamais (I, L, O, 0 ou 1). Vérifiez l\'écran.');
    if (raw === 'AAAAAAAA') return fail('Code inconnu ou expiré. Le téléviseur affiche peut-être déjà un nouveau code.');
    st.devices.push({ id: `d${Date.now()}`, name: 'Téléviseur de la chambre', platform: 'Android TV', lastSeen: 'à l\'instant' });
    M.closeSheet(); M.render(); M.toast('Téléviseur associé : il s\'ouvre sur l\'accueil');
  };
  ACTS.signout = () => M.sheet(`<p class="sh-title">Se déconnecter de ce téléphone ?</p><p class="sh-sub">Vos sources, favoris et positions restent sur le compte. Vos autres appareils restent connectés.</p>
    <button class="pbtn danger" data-tap="signok">Se déconnecter</button><div style="height:10px"></div><button class="pbtn" data-tap="sheetclose">Annuler</button>`);
  ACTS.signok = () => { M.closeSheet(); app.stacks.settings.push({ id: 'signedout' }); M.render('fade'); };
  SCREENS.signedout = {
    noTabs: true,
    render(arg) {
      const del = arg === 'deleted';
      return `<div class="m-scroll st-out"><span class="logo-s big">L</span><h1 class="ph-h1">${del ? 'Compte supprimé' : 'Vous êtes déconnecté'}</h1>
        <p class="ph-lead">${del ? 'Vos données sont effacées. Les appareils associés ont été déconnectés. Merci d\'avoir utilisé Lumo.' : 'Connectez-vous pour retrouver vos sources, vos favoris et vos positions de lecture.'}</p>
        <button class="pbtn primary" data-tap="signin">${del ? 'Créer un compte' : 'Se connecter'}</button></div>`;
    },
  };
  ACTS.signin = () => { window.M_RESET(); app.tab = 'home'; Object.keys(app.stacks).forEach((k) => { app.stacks[k] = [{ id: k }]; }); app.sourceId = 'src1'; M.render('fade'); M.toast('Connecté : bon retour, Camille'); };
  NOTES.account = () => [
    'Le téléphone peut déconnecter un autre appareil, après confirmation ; le téléviseur, lui, renvoie ici ou vers lumo-tv.com.',
    '« Associer une télévision » : le code de 8 caractères du téléviseur, mis en forme pendant la saisie (ABCD-EFGH). Essayez un I ou un 0 pour l\'erreur de caractère, ou AAAAAAAA pour un code expiré.',
    NEW('chaque appareil dit quand il a été vu pour la dernière fois, et l\'appareil courant est marqué « Cet appareil » sans bouton Déconnecter.'),
  ];
  NOTES.signedout = () => ['Écran de fin du prototype : « Se connecter » remet tout à zéro.'];

  SCREENS.delacc = {
    render() {
      return `${bar('Supprimer mon compte')}<div class="m-scroll st-page pad">
        <div class="note err"><b>Cette action est définitive.</b> Rien ne pourra être récupéré.</div>
        <p class="st-p">Seront supprimés :</p><ul class="st-list"><li>votre compte ${esc(D.account.email)}</li><li>vos ${D.sources.length} source${D.sources.length > 1 ? 's' : ''} et leurs catalogues</li><li>vos favoris, votre liste, vos positions de lecture</li><li>la connexion de vos ${st.devices.length} appareils</li></ul>
        <p class="st-p mut">Si vous payez un abonnement à votre fournisseur de chaînes, il n'est pas concerné : Lumo ne le gère pas.</p>
        <div class="field" id="delf"><label>Mot de passe, pour confirmer</label><input type="password" autocomplete="current-password"><p class="msg" hidden></p></div>
        <button class="pbtn danger" data-tap="delok" disabled>Supprimer définitivement</button></div>`;
    },
    after(el) {
      const i = el.querySelector('#delf input'); const b = el.querySelector('[data-tap="delok"]');
      i.addEventListener('input', () => { b.disabled = !i.value; el.querySelector('#delf').classList.remove('err'); el.querySelector('#delf .msg').hidden = true; });
    },
  };
  ACTS.delok = () => {
    const f = document.querySelector('#delf'); const i = f.querySelector('input'); const b = document.querySelector('[data-tap="delok"]');
    b.disabled = true; b.innerHTML = '<span class="spin"></span>';
    setTimeout(() => {
      if (i.value === 'faux') { f.classList.add('err'); const m = f.querySelector('.msg'); m.hidden = false; m.textContent = 'Mot de passe incorrect.'; b.disabled = false; b.textContent = 'Supprimer définitivement'; return; }
      app.stacks.settings.push({ id: 'signedout', arg: 'deleted' }); M.render('fade');
    }, 900);
  };
  NOTES.delacc = () => ['Le mot de passe est demandé ; « Supprimer définitivement » reste grisé tant qu\'il est vide. Tapez « faux » pour l\'erreur.',
    NEW('la liste de ce qui disparaît, chiffrée, et la précision que l\'abonnement chez le fournisseur n\'est pas touché.')];

  // ---- Mes sources -----------------------------------------------------------------------------
  SCREENS.sources = {
    render() {
      const list = visible();
      return `${bar('Mes sources')}<div class="m-scroll st-page">
        ${list.length ? `<div class="st-group">${list.map((s) => { const [k, l] = stateOf(s); return `<button class="st-row src tapc" data-tap="srcd:${s.id}"><span class="i"><span class="dotb ${k}"></span></span>
          <span class="grow">${esc(s.name)}${s.id === app.sourceId ? ' <span class="st-tag">Utilisée sur cet appareil</span>' : ''}<small>${s.type} · ${nf(s.counts.channels)} chaînes${s.counts.films ? `, ${nf(s.counts.films)} films, ${nf(s.counts.series)} séries` : ''}</small><small class="${k}">${l}</small></span><span class="chev">›</span></button>`; }).join('')}</div>`
        : '<div class="m-empty"><h2>Aucune source</h2><p>Ajoutez une playlist M3U ou un compte Xtream Codes pour retrouver vos chaînes.</p></div>'}
        <div class="pad"><button class="pbtn primary" data-tap="srcadd">＋ Ajouter une source</button></div>
        <p class="st-foot">Une source se partage entre tous vos appareils ; chacun choisit celle qu'il utilise.</p></div>`;
    },
  };
  ACTS.srcadd = () => M.sheet(`<p class="sh-title">Ajouter une source</p><p class="sh-sub">Le parcours complet (vérification, import, erreurs) est un prototype à part.</p>
    <a class="sh-row" href="../parcours/source.html" target="_blank"><span class="i">≡</span><span class="grow">Playlist M3U<small>Une adresse en .m3u ou .m3u8</small></span><span>↗</span></a>
    <a class="sh-row" href="../parcours/source.html" target="_blank"><span class="i">⚿</span><span class="grow">Xtream Codes<small>Serveur, identifiant et mot de passe</small></span><span>↗</span></a>`);
  NOTES.sources = () => ['Chaque source : type, contenu, état, et « Utilisée sur cet appareil » pour celle qui est active ici.', 'Activez « Deux sources sur le compte » pour en voir deux ; « La source ne répond plus » pour l\'erreur.', 'Ajouter une source ouvre le prototype du parcours d\'ajout.'];

  SCREENS.srcd = {
    render(id) {
      const s = D.sources.find((x) => x.id === id);
      if (!s) return `${bar('Source')}<div class="m-scroll"><div class="m-empty"><h2>Source supprimée</h2></div></div>`;
      const [k, l] = stateOf(s); const active = s.id === app.sourceId; const busy = st.refreshing === s.id || (s.id === 'src1' && S.syncing);
      return `${bar(esc(s.name))}<div class="m-scroll st-page">
        <div class="st-src"><span class="dotb ${k}"></span><div class="grow"><b>${esc(s.name)}</b><small>${s.type} · ${nf(s.counts.channels)} chaînes${s.counts.films ? ` · ${nf(s.counts.films)} films · ${nf(s.counts.series)} séries` : ''}</small><small class="${k}">${l}</small></div></div>
        ${k === 'err' ? '<div class="note err" style="margin:0 var(--px) 14px"><b>Le serveur ne répond pas.</b> Le catalogue affiché est celui de la dernière actualisation. Réessayez plus tard, ou vérifiez l\'adresse auprès de votre fournisseur.</div>' : ''}
        <div class="pad">${active ? '<div class="st-on">✓ Utilisée sur cet appareil</div>' : `<button class="pbtn primary" data-tap="srcuse:${s.id}">Utiliser cette source</button>`}</div>
        ${group('', [
          row({ i: '↻', label: busy ? 'Actualisation en cours…' : 'Actualiser maintenant', sub: busy ? 'Le catalogue reste utilisable pendant ce temps.' : 'Recharger les chaînes, les films et le guide', tap: busy ? '' : `srcref:${s.id}`, noChev: true, end: busy ? '<span class="spin small"></span>' : '' }),
          `<button class="st-row" data-tap="srcauto:${s.id}"><span class="i">⟳</span><span class="grow">Actualisation automatique<small>Chaque nuit, quand l'appareil est inactif</small></span>${tg(st.auto[s.id])}</button>`,
          row({ i: '✎', label: 'Renommer', sub: esc(s.name), tap: `srcren:${s.id}` }),
          row({ i: '✕', label: 'Supprimer la source', tap: `srcdel:${s.id}`, danger: true, noChev: true }),
        ])}</div>`;
    },
  };
  ACTS.srcd = (id) => M.push('srcd', id);
  ACTS.srcuse = (id) => { app.sourceId = id; M.render(); M.toast(`Source : ${D.sources.find((x) => x.id === id).name}`); };
  ACTS.srcref = (id) => {
    const last = st.refreshedAt[id];
    if (last && Date.now() - last < 5 * 60e3) { const m = Math.max(1, 5 - Math.floor((Date.now() - last) / 60e3)); M.toast(`Déjà actualisée à l'instant : réessayez dans ${m} min`); return; }
    st.refreshing = id; M.render();
    setTimeout(() => {
      st.refreshing = null; st.refreshedAt[id] = Date.now();
      const s = D.sources.find((x) => x.id === id); if (!s) return;
      if (id === 'src1' && S.sourceError) { M.render(); M.toast('Échec : le serveur ne répond toujours pas'); return; }
      s.lastSync = 'à l\'instant'; M.render(); M.toast(`${s.name} actualisée · aucune nouveauté`);
    }, 2500);
  };
  ACTS.srcauto = (id) => { st.auto[id] = !st.auto[id]; M.render(); };
  ACTS.srcren = (id) => {
    const s = D.sources.find((x) => x.id === id);
    M.sheet(`<p class="sh-title">Renommer la source</p><p class="sh-sub">Le nom apparaît sur tous vos appareils.</p><div class="field" id="renf"><input value="${esc(s.name)}" maxlength="40"><p class="msg">40 caractères au plus.</p></div>
      <button class="pbtn primary" data-tap="srcrenok:${id}">Enregistrer</button>`);
    const i = document.querySelector('#renf input'); i.focus(); i.select();
  };
  ACTS.srcrenok = (id) => {
    const v = document.querySelector('#renf input').value.trim(); const f = document.querySelector('#renf');
    if (!v) { f.classList.add('err'); f.querySelector('.msg').textContent = 'Donnez un nom à la source.'; return; }
    if (D.sources.some((x) => x.id !== id && x.name.toLowerCase() === v.toLowerCase())) { f.classList.add('err'); f.querySelector('.msg').textContent = 'Une autre source porte déjà ce nom.'; return; }
    D.sources.find((x) => x.id === id).name = v; M.closeSheet(); M.render(); M.toast('Source renommée');
  };
  ACTS.srcdel = (id) => {
    const s = D.sources.find((x) => x.id === id); const others = visible().filter((x) => x.id !== id);
    M.sheet(`<p class="sh-title">Supprimer « ${esc(s.name)} » ?</p><p class="sh-sub">Elle disparaît de tous vos appareils, avec son catalogue. ${others.length ? (s.id === app.sourceId ? `Ce téléphone passera sur « ${esc(others[0].name)} ».` : '') : 'C\'est votre seule source : l\'application vous proposera d\'en ajouter une.'} Vos favoris et votre liste restent, marqués indisponibles.</p>
      <button class="pbtn danger" data-tap="srcdelok:${id}">Supprimer</button><div style="height:10px"></div><button class="pbtn" data-tap="sheetclose">Annuler</button>`);
  };
  ACTS.srcdelok = (id) => {
    const s = D.sources.find((x) => x.id === id); const others = visible().filter((x) => x.id !== id);
    D.sources.splice(D.sources.indexOf(s), 1);
    if (app.sourceId === id && others.length) app.sourceId = others[0].id;
    M.closeSheet(); app.stacks.settings.pop(); M.render('enter-back'); M.toast(`« ${s.name} » supprimée`);
  };
  NOTES.srcd = () => ['Utiliser cette source (cet appareil seulement), Actualiser, Actualisation automatique, Renommer, Supprimer.',
    'Actualiser montre la progression ; une deuxième demande dans les 5 minutes est refusée avec le délai restant, comme sur le téléviseur.',
    'Renommer refuse un nom vide ou déjà pris. Supprimer dit ce qui se passe pour cet appareil et pour les favoris.',
    NEW('le détail de l\'erreur sur la fiche de la source, avec le conseil qui va avec.')];

  // ---- Lecture ---------------------------------------------------------------------------------
  const AUDIO = ['Langue d\'origine', 'Français', 'Anglais', 'Espagnol', 'Arabe'];
  const SUBS = ['Français', 'Anglais', 'Espagnol', 'Arabe'];
  const LANGS = ['Système (français)', 'Français', 'English', 'العربية'];
  SCREENS.playback = {
    render() {
      const p = st.prefs; if (S.wifiOnly) p.data = false;
      const sw = (key, label, sub, dis) => `<button class="st-row" ${dis ? 'disabled' : `data-tap="pref:${key}"`}><span class="grow">${label}${sub ? `<small>${sub}</small>` : ''}</span>${tg(p[key], dis)}</button>`;
      return `${bar('Lecture')}<div class="m-scroll st-page">
        ${group('Audio et sous-titres', [
          row({ label: 'Langue audio préférée', sub: esc(p.audio), tap: 'pick:audio' }),
          sw('subs', 'Afficher les sous-titres', 'Quand le titre en propose'),
          p.subs ? row({ label: 'Langue des sous-titres', sub: esc(p.subsLang), tap: 'pick:subsLang' }) : row({ label: 'Langue des sous-titres', sub: 'Sous-titres désactivés' }),
        ])}
        <p class="st-note">Si le titre n'a pas la langue choisie, Lumo prend la piste par défaut. On peut toujours changer pendant la lecture.</p>
        ${group('Films et séries', [sw('autoNext', 'Épisode suivant automatique', 'Lance l\'épisode suivant après un compte à rebours de 10 s')])}
        ${group('Application', [sw('pip', 'Fenêtre flottante en quittant l\'application', 'La vidéo continue dans un coin de l\'écran')])}
        ${group('Réseau', [sw('data', 'Lecture sur données mobiles', p.data ? 'Lecture autorisée hors Wi-Fi' : 'Wi-Fi seulement : la lecture attend un réseau Wi-Fi')])}
        ${!p.data ? `<p class="st-note">${NEW('une estimation : une heure de direct en HD consomme environ 2 à 3 Go.')}</p>` : ''}</div>`;
    },
  };
  ACTS.pref = (key) => {
    st.prefs[key] = !st.prefs[key];
    if (key === 'data' && st.prefs.data && S.wifiOnly) PROTO.setState('wifiOnly', false);
    const y = document.querySelector('.m-screen .m-scroll').scrollTop; M.render(); document.querySelector('.m-screen .m-scroll').scrollTop = y;
  };
  ACTS.pick = (key) => {
    const list = { audio: AUDIO, subsLang: SUBS, lang: LANGS }[key];
    const title = { audio: 'Langue audio préférée', subsLang: 'Langue des sous-titres', lang: 'Langue de l\'application' }[key];
    M.sheet(`<p class="sh-title">${title}</p>${key === 'lang' ? '<p class="sh-sub">« Système » suit la langue du téléphone.</p>' : ''}${list.map((v, i) => `<button class="sh-row" data-tap="picked:${key}:${i}"><span class="grow">${esc(v)}</span>${st.prefs[key] === v ? '<span class="ok">✓</span>' : ''}</button>`).join('')}`);
  };
  ACTS.picked = (a) => { const [key, i] = a.split(':'); st.prefs[key] = { audio: AUDIO, subsLang: SUBS, lang: LANGS }[key][i]; M.closeSheet(); M.render(); };
  ACTS.wifiset = () => { app.tab = 'settings'; app.stacks.settings = [{ id: 'settings' }, { id: 'playback' }]; M.render('fade'); };
  NOTES.playback = () => ['Les six réglages de l\'application actuelle, regroupés par thème.',
    '« Épisode suivant automatique » désactivé : le lecteur vidéo propose l\'épisode sans le lancer.',
    'Langue des sous-titres grisée tant que les sous-titres sont désactivés.',
    'Le bouton « Réglages de lecture » de l\'erreur Wi-Fi du lecteur arrive ici ; autoriser les données mobiles lève l\'erreur.',
    NEW('les intertitres et les phrases d\'explication sous les réglages.')];

  // ---- Application, Aide ------------------------------------------------------------------------
  SCREENS.appset = {
    render() {
      return `${bar('Application')}<div class="m-scroll st-page">${group('', [row({ label: 'Langue', sub: esc(st.prefs.lang), tap: 'pick:lang' })])}
        <p class="st-note">La langue de l'interface seulement : les titres et les programmes viennent de votre source.</p></div>`;
    },
  };
  NOTES.appset = () => ['Un seul réglage aujourd\'hui : la langue (Système par défaut).'];
  const GUIDES = ['Ajouter une source', 'Associer une télévision', 'Le guide des programmes ne s\'affiche pas', 'Une chaîne ne se lance pas', 'Utiliser Chromecast'];
  SCREENS.help = {
    render() {
      return `${bar('Aide et informations')}<div class="m-scroll st-page">
        ${group('Guides', GUIDES.map((g, i) => row({ label: g, tap: `guidep:${i}` })))}
        ${group('Informations', [row({ label: 'Politique de confidentialité', sub: 'lumo-tv.com/confidentialite', tap: 'ext:confidentialite', end: '<span class="chev">↗</span>' }), row({ label: 'Comment supprimer son compte', sub: 'lumo-tv.com/supprimer-mon-compte', tap: 'ext:supprimer-mon-compte', end: '<span class="chev">↗</span>' }), row({ label: 'Version', sub: 'Lumo 0.4.0 (prototype) · Android' })])}</div>`;
    },
  };
  ACTS.guidep = (s) => { const i = +s; M.sheet(`<p class="sh-title">${GUIDES[i]}</p><p class="sh-sub">Le guide s'ouvre dans l'application : texte court, captures, et un bouton vers l'écran concerné.</p>
    ${i === 0 ? '<button class="pbtn primary" data-tap="srcaddgo">Ouvrir Mes sources</button>' : i === 1 ? '<button class="pbtn primary" data-tap="pairgo">Associer une télévision</button>' : '<button class="pbtn" data-tap="sheetclose">Fermer</button>'}`); };
  ACTS.srcaddgo = () => { M.closeSheet(); app.stacks.settings = [{ id: 'settings' }, { id: 'sources' }]; M.render('fade'); };
  ACTS.pairgo = () => { M.closeSheet(); app.stacks.settings = [{ id: 'settings' }, { id: 'account' }]; M.render('fade'); ACTS.pairtv(); };
  ACTS.ext = (p) => M.toast(`Ouvre le navigateur : lumo-tv.com/${p}`);
  NOTES.help = () => ['Guides, Politique de confidentialité, Comment supprimer son compte, Version.', NEW('chaque guide se termine par un bouton qui mène à l\'écran dont il parle.')];

  window.M_EXTRA_STATES = (window.M_EXTRA_STATES || []);
})();
