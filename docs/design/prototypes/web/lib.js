/*
 * Lumo prototype — web, step 5: Favoris in groups, Ma liste, and the sources (list, add,
 * detail with the import step by step, correction, management, deletion).
 *
 * Faithful to app/favorites, app/watchlist, app/sources, sources/new and sources/[id]
 * (SyncProgress, CataloguePanel, ActivePanel, ErrorPanel, ManagePanel); wording from
 * messages/fr.json (App, Errors). State in the URL (?group, ?confirm, ?organise, ?type,
 * ?page, ?edit=connection, ?sync=limited, ?confirm=delete). Proposals are marked.
 */
(function () {
  'use strict';

  const W = window.WEBAPP; const D = window.LUMO; const A = window.ART; const S = PROTO.state; const { ACTS } = WEB;
  const { esc, nf, NEW, NB } = W;
  const ERR = {
    SOURCE_UNREACHABLE: 'Le serveur n\'a pas répondu. Vérifiez l\'adresse, ou réessayez dans un moment.',
    SOURCE_AUTH_FAILED: 'Vos identifiants ont été refusés par le serveur.',
    SOURCE_EXPIRED: 'Votre abonnement chez ce fournisseur a expiré. Lumo ne peut pas le renouveler.',
    SOURCE_INVALID_FORMAT: 'Cette adresse ne renvoie pas une playlist exploitable.',
    SOURCE_EMPTY: 'La playlist a été lue, mais elle ne contient aucune chaîne.',
    SOURCE_TOO_LARGE: 'Cette playlist est trop volumineuse pour être importée.',
    SOURCE_LIMIT_REACHED: 'Ce compte a atteint son nombre maximal de sources.',
  };
  const go = (u) => WEB.go(u);
  const srcName = () => (W.active() || {}).name || '';

  // ===== Favourite groups ======================================================================
  let G; let gid = 3;
  const freshG = () => { const f = W.app().favs; return [{ id: 'g0', name: 'Favoris', def: true, ch: f.slice() }, { id: 'g1', name: 'Sport du week-end', ch: [f[1], f[3], f[0]].filter(Boolean) }, { id: 'g2', name: 'Enfants', ch: [f[5]].filter(Boolean) }]; };
  function sync() {
    if (!G) G = freshG();
    const f = W.app().favs;
    G.forEach((g) => { g.ch = g.ch.filter((c) => f.includes(c)); });
    f.forEach((c) => { if (!G.some((g) => g.ch.includes(c))) G[0].ch.push(c); });
  }
  const groupsOf = (c) => G.filter((g) => g.ch.includes(c));
  function dropEverywhere(c) { const f = W.app().favs; const i = f.indexOf(c); if (i >= 0) f.splice(i, 1); G.forEach((g) => { g.ch = g.ch.filter((x) => x !== c); }); }
  window.WEBFAV = { groups: () => { sync(); return G; } };

  // The star in the channel list now opens the account's real groups (state « Groupes de favoris »).
  const oStar = ACTS.star;
  ACTS.star = (id, btn) => {
    if (!S.favGroups) { oStar(id, btn); sync(); return; }
    sync(); const c = W.byId[id];
    document.querySelectorAll('.st-pop').forEach((x) => x.remove());
    btn.parentElement.insertAdjacentHTML('beforeend', `<div class="st-pop" role="menu" aria-label="Groupes de ${esc(c.name)}">${G.map((g) => { const on = g.ch.includes(c); return `<button role="menuitemcheckbox" aria-checked="${on}" data-act="stg:${id}:${g.id}">${on ? `✓ Retirer de « ${esc(g.name)} »` : `Ajouter à « ${esc(g.name)} »`}</button>`; }).join('')}</div>`);
  };
  ACTS.stg = (a) => {
    const [id, g0] = a.split(':'); const c = W.byId[id]; const g = G.find((x) => x.id === g0); const f = W.app().favs;
    const on = g.ch.includes(c);
    if (on) g.ch = g.ch.filter((x) => x !== c); else { g.ch.push(c); if (!f.includes(c)) f.push(c); }
    if (!G.some((x) => x.ch.includes(c))) { const i = f.indexOf(c); if (i >= 0) f.splice(i, 1); }
    document.querySelectorAll('.st-pop').forEach((x) => x.remove());
    const b = document.querySelector(`[data-act="star:${id}"]`); if (b) { const fav = f.includes(c); b.classList.toggle('on', fav); b.textContent = fav ? '★' : '☆'; b.setAttribute('aria-pressed', fav); }
    WEB.toast(on ? `Retirée de « ${esc(g.name)} »` : `Ajoutée à « ${esc(g.name)} »`);
  };

  const fhref = (o) => { const p = new URLSearchParams(Object.entries(o).filter((e) => e[1])); const s = p.toString(); return `/fr/app/favorites${s ? `?${s}` : ''}`; };
  let notice = null; let lastUndo = null;
  function favorites(c) {
    const src = W.active();
    if (!W.sources().length) return '<h1>Favoris</h1><div class="w-empty big"><h2>Aucune source enregistrée pour l\'instant.</h2><p class="mut">Ajoutez une playlist M3U ou un compte Xtream Codes : Lumo vérifie tout et vous dit ce qui coince, le cas échéant.</p><a class="wb pri" href="/fr/app/sources/new">Ajouter une source</a></div>';
    if (!src) return '<h1>Favoris</h1><div class="w-empty big"><h2>Choisissez d\'abord une source</h2><p class="mut">Les favoris s\'affichent une source à la fois. Choisissez la source à parcourir dans le menu, sous « Source active ».</p></div>';
    sync();
    const here = W.chans(); const gq = c.q.get('group'); const g = G.find((x) => x.id === gq) || null; const edit = c.q.get('edit');
    const list = g ? g.ch.filter((x) => here.includes(x)) : W.app().favs.filter((x) => here.includes(x));
    const elsewhere = g ? g.ch.length - list.length : 0;
    const bar = `<nav class="gbar" aria-label="Groupes"><a class="chip-w${g ? '' : ' on'}" href="/fr/app/favorites">Tous les favoris${S.groupCounts ? ` <span class="cnt">${W.app().favs.filter((x) => here.includes(x)).length}</span>` : ''}</a>${G.map((x) => `<a class="chip-w${g === x ? ' on' : ''}" href="${fhref({ group: x.id })}">${esc(x.name)}${S.groupCounts ? ` <span class="cnt">${x.ch.filter((y) => here.includes(y)).length}</span>` : ''}</a>`).join('')}
      ${edit === 'new' ? `<form class="ginl" data-form="gnew"><label class="sr" for="f-gn">Nom du groupe</label><input id="f-gn" name="name" maxlength="40" placeholder="Nom du groupe" autofocus><button class="wb pri sm">Créer</button><a class="wb out sm" href="${fhref({ group: gq })}">Annuler</a></form>` : `<a class="chip-w add" href="${fhref({ group: gq, edit: 'new' })}">＋ Nouveau groupe</a>`}</nav>`;
    const gi = g ? G.indexOf(g) : -1;
    const tools = g ? `<div class="gtools">${edit === 'rename' ? `<form class="ginl" data-form="gren"><label class="sr" for="f-gr">Nom du groupe</label><input id="f-gr" name="name" maxlength="40" value="${esc(g.name)}"><button class="wb pri sm">Renommer</button><a class="wb out sm" href="${fhref({ group: g.id })}">Annuler</a></form>`
      : `<a class="wb out sm" href="${fhref({ group: g.id, edit: 'rename' })}">Renommer</a>${g.def ? '' : `<a class="wb out sm" href="${fhref({ group: g.id, edit: 'delete' })}">Supprimer le groupe</a>`}
        <button class="wb out sm" data-act="gmove:-1" ${gi === 0 ? 'disabled' : ''} aria-label="Avancer le groupe « ${esc(g.name)} » dans la liste">Avancer</button><button class="wb out sm" data-act="gmove:1" ${gi === G.length - 1 ? 'disabled' : ''} aria-label="Reculer le groupe « ${esc(g.name)} » dans la liste">Reculer</button>`}</div>
      ${edit === 'delete' ? `<div class="w-box conf" role="alertdialog"><h2>Supprimer le groupe « ${esc(g.name)} » ?</h2><p>${g.ch.length ? `${g.ch.length === 1 ? `Sa 1 chaîne ira dans « ${esc(G[0].name)} ».` : `Ses ${g.ch.length} chaînes iront dans « ${esc(G[0].name)} ».`} ` : ''}Rien n'est retiré de vos favoris.</p><div class="row"><button class="wb dan" data-act="gdel">Confirmer la suppression</button><a class="wb out" href="${fhref({ group: g.id })}">Annuler</a></div></div>` : ''}` : '';
    const notes = [
      notice === 'unconfirmed' || (S.favUnconfirmed && lastUndo) ? '<div class="w-alert"><b>Modification non confirmée</b><br><span class="mut">Nous n\'avons pas pu vérifier que vos favoris ont été modifiés. Voici leur état actuel ; recommencez si besoin.</span> <button class="wl lk small" data-act="fdismiss">Fermer</button></div>' : '',
      notice && notice.partial ? `<div class="w-alert err" role="alert"><b>Retrait incomplet</b><br>${esc(notice.partial.name)} est encore dans 1 groupe : ${esc(notice.partial.g)}. Les autres retraits sont conservés.<div class="row" style="margin-top:8px"><button class="wb sec sm" data-act="fretry:${notice.partial.id}" aria-label="Réessayer de retirer ${esc(notice.partial.name)} des groupes restants">Réessayer</button><button class="wl lk small" data-act="fdismiss">Fermer</button></div></div>` : '',
      S.favPartial && list.length ? '<div class="w-alert"><b>Certaines chaînes n\'ont pas pu être chargées</b><br><span class="mut">2 favoris s\'affichent sans leurs détails. Ils sont toujours dans vos favoris : seuls leurs noms n\'ont pas pu être lus.</span> <button class="wl lk small" data-act="fpartial">Réessayer</button></div>' : '',
    ].join('');
    const confirmId = c.q.get('confirm'); const orgId = c.q.get('organise');
    const row = (x, i) => {
      const gs = groupsOf(x); const broken = S.favPartial && i < 2 ? 'details' : S.favGone && i === list.length - 1 ? 'gone' : '';
      const name = broken === 'details' ? 'Détails indisponibles' : broken === 'gone' ? 'Chaîne retirée de la source' : esc(x.name);
      const sub = broken === 'details' ? 'Cette chaîne n\'a pas pu être chargée pour le moment.' : broken === 'gone' ? 'Elle n\'est plus dans le catalogue de cette source. Vous pouvez la retirer de vos favoris.' : g ? `${x.number} · ${esc(x.groupName)}` : `Dans : ${gs.map((y) => esc(y.name)).join(', ')}`;
      const label = broken ? `la chaîne en position ${i + 1}` : esc(x.name);
      const acts = g ? `<button class="wb out sm" data-act="fmove:${x.id}:-1" ${i === 0 ? 'disabled' : ''} aria-label="Monter ${label} d'une place">Monter</button><button class="wb out sm" data-act="fmove:${x.id}:1" ${i === list.length - 1 ? 'disabled' : ''} aria-label="Descendre ${label} d'une place">Descendre</button><button class="wb out sm" data-act="fgout:${x.id}" aria-label="Retirer ${label} de « ${esc(g.name)} » uniquement">Retirer du groupe</button>`
        : `${broken ? '' : `<a class="wb out sm" href="${fhref({ organise: orgId === x.id ? '' : x.id })}#org-${x.id}" aria-label="Organiser ${label} : choisir ses groupes" aria-expanded="${orgId === x.id}">Organiser</a>`}<a class="wb out sm" href="${fhref({ confirm: x.id })}#confirm-${x.id}" aria-label="Retirer ${label} de tous mes favoris">Retirer de tous mes favoris</a>`;
      return `<li class="fr${broken ? ' broken' : ''}">${broken ? '<span class="art-logo ph-hatch"></span>' : A.logo(x)}<a class="grow fr-n" ${broken ? '' : `href="/fr/app/sources/${W.active().id}/channels?play=${x.id}"`}><b>${name}</b><small class="mut">${sub}</small></a><span class="fr-a">${acts}</span>
        ${!g && orgId === x.id ? `<div class="org" id="org-${x.id}" role="group" aria-label="Groupes de ${label}">${G.map((y) => { const on = y.ch.includes(x); return `<button class="chip-w${on ? ' on' : ''}" data-act="forg:${x.id}:${y.id}" aria-pressed="${on}" aria-label="${on ? `Retirer ${label} de « ${esc(y.name)} »` : `Ajouter ${label} à « ${esc(y.name)} »`}">${on ? '✓ ' : '＋ '}${esc(y.name)}</button>`; }).join('')}</div>` : ''}
        ${!g && confirmId === x.id ? `<div class="w-box conf" id="confirm-${x.id}" role="alertdialog"><h2>Retirer ${label} de tous vos favoris ?</h2><p>${gs.length === 1 ? `Elle est dans 1 groupe : ${esc(gs[0].name)}.` : `Elle est dans ${gs.length} groupes : ${gs.map((y) => esc(y.name)).join(', ')}.`} Elle en sera retirée partout ; les groupes eux-mêmes sont conservés.</p><div class="row"><button class="wb dan" data-act="fall:${x.id}">Retirer de tous mes favoris</button><a class="wb out" href="/fr/app/favorites">Annuler</a></div></div>` : ''}</li>`;
    };
    const empty = `<div class="w-empty"><h2>${g ? `Aucune chaîne dans « ${esc(g.name)} »` : 'Aucune chaîne en favori'}</h2><p class="mut">Ouvrez les chaînes d'une source et touchez l'étoile pour en ajouter.</p><a class="wb sec" href="/fr/app/sources/${src.id}/channels">Voir les chaînes</a></div>`;
    return `<h1>Favoris</h1><p class="mut sub">Chaînes favorites de ${esc(src.name)}. Celles de vos autres sources sont conservées : vous les retrouvez en changeant de source.</p><p class="mut small">Vos groupes appartiennent à votre compte : un même groupe peut contenir des chaînes de plusieurs sources.</p>
      ${bar}${tools}${notes}${g && list.length > 1 ? '<p class="mut small">Monter et Descendre ne changent l\'ordre que parmi les chaînes de cette source : celles de vos autres sources gardent leur place dans le groupe.</p>' : ''}
      ${elsewhere ? `<p class="mut small">${elsewhere === 1 ? '1 chaîne de ce groupe vient d\'une autre source.' : `${elsewhere} chaînes de ce groupe viennent d'autres sources.`}</p>` : ''}
      ${list.length ? `<ol class="fl" aria-label="Chaînes favorites">${list.map(row).join('')}</ol>` : empty}`;
  }
  const touched = () => { lastUndo = true; if (S.favUnconfirmed) notice = 'unconfirmed'; };
  ACTS.gnew = (_, f) => { const n = f.name.value.trim(); if (!n) { f.name.focus(); return; } const g = { id: `g${gid++}`, name: n, ch: [] }; G.push(g); touched(); go(fhref({ group: g.id })); };
  ACTS.gren = (_, f) => { const n = f.name.value.trim(); if (!n) { f.name.focus(); return; } const g = G.find((x) => x.id === WEB.ctx.q.get('group')); g.name = n; touched(); go(fhref({ group: g.id })); };
  ACTS.gdel = () => { const g = G.find((x) => x.id === WEB.ctx.q.get('group')); g.ch.forEach((c) => { if (!G[0].ch.includes(c)) G[0].ch.push(c); }); G.splice(G.indexOf(g), 1); touched(); go('/fr/app/favorites'); WEB.toast(`Groupe « ${esc(g.name)} » supprimé`); };
  ACTS.gmove = (d) => { const g = G.find((x) => x.id === WEB.ctx.q.get('group')); const i = G.indexOf(g); const j = i + +d; G.splice(i, 1); G.splice(j, 0, g); touched(); WEB.render(true); };
  ACTS.fmove = (a) => {
    const [id, d] = a.split(':'); const g = G.find((x) => x.id === WEB.ctx.q.get('group')); const here = W.chans();
    const mine = g.ch.filter((x) => here.includes(x)); const c = W.byId[id]; const k = mine.indexOf(c); const other = mine[k + +d]; if (!other) return;
    const i = g.ch.indexOf(c); const j = g.ch.indexOf(other); g.ch[i] = other; g.ch[j] = c; touched(); WEB.render(true);
  };
  ACTS.fgout = (id) => {
    const g = G.find((x) => x.id === WEB.ctx.q.get('group')); const c = W.byId[id]; const at = g.ch.indexOf(c);
    g.ch.splice(at, 1); const f = W.app().favs; const fi = f.indexOf(c); let wasLast = false;
    if (!G.some((x) => x.ch.includes(c))) { f.splice(fi, 1); wasLast = true; }
    touched(); WEB.render(true);
    if (S.favUndo) undoToast(`${esc(c.name)} retirée de « ${esc(g.name)} »`, () => { g.ch.splice(at, 0, c); if (wasLast) f.splice(fi, 0, c); });
  };
  ACTS.forg = (a) => {
    const [id, g0] = a.split(':'); const c = W.byId[id]; const g = G.find((x) => x.id === g0); const f = W.app().favs;
    if (g.ch.includes(c)) { if (groupsOf(c).length === 1) { WEB.toast('Une chaîne reste dans au moins un groupe : utilisez « Retirer de tous mes favoris ».'); return; } g.ch = g.ch.filter((x) => x !== c); } else { g.ch.push(c); if (!f.includes(c)) f.push(c); }
    touched(); WEB.render(true);
  };
  ACTS.fall = (id) => {
    const c = W.byId[id]; const before = groupsOf(c).map((g) => [g, g.ch.indexOf(c)]); const f = W.app().favs; const fi = f.indexOf(c);
    if (S.favRemovalPartial && before.length > 1) {
      const keep = before[before.length - 1][0]; G.forEach((g) => { if (g !== keep) g.ch = g.ch.filter((x) => x !== c); });
      notice = { partial: { id, name: c.name, g: keep.name } }; go('/fr/app/favorites'); return;
    }
    dropEverywhere(c); touched(); go('/fr/app/favorites');
    if (S.favUndo) undoToast(`${esc(c.name)} retirée de tous vos favoris`, () => { f.splice(fi, 0, c); before.forEach(([g, i]) => g.ch.splice(i, 0, c)); });
  };
  ACTS.fretry = (id, b) => { b.textContent = 'Nouvel essai…'; b.disabled = true; setTimeout(() => { dropEverywhere(W.byId[id]); notice = null; WEB.render(true); }, 700); };
  ACTS.fdismiss = () => { notice = null; lastUndo = null; WEB.render(true); };
  ACTS.fpartial = () => PROTO.setState('favPartial', false);
  function undoToast(msg, undo) {
    WEB.toast(`${msg} <button class="wl lk" data-undo>Annuler</button>`);
    const t = document.querySelector('.w-toast'); const b = t && t.querySelector('[data-undo]');
    if (b) b.onclick = () => { undo(); t.classList.remove('is-in'); WEB.render(true); };
  }

  // ===== Ma liste ================================================================================
  const PER = 24;
  function watchlist(c) {
    const src = W.active();
    if (!W.sources().length) return '<h1>Ma liste</h1><div class="w-empty big"><h2>Aucune source enregistrée pour l\'instant.</h2><a class="wb pri" href="/fr/app/sources/new">Ajouter une source</a></div>';
    if (!src) return '<h1>Ma liste</h1><div class="w-empty big"><h2>Choisissez d\'abord une source</h2><p class="mut">Votre liste s\'affiche une source à la fois. Choisissez la source à parcourir dans le menu, sous « Source active ».</p></div>';
    const head = `<h1>Ma liste</h1><p class="mut sub">Ma liste pour ${esc(src.name)}. Les listes de vos autres sources sont conservées : vous les retrouvez en changeant de source.</p>`;
    if (S.wlFailed) return `${head}<div class="w-empty"><h2>Votre liste n'a pas pu être chargée</h2><p class="mut">Ce n'est pas une liste vide : le service n'a pas répondu. Réessayez dans un instant.</p><button class="wb sec" data-act="wlretry">Réessayer</button></div>`;
    const wl = window.WEBVOD.wl(); const all = W.hasVod() ? [...wl].reverse().map((id) => W.byId[id]).filter(Boolean) : [];
    const type = c.q.get('type'); const list = type === 'films' ? all.filter((x) => x.kind === 'film') : type === 'series' ? all.filter((x) => x.kind === 'series') : all;
    const pages = Math.max(1, Math.ceil(list.length / PER)); const p = +(c.q.get('page') || 1);
    const chip = (t, l, n) => `<a class="chip-w${(type || '') === t ? ' on' : ''}" href="/fr/app/watchlist${t ? `?type=${t}` : ''}">${l} <span class="cnt">${n}</span></a>`;
    if (!all.length) return `${head}<div class="w-empty big"><h2>Votre liste est vide</h2><p class="mut">Ouvrez la fiche d'un film ou d'une série et choisissez « Ajouter à ma liste ».</p>${W.hasVod() ? `<div class="row c"><a class="wb sec" href="${W.base()}/vod">Parcourir les films</a><a class="wb sec" href="${W.base()}/series">Parcourir les séries</a></div>` : ''}</div>`;
    const filters = `<p class="mut small">${all.length} titre${all.length > 1 ? 's' : ''}</p><nav class="gbar" aria-label="Filtrer par type">${chip('', 'Tous', all.length)}${chip('films', 'Films', all.filter((x) => x.kind === 'film').length)}${chip('series', 'Séries', all.filter((x) => x.kind === 'series').length)}</nav>`;
    if (!list.length) return `${head}${filters}<div class="w-empty"><h2>${type === 'films' ? 'Aucun film dans votre liste' : 'Aucune série dans votre liste'}</h2><p class="mut">Votre liste contient d'autres titres.</p><a class="wb sec" href="/fr/app/watchlist">Voir toute la liste</a></div>`;
    if (p > pages || p < 1) return `${head}${filters}<div class="w-empty"><h2>Cette page de la liste n'existe plus</h2><a class="wb sec" href="/fr/app/watchlist${type ? `?type=${type}` : ''}">Revenir à la première page</a></div>`;
    const cwOf = (x) => W.app().cw.find((y) => y.item === x);
    const card = (x, i) => {
      const gone = S.wlGone && i === 1 && p === 1; const k = x.kind === 'film' ? 'vod' : 'series'; const cw = S.wlProgress && cwOf(x);
      const inner = `<span class="po">${A.poster(x, { noBadge: true })}${cw ? `<span class="bar"><i style="width:${Math.round((cw.positionMin / (cw.episode ? cw.episode.duration : x.duration)) * 100)}%"></i></span>` : ''}</span>`;
      return `<li class="wlc${gone ? ' gone' : ''}">${gone ? `<span class="pc">${inner}<b>${esc(x.title)}</b><small class="warn-t">Indisponible</small><small class="mut">Ce titre n'est plus dans le catalogue de la source.</small></span>`
        : `<a class="pc" href="${W.base()}/${k}/${x.id}">${inner}<b>${esc(x.title)}</b><small class="mut">${x.kind === 'film' ? 'Film' : 'Série'} · ${x.year}</small></a>`}
        <button class="wb out sm" data-act="wlrm:${x.id}" aria-label="Retirer ${esc(x.title)} de ma liste">Retirer de ma liste</button></li>`;
    };
    return `${head}${filters}${S.wlUnconfirmed && wlTouched ? '<div class="w-alert"><b>Modification non confirmée</b><br><span class="mut">Nous n\'avons pas pu vérifier que votre liste a été modifiée. Voici son état actuel ; recommencez si besoin.</span></div>' : ''}
      <ol class="pgrid wlg" aria-label="Titres de ma liste">${list.slice((p - 1) * PER, p * PER).map(card).join('')}</ol>
      ${pages > 1 ? `<nav class="pager-w">${p > 1 ? `<a class="wb out sm" href="/fr/app/watchlist?${new URLSearchParams({ ...(type ? { type } : {}), ...(p > 2 ? { page: p - 1 } : {}) })}">Page précédente</a>` : '<span></span>'}<span class="mut small">Page ${p} sur ${pages}</span>${p < pages ? `<a class="wb out sm" href="/fr/app/watchlist?${new URLSearchParams({ ...(type ? { type } : {}), page: p + 1 })}">Page suivante</a>` : '<span></span>'}</nav>` : ''}`;
  }
  let wlTouched = false;
  ACTS.wlrm = (id) => {
    const wl = window.WEBVOD.wl(); const arr = [...wl]; const at = arr.indexOf(id); wl.delete(id); wlTouched = true; WEB.render(true);
    if (S.favUndo) undoToast(`${esc(W.byId[id].title)} retiré de ma liste`, () => { const a2 = [...wl]; a2.splice(at, 0, id); wl.clear(); a2.forEach((x) => wl.add(x)); });
  };
  ACTS.wlretry = (_, b) => { b.textContent = 'Nouvelle tentative…'; b.disabled = true; setTimeout(() => PROTO.setState('wlFailed', false), 700); };

  // ===== Sources ===============================================================================
  const ORIGIN = { src1: 'http://panel.exemple.test:8080', src2: 'https://listes.exemple.test/…' };
  const conn = { src1: { host: 'panel.exemple.test:8080', user: 'camille' }, src2: { url: 'https://listes.exemple.test/secours.m3u' } };
  const jobs = {}; let lastManual = {}; let nid = 3;
  const kindOf = (s) => (s.type === 'M3U' ? 'm3u' : 'xtr');
  const fail = {}; // source id → error code the next import ends with
  const codeOf = (s) => (s.id === 'src1' && S.sourceError && W.app().st.src1 !== 'ok' ? (S.errUnreachable ? 'SOURCE_UNREACHABLE' : S.errExpired ? 'SOURCE_EXPIRED' : 'SOURCE_AUTH_FAILED') : s.err);
  const STEPS = { xtr: ['Connexion au serveur', 'Identifiants acceptés', 'Lecture des chaînes', 'Lecture du catalogue de films', 'Lecture de la liste des séries', 'Récupération du guide'], m3u: ['Connexion au serveur', 'Lecture des chaînes', 'Récupération du guide'] };
  const hasCat = (s) => s.counts.channels > 0 && !s.fresh;

  function runSync(s, refreshing) {
    const app = W.app(); app.st[s.id] = 'sync'; clearInterval(jobs[s.id] && jobs[s.id].t);
    const steps = STEPS[kindOf(s)]; const code = fail[s.id];
    const stopAt = code === 'SOURCE_AUTH_FAILED' || code === 'SOURCE_EXPIRED' ? 1 : code === 'SOURCE_UNREACHABLE' ? 0 : code ? (kindOf(s) === 'm3u' ? 1 : 2) : steps.length;
    const j = jobs[s.id] = { step: 0, refreshing, n: 0, t: null };
    j.t = setInterval(() => {
      j.n += 1; if (j.n % 2 === 0) j.step += 1;
      if (j.step >= stopAt) {
        clearInterval(j.t); delete jobs[s.id];
        if (code) { app.st[s.id] = 'err'; s.err = code; s.errAt = 'à l\'instant'; } else {
          app.st[s.id] = 'ok'; s.err = null; s.lastSync = 'à l\'instant'; if (s.fresh) { s.fresh = false; s.justReady = true; }
          if (s.id === 'src1' && S.sourceError) PROTO.setState('sourceError', false);
        }
      }
      if (WEB.ctx && (WEB.ctx.path === `/fr/app/sources/${s.id}` || WEB.ctx.path === '/fr/app/sources')) WEB.render(true);
    }, 450);
  }
  function progress(s) {
    const j = jobs[s.id] || (s.id === 'src1' && S.syncing ? { step: 3, refreshing: true } : null); if (!j) return '';
    const steps = STEPS[kindOf(s)];
    return `<div class="w-box sp" role="status"><h2>${j.refreshing ? 'Actualisation en cours' : 'Import en cours'}</h2><p class="mut small">Une grosse playlist peut prendre jusqu'à une minute. Cette page se met à jour toute seule.</p>
      <ol class="steps">${steps.map((t, i) => `<li class="${i <= j.step ? 'on' : ''}"><span aria-hidden="true">${i < j.step ? '✓' : i === j.step ? '…' : '·'}</span> ${t}${S.syncCounts && i === j.step && /chaînes|films|séries/.test(t) ? ` <span class="mono small mut">· ${nf(Math.round(((j.n % 2) + 1) * (t.includes('films') ? 1840 : t.includes('séries') ? 31 : 82)))} lus</span> ${NB}` : ''}</li>`).join('')}</ol></div>`;
  }
  function errorPanel(s) {
    const code = codeOf(s); if (!code || jobs[s.id]) return '';
    const cred = code === 'SOURCE_AUTH_FAILED' || code === 'SOURCE_EXPIRED';
    return `<div class="w-box errb" role="alert"><h2>${hasCat(s) ? 'L\'actualisation a échoué' : 'L\'import a échoué'}</h2><p>${ERR[code]}</p><p class="mut small">Constaté ${s.errAt || 'il y a 20 minutes'}</p>
      <div class="row"><a class="wl" href="/fr/app/sources/${s.id}?edit=connection#correct">${cred ? 'Corriger les identifiants' : kindOf(s) === 'xtr' ? 'Corriger la source' : 'Corriger l\'adresse'}</a><button class="wb sec" data-act="sretrysync:${s.id}">Réessayer</button></div></div>`;
  }
  ACTS.sretrysync = (id) => {
    const s = W.sources().find((x) => x.id === id);
    // Same thing again: a refused password stays refused, a server that did not answer may answer now.
    const code = codeOf(s); fail[id] = code === 'SOURCE_UNREACHABLE' ? null : code;
    if (id === 'src1' && S.sourceError) { W.app().st.src1 = 'pending'; s.err = fail[id]; }
    runSync(s, hasCat(s)); WEB.render(true);
  };

  function sourcesPage() {
    const list = W.sources(); const a = W.active();
    const head = '<h1>Sources</h1><p class="mut sub">Les accès TV rattachés à votre compte. Ils se synchronisent sur tous vos appareils.</p>';
    if (S.sourcesUnavailable) return `${head}<div class="w-empty"><h2>Sources indisponibles pour le moment</h2><p class="mut">Réessayez dans un instant.</p></div>`;
    if (!list.length) return `${head}<div class="w-empty big"><h2>Aucune source enregistrée pour l'instant.</h2><p class="mut">Ajoutez une playlist M3U ou un compte Xtream Codes : Lumo vérifie tout et vous dit ce qui coince, le cas échéant.</p><a class="wb pri" href="/fr/app/sources/new">Ajouter une source</a></div>`;
    const card = (s) => {
      const [k, l] = W.statusOf(s); const err = k === 'err'; const j = jobs[s.id];
      const counts = [`${nf(s.counts.channels)} chaîne${s.counts.channels > 1 ? 's' : ''}`, s.counts.films ? `${nf(s.counts.films)} films` : '', s.counts.series ? `${nf(s.counts.series)} séries` : ''].filter(Boolean).join(' · ');
      return `<li class="sc"><div class="sc-h"><b>${esc(s.name)}</b><span class="kb mono">${kindOf(s)}</span><span class="grow"></span><span class="st-l ${k}"><span class="dot ${k}"></span>${l}</span></div>
        <p class="mut small">${s.fresh ? 'jamais synchronisée' : `vérifiée ${esc(s.lastSync)}`}</p>${hasCat(s) ? `<p class="small" aria-label="Contenus disponibles">${counts}</p>` : ''}
        ${j && S.syncCounts ? `<div class="bar thin"><i style="width:${Math.round(((j.step + 0.5) / STEPS[kindOf(s)].length) * 100)}%"></i></div>` : ''}
        <div class="row">${a && a.id === s.id ? '<span class="ok small">✓ Active sur cet appareil</span>' : `<button class="wb sec sm" data-act="usesrc:${s.id}" aria-label="Utiliser ${esc(s.name)}">Utiliser cette source</button>`}<span class="grow"></span>${err ? `<a class="wb out sm" href="/fr/app/sources/${s.id}?edit=connection#correct">Corriger</a>` : ''}<a class="wb out sm" href="/fr/app/sources/${s.id}" aria-label="Gérer ${esc(s.name)}">Gérer</a></div></li>`;
    };
    return `${head}<ul class="scl">${list.map(card).join('')}</ul>
      ${S.sourcesLimit ? '<div class="w-box"><h2>Ce compte peut contenir 5 sources</h2><p class="mut">Supprimez une source existante pour en ajouter une autre.</p></div>' : `<p class="mut small">Une deuxième résidence, un autre abonnement ? Ajoutez autant de sources que nécessaire.</p><a class="wb pri" href="/fr/app/sources/new">Ajouter une source</a>`}`;
  }

  // ---- Add a source ------------------------------------------------------------------------
  let draft = { kind: 'XTREAM' };
  function addPage(c) {
    const d = draft; const x = d.kind === 'XTREAM';
    const f = (name, label, hint, o = {}) => `<div class="wf${d.err && d.err.f === name ? ' err' : ''}"><label for="f-${name}">${label}</label><input id="f-${name}" name="${name}" type="${o.type || 'text'}" value="${esc(d[name] || '')}" ${o.ph ? `placeholder="${o.ph}"` : ''} autocomplete="off" ${o.req ? 'required' : ''}>${d.err && d.err.f === name ? `<p class="err-t small">${d.err.m}</p>` : ''}${hint ? `<p class="mut small">${hint}</p>` : ''}</div>`;
    return `<a class="back" href="/fr/app/sources">‹ Revenir à mes sources</a><h1>Ajouter une source</h1><p class="mut sub">Une playlist M3U ou un accès Xtream Codes. Lumo ne fournit aucun contenu : vous apportez le vôtre.</p>
      ${d.err && d.err.top ? `<div class="w-alert err" role="alert">${d.err.top}</div>` : ''}
      <form class="add-f" data-form="sadd" novalidate><fieldset class="kinds"><legend>Type de source</legend>
        <label class="kind${x ? ' on' : ''}"><input type="radio" name="kind" value="XTREAM" ${x ? 'checked' : ''} data-kind><span><b>Xtream Codes</b><small class="mut">Les identifiants d'un panel. Meilleure expérience : catégories, guide et informations de compte.</small></span></label>
        <label class="kind${x ? '' : ' on'}"><input type="radio" name="kind" value="M3U" ${x ? '' : 'checked'} data-kind><span><b>Playlist M3U</b><small class="mut">Une adresse qui renvoie un fichier de playlist.</small></span></label></fieldset>
        ${f('label', 'Nom', 'Pour vous y retrouver si vous en enregistrez plusieurs.', { ph: 'Mon abonnement' })}
        ${x ? `${f('host', 'Adresse du serveur', 'Avec ou sans http://, avec ou sans port. L\'adresse est normalisée pour vous.', { ph: 'panel.exemple.test:8080', req: 1 })}${f('user', 'Identifiant', '', { req: 1 })}${f('pass', 'Mot de passe', 'Chiffré avant d\'être enregistré. Il n\'est jamais réaffiché, y compris à vous.', { type: 'password', req: 1 })}`
          : `${f('url', 'Adresse de la playlist', 'L\'adresse complète, telle que votre fournisseur vous l\'a donnée.', { ph: 'https://fournisseur.exemple.test/liste.m3u', req: 1 })}<div data-xdetect>${xdetect(d.url)}</div>`}
        ${f('epg', 'Guide des programmes (facultatif)', 'Une adresse XMLTV, si votre fournisseur en propose une distincte.')}
        <div class="row"><button class="wb pri" type="submit" ${d.busy ? 'disabled' : ''}>${d.busy ? '<span class="spin-w"></span> Vérification…' : 'Enregistrer la source'}</button><a class="wb out" href="/fr/app/sources">Revenir à mes sources</a></div></form>
      <details class="tryv"><summary class="mut small">Valeurs à essayer dans le prototype</summary><p class="mut small">Serveur contenant « injoignable » : pas de réponse · mot de passe « faux » : identifiants refusés · identifiant « expire » : abonnement expiré · adresse M3U contenant « vide », « page » ou « enorme » : playlist vide, illisible ou trop volumineuse. Toute autre valeur réussit.</p></details>`;
  }
  function xdetect(u) {
    if (!S.xtreamDetect || !u || !/get\.php\?.*username=/.test(u)) return '';
    return `<div class="w-alert ok">${NB} Cette adresse contient des identifiants Xtream Codes. En Xtream, Lumo récupère aussi les catégories, les films, les séries et le guide. <button class="wb sec sm" data-act="toxtr">Passer en Xtream Codes</button></div>`;
  }
  const readDraft = (form) => { const fd = new FormData(form); ['label', 'host', 'user', 'pass', 'url', 'epg'].forEach((k) => { if (fd.has(k)) draft[k] = fd.get(k); }); draft.kind = fd.get('kind'); };
  function addAfter(el) {
    el.querySelectorAll('[data-kind]').forEach((r) => r.addEventListener('change', () => { readDraft(r.form); draft.err = null; WEB.render(true); }));
    const u = el.querySelector('#f-url'); if (u) u.addEventListener('input', () => { el.querySelector('[data-xdetect]').innerHTML = xdetect(u.value); });
  }
  ACTS.toxtr = () => {
    readDraft(document.querySelector('.add-f')); const u = new URL(draft.url.replace(/^(?!https?:)/, 'http://'));
    draft = { ...draft, kind: 'XTREAM', host: u.host, user: u.searchParams.get('username') || '', pass: u.searchParams.get('password') || '' }; WEB.render(true);
  };
  ACTS.sadd = (_, form) => {
    readDraft(form); const d = draft; d.err = null;
    const x = d.kind === 'XTREAM';
    if (x && !d.host.trim()) d.err = { f: 'host', m: 'Renseignez l\'adresse du serveur.' };
    else if (x && !d.user.trim()) d.err = { f: 'user', m: 'Renseignez votre identifiant.' };
    else if (x && !d.pass) d.err = { f: 'pass', m: 'Renseignez votre mot de passe.' };
    else if (!x && !/^https?:\/\/\S+\.\S+/.test(d.url.trim())) d.err = { f: 'url', m: 'Saisissez une adresse complète, commençant par http:// ou https://.' };
    else if (S.sourcesLimit) d.err = { top: ERR.SOURCE_LIMIT_REACHED };
    if (d.err) { WEB.render(true); return; }
    d.busy = true; WEB.render(true);
    setTimeout(() => {
      const id = `src${nid++}`; const name = d.label.trim() || (x ? d.host.replace(/^https?:\/\//, '').split(/[:/]/)[0] : 'Ma playlist');
      const s = { id, name, type: x ? 'Xtream Codes' : 'M3U', status: 'pending', lastSync: '', fresh: true, counts: x ? { channels: D.channels.length, films: D.films.length, series: D.series.length } : { channels: 87, films: 0, series: 0 } };
      fail[id] = x ? (/injoignable/.test(d.host) ? 'SOURCE_UNREACHABLE' : d.pass === 'faux' ? 'SOURCE_AUTH_FAILED' : /expire/.test(d.user) ? 'SOURCE_EXPIRED' : null)
        : (/vide/.test(d.url) ? 'SOURCE_EMPTY' : /page/.test(d.url) ? 'SOURCE_INVALID_FORMAT' : /enorme/.test(d.url) ? 'SOURCE_TOO_LARGE' : null);
      ORIGIN[id] = x ? `http://${d.host.replace(/^https?:\/\//, '')}` : d.url.replace(/\?.*$/, '?…');
      conn[id] = x ? { host: d.host, user: d.user } : { url: d.url };
      W.app().added.push(s); if (!PROTO.state.multiSource && W.sources().length > 1) PROTO.state.multiSource = true;
      draft = { kind: 'XTREAM' }; runSync(s, false); go(`/fr/app/sources/${id}`);
    }, 900);
  };

  // ---- Source detail --------------------------------------------------------------------------------
  function detail(c) {
    const id = c.params.id; const s = W.sources().find((x) => x.id === id);
    if (!s) return '<a class="back" href="/fr/app/sources">‹ Mes sources</a><div class="w-empty big"><h2>Cette source n\'existe plus</h2><p class="mut">Elle a été supprimée, peut-être depuis un autre appareil. Son catalogue et les données qui s\'y rattachaient sont partis avec elle.</p><a class="wb sec" href="/fr/app/sources">Mes sources</a></div>';
    const a = W.active(); const running = !!jobs[s.id] || (s.id === 'src1' && S.syncing); const code = codeOf(s);
    const editing = !running && c.q.get('edit') === 'connection'; const confirming = c.q.get('confirm') === 'delete';
    const limited = !running && c.q.get('sync') === 'limited';
    const cat = hasCat(s) ? `<div class="w-box"><h2>${s.justReady ? 'Source prête' : 'Catalogue disponible'}</h2>${running ? '<p class="mut small">Le catalogue déjà importé reste consultable pendant la mise à jour.</p>' : code ? '<p class="mut small">Le dernier catalogue importé reste consultable. Ce catalogue peut être ancien.</p>' : ''}
      <p>${nf(s.counts.channels)} chaînes · ${s.id === 'src1' || kindOf(s) === 'xtr' ? 12 : 6} catégories</p>
      <dl class="dl"><dt>Dernière synchronisation</dt><dd>${esc(s.lastSync)}</dd>${kindOf(s) === 'xtr' ? '<dt>Abonnement valable jusqu\'au</dt><dd>14 mars 2027</dd><dt>Lectures simultanées autorisées</dt><dd>2</dd>' : ''}</dl>
      <div class="row"><a class="wb sec sm" href="/fr/app/sources/${s.id}/channels">Voir les chaînes</a>${s.counts.films ? `<a class="wb sec sm" href="/fr/app/sources/${s.id}/vod">Parcourir les films</a>` : ''}${s.counts.series ? `<a class="wb sec sm" href="/fr/app/sources/${s.id}/series">Parcourir les séries</a>` : ''}</div></div>` : '';
    const act = hasCat(s) ? `<div class="w-box slim">${a && a.id === s.id ? `<p class="ok">✓ Active sur cet appareil</p>${s.justReady ? `<a class="wb pri" href="/fr/app">Découvrir mon catalogue</a>` : ''}` : `<button class="wb pri" data-act="usesrc:${s.id}">Utiliser cette source</button><p class="mut small">Ce choix ne vaut que pour cet appareil.</p>`}</div>` : '';
    const cn = conn[s.id] || {}; const xt = kindOf(s) === 'xtr';
    const correct = editing ? `<form class="w-box" id="correct" data-form="scorrect"><h2>Corriger cette source</h2><p class="mut small">Le catalogue actuel reste consultable : la source est réimportée dès l'enregistrement.</p>
      ${xt ? `<div class="wf"><label for="c-host">Adresse du serveur</label><input id="c-host" name="host" value="${esc(cn.host || '')}"></div><div class="wf"><label for="c-user">Identifiant</label><input id="c-user" name="user" value="${esc(cn.user || '')}"></div><div class="wf"><label for="c-pass">Mot de passe</label><input id="c-pass" name="pass" type="password" autocomplete="off"><p class="mut small">Laissez vide pour garder le mot de passe enregistré.</p></div>`
        : `<div class="wf"><label for="c-url">Adresse de la playlist</label><input id="c-url" name="url" value="${esc(cn.url || '')}"></div>`}
      <div class="row"><button class="wb pri">Enregistrer et réimporter</button><a class="wb out" href="/fr/app/sources/${s.id}">Annuler</a></div></form>` : '';
    const auto = s.auto !== false; const wait = lastManual[s.id] ? Math.max(1, 5 - Math.floor((Date.now() - lastManual[s.id]) / 60000)) : 0;
    const manage = `<section class="w-box"><h2>Gérer cette source</h2>
      <form data-form="sren" class="ren"><div class="wf${s.renErr ? ' err' : ''}"><label for="f-ren">Nom</label><div class="row"><input id="f-ren" name="name" value="${esc(s.name)}" maxlength="60"><button class="wb sec">Renommer</button></div>${s.renErr ? '<p class="err-t small">Donnez un nom à cette source.</p>' : ''}</div></form>
      <div class="mg"><div><b>${auto ? 'Actualisation automatique activée' : 'Actualisation automatique désactivée'}</b><p class="mut small">Le serveur réimporte votre catalogue de lui-même, même quand tous vos appareils sont éteints.</p></div><button class="wb out sm" data-act="sauto:${s.id}">${auto ? 'Désactiver' : 'Activer'}</button></div>
      <div class="mg"><div><b>Actualiser maintenant</b><p class="mut small">Le catalogue actuel reste consultable pendant l'actualisation.</p></div><button class="wb out sm" data-act="snow:${s.id}" ${running ? 'disabled' : ''}>${running ? 'Actualisation en cours…' : 'Actualiser maintenant'}</button></div>
      ${limited ? `<div class="w-alert" role="status"><b>Actualisation trop rapprochée</b><br>Le serveur limite les actualisations manuelles pour protéger votre compte chez votre fournisseur. ${wait === 1 ? 'À nouveau possible dans environ 1 minute.' : `À nouveau possible dans environ ${wait} minutes.`}</div>` : ''}
      ${c.q.get('sync') === 'failed' ? '<div class="w-alert err">L\'actualisation n\'a pas pu être lancée. Réessayez.</div>' : ''}
      <div class="mg dz">${confirming ? `<div class="conf" id="confirm" role="alertdialog"><h3>Supprimer « ${esc(s.name)} » ?</h3><p>Son catalogue, vos favoris, vos progressions de lecture, vos chaînes récentes et les films et séries de « Ma liste » sur cette source seront supprimés.</p><p class="mut small">Vos autres sources et leurs données sont conservées.<br>Cela ne résilie pas votre abonnement auprès du fournisseur.<br>Ajouter à nouveau cette source ne restaurera pas les données supprimées.</p>
        ${c.q.get('delete') === 'failed' ? '<p class="err-t small">La suppression n\'a pas pu être confirmée. Réessayez.</p>' : ''}<div class="row"><button class="wb dan" data-act="sdel:${s.id}">Supprimer définitivement</button><a class="wb out" href="/fr/app/sources/${s.id}">Annuler</a></div></div>`
        : `<a class="wb dan out-d sm" href="/fr/app/sources/${s.id}?confirm=delete#confirm">Supprimer cette source</a>`}</div></section>`;
    return `<a class="back" href="/fr/app/sources">‹ Mes sources</a><h1>${esc(s.name)}</h1><p class="mut sub"><span class="kb mono">${kindOf(s)}</span> ${esc(ORIGIN[s.id] || '')}</p>
      <div class="sd">${progress(s)}${errorPanel(s)}${correct}${cat}${act}${manage}</div>`;
  }
  ACTS.scorrect = (_, f) => {
    const s = W.sources().find((x) => x.id === WEB.ctx.params.id); const fd = new FormData(f); const cn = conn[s.id] || (conn[s.id] = {});
    ['host', 'user', 'url'].forEach((k) => { if (fd.has(k)) cn[k] = fd.get(k); });
    const pass = fd.get('pass');
    fail[s.id] = kindOf(s) === 'xtr' ? (/injoignable/.test(cn.host) ? 'SOURCE_UNREACHABLE' : pass === 'faux' ? 'SOURCE_AUTH_FAILED' : /expire/.test(cn.user) ? 'SOURCE_EXPIRED' : !pass && codeOf(s) === 'SOURCE_AUTH_FAILED' ? 'SOURCE_AUTH_FAILED' : null)
      : (/vide/.test(cn.url) ? 'SOURCE_EMPTY' : /page/.test(cn.url) ? 'SOURCE_INVALID_FORMAT' : null);
    if (s.id === 'src1' && S.sourceError) { W.app().st.src1 = 'pending'; }
    runSync(s, hasCat(s)); go(`/fr/app/sources/${s.id}`);
  };
  ACTS.sren = (_, f) => { const s = W.sources().find((x) => x.id === WEB.ctx.params.id); const n = f.name.value.trim(); s.renErr = !n; if (n) { s.name = n; WEB.toast('Source renommée'); } WEB.render(true); };
  ACTS.sauto = (id) => { const s = W.sources().find((x) => x.id === id); s.auto = s.auto === false; WEB.render(true); };
  ACTS.snow = (id) => {
    const s = W.sources().find((x) => x.id === id);
    if (S.syncLaunchFails) { go(`/fr/app/sources/${id}?sync=failed`); return; }
    if (lastManual[id] && Date.now() - lastManual[id] < 5 * 60000) { go(`/fr/app/sources/${id}?sync=limited`); return; }
    lastManual[id] = Date.now(); fail[id] = fail[id] || null; runSync(s, true); WEB.render(true);
  };
  ACTS.sdel = (id, b) => {
    if (S.deleteFails) { go(`/fr/app/sources/${id}?confirm=delete&delete=failed#confirm`); return; }
    b.disabled = true; b.textContent = 'Suppression…';
    setTimeout(() => {
      const app = W.app(); const s = W.sources().find((x) => x.id === id); app.deleted.add(id); clearInterval(jobs[id] && jobs[id].t); delete jobs[id];
      if (id === 'src1') { app.cw.length = 0; app.favs.length = 0; app.recent.length = 0; window.WEBVOD.wl().clear(); }
      if (app.activeId === id) { const rest = W.sources(); app.activeId = rest.length ? rest[0].id : null; }
      go('/fr/app/sources'); WEB.toast(`« ${esc(s.name)} » supprimée`);
    }, 700);
  };

  // ===== Pages ==================================================================================
  W.page('/fr/app/favorites', { title: 'Favoris', render: favorites, after: (el) => { const i = el.querySelector('#f-gn, #f-gr'); if (i) { i.focus(); i.select(); } }, notes: () => [
    'Favoris de la source active, rangés en groupes qui appartiennent au compte. « Tous les favoris » montre chaque chaîne une fois, avec « Dans : … ».',
    'Vue « Tous » : Organiser (choisir ses groupes) et « Retirer de tous mes favoris », qui demande confirmation en citant les groupes. Vue d\'un groupe : Monter, Descendre, « Retirer du groupe ».',
    'Groupes : Nouveau groupe, Renommer, Supprimer le groupe (ses chaînes vont dans « Favoris », rien n\'est retiré), Avancer, Reculer. Le groupe « Favoris » ne se supprime pas.',
    'États : détails indisponibles, chaîne retirée de la source, retrait incomplet avec Réessayer, modification non confirmée. Avec « Groupes de favoris », l\'étoile du Direct ouvre ces mêmes groupes.',
    NEW('« Annuler » après un retrait (état « Annuler un retrait ») ; le nombre de chaînes sur chaque groupe (état).'),
  ] });
  W.page('/fr/app/watchlist', { title: 'Ma liste', render: watchlist, notes: () => [
    'Les films et séries gardés pour plus tard, dans la source active, du plus récent au plus ancien. Filtres Tous · Films · Séries avec leur nombre, 24 par page.',
    'Un titre sorti du catalogue reste visible, grisé, avec « Indisponible » et « Retirer de ma liste » (état).',
    'États : liste vide (avec Parcourir les films / les séries), filtre vide, page qui n\'existe plus, liste qui ne se charge pas (« Ce n\'est pas une liste vide »), modification non confirmée.',
    NEW('la progression sur l\'affiche d\'un titre commencé (état) ; « Annuler » après un retrait (état « Annuler un retrait »).'),
  ] });
  W.page('/fr/app/sources', { title: 'Sources', render: sourcesPage, notes: () => [
    'Chaque source : nom, type (xtr / m3u), état, « vérifiée il y a… », ce qu\'elle contient, « Utiliser cette source » ou « Active sur cet appareil », Gérer, et Corriger si elle est en erreur.',
    'États : aucune source, sources indisponibles, limite de sources atteinte.',
    NEW('la progression de l\'import sur la carte (état « Import détaillé »).'),
  ] });
  W.page('/fr/app/sources/new', { title: 'Ajouter une source', render: addPage, after: addAfter, notes: () => [
    'Xtream Codes (serveur, identifiant, mot de passe) ou playlist M3U (adresse), un nom, le guide en option. « Enregistrer la source » passe à « Vérification… », puis ouvre la fiche, où l\'import se suit étape par étape.',
    'Les refus du fournisseur arrivent pendant l\'import, sur la fiche, avec le bon bouton : Corriger les identifiants, Corriger l\'adresse ou Corriger la source. Le dépliant sous le formulaire liste les valeurs qui échouent.',
    NEW('une adresse M3U qui contient des identifiants Xtream propose de passer en Xtream Codes, champs remplis (état « Détecter Xtream »).'),
  ] });
  W.page('/fr/app/sources/:id', { title: (c) => (W.sources().find((x) => x.id === c.params.id) || { name: 'Source' }).name, render: detail, notes: () => [
    'Import pas à pas : Connexion au serveur, Identifiants acceptés, Lecture des chaînes, des films, des séries, Récupération du guide (trois étapes pour une M3U). La page se met à jour toute seule.',
    'Catalogue disponible : nombres, dernière synchronisation, date d\'expiration et lectures simultanées (Xtream), liens vers chaînes, films, séries. Il reste consultable pendant une actualisation et après un échec.',
    'Erreur : le message du serveur, « Constaté il y a… », Réessayer (un mot de passe refusé le reste ; un serveur qui ne répondait pas peut répondre) et Corriger (?edit=connection, mot de passe laissé vide = gardé).',
    'Gérer : Renommer, actualisation automatique, Actualiser maintenant (une deuxième fois en moins de 5 minutes : « Actualisation trop rapprochée »), Supprimer avec ce qui part et ce qui reste.',
    NEW('le nombre d\'éléments lus pendant l\'étape en cours (état « Import détaillé »).'),
  ] });

  window.WEB_STATES.push(
    { id: 'groupCounts', label: 'Nombre par groupe', group: 'Favoris et Ma liste' },
    { id: 'favUndo', label: 'Annuler un retrait', group: 'Favoris et Ma liste' },
    { id: 'favPartial', label: 'Favoris sans détails', group: 'Favoris et Ma liste' },
    { id: 'favGone', label: 'Chaîne retirée de la source', group: 'Favoris et Ma liste' },
    { id: 'favRemovalPartial', label: 'Retrait incomplet', group: 'Favoris et Ma liste' },
    { id: 'favUnconfirmed', label: 'Modification non confirmée', group: 'Favoris et Ma liste' },
    { id: 'wlGone', label: 'Titre indisponible dans Ma liste', group: 'Favoris et Ma liste' },
    { id: 'wlFailed', label: 'Ma liste ne se charge pas', group: 'Favoris et Ma liste' },
    { id: 'wlUnconfirmed', label: 'Ma liste : modification non confirmée', group: 'Favoris et Ma liste' },
    { id: 'wlProgress', label: 'Progression sur les affiches', group: 'Favoris et Ma liste' },
    { id: 'errUnreachable', label: 'Erreur : serveur injoignable', group: 'Sources' },
    { id: 'errExpired', label: 'Erreur : abonnement expiré', group: 'Sources' },
    { id: 'sourcesLimit', label: 'Limite de sources atteinte', group: 'Sources' },
    { id: 'syncLaunchFails', label: 'L\'actualisation ne se lance pas', group: 'Sources' },
    { id: 'deleteFails', label: 'La suppression échoue', group: 'Sources' },
    { id: 'syncCounts', label: 'Import détaillé', group: 'Sources' },
    { id: 'xtreamDetect', label: 'Détecter Xtream dans une adresse M3U', group: 'Sources' },
  );
  const names = D.sources.map((s) => s.name);
  const prevOn = window.WEB_ONSTATE;
  window.WEB_ONSTATE = (state, changed) => {
    prevOn(state, changed);
    if (!changed) {
      Object.values(jobs).forEach((j) => clearInterval(j.t)); Object.keys(jobs).forEach((k) => delete jobs[k]);
      D.sources.forEach((s, i) => { s.name = names[i]; s.err = null; s.auto = true; s.renErr = false; s.lastSync = i ? 'hier' : 'il y a 2 h'; });
      G = null; notice = null; lastUndo = null; wlTouched = false; lastManual = {}; draft = { kind: 'XTREAM' }; Object.keys(fail).forEach((k) => delete fail[k]);
    }
    if (changed === 'sourceError') { W.app().st.src1 = undefined; }
  };
})();
