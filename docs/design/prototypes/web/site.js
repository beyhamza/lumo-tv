/*
 * Lumo prototype — web, step 1: the public site (light theme) and sign-in (dark theme).
 *
 * Faithful to apps/web: SiteHeader / SiteFooter, the landing page, the 3 guides, the legal
 * and deletion pages, login / register / forgot / reset / verify-email, the 404 page.
 * Wording from apps/web/src/messages/fr.json. Proposals are marked.
 */
(function () {
  'use strict';

  const S = PROTO.state;
  const { ACTS } = WEB;
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const NEW = (t) => `<b style="color:var(--violet)">Proposition :</b> ${t}`;
  const NB = '<span class="new-b">proposition</span>';
  const session = { email: null, name: null, next: null, lastEmail: '', resendAt: 0 };
  window.SITE = { session };
  const wm = (h = '/fr') => `<a class="wm" href="${h}">lum<i></i></a>`;
  const brk = (s) => s.replace(/\[([^\]]+)\]/g, '<mark class="todo">[$1]</mark>');

  // ---- Header and footer --------------------------------------------------------------------
  function header() {
    return `<header class="s-head"><nav class="w-wrap"><a href="#main" class="skip">Aller au contenu</a>${wm()}
      <a class="s-nl" href="/fr#features">Fonctionnalités</a><a class="s-nl" href="/fr/guides">Guides</a>
      <span class="grow"></span>
      <span class="s-lang"><a href="/fr" aria-current="true">Français</a><a href="#" data-act="en">English</a></span>
      ${session.email
        ? `<a class="s-nl" href="/fr/activate">Activer une TV</a>${NB}<a class="wb pri pill" href="/fr/app">Mon compte</a>`
        : '<a class="s-nl" href="/fr/login">Se connecter</a><a class="wb pri pill" href="/fr/register">Créer un compte</a>'}
      <button class="s-burger" data-act="burger" aria-label="Menu">☰</button></nav>
      <div class="s-drawer" hidden><a href="/fr#features">Fonctionnalités</a><a href="/fr/guides">Guides</a>${session.email ? '<a href="/fr/app">Mon compte</a>' : '<a href="/fr/login">Se connecter</a><a class="wb pri pill full" href="/fr/register">Créer un compte</a>'}<span class="s-lang"><a href="/fr" aria-current="true">Français</a><a href="#" data-act="en">English</a></span></div></header>`;
  }
  ACTS.en = () => WEB.toast('English : les mêmes pages sous /en/…, textes traduits (non reproduits dans le prototype).');
  ACTS.burger = () => { const d = document.querySelector('.s-drawer'); d.hidden = !d.hidden; };
  function footer() {
    return `<footer class="s-foot t-dark"><div class="w-wrap"><div class="row">${wm()}
      <nav><a href="/fr/guides">Guides</a><a href="/fr/privacy">Confidentialité</a><a href="/fr/delete-account">Supprimer son compte</a><a href="/fr/delete-data">Supprimer ses données</a><a href="/fr/terms">Conditions</a>
      ${S.contactSet ? '<a href="mailto:contact@exemple.test">Contact</a>' : '<span>Contact <span class="mock">[mock] données manquantes</span></span>'}</nav>
      <span class="grow"></span><span class="mono dom">lumo-tv.com</span></div>
      <p class="rights">Lumo TV ne fournit, n'héberge et ne revend aucun contenu.</p></div></footer>`;
  }
  const page = (body) => `<div class="w-page">${header()}<main id="main" class="grow">${body}</main>${footer()}</div>`;

  // ---- Landing ---------------------------------------------------------------------------------
  function landing() {
    return page(`<section class="hero w-wrap">
        <div class="hero-t"><p class="sur grad-t">Lecteur IPTV — Android, TV & web</p>
        <h1>Votre abonnement TV mérite une meilleure interface.</h1>
        <p class="lead">Lumo lit votre playlist M3U ou votre compte Xtream — la source que votre fournisseur vous a déjà donnée — avec la netteté d'une application qu'on paie.</p>
        <div class="ctas"><a class="wb pri pill big" href="/fr/register">Commencer — c'est gratuit</a><a class="wb out pill big" href="#how">Voir comment ça marche</a></div>
        <p class="notice">Aucun contenu fourni. Vous apportez votre source, on s'occupe du reste.</p></div>
        <div class="chassis t-dark"><div class="ch-top"><i></i><i></i><i></i></div><div class="ph-hatch shot">capture produit — lecteur</div>
          <div class="ch-bar"><span class="mono">20:14</span><div class="prog"><i style="width:58%"></i></div><span class="mono">21:00</span></div></div>
      </section>
      <section id="features" class="w-wrap l-sec"><h2>Ce que fait Lumo TV</h2><div class="cols3">
        ${[['Une source, partout', 'Vos chaînes sont synchronisées une fois côté serveur, puis disponibles sur chacun de vos appareils, avec vos favoris et votre progression.'],
          ['Pensé pour le salon', 'L\'application Android TV se pilote entièrement à la télécommande. Vous activez votre téléviseur depuis votre téléphone : aucun mot de passe à saisir à la manette.'],
          ['Vos identifiants restent les vôtres', 'Les identifiants de votre source sont chiffrés avant d\'être stockés et ne sont jamais renvoyés par notre API, même à vous.']].map(([t, b]) => `<div class="vp"><h3>${t}</h3><p>${b}</p></div>`).join('')}</div></section>
      <section id="how" class="w-wrap l-sec"><h2>Trois minutes, montre en main</h2><ol class="steps3">
        ${[['Créez un compte', 'Il synchronise vos sources et votre historique entre téléphone, télé et navigateur.'], ['Collez votre source', 'Lien M3U ou identifiants Xtream : Lumo vérifie tout et vous dit exactement ce qui coince, le cas échéant.'], ['Regardez', 'Vos chaînes, triées et rapides, sur tous vos écrans. Reprise de lecture comprise.']].map(([t, b], i) => `<li><span class="n mono">0${i + 1}</span><h3>${t}</h3><p>${b}</p></li>`).join('')}</ol></section>
      <section class="w-wrap l-sec faq"><h2>Questions fréquentes</h2><p class="mut">Les réponses complètes sont dans nos <a class="wl" href="/fr/guides">guides</a>.</p>
        ${[['Lumo fournit-il des chaînes ?', 'Non. Lumo est un lecteur : il lit uniquement le contenu auquel votre fournisseur vous donne déjà accès. Nous ne vendons, n\'hébergeons et ne recommandons aucun contenu.'],
          ['Qu\'est-ce qu\'un lien M3U ?', 'Une adresse que votre fournisseur vous remet et qui renvoie la liste de vos chaînes. Vous la collez dans Lumo, et c\'est tout — le guide dédié explique où la trouver.'],
          ['Mes identifiants sont-ils stockés en sécurité ?', 'Oui. Ils sont chiffrés avant d\'être écrits en base, avec une clé qui ne s\'y trouve pas, et notre API ne les renvoie jamais — même à vous.']].map(([q, a], i) => `<details ${i === 0 ? 'open' : ''}><summary>${q}</summary><p>${a}</p></details>`).join('')}</section>`);
  }

  // ---- Guides -----------------------------------------------------------------------------------
  const GUIDES = {
    'm3u-playlist': { title: 'Configurer une playlist M3U', min: 3, description: 'Ce qu\'est un fichier M3U, quelles informations il contient, et comment l\'enregistrer dans un lecteur.',
      intro: 'Une playlist M3U est un simple fichier texte qui liste des flux. C\'est le format le plus répandu, et le plus pauvre : il ne contient ni catalogue structuré, ni informations de compte.',
      code: 'https://example.com/ma-liste.m3u8', callout: 'Le lien contient parfois votre mot de passe. Ne le publiez nulle part, et ne le partagez qu\'avec vos propres appareils.',
      s: [['Ce que contient le fichier', 'Chaque entrée commence par une ligne #EXTINF qui peut porter des attributs : tvg-id pour relier la chaîne au guide des programmes, tvg-logo pour son logo, group-title pour sa catégorie. Une chaîne sans group-title se retrouve dans une catégorie « Non classé ».'],
        ['URL de playlist ou fichier', 'Une URL est préférable : elle se resynchronise toute seule quand votre fournisseur ajoute ou retire des chaînes. Un fichier importé est figé au moment de l\'import.'],
        ['Le guide des programmes', 'Le M3U ne contient pas l\'EPG. Il faut fournir séparément l\'URL d\'un fichier XMLTV, souvent compressé, que le lecteur normalise de son côté.']] },
    'xtream-codes': { title: 'M3U ou Xtream Codes : quelle différence', min: 3, description: 'Comparaison des deux façons d\'accéder à une source, et pourquoi l\'une donne une bien meilleure expérience que l\'autre.',
      intro: 'Les deux mènent aux mêmes flux. Ce qui change, c\'est tout ce que le lecteur peut afficher autour.', callout: 'Votre mot de passe Xtream est chiffré avant d\'être enregistré et n\'est jamais réaffiché — y compris à vous.',
      s: [['Ce que Xtream Codes apporte en plus', 'Une API renvoie un catalogue structuré : chaînes en direct, films, séries, catégories, guide des programmes et informations de compte, dont la date d\'expiration et le nombre de flux simultanés autorisés. Un M3U ne renvoie qu\'une liste plate.'],
        ['Ce qu\'il faut saisir', 'L\'hôte, un nom d\'utilisateur et un mot de passe. L\'hôte est accepté avec ou sans schéma, avec ou sans port, avec ou sans barre oblique finale : la normalisation se fait côté serveur.'],
        ['Ce que devient votre mot de passe', 'Il est chiffré avant d\'être écrit en base, avec une clé qui ne se trouve pas dans cette base. Il n\'est renvoyé par aucune réponse de l\'API, et n\'apparaît dans aucun journal.']] },
    'android-tv': { title: 'Regarder son IPTV sur Android TV', min: 2, description: 'Ce qui change entre un téléphone et un téléviseur, et comment associer les deux sans saisir de mot de passe à la télécommande.',
      intro: 'Un téléviseur n\'est pas un grand téléphone : on le pilote à la télécommande, à trois mètres, et la saisie de texte y est pénible.', callout: 'Le code affiché par la télé expire au bout de dix minutes ; elle en affiche un nouveau toute seule.',
      s: [['L\'activation depuis le téléphone', 'Le téléviseur affiche un code à huit caractères. Vous ouvrez la page d\'activation sur votre téléphone, déjà connecté, et vous saisissez ce code. Le téléviseur se connecte tout seul en quelques secondes.'],
        ['La navigation à la télécommande', 'Chaque élément sélectionnable doit se voir sans ambiguïté : l\'élément qui a le focus grossit, s\'entoure d\'une bordure et se détache du fond. Rien ne doit être atteignable uniquement à la souris.'],
        ['Les marges de l\'écran', 'Beaucoup de téléviseurs rognent les bords de l\'image. Une marge de cinq pour cent est réservée sur chaque côté pour que rien d\'important ne tombe en dehors de la zone visible.']] },
  };
  const SLUGS = Object.keys(GUIDES);
  const guidesIndex = () => page(`<section class="w-wrap doc"><h1>Guides</h1><p class="lead">Des explications générales sur les formats et les réglages. Aucun fournisseur n'est cité, recommandé ni fourni.</p>
    <div class="g-list">${SLUGS.map((k) => `<a class="g-card" href="/fr/guides/${k}"><span class="mut small">Bien démarrer · ${GUIDES[k].min} min de lecture</span><h2>${GUIDES[k].title}</h2><p>${GUIDES[k].description}</p><span class="wl">Lire le guide →</span></a>`).join('')}</div></section>`);
  function guide(ctx) {
    const g = GUIDES[ctx.params.slug]; if (!g) return notFound();
    const i = SLUGS.indexOf(ctx.params.slug); const prev = SLUGS[i - 1]; const next = SLUGS[i + 1];
    const id = (n) => `s${n + 1}`;
    return page(`<div class="w-wrap gd"><nav class="crumb" aria-label="Fil d'Ariane"><a href="/fr/guides">Guides</a> / <span>Bien démarrer</span></nav>
      <div class="gd-grid"><article class="doc"><h1>${g.title}</h1><p class="mut small">Mis à jour en octobre 2026 · ${g.min} min de lecture</p><p class="lead">${g.intro}</p>
        ${g.s.map(([t, b], n) => `<h2 id="${id(n)}">${t}</h2><p>${b}</p>${n === 0 && g.code ? `<pre class="code mono">${g.code}</pre>` : ''}${n === 0 ? `<aside class="callout">${g.callout}</aside>` : ''}${n === 1 ? '<figure class="ph-hatch fig">capture annotée — jeu de test libre de droits</figure>' : ''}`).join('')}
        <nav class="pager" aria-label="Guides voisins">${prev ? `<a href="/fr/guides/${prev}"><span class="mut small">Précédent</span>${GUIDES[prev].title}</a>` : '<span></span>'}${next ? `<a class="r" href="/fr/guides/${next}"><span class="mut small">Suivant</span>${GUIDES[next].title}</a>` : ''}</nav></article>
      <aside class="toc"><p class="mut small">Sommaire</p>${g.s.map(([t], n) => `<a href="#${id(n)}">${t}</a>`).join('')}<a class="wl back" href="/fr/guides">Tous les guides</a></aside></div></div>`);
  }

  // ---- Legal and deletion pages ---------------------------------------------------------------
  const privacy = () => page(`<article class="w-wrap doc narrow-doc"><div class="w-alert err">Projet de texte, à valider par Hamza avant publication. Les passages entre crochets restent à compléter.</div>
    <h1>Politique de confidentialité</h1><p class="mut small">Version du 19 octobre 2026</p>
    <p class="lead">Lumo TV est un lecteur IPTV : vous y ajoutez votre propre source, une playlist M3U ou un compte Xtream Codes. Lumo ne fournit, n'héberge et ne revend aucun contenu. Cette page décrit les données que le service traite réellement, d'après son fonctionnement.</p>
    <h2>Ce que Lumo ne fait pas</h2><ul><li>aucune publicité ;</li><li>aucun outil de mesure d'audience, de pistage ou de profilage, ni dans le site ni dans les applications ;</li><li>aucune vente ni location de vos données ;</li><li>aucun relais de vos flux : la vidéo ne passe jamais par les serveurs de Lumo.</li></ul>
    <h2>Responsable du traitement</h2><p>${brk('[Nom et adresse du responsable à compléter]. Contact : [adresse de contact à compléter].')}</p>
    <h2>Votre compte</h2><p>Votre adresse email, votre mot de passe, un nom affiché facultatif, votre langue, la date de création du compte et celle de la vérification de votre adresse. Le mot de passe n'est jamais stocké : seule son empreinte (Argon2id) l'est.</p>
    <p class="mut small">… (les autres sections du texte réel : sources, appareils, durées de conservation, vos droits).</p></article>`);
  const terms = (kind) => () => {
    const t = kind === 'sale' ? 'Conditions générales de vente' : 'Conditions générales d\'utilisation';
    const pub = kind !== 'sale' && window.WEBADMIN && window.WEBADMIN.published('TERMS_OF_USE');
    if (pub && S.termsPublished) return page(`<article class="w-wrap doc narrow-doc"><h1>${esc(pub.tfr)}</h1><p class="mut small">Version ${pub.version}, en vigueur depuis le ${pub.date}</p>${window.WEBADMIN.md(pub.bfr)}</article>`);
    return page(`<article class="w-wrap doc narrow-doc"><h1>${t}</h1>${S.termsPublished
      ? `<p class="mut small">Version 1, en vigueur depuis le 2 novembre 2026</p><h2>1. Objet</h2><p>Texte publié depuis l'administration (Markdown simple : titres, listes, liens). Le prototype n'en reproduit pas le contenu.</p><h2>2. Le service</h2><p>…</p>`
      : '<div class="empty-doc"><p>Ce document n\'a pas encore été publié.</p></div>'}</article>`);
  };
  const delAccount = () => page(`<article class="w-wrap doc narrow-doc"><h1>Supprimer son compte Lumo TV</h1>
    <p class="lead">Vous pouvez supprimer votre compte à tout moment, vous-même, depuis le site ou depuis l'application Android (téléphone ou TV). La suppression est immédiate et définitive.</p>
    <h2>Comment faire</h2><div class="two"><div><h3>Sur le site</h3><ol><li>Connectez-vous sur le site.</li><li>Ouvrez Réglages, puis Compte et appareils.</li><li>Choisissez « Supprimer mon compte », saisissez votre mot de passe et confirmez.</li></ol></div>
    <div><h3>Dans l'application Android, sur téléphone ou sur TV</h3><ol><li>Ouvrez Réglages, puis Compte et appareils.</li><li>Choisissez « Supprimer mon compte ».</li><li>Saisissez votre mot de passe et confirmez. L'application revient à l'écran de connexion.</li></ol></div></div>
    <p class="mut">Vous ne connaissez plus votre mot de passe, ou votre compte n'en a jamais eu ? Utilisez « <a class="wl" href="/fr/forgot-password">Mot de passe oublié</a> » sur l'écran de connexion pour en définir un, puis supprimez le compte comme ci-dessus.</p>
    <h2>Ce qui est supprimé</h2><ul><li>votre compte : adresse email, mot de passe haché, nom affiché, langue ;</li><li>vos sources, y compris les identifiants Xtream chiffrés et les adresses de playlist et de guide ;</li><li>tout ce qui a été importé depuis vos sources : chaînes, films, séries, guide des programmes ;</li><li>vos favoris et groupes, votre liste, vos progressions de lecture et vos chaînes récentes ;</li><li>vos appareils connectés, vos sessions et les codes d'activation TV en attente.</li></ul>
    <p>Tout est supprimé en une fois, sans délai de grâce : il n'existe pas de compte « en attente de suppression ». Rien n'est conservé pour des statistiques. Vous pourrez recréer un compte avec la même adresse, qui sera vide.</p>
    <h2>Vos autres appareils</h2><p>Tous vos appareils sont déconnectés : chacun revient à l'écran de connexion dès son prochain échange avec le service.</p>
    <h2>Sauvegardes</h2><p>${brk('Les sauvegardes de la base sont effacées automatiquement au bout de [durée à compléter]. Pendant ce délai, elles ne servent qu\'à restaurer le service après un incident.')}</p>
    <h2>Votre fournisseur IPTV</h2><p>Supprimer votre compte Lumo ne résilie pas votre abonnement chez votre fournisseur IPTV : Lumo ne le connaît pas et n'y a pas accès.</p>
    <h2>Besoin d'aide ?</h2><p>${brk('Si vous ne pouvez plus vous connecter, écrivez à [adresse de contact à compléter] depuis l\'adresse de votre compte.')}</p>
    <p><a class="wl" href="/fr/privacy">Lire la politique de confidentialité</a></p></article>`);
  const delData = () => page(`<article class="w-wrap doc narrow-doc"><h1>Supprimer ses données sans supprimer son compte</h1>
    <p class="lead">Vous pouvez supprimer vous-même une partie de vos données Lumo TV à tout moment, en gardant votre compte. Chaque suppression ci-dessous est immédiate et définitive.</p>
    <p class="mut">Ces actions sont disponibles sur le site, une fois connecté, et dans l'application Android Lumo (téléphone ou TV), aux mêmes endroits.</p>
    ${[['Une source et tout ce qui en vient', ['Ouvrez Sources.', 'Ouvrez la source à supprimer.', 'Choisissez « Supprimer cette source » et confirmez.'], 'Sont supprimés : l\'adresse de la playlist et du guide ou les identifiants Xtream (chiffrés), le catalogue importé, ainsi que vos favoris, progressions de lecture, chaînes récentes et les films et séries de « Ma liste » liés à cette source. Vos autres sources ne sont pas touchées.'],
      ['Un favori', ['Ouvrez Favoris.', 'Sur la chaîne, choisissez « Retirer » (ou « Retirer de tous mes favoris »).'], 'La chaîne est retirée de vos favoris et de vos groupes.'],
      ['Un élément de « Ma liste »', ['Ouvrez Ma liste.', 'Sur le film ou la série, choisissez « Retirer de ma liste ».'], 'L\'élément et l\'intention associée sont supprimés.'],
      ['Un appareil connecté', ['Ouvrez Réglages, puis Compte et appareils.', 'Sur l\'appareil, choisissez « Déconnecter » et confirmez.'], 'L\'appareil et ses sessions sont supprimés ; il revient à l\'écran de connexion.']].map(([t, st, r]) => `<section class="dd"><h2>${t}</h2><ol>${st.map((x) => `<li>${x}</li>`).join('')}</ol><p class="mut">${r}</p></section>`).join('')}
    <h2>Ce qui est conservé</h2><p>Votre compte (adresse email, mot de passe haché, nom affiché, langue), vos autres sources et les données qui y sont rattachées. « Retirer de Continuer » masque un titre de l'accueil mais garde sa position de lecture : pour l'effacer, supprimez la source concernée.</p>
    <h2>Tout supprimer</h2><p>Pour effacer votre compte et l'ensemble de vos données en une fois, <a class="wl" href="/fr/delete-account">supprimez votre compte</a>.</p></article>`);
  const notFound = () => page('<section class="w-wrap nf"><p class="mono mut">404</p><h1>Cette page n\'existe pas</h1><p class="lead">Le lien est peut-être périmé, ou l\'adresse comporte une faute.</p><a class="wb pri pill" href="/fr">Retour à l\'accueil</a></section>');

  // ---- Auth (dark layout: small header, centred card) -----------------------------------------
  const auth = (body) => `<div class="w-page"><header class="a-head"><div class="a-in"><a href="/fr" class="a-brand">Lumo TV</a></div></header><main id="main" class="a-main">${body}</main></div>`;
  const pwField = (name, label, o = {}) => `<div class="wf${o.err ? ' err' : ''}" data-f="${name}"><div class="row"><label for="f-${name}">${label}</label>${o.aside || ''}</div>
    <div class="pw"><input id="f-${name}" name="${name}" type="password" autocomplete="${o.ac || 'current-password'}" required><button type="button" data-act="eye:${name}" aria-label="Afficher le mot de passe">Afficher</button></div>${o.hint != null ? `<p class="hint">${o.hint}</p>` : ''}</div>`;
  ACTS.eye = (n) => { const i = document.querySelector(`#f-${n}`); const b = i.nextElementSibling; i.type = i.type === 'password' ? 'text' : 'password'; b.textContent = i.type === 'password' ? 'Afficher' : 'Masquer'; };
  const errBox = (m) => (m ? `<div class="w-alert err" role="alert">${m}</div>` : '');
  const ERR = {
    network: 'Le service ne répond pas. Vérifiez votre connexion et réessayez.', INVALID_CREDENTIALS: 'Email ou mot de passe incorrect.',
    EMAIL_ALREADY_REGISTERED: 'Un compte existe déjà avec cette adresse. Connectez-vous ou réinitialisez votre mot de passe.', REGISTRATION_CLOSED: 'La création de comptes est fermée pour le moment.',
    PASSWORD_TOO_WEAK: 'Ce mot de passe est trop faible. Utilisez au moins dix caractères.', RATE_LIMITED: 'Trop de tentatives. Patientez un instant avant de réessayer.',
    RESET_TOKEN_INVALID: 'Ce lien de réinitialisation n\'est pas valide. Il a peut-être déjà été utilisé.', RESET_TOKEN_EXPIRED: 'Ce lien de réinitialisation a expiré. Demandez-en un nouveau.',
  };
  function pending(form, label, ms, done) {
    const b = form.querySelector('button[type="submit"]'); const txt = b.textContent;
    form.querySelectorAll('input,button').forEach((x) => { x.disabled = true; });
    b.innerHTML = `<span class="spin-w"></span> ${label}`;
    setTimeout(() => { form.querySelectorAll('input,button').forEach((x) => { x.disabled = false; }); b.textContent = txt; done(); }, ms);
  }

  const form = { err: null, email: '' };
  function login(ctx) {
    const st = ctx.q.get('status'); const next = ctx.q.get('next');
    return auth(`<div class="a-card"><h1>Se connecter</h1><p class="mut sub">Accédez à vos sources et à vos appareils.</p>
      ${st === 'password-reset' ? '<div class="w-alert ok">Votre mot de passe a été changé. Connectez-vous avec le nouveau.</div>' : ''}
      ${st === 'account-deleted' ? '<div class="w-alert ok">Votre compte a été supprimé, avec tout ce qui s\'y rattachait. Vous pouvez en créer un nouveau à tout moment.</div>' : ''}
      ${next && next.startsWith('/fr/activate') ? '<div class="w-alert">Connectez-vous pour activer votre téléviseur : le code saisi est gardé.</div>' : ''}
      ${errBox(form.err)}
      <form data-form="login" novalidate><div class="wf"><label for="f-email">Adresse email</label><input id="f-email" name="email" type="email" placeholder="vous@exemple.com" autocomplete="email" value="${esc(form.email || session.lastEmail)}" required></div>
        ${pwField('password', 'Mot de passe', { aside: '<a class="wl small" href="/fr/forgot-password" data-act="toforgot">Mot de passe oublié ?</a>' })}
        <button class="wb pri full" type="submit">Se connecter</button></form>
      <p class="a-alt mut">Pas encore de compte ? <a class="wl" href="/fr/register">Créer un compte</a></p></div>`);
  }
  ACTS.toforgot = () => { const e = document.querySelector('#f-email'); session.lastEmail = e ? e.value : session.lastEmail; WEB.go('/fr/forgot-password'); };
  ACTS.login = (_, f) => {
    const email = f.email.value.trim(); const pw = f.password.value;
    form.email = email; form.err = null;
    pending(f, 'Envoi…', 700, () => {
      if (S.offline) form.err = ERR.network;
      else if (S.rateLimited) form.err = ERR.RATE_LIMITED;
      else if (!email || !pw || S.badCredentials || pw === 'faux') form.err = ERR.INVALID_CREDENTIALS;
      if (form.err) { WEB.render(); const p = document.querySelector('#f-password'); if (p) p.focus(); return; }
      signIn(email, null);
      const next = WEB.cur().q.get('next');
      WEB.go(next || '/fr/app');
    });
  };
  function signIn(email, name) { if (S.signedOut) { S.signedOut = false; const c = document.querySelector('[data-state="signedOut"]'); if (c) c.checked = false; } session.email = email || 'camille.demo@exemple.test'; session.name = name || 'Camille'; form.err = null; form.email = ''; }

  function register() {
    return auth(`<div class="a-card"><h1>Créer un compte</h1><p class="mut sub">Retrouvez vos sources et vos favoris sur tous vos appareils.</p>
      ${S.registrationClosed ? `<div class="w-alert err">La création de comptes est fermée pour le moment.${NB}</div>` : ''}
      ${errBox(form.err)}
      <form data-form="register" novalidate><div class="wf${form.err === ERR.EMAIL_ALREADY_REGISTERED ? ' err' : ''}"><label for="f-email">Adresse email</label><input id="f-email" name="email" type="email" placeholder="vous@exemple.com" autocomplete="email" value="${esc(form.email)}" required></div>
        ${pwField('password', 'Mot de passe', { ac: 'new-password', hint: 'Au moins 10 caractères.' })}
        <div class="wf"><div class="row"><label for="f-name">Nom affiché</label><span class="mut small">Facultatif.</span></div><input id="f-name" name="name" autocomplete="nickname"></div>
        <button class="wb pri full" type="submit" disabled ${S.registrationClosed ? 'data-closed' : ''}>Créer mon compte</button></form>
      <p class="a-alt mut">Vous avez déjà un compte ? <a class="wl" href="/fr/login">Se connecter</a></p>
      <p class="a-legal mut">En créant un compte, vous acceptez les <a class="wl" href="/fr/terms">conditions d'utilisation</a> et la <a class="wl" href="/fr/privacy">politique de confidentialité</a>.${NB}</p></div>`);
  }
  function registerAfter(el) {
    const p = el.querySelector('#f-password'); const h = p.closest('.wf').querySelector('.hint'); const b = el.querySelector('button[type="submit"]');
    const upd = () => {
      const n = p.value.length;
      h.classList.toggle('err', n > 0 && n < 10);
      h.innerHTML = n === 0 ? 'Au moins 10 caractères.' : n < 10 ? `Au moins 10 caractères. <span class="mono">${n}/10</span>${NB}` : 'Au moins 10 caractères. <span class="ok-t">✓</span>';
      b.disabled = n < 10 || b.hasAttribute('data-closed');
    };
    p.addEventListener('input', upd); upd();
  }
  ACTS.register = (_, f) => {
    const email = f.email.value.trim(); form.email = email; form.err = null;
    pending(f, 'Envoi…', 800, () => {
      if (S.offline) form.err = ERR.network;
      else if (S.rateLimited) form.err = ERR.RATE_LIMITED;
      else if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) form.err = ERR.VALIDATION || 'Certaines informations sont incorrectes.';
      else if (S.emailTaken || email === 'camille.demo@exemple.test') form.err = ERR.EMAIL_ALREADY_REGISTERED;
      if (form.err) { WEB.render(); return; }
      signIn(email, f.name.value.trim() || null); session.unverified = true;
      WEB.go('/fr/app');
    });
  };

  function forgot(ctx) {
    if (ctx.q.get('sent')) {
      const wait = Math.max(0, Math.ceil((session.resendAt - Date.now()) / 1000));
      return auth(`<div class="a-card"><div class="a-ic">✉</div><h1>Vérifiez votre boîte mail</h1><p class="mut sub">Si un compte existe pour cette adresse, un lien vient d'être envoyé. Il est valable une heure.</p>
        <p class="small mut">Envoyé à <b class="fg">${esc(session.lastEmail)}</b>. Rien reçu ? Regardez les courriers indésirables.${NB}</p>
        <button class="wb out full" data-act="resend" ${wait ? 'disabled' : ''}>${wait ? `Renvoyer le lien dans ${wait} s` : 'Renvoyer le lien'}</button>${NB}
        <p class="a-alt"><a class="wl" href="/fr/login">Se connecter</a></p>
        <div class="sim"><p>Simulation : la boîte mail</p><a href="/fr/reset-password?token=demo">Ouvrir le lien reçu</a></div></div>`);
    }
    return auth(`<div class="a-card"><h1>Mot de passe oublié</h1><p class="mut sub">Indiquez votre adresse email : si un compte y est associé, vous recevrez un lien.</p>${errBox(form.err)}
      <form data-form="forgot" novalidate><div class="wf"><label for="f-email">Adresse email</label><input id="f-email" name="email" type="email" placeholder="vous@exemple.com" value="${esc(session.lastEmail)}" required></div>
      <button class="wb pri full" type="submit">Envoyer le lien</button></form><p class="a-alt"><a class="wl" href="/fr/login">Se connecter</a></p></div>`);
  }
  ACTS.forgot = (arg, el) => {
    const email = el.email.value.trim(); session.lastEmail = email; form.err = null;
    pending(el, 'Envoi…', 700, () => {
      if (S.offline) { form.err = ERR.network; WEB.render(); return; }
      if (S.rateLimited) { form.err = ERR.RATE_LIMITED; WEB.render(); return; }
      if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) { form.err = 'Certaines informations sont incorrectes.'; WEB.render(); return; }
      session.resendAt = Date.now() + 60e3; WEB.go('/fr/forgot-password?sent=1', { replace: true }); tick();
    });
  };
  function tick() { clearInterval(tick.t); tick.t = setInterval(() => { if (!WEB.cur().q.get('sent')) { clearInterval(tick.t); return; } WEB.render(); if (session.resendAt < Date.now()) clearInterval(tick.t); }, 1000); }
  ACTS.resend = () => { session.resendAt = Date.now() + 60e3; WEB.render(); WEB.toast('Lien renvoyé'); tick(); };

  function reset(ctx) {
    const token = ctx.q.get('token');
    if (!token) return auth('<div class="a-card"><h1>Nouveau mot de passe</h1><div class="w-alert err">Ce lien est incomplet ou périmé. Demandez-en un nouveau.</div><a class="wb pri full" href="/fr/forgot-password">Mot de passe oublié</a></div>');
    return auth(`<div class="a-card"><h1>Nouveau mot de passe</h1><p class="mut sub">Choisissez un mot de passe. Toutes vos sessions seront déconnectées.</p>${errBox(form.err)}
      <form data-form="reset" novalidate>${pwField('password', 'Nouveau mot de passe', { ac: 'new-password', hint: 'Au moins 10 caractères.' })}
      <button class="wb pri full" type="submit" disabled>Changer mon mot de passe</button></form>
      ${form.err && form.err !== ERR.network ? '<p class="a-alt"><a class="wl" href="/fr/forgot-password">Demander un nouveau lien</a></p>' : ''}</div>`);
  }
  ACTS.reset = (_, f) => {
    form.err = null;
    pending(f, 'Envoi…', 700, () => {
      if (S.offline) form.err = ERR.network;
      else if (S.resetExpired) form.err = ERR.RESET_TOKEN_EXPIRED;
      else if (S.resetInvalid) form.err = ERR.RESET_TOKEN_INVALID;
      if (form.err) { WEB.render(); return; }
      session.email = null; WEB.go('/fr/login?status=password-reset');
    });
  };
  function verify(ctx) {
    const token = ctx.q.get('token');
    if (ctx.q.get('done')) return auth('<div class="a-card"><div class="a-ic ok">✓</div><h1>Adresse confirmée</h1><p class="mut sub">Votre adresse email est confirmée. Vous pouvez vous connecter.</p><a class="wb pri full" href="/fr/login">Se connecter</a></div>');
    if (!token) return auth('<div class="a-card"><h1>Confirmer votre adresse email</h1><div class="w-alert err">Ce lien est incomplet. Ouvrez celui qui figure dans l\'email que nous vous avons envoyé.</div></div>');
    return auth('<div class="a-card"><h1>Confirmer votre adresse email</h1><p class="mut sub">Une dernière étape : confirmez que cette adresse est bien la vôtre.</p><form data-form="verify"><button class="wb pri full" type="submit">Confirmer mon adresse</button></form></div>');
  }
  ACTS.verify = (_, f) => pending(f, 'Envoi…', 600, () => { session.unverified = false; WEB.go(session.email ? '/fr/app?verified=1' : '/fr/verify-email?done=1', { replace: true }); });

  // ---- After sign-in: the application arrives at step 2 ---------------------------------------
  function appStub(ctx) {
    if (!session.email) { WEB.go(`/fr/login?next=${encodeURIComponent(ctx.path)}`, { replace: true }); return ''; }
    return `<div class="w-page app-stub"><div class="stub-side">${wm('/fr/app')}<p class="mut small">SOURCE ACTIVE</p><p>Mon abonnement</p></div><main class="stub-main">
      ${session.unverified ? `<div class="w-alert">Confirmez votre adresse : un lien vient d'être envoyé à <b>${esc(session.email)}</b>.${NB} <a class="wl" href="/fr/verify-email?token=demo">Simulation : ouvrir le lien</a></div>` : ''}
      ${ctx.q.get('verified') ? '<div class="w-alert ok">Adresse confirmée.</div>' : ''}
      <h1>Accueil</h1><p class="mut">Connecté en tant que <b class="fg">${esc(session.name)}</b> · ${esc(session.email)}</p>
      <div class="m-ph-w"><b>L'application arrive à l'étape 2</b>Barre latérale, choix de la source, accueil, activation d'un téléviseur.</div>
      <button class="wb out" data-act="signout">Se déconnecter</button></main></div>`;
  }
  ACTS.signout = () => { session.email = null; session.unverified = false; WEB.go('/fr'); WEB.toast('Vous êtes déconnecté'); };

  // ---- Routes and notes ------------------------------------------------------------------------
  const L = 'light';
  const routes = [
    ['/', { theme: L, title: 'Lecteur IPTV pour Android, Android TV et web', render: () => { setTimeout(() => WEB.go('/fr', { replace: true }), 0); return ''; } }],
    ['/fr', { theme: L, title: 'Lumo TV — lecteur IPTV pour Android, Android TV et web', render: landing, notes: () => [
      'Site public en thème clair, servi tel quel depuis un CDN : aucun script, la langue se change par deux liens.',
      'En-tête : Fonctionnalités · Guides · Français / English · Se connecter · Créer un compte. Pied de page sombre.',
      'Sections : accroche avec capture du lecteur (hachurée tant qu\'il n\'y a pas de vraie capture), Ce que fait Lumo TV, Trois minutes montre en main, Questions fréquentes (la première ouverte).',
      NEW('une fois connecté, l\'en-tête propose « Activer une TV » et « Mon compte » au lieu de Se connecter et Créer un compte (état « Déconnecté » pour comparer).'),
      NEW('sous 720 px de large (état « Petit écran »), les liens se replient dans un menu ☰ ; aujourd\'hui ils passent à la ligne.'),
      'Le pied de page affiche « Contact » avec le badge [mock] tant que l\'adresse n\'est pas réglée dans l\'administration.'] }],
    ['/fr/guides', { theme: L, title: 'Guides IPTV', render: guidesIndex, notes: () => ['Trois guides génériques : aucun fournisseur cité, recommandé ni fourni.'] }],
    ['/fr/guides/:slug', { theme: L, title: (c) => (GUIDES[c.params.slug] || {}).title, render: guide, notes: () => ['Fil d\'Ariane, date et temps de lecture, sommaire à droite (ancres), encadré, figure hachurée, Précédent / Suivant.', 'L\'exemple d\'adresse utilise example.com : aucune URL de flux réelle.'] }],
    ['/fr/privacy', { theme: L, title: 'Politique de confidentialité', render: privacy, notes: () => ['Texte en projet, annoncé comme tel ; les passages entre crochets sont surlignés.'] }],
    ['/fr/terms', { theme: L, title: 'Conditions générales d\'utilisation', render: terms('use'), notes: () => ['Publié depuis l\'administration ; sinon « Ce document n\'a pas encore été publié. » (état « Conditions publiées »).'] }],
    ['/fr/terms-of-sale', { theme: L, title: 'Conditions générales de vente', render: terms('sale'), notes: () => ['Même mécanisme que les conditions d\'utilisation.'] }],
    ['/fr/delete-account', { theme: L, title: 'Supprimer son compte Lumo TV', render: delAccount, notes: () => ['Page publique exigée par Google Play : comment supprimer son compte sans l\'application, et ce qui disparaît.'] }],
    ['/fr/delete-data', { theme: L, title: 'Supprimer ses données', render: delData, notes: () => ['Page publique : supprimer une partie de ses données en gardant le compte.'] }],
    ['/fr/login', { title: 'Se connecter', render: login, notes: () => [
      'Pages de connexion en thème sombre, petit en-tête « Lumo TV », carte centrée.',
      'Erreur : « Email ou mot de passe incorrect. » au-dessus du formulaire ; l\'email reste saisi, le focus revient au mot de passe. Tapez « faux » comme mot de passe pour la voir.',
      'Après connexion : la page demandée (paramètre next, par exemple l\'activation d\'un téléviseur), sinon l\'accueil de l\'application.',
      NEW('« Afficher » dans le champ mot de passe ; « Mot de passe oublié ? » reprend l\'email déjà saisi.')] }],
    ['/fr/register', { title: 'Créer un compte', render: register, after: registerAfter, notes: () => [
      'Email, mot de passe (« Au moins 10 caractères. », en rouge si plus court ; le bouton reste grisé), Nom affiché facultatif.',
      'Erreurs du serveur : adresse déjà utilisée (essayez camille.demo@exemple.test), création fermée, trop de tentatives, service injoignable.',
      'Après création : connecté et dans l\'application tout de suite.',
      NEW('le compteur 7/10 pendant la saisie ; la création fermée annoncée avant de remplir ; la mention des conditions sous le formulaire ; un bandeau « Confirmez votre adresse » dans l\'application.')] }],
    ['/fr/forgot-password', { title: 'Mot de passe oublié', render: forgot, notes: (c) => (c.q.get('sent')
      ? ['Même message que le compte existe ou non : la page ne révèle pas quelles adresses sont inscrites.', NEW('l\'adresse rappelée, et « Renvoyer le lien » disponible après 60 secondes.'), 'Le cadre en pointillés simule la boîte mail.']
      : ['Une adresse, « Envoyer le lien ».']) }],
    ['/fr/reset-password', { title: 'Choisir un nouveau mot de passe', render: reset, after: (el) => { if (el.querySelector('#f-password')) registerAfter(el); }, notes: () => ['Lien sans jeton : message d\'erreur. Lien expiré ou déjà utilisé : états « Lien de réinitialisation… ».', 'Après le changement : retour à la connexion avec « Votre mot de passe a été changé. »'] }],
    ['/fr/verify-email', { title: 'Confirmer votre adresse email', render: verify, notes: () => ['Le lien de l\'email ouvre cette page ; un clic sur « Confirmer mon adresse » valide (un lien ouvert par un antivirus ne confirme rien tout seul).'] }],
    ['/fr/app', { title: 'Accueil', render: appStub, notes: () => ['Écran d\'attente : l\'application est l\'étape 2.'] }],
    ['/fr/activate', { title: 'Activer une TV', render: (c) => (session.email ? auth('<div class="a-card"><h1>Entrez le code affiché sur votre télé</h1><div class="m-ph-w"><b>Arrive à l\'étape 2</b>La saisie du code à 8 caractères.</div></div>') : (setTimeout(() => WEB.go(`/fr/login?next=${encodeURIComponent('/fr/activate')}`, { replace: true }), 0), '')) }],
  ];

  document.addEventListener('DOMContentLoaded', () => setTimeout(() => {
    const stage = document.querySelector('.stage.web');
    PROTO.init({
      width: 1440, height: 900, maxScale: 1, remote: false,
      title: 'Web — site lumo-tv.com et application complète (6 étapes)',
      states: [
        { id: 'signedOut', label: 'Déconnecté', group: 'Compte' },
        { id: 'badCredentials', label: 'Email ou mot de passe incorrect', group: 'Compte' },
        { id: 'emailTaken', label: 'Adresse déjà utilisée', group: 'Compte' },
        { id: 'registrationClosed', label: 'Création de comptes fermée', group: 'Compte' },
        { id: 'rateLimited', label: 'Trop de tentatives', group: 'Compte' },
        { id: 'resetExpired', label: 'Lien de réinitialisation expiré', group: 'Compte' },
        { id: 'resetInvalid', label: 'Lien de réinitialisation déjà utilisé', group: 'Compte' },
        { id: 'offline', label: 'Le service ne répond pas', group: 'Réseau' },
        { id: 'termsPublished', label: 'Conditions publiées', group: 'Site' },
        { id: 'contactSet', label: 'Adresse de contact réglée', group: 'Site' },
        { id: 'narrow', label: 'Petit écran (téléphone, 390 px)', group: 'Affichage' },
        ...(window.WEB_STATES || []),
      ],
      onState(state, changed) {
        if (!changed) { signIn(null, null); session.unverified = false; }
        if (window.WEB_ONSTATE) window.WEB_ONSTATE(state, changed);
        if (changed === 'signedOut') { if (state.signedOut) { session.email = null; } else signIn(null, null); }
        if (changed === 'narrow' || !changed) { stage.classList.toggle('narrow', !!state.narrow); PROTO.resize(state.narrow ? 390 : 1440, state.narrow ? 844 : 900); }
        if (changed && changed !== 'narrow') WEB.render();
        if (!changed) WEB.go('/fr/app');
      },
      screenSpec() {
        const n = WEB.def && WEB.def.notes ? WEB.def.notes(WEB.ctx) : [];
        return { title: `lumo-tv.com${WEB.ctx.url}`, notes: [...n, 'Le cadre du navigateur ne fait pas partie de la maquette : la barre d\'adresse montre la vraie adresse de chaque page, et on peut y taper une adresse (essayez /fr/nimporte-quoi).'] };
      },
    });
    signIn(null, null);
    WEB.mount(stage, { routes: [...(window.WEB_ROUTES || []), ...routes], start: '/fr/app', notFound: { theme: L, title: 'Page introuvable', render: notFound, notes: () => ['Page 404 du site.'] } });
  }, 0));
})();
