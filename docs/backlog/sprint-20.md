# Sprint 20 — TV : films, séries et lecteur film

Statut : **prévu**, version **0.5.0**. Taille relative : L. Dépend de [S18](sprint-18.md) (échelle,
focus, menu, aide des touches).
Référence : [roadmap 0.5.0](../roadmap/0.5.0/README.md), story
[US-028](stories/US-028-tv-prototype-rendering.md), prototype
[`tv/app.html`](../design/prototypes/tv/app.html) (`tv/vod.js`, `tv/vod.css`).

## Avancement

- [ ] S20-00 — contrat vérifié : tri, « Marquer comme vu » — 0 %
- [ ] S20-01 — grilles Films et Séries avec filtres — 0 %
- [ ] S20-02 — fiche film plein écran — 0 %
- [ ] S20-03 — fiche série : saisons et épisodes — 0 %
- [ ] S20-04 — lecteur film et épisode : contrôles complets — 0 %

**Avancement global ≈ 0 %**.

## Objectif

On choisit un film ou un épisode dans une grille et une fiche qui disent tout avant de lancer, et
on le regarde avec une télécommande qui fait ce qu'on attend : pause, avance, pistes, recommencer.

## Tâches

| ID | Travail | Surfaces / dépendance |
|---|---|---|
| S20-00 | Vérifier dans `openapi.yaml` : (1) un tri des listes de films et de séries (« Ajoutés récemment » ; aucun paramètre aujourd'hui) ; (2) « Marquer comme vu » par `/me/progress` (seuil de 95 %). Ce qui manque devient une tâche de contrat ou sort du sprint ; on n'invente rien côté client (AGENTS.md §3) | Contrat ; escalade si besoin |
| S20-01 | Films et Séries : grille de 7 colonnes d'affiches, filtres déroulants en tête (genre ; tri selon S20-00), nombre de titres, titre et méta de l'affiche sous le focus dans l'en-tête ; ✓ en coin pour un titre de Ma liste ; barre de progression pour un titre commencé. Le filtre choisi reste quand on quitte et revient. OK = fiche, Menu = options (+ Ma liste…). Remplace la rangée unique d'affiches | Android TV |
| S20-02 | Fiche film plein écran : fond tiré de l'affiche (le contrat n'a pas d'image de fond), type, titre, année, durée, genres, note, synopsis, audio et sous-titres disponibles. Boutons : principal qui dit ce qu'il fera (Lecture, Reprendre à 52:00, Revoir) et a le focus d'arrivée, Recommencer à côté quand il y a une position, + Ma liste, Marquer comme vu (selon S20-00). Rangée « Dans le même genre » par `categoryId` | Android TV ; après S20-00 |
| S20-03 | Fiche série : même en-tête ; bouton principal sur le bon épisode (celui en cours, sinon le suivant du dernier vu) ; saisons en onglets, la liste suit dès qu'une saison a le focus ; épisodes en cartes avec image (`Episode.poster_url`, repli sur l'affiche de la série), numéro, durée, progression ou « Vu », résumé sous la rangée ; en descendant, le focus arrive sur l'épisode à regarder. Menu sur un épisode : lire depuis le début, marquer comme vu (selon S20-00) | Android TV ; après S20-00 |
| S20-04 | Lecteurs film et épisode : OK et touches média = lecture/pause ; barre de contrôle (type, titre, barre de progression navigable avec ◀ ▶, position, « Fin à 19:40 », temps restant ; Lecture/Pause, Audio et sous-titres, Depuis le début). Pas de question « Reprendre ? » dans le lecteur : la décision est prise sur la fiche. Épisode : carte de l'épisode suivant avec décompte, qui démarre sans action selon le réglage existant | Android TV |

## Démo et sortie

Avec les médias du banc : filtrer les films, ouvrir une fiche, lancer, mettre en pause, avancer,
changer de piste, recommencer ; ouvrir une série, changer de saison, lancer l'épisode à regarder,
laisser l'épisode suivant démarrer. Une fiche sans affiche ni image d'épisode reste soignée.
