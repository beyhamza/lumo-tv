/*
 * Lumo prototype — journey: sign-up and TV activation (TV + phone side by side).
 *
 * Faithful to what exists (openapi.yaml, AuthTvScreen.kt, apps/web …/activate):
 * the TV shows an 8-character code (4 + 4) valid 10 min, renewed silently, and a QR
 * code; it polls every 5 s. The code is approved on lumo-tv.com/activate, reached
 * from the phone's browser by scanning the QR. Accounts are created on the phone or
 * the web (password ≥ 10 characters, strength checked by the server). Proposals
 * are marked as such in the annotations.
 */
(function () {
  'use strict';

  const S = window.PROTO.state;
  const NEW = (t) => `<b style="color:var(--violet)">Proposition :</b> ${t}`;
  const NB = '<span class="tv-new">proposition</span>';
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const ALPH = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
  const fmt = (c) => `${c.slice(0, 4)}-${c.slice(4)}`;
  const clean = (v) => v.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 8);

  // ---- TV --------------------------------------------------------------------------------
  const tvEl = document.querySelector('.stage.tv');
  const tv = { mode: 'code', code: '', old: [], issued: 0, exp: 0, renewed: false };
  const web = { signedIn: false, name: '', email: '', code: '', page: 'camera' };

  function newCode() {
    if (tv.code) tv.old.push(tv.code);
    tv.code = Array.from({ length: 8 }, () => ALPH[Math.floor(Math.random() * ALPH.length)]).join('');
    tv.issued = Date.now();
    tv.exp = tv.issued + (S.shortCode ? 20 : 600) * 1000;
  }
  const remaining = () => Math.max(0, Math.round((tv.exp - Date.now()) / 1000));
  const mmss = (s) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;

  function renderTv() {
    let html = '';
    if (tv.mode === 'code') {
      const cells = (c) => [...c].map((ch, i) => `<span class="cell${tv.renewed ? ' flip' : ''}" style="animation-delay:${i * 40}ms">${ch}</span>`).join('');
      html = `<div class="act">
        <div class="act-left">
          <div class="act-logo"><div class="mark">L</div><span>Lumo</span></div>
          <h1>Activez Lumo sur ce téléviseur</h1>
          <ol class="act-steps">
            <li><span><b>Scannez le code</b> avec votre téléphone, ou ouvrez <span class="url">lumo-tv.com/activate</span></span></li>
            <li><span><b>Connectez-vous</b>, ou créez votre compte sur le téléphone</span></li>
            <li><span><b>Vérifiez</b> que le code est celui affiché ici, puis validez</span></li>
          </ol>
          <div class="act-code">${cells(tv.code.slice(0, 4))}<span class="gap"></span>${cells(tv.code.slice(4))}</div>
          <div class="act-exp mono">Code valable encore <span class="cd">${mmss(remaining())}</span> — il se renouvelle tout seul${tv.renewed ? '<span class="renew">Nouveau code</span>' : ''}</div>
        </div>
        <div class="act-right">${window.QR.html(tv.code.charCodeAt(0) * 31 + tv.code.charCodeAt(7))}<p>Scannez pour ouvrir la page d'activation avec ce code déjà rempli</p></div>
        ${!S.tvOffline ? '' : S.proposals ? `<div class="act-off"><div class="spin"></div><h2>Lumo ne joint pas son service</h2><p>Vérifiez que le téléviseur est connecté à internet. Le code s'affichera dès que la connexion revient.</p>${NB}</div>`
          : '<div class="act-off"><h2>Lumo est injoignable</h2><p>Aucun code d\'activation n\'a pu être obtenu. Vérifiez la connexion de ce téléviseur, puis relancez l\'application.</p></div>'}
      </div>`;
    } else if (tv.mode === 'checking') {
      html = '<div class="act center"><div class="spin"></div><h1>Activation…</h1></div>';
    } else if (tv.mode === 'welcome') {
      html = `<div class="act center"><div class="act-hello">${esc(web.name[0] || 'C').toUpperCase()}</div><h1>Bonjour ${esc(web.name || 'Camille')}</h1>
        <p>Ce téléviseur est activé sous le nom « Téléviseur du salon ».</p></div>`;
    } else if (tv.mode === 'needsSource') {
      html = `<div class="act">
        <div class="act-left">
          <div class="act-logo"><div class="mark">L</div><span>Lumo</span></div>
          <h1>Il ne manque qu'une source</h1>
          <p class="act-p">Lumo lit l'abonnement IPTV que vous avez déjà : il ne fournit aucune chaîne. ${S.proposals ? 'Ajoutez-le depuis votre téléphone ; saisir une adresse et un mot de passe à la télécommande serait trop pénible.' : 'Ajoutez-le depuis votre téléphone ou sur le site, puis choisissez « Vérifier maintenant ».'}</p>
          ${S.proposals ? `<div class="act-wait"><div class="spin small"></div><span>Ce téléviseur vérifie toutes les 10 s : la source apparaîtra ici dès qu'elle est ajoutée. ${NB}</span></div>` : ''}
          <div class="act-btns" data-zone="ns" data-axis="x">
            <div class="btn primary" data-f data-kind="act-btn" data-act="check" data-key="ns:check">Vérifier maintenant</div>
          </div>
        </div>
        <div class="act-right">${window.QR.html(4242)}<p>Scannez pour ajouter une source<br><span class="url">lumo-tv.com/sources</span></p></div>
      </div>`;
    } else if (tv.mode === 'found') {
      html = `<div class="act center"><div class="act-ok">✓</div><h1>« Mon abonnement » est prête</h1>
        <p>163 chaînes. Films et séries arrivent : le direct est déjà disponible pendant le premier téléchargement.</p>
        <div class="act-btns" data-zone="found" data-axis="x"><div class="btn primary" data-f data-kind="act-btn" data-act="open" data-key="f:open">Ouvrir Lumo</div></div></div>`;
    }
    tvEl.innerHTML = html + '<div class="toast" role="status"></div>';
    if (window.FOCUS) setTimeout(() => FOCUS.first(tvEl), 0);
    PROTO.refreshNotes();
  }
  function tvToast(t) { const e = tvEl.querySelector('.toast'); e.textContent = t; e.classList.add('is-in'); setTimeout(() => e.classList.remove('is-in'), 2400); }

  setInterval(() => {
    if (tv.mode === 'code') {
      if (S.tvOffline) return;
      if (remaining() <= 0) {
        newCode(); tv.renewed = true; renderTv();
        const q = document.querySelector('.stage.phone .cam-qr');
        if (q) q.innerHTML = window.QR.html(tv.code.charCodeAt(0) * 31 + tv.code.charCodeAt(7));
        return;
      }
      const cd = tvEl.querySelector('.cd');
      if (cd) cd.textContent = mmss(remaining());
    }
  }, 250);
  // The TV polls every 5 s (interval of the contract): it notices an approval within 5 s.
  function approve() {
    const wait = 5000 - ((Date.now() - tv.issued) % 5000);
    setTimeout(() => {
      tv.mode = 'checking'; renderTv();
      setTimeout(() => {
        // Delivered: the television goes straight to the application.
        if (!S.proposals) { tv.mode = 'needsSource'; renderTv(); return; }
        tv.mode = 'welcome'; renderTv(); setTimeout(() => { tv.mode = 'needsSource'; renderTv(); }, 2600); }, 700);
    }, wait);
  }
  let checkTimer = null;
  function checkSource(manual) {
    if (tv.mode !== 'needsSource') return;
    if (S.sourceAdded) {
      if (S.proposals) { tv.mode = 'found'; renderTv(); return; }
      tvToast('Source trouvée : Lumo s\'ouvre'); setTimeout(() => { window.location.href = '../tv/app.html'; }, 1200);
      return;
    }
    if (manual) tvToast('Aucune source pour l\'instant');
  }
  setInterval(() => { if (S.proposals && tv.mode === 'needsSource' && S.sourceAdded) checkSource(false); }, 10000);
  tvEl.addEventListener('f:ok', (e) => {
    const a = e.target.closest('[data-act]');
    if (!a) return;
    if (a.dataset.act === 'check') checkSource(true);
    if (a.dataset.act === 'open') window.location.href = '../tv/app.html';
  });

  // ---- Phone: camera, then the mobile web pages of lumo-tv.com -------------------------
  const P = window.PHONE.mount(document.querySelector('.stage.phone'));
  const browser = (url, body, foot) => `<div class="br-bar"><span class="br-url">🔒 ${url}</span><span class="br-more">⋯</span></div>
    <div class="ph-scroll web"><div class="web-head"><span class="logo-s">L</span>Lumo</div>${body}</div>${foot ? `<div class="ph-foot">${foot}</div>` : ''}`;
  const busy = (btn, label) => { btn.disabled = true; btn.innerHTML = `<span class="spin"></span>${label || ''}`; };
  const note = (page, kind, html) => { const n = page.querySelector('.form-note'); n.className = `note form-note ${kind}`; n.innerHTML = html; n.hidden = false; };
  const fieldErr = (page, name, msg) => { const f = page.querySelector(`[data-field="${name}"]`); f.classList.add('err'); f.querySelector('.msg').innerHTML = msg; };
  const clearErr = (page) => { page.querySelectorAll('.field.err').forEach((f) => { f.classList.remove('err'); f.querySelector('.msg').innerHTML = f.dataset.help || ''; }); const n = page.querySelector('.form-note'); if (n) n.hidden = true; };
  const field = (name, label, type, o = {}) => `<div class="field" data-field="${name}" data-help="${esc(o.help || '')}"><label for="f-${name}">${label}</label>
    <input id="f-${name}" name="${name}" type="${type}" ${o.value ? `value="${esc(o.value)}"` : ''} ${o.ph ? `placeholder="${esc(o.ph)}"` : ''} autocomplete="off" ${o.cls ? `class="${o.cls}"` : ''}>
    ${type === 'password' ? '<button class="ph-icon eye" data-tap="eye" aria-label="Afficher">◉</button>' : ''}<div class="msg">${o.help || ''}</div></div>`;
  const val = (page, n) => page.querySelector(`[name="${n}"]`).value.trim();
  const setPage = (id) => { web.page = id; PROTO.refreshNotes(); };

  function camera() {
    setPage('camera');
    P.reset(`<div class="cam"><div class="cam-view"><div class="cam-tv"><div class="cam-qr">${window.QR.html(tv.code.charCodeAt(0) * 31 + tv.code.charCodeAt(7))}</div></div>
        <div class="cam-frame"></div></div>
      <button class="cam-pill" data-tap="scan" hidden><b>lumo-tv.com</b><span>Ouvrir « Activer un téléviseur »</span></button>
      <p class="cam-help">Appareil photo du téléphone, pointé vers le téléviseur</p>
      <button class="ph-link cam-manual" data-tap="manual">Pas d'appareil photo ? Ouvrir lumo-tv.com/activate</button></div>`,
    { onShow(page) { setTimeout(() => { const p = page.querySelector('.cam-pill'); if (p) p.hidden = false; }, 1100); } });
  }
  P.on('scan', () => { web.code = tv.code; openActivate(); });
  P.on('manual', () => { web.code = ''; openActivate(); });
  P.on('eye', (el) => { const i = el.parentElement.querySelector('input'); i.type = i.type === 'password' ? 'text' : 'password'; });

  function openActivate() { if (web.signedIn) activatePage(); else loginPage(); }

  function loginPage() {
    setPage('login');
    const next = `/login?next=/activate${web.code ? `?code=${web.code}` : ''}`;
    P.go(browser(`lumo-tv.com${next}`, `<h1 class="ph-h1">Connectez-vous pour activer votre téléviseur</h1>
      ${web.code ? `<div class="note"><b>Code ${fmt(web.code)} conservé.</b> Vous reviendrez à l'activation juste après.</div>` : ''}
      <div class="note form-note" hidden></div>
      ${field('email', 'Adresse e-mail', 'email', { value: web.email })}${field('password', 'Mot de passe', 'password')}
      <p style="text-align:right;margin:-4px 0 18px"><button class="ph-link" data-tap="forgot">Mot de passe oublié ?</button></p>`,
    `<button class="pbtn primary" data-tap="login">Se connecter</button>
     <p class="ph-small" style="text-align:center;margin:6px 0 0">Pas encore de compte ? <button class="ph-link" data-tap="toRegister">Créer un compte</button></p>`), {});
  }
  P.on('login', (btn, page) => {
    clearErr(page);
    const email = val(page, 'email'); const pw = val(page, 'password');
    if (!/^\S+@\S+\.\S+$/.test(email)) { fieldErr(page, 'email', 'Saisissez une adresse e-mail complète'); return; }
    if (!pw) { fieldErr(page, 'password', 'Saisissez votre mot de passe'); return; }
    busy(btn);
    setTimeout(() => {
      btn.disabled = false; btn.textContent = 'Se connecter';
      if (S.rateLimited) { note(page, 'err', '<b>Trop de tentatives.</b> Réessayez dans une minute.'); return; }
      if (S.badCredentials) { note(page, 'err', '<b>Adresse ou mot de passe incorrect.</b> Le message ne dit pas lequel : c\'est volontaire.'); return; }
      web.signedIn = true; web.email = email; web.name = email.split('@')[0].replace(/[._-].*/, '').replace(/^./, (c) => c.toUpperCase());
      activatePage(true);
    }, 700);
  });
  P.on('forgot', (b, page) => {
    setPage('forgot');
    const email = val(page, 'email');
    P.go(browser('lumo-tv.com/mot-de-passe-oublie', `<h1 class="ph-h1">Mot de passe oublié</h1><p class="ph-lead">Recevez un lien pour en choisir un nouveau. Vos sessions ouvertes seront fermées.</p>
      ${field('email', 'Adresse e-mail', 'email', { value: email })}<div class="note form-note" hidden></div>`, '<button class="pbtn primary" data-tap="sendReset">Envoyer le lien</button>'), { back: true });
  });
  P.on('sendReset', (btn, page) => {
    busy(btn);
    setTimeout(() => { btn.disabled = false; btn.textContent = 'Envoyer le lien'; note(page, 'ok', `<b>C'est parti.</b> Si un compte existe pour ${esc(val(page, 'email') || 'cette adresse')}, un e-mail vient d'être envoyé. Le lien est valable une heure.`); }, 700);
  });
  P.on('toRegister', (b, page) => { web.email = val(page, 'email'); registerPage(); });

  function registerPage() {
    setPage('register');
    P.go(browser('lumo-tv.com/inscription', `<h1 class="ph-h1">Créer votre compte</h1><p class="ph-lead">Gratuit. Il sert sur le téléviseur, le téléphone et le web.</p>
      <div class="note form-note" hidden></div>
      ${field('name', 'Prénom ou pseudo <span class="ph-small">· facultatif</span>', 'text', { help: 'Pour vous saluer sur le téléviseur.' })}
      ${field('email', 'Adresse e-mail', 'email', { value: web.email })}
      ${field('password', 'Mot de passe', 'password')}
      <div class="meter"><i></i><i></i><i></i></div>
      <div class="rules"><span data-rule="len">○ 10 caractères au moins</span><span data-rule="strong">○ Difficile à deviner : évitez les mots et suites courants</span></div>
      <label class="check"><input type="checkbox" name="terms"><span>J'accepte les <button class="ph-link" data-tap="terms">conditions d'utilisation</button> et la <button class="ph-link" data-tap="terms">politique de confidentialité</button>.</span></label>`,
    '<button class="pbtn primary" data-tap="register">Créer mon compte</button>'), {
      back: true,
      onShow(page) {
        const pw = page.querySelector('[name="password"]');
        pw.addEventListener('input', () => {
          const v = pw.value;
          const score = v.length < 10 ? (v.length ? 1 : 0) : /\d/.test(v) && /[A-Za-z]/.test(v) && new Set(v).size > 6 ? 3 : 2;
          page.querySelectorAll('.meter i').forEach((m, i) => { m.className = i < score ? `on s${score}` : ''; });
          page.querySelector('[data-rule="len"]').className = v.length >= 10 ? 'ok' : '';
          page.querySelector('[data-rule="len"]').textContent = `${v.length >= 10 ? '✓' : '○'} 10 caractères au moins`;
          page.querySelector('[data-rule="strong"]').className = score === 3 ? 'ok' : '';
          page.querySelector('[data-rule="strong"]').textContent = `${score === 3 ? '✓' : '○'} Difficile à deviner : évitez les mots et suites courants`;
        });
      },
    });
  }
  P.on('terms', () => P.sheet('<h3 style="margin:0 0 8px">Conditions d\'utilisation</h3><p class="ph-lead">Le texte s\'ouvrirait ici, sans quitter le formulaire. (Contenu non reproduit dans le prototype.)</p><button class="pbtn" data-tap="__sheet">Fermer</button>'));
  P.on('register', (btn, page) => {
    clearErr(page);
    const email = val(page, 'email'); const pw = page.querySelector('[name="password"]').value;
    let bad = false;
    if (!/^\S+@\S+\.\S+$/.test(email)) { fieldErr(page, 'email', 'Saisissez une adresse e-mail complète'); bad = true; }
    if (pw.length < 10) { fieldErr(page, 'password', `Encore ${10 - pw.length} caractère${10 - pw.length > 1 ? 's' : ''} au moins`); bad = true; }
    if (bad) return;
    busy(btn);
    setTimeout(() => {
      btn.disabled = false; btn.textContent = 'Créer mon compte';
      if (S.registrationClosed) { note(page, 'warn', '<b>Les inscriptions sont fermées pour le moment.</b> Ce service n\'accepte pas de nouveau compte ; réessayez plus tard.'); return; }
      if (S.rateLimited) { note(page, 'err', '<b>Trop de tentatives.</b> Réessayez dans une minute.'); return; }
      if (S.emailTaken) { fieldErr(page, 'email', 'Un compte existe déjà avec cette adresse. <button class="ph-link" data-tap="toLogin">Se connecter</button>'); return; }
      if (S.weakPassword) { fieldErr(page, 'password', 'Ce mot de passe est trop facile à deviner, même s\'il est assez long. Ajoutez des mots sans lien entre eux.'); return; }
      web.signedIn = true; web.email = email;
      web.name = val(page, 'name') || email.split('@')[0].replace(/[._-].*/, '').replace(/^./, (c) => c.toUpperCase());
      activatePage(true);
      P.toast(`Compte créé. Un e-mail de confirmation est parti à ${email} ; rien ne presse.`);
    }, 900);
  });
  P.on('toLogin', () => { P.back(); });

  function activatePage(replaceStack) {
    setPage('activate');
    const html = browser(`lumo-tv.com/activate${web.code ? `?code=${web.code}` : ''}`, `<h1 class="ph-h1">Activer un téléviseur</h1>
      <p class="ph-lead">Connecté en tant que <b>${esc(web.email)}</b>. Vérifiez que ce code est celui qu'affiche le téléviseur.</p>
      <div class="note form-note" hidden></div>
      ${field('code', 'Code du téléviseur', 'text', { value: web.code ? fmt(web.code) : '', ph: 'XXXX-XXXX', cls: 'code', help: '8 caractères. Majuscules, espaces et tirets ne comptent pas.' })}`,
    '<button class="pbtn primary" data-tap="activate">Activer ce téléviseur</button>');
    const o = { onShow(page) {
      const i = page.querySelector('[name="code"]');
      i.addEventListener('input', () => { const c = clean(i.value); i.value = c.length > 4 ? fmt(c) : c; });
    } };
    if (replaceStack) P.reset(html, o); else P.go(html, o);
  }
  P.on('activate', (btn, page) => {
    clearErr(page);
    const c = clean(val(page, 'code'));
    if (c.length < 8) { fieldErr(page, 'code', `Il manque ${8 - c.length} caractère${8 - c.length > 1 ? 's' : ''}`); return; }
    busy(btn);
    setTimeout(() => {
      btn.disabled = false; btn.textContent = 'Activer ce téléviseur';
      if (S.rateLimited) { note(page, 'err', '<b>Trop d\'essais.</b> Attendez une minute avant de réessayer.'); return; }
      if (S.deviceLimit) { note(page, 'warn', '<b>Votre compte a atteint son nombre d\'appareils.</b> Déconnectez un appareil que vous n\'utilisez plus, puis réessayez. <button class="ph-link" data-tap="devices">Voir mes appareils</button>'); return; }
      if (S.codeUsed && c === tv.code) { note(page, 'err', '<b>Ce code a déjà servi.</b> Le téléviseur est peut-être déjà activé ; sinon, relancez Lumo dessus pour obtenir un nouveau code.'); return; }
      if (c !== tv.code) {
        if (tv.old.includes(c)) { fieldErr(page, 'code', 'Ce code a expiré. Le téléviseur en affiche déjà un nouveau : saisissez-le.'); page.querySelector('[name="code"]').value = ''; return; }
        fieldErr(page, 'code', 'Ce code ne correspond à aucun téléviseur. Vérifiez les 8 caractères affichés à l\'écran.');
        return;
      }
      approve();
      successPage();
    }, 700);
  });
  P.on('devices', () => P.toast('lumo-tv.com/appareils : liste des appareils, avec « Déconnecter ».'));

  function successPage() {
    setPage('success');
    P.reset(browser('lumo-tv.com/activate', `<div style="text-align:center;padding-top:30px">
        <div class="ok-badge">✓</div><h1 class="ph-h1">Téléviseur activé</h1>
        <p class="ph-lead"><b>Téléviseur du salon</b> · Android TV<br>Il s'ouvre sur votre compte dans quelques secondes.</p></div>
      <div class="card-p"><div class="ph-kicker" style="margin-bottom:6px">Étape suivante</div><b>Ajoutez votre source</b>
        <p class="ph-small" style="margin:4px 0 0">Lumo ne fournit aucune chaîne : il lit l'abonnement IPTV que vous avez déjà (M3U ou Xtream).</p></div>`,
    `<a class="pbtn primary" href="source.html" style="text-decoration:none">Ajouter une source</a>
     <button class="pbtn ghost" data-tap="simSource">Simuler : source ajoutée</button>`), {});
  }
  P.on('simSource', () => { PROTO.setState('sourceAdded', true); P.toast('Source ajoutée (simulation). Sur le téléviseur : « Vérifier maintenant ».'); });

  // ---- Harness -------------------------------------------------------------------------------
  const PHONE_NOTES = {
    camera: ['Le téléphone scanne le QR code du téléviseur avec son appareil photo : la page d\'activation s\'ouvre avec le code déjà rempli.', 'Sans appareil photo, l\'adresse courte est affichée sur le téléviseur.', NEW('l\'application Lumo du téléphone pourrait scanner elle-même ce code ; aujourd\'hui la validation se fait sur le web uniquement.')],
    login: ['Une personne non connectée est d\'abord envoyée à la connexion ; le code est conservé et elle revient à l\'activation juste après.', 'Erreur de connexion volontairement générique : on ne dit pas si l\'adresse existe.', 'Mot de passe oublié : la réponse est la même que le compte existe ou non.'],
    forgot: ['Réponse identique qu\'un compte existe ou non (pas de fuite d\'adresses).'],
    register: ['Prénom facultatif, adresse, mot de passe : rien d\'autre.', '10 caractères au moins, vérifiés tout de suite ; la solidité est jugée par le serveur, d\'où un refus possible même au-delà de 10 caractères — le message dit alors pourquoi.', 'L\'e-mail de confirmation part, mais rien n\'attend qu\'on clique dessus.', 'Case des conditions : S16B-09, sur une branche pas encore fusionnée ; elle ne bloque pas l\'inscription (une bannière la redemande plus tard).'],
    activate: ['Le code est rempli depuis le QR ; à la main, majuscules, espaces et tirets ne comptent pas, le tiret s\'ajoute tout seul.', 'Chaque refus a son message : code inconnu, expiré (le téléviseur en affiche déjà un autre), déjà utilisé, trop d\'appareils, trop d\'essais.'],
    success: ['Le nom du téléviseur activé est affiché (prévu : la page web actuelle ne le montre pas encore).', 'La suite est proposée tout de suite : ajouter une source.'],
  };
  const TV_NOTES = {
    code: ['Rien n\'est sélectionnable : le téléviseur attend, la télécommande ne sert à rien ici.', 'Code de 8 caractères en 4 + 4, sans lettres ambiguës (pas de I, L, O, 0, 1) ; valable 10 minutes, compte à rebours visible.', 'À expiration, un nouveau code remplace l\'ancien sans rien demander ; « Nouveau code » signale le changement, pour qui était en train de le recopier.', NEW('après une panne, réessayer seul. L\'application demande de la relancer.'), 'Le téléviseur interroge le service toutes les 5 s : l\'activation se voit au plus 5 s après la validation.'],
    checking: ['Transition courte entre la validation et le compte.'],
    welcome: [NEW('écran de transition ; l\'application s\'ouvre directement.'), 'Le téléviseur salue la personne par son prénom et dit sous quel nom il est enregistré.'],
    needsSource: ['Compte sans source : le téléviseur explique ce qu\'est une source et où l\'ajouter (le téléphone).', '« Vérifier maintenant » relit les sources du compte : rien ne les relit tout seul.', NEW('vérifier aussi toutes les 10 s, sans rien appuyer.')],
    found: [NEW('écran d\'annonce ; l\'application ouvre directement l\'accueil.'), 'La source trouvée est annoncée avec ce qu\'elle contient ; « Ouvrir Lumo » mène à l\'application (prototype complet).'],
  };

  PROTO.init({
    devices: [{ sel: '.stage.tv', width: 1920, height: 1080 }, { sel: '.stage.phone', width: 390, height: 844 }],
    title: 'Parcours — inscription et activation du téléviseur',
    states: [
      { id: 'proposals', label: 'Montrer ce qui n\'est pas livré', group: 'Propositions', help: 'Accueil par le prénom, vérification toutes les 10 s, reprise après une panne' },
      { id: 'shortCode', label: 'Code du téléviseur valable 20 s (pour voir le renouvellement)', group: 'Téléviseur' },
      { id: 'tvOffline', label: 'Téléviseur hors ligne', group: 'Téléviseur' },
      { id: 'sourceAdded', label: 'Une source a été ajoutée depuis le téléphone', group: 'Téléviseur' },
      { id: 'emailTaken', label: 'Inscription : adresse déjà utilisée', group: 'Réponses du service' },
      { id: 'weakPassword', label: 'Inscription : mot de passe jugé trop faible', group: 'Réponses du service' },
      { id: 'registrationClosed', label: 'Inscription : inscriptions fermées', group: 'Réponses du service' },
      { id: 'badCredentials', label: 'Connexion : identifiants refusés', group: 'Réponses du service' },
      { id: 'codeUsed', label: 'Activation : code déjà utilisé', group: 'Réponses du service' },
      { id: 'deviceLimit', label: 'Activation : nombre d\'appareils atteint', group: 'Réponses du service' },
      { id: 'rateLimited', label: 'Trop de tentatives', group: 'Réponses du service' },
    ],
    onState(state, changed) {
      if (changed === 'shortCode') { newCode(); renderTv(); }
      if (changed === 'tvOffline') renderTv();
      if (changed === 'sourceAdded' && S.proposals && state.sourceAdded && tv.mode === 'needsSource') setTimeout(() => checkSource(false), 1500);
      if (changed === 'proposals') {
        if (!S.proposals && (tv.mode === 'welcome' || tv.mode === 'found')) tv.mode = 'needsSource';
        renderTv();
      }
      if (!changed) { tv.mode = 'code'; tv.old = []; tv.renewed = false; newCode(); renderTv(); web.signedIn = false; camera(); }
    },
    spec(el) { return el && el.dataset.act === 'check' ? { title: 'Vérifier maintenant', keys: { 'OK': 'relit les sources du compte tout de suite' } } : null; },
    screenSpec() {
      return { title: 'Inscription et activation', notes: [
        '<b>Téléviseur</b>', ...(TV_NOTES[tv.mode] || []),
        '<b>Téléphone</b>', ...(PHONE_NOTES[web.page] || []),
        'Ordre visé : compte → activation du téléviseur → source. Le compte peut aussi exister déjà : « Se connecter ».',
      ] };
    },
  });
  FOCUS.init(tvEl);
  FOCUS.onBack = () => {};
  newCode();
  renderTv();
  camera();
})();
