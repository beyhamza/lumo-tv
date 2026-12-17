/*
 * Lumo prototype — Android TV, step 5: Réglages.
 *
 * Faithful to what the TV app does today (apps/android/feature/settings) and to the
 * product decisions: no subscription screen, other devices and source editing are
 * handled on the phone or the web (the TV shows how to get there), no parental
 * control in v1. Proposals beyond that are marked as such in the annotations.
 */
(function () {
  'use strict';

  const D = window.LUMO;
  const T = window.TV;
  const { S, $, esc } = T;

  const NEW = (t) => `<b style="color:var(--violet)">Proposition :</b> ${t}`;
  const SUB_LANGS = ['Français', 'Anglais', 'Espagnol', 'Allemand', 'Italien', 'Portugais', 'Néerlandais', 'Arabe', 'Turc', 'Polonais', 'Russe', 'Chinois'];

  // Preferences read by the players (vod.js, live.js).
  T.prefs = { audio: 'Langue d\'origine', subsOn: false, subsLang: 'Français', subSize: 'Moyenne', autoNext: true, preview: true, lang: 'Français' };

  const st = { sec: 'account', refreshedAt: {}, refreshing: {}, srcState: {} };
  const sources = () => (S.multiSource ? D.sources : D.sources.slice(0, 1));
  const srcStatus = (s) => {
    if (st.refreshing[s.id] != null) return 'sync';
    if (S.sourceError && s.id === T.app.sourceId) return 'err';
    if (S.syncing && s.id === 'src1') return 'sync';
    return 'ok';
  };

  const SECS = [
    { id: 'account', label: 'Compte et appareils', ic: '◉' },
    { id: 'sources', label: 'Mes sources', ic: '≡' },
    { id: 'playback', label: 'Lecture', ic: '▶' },
    { id: 'app', label: 'Application', ic: '◐' },
    { id: 'help', label: 'Aide et informations', ic: '?' },
  ];

  // ---- Rows ---------------------------------------------------------------------------
  function row(o) {
    const right = o.tog != null ? `<span class="tog${o.tog ? ' on' : ''}"></span>`
      : `${o.val ? `<span class="val">${o.val}</span>` : ''}${o.chev ? '<span class="chev">›</span>' : ''}`;
    return `<div class="st-row${o.danger ? ' danger' : ''}${o.static ? ' static' : ''}"${o.static ? '' : ` data-f data-kind="${o.kind || 'st-row'}" data-key="${o.key}" data-act="${o.act}"`}${o.spec ? ` data-spec="${esc(o.spec)}"` : ''}>
      <span class="lbl"><b>${o.label}</b>${o.sub ? `<small>${o.sub}</small>` : ''}</span>${right}</div>`;
  }

  function accountSec() {
    const a = D.account;
    const devs = S.offline
      ? row({ key: 'dev:retry', act: 'stretry', label: 'Impossible de charger vos appareils', sub: 'Le téléviseur est hors ligne. La liste se chargera dès le retour de la connexion.', val: 'Réessayer', chev: true })
      : a.devices.map((d) => row({ key: `dev:${d.id}`, act: d.current ? 'stthis' : `stdev:${d.id}`, kind: 'st-dev',
        label: `${esc(d.name)}${d.current ? ' <span class="sub" style="color:var(--cyan);font-size:19px;margin-left:10px">Ce téléviseur</span>' : ''}`,
        sub: `${d.platform} · ${d.current ? 'actif maintenant' : `vu ${d.lastSeen}`}`, chev: !d.current })).join('');
    return `<h2>Compte et appareils</h2>
      <div class="acc"><div class="av">${a.name[0]}</div><div class="who"><b>${esc(a.name)}</b><span>${esc(a.email)}</span></div></div>
      <div class="st-group">Appareils connectés</div><div class="st-rows">${devs}</div>
      <div class="st-group">Ce téléviseur</div><div class="st-rows">
        ${row({ key: 'acc:out', act: 'stsignout', label: 'Se déconnecter de ce téléviseur', sub: 'Vos listes, favoris et positions restent sur votre compte.' })}
        ${row({ key: 'acc:del', act: 'stdelete', label: 'Supprimer le compte', sub: 'Définitif : compte, sources et historique sur tous les appareils.', danger: true })}
      </div>`;
  }

  function sourceRow(s) {
    const stt = srcStatus(s);
    const active = s.id === T.app.sourceId;
    const pr = st.refreshing[s.id];
    const state = stt === 'err' ? '<span class="src-state err"><i></i>Ne répond plus</span>'
      : stt === 'sync' ? (pr != null ? `<span class="src-state sync"><i></i>Actualisation… <span class="bar"><i style="width:${pr}%"></i></span></span>` : '<span class="src-state sync"><i></i>Premier téléchargement</span>')
      : `<span class="src-state"><i></i>À jour · ${st.refreshedAt[s.id] ? 'actualisée à l\'instant' : s.lastSync}</span>`;
    const counts = `${s.counts.channels.toLocaleString('fr-FR')} chaînes${s.counts.films ? ` · ${s.counts.films} films · ${s.counts.series} séries` : ''}`;
    return `<div class="st-row" data-f data-kind="st-src" data-key="src:${s.id}" data-act="stsrc:${s.id}">
      <span class="lbl"><b>${esc(s.name)}${active ? ' <span style="color:var(--cyan);font-size:19px;margin-left:10px">Active</span>' : ''}</b><small>${s.type} · ${counts}</small></span>${state}<span class="chev">›</span></div>`;
  }
  function sourcesSec() {
    const list = sources();
    const err = S.sourceError ? `<div class="src-err"><b>« ${esc(T.source().name)} » ne répond plus.</b> Le serveur de votre fournisseur refuse la connexion : identifiants refusés ou abonnement expiré chez lui. Le catalogue déjà téléchargé reste consultable. Si vos identifiants ont changé, modifiez la source depuis votre téléphone.</div>` : '';
    return `<h2>Mes sources</h2><p class="st-lead">La source active fournit les chaînes, les films et les séries de ce téléviseur. ${list.length > 1 ? 'Chaque appareil choisit la sienne.' : ''}</p>
      ${err}<div class="st-rows" style="margin-top:18px">${list.map(sourceRow).join('')}</div>
      <div class="st-group">Gérer</div><div class="st-rows">
        ${row({ key: 'src:add', act: 'stqr:add', label: 'Ajouter une source', sub: 'M3U ou Xtream, depuis votre téléphone ou lumo-tv.com : saisir une adresse et un mot de passe à la télécommande est trop pénible.', chev: true })}
        ${row({ key: 'src:edit', act: 'stqr:edit', label: 'Renommer, modifier ou supprimer une source', sub: 'Identifiants, guide des programmes (XMLTV), actualisation automatique : sur le téléphone ou le web.', chev: true })}
      </div>`;
  }

  function playbackSec() {
    const p = T.prefs;
    return `<h2>Lecture</h2><p class="st-lead">Ces choix s'appliquent à chaque nouvelle lecture. Pendant la lecture, la touche Menu change l'audio et les sous-titres du titre en cours seulement.</p>
      <div class="st-rows">
        ${row({ key: 'pb:audio', act: 'stchoose:audio', label: 'Langue audio préférée', sub: 'Utilisée quand le titre la propose.', val: p.audio, chev: true })}
        ${row({ key: 'pb:subs', act: 'sttoggle:subsOn', label: 'Sous-titres', sub: p.subsOn ? 'Affichés quand le titre en propose dans la langue choisie.' : 'Désactivés par défaut.', tog: p.subsOn })}
        ${p.subsOn ? row({ key: 'pb:subl', act: 'stchoose:subsLang', label: 'Langue des sous-titres', val: p.subsLang, chev: true }) : ''}
        ${p.subsOn ? row({ key: 'pb:size', act: 'stchoose:subSize', kind: 'st-new', label: 'Taille des sous-titres', val: p.subSize, chev: true }) : ''}
        ${row({ key: 'pb:next', act: 'sttoggle:autoNext', label: 'Épisode suivant automatique', sub: p.autoNext ? 'L\'épisode suivant démarre après un décompte pendant le générique.' : 'Une carte propose l\'épisode suivant, sans le lancer.', tog: p.autoNext })}
        ${row({ key: 'pb:prev', act: 'sttoggle:preview', kind: 'st-new', label: 'Aperçu vidéo dans le Direct', sub: 'La chaîne sous le focus se lance, son coupé, après un court instant.', tog: p.preview })}
        ${row({ static: true, label: 'Qualité vidéo', sub: 'Choisie par la source ; si elle en propose plusieurs, le choix se fait dans le lecteur pour le titre en cours.' })}
      </div>`;
  }

  function appSec() {
    return `<h2>Application</h2><div class="st-rows">
      ${row({ key: 'app:lang', act: 'stchoose:lang', label: 'Langue de l\'interface', val: T.prefs.lang, chev: true })}
      ${row({ static: true, label: 'Version', sub: 'Lumo 0.4.0 pour Android TV · prototype de l\'interface' })}
    </div>`;
  }

  function helpSec() {
    return `<h2>Aide et informations</h2><p class="st-lead">Ces pages se lisent mieux sur un téléphone : chaque ligne affiche un code à scanner.</p><div class="st-rows">
      ${row({ key: 'help:guides', act: 'stqr:guides', label: 'Guides d\'utilisation', sub: 'lumo-tv.com/aide', chev: true })}
      ${row({ key: 'help:priv', act: 'stqr:privacy', label: 'Confidentialité', sub: 'lumo-tv.com/confidentialite', chev: true })}
      ${row({ key: 'help:del', act: 'stqr:deletion', label: 'Supprimer mes données', sub: 'lumo-tv.com/suppression-du-compte', chev: true })}
      ${row({ static: true, label: 'Lumo ne fournit aucune chaîne ni aucun contenu', sub: 'L\'application lit les sources que vous ajoutez. Leur contenu relève de votre fournisseur.' })}
    </div>`;
  }
  const SEC_HTML = { account: accountSec, sources: sourcesSec, playback: playbackSec, app: appSec, help: helpSec };

  function render(screen) {
    screen.classList.add('settings');
    screen.innerHTML = `<h1 class="st-title">Réglages</h1>
      <div class="st-cats live-cats" data-zone="st-cats" data-axis="y" data-entry=".is-sel">${SECS.map((s) => `
        <div class="cat${s.id === st.sec ? ' is-sel' : ''}" data-f data-kind="st-cat" data-sec="${s.id}" data-key="sc:${s.id}" data-right=".st-body [data-f]">
          <span><span class="ic">${s.ic}</span>${s.label}</span>${s.id === 'sources' && S.sourceError ? '<span class="badge">!</span>' : ''}</div>`).join('')}</div>
      <div class="st-vp"><div class="st-body" data-zone="st-body">${SEC_HTML[st.sec]()}</div></div>`;
  }
  function showSec(id) {
    if (id === st.sec) return;
    st.sec = id;
    document.querySelectorAll('.st-cats .cat').forEach((c) => c.classList.toggle('is-sel', c.dataset.sec === id));
    const body = $('.st-body');
    body.style.transform = '';
    body.innerHTML = SEC_HTML[id]();
  }
  // Re-render the open section, keeping the focus on the same row.
  function refresh(key) {
    const body = $('.st-body');
    if (!body || T.app.dest !== 'settings') return;
    const cur = FOCUS.current;
    const k = key || (cur && body.contains(cur) ? cur.dataset.key : null);
    body.innerHTML = SEC_HTML[st.sec]();
    if (k && !T.layers.length) FOCUS.to(`[data-key="${k}"]`);
  }
  function scrollBody(el) {
    const body = el.closest('.st-body');
    const vp = body.parentElement;
    const y = el.offsetTop + el.offsetHeight - (vp.clientHeight - 60);
    body.style.transform = `translateY(${-Math.max(0, y)}px)`;
  }

  T.SCREENS.settings = {
    render,
    focus() { FOCUS.to(`[data-key="sc:${st.sec}"]`); },
    onFocus(el) {
      if (el.dataset.kind === 'st-cat') { clearTimeout(st.catT); st.catT = setTimeout(() => showSec(el.dataset.sec), 200); }
      if (el.closest('.st-body')) scrollBody(el);
    },
    spec() {
      const notes = {
        account: ['L\'adresse e-mail est affichée, pas modifiable ici.', 'Les autres appareils sont listés avec leur dernière activité. Les déconnecter se fait sur le téléphone ou le web (décision 0.2.0) : la ligne l\'explique et affiche un code à scanner au lieu d\'un bouton qui ne mène nulle part.', 'Se déconnecter et Supprimer le compte demandent confirmation, « Annuler » sous le focus.', 'Aucun écran d\'abonnement : Premium est hors du périmètre actuel.'],
        sources: ['L\'état de chaque source est lisible sans l\'ouvrir : à jour, actualisation en cours, ne répond plus.', 'OK sur une source : l\'utiliser, l\'actualiser, et en cas d\'erreur la cause en clair.', 'Ajouter et modifier une source se fait sur le téléphone ou le web (décision US-024) : un code à scanner y mène directement.'],
        playback: ['Mêmes réglages qu\'aujourd\'hui : langue audio, sous-titres et leur langue, épisode suivant automatique.', NEW('taille des sous-titres, avec un aperçu.'), NEW('l\'aperçu vidéo du Direct (étape 2) se désactive ici.'), 'La qualité se choisit dans le lecteur, pour le titre en cours.'],
        app: ['Langue de l\'interface : français ou anglais.'],
        help: ['Les adresses sont affichées en clair et en code à scanner ; pas de navigateur sur le téléviseur.', 'Pas de contrôle parental en v1 (hors périmètre, docs/backlog/dette.md).'],
      };
      return { title: 'Réglages', notes: ['Deux colonnes : les sections à gauche (la section suit le focus), leur contenu à droite.', '▶ depuis une section entre dans son contenu ; Retour depuis le contenu revient à la section.', ...notes[st.sec]] };
    },
  };

  // ---- Dialogs ---------------------------------------------------------------------------
  function qrPattern(seed) {
    let a = seed;
    const r = () => { a = (a * 1103515245 + 12345) & 0x7fffffff; return a / 0x7fffffff; };
    const cells = [];
    for (let y = 0; y < 21; y++) {
      for (let x = 0; x < 21; x++) {
        const finder = (fx, fy) => x >= fx && x < fx + 7 && y >= fy && y < fy + 7;
        let on;
        if (finder(0, 0) || finder(14, 0) || finder(0, 14)) {
          const fx = x < 7 ? 0 : 14; const fy = y < 7 ? 0 : 14;
          const dx = x - fx; const dy = y - fy;
          on = dx === 0 || dx === 6 || dy === 0 || dy === 6 || (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4);
        } else on = r() > 0.52;
        cells.push(`<i${on ? '' : ' class="o"'}></i>`);
      }
    }
    return cells.join('');
  }
  const QR = {
    add: ['Ajouter une source', 'Sur votre téléphone, ouvrez l\'application Lumo ou <b>lumo-tv.com</b>, rubrique Sources. La nouvelle source apparaîtra ici dès qu\'elle est enregistrée.', 'lumo-tv.com/sources'],
    edit: ['Modifier une source', 'Renommer, changer les identifiants, ajouter un guide des programmes (XMLTV) ou supprimer une source : sur le téléphone ou <b>lumo-tv.com</b>, rubrique Sources.', 'lumo-tv.com/sources'],
    device: ['Déconnecter un appareil', 'Sur votre téléphone ou <b>lumo-tv.com</b>, rubrique Appareils. L\'appareil déconnecté devra être activé de nouveau.', 'lumo-tv.com/appareils'],
    guides: ['Guides d\'utilisation', 'Les guides pas à pas, sur votre téléphone.', 'lumo-tv.com/aide'],
    privacy: ['Confidentialité', 'Ce que Lumo enregistre, et pourquoi.', 'lumo-tv.com/confidentialite'],
    deletion: ['Supprimer mes données', 'La marche à suivre pour supprimer votre compte et vos données.', 'lumo-tv.com/suppression-du-compte'],
  };
  function qrDialog(id, extra) {
    const [title, text, url] = QR[id];
    T.openLayer(`<div class="dialog" style="width:1060px"><h3>${title}</h3>${extra || ''}<div class="qr"><div class="qr-code">${qrPattern(url.length * 7919)}</div>
      <div><p>${text}</p><div class="detail" style="color:var(--text-muted)">Ou saisissez</div><div class="code">${url}</div>
      <div class="actions" data-zone="qr" data-axis="x"><div class="btn primary" data-f data-kind="dialog" data-act="close">Terminé</div></div></div></div></div>`);
  }
  function choose(key) {
    const C = {
      audio: ['Langue audio préférée', ['Langue d\'origine', 'Français', 'Anglais', 'Espagnol', 'Allemand', 'Italien']],
      subsLang: ['Langue des sous-titres', SUB_LANGS],
      subSize: ['Taille des sous-titres', ['Petite', 'Moyenne', 'Grande', 'Très grande']],
      lang: ['Langue de l\'interface', ['Français', 'English']],
    }[key];
    const size = { Petite: 26, Moyenne: 34, Grande: 44, 'Très grande': 54 };
    const prev = key === 'subSize' ? `<div class="sub-prev"><span style="font-size:${size[T.prefs.subSize]}px">— Le signal revient toutes les nuits.</span></div>` : '';
    const wrap = T.openLayer(`<div class="panel"><div class="detail kicker">Réglages</div><h3>${C[0]}</h3>
      <div class="sched-vp"><div class="list" data-zone="stc" data-axis="y">${C[1].map((v) => `
        <div class="item" data-f data-kind="st-opt" data-act="stset:${key}:${v}" data-key="so:${v}" data-val="${esc(v)}"><span class="ic">${T.prefs[key] === v ? '✓' : ''}</span>${v}</div>`).join('')}</div></div>${prev}</div>`,
    { focus: `[data-key="so:${T.prefs[key]}"]` });
    if (key === 'subSize') wrap.dataset.preview = '1';
  }

  function sourcePanel(id) {
    const s = D.sources.find((x) => x.id === id);
    const active = s.id === T.app.sourceId;
    const stt = srcStatus(s);
    const ago = st.refreshedAt[id] ? Math.round((Date.now() - st.refreshedAt[id]) / 1000) : null;
    const items = [];
    if (!active) items.push(['✓', 'Utiliser cette source sur ce téléviseur', `stuse:${id}`]);
    items.push(['↻', stt === 'sync' && st.refreshing[id] != null ? 'Actualisation en cours…' : 'Actualiser maintenant', `strefresh:${id}`, ago != null && ago < 60 ? `possible dans ${60 - ago} s` : '']);
    items.push(['›', 'Modifier sur le téléphone', 'stqr:edit']);
    T.openLayer(`<div class="panel"><div class="detail kicker">${s.type}${active ? ' · active' : ''}</div><h3>${esc(s.name)}</h3>
      <p style="color:var(--text-2);margin:-18px 0 24px">${s.counts.channels.toLocaleString('fr-FR')} chaînes${s.counts.films ? `, ${s.counts.films} films, ${s.counts.series} séries` : ''}<br>Guide des programmes : ${s.type === 'M3U' ? 'aucun' : 'fourni par la source'}<br>Dernière actualisation : ${st.refreshedAt[id] ? 'à l\'instant' : s.lastSync}</p>
      ${stt === 'err' ? '<div class="src-err" style="margin:0 0 24px"><b>Identifiants refusés.</b> Le serveur répond, mais refuse la connexion. Vérifiez votre abonnement auprès de votre fournisseur, puis modifiez la source sur le téléphone si besoin.</div>' : ''}
      <div class="list" data-zone="srcp" data-axis="y">${items.map(([ic, l, a, sub]) => `<div class="item" data-f data-kind="option" data-act="${a}"><span class="ic">${ic}</span>${l}${sub ? `<span class="sub">${sub}</span>` : ''}</div>`).join('')}</div></div>`);
  }

  function signedOut(title, text) {
    while (T.layers.length) T.closeLayer(false);
    T.openLayer(`<div class="sheet-page" style="display:grid;place-items:center"><div style="text-align:center;max-width:1100px">
      <div class="mark" style="width:96px;height:96px;margin:0 auto 30px;border-radius:26px;display:grid;place-items:center;font-size:44px;font-weight:700;background:var(--brand);color:var(--on-accent)">L</div>
      <h1 style="font-size:56px;font-weight:600;margin:0 0 16px">${title}</h1><p style="color:var(--text-2);margin:0 0 20px">${text}</p>
      <p class="detail" style="color:var(--text-muted);margin:0 0 40px">La suite (activation du téléviseur par code) est le parcours « Inscription et activation », prototypé à part.</p>
      <div class="btn primary" data-f data-kind="dialog" data-act="stback">Revenir à l'application (simulation)</div></div></div>`, { className: 'is-sheet' });
  }

  // ---- Actions -----------------------------------------------------------------------------
  const A_ = T.ACTS;
  A_.stsec = (sec) => { st.sec = sec; while (T.layers.length) T.closeLayer(false); if (T.app.dest !== 'settings') { T.app.dest = 'settings'; T.render(); } else { T.render(); } FOCUS.to('.st-body [data-f]') || FOCUS.to(`[data-key="sc:${sec}"]`); };
  A_.stchoose = (key) => choose(key);
  A_.stset = (arg) => {
    const [key, v] = arg.split(/:(.*)/s);
    T.prefs[key] = v;
    T.closeLayer();
    refresh();
    const names = { audio: 'Langue audio', subsLang: 'Langue des sous-titres', subSize: 'Taille des sous-titres', lang: 'Langue de l\'interface' };
    T.toast(key === 'lang' && v !== 'Français' ? 'Interface en anglais : le prototype reste en français' : `${names[key]} : ${v}`);
  };
  A_.sttoggle = (key) => {
    T.prefs[key] = !T.prefs[key];
    refresh();
  };
  A_.stqr = (id) => { T.closeLayer && T.layers.length && T.layers[T.layers.length - 1].el.querySelector('.panel') && T.closeLayer(false); qrDialog(id); };
  A_.stdev = () => qrDialog('device', '<p>Cet appareil se déconnecte depuis votre téléphone ou le web.</p>');
  A_.stthis = () => T.toast('C\'est ce téléviseur. Pour le déconnecter : « Se déconnecter de ce téléviseur ».');
  A_.stretry = () => { if (S.offline) T.toast('Toujours hors ligne'); else refresh(); };
  A_.stsignout = () => {
    T.openLayer(`<div class="dialog"><h3>Se déconnecter de ce téléviseur ?</h3><p>Il faudra l'activer de nouveau avec un code pour utiliser Lumo. Vos listes, favoris et positions restent sur votre compte.</p>
      <div class="actions" data-zone="so" data-axis="x"><div class="btn primary" data-f data-kind="dialog" data-act="close">Annuler</div><div class="btn" data-f data-kind="dialog" data-act="stsignoutok">Se déconnecter</div></div></div>`);
  };
  A_.stsignoutok = () => signedOut('Ce téléviseur est déconnecté', 'Pour utiliser Lumo ici, il faudra l\'activer avec un code depuis votre téléphone.');
  A_.stdelete = () => {
    T.openLayer(`<div class="dialog" style="width:980px"><h3>Supprimer votre compte ?</h3>
      <p>Votre compte, vos sources, Ma liste, vos favoris et votre historique seront supprimés sur tous vos appareils. C'est définitif.</p>
      <div class="st-rows" data-zone="delpw" style="margin-bottom:30px"><div class="st-row" data-f data-kind="st-pw" data-act="stpw" data-key="del:pw"><span class="lbl"><b>Mot de passe</b><small class="pw">OK pour le saisir</small></span></div></div>
      <div class="actions" data-zone="del" data-axis="x"><div class="btn primary" data-f data-kind="dialog" data-act="close">Annuler</div><div class="btn" data-f data-kind="dialog" data-act="stdeleteok">Supprimer définitivement</div></div></div>`,
    { focus: '.actions .primary' });
  };
  A_.stpw = (a, el) => { el.querySelector('.pw').textContent = '••••••••  (saisie simulée)'; el.dataset.filled = '1'; };
  A_.stdeleteok = () => {
    const pw = $('[data-key="del:pw"]');
    if (!pw || !pw.dataset.filled) { T.toast('Saisissez votre mot de passe pour confirmer'); FOCUS.set(pw); return; }
    signedOut('Votre compte est supprimé', 'Vos données sont effacées. Merci d\'avoir utilisé Lumo.');
  };
  A_.stback = () => { T.closeLayer(false); T.app.dest = 'home'; T.render(); };
  A_.stsrc = (id) => sourcePanel(id);
  A_.stuse = (id) => {
    T.app.sourceId = id;
    T.closeLayer(false);
    T.render(`src:${id}`);
    T.toast(`Source active : ${T.source().name}`);
  };
  A_.strefresh = (id) => {
    const s = D.sources.find((x) => x.id === id);
    if (st.refreshing[id] != null) { T.toast('Actualisation déjà en cours'); return; }
    if (S.offline) { T.toast('Hors ligne : l\'actualisation reprendra avec la connexion'); return; }
    const ago = st.refreshedAt[id] ? (Date.now() - st.refreshedAt[id]) / 1000 : 999;
    if (ago < 60) { T.toast(`Actualisée il y a ${Math.round(ago)} s. Nouvel essai possible dans ${Math.round(60 - ago)} s.`); return; }
    T.closeLayer(false);
    FOCUS.to(`[data-key="src:${id}"]`);
    st.refreshing[id] = 0;
    refresh(`src:${id}`);
    const fail = S.sourceError && id === T.app.sourceId;
    const tick = setInterval(() => {
      st.refreshing[id] += fail ? 9 : 6;
      if (st.refreshing[id] >= (fail ? 45 : 100)) {
        clearInterval(tick);
        delete st.refreshing[id];
        if (fail) T.toast(`« ${s.name} » ne répond toujours pas : identifiants refusés`);
        else { st.refreshedAt[id] = Date.now(); T.toast(`« ${s.name} » actualisée : ${s.counts.channels} chaînes${s.counts.films ? `, ${s.counts.films} films, ${s.counts.series} séries` : ''}`); }
      }
      const bar = document.querySelector(`[data-key="src:${id}"] .src-state .bar i`);
      if (bar && st.refreshing[id] != null) bar.style.width = `${st.refreshing[id]}%`;
      else refresh();
    }, 180);
  };

  // Back from the content returns to its section; the subtitle preview follows the focus.
  document.addEventListener('f:back', (e) => {
    if (T.layers.length || T.app.dest !== 'settings') return;
    if (e.target.closest && e.target.closest('.st-body')) { e.preventDefault(); FOCUS.to(`[data-key="sc:${st.sec}"]`); }
  });
  document.addEventListener('focus:changed', (e) => {
    const el = e.detail.el;
    const wrap = el.closest('[data-preview]');
    if (wrap && el.dataset.val) {
      const size = { Petite: 26, Moyenne: 34, Grande: 44, 'Très grande': 54 }[el.dataset.val];
      wrap.querySelector('.sub-prev span').style.fontSize = `${size}px`;
    }
  });
  T.STATE_HOOKS.push(() => {
    if (T.app.dest === 'settings' && !T.layers.length) {
      const cur = FOCUS.current && FOCUS.current.dataset.key;
      T.render(cur);
      return true;
    }
    return false;
  });

  Object.assign(T.HINTS, {
    'st-cat': [['▲▼', 'Section'], ['▶', 'Contenu'], ['Retour', 'Menu latéral']],
    'st-row': [['OK', 'Modifier'], ['Retour', 'Sections']],
    'st-new': [['OK', 'Modifier'], ['Retour', 'Sections']],
    'st-src': [['OK', 'Options de la source'], ['Retour', 'Sections']],
    'st-dev': [['OK', 'Détails'], ['Retour', 'Sections']],
    'st-opt': [['OK', 'Choisir'], ['Retour', 'Fermer']],
    'st-pw': [['OK', 'Saisir']],
  });
  Object.assign(T.SPECS, {
    'st-cat': { title: 'Section des réglages', keys: { '▲ ▼': 'section voisine, le contenu suit', '▶': 'entre dans le contenu', 'Retour': 'menu latéral' } },
    'st-row': { title: 'Réglage', keys: { 'OK': 'interrupteur : bascule ; liste : ouvre le choix à droite', 'Retour': 'revient à la section' }, notes: ['La valeur actuelle est toujours écrite à droite, pas seulement visible une fois ouvert.'] },
    'st-new': { title: 'Réglage proposé', keys: { 'OK': 'modifie' }, notes: [NEW('ce réglage n\'existe pas encore dans l\'application TV.')] },
    'st-src': { title: 'Source', keys: { 'OK': 'utiliser, actualiser, voir l\'erreur en clair' }, notes: ['Une actualisation par minute et par source au plus (limite du serveur) : le délai restant est affiché au lieu d\'un échec.'] },
    'st-dev': { title: 'Appareil', keys: { 'OK': 'explique où le déconnecter, avec un code à scanner' } },
    'st-opt': { title: 'Choix', keys: { 'OK': 'choisit et ferme', 'Retour': 'ferme sans changer' } },
    'st-pw': { title: 'Mot de passe', keys: { 'OK': 'saisie (simulée dans le prototype)' } },
  });
})();
