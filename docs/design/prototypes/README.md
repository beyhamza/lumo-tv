# docs/design/prototypes — prototypes cliquables

Des écrans qui se comportent comme l'application : focus à la télécommande, boutons,
pages, états d'erreur. Ils reproduisent le **comportement livré** et y posent des
**propositions**, marquées comme telles. Règles générales : [`AGENTS.md`](../../../AGENTS.md) §11.

## Ouvrir

Les pages chargent leurs scripts par des chemins relatifs : il faut un serveur HTTP, pas
un `file://`.

```bash
cd docs/design/prototypes
python -m http.server 8790
```

Puis `http://localhost:8790/` : l'index mène à chaque prototype. Au-dessus de l'écran, une
barre qui ne fait **pas** partie du design : « États simulés » (cases à cocher, et
« Réinitialiser ») et « Annotations » (ce que fait l'élément survolé ou sous le focus, et
ce qui est une proposition).

| Prototype | Fichier | Se pilote |
|---|---|---|
| Android TV, application complète | [`tv/app.html`](tv/app.html) | au clavier : flèches = croix, Entrée = OK (maintenue 0,6 s = appui long), Retour arrière ou Échap = BACK, M = MENU |
| Inscription et activation, TV et téléphone côte à côte | [`parcours/activation.html`](parcours/activation.html) | TV au clavier, téléphone à la souris |
| Ajout d'une source (téléphone) | [`parcours/source.html`](parcours/source.html) | à la souris |
| Application mobile | [`mobile/app.html`](mobile/app.html) | à la souris |
| Site et application web | [`web/site.html`](web/site.html) | à la souris, dans un navigateur simulé (adresse, Précédent, Suivant) |

## Fidèle, ou proposé

- **Fidèle** : les textes viennent de `apps/web/src/messages/fr.json` et des
  `strings.xml` français, les codes d'erreur et les états du contrat
  (`packages/contracts/openapi.yaml`), les parcours des écrans livrés. L'en-tête de chaque
  fichier cite les composants qu'il reproduit.
- **Proposé** : dans les annotations, `NEW(texte)` produit
  « **Proposition :** texte » en violet ; à l'écran, `NB` produit un badge
  « proposition ». Une proposition qui change l'écran par défaut est derrière un état à
  cocher, pour que l'écran livré reste visible.
- **TV et activation** : la case « Montrer ce qui n'est pas livré » (état `proposals`) ajoute
  toutes les propositions d'un coup, chacune avec son badge `tv-new`. Décochée, c'est
  l'application livrée.
- Une proposition retenue passe par un ticket (`docs/backlog/`, Plane). Une fois livrée,
  elle perd son marquage ici ; abandonnée, elle disparaît.

### Android TV : ce qui reste proposé après la 0.5.0 (S21-05)

Livré et sans marquage : menu, accueil avec aperçu et ses rangées (direct, films, séries), OK = fiche, clavier de recherche et
filtres, bibliothèque à onglets, taille des sous-titres, aperçu du Direct, « Nouveau code ».

| Proposition | Pourquoi elle n'est pas livrée | Où la voir |
|---|---|---|
| Ordre des grilles, « Films ajoutés récemment », « Les mieux notés » | [US-029](../../backlog/stories/US-029-vod-sorting.md) : pas de tri dans le contrat | case |
| Filtre « À l'antenne » | [US-030](../../backlog/stories/US-030-on-air-search.md) : le contrat ne cherche pas dans le guide | case |
| Accueil : rangées en attente pendant le premier téléchargement, cartes « Pour commencer » du compte neuf | l'application dit l'import dans le bandeau, et montre le catalogue ou trois boutons | case |
| « Effacer l'historique » | H1, [`api-gaps.md`](../api-gaps.md) | case |
| « Marquer comme non vu », langues audio et sous-titres sur la fiche, « Vu » sur les affiches | absents du contrat ou de la liste (S20-00) | case |
| Recherche par genre et par numéro ; « Tout voir » sur le premier titre pas affiché | pas de ticket | case |
| Lecteurs : « Épisodes », « Épisode suivant », « Voir le générique », format de l'image, favoris | pas de ticket | case |
| Options d'une carte : reprendre, lire, marquer comme vu | pas de ticket | case |
| Activation : « Bonjour », vérification toutes les 10 s, « source prête », reprise après une panne | S21-04 ne changeait pas le comportement | case, dans `parcours/activation.html` |
| Films et Séries masqués sans VOD | décision à prendre (S18-03) | annotation |
| Favoris en une seule liste, options d'une chaîne en un seul panneau, options d'une source dans les Réglages | l'application a une autre forme : groupes de favoris, Menu et OK maintenu, écran Mes sources | annotation : l'écran dessiné est la proposition |

## Aucun contenu réel

Noms de chaînes, titres, affiches et logos sont **générés** par `shared/data.js` et
`shared/art.js` ; les vidéos sont un canevas animé (`shared/media.js`) ; les adresses
utilisent `exemple.test` et `example.com`. Le job `no-content` de la CI ne regarde pas
`docs/` : relis toi-même, avant de commiter, toute adresse et tout nom que tu ajoutes.

## Architecture

HTML, CSS et JavaScript sans dépendance ni build. Chaque fichier est un module
auto-exécuté qui publie une variable globale.

```
shared/   base.css (tokens « Spectre »), proto.js (barre d'états et annotations),
          data.js (window.LUMO : catalogue, chaînes, guide, compte, sources),
          art.js (affiches, vignettes, logos), media.js (flux vidéo simulé),
          focus.js (moteur de focus D-pad), phone.js (pile de pages du téléphone), qr.js
tv/       app.js (coque, rail, accueil) + live, vod, lib (recherche, bibliothèque), settings
mobile/   app.js (coque, onglets, accueil) + live, vod, lib, set
parcours/ activation, source
web/      browser.js (navigateur simulé), site.js (site public, connexion),
          app.js (coque de l'application) + live, vod, lib, set
```

**`PROTO.init({ width, height, title, states, onState, … })`** dessine la scène à taille
fixe (1920 × 1080 pour la TV, 390 × 844 pour un téléphone, 1440 × 900 pour le web) mise
à l'échelle de la fenêtre. `PROTO.state` porte les états cochés ; `onState(state, changed)`
est appelé à chaque case, et sans `changed` à la réinitialisation, qui doit tout remettre
à l'état de départ. `PROTO.resize(w, h)` change la taille de la scène (affichage étroit du web).

**Focus TV** (`shared/focus.js`) : `data-f` rend un élément focusable, `data-zone` groupe,
`data-axis="x|y"` déplace dans l'ordre du DOM, `data-remember`, `data-entry`, `data-layer`
(modale), `data-left|right|up|down` (`none` ou un sélecteur). Les touches arrivent en
événements : `f:ok`, `f:long`, `f:back`, `f:menu`, `f:move` (annulable), `f:digit`.

**Mobile** : `window.M` expose `SCREENS` (une fonction de rendu par écran), `ACTS`
(les `data-tap`), `push`, `back`, `tab`, `sheet`, `toast`. Une étape ajoute ses écrans et
ses actions sans toucher aux autres.

**Web** : `web/browser.js` route des adresses (`/fr/app/sources/:id/channels`), tient
l'historique et l'URL affichée. Les liens sont de vrais `<a href="/fr/…">` ;
`data-act="verbe:arg"` appelle `WEB.ACTS.verbe(arg, el)`, et un
`<form data-form="verbe">` appelle `WEB.ACTS.verbe(arg, form)` à l'envoi. Chaque étape de
l'application déclare ses pages par `WEBAPP.page(motif, { title, render, after, notes })`,
qui remplace une page de même motif, ajoute ses états à `window.WEB_STATES` et chaîne
`window.WEB_ONSTATE`. L'état de l'écran vit dans l'adresse (`?q=`, `?confirm=`, `?play=`),
comme dans l'application réelle.

## Ajouter ou modifier une étape

1. Relire l'écran réel : composant, textes dans `fr.json` ou `strings.xml`, états du contrat.
2. Écrire un fichier par étape (`web/vod.js` + `web/vod.css`), chargé après ceux dont il
   dépend, et le déclarer dans la page HTML et dans la carte de l'[index](index.html).
3. Jouer l'étape dans un navigateur : chaque parcours, chaque état, l'affichage étroit, la
   réinitialisation. La console doit rester vide.
4. Montrer l'étape et attendre sa validation avant la suivante.

## Pièges déjà rencontrés

- **Noms de classes en collision.** Toutes les feuilles d'un prototype sont chargées
  ensemble : `.sr` (masquée pour les lecteurs d'écran) a vidé une liste de résultats,
  `.sec` (une section du site) a donné 98 px de haut à un bouton `.wb.sec`. Préfixe les
  classes d'une étape, et cherche le nom dans les autres feuilles avant de le prendre.
- **Le navigateur garde l'ancien script.** Après une modification, recharge sans cache
  (`fetch(url, { cache: 'reload' })` sur le fichier modifié, puis rechargement de la page).
- **Le contexte de la page.** `WEB.ctx` (adresse, paramètres) est posé avant `render` et
  `after` : une fonction appelée dans `after` qui lirait l'ancien contexte jouerait la page
  précédente.
- **Les minuteurs survivent à la page.** Un lecteur, un import ou un compte à rebours
  s'arrête en quittant la page (`WEB.beforeRender`) et à la réinitialisation.
- **Une lettre interdite dans un code d'exemple.** Les codes d'activation n'utilisent pas
  `I`, `L`, `O`, `0`, `1` : un code d'exemple qui en contient un est refusé par le
  prototype comme par le serveur.
