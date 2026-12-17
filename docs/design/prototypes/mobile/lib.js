/*
 * Lumo prototype — Android phone, step 4: Search (pushed from Explorer) and Bibliothèque
 * (Chaînes favorites, Ma liste, and a proposed Historique).
 *
 * Faithful to SearchMobileScreen and the library graph: field "Chaînes, films, séries",
 * filters Tous · Chaînes · Films · Séries under the field (only the types the source
 * has), "Tous" groups 4 per type with "Voir tous", a filter pages by 20 with "Afficher
 * plus"; Ma liste with Tous / Films / Séries, "Indisponible" cards and its empty state.
 * Proposals are marked.
 */
(function () {
  'use strict';

  const M = window.M;
  const { app, S, D, A, esc, dur, nf, ACTS, SCREENS, NOTES, NEW, byId } = M;

  // ---- Search engine: accents and case ignored, each word must start a word ----------------
  const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
  const words = (s) => norm(s).split(/[^a-z0-9]+/).filter(Boolean);
  function score(text, q) {
    const qs = words(q); if (!qs.length) return 0;
    const ws = words(text);
    if (!qs.every((x) => ws.some((w) => w.startsWith(x)))) return 0;
    return norm(text).startsWith(norm(q).trim()) ? 3 : ws[0].startsWith(qs[0]) ? 2 : 1;
  }
  function search(q) {
    const chans = M.chans(); const vod = M.hasVod() && !S.syncing;
    const num = /^\d+$/.test(q.trim()) ? q.trim() : null;
    const rank = (list, f) => list.map((i) => [score(f(i), q), i]).filter((x) => x[0]).sort((a, b) => b[0] - a[0]).map((x) => x[1]);
    return {
      ch: num ? chans.filter((c) => String(c.number).startsWith(num)) : rank(chans, (c) => c.name),
      fi: vod && !num ? rank(D.films, (f) => `${f.title} ${f.genres.join(' ')}`) : [],
      se: vod && !num ? rank(D.series, (s) => `${s.title} ${s.genres.join(' ')}`) : [],
      now: num ? [] : chans.filter((c) => { const p = D.nowOn(c); return p && score(p.title, q); }),
    };
  }

  // ---- Search screen ------------------------------------------------------------------------
  const sr = { q: '', filter: 'all', pages: 1, recent: ['brigade', 'phare', 'sport'] };
  const TITLES = { ch: 'Chaînes', fi: 'Films', se: 'Séries', now: 'À l\'antenne' };
  const NOUN = { ch: ['chaîne', 'chaînes'], fi: ['film', 'films'], se: ['série', 'séries'], now: ['programme', 'programmes'] };
  const types = () => ['ch', ...(M.hasVod() ? ['fi', 'se'] : []), 'now'];
  function chRow(c, hit) {
    const p = D.nowOn(c);
    return `<div class="lv-row tapc" data-tap="splay:${c.id}" data-long="chmenu:${c.id}">${A.logo(c)}<div class="grow"><div class="nm"><span class="num">${c.number}</span>${esc(c.name)}</div>
      <div class="pg">${p ? (hit ? `<b class="hit">${esc(p.title)}</b>` : esc(p.title)) : '<span class="mut">Pas de programme annoncé</span>'}</div></div></div>`;
  }
  const poster = (i) => `<div class="g-card tapc" data-tap="sopen:${i.id}" data-long="itemmenu:${i.id}"><div class="img">${A.poster(i, { noBadge: true })}</div></div>`;
  function filters(r) {
    const n = r ? Object.fromEntries(types().map((t) => [t, r[t].length])) : null;
    const total = n ? Object.values(n).reduce((a, b) => a + b, 0) : null;
    return `<div class="rail-x chips-x s-chips">${[['all', 'Tous'], ...types().map((t) => [t, TITLES[t]])].map(([id, l]) => {
      const c = n ? (id === 'all' ? total : n[id]) : null;
      return `<button class="chip-m${sr.filter === id ? ' on' : ''}${c === 0 ? ' zero' : ''}" data-tap="sfilt:${id}">${l}${c != null ? ` <span>${c}</span>` : ''}</button>`;
    }).join('')}</div>`;
  }
  function results() {
    const q = sr.q.trim();
    if (!q) {
      return `${filters(null)}<div class="s-body">${sr.recent.length ? `<div class="rail-h" style="margin-top:6px"><h2>Recherches récentes</h2><button class="more" data-tap="srclear">Effacer</button></div>
        ${sr.recent.map((x) => `<button class="sh-row s-rec" data-tap="srecent:${esc(x)}"><span class="i">↺</span><span class="grow">${esc(x)}</span><span class="mut">↖</span></button>`).join('')}` : ''}
        <p class="s-invite">Recherchez parmi vos chaînes, vos films et vos séries${sr.filter !== 'all' ? ` — ici, ${TITLES[sr.filter].toLowerCase()} seulement` : ''}. Un numéro trouve une chaîne.</p></div>`;
    }
    if (S.searching) return `${filters(null)}<div class="s-body"><p class="s-invite"><span class="spin small"></span> Recherche en cours…</p></div>`;
    const r = search(q);
    const total = types().reduce((t, k) => t + r[k].length, 0);
    const none = `<div class="m-empty" style="padding-top:24px"><h2>Aucun résultat pour « ${esc(q)} »</h2><p>dans <b>${esc(M.source().name)}</b>. Vérifiez l'orthographe, ou essayez le début d'un mot.</p></div>`;
    let body = '';
    if (!total) body = none;
    else if (sr.filter === 'all') {
      body = types().filter((t) => r[t].length).map((t) => {
        const list = r[t]; const shown = list.slice(0, 4);
        const cards = t === 'ch' || t === 'now' ? shown.map((c) => chRow(c, t === 'now')).join('') : `<div class="g-grid four">${shown.map(poster).join('')}</div>`;
        return `<section class="s-sec"><div class="rail-h"><h2>${TITLES[t]} <span class="mut">${list.length}</span></h2>${list.length > 4 ? `<button class="more" data-tap="sfilt:${t}">Voir tous ›</button>` : ''}</div>${cards}</section>`;
      }).join('');
    } else {
      const list = r[sr.filter];
      if (!list.length) {
        const others = types().filter((t) => r[t].length);
        body = `<div class="m-empty" style="padding-top:24px"><h2>${{ ch: 'Aucune chaîne', fi: 'Aucun film', se: 'Aucune série', now: 'Aucun programme en cours' }[sr.filter]} pour « ${esc(q)} »</h2>
          <p>Mais ${others.map((t) => `${r[t].length} ${NOUN[t][r[t].length > 1 ? 1 : 0]}`).join(', ')}.</p><button class="pbtn" data-tap="sfilt:all" style="max-width:200px;margin:0 auto">Voir tous les résultats</button></div>`;
      } else {
        const shown = list.slice(0, sr.pages * 20);
        body = (sr.filter === 'ch' || sr.filter === 'now' ? shown.map((c) => chRow(c, sr.filter === 'now')).join('') : `<div class="g-grid">${shown.map(poster).join('')}</div>`)
          + (list.length > shown.length ? `<button class="pbtn" data-tap="smore" style="width:auto;margin:16px var(--px) 0;padding:0 20px">Afficher plus · ${nf(list.length - shown.length)} restants</button>` : '');
      }
    }
    return `${filters(r)}<div class="s-body">${S.syncing && M.hasVod() ? '<div class="m-notice"><div class="grow">Films et séries en cours de téléchargement : ils apparaîtront dans les résultats dès la fin.</div></div>' : ''}${body}</div>`;
  }
  SCREENS.search = {
    render() {
      return `<div class="s-top"><div class="s-field"><span>⌕</span><input type="search" placeholder="${sr.filter === 'all' ? 'Chaînes, films, séries' : { ch: 'Nom ou numéro de chaîne', fi: 'Titre ou genre de film', se: 'Titre ou genre de série', now: 'Programme en cours' }[sr.filter]}" value="${esc(sr.q)}" autocomplete="off" enterkeyhint="search">
        ${sr.q ? '<button class="ph-icon xs" data-tap="sclear" aria-label="Effacer">✕</button>' : ''}</div><button class="ph-link" data-tap="back">Annuler</button></div>
        <div class="m-scroll s-res">${results()}</div>`;
    },
    after(el) {
      const i = el.querySelector('.s-field input');
      setTimeout(() => { i.focus(); i.setSelectionRange(i.value.length, i.value.length); }, 0);
      let t = null;
      i.addEventListener('input', () => {
        sr.q = i.value; sr.pages = 1;
        clearTimeout(t); t = setTimeout(() => { el.querySelector('.s-res').innerHTML = results(); syncClear(el); }, 200);
        syncClear(el);
      });
      i.addEventListener('keydown', (e) => { if (e.key === 'Enter') { i.blur(); remember(); } });
    },
  };
  function syncClear(el) {
    const f = el.querySelector('.s-field');
    let x = f.querySelector('[data-tap="sclear"]');
    if (sr.q && !x) f.insertAdjacentHTML('beforeend', '<button class="ph-icon xs" data-tap="sclear" aria-label="Effacer">✕</button>');
    if (!sr.q && x) x.remove();
  }
  function remember() { const q = sr.q.trim().toLowerCase(); if (q.length < 2) return; sr.recent = [q, ...sr.recent.filter((x) => x !== q)].slice(0, 6); }
  function reresults() { const el = document.querySelector('.m-screen'); el.querySelector('.s-res').innerHTML = results(); el.querySelector('.s-res').scrollTop = 0; const i = el.querySelector('.s-field input'); i.placeholder = sr.filter === 'all' ? 'Chaînes, films, séries' : { ch: 'Nom ou numéro de chaîne', fi: 'Titre ou genre de film', se: 'Titre ou genre de série', now: 'Programme en cours' }[sr.filter]; }
  NOTES.search = () => [
    'Le champ est actif à l\'ouverture : le clavier du téléphone monte tout de suite. Les résultats suivent la saisie, sans bouton « Valider ».',
    'Filtres Tous · Chaînes · Films · Séries juste sous le champ, avant les résultats ; seulement les types que la source contient. On peut choisir le filtre avant de taper.',
    NEW('le nombre de résultats de chaque filtre, mis à jour pendant la saisie, et un filtre « À l\'antenne » (programmes en cours) — comme sur le téléviseur.'),
    '« Tous » : 4 résultats par type et « Voir tous ». Un filtre : 20 résultats, puis « Afficher plus ».',
    NEW('les recherches récentes (absentes aujourd\'hui), retenues quand on ouvre un résultat ; « Effacer » les oublie.'),
    'Un numéro (« 12 ») trouve les chaînes ; accents et majuscules ne comptent pas.',
  ];
  ACTS.search = () => { sr.pages = 1; M.push('search'); };
  ACTS.sfilt = (f) => { sr.filter = f; sr.pages = 1; reresults(); };
  ACTS.smore = () => { sr.pages += 1; const el = document.querySelector('.s-res'); const y = el.scrollTop; el.innerHTML = results(); el.scrollTop = y; };
  ACTS.sclear = () => { sr.q = ''; const i = document.querySelector('.s-field input'); i.value = ''; i.focus(); syncClear(document.querySelector('.m-screen')); reresults(); };
  ACTS.srecent = (q) => { sr.q = q; const i = document.querySelector('.s-field input'); i.value = q; syncClear(document.querySelector('.m-screen')); reresults(); };
  ACTS.srclear = () => { sr.recent = []; reresults(); };
  ACTS.splay = (id) => { remember(); ACTS.play(id); };
  ACTS.sopen = (id) => { remember(); ACTS.open(id); };

  // ---- Bibliothèque -----------------------------------------------------------------------------
  const lib = { list: 'all', edit: false };
  const favs = () => [...app.favorites].map((id) => byId[id]).filter(Boolean);
  SCREENS.library = {
    render(arg) {
      const sec = arg || (app.myList.size ? 'list' : 'fav');
      const body = { fav: favHtml, list: listHtml, hist: histHtml }[sec]();
      return `${M.header()}<h1 class="m-title">Bibliothèque</h1><div class="m-strip">${[['fav', 'Chaînes favorites'], ['list', 'Ma liste'], ['hist', 'Historique']].map(([id, l]) => `<button class="${id === sec ? 'on' : ''}" data-tap="libsec:${id}">${l}</button>`).join('')}</div>${body}`;
    },
  };
  ACTS.libsec = (sec) => { app.stacks.library[0].arg = sec; lib.edit = false; M.render(); };

  function favHtml() {
    const list = favs();
    if (!list.length) return '<div class="m-scroll"><div class="m-empty"><h2>Aucune chaîne favorite</h2><p>Touchez ♡ à côté d\'une chaîne dans le Direct : elle arrive ici et sur l\'accueil, dans cet ordre.</p><button class="pbtn" data-tap="explore:live" style="max-width:220px;margin:0 auto">Parcourir le Direct</button></div></div>';
    return `<div class="lib-bar"><span class="mut">${list.length} chaîne${list.length > 1 ? 's' : ''} · l'ordre est celui de l'accueil</span><button class="ph-link" data-tap="favedit">${lib.edit ? 'Terminé' : 'Modifier'}</button></div>
      <div class="m-scroll">${list.map((c, i) => { const p = D.nowOn(c); const off = !M.chans().includes(c);
        return `<div class="lv-row fav-r${lib.edit ? ' edit' : ' tapc'}${off ? ' off' : ''}" ${lib.edit ? '' : `data-tap="play:${c.id}" data-long="chmenu:${c.id}"`}>
          <span class="pos">${i + 1}</span>${A.logo(c)}<div class="grow"><div class="nm">${esc(c.name)}</div><div class="pg">${off ? 'Indisponible dans la source active' : p ? esc(p.title) : '<span class="mut">Pas de programme annoncé</span>'}</div></div>
          ${lib.edit ? `<button class="ph-icon xs" data-tap="favmv:${c.id}:-1" ${i === 0 ? 'disabled' : ''} aria-label="Monter">▲</button><button class="ph-icon xs" data-tap="favmv:${c.id}:1" ${i === list.length - 1 ? 'disabled' : ''} aria-label="Descendre">▼</button><button class="ph-icon xs del" data-tap="favdel:${c.id}" aria-label="Retirer">✕</button>` : ''}</div>`; }).join('')}</div>`;
  }
  ACTS.favedit = () => { lib.edit = !lib.edit; M.render(); };
  ACTS.favmv = (a) => {
    const [id, d] = a.split(':'); const l = [...app.favorites]; const i = l.indexOf(id); const j = i + +d;
    [l[i], l[j]] = [l[j], l[i]]; app.favorites = new Set(l);
    const sc = document.querySelector('.m-screen .m-scroll'); const y = sc.scrollTop; M.render(); document.querySelector('.m-screen .m-scroll').scrollTop = y;
  };
  ACTS.favdel = (id) => {
    const c = byId[id]; const before = [...app.favorites];
    app.favorites.delete(id); M.render();
    undoToast(`${c.name} retirée des favoris`, () => { app.favorites = new Set(before); M.render(); });
  };
  function undoToast(text, undo) {
    M.toast(text);
    const t = document.querySelector('.stage.phone .ph-toast');
    t.innerHTML = `${esc(text)} <button class="ph-link undo">Annuler</button>`;
    t.style.pointerEvents = 'auto';
    t.querySelector('.undo').onclick = (e) => { e.stopPropagation(); undo(); t.classList.remove('is-in'); t.style.pointerEvents = ''; };
    setTimeout(() => { t.style.pointerEvents = ''; }, 2700);
  }

  function listHtml() {
    const all = [...app.myList].reverse().map((id) => byId[id]).filter(Boolean);
    if (!all.length) {
      return `<div class="m-scroll"><div class="m-empty"><h2>Votre liste est vide</h2><p>Touchez « Ajouter à ma liste » sur une fiche pour garder un film ou une série à regarder plus tard.</p>
        <div class="row"><button class="pbtn" data-tap="explore:films">Parcourir les films</button><button class="pbtn" data-tap="explore:series">Parcourir les séries</button></div></div></div>`;
    }
    const nF = all.filter((i) => i.kind === 'film').length; const nS = all.length - nF;
    const list = lib.list === 'all' ? all : all.filter((i) => (lib.list === 'film' ? i.kind === 'film' : i.kind === 'series'));
    const off = !M.hasVod();
    return `<div class="rail-x chips-x">${[['all', 'Tous', all.length], ['film', 'Films', nF], ['series', 'Séries', nS]].map(([id, l, n]) => `<button class="chip-m${lib.list === id ? ' on' : ''}" data-tap="libl:${id}">${l} <span>${n}</span></button>`).join('')}</div>
      <div class="m-scroll">${off ? `<div class="m-notice"><div class="grow"><b>Source sans films ni séries.</b> « ${esc(M.source().name)} » ne contient que des chaînes : vos titres restent dans la liste, indisponibles ici.</div></div>` : ''}
      <div class="g-grid">${list.map((i) => `<div class="g-card tapc${off ? ' off' : ''}" ${off ? `data-tap="unav:${i.id}"` : `data-tap="open:${i.id}"`} data-long="itemmenu:${i.id}"><div class="img">${A.poster(i, { noBadge: true })}${off ? `<span class="unav">Indisponible · ${i.kind === 'film' ? 'Film' : 'Série'}</span>` : ''}</div></div>`).join('')}</div></div>`;
  }
  ACTS.libl = (f) => { lib.list = f; M.render(); };
  ACTS.unav = (id) => M.sheet(`<p class="sh-title">${esc(byId[id].title)}</p><p class="sh-sub">Ce titre n'est pas dans la source active. Il redevient disponible si vous revenez à la source qui le contient.</p>
    <button class="sh-row" data-tap="switcher"><span class="i">⇄</span><span class="grow">Changer de source</span></button><button class="sh-row danger" data-tap="mylist:${id}"><span class="i">✕</span><span class="grow">Retirer de ma liste</span></button>`);

  function histHtml() {
    const cw = app.cw; const rec = app.recent; const seen = [...app.seen].map((id) => byId[id]).filter((i) => i && i.kind === 'film');
    if (!cw.length && !rec.length && !seen.length) return '<div class="m-scroll"><div class="m-empty"><h2>Historique vide</h2><p>Ce que vous regardez apparaîtra ici.</p></div></div>';
    return `<div class="m-scroll">
      ${cw.length ? M.cards.rail('En cours', cw.map(M.cards.cwCard).join('')) : ''}
      ${rec.length ? M.cards.rail('Chaînes regardées récemment', rec.map((c) => M.cards.chCard(c)).join('')) : ''}
      ${seen.length ? M.cards.rail('Films vus', seen.map((i) => M.cards.poCard(i)).join('')) : ''}
      <button class="pbtn ghost danger-t" data-tap="histclear" style="margin-top:6px">Effacer l'historique</button></div>`;
  }
  ACTS.histclear = () => M.sheet(`<p class="sh-title">Effacer l'historique ?</p><p class="sh-sub">Les positions de lecture, les chaînes récentes et les titres vus sont oubliés, sur tous vos appareils. Vos favoris et votre liste restent.</p>
    <button class="pbtn danger" data-tap="histok">Effacer</button><div style="height:10px"></div><button class="pbtn" data-tap="sheetclose">Annuler</button>`);
  ACTS.histok = () => { app.cw = []; app.recent = []; app.seen = new Set(); M.closeSheet(); M.render(); M.toast('Historique effacé'); };

  NOTES.library = (arg) => {
    const sec = arg || (app.myList.size ? 'list' : 'fav');
    return {
      fav: ['Les chaînes favorites, dans l\'ordre de l\'accueil. Toucher lance la chaîne ; appui long : regarder, programme, retirer.',
        NEW('« Modifier » pour changer l\'ordre (▲ ▼) ou retirer une chaîne ; un retrait se rattrape avec « Annuler » dans le message.'),
        'Une favorite absente de la source active reste dans la liste, signalée « Indisponible ».'],
      list: ['Ma liste : Tous · Films · Séries, avec leur nombre. Le dernier ajouté en premier.',
        'Avec une source sans films ni séries, les titres restent, marqués « Indisponible » ; les toucher explique pourquoi et propose de changer de source.',
        'Liste vide : « Parcourir les films » et « Parcourir les séries ».'],
      hist: [NEW('un onglet Historique, comme sur le téléviseur : en cours, chaînes récentes, films vus ; « Effacer l\'historique » demande confirmation et dit ce qui reste.')],
    }[sec];
  };
})();
