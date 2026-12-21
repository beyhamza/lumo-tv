# Sprint 20 — TV : films, séries et lecteur film

Statut : **ouvert le 20/12/2026**, version **0.5.0**, en mode rapide. Taille relative : L. Dépend de [S18](sprint-18.md) (échelle,
focus, menu, aide des touches).
Référence : [roadmap 0.5.0](../roadmap/0.5.0/README.md), story
[US-028](stories/US-028-tv-prototype-rendering.md), prototype
[`tv/app.html`](../design/prototypes/tv/app.html) (`tv/vod.js`, `tv/vod.css`).

## Avancement

- [ ] S20-00 — contrat vérifié : tri, « Marquer comme vu » — 100 %, livré sur `dev` (#109), en recette : constat et décisions ci-dessous
  (*Ce que dit le contrat*). Le tri sort du sprint (story [US-029](stories/US-029-vod-sorting.md)) ;
  « Marquer comme vu » passe par `PUT /me/progress`, sans « non vu ». S20-01 à S20-03 sont ajustés en conséquence
- [ ] S20-01 — grilles Films et Séries avec filtres — 85 %, livré sur `dev` (#110), en recette : grille de 7 affiches, en-tête « Films » +
  pastille de catégorie + nombre de titres, titre et méta de l'affiche sous le focus, ✓ Ma liste, barre de progression,
  Menu = panneau Options (ouvrir la fiche, ajouter ou retirer de Ma liste), filtre gardé quand on quitte et revient,
  retour de la fiche sur l'affiche quittée. Vu sur l'émulateur (source de banc Xtream), en anglais et en français.
  Reste : la marque « Vu » sur les affiches (S20-02 marque un film vu, mais la grille n'a pas la liste des films vus) ; défilement au-delà de deux rangées et vraies affiches non vus (le banc a
  deux titres sans image) ; aucun appareil réel
- [ ] S20-02 — fiche film plein écran — 85 %, livré sur `dev` (#111), en recette : fond tiré de l'affiche, « Film », titre, méta de la grille
  (année · durée · catégorie · ★ note), synopsis sur trois lignes, progression (« Reste 52 min » ou « Vu »), boutons en
  pastilles (principal qui dit ce qu'il fera et a le focus d'arrivée, Recommencer, + Ma liste, Marquer comme vu), rangée
  « Dans le même genre » qui remonte le haut de la fiche au focus. La fiche couvre le rail, l'aide des touches reste.
  Vu sur l'émulateur (banc Xtream) en anglais et en français : les trois états (Regarder, Reprendre à 52:00, Revoir),
  « Marquer comme vu », un film voisin ouvert puis Retour. Reste : le fond n'est pas vu (le banc n'a pas d'affiche) ;
  la marque « Vu » sur les affiches de la grille (aucune liste des films vus côté client) ; aucun appareil réel
- [ ] S20-03 — fiche série : saisons et épisodes — 85 %, livré sur `dev` (#112), en recette : même en-tête que la fiche film (« Série »,
  titre, année · saisons · catégorie · ★ note, synopsis), bouton principal sur le bon épisode (« Reprendre S1 · É2 »,
  « Lire S2 · É1 », « Commencer S1 · É1 », « Revoir depuis S1 · É1 ») et sa ligne de progression (« reste 20 min » ou
  « Prochain épisode : … »), + Ma liste. Saisons en onglets (cachés sous deux saisons) que la rangée suit 200 ms après le
  focus ; la fiche s'ouvre sur la saison de l'épisode à regarder. Épisodes en cartes avec l'affiche de la série, numéro,
  durée, « Vu » ou barre, résumé de l'épisode focalisé sous la rangée ; ▼ arrive sur l'épisode à regarder. Menu sur un
  épisode : lecture ou reprise, lire depuis le début, marquer comme vu, marquer la saison comme vue (durée connue
  seulement). Vu sur l'émulateur (banc Xtream) en anglais et en français : saison marquée vue puis bouton passé à
  « Lire S2 · É1 », changement de saison, Retour sur la grille. Reste : le fond et les cartes avec une vraie affiche (le
  banc n'en a pas) ; une saison longue qui défile ; le retour du lecteur sur la fiche (la vidéo du banc se fige) ;
  aucun appareil réel
- [ ] S20-04 — lecteur film et épisode : contrôles complets — 85 %, livré sur `dev` (#113), en recette : une barre commune aux deux
  lecteurs (`TvVodControls`, `core:player`), comme le prototype. En haut, « Film » ou « série · S1 · É2 » et le titre ;
  en bas, une barre de progression focalisable (◀ ▶ avancent ou reculent, le pas passe de 10 s à 5 min si les appuis
  s'enchaînent, bulle « +30 s »), la position, « Fin à 20:00 » et le temps restant, puis *Lecture/Pause*, *Audio et
  sous-titres*, *Depuis le début*. OK et les touches média mettent en lecture ou en pause, avec ▶ / ❚❚ au centre ; Menu
  ouvre les pistes ; Retour cache d'abord la barre, qui part seule après 5 s de lecture et jamais en pause. Pas de
  « Reprendre ? » dans le lecteur. Épisode : carte « Épisode suivant · dans N s » en bas à droite (affiche de la série,
  « ▶ Lire maintenant »), démarrage automatique selon le réglage, barre rouverte sur l'épisode suivant. **Corrigé en
  passant** : la fin d'un fichier était aussitôt écrasée en « pause » (`afterIsPlaying`, testé), si bien que le lecteur
  d'épisode ne voyait jamais la fin. Plus de carte « suivant » ni de retour à la fiche après le dernier épisode : c'était
  le « la vidéo du banc se fige ». Vu sur l'émulateur en anglais et en français, film et épisodes. Reste : la phrase
  « déplacement refusé » sur un serveur sans `Range` ; une vraie durée (la vidéo du banc fait 6 s, le masquage après
  5 s est vu juste) ; aucun appareil réel. Constaté sur la fiche film (S20-02) : sous une minute restante, la ligne
  de progression affiche « left » sans durée

**Avancement global ≈ 88 %** : contrat vérifié (S20-00), grilles Films et Séries (S20-01, 85 %), fiche film (S20-02, 85 %), fiche série (S20-03, 85 %), lecteurs film et épisode (S20-04, 85 %, en recette).

## Ce que dit le contrat (S20-00, 20/12/2026)

Vérifié dans `packages/contracts/openapi.yaml` et dans l'API (`CatalogReadRepository`,
`ProgressRepository`, ingestion Xtream).

1. **Tri : absent.** `GET /sources/{id}/vod` et `/series` filtrent par `categoryId` et par `q`,
   sans paramètre de tri ; l'ordre est fixe (catégorie, `position`, nom). Aucune date d'ajout n'est
   stockée (l'ingestion Xtream ne lit pas le champ d'ajout), et `rating` est une chaîne recopiée
   telle quelle. **Décision de Hamza : hors S20**, story [US-029](stories/US-029-vod-sorting.md)
   (contrat, API, ingestion) pour plus tard. Les grilles gardent l'ordre de la source.
2. **« Marquer comme vu » : possible.** `PUT /me/progress` avec `position_ms` égal à `duration_ms`
   : le seuil « strictement au-delà de 95 % » (`in_continue`, CW-06) sort le titre de Continuer
   sur tous les appareils, et la fiche propose « Revoir » (`watched`, `PrimaryPlay.WatchAgain`).
   Le serveur accepte une position égale à la durée. **Il faut une durée connue** (`VodItem.duration_seconds`,
   `Episode.duration_seconds`) : sans elle rien ne peut être « fini », et l'option n'est pas
   proposée. « Marquer la saison comme vue » : un enregistrement par épisode qui a une durée.
3. **« Marquer comme non vu » : pas d'opération.** Il n'existe pas de suppression de progression ;
   remettre la position à 0 ferait revenir le titre dans Continuer dès 30 s déjà regardées.
   **Décision de Hamza : pas de « non vu »** dans la 0.5.0.
4. **Écarts trouvés en passant**, sans tâche de contrat :
   - **pas de genres** : le filtre « genre » est la **catégorie** de la source (`categoryId`), une
     par titre ;
   - **pas d'image d'épisode** : `Episode` n'a pas de `poster_url` ; S20-03 prend l'affiche de la série ;
   - **pas de langues audio ni de sous-titres avant la lecture** (seulement `Episode.audio_codec`
     et `audio_channels`) : la fiche film de S20-02 ne les annonce pas, le lecteur les propose ;
   - pas d'image de fond (déjà su) : le fond vient de l'affiche.

## Objectif

On choisit un film ou un épisode dans une grille et une fiche qui disent tout avant de lancer, et
on le regarde avec une télécommande qui fait ce qu'on attend : pause, avance, pistes, recommencer.

## Tâches

| ID | Travail | Surfaces / dépendance |
|---|---|---|
| S20-00 | Vérifier dans `openapi.yaml` : (1) un tri des listes de films et de séries (« Ajoutés récemment » ; aucun paramètre aujourd'hui) ; (2) « Marquer comme vu » par `/me/progress` (seuil de 95 %). Ce qui manque devient une tâche de contrat ou sort du sprint ; on n'invente rien côté client (AGENTS.md §3) | Contrat ; escalade si besoin |
| S20-01 | Films et Séries : grille de 7 colonnes d'affiches, un filtre déroulant en tête (genre = catégorie de la source ; pas de tri, S20-00), nombre de titres, titre et méta de l'affiche sous le focus dans l'en-tête ; ✓ en coin pour un titre de Ma liste ; barre de progression pour un titre commencé. Le filtre choisi reste quand on quitte et revient. OK = fiche, Menu = options (+ Ma liste…). Remplace la rangée unique d'affiches | Android TV |
| S20-02 | Fiche film plein écran : fond tiré de l'affiche (le contrat n'a pas d'image de fond), type, titre, année, durée, catégorie, note, synopsis (pas d'audio ni de sous-titres avant la lecture : S20-00). Boutons : principal qui dit ce qu'il fera (Lecture, Reprendre à 52:00, Revoir) et a le focus d'arrivée, Recommencer à côté quand il y a une position, + Ma liste, Marquer comme vu (durée connue seulement, pas de « non vu » : S20-00). Rangée « Dans le même genre » par `categoryId` | Android TV ; après S20-00 |
| S20-03 | Fiche série : même en-tête ; bouton principal sur le bon épisode (celui en cours, sinon le suivant du dernier vu) ; saisons en onglets, la liste suit dès qu'une saison a le focus ; épisodes en cartes avec l'affiche de la série (`Episode` n'a pas d'image : S20-00), numéro, durée, progression ou « Vu », résumé sous la rangée ; en descendant, le focus arrive sur l'épisode à regarder. Menu sur un épisode : lire depuis le début, marquer comme vu, marquer la saison comme vue (durée connue seulement, pas de « non vu » : S20-00) | Android TV ; après S20-00 |
| S20-04 | Lecteurs film et épisode : OK et touches média = lecture/pause ; barre de contrôle (type, titre, barre de progression navigable avec ◀ ▶, position, « Fin à 19:40 », temps restant ; Lecture/Pause, Audio et sous-titres, Depuis le début). Pas de question « Reprendre ? » dans le lecteur : la décision est prise sur la fiche. Épisode : carte de l'épisode suivant avec décompte, qui démarre sans action selon le réglage existant | Android TV |

## Démo et sortie

Avec les médias du banc : filtrer les films, ouvrir une fiche, lancer, mettre en pause, avancer,
changer de piste, recommencer ; ouvrir une série, changer de saison, lancer l'épisode à regarder,
laisser l'épisode suivant démarrer. Une fiche sans affiche ni image d'épisode reste soignée.
