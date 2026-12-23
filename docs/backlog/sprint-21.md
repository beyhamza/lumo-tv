# Sprint 21 — TV : recherche, bibliothèque, réglages et finitions

Statut : **ouvert le 21/12/2026**, version **0.5.0**. Taille relative : M. Dépend de [S18](sprint-18.md) (échelle,
focus, menu, aide des touches).
Référence : [roadmap 0.5.0](../roadmap/0.5.0/README.md), story
[US-028](stories/US-028-tv-prototype-rendering.md), prototype
[`tv/app.html`](../design/prototypes/tv/app.html) (`tv/lib.js`, `tv/settings.js`).

## Avancement

- [ ] S21-00 — recherche insensible aux accents (contrat, API, cache hors ligne) — 90 %, livré sur `dev` (#114), en
  recette. Reste : la recherche hors ligne avec accents vue à l'écran
- [ ] S21-01 — recherche : clavier à l'écran et recherches récentes — 85 %, livré sur `dev` (#115), en
  recette : deux colonnes comme le
  prototype ; champ en affichage seul ; clavier alphabétique sur 7 colonnes (chiffres, `'`, `-`, Espace, ⌫), aussi au
  clavier physique ; « Dicter » par le reconnaisseur vocal de la box quand il y en a un ; « Tout effacer » ; ligne de
  portée ; pastilles de filtre avec leur compte (grisées à zéro, sans bouger) ; vue Tout en rangées de 12 avec
  « Tout voir », grille pour un seul type ; recherches récentes (retenues à l'ouverture d'un résultat, 6 au plus, sur
  l'appareil, par compte et par source) ; `BUG-S10-05-02` corrigé (hors ligne, les filtres viennent du cache).
  Vérifié : tests unitaires (recherches récentes, présence hors ligne, rangées de la TV), 5 tests de focus sur
  l'émulateur, parcours à l'écran (saisie, compteurs, ▶ vers les résultats, BACK vers la dernière touche, recherche
  récente gardée après redémarrage, retour sur la carte quittée, deux fois). Reste : les comptes des autres filtres
  quand on tape dans un filtre seul (ils ne sont connus que depuis Tout) ; la dictée sur une vraie box ; un catalogue
  réel ; aucun appareil réel
- [ ] S21-02 — Ma bibliothèque en trois onglets — 85 %, livré sur `dev` (#116), en recette : onglets Ma liste (compte), Chaînes
  favorites (compte), Historique ; OK sur un onglet y garde le focus, l'arrivée et le retour le donnent au contenu.
  Ma liste sur la grille d'affiches de Films (7 colonnes, ligne d'info, « Indisponible » en étiquette) ; Menu sur une
  affiche : ouvrir la fiche ou retirer. Chaînes favorites : colonne des groupes élargie, réorganisation inchangée,
  Menu en plus de l'appui long. Historique (nouveau module `feature:history`) : En cours, Chaînes regardées récemment,
  Films vus, pour la source active. Les « Voir tout » de l'accueil ouvrent leur onglet ; la route TV séparée de Ma
  liste disparaît. **Contrat vérifié** : `/me/progress` et `/me/recent-channels` suffisent, rien n'est ajouté ;
  « Effacer l'historique » n'est pas dessiné, aucune opération ne le permet (H1, `api-gaps.md`).
  Vérifié : tests unitaires, 10 tests de focus sur l'émulateur, parcours à l'écran en anglais et en français (onglets,
  filtres, retraits jusqu'à la liste vide, retour d'une fiche et d'un lecteur, « Voir tout »). Reste, pas vu à
  l'écran : la réorganisation des favoris dans le nouveau cadre, un titre indisponible, « Charger plus » et une longue
  liste, les états vides de Chaînes favorites et d'Historique, les affichages hors ligne et en erreur, un film en cours
  avec sa barre ; aucun appareil réel
- [ ] S21-03 — réglages restylés, taille des sous-titres, aperçu du Direct — 90 %, livré sur `dev` (#117), en recette
  - [x] deux colonnes : Compte et appareils, Mes sources, Lecture, Application, Aide et informations ; la section suit
    le focus, la valeur actuelle est écrite à droite de chaque ligne
  - [x] Taille des sous-titres : quatre tailles, aperçu dans le choix, par compte, visible seulement sous-titres activés
  - [x] Aperçu vidéo dans le Direct : activé par défaut, par installation ; coupé, le logo de la chaîne reste
  - [x] choix faits en route : un code QR (ou l'adresse) pour ce qui se fait ailleurs (appareils, ajout de source,
    aide) ; OK sur une source ouvre Mes sources ; la langue des sous-titres disparaît aussi quand ils sont coupés
  - [x] focus à l'arrivée corrigé dans la coque : en changeant de rubrique, il tombait parfois sur « Recherche »
    (4 fois sur 12 mesurées, 0 sur 12 ensuite) ; toutes les rubriques en profitent, Mes sources aussi
  - [x] vérifié : tests unitaires, 6 tests de focus sur l'émulateur, parcours à l'écran en français et en anglais, taille
    vue dans le lecteur film et le lecteur direct (Petite, Très grande), aperçu coupé puis remis, dialogues de
    déconnexion et de suppression du compte
  - [x] vus pendant S21-04 : la liste des appareils en erreur, le code QR de l'écran d'activation
  - [ ] pas vu à l'écran : la taille dans le lecteur d'épisode ; aucun appareil réel
  - [ ] défaut mineur : dans les panneaux de choix, l'horloge touche l'en-tête et l'aide dit « Ouvrir » au lieu de
    « Choisir » (panneau partagé)
- [ ] S21-04 — activation, états vides et erreurs — 85 %, livré sur `dev` (#118), en recette
  - [x] activation : trois étapes numérotées, code en huit grandes cases, code QR à droite, « Nouveau code » quand il
    s'est renouvelé ; refus et serveur injoignable centrés
  - [x] un seul écran « Il ne manque qu'une source » sur Accueil, Direct, Films, Séries et Mes sources, avec le code QR
    vers l'ajout de source et « Vérifier maintenant ». Direct, Films et Séries n'avaient aucun bouton (▶ sans effet)
  - [x] première importation (indicateur animé), importation échouée, Lumo injoignable, rubrique non chargée, grille
    vide : même composant `LumoTvStateMessage`, aligné à gauche
  - [x] bandeau de source au dessin du prototype ; à l'accueil il ne défile plus avec les rangées (il disparaissait
    dès l'arrivée du focus)
  - [x] texte corrigé : l'écran sans source promettait que la source « apparaîtra automatiquement », rien ne la relit
  - [x] focus : « Vérifier maintenant » le prend à l'arrivée sur Mes sources, comme la carte de focus le disait ; ▶
    depuis le menu ouvert arrive sur le bouton principal
  - [x] dialogue de confirmation élargi (430 dp) : en français, « Annuler » s'affichait une lettre par ligne
  - [x] vérifié : tests unitaires, 32 tests sur l'émulateur dont 2 nouveaux, parcours à l'écran avec un compte sans
    source, une source en échec, une importation simulée et l'API coupée
  - [ ] pas vu à l'écran : activation refusée, rubrique non chargée, grille vide ; l'anglais de l'écran sans source ;
    aucun appareil réel
  - [ ] pas fait, car le comportement changerait : l'activation ne réessaie pas seule après une panne (il faut relancer
    l'application) ; la recherche automatique de la source toutes les 10 s ; « Bonjour » et « source prête » du
    prototype ; BACK sur Mes sources, écran de départ d'un compte sans source, quitte sans demander
- [ ] S21-05 — documentation et prototype à jour — 95 %, livré sur `dev` (#119), en recette
  - [x] prototype TV et parcours d'activation : les propositions livrées ont perdu leur marquage (Rechercher en tête,
    OK = fiche, taille des sous-titres, aperçu du Direct, filtres et « Tout voir » de la recherche, « Nouveau code »)
  - [x] l'inverse aussi : une vingtaine d'éléments non livrés s'affichaient sans le dire (tris, « À l'antenne », rangées
    du catalogue, « Effacer l'historique »…). Ils sont derrière la case « Montrer ce qui n'est pas livré », avec un badge ;
    décochée, le prototype montre l'application livrée
  - [x] liste de ce qui reste proposé, avec la raison, dans le README des prototypes
  - [x] textes repris de l'application (recherche, catégories, accueil, activation)
  - [x] `design-system.md` déjà à jour ticket par ticket ; dans `tv-focus-map.md`, la règle du focus décrivait encore
    l'avant S18-02
  - [x] vérifié dans le navigateur : les deux états de la case sur chaque écran, la case décochée pendant qu'un élément
    proposé a le focus, la réinitialisation, l'activation jusqu'à la source ; console sans erreur
  - [ ] formes encore différentes, signalées en annotation seulement : favoris en groupes, options d'une chaîne, options
    d'une source dans les Réglages, accueil d'un compte neuf

**Avancement global ≈ 88 %**.

**Décisions de Hamza (21/12/2026).** Le clavier du prototype n'a pas d'accents. La recherche de l'API et du cache
était sensible aux accents : elle devient insensible dans S21, par une tâche ajoutée (S21-00). Le filtre
« À l'antenne » de S21-01 sort du sprint : le contrat ne sait pas chercher dans le guide (`/sources/{id}/epg` lit
100 chaînes au plus). Il devient la story [US-030](stories/US-030-on-air-search.md) (contrat, API), comme le tri (US-029).

## Objectif

Chercher, retrouver ce qu'on a gardé et régler l'application se fait comme le reste : à la croix,
sans clavier système, sur des écrans du même dessin.

## Tâches

| ID | Travail | Surfaces / dépendance |
|---|---|---|
| S21-00 | La recherche ignore les accents (le clavier de S21-01 n'en a pas) : `q` des trois listes du contrat insensible à la casse et aux accents ; API par `unaccent` et un index trigramme sur le nom replié ; cache hors ligne Android par une colonne repliée (migration Room 8 → 9). Changement de contrat, annoncé dans la PR (AGENTS.md §3) | Contrat, API, Android |
| S21-01 | Recherche : champ en tête, clavier à l'écran en ordre alphabétique sur 7 colonnes (chiffres, espace, effacer ; pas de touches accentuées, la recherche ignore les accents), Dicter, Tout effacer ; filtres Tout / Chaînes / Films / Séries (« À l'antenne » : story [US-030](stories/US-030-on-air-search.md), le contrat ne cherche pas dans le guide) ; résultats en rangées qui se remplissent pendant la saisie ; recherches récentes, enregistrées sur la TV quand on ouvre un résultat. La rangée « Les films les mieux notés » du prototype attend un tri du contrat (voir S20-00) : sans lui, elle n'est pas faite. Embarquer `BUG-S10-05-02` (onglet Séries affiché hors ligne pour une source sans séries, [`dette.md`](dette.md)) : un filtre sans objet pour la source n'apparaît pas | Android TV |
| S21-02 | Ma bibliothèque : trois onglets, Ma liste (filtres Tout / Films / Séries, grille d'affiches), Chaînes favorites (avec leur réorganisation actuelle), Historique. « Ma liste » n'a plus d'entrée de menu (S18-03). Vérifier avant de commencer que `/me/progress` fournit l'historique ; sinon l'onglet attend une tâche de contrat. États vides du prototype | Android TV ; contrat à vérifier |
| S21-03 | Réglages en deux colonnes restylés : sections à gauche (la section suit le focus), contenu à droite, valeur actuelle toujours écrite à droite. Deux réglages ajoutés dans Lecture (décision S18-00, d'après le prototype) : **Taille des sous-titres** — Petite, Moyenne, Grande, Très grande, Moyenne par défaut, visible seulement quand les sous-titres sont activés, avec un aperçu dans le choix, appliquée par les trois lecteurs ; **Aperçu vidéo dans le Direct** — « La chaîne sous le focus se lance, son coupé, après un court instant. », activé par défaut, lu par S19-02. Les deux restent sur l'appareil, comme les réglages de lecture actuels (`PlaybackPreferencesRepository`, jamais synchronisés : aucun changement de contrat) ; la taille des sous-titres est propre au compte, l'aperçu à l'installation, parce qu'il dépend de ce que la box sait décoder. Les autres réglages qui n'existent pas sur la TV ne sont pas ajoutés | Android TV ; après S19-02 pour l'aperçu |
| S21-04 | Activation (code, QR, adresse), écrans « aucune source », première importation, source injoignable, hors ligne, sur le dessin du prototype et du [parcours d'activation](../design/prototypes/parcours/activation.html). Aucun comportement ne change | Android TV |
| S21-05 | `docs/design/design-system.md` (échelle, focus, menu), `docs/design/tv-focus-map.md` ; dans le prototype, chaque proposition livrée perd son marquage. Captures : flux du banc seulement | Docs ; prototype (AGENTS.md §11) |

## Démo et sortie

Chercher un film au clavier à l'écran et l'ouvrir ; le retrouver dans les recherches récentes ;
passer d'un onglet de Ma bibliothèque à l'autre ; changer la taille des sous-titres et la voir dans
un lecteur. Toute l'application TV est alors au dessin du prototype : la candidate 0.5.0 peut être
préparée.
