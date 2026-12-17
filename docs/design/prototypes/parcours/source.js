/*
 * Lumo prototype — journey: adding a source, in the phone app (US-06, US-07, US-024).
 *
 * Faithful to what exists: two types (Xtream: server, username, password; M3U link),
 * optional XMLTV guide and automatic refresh. POST /sources checks the server and the
 * credentials before saving anything: a refusal keeps the form filled and saves nothing.
 * Accepted, the source is imported in the background (polled every 2 s); the user can
 * leave. The account's first source becomes active. Proposals are marked as such.
 */
(function () {
  'use strict';

  const S = window.PROTO.state;
  const NEW = (t) => `<b style="color:var(--violet)">Proposition :</b> ${t}`;
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const P = window.PHONE.mount(document.querySelector('.stage.phone'));
  const nf = (n) => n.toLocaleString('fr-FR');

  const st = { page: 'empty', type: 'xtream', form: {}, sources: [], importTimer: null, lastRetry: 0 };
  const setPage = (id) => { st.page = id; PROTO.refreshNotes(); };
  const field = (name, label, type, o = {}) => `<div class="field" data-field="${name}" data-help="${esc(o.help || '')}"><label for="f-${name}">${label}</label>
    <input id="f-${name}" name="${name}" type="${type}" value="${esc(st.form[name] || o.value || '')}" ${o.ph ? `placeholder="${esc(o.ph)}"` : ''} autocomplete="off" autocapitalize="off" spellcheck="false">
    ${type === 'password' ? '<button class="ph-icon eye" data-tap="eye" aria-label="Afficher">◉</button>' : ''}<div class="msg">${o.help || ''}</div></div>`;
  const busy = (btn) => { btn.disabled = true; btn.innerHTML = '<span class="spin"></span>'; };
  const fieldErr = (page, name, msg) => { const f = page.querySelector(`[data-field="${name}"]`); if (!f) return; f.classList.add('err'); f.querySelector('.msg').innerHTML = msg; };
  const clearErr = (page) => { page.querySelectorAll('.field.err').forEach((f) => { f.classList.remove('err'); f.querySelector('.msg').innerHTML = f.dataset.help || ''; }); const n = page.querySelector('.form-note'); if (n) n.hidden = true; };
  const note = (page, kind, html) => { const n = page.querySelector('.form-note'); n.className = `note form-note ${kind}`; n.innerHTML = html; n.hidden = false; n.scrollIntoView({ block: 'nearest' }); };
  const save = (page) => page.querySelectorAll('input[name]').forEach((i) => { if (i.type !== 'checkbox') st.form[i.name] = i.value; });
  P.on('eye', (el) => { const i = el.parentElement.querySelector('input'); i.type = i.type === 'password' ? 'text' : 'password'; });
  const tabbar = (on) => `<div class="tabbar">${[['home', '⌂', 'Accueil'], ['live', '▭', 'Direct'], ['vod', '▤', 'Films et séries'], ['me', '◯', 'Compte']].map(([k, i, l]) => `<button class="${k === on ? 'on' : ''}" data-tap="tab"><span>${i}</span>${l}</button>`).join('')}</div>`;
  P.on('tab', () => P.toast('Le reste de l\'application mobile viendra avec les prototypes mobile.'));

  // ---- 1. No source yet (forced after sign-up) ---------------------------------------------
  function empty() {
    setPage('empty');
    P.reset(`<div class="ph-scroll" style="display:flex;flex-direction:column;justify-content:center;text-align:center">
        <div class="logo-p" style="margin:0 auto 22px">L</div>
        <div class="steps" style="max-width:120px;margin:0 auto 22px"><i class="on"></i><i class="on"></i><i></i></div>
        <h1 class="ph-h1">Ajoutez votre abonnement IPTV</h1>
        <p class="ph-lead">Lumo ne fournit aucune chaîne. Il lit l'abonnement que vous avez déjà, sur ce téléphone et sur vos téléviseurs.</p>
        <div class="card-p" style="text-align:left"><b>Ce qu'il vous faut</b>
          <p class="ph-small" style="margin:6px 0 0">Les informations envoyées par votre fournisseur, souvent par e-mail : une adresse de serveur avec un identifiant et un mot de passe, ou un lien M3U.</p></div>
      </div>`, {});
    P.page.insertAdjacentHTML('beforeend', `<div class="ph-foot"><button class="pbtn primary" data-tap="add">Ajouter une source</button>
      <button class="pbtn ghost" data-tap="later">Plus tard</button></div>`);
  }
  P.on('later', () => P.toast('Sans source, l\'accueil reste vide : il redemande une source.'));
  P.on('add', () => {
    if (S.sourceLimit) { full(); return; }
    typePage();
  });

  function full() {
    setPage('full');
    P.go(`<div class="ph-scroll"><h1 class="ph-h1">Nombre de sources atteint</h1>
      <p class="ph-lead">Votre compte compte déjà ${st.sources.length || 1} source${st.sources.length > 1 ? 's' : ''}, le maximum de votre formule. Supprimez-en une pour en ajouter une autre.</p></div>
      <div class="ph-foot"><button class="pbtn" data-tap="__back">Retour</button></div>`, { title: 'Ajouter une source', back: true });
  }

  // ---- 2. Type -------------------------------------------------------------------------------
  function typePage() {
    setPage('type');
    P.go(`<div class="ph-scroll"><h1 class="ph-h1">Quel type de source ?</h1>
      <p class="ph-lead">Regardez ce que votre fournisseur vous a envoyé.</p>
      <button class="type-card" data-tap="type" data-type="xtream"><span class="ico">⇄</span><span><b>Serveur Xtream</b><small>Une adresse de serveur, un identifiant et un mot de passe. Le plus courant : chaînes, films et séries.</small></span></button>
      <button class="type-card" data-tap="type" data-type="m3u"><span class="ico">≡</span><span><b>Lien M3U</b><small>Une seule adresse qui finit souvent par .m3u ou contient « get.php ».</small></span></button>
      <div class="note" style="margin-top:16px"><b>Vous avez un lien qui contient « username= » et « password= » ?</b> Collez-le : Lumo en tire le serveur et les identifiants.
        <button class="pbtn" data-tap="paste" style="margin-top:10px;height:44px">Coller depuis le presse-papiers</button></div></div>`,
    { title: 'Ajouter une source', back: true });
  }
  P.on('type', (el) => { st.type = el.dataset.type; st.form = { label: 'Mon abonnement' }; formPage(); });
  P.on('paste', () => {
    // Simulated clipboard: an Xtream-style link (fictitious host).
    st.type = 'xtream';
    st.form = { label: 'Mon abonnement', host: 'http://serveur.exemple.test:8080', username: 'camille42', password: 'k3v9-pq7x' };
    formPage();
    P.toast('Lien reconnu : serveur et identifiants remplis.');
  });

  // ---- 3. Form -------------------------------------------------------------------------------
  function formHtml() {
    const x = st.type === 'xtream';
    return `<div class="ph-scroll">
      <div class="seg"><button class="${x ? 'on' : ''}" data-tap="seg" data-type="xtream">Xtream</button><button class="${x ? '' : 'on'}" data-tap="seg" data-type="m3u">Lien M3U</button></div>
      <div class="note form-note" hidden></div>
      ${field('label', 'Nom de la source', 'text', { help: 'Pour la reconnaître dans vos listes.' })}
      ${x ? `${field('host', 'Adresse du serveur', 'url', { ph: 'http://serveur.exemple.test:8080', help: 'Avec ou sans http:// et le port : Lumo complète.' })}
        ${field('username', 'Identifiant', 'text')}
        ${field('password', 'Mot de passe', 'password', { help: 'Chiffré, jamais réaffiché.' })}`
        : field('m3u', 'Lien M3U', 'url', { ph: 'http://serveur.exemple.test/liste.m3u' })}
      <details class="more"${st.form.epg ? ' open' : ''}><summary>Options : guide des programmes, actualisation</summary>
        ${field('epg', 'Guide des programmes (XMLTV) <span class="ph-small">· facultatif</span>', 'url', { ph: 'http://serveur.exemple.test/epg.xml', help: x ? 'Souvent inutile : un serveur Xtream fournit son guide.' : 'Sans guide, le Direct affiche les chaînes sans programmes.' })}
        <div class="toggle-row"><div class="grow"><b>Actualiser automatiquement</b>Chaque nuit, chaînes, films et séries sont remis à jour.</div><button class="sw ${st.form.auto === false ? '' : 'on'}" data-tap="sw" aria-label="Actualiser automatiquement"></button></div>
      </details></div>
      <div class="ph-foot"><button class="pbtn primary" data-tap="submit">Vérifier et enregistrer</button>
        <p class="ph-small" style="text-align:center;margin:0">Lumo se connecte une fois au serveur pour vérifier ces informations.</p></div>`;
  }
  const FORM_OPTS = { title: 'Ajouter une source', back: true, rebuild: formHtml };
  function formPage() { setPage('form'); P.go(formHtml(), FORM_OPTS); }
  P.on('seg', (el, page) => { if (el.classList.contains('on')) return; save(page); st.type = el.dataset.type; P.replace(formHtml(), FORM_OPTS); });
  P.on('sw', (el) => { el.classList.toggle('on'); st.form.auto = el.classList.contains('on'); });
  P.on('submit', (btn, page) => {
    save(page); clearErr(page);
    const f = st.form; let bad = false;
    if (!f.label || !f.label.trim()) { fieldErr(page, 'label', 'Donnez un nom à cette source'); bad = true; }
    if (st.type === 'xtream') {
      if (!f.host) { fieldErr(page, 'host', 'Saisissez l\'adresse du serveur'); bad = true; } else if (!/^(https?:\/\/)?[\w.-]+\.[a-z]{2,}(:\d+)?\/?$/i.test(f.host.trim())) { fieldErr(page, 'host', 'Cette adresse n\'a pas la forme d\'un serveur (exemple : serveur.exemple.test:8080)'); bad = true; }
      if (!f.username) { fieldErr(page, 'username', 'Saisissez l\'identifiant'); bad = true; }
      if (!f.password) { fieldErr(page, 'password', 'Saisissez le mot de passe'); bad = true; }
    } else if (!/^https?:\/\/\S+\.\S+/.test(f.m3u || '')) { fieldErr(page, 'm3u', 'Collez le lien complet, qui commence par http:// ou https://'); bad = true; }
    if (f.epg && !/^https?:\/\/\S+\.\S+/.test(f.epg)) { page.querySelector('.more').open = true; fieldErr(page, 'epg', 'Ce lien doit commencer par http:// ou https://'); bad = true; }
    if (bad) return;
    if (S.sourceLimit) { full(); return; }
    checking();
  });

  // ---- 4. Checking (POST /sources: reaches the server, checks the credentials) ---------------
  const ERR = {
    unreachable: { step: 0, field: 'host', title: 'Le serveur ne répond pas', text: 'Vérifiez l\'adresse et le port. Si elle est juste, le serveur est peut-être en panne, ou bloqué par votre fournisseur d\'accès à internet : essayez sur un autre réseau (4G).' },
    auth: { step: 1, field: 'password', title: 'Identifiant ou mot de passe refusé', text: 'Le serveur répond, mais refuse ces identifiants. Recopiez-les depuis l\'e-mail du fournisseur : majuscules et chiffres comptent.' },
    expired: { step: 1, title: 'Abonnement expiré', text: 'Le serveur indique que cet abonnement n\'est plus actif. Renouvelez-le auprès de votre fournisseur, puis réessayez.' },
    maxConn: { step: 1, title: 'Trop d\'appareils connectés à cet abonnement', text: 'Votre fournisseur limite le nombre de lectures en même temps. Arrêtez la lecture sur un autre appareil, puis réessayez.' },
    format: { step: 2, field: 'm3u', title: 'Ce n\'est pas une liste de chaînes', text: 'L\'adresse répond, mais ne renvoie pas une liste M3U. Vérifiez que vous avez copié le lien complet.' },
    emptyList: { step: 2, title: 'La liste est vide', text: 'Le serveur répond, mais ne propose aucune chaîne pour cet abonnement. Contactez votre fournisseur.' },
    tooLarge: { step: 2, title: 'Liste trop volumineuse', text: 'Cette liste dépasse la taille que Lumo sait lire. Votre fournisseur propose peut-être une liste plus courte (par pays ou par catégorie).' },
  };
  function checking() {
    setPage('checking');
    const steps = ['Joindre le serveur', st.type === 'xtream' ? 'Vérifier les identifiants' : 'Télécharger la liste', 'Lire la liste des chaînes'];
    const page = P.go(`<div class="ph-scroll" style="padding-top:40px"><h1 class="ph-h1">Vérification…</h1>
      <p class="ph-lead">« ${esc(st.form.label)} »</p>
      <div class="ticks">${steps.map((s, i) => `<div class="tick" data-i="${i}"><i>${i + 1}</i>${s}</div>`).join('')}</div></div>`, { title: '' });
    const errKey = ['unreachable', 'auth', 'expired', 'maxConn', 'format', 'emptyList', 'tooLarge'].find((k) => S[k]);
    const err = errKey && ERR[errKey];
    let i = 0;
    const tick = () => {
      const el = page.querySelector(`.tick[data-i="${i}"]`);
      if (!el) return;
      el.className = 'tick run';
      setTimeout(() => {
        if (err && err.step === i) { el.className = 'tick fail'; el.querySelector('i').textContent = '!'; setTimeout(() => refused(err), 600); return; }
        el.className = 'tick done'; el.querySelector('i').textContent = '✓';
        i += 1;
        if (i < steps.length) tick(); else setTimeout(accepted, 400);
      }, 800);
    };
    setTimeout(tick, 300);
  }
  function refused(err) {
    P.back(); // back to the form, still filled: nothing was saved
    setPage('form');
    const page = P.page;
    note(page, 'err', `<b>${err.title}.</b> ${err.text} Rien n'a été enregistré.`);
    if (err.field) fieldErr(page, err.field === 'm3u' && st.type === 'xtream' ? 'host' : err.field, 'À vérifier');
  }

  // ---- 5. Accepted: background import (202 PENDING, polled every 2 s) -----------------------
  function accepted() {
    const first = st.sources.length === 0;
    const src = { id: `s${st.sources.length + 1}`, label: st.form.label, type: st.type, state: 'PENDING', ch: 0, vod: 0, vodTotal: st.type === 'xtream' ? 146550 : 0, active: first, err: null };
    st.sources.push(src);
    st.form = {};
    importPage(src, first);
    runImport(src);
  }
  function runImport(src) {
    clearInterval(st.importTimer);
    let t = 0;
    st.importTimer = setInterval(() => {
      t += 1;
      if (S.importFails && t === 3) { src.state = 'ERROR'; src.err = 'Le serveur a coupé la connexion pendant l\'importation.'; clearInterval(st.importTimer); update(src); return; }
      src.ch = Math.min(163, src.ch + 60);
      if (src.ch >= 163) src.state = src.vodTotal && src.vod < src.vodTotal ? 'VOD' : 'READY';
      if (src.ch >= 163 && src.vodTotal) src.vod = Math.min(src.vodTotal, src.vod + 19800);
      if (src.vod >= src.vodTotal && src.ch >= 163) { src.state = 'READY'; clearInterval(st.importTimer); }
      update(src);
    }, 2000);
  }
  function importBody(src) {
    if (src.state === 'ERROR') {
      return `<div class="note err"><b>L'importation a échoué.</b> ${esc(src.err)} La source est gardée : corrigez-la ou réessayez.</div>
        <div class="stat"><div><b>${nf(src.ch)}</b><small>chaînes lues</small></div></div>`;
    }
    const pct = src.vodTotal ? Math.round((src.vod / src.vodTotal) * 100) : 100;
    return `<div class="tick ${src.ch >= 163 ? 'done' : 'run'}"><i>${src.ch >= 163 ? '✓' : ''}</i><span>Chaînes : <b>${nf(src.ch)}</b>${src.ch >= 163 ? '' : '…'}</span></div>
      ${src.vodTotal ? `<div class="tick ${src.state === 'READY' ? 'done' : src.ch >= 163 ? 'run' : ''}"><i>${src.state === 'READY' ? '✓' : src.ch >= 163 ? '' : '2'}</i><span>Films et séries</span></div>
      <div class="bar-p"><i style="width:${pct}%"></i></div><p class="ph-small" style="margin:0">${nf(src.vod)} sur ${nf(src.vodTotal)} titres</p>` : ''}
      ${src.ch >= 163 ? '<div class="note ok" style="margin-top:16px"><b>Le Direct est prêt.</b> Films et séries arrivent au fil du téléchargement.</div>' : ''}`;
  }
  function importPage(src, first) {
    setPage('import');
    P.reset(`<div class="ph-scroll" style="padding-top:30px"><div class="ok-badge">✓</div><h1 class="ph-h1" style="text-align:center">« ${esc(src.label)} » est enregistrée</h1>
      <p class="ph-lead" style="text-align:center">${first ? 'C\'est votre source active, ici et sur vos téléviseurs.' : 'Elle est ajoutée à vos sources.'} Lumo importe son contenu ; vous pouvez quitter cet écran.</p>
      <div class="card-p imp" data-src="${src.id}">${importBody(src)}</div>
      <div class="card-p"><div class="ph-kicker" style="margin-bottom:6px">Sur le téléviseur</div><p class="ph-small" style="margin:0">Un téléviseur déjà activé la trouvera tout seul. Pas encore activé ? Ouvrez Lumo dessus et scannez le code affiché.</p></div></div>
      <div class="ph-foot"><button class="pbtn primary" data-tap="list">Continuer</button></div>`, {});
  }
  function update(src) {
    const box = P.page.querySelector(`.imp[data-src="${src.id}"]`);
    if (box) box.innerHTML = importBody(src);
    const row = P.page.querySelector(`.row-p[data-src="${src.id}"] small`);
    if (row) row.innerHTML = stateLine(src);
    if (st.page === 'detail') detailRefresh(src);
  }

  // ---- 6. My sources ---------------------------------------------------------------------------
  const stateLine = (src) => ({
    PENDING: '<span style="color:var(--cyan)">Importation…</span>',
    VOD: `<span style="color:var(--cyan)">Films et séries : ${Math.round((src.vod / src.vodTotal) * 100)} %</span> · ${nf(src.ch)} chaînes`,
    READY: `<span style="color:#5ee39a">● À jour</span> · ${nf(src.ch)} chaînes${src.vodTotal ? ` · ${nf(src.vodTotal)} titres` : ''}`,
    ERROR: '<span style="color:var(--danger)">● Importation échouée</span>',
  }[src.state]);
  function listHtml() {
    return `<div class="ph-bar"><span style="width:44px"></span><div class="t">Mes sources</div></div>
      <div class="ph-scroll">${st.sources.map((s) => `<div class="row-p" data-src="${s.id}" data-tap="detail" style="cursor:pointer">
        <span class="type-ico">${s.type === 'xtream' ? '⇄' : '≡'}</span><div class="grow"><b>${esc(s.label)}${s.active ? ' <span class="pill-a">Active</span>' : ''}</b><small>${stateLine(s)}</small></div><span style="color:var(--text-muted)">›</span></div>`).join('')}
      <button class="pbtn" data-tap="add" style="margin-top:18px">＋ Ajouter une source</button></div>${tabbar('me')}`;
  }
  function list() { setPage('list'); P.reset(listHtml(), { rebuild: listHtml, onShow: () => setPage('list') }); }
  P.on('list', list);
  P.on('detail', (el) => detail(st.sources.find((s) => s.id === el.dataset.src)));
  function detail(src) {
    setPage('detail');
    st.cur = src;
    P.go(`<div class="ph-scroll"><h1 class="ph-h1">${esc(src.label)}</h1><div class="det"></div></div>`, { title: '', back: true });
    detailRefresh(src);
  }
  function detailRefresh(src) {
    const d = P.page.querySelector('.det');
    if (!d) return;
    d.innerHTML = `<p class="ph-small" style="margin:-4px 0 16px">${src.type === 'xtream' ? 'Serveur Xtream' : 'Lien M3U'} · ${stateLine(src)}</p>
      <div class="card-p imp" data-src="${src.id}">${importBody(src)}</div>
      ${src.active ? '' : '<button class="pbtn" data-tap="use">Utiliser sur ce téléphone</button><div style="height:10px"></div>'}
      <button class="pbtn" data-tap="retry" ${src.state === 'PENDING' || src.state === 'VOD' ? 'disabled' : ''}>${src.state === 'ERROR' ? 'Réessayer l\'importation' : src.state === 'READY' ? 'Actualiser maintenant' : 'Importation en cours…'}</button><div style="height:10px"></div>
      <button class="pbtn" data-tap="edit">Modifier l'adresse ou les identifiants</button><div style="height:10px"></div>
      <button class="pbtn danger" data-tap="del">Supprimer la source</button>`;
  }
  P.on('use', () => { st.sources.forEach((s) => { s.active = s === st.cur; }); detailRefresh(st.cur); P.toast(`Source active : ${st.cur.label}`); });
  P.on('retry', () => {
    const left = 300 - Math.round((Date.now() - st.lastRetry) / 1000);
    if (left > 0) { P.toast(`Actualisation possible dans ${Math.ceil(left / 60)} min : une toutes les 5 minutes.`); return; }
    st.lastRetry = Date.now();
    const src = st.cur;
    Object.assign(src, { state: 'PENDING', ch: 0, vod: 0, err: null });
    detailRefresh(src); runImport(src);
    P.toast('Actualisation lancée');
  });
  P.on('edit', () => P.toast('Même formulaire, prérempli ; le mot de passe reste vide et n\'est changé que s\'il est saisi.'));
  P.on('del', () => P.sheet(`<h3 style="margin:0 0 6px">Supprimer « ${esc(st.cur.label)} » ?</h3>
    <p class="ph-lead">Ses chaînes, films et séries disparaissent de tous vos appareils. Vos favoris et positions liés à cette source sont perdus.</p>
    <button class="pbtn danger" data-tap="delOk">Supprimer</button><div style="height:10px"></div><button class="pbtn" data-tap="__sheet">Annuler</button>`));
  P.on('delOk', () => {
    st.sources = st.sources.filter((s) => s !== st.cur);
    if (st.sources.length && !st.sources.some((s) => s.active)) st.sources[0].active = true;
    P.closeSheet();
    if (st.sources.length) list(); else empty();
    P.toast('Source supprimée');
  });

  // ---- Harness -----------------------------------------------------------------------------------
  const NOTES = {
    empty: ['Après l\'inscription, un compte sans source arrive ici : c\'est l\'étape 2 sur 3 (compte, source, téléviseur).', 'On dit d\'abord ce qu\'est une source et où trouver ses informations, avant tout formulaire.'],
    full: ['Si la formule limite les sources (aucune limite par défaut en FREE), le formulaire n\'est pas proposé : on explique pourquoi.'],
    type: ['Deux types seulement : Xtream (le plus courant) et lien M3U ; un fichier M3U importé n\'est pas proposé.', NEW('« Coller depuis le presse-papiers » reconnaît un lien Xtream complet (get.php?username=…&password=…) et remplit les trois champs. Évite la saisie la plus fragile du parcours.')],
    form: ['Un nom prérempli (« Mon abonnement »), modifiable.', 'L\'adresse du serveur est tolérante : schéma, port et barre finale sont complétés par le service, pas refusés.', 'Guide XMLTV et actualisation automatique sont rangés dans « Options » : la plupart des gens n\'y touchent pas.', 'En cas de refus, le formulaire reste rempli, l\'erreur dit quoi faire, et rien n\'est enregistré.'],
    checking: ['Le service vérifie avant d\'enregistrer : il joint le serveur, contrôle les identifiants, lit la liste.', NEW('montrer ces trois étapes, pour que l\'erreur pointe la bonne : réseau, identifiants ou contenu.')],
    import: ['Enregistrée, la source s\'importe en arrière-plan ; le téléphone relit son état toutes les 2 s.', 'Le Direct est utilisable dès que les chaînes sont lues ; films et séries suivent (« 39 800 sur 146 550 »).', 'La première source du compte devient la source active.'],
    list: ['Chaque source dit son état sans l\'ouvrir.', 'Ajouter, renommer, supprimer : ici ou sur lumo-tv.com, jamais sur le téléviseur.'],
    detail: ['Une importation échouée garde la source, avec son erreur : corriger ou réessayer.', 'Réessai ou actualisation manuels : un toutes les 5 minutes ; le délai restant est affiché.', 'Suppression confirmée dans une feuille, qui dit ce qui disparaît.'],
  };
  PROTO.init({
    width: 390, height: 844, maxScale: 1.1, remote: false,
    title: 'Parcours — ajout d\'une source (téléphone)',
    states: [
      { id: 'unreachable', label: 'Serveur injoignable', group: 'Vérification' },
      { id: 'auth', label: 'Identifiants refusés', group: 'Vérification' },
      { id: 'expired', label: 'Abonnement expiré', group: 'Vérification' },
      { id: 'maxConn', label: 'Trop de connexions', group: 'Vérification' },
      { id: 'format', label: 'Pas une liste M3U', group: 'Vérification' },
      { id: 'emptyList', label: 'Liste vide', group: 'Vérification' },
      { id: 'tooLarge', label: 'Liste trop volumineuse', group: 'Vérification' },
      { id: 'importFails', label: 'L\'importation échoue en cours de route', group: 'Après l\'enregistrement' },
      { id: 'sourceLimit', label: 'Nombre de sources atteint', group: 'Compte' },
    ],
    onState(state, changed) { if (!changed) { clearInterval(st.importTimer); st.sources = []; st.form = {}; empty(); } },
    screenSpec() { return { title: 'Ajout d\'une source', notes: NOTES[st.page] || [] }; },
  });
  empty();
})();
