# Sprint 18 — TV : fondations et coque

Statut : **ouvert le 17/12/2026**, version **0.5.0**, en mode rapide. Taille relative : L.
À l'ouverture, la dette relue n'apporte aucun ticket à ce sprint (`BUG-S10-05-02` est rattaché à S21-01).
Référence : [roadmap 0.5.0](../roadmap/0.5.0/README.md), story
[US-028](stories/US-028-tv-prototype-rendering.md), prototype
[`tv/app.html`](../design/prototypes/tv/app.html) (`tv/app.js`, `tv/tv.css`, `shared/base.css`).

## Avancement

- [x] S18-00 — décisions de cadrage prises (17/12/2026)
- [ ] S18-01 — échelle et typographie TV — 95 %, **en recette** (livré sur `dev` le 17/12/2026, PR #97) : densité vérifiée (émulateur 1080p à 320 dpi = 960 × 540 dp) ;
  typographie TV divisée par deux et tous ses rôles définis (`LumoTvTypography`), pas d'espacement TV
  (`LumoTvSpacing`, téléphone × 0,75), rayons et contour de focus divisés par deux, dimensions en dur des
  écrans TV divisées par deux, colonne des catégories du Direct à la largeur du prototype, dégradé de marque
  (`LumoBrush.Brand`) ; mobile inchangé ; tests, lint et build verts. Vu sur émulateur hors ligne : accueil,
  Direct, Réglages, panneau d'erreur du lecteur. Reste (recette groupée 0.5.0) : grilles, fiches et guide non
  vus (API locale éteinte) ; non vérifié sur appareil.
- [ ] S18-02 — un seul style de focus — 90 %, **en recette** (livré sur `dev` le 17/12/2026, PR #98) : deux formes partagées, celles du prototype — contrôle (fond clair,
  encre sombre, agrandissement 1,06 / 1,03 / 1,015, `lumoTvControlFocus`) et carte (1,08 et contour cyan,
  `lumoTvFocus`) ; 25 contrôles convertis (menu, puces Films et Séries, onglets et catégories du Direct, filtres de
  Ma liste, boutons de fiche et de lecteur, lignes de réglages, de sources, de pistes et de groupes) ; plus aucun
  fond cyan au focus hors bouton principal ; sélection en encre cyan ou fond surélevé ; jetons `LumoMotion`
  (120 / 260 ms, courbe du prototype). Vu sur émulateur hors ligne : menu, boutons, catégories du Direct, réglages.
  Reste (recette groupée 0.5.0) : grilles Films et Séries, fiches et guide non vus (API locale éteinte) ; non
  vérifié sur appareil
- [ ] S18-03 — menu latéral repliable à icônes — 85 %, **en recette** (livré sur `dev` le 18/12/2026, PR #100) : rail posé sur le bord gauche du contenu, 100 dp au repos
  (logo et icônes au trait `LumoTvIcons`), ouvert à 260 dp au focus par-dessus le contenu (libellés, contenu
  assombri à 45 %, durée `base`) ; destination active en encre cyan avec la barre dégradée ; ordre Rechercher,
  Accueil, Direct, Films, Séries, Ma bibliothèque, Ma liste, puis Réglages au pied et la source (anneau au repos,
  nom et « Changer de source » une fois ouvert) ; ▲ ▼ ne changent pas l'écran, OK ouvre, ▶ revient sur le dernier
  élément quitté (`focusRestorer`). Tests, lint et build verts. Vu sur émulateur hors ligne : rail fermé et ouvert,
  ▲ ▼ sans changement d'écran, ▶ de retour sur la carte quittée, OK sur Direct. « Ma liste » a quitté le rail avec
  S18-05 (fait, voir S18-05). Reste : Films et Séries masqués sans VOD,
  contraire à la règle US-13 en vigueur (**décision de Hamza à prendre**) ; pied du rail (source) non vu, l'API
  locale est éteinte ; non vérifié sur appareil
- [ ] S18-04 — aide des touches et horloge — 85 %, en recette (livré sur `dev`, #101) : bande d'aide en bas à droite (`LumoTvKeyHints`) qui suit
  l'élément sous le focus (`Modifier.tvKeyHints`), défaut « OK Ouvrir · Retour Revenir » ; horloge en haut à droite
  au format de l'appareil, redessinée à la minute (`LumoTvClock`) ; toutes deux sur les écrans de navigation, aucune
  sur les lecteurs. Aides posées sur le rail, la source, les cartes Continuer et chaînes de l'accueil, les cartes du
  Direct, les groupes et chaînes de Ma bibliothèque ; les trois lignes d'aide en texte (Accueil, Direct, Ma
  bibliothèque) supprimées. Les aides décrivent les touches d'aujourd'hui (« Maintenir OK »), la touche Menu arrive avec
  S18-05 sur les cartes Continuer (« Menu Options »). Tests, lint et build verts. Vu sur émulateur hors ligne : accueil, rail, Direct, lecteur sans aide
  ni horloge. Reste : Films, Séries, fiches et Réglages non vus (API locale éteinte) ; non vérifié sur appareil
- [ ] S18-05 — accueil avec zone d'aperçu — 90 %, écrit, à relire (première partie livrée par #102) : zone d'aperçu fixe en haut (`HomePreviewZone`) qui décrit
  la dernière carte focalisée — type et année, titre, épisode ou créneau, barre de progression et minutes restantes
  quand la durée est connue, synopsis quand la donnée l'a, badge « En direct » et programme en cours pour une
  chaîne — en fondu `base`, fond tiré de l'affiche à droite (70 %) avec dégradé ; cartes Continuer en paysage
  (210 × 118 dp, titre, épisode et progression au pied) ; **OK = fiche** sur Continuer (OK OK reprend), **Menu =
  options** (appui long conservé), aide « OK Fiche · Menu Options » ; rangée **Ma liste** en deuxième position
  (12 titres de la source, « Voir tout » vers l'écran Ma liste ; un titre retiré du catalogue ouvre Ma liste) ;
  « Ma liste » retirée du rail (reprise de S18-03). Le téléphone garde Ma liste dans sa bibliothèque et ne dessine
  pas la rangée. Tests (ordre des rangées, filtre par source, échec conservé, attente avant l'invitation, changement
  de source), lint et build verts. Vu sur émulateur hors ligne : zone d'aperçu sur les chaînes, qui suit le focus et
  tient sur les boutons ; rail sans Ma liste.
  **Suite (23/12/2026)** :
  - [x] « En direct maintenant » : les chaînes regardées, puis celles de la source qui ont un programme en cours, sans
    les favoris (16 en tout, cherchées dans les 100 premières chaînes) ; sans guide, la rangée reste « Direct »
  - [x] « Films » et « Séries » : 16 affiches dans l'ordre de la source, puis « Tous les films » / « Toutes les
    séries » ; pas de rangée sans contenu ; les titres signalés adultes par la source n'y figurent pas ; hors ligne,
    le catalogue déjà synchronisé. Une lecture par source et par import ; le téléphone ne demande rien
  - [x] carte de chaîne au format du prototype (168 × 94 dp, programme et progression au pied : le programme était
    coupé) ; l'aperçu se remplit quand le guide arrive après le focus
  - [x] ▶ depuis le menu ouvert revient sur la carte ou la tuile quittée, sinon sur la première carte ; sans aucune
    carte, *Toutes les chaînes* prend le focus
  - [x] tests, lint, builds verts ; vu sur émulateur en français et en anglais (banc) : toutes les rangées, Continuer
    et ses options par Menu, Ma liste, fiche et lecteur puis retour, hors ligne
  - [ ] ce que les données ne donnent pas : synopsis (nul tant que la fiche n'est pas ouverte), genre, image paysage,
    tri (US-029)
  - [ ] non vérifié sur appareil réel ; gros catalogue avec affiches non vu (le banc a deux films sans affiche)
- [ ] S18-06 — Retour et dialogue « Quitter » — 85 %, livré sur `dev` (#103), en recette : à la racine d'une destination du rail, `BACK` depuis
  le contenu ouvre le rail sur la destination active ; depuis le rail hors Accueil, ouvre l'Accueil (focus sur
  Accueil dans le rail) ; depuis le rail sur l'Accueil, dialogue « Quitter Lumo ? », focus sur « Rester », Retour
  = Rester. Les retours propres aux écrans passent avant (fiche, lecteur, feuille de programme, panneau des
  Réglages) : chaque destination appelle `TvTopLevelBackHandler` en tête. Règle en fonction pure (`tvBack`,
  testée), `tv-focus-map.md` à jour. Tests, lint et build verts. Vu sur émulateur hors ligne : Accueil (rail,
  dialogue, Rester, Quitter ferme l'application), Direct (rail sur Direct, puis Accueil), Réglages (panneau → menu
  → rail). Reste : Rechercher, Films, Séries, Ma bibliothèque vus seulement par la règle commune ; boutons dans
  l'ordre du dialogue de confirmation existant (Quitter puis Rester) et non du prototype (Rester d'abord), le focus
  reste sur Rester ; non vérifié sur appareil

**Avancement global ≈ 81 %** : cadrage fait ; échelle TV (S18-01), focus (S18-02), menu repliable (S18-03) et aide des touches et horloge (S18-04) livrés sur `dev`, en recette ; accueil avec zone d'aperçu (S18-05) à 90 %, la suite (rangées du direct et du catalogue) écrite, à relire ; Retour et « Quitter » (S18-06) livré sur `dev`, en recette.

## Objectif

Chaque écran de la TV se lit du canapé, le menu s'efface quand on ne s'en sert pas, et l'accueil
montre ce qu'on va regarder avant de le lancer.

## Tâches

| ID | Travail | Surfaces / dépendance |
|---|---|---|
| S18-00 | **Fait le 17/12/2026** (Hamza). Police : système, Sora reste au web. Cartes de l'accueil : OK = fiche, Menu = options. Version : une 0.5.0 dédiée, après la 0.4.0. Réglages : taille des sous-titres et aperçu vidéo du Direct, tels que le prototype les montre (détail en S21-03). Roadmap validée, une ligne dans `DECISIONS-PRODUIT.md` | Décision Hamza |
| S18-01 | Vérifier sur l'émulateur 1080p que l'écran fait 960 × 540 dp, puis appliquer la règle « taille du prototype ÷ 2 = dp/sp » à la typographie TV (`LumoTypography`) et aux espacements des écrans TV. Définir **tous** les styles utilisés par les écrans TV (environ 18 appels tombent aujourd'hui sur les valeurs par défaut de TV Material : `displaySmall`, `titleMedium`, `bodyMedium`…). Ajouter le pinceau du dégradé de marque (marque, focus actif, progression). Mettre `design-system.md` à jour, qui dit aujourd'hui « body 26 sp » | Android TV ; `core/designsystem` partagé : le mobile ne doit pas bouger |
| S18-02 | Un seul langage de focus, celui du prototype : fond clair plein, texte sombre et agrandissement léger pour boutons, puces, entrées de liste ; carte agrandie à 1,08. Supprimer les fonds cyan au focus (puces Films et Séries, boutons de fiche, filtres de Ma liste). Durées et courbes des tokens (`fast` 120 ms, `base` 260 ms) | Android TV ; après S18-01 |
| S18-03 | Menu latéral : logo, icônes seules au repos ; libellés et assombrissement du contenu au focus ; indicateur dégradé sur la destination active ; ordre Rechercher, Accueil, Direct, Films, Séries, Ma bibliothèque, puis Réglages et la source en bas. Films et Séries masqués sans VOD. « Ma liste » quitte le menu (elle devient un onglet de Ma bibliothèque en S21-02 ; d'ici là, elle reste joignable par la rangée Ma liste de l'accueil, S18-05 : les deux tickets se livrent ensemble). ▲ ▼ ne changent pas l'écran, OK l'ouvre, ▶ revient sur la dernière carte quittée | Android TV ; icônes dessinées pour Lumo, aucune icône de marque tierce |
| S18-04 | Composant partagé d'aide des touches, en bas à droite (OK, Menu, Retour, selon l'élément sous le focus) et horloge en haut à droite, sur tous les écrans de navigation. Remplace les lignes d'aide en texte des écrans actuels | Android TV |
| S18-05 | Accueil : zone d'aperçu en haut qui décrit la carte sous le focus (type, année, genre, titre, position et temps restant, synopsis), fond tiré de l'affiche ; rangées Continuer (cartes paysage avec progression), Ma liste, Chaînes favorites, En direct maintenant, puis le catalogue ; une rangée vide n'existe pas ; compte neuf ; bandeau de synchronisation ou d'erreur, focalisable seulement s'il propose une action. OK = fiche sur toutes les cartes, Continuer compris (le bouton principal de la fiche reprend à la bonne position : OK OK suffit pour reprendre) ; Menu = options (Retirer de Continuer, Ma liste…), décision S18-00 | Android TV ; après S18-01 à S18-04 |
| S18-06 | Retour : depuis le contenu, ouvre le menu sur la destination active ; depuis le menu hors Accueil, ouvre l'Accueil ; depuis le menu sur l'Accueil, dialogue « Quitter Lumo ? », focus sur « Rester ». Mettre `tv-focus-map.md` à jour | Android TV |

## Démo et sortie

L'émulateur TV et le prototype côte à côte : accueil, menu ouvert et fermé, focus sur une carte et
sur un bouton, Retour jusqu'au dialogue « Quitter ». Les écrans des sprints 19 à 21 ont déjà la
nouvelle échelle et le nouveau focus, même avant leur refonte. Captures avec les flux du banc
seulement.
