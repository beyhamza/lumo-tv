/*
 * Lumo prototype — web, step 6: Réglages (account and devices, playback, application, help)
 * and Administration (legal documents, configuration, Google Play).
 *
 * Faithful to app/settings/[section] (AccountSection, PlaybackSection, ApplicationSection,
 * AboutSection) and app/admin (legal, legal/[id], settings, play); wording from
 * messages/fr.json (Settings, Admin, Legal). Confirmations live in the URL (?confirm=revoke
 * &device=, ?confirm=signout, ?confirm=delete). Proposals are marked.
 */
(function () {
  'use strict';

  const W = window.WEBAPP; const D = window.LUMO; const S = PROTO.state; const { ACTS } = WEB;
  const { esc, NEW, NB } = W;
  const go = (u, o) => WEB.go(u, o);

  // ===== Settings ================================================================================
  const SECTIONS = [['account', 'Compte et appareils'], ['playback', 'Lecture'], ['application', 'Application'], ['about', 'Aide et informations']];
  const freshPrefs = () => ({ audio: 'Français', subs: false, subLang: 'Français', autoNext: true });
  window.WEBPREFS = freshPrefs();
  let devices; let saved = null; let lang = 'fr';
  const freshDevices = () => [
    { id: 'd3', name: 'Navigateur — ordinateur', platform: 'Web', current: true, when: 'en ligne' },
    { id: 'd1', name: 'Téléviseur du salon', platform: 'Android TV', when: 'actif il y a 5 min' },
    { id: 'd2', name: 'Téléphone de Camille', platform: 'Android', when: 'actif il y a 3 h' },
  ];
  devices = freshDevices();

  function settings(c) {
    const sec = c.params.section || 'account';
    if (!SECTIONS.some((s) => s[0] === sec)) return '<h1>Page introuvable</h1><p class="mut">Cette rubrique des réglages n\'existe pas.</p><a class="wb sec" href="/fr/app/settings/account">Réglages</a>';
    const nav = `<nav class="stn" aria-label="Rubriques des réglages">${SECTIONS.map(([k, l]) => `<a class="${k === sec ? 'on' : ''}" href="/fr/app/settings/${k}" ${k === sec ? 'aria-current="page"' : ''}>${l}</a>`).join('')}<a href="/fr/app/sources">Mes sources ›</a></nav>`;
    const body = { account, playback, application, about }[sec](c);
    return `<h1>Réglages</h1><p class="mut sub">Votre compte, vos appareils, la lecture et l'application.</p><div class="st-cols">${nav}<div class="st-body">${body}</div></div>`;
  }

  function account(c) {
    const sess = window.SITE.session; const q = c.q; const conf = q.get('confirm');
    const revoking = conf === 'revoke' ? devices.find((d) => d.id === q.get('device') && !d.current) : null;
    const me = devices.find((d) => d.current); const others = devices.filter((d) => !d.current);
    const del = q.get('delete');
    const delErr = del === 'wrong' ? 'Mot de passe incorrect. Rien n\'a été supprimé.' : del === 'limited' ? 'Trop d\'essais. Patientez une minute avant de réessayer. Rien n\'a été supprimé.' : del === 'failed' ? 'La suppression n\'a pas abouti : votre compte existe toujours. Vous pouvez réessayer.' : '';
    const dev = (d) => `<li class="dv"><span class="dv-ic" aria-hidden="true">${d.platform === 'Web' ? '⌨' : d.platform === 'Android TV' ? '▭' : '▯'}</span><span class="grow"><b>${esc(d.name)}${d.current ? ' — ce poste' : ''}</b><small class="mut">${d.platform} · ${d.when}</small></span>
      ${d.current ? '' : `<a class="wb out sm" href="/fr/app/settings/account?confirm=revoke&device=${d.id}#revoke" aria-label="Déconnecter ${esc(d.name)}">Déconnecter</a>`}</li>
      ${revoking === d ? `<li class="conf-li"><div class="w-box conf" id="revoke" role="alertdialog"><h3>Déconnecter ${esc(d.name)} ?</h3>${q.get('revoke') === 'failed' ? '<p class="err-t small">La déconnexion n\'a pas abouti : l\'appareil est toujours connecté. Vous pouvez réessayer.</p>' : ''}<p class="mut small">Cet appareil devra se reconnecter lors de son prochain appel au service. Rien d'autre ne change.</p>
        <div class="row"><a class="wb out" href="/fr/app/settings/account">Annuler</a><button class="wb dan" data-act="revoke:${d.id}">Déconnecter cet appareil</button></div></div></li>` : ''}`;
    return `<section class="w-box"><h2>Compte</h2>${S.profileUnavailable ? '<p class="mut">Le profil ne peut pas être lu pour le moment.</p>' : `<dl class="dl"><dt>Adresse email</dt><dd>${esc(sess.email || '')}</dd><dt>Nom affiché</dt><dd>${esc(sess.name || '')}</dd></dl>`}</section>
      <section class="w-box"><h2>Appareils</h2><p class="mut small">Les installations connectées à ce compte.</p>
        <h3 class="st-h3">Cet appareil</h3>${S.sessionUnknown ? '<p class="mut small">Cette session n\'apparaît pas dans la liste. Reconnectez-vous si le problème persiste.</p>' : `<ul class="dvl">${dev(me)}</ul>`}
        <h3 class="st-h3">Autres appareils</h3>${others.length ? `<ul class="dvl">${others.map(dev).join('')}</ul>` : '<p class="mut small">Aucun autre appareil connecté.</p>'}
        ${S.devRename ? `<p class="mut small">${NB} Renommer un appareil, et « Activer un téléviseur » ici même : <a class="wl" href="/fr/activate">Activer un téléviseur</a></p>` : ''}</section>
      <section class="w-box" id="signout"><h2>Déconnexion</h2>${conf === 'signout' ? `<div class="conf" role="alertdialog"><h3>Se déconnecter de ce navigateur ?</h3><p class="mut small">Vous devrez vous reconnecter pour retrouver votre compte ici. Vos autres appareils restent connectés.</p><div class="row"><a class="wb out" href="/fr/app/settings/account">Annuler</a><button class="wb pri" data-act="signout">Se déconnecter</button></div></div>`
        : '<a class="wl" href="/fr/app/settings/account?confirm=signout#signout">Se déconnecter de ce navigateur</a>'}</section>
      <section class="w-box dz" id="delete"><h2>Supprimer le compte</h2><p class="mut small">Supprime définitivement ce compte et tout ce qui s'y rattache, sur tous vos appareils.</p>
        ${conf === 'delete' ? `<form class="conf" data-form="delacc" role="alertdialog" novalidate><h3>Supprimer définitivement votre compte ?</h3><p class="small">Votre compte, vos sources et leurs identifiants, les catalogues importés, vos favoris, votre liste, vos progressions et vos appareils seront supprimés tout de suite. C'est irréversible : rien ne pourra être récupéré. Vos autres appareils seront déconnectés.</p>
          ${delErr ? `<div class="w-alert err" role="alert">${delErr}</div>` : ''}<div class="wf"><label for="f-dp">Mot de passe du compte</label><input id="f-dp" name="pw" type="password" autocomplete="current-password" required><p class="mut small">Pour confirmer que c'est bien vous.</p></div>
          <p class="mut small">Votre compte n'a pas de mot de passe ? Définissez-en un depuis « <a class="wl" href="/fr/forgot-password">Mot de passe oublié</a> », puis revenez ici.</p>
          <div class="row"><a class="wb out" href="/fr/app/settings/account">Annuler</a><button class="wb dan">Supprimer définitivement</button></div></form>`
        : '<a class="wb dan out-d sm" href="/fr/app/settings/account?confirm=delete#delete">Supprimer mon compte</a>'}</section>`;
  }
  ACTS.revoke = (id, b) => {
    if (S.revokeFails) { go(`/fr/app/settings/account?confirm=revoke&device=${id}&revoke=failed#revoke`); return; }
    b.disabled = true; b.textContent = 'Déconnexion…';
    setTimeout(() => { const d = devices.find((x) => x.id === id); devices = devices.filter((x) => x !== d); W.app().devices = devices.length; go('/fr/app/settings/account'); WEB.toast(`${esc(d.name)} est déconnecté`); }, 600);
  };
  ACTS.delacc = (_, f) => {
    const pw = f.pw.value;
    if (!pw) { f.pw.focus(); return; }
    if (S.deleteRateLimited) { go('/fr/app/settings/account?confirm=delete&delete=limited#delete'); return; }
    if (pw === 'faux') { go('/fr/app/settings/account?confirm=delete&delete=wrong#delete'); return; }
    if (S.deleteAccountFails) { go('/fr/app/settings/account?confirm=delete&delete=failed#delete'); return; }
    window.SITE.session.email = null; go('/fr'); WEB.toast('Votre compte a été supprimé.');
  };

  function playback() {
    const p = window.WEBPREFS; const LANGS = ['Français', 'Anglais', 'Espagnol', 'Allemand', 'Italien', 'Arabe'];
    const sel = (name, v) => `<select id="f-${name}" name="${name}" data-pref="${name}">${LANGS.map((l) => `<option ${l === v ? 'selected' : ''}>${l}</option>`).join('')}</select>`;
    const sw = (name, on, label) => `<label class="sw-row"><input type="checkbox" role="switch" data-pref="${name}" ${on ? 'checked' : ''}><span>${label}</span></label>`;
    const st = saved ? `<p class="small ${S.storageBlocked ? 'err-t' : 'ok'}" role="status" data-saved>${S.storageBlocked ? 'Préférence non enregistrée : ce navigateur refuse le stockage local (navigation privée ou données de site bloquées).' : 'Enregistré sur ce navigateur.'}</p>` : '<p class="small" data-saved></p>';
    return `<section class="w-box"><h2>Lecture</h2><p class="mut small">Ces préférences valent pour ce compte sur ce navigateur. Elles ne changent rien sur vos autres appareils.</p>
      <div class="wf"><label for="f-audio">Langue audio préférée</label>${sel('audio', p.audio)}<p class="mut small">Absente d'un contenu, la piste par défaut est lue ; votre préférence reste.</p></div>
      <h3 class="st-h3">Sous-titres</h3>${sw('subs', p.subs, 'Afficher les sous-titres')}
      <div class="wf"><label for="f-subLang">Langue des sous-titres</label>${sel('subLang', p.subLang)}<p class="mut small">Absente d'un contenu, aucun sous-titre d'une autre langue n'est activé. La langue reste mémorisée sous-titres désactivés.</p></div>
      <h3 class="st-h3">Épisode suivant</h3>${sw('autoNext', p.autoNext, 'Épisode suivant automatique')}<p class="mut small">À la fin d'un épisode, le suivant démarre après 5 secondes, sauf si vous interagissez. Désactivé, un bouton le propose.</p>
      <p class="mut small">La qualité se choisit dans le lecteur et ne vaut que pour la lecture en cours.</p>${st}
      ${S.syncPrefs ? `<p class="mut small">${NB} Garder ces préférences sur le compte, pour les retrouver sur le téléphone et le téléviseur.</p>` : ''}</section>`;
  }
  function application() {
    return `<section class="w-box"><h2>Application</h2><div class="wf"><label for="f-lang">Langue de l'interface</label><select id="f-lang" data-lang><option value="fr" ${lang === 'fr' ? 'selected' : ''}>Français</option><option value="en" ${lang === 'en' ? 'selected' : ''}>English</option></select>
      <p class="mut small">Ce choix vaut pour ce navigateur et ne modifie pas votre compte ni vos autres appareils. Il ne change pas les langues de lecture.</p>${lang === 'en' ? '<p class="small mock">[mock] Le prototype n\'existe qu\'en français : l\'adresse passerait en /en/app/settings/application.</p>' : ''}</div>
      <dl class="dl"><dt>Version déployée</dt><dd class="mono">0.4.0 · prototype</dd></dl></section>`;
  }
  function about() {
    return `<section class="w-box"><h2>Aide et informations</h2><h3 class="st-h3">Guides</h3><p class="mut small">Ajouter une playlist M3U ou un compte Xtream, activer une Android TV.</p><a class="wl" href="/fr/guides">Consulter les guides</a>
      <h3 class="st-h3">Confidentialité</h3><ul class="lk-l"><li><a class="wl" href="/fr/privacy">Politique de confidentialité</a></li><li><a class="wl" href="/fr/terms">Conditions générales d'utilisation</a></li><li><a class="wl" href="/fr/delete-account">Comment supprimer son compte</a></li></ul>
      ${S.helpContact ? `<h3 class="st-h3">Nous écrire ${NB}</h3><p class="mut small">${S.contactSet ? '<a class="wl" href="mailto:contact@exemple.test">contact@exemple.test</a> — joignez la version ci-dessous.' : 'L\'adresse de contact n\'est pas encore configurée.'}</p>` : ''}
      <dl class="dl"><dt>Version déployée</dt><dd class="mono">0.4.0 · prototype</dd></dl></section>`;
  }
  function settingsAfter(el, c) {
    el.querySelectorAll('[data-pref]').forEach((i) => i.addEventListener('change', () => {
      const p = window.WEBPREFS; const k = i.dataset.pref; p[k] = i.type === 'checkbox' ? i.checked : i.value; saved = true;
      if (S.storageBlocked) p[k] = i.type === 'checkbox' ? !i.checked : p[k];
      const s = el.querySelector('[data-saved]'); s.className = `small ${S.storageBlocked ? 'err-t' : 'ok'}`;
      s.textContent = S.storageBlocked ? 'Préférence non enregistrée : ce navigateur refuse le stockage local (navigation privée ou données de site bloquées).' : 'Enregistré sur ce navigateur.';
    }));
    const l = el.querySelector('[data-lang]'); if (l) l.addEventListener('change', () => { lang = l.value; WEB.render(true); });
    const h = location.hash; if (c.q.get('confirm')) { const t = el.querySelector('.conf'); if (t) t.scrollIntoView({ block: 'center' }); }
    const pw = el.querySelector('#f-dp'); if (pw) pw.focus(); void h;
  }

  // ===== Administration ============================================================================
  const DOCS = [['PRIVACY_POLICY', 'Politique de confidentialité', '/privacy'], ['TERMS_OF_USE', 'Conditions générales d\'utilisation', '/terms'], ['TERMS_OF_SALE', 'Conditions générales de vente', '/terms-of-sale']];
  let versions; let vid; let cfg;
  const BODY = '## Qui sommes-nous\nLumo est édité par [raison sociale], [adresse].\n\n## Données collectées\n- votre adresse email ;\n- vos sources et leurs identifiants, **chiffrés**.\n';
  const freshAdmin = () => {
    vid = 10;
    versions = [
      { id: 'v1', doc: 'PRIVACY_POLICY', status: 'PUBLISHED', version: 1, date: '2 novembre 2026', tfr: 'Politique de confidentialité', ten: 'Privacy policy', bfr: BODY.replace('[raison sociale], [adresse]', 'Lumo SAS, Paris'), ben: '## Who we are\nLumo is published by Lumo SAS, Paris.\n', sum: '' },
      { id: 'v2', doc: 'PRIVACY_POLICY', status: 'DRAFT', version: 2, tfr: 'Politique de confidentialité', ten: 'Privacy policy', bfr: `${BODY}\n## Durée de conservation\n[à compléter]\n`, ben: '## Who we are\nLumo is published by Lumo SAS, Paris.\n', sum: 'Ajout des durées de conservation.' },
      { id: 'v3', doc: 'TERMS_OF_USE', status: 'DRAFT', version: 1, tfr: 'Conditions générales d\'utilisation', ten: 'Terms of use', bfr: '## Objet\nLumo lit les sources que vous apportez. [Préciser la juridiction]\n', ben: '## Purpose\nLumo plays the sources you bring.\n', sum: '' },
    ];
    cfg = { email: '', open: true };
  };
  freshAdmin();
  const syncSite = () => {
    const pub = (d) => versions.some((v) => v.doc === d && v.status === 'PUBLISHED');
    const set = (k, v) => { if (!!S[k] !== v) { S[k] = v; const cb = document.querySelector(`[data-state="${k}"]`); if (cb) cb.checked = v; } };
    set('termsPublished', pub('TERMS_OF_USE')); set('contactSet', !!cfg.email); set('registrationClosed', !cfg.open);
  };
  const NOTICE = { 'draft-saved': 'Brouillon enregistré.', published: 'Version publiée. Le site affiche maintenant ce texte.', 'draft-deleted': 'Brouillon supprimé.', 'settings-saved': 'Configuration enregistrée.', 'draft-exists': 'Ce document a déjà un brouillon. Reprenez-le plutôt que d\'en créer un autre.', incomplete: 'Il manque un titre ou un texte, en français ou en anglais.', placeholders: 'Des passages entre crochets restent à compléter.', invalid: 'Une valeur n\'est pas valide. Vérifiez l\'adresse ou la longueur des textes.', failed: 'L\'opération n\'a pas abouti. Rien n\'a changé ; réessayez.' };
  const BAD = ['draft-exists', 'incomplete', 'placeholders', 'invalid', 'failed'];
  const banner = (c) => { const n = c.q.get('notice'); return n && NOTICE[n] ? `<div class="w-alert ${BAD.includes(n) ? 'err' : 'ok'}" role="${BAD.includes(n) ? 'alert' : 'status'}">${NOTICE[n]}</div>` : ''; };
  function adminShell(c, inner) {
    if (!S.admin) return '<h1>Page introuvable</h1><p class="mut">Cette adresse n\'existe pas, ou plus.</p><a class="wb sec" href="/fr/app">Accueil</a>';
    const p = c.path;
    const tab = (h, l) => `<a class="tab${p.startsWith(h) ? ' on' : ''}" href="${h}">${l}</a>`;
    return `<h1>Administration</h1><p class="mut sub">Réservée aux comptes administrateurs.</p><nav class="tabs" aria-label="Rubriques de l'administration">${tab('/fr/app/admin/legal', 'Documents légaux')}${tab('/fr/app/admin/settings', 'Configuration')}${tab('/fr/app/admin/play', 'Google Play')}</nav>${banner(c)}${inner}`;
  }
  function legal(c) {
    return adminShell(c, DOCS.map(([type, title, href]) => {
      const rows = versions.filter((v) => v.doc === type).sort((a, b) => (a.status === 'DRAFT' ? -1 : b.status === 'DRAFT' ? 1 : b.version - a.version));
      const pub = rows.find((r) => r.status === 'PUBLISHED'); const draft = rows.find((r) => r.status === 'DRAFT');
      return `<section class="w-box ad"><div class="ad-h"><div><h2>${title}</h2><p class="mut small">${pub ? `<a class="wl mono" href="/fr${href}">${href}</a> · Version ${pub.version}, en vigueur depuis le ${pub.date}` : 'Aucune version publiée.'}</p></div>${draft ? '' : `<button class="wb sec sm" data-act="newdraft:${type}">Nouveau brouillon</button>`}</div>
        ${rows.length ? `<ul class="vl">${rows.map((r) => `<li><a href="/fr/app/admin/legal/${r.id}"><b>${r.status === 'DRAFT' ? 'Brouillon' : `Version ${r.version}`}</b></a><span class="vs ${r.status.toLowerCase()}">${{ DRAFT: 'Non publié', PUBLISHED: 'En vigueur', ARCHIVED: 'Archivée' }[r.status]}</span><span class="mut small grow">${r.sum ? esc(r.sum) : ''}</span>${r.date ? `<span class="mut small">${r.date}</span>` : ''}</li>`).join('')}</ul>` : ''}</section>`;
    }).join(''));
  }
  ACTS.newdraft = (type) => {
    if (versions.some((v) => v.doc === type && v.status === 'DRAFT')) { go('/fr/app/admin/legal?notice=draft-exists'); return; }
    const pub = versions.find((v) => v.doc === type && v.status === 'PUBLISHED'); const n = Math.max(0, ...versions.filter((v) => v.doc === type).map((v) => v.version)) + 1;
    const d = { id: `v${vid++}`, doc: type, status: 'DRAFT', version: n, tfr: pub ? pub.tfr : DOCS.find((x) => x[0] === type)[1], ten: pub ? pub.ten : '', bfr: pub ? pub.bfr : '', ben: pub ? pub.ben : '', sum: '' };
    versions.push(d); go(`/fr/app/admin/legal/${d.id}`);
  };
  function mdHtml(s) { return esc(s).replace(/^### (.*)$/gm, '<h4>$1</h4>').replace(/^## (.*)$/gm, '<h3>$1</h3>').replace(/^- (.*)$/gm, '<li>$1</li>').replace(/\*\*(.+?)\*\*/g, '<b>$1</b>').replace(/\[([^\]]+)\]\((https:[^)]+)\)/g, '<a class="wl">$1</a>').replace(/(\[[^\]]+\])/g, '<mark>$1</mark>').replace(/\n{2,}/g, '<br>'); }
  const placeholders = (v) => [...`${v.bfr}\n${v.ben}`.matchAll(/\[[^\]]+\]/g)].map((m) => m[0]);
  function editor(c) {
    const v = versions.find((x) => x.id === c.params.vid);
    if (!v) return adminShell(c, '<div class="w-empty"><h2>Cette version n\'existe pas.</h2><a class="wb sec" href="/fr/app/admin/legal">Retour aux documents</a></div>');
    const doc = DOCS.find((d) => d[0] === v.doc); const ro = v.status !== 'DRAFT'; const step = c.q.get('step'); const holes = placeholders(v);
    const fld = (k, l, ta) => `<div class="wf"><label for="f-${k}">${l}</label>${ta ? `<textarea id="f-${k}" name="${k}" rows="9" ${ro ? 'readonly' : ''}>${esc(v[k])}</textarea>` : `<input id="f-${k}" name="${k}" value="${esc(v[k])}" ${ro ? 'readonly' : ''}>`}</div>`;
    const md = mdHtml;
    void md;
    const review = step === 'review' && !ro ? `<div class="w-box conf" id="publish" role="alertdialog"><h3>Publier cette version ?</h3>
      ${holes.length ? `<p class="err-t small">Ces passages entre crochets restent à compléter. Annulez, corrigez-les, puis revenez à cette étape :</p><ul class="small">${holes.map((h) => `<li><mark>${esc(h)}</mark></li>`).join('')}</ul>` : `<p class="small">Elle remplacera la version en vigueur sur ${doc[2]}, en français et en anglais, et ne pourra plus être modifiée. Pour la corriger ensuite, il faudra publier une nouvelle version. Personne n'est invité à l'accepter à nouveau.</p>`}
      ${S.legalPreview ? `<div class="prev">${NB}<div class="prev-c"><h2>${esc(v.tfr)}</h2>${md(v.bfr)}</div></div>` : ''}
      <div class="row"><a class="wb out" href="/fr/app/admin/legal/${v.id}">Annuler</a>${holes.length ? '' : `<button class="wb pri" data-act="publish:${v.id}">Publier</button>`}</div></div>` : '';
    return adminShell(c, `<a class="back" href="/fr/app/admin/legal">‹ Retour aux documents</a><h2 class="ed-t">${doc[1]} — ${v.status === 'DRAFT' ? 'Brouillon' : `Version ${v.version}`}</h2>${review}
      <form class="ed" data-form="savedraft"><div class="ed-cols"><div>${fld('tfr', 'Titre en français')}${fld('bfr', 'Texte en français', 1)}</div><div>${fld('ten', 'Titre en anglais')}${fld('ben', 'Texte en anglais', 1)}</div></div>
        <p class="mut small">Mise en forme acceptée : ## titre, ### sous-titre, - liste, **gras**, [lien](https://…). Tout autre balisage s'affiche tel quel.</p>
        <div class="wf"><label for="f-sum">Ce qui change par rapport à la version précédente (facultatif)</label><input id="f-sum" name="sum" value="${esc(v.sum)}" ${ro ? 'readonly' : ''}></div>
        ${ro ? '<p class="mut small">Cette version a été publiée : elle ne peut plus changer.</p>' : `<div class="row"><button class="wb sec" name="go" value="save">Enregistrer le brouillon</button><button class="wb pri" name="go" value="review">Enregistrer et relire avant publication</button></div>`}</form>
      ${ro ? '' : `<section class="w-box dz"><h3>Supprimer ce brouillon</h3><p class="mut small">Le brouillon sera définitivement perdu. Les versions publiées ne changent pas.</p><button class="wb dan sm" data-act="deldraft:${v.id}">Supprimer le brouillon</button></section>`}`);
  }
  window.WEBADMIN = { published: (d) => versions.find((v) => v.doc === d && v.status === 'PUBLISHED'), md: (s) => mdHtml(s) };
  ACTS.savedraft = (_, f) => {
    const v = versions.find((x) => x.id === WEB.ctx.params.vid); const fd = new FormData(f);
    ['tfr', 'ten', 'bfr', 'ben', 'sum'].forEach((k) => { v[k] = fd.get(k); });
    const sub = f.dataset.go || (document.activeElement && document.activeElement.value);
    if (S.adminFails) { go(`/fr/app/admin/legal/${v.id}?notice=failed`); return; }
    if (sub === 'review') { if (!v.tfr.trim() || !v.ten.trim() || !v.bfr.trim() || !v.ben.trim()) { go(`/fr/app/admin/legal/${v.id}?notice=incomplete`); return; } go(`/fr/app/admin/legal/${v.id}?step=review#publish`); return; }
    go(`/fr/app/admin/legal/${v.id}?notice=draft-saved`);
  };
  ACTS.publish = (id) => {
    const v = versions.find((x) => x.id === id);
    if (placeholders(v).length) { go(`/fr/app/admin/legal/${id}?notice=placeholders`); return; }
    versions.forEach((x) => { if (x.doc === v.doc && x.status === 'PUBLISHED') x.status = 'ARCHIVED'; });
    v.status = 'PUBLISHED'; v.date = '17 décembre 2026'; syncSite(); go('/fr/app/admin/legal?notice=published');
  };
  ACTS.deldraft = (id) => { versions = versions.filter((x) => x.id !== id); go('/fr/app/admin/legal?notice=draft-deleted'); };

  function adminSettings(c) {
    return adminShell(c, `<form class="w-box" data-form="cfgsave" novalidate><div class="wf"><label for="f-se">Adresse de contact</label><input id="f-se" name="email" type="email" value="${esc(cfg.email)}" placeholder="contact@exemple.test"><p class="mut small">Publique : affichée dans le pied de page du site. C'est aussi l'adresse à donner à Google Play.</p></div>
      <label class="sw-row"><input type="checkbox" role="switch" name="open" ${cfg.open ? 'checked' : ''}><span>Autoriser la création de comptes</span></label><p class="mut small">Décoché, personne ne peut créer de compte, sur aucune surface. Les comptes existants continuent de fonctionner.</p>
      <div class="row"><button class="wb pri">Enregistrer</button></div></form>`);
  }
  ACTS.cfgsave = (_, f) => {
    const e = f.email.value.trim();
    if (e && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(e)) { go('/fr/app/admin/settings?notice=invalid'); return; }
    if (S.adminFails) { go('/fr/app/admin/settings?notice=failed'); return; }
    cfg = { email: e, open: f.open.checked }; syncSite(); go('/fr/app/admin/settings?notice=settings-saved');
  };
  const TASKS = [
    ['Règles de confidentialité (Set privacy policy)', 'Donner l\'adresse de la politique de confidentialité indiquée plus haut.'],
    ['Accès à l\'application (Sign in details)', 'Certaines fonctionnalités sont restreintes : fournir un compte de démonstration et une source du banc de test.'],
    ['Annonces (Ads)', 'Non, l\'application ne contient pas d\'annonces.'],
    ['Classification du contenu (Content rating)', 'Catégorie « Toutes les autres catégories d\'applications » ; non à la violence, à la sexualité, au langage, aux substances et aux jeux d\'argent.'],
    ['Public cible (Target audience)', '18 ans et plus uniquement. L\'application n\'attire pas les enfants.'],
    ['Sécurité des données (Data safety)', 'Oui, des données sont collectées et aucune n\'est partagée. Chiffrées en transit. Suppression possible dans l\'application et par l\'adresse indiquée plus haut.'],
    ['Applications gouvernementales (Government apps)', 'Non.'],
    ['Fonctionnalités financières (Financial features)', 'L\'application ne propose aucune fonctionnalité financière.'],
    ['Santé (Health)', 'L\'application ne propose aucune fonctionnalité de santé.'],
    ['Catégorie et coordonnées (App category and contact details)', 'Application, catégorie « Lecteurs et éditeurs vidéo ». Donner l\'adresse de contact et le site web.'],
    ['Fiche Play (Store listing)', 'Textes FR et EN, icône, image de présentation et captures sont prêts dans docs/releases/0.4.0/play/.'],
  ];
  let done = new Set();
  function play(c) {
    const priv = versions.some((v) => v.doc === 'PRIVACY_POLICY' && v.status === 'PUBLISHED');
    const addr = (l, p) => `<li><span class="mut small">${l}</span><code class="mono">https://lumo-tv.com${p}</code><button class="wb out sm" data-act="copy:${p}">Copier</button></li>`;
    return adminShell(c, `<p class="mut small">Les tâches de « Configurer votre application » dans la Play Console, dans leur ordre, avec la réponse à donner. Ces réponses sont les mêmes pour Lumo et Lumo TV, sauf mention contraire. Cette page ne communique pas avec Google : c'est la Console qui fait foi.</p>
      <section class="w-box wide"><h2>Adresses à copier</h2><ul class="addr">${addr('Politique de confidentialité', '/fr/privacy')}${addr('Suppression de compte', '/fr/delete-account')}${addr('Suppression de données', '/fr/delete-data')}${addr('Site web', '/fr')}</ul>
        <p class="small ${priv ? 'ok' : 'err-t'}">${priv ? '✓ Une version est en vigueur.' : 'À faire : publier une version dans Documents légaux.'}</p><p class="small ${cfg.email ? 'ok' : 'err-t'}">${cfg.email ? `✓ Adresse configurée : ${esc(cfg.email)}` : 'À faire : renseigner l\'adresse de contact dans Configuration.'}</p></section>
      <ol class="tasks">${TASKS.map(([t, a], i) => `<li class="${S.playChecklist && done.has(i) ? 'dn' : ''}">${S.playChecklist ? `<input type="checkbox" data-task="${i}" ${done.has(i) ? 'checked' : ''} aria-label="Fait : ${esc(t)}">` : `<span class="n mono">${i + 1}</span>`}<div><b>${t}</b><p class="mut small">${a}</p></div></li>`).join('')}</ol>
      ${S.playChecklist ? `<p class="mut small">${NB} ${done.size} sur ${TASKS.length} cochées — gardé sur ce navigateur, pour reprendre la Console où vous l'avez laissée.</p>` : ''}`);
  }
  ACTS.copy = (p) => WEB.toast(`Copié : https://lumo-tv.com${p}`);
  const playAfter = (el) => el.querySelectorAll('[data-task]').forEach((i) => i.addEventListener('change', () => { if (i.checked) done.add(+i.dataset.task); else done.delete(+i.dataset.task); WEB.render(true); }));

  // ===== Pages ==================================================================================
  const setNotes = () => [
    'Quatre rubriques dans l\'adresse (/settings/account, playback, application, about) ; /settings mène à la première. « Mes sources » renvoie à la page Sources.',
    'Compte et appareils : adresse et nom ; cet appareil, les autres avec Déconnecter (confirmation dans l\'adresse) ; « Se déconnecter de ce navigateur » ; suppression du compte avec le mot de passe (« faux » est refusé).',
    'Lecture : langue audio, sous-titres et leur langue, épisode suivant automatique (lu par le lecteur des séries). Gardées sur ce navigateur, avec le message si le stockage est refusé.',
    'Application : langue de l\'interface et version. Aide : guides, confidentialité, conditions, suppression du compte.',
    NEW('des préférences de lecture gardées sur le compte, le renommage des appareils, « Nous écrire » dans l\'aide (états).'),
  ];
  W.page('/fr/app/settings', { title: 'Réglages', render: settings, after: () => setTimeout(() => go('/fr/app/settings/account', { replace: true })), notes: setNotes });
  W.page('/fr/app/settings/:section', { title: (c) => (SECTIONS.find((s) => s[0] === c.params.section) || [0, 'Réglages'])[1], render: settings, after: settingsAfter, notes: setNotes });
  const admNotes = () => [
    'Visible des seuls comptes administrateurs (état « Compte administrateur ») ; ailleurs, la page n\'existe pas.',
    'Documents légaux : chaque document, sa version en vigueur, ses brouillons et archives. Un seul brouillon à la fois. Le brouillon s\'écrit en français et en anglais ; « Enregistrer et relire avant publication » liste les passages entre [crochets] qui bloquent la publication.',
    'Publier remplace la version en vigueur, qui passe en Archivée. Publier les conditions met à jour /fr/terms du site, l\'adresse de contact le pied de page, et « Autoriser la création de comptes » l\'inscription.',
    'Google Play : les adresses à copier, ce qui manque, et les réponses à donner tâche par tâche.',
    NEW('un aperçu du texte mis en forme avant publication ; des cases à cocher pour suivre les tâches Google Play (états).'),
  ];
  W.page('/fr/app/admin', { title: 'Administration', render: (c) => adminShell(c, ''), after: () => { if (S.admin) setTimeout(() => go('/fr/app/admin/legal', { replace: true })); }, notes: admNotes });
  W.page('/fr/app/admin/legal', { title: 'Documents légaux', render: legal, notes: admNotes });
  W.page('/fr/app/admin/legal/:vid', { title: 'Documents légaux', render: editor, after: (el, c) => {
    el.querySelectorAll('button[name="go"]').forEach((b) => b.addEventListener('click', () => { b.form.dataset.go = b.value; })); if (c.q.get('step')) { const t = el.querySelector('#publish'); if (t) t.scrollIntoView({ block: 'start' }); } }, notes: admNotes });
  W.page('/fr/app/admin/settings', { title: 'Configuration', render: adminSettings, notes: admNotes });
  W.page('/fr/app/admin/play', { title: 'Google Play', render: play, after: playAfter, notes: admNotes });

  window.WEB_STATES.push(
    { id: 'profileUnavailable', label: 'Profil illisible', group: 'Réglages' },
    { id: 'sessionUnknown', label: 'Session absente de la liste', group: 'Réglages' },
    { id: 'revokeFails', label: 'La déconnexion d\'un appareil échoue', group: 'Réglages' },
    { id: 'deleteRateLimited', label: 'Suppression : trop d\'essais', group: 'Réglages' },
    { id: 'deleteAccountFails', label: 'Suppression du compte échoue', group: 'Réglages' },
    { id: 'storageBlocked', label: 'Stockage local refusé', group: 'Réglages' },
    { id: 'syncPrefs', label: 'Préférences sur le compte', group: 'Réglages' },
    { id: 'devRename', label: 'Renommer les appareils', group: 'Réglages' },
    { id: 'helpContact', label: '« Nous écrire » dans l\'aide', group: 'Réglages' },
    { id: 'adminFails', label: 'Administration : l\'opération échoue', group: 'Administration' },
    { id: 'legalPreview', label: 'Aperçu avant publication', group: 'Administration' },
    { id: 'playChecklist', label: 'Cases à cocher Google Play', group: 'Administration' },
  );
  const prevOn = window.WEB_ONSTATE;
  window.WEB_ONSTATE = (state, changed) => {
    prevOn(state, changed);
    if (!changed) { window.WEBPREFS = freshPrefs(); devices = freshDevices(); saved = null; lang = 'fr'; freshAdmin(); done = new Set(); }
  };
})();
