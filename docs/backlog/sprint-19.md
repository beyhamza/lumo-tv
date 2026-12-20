# Sprint 19 — TV : Direct et lecteur direct

Statut : **ouvert le 19/12/2026**, version **0.5.0**, en mode rapide. Taille relative : L. Dépend de [S18](sprint-18.md) (échelle,
focus, menu, aide des touches).
Référence : [roadmap 0.5.0](../roadmap/0.5.0/README.md), story
[US-028](stories/US-028-tv-prototype-rendering.md), prototype
[`tv/app.html`](../design/prototypes/tv/app.html) (`tv/live.js`, `tv/live.css`).

## Avancement

- [ ] S19-01 — Direct en trois colonnes — 80 %, livré sur `dev` (#104), en recette : vue Chaînes en catégories (groupes de favoris, Récentes, Toutes
  les chaînes, catégories de la source, avec leur nombre), liste et aperçu (`LiveChannelsTv.kt`). Une catégorie
  filtre après 220 ms de focus ; `RIGHT` entre dans la liste sur sa 1re chaîne (pas dans le champ de recherche),
  `LEFT` revient sur la catégorie ouverte ; la chaîne sous le focus reste en 4e position ; pastille d'initiales sans
  logo, « Pas de programme annoncé » sans guide ; hors ligne, lignes grisées et `OK` explique. Fonctions pures
  testées (ordre et nombres des catégories, position, programmes suivants, initiales), `tv-focus-map.md` et
  `design-system.md` à jour, lint et build verts. Vu sur émulateur hors ligne : trois colonnes, filtre au focus,
  `RIGHT` / `LEFT` entre colonnes, explication hors ligne. Reste : catégories de la source, programmes en cours,
  pastilles et 4e position avec beaucoup de chaînes non vus (API locale éteinte) ; retour du lecteur après un
  zapping à revoir avec S19-04 ; grand titre « Direct » gardé alors que le prototype n'en a pas ; non vérifié sur
  appareil
- [ ] S19-02 — aperçu vidéo de la chaîne sous le focus — 80 %, livré sur `dev` (#105), en recette : l'aperçu démarre quand le focus reste 0,9 s sur
  une chaîne de la liste et s'arrête dès qu'il la quitte, quand l'écran passe en arrière-plan, hors ligne, dans le
  Guide ou sous la feuille des groupes (`LivePreview.kt`). Il passe par **le lecteur unique de l'application** :
  pas de second décodeur ni de seconde connexion au fournisseur. En mode aperçu (`PlaybackRequest.preview`), le son
  est coupé, le focus audio n'est pas pris, l'image est plafonnée à 480p et rien n'est envoyé à un Chromecast ;
  `stopPreview` n'arrête qu'un aperçu, jamais la chaîne qu'on vient d'ouvrir. Étiquette « Aperçu » sur l'image,
  « Aperçu indisponible » si le flux ne démarre pas. Tests (attente, arrêt, échec, jamais envoyé au Chromecast),
  lint et build verts.
  **Essai de performance sur émulateur (19/12/2026)**, build debug, banc `playlist-100.m3u` (API relancée avec
  `LUMO_INGEST_ALLOW_PRIVATE_HOSTS`, accord de Hamza), dix chaînes parcourues :
  - sans aperçu (une touche toutes les 0,4 s) : médiane 85-105 ms par image, 90e centile 150 ms ;
  - avec aperçu à chaque chaîne (toutes les 1,4 s), **première version** : 90e centile **950 ms** — une surface
    vidéo créée et détruite par chaîne, et Media3 tient le fil principal jusqu'à ce que le décodeur la rende ;
  - **corrigé** en gardant une seule surface tout le temps du Direct, le logo la couvrant : 90e centile 150 ms,
    99e 200 ms, comme sans aperçu. Une seule demande de flux par chaîne où le focus s'arrête, aucune en passant.
  - OK pendant l'aperçu : le lecteur prend le relais, avec le son, sans coupure.
  Le fond lent (≈ 90 ms par image avec ou sans aperçu) est celui de la liste en debug sur l'émulateur, pas de
  l'aperçu. Corrigé au passage : la ligne de l'horaire passait sur trois lignes en format 12 h.
  Reste : essai sur **une box d'entrée de gamme**, en build release (le fond lent y est à mesurer) ; l'aperçu met
  1,5 à 2 s à apparaître sur l'émulateur ; le flux du banc dure 6 s puis le logo revient (un vrai direct ne
  s'arrête pas) ; au retour du lecteur, l'aperçu décrit la tête de liste tant que le focus n'est pas revenu dans
  la liste ; le réglage qui le coupe est en S21-03
- [ ] S19-03 — guide des programmes restylé — 80 %, livré sur `dev` (#106), en recette : onglets **Chaînes / Guide des programmes**, barre des jours
  (Hier, Aujourd'hui, Demain, jours suivants, Maintenant) et pastille de catégorie qui ouvre une couche
  « Catégorie » — le filtre est celui de la vue Chaînes (`GuideCategorySheet.kt`). Zone d'information de la case
  sous le focus (chaîne, date, créneau, durée, « En cours · reste … », « Dans … », « Déjà diffusé », résumé). Ligne
  cyan et point à l'heure actuelle ; programme en cours relevé avec sa barre de progression ; programmes passés
  atténués ; un programme coupé par le bord gauche garde son titre ; chaîne sans guide : une case « OK pour la
  regarder » qui lance la chaîne. Les déplacements de `GuideFocus.kt` sont gardés ; ▲ depuis la 1re chaîne va sur
  le jour ouvert. Aujourd'hui s'ouvre sur maintenant, un autre jour sur **20 h**, la grille sur la demi-heure qui
  précède. Choisir un jour laisse le focus sur la barre ; la case retenue s'éteint tant qu'il y est.
  Corrigé au passage : l'heure du Direct était figée à l'ouverture de l'écran (le Guide s'ouvrait des heures en
  arrière après un long moment), elle avance maintenant toutes les 30 s ; en changeant de jour, la grille plaçait
  la case retenue d'après les programmes de la veille. Fonctions pures testées (heure d'entrée, début de la
  fenêtre, temps restant ou avant le début, durée), lint et build verts. Vu sur émulateur avec le banc : barre,
  ligne de l'heure, progression, titres coupés, couche Catégorie, Demain à 20 h, ▲ ▼ entre barre et grille.
  Reste : chaîne sans guide et son `OK` non vus (le banc a un guide partout) ; recherche en cours affichée dans le
  Guide et erreur initiale non revues ; `OK` sur un programme en cours ouvre encore la fiche (S19-05) ; non vérifié
  sur appareil
- [ ] S19-04 — lecteur direct : zapping, liste des chaînes, pistes — 80 %, livré sur `dev` (#107), en recette : barre d'information du prototype
  (logo, numéro, nom, ★, DIRECT, programme en cours avec créneau et progression, « Ensuite », qualité, audio et
  sous-titres à droite, touches dessous), 5 s à l'ouverture, 4 s après un zapping, 6 s sur OK. **Boutons factices
  retirés** (Pause, Sous-titres, Qualité, Guide et le badge `[mock]`). ▲ ▼ zappent dans l'ordre de la source, en
  boucle (▲ = numéro inférieur) ; la barre change aussitôt, le flux n'est demandé qu'après 0,65 s de repos — vu sur
  émulateur : deux ▼ rapides, une seule demande de flux. ◀ ouvre la liste des chaînes sur la chaîne en cours (bord
  cyan, programme en cours par ligne), OK change de chaîne, ▶ ou Retour ferment. 0-9 : trois chiffres ou 1,5 s,
  « Aucune chaîne N » sinon. Menu ouvre les options de lecture (audio, sous-titres et qualité ; programme de la
  chaîne depuis S19-05).
  Lecture/pause de la télécommande met en pause. Échec : « X ne répond pas », *Réessayer* seulement si un essai peut
  réussir, *Chaîne suivante*, *Quitter le lecteur* ; ▲ ▼ et les chiffres changent de chaîne sans quitter. Une
  réponse de flux arrivée après un zapping est ignorée. Cache : chaîne précédente, première et dernière, rang et
  numéro (`ChannelDao`). Tests des touches, lint et build verts. Vu sur émulateur (20/12/2026) : barre, zapping et
  boucle 001 ↔ 100, liste, numéro tapé et absent, Menu sans pistes, échec, Retour ; puis **avec l'image du banc**
  (le flux pointe sur `127.0.0.1:18081` : il faut `adb reverse tcp:18081 tcp:18081` en plus du port de l'API) : barre
  lisible sur la vidéo, « Sous-titres : désactivés », zapping qui lit la nouvelle chaîne, liste par-dessus la vidéo
  qui continue.
  Reste : étiquettes audio et qualité non vues (le flux du banc n'annonce ni langue ni qualité) ; zapping dans la catégorie d'où l'on vient (le lecteur ne la connaît
  pas, il zappe dans toute la source) ; favoris et format de l'image du menu du prototype ; non vérifié sur appareil
- [ ] S19-05 — fiche programme et programme de la chaîne — 85 %, livré sur `dev` (#108), en recette : **fiche** en dialogue au centre (prototype
  `programmeSheet`) — numéro et chaîne, titre, jour et créneau, description ; avant le début « Commence dans
  12 min. Lumo ne propose ni rappel ni enregistrement. » (mis à jour chaque minute), après la fin « Déjà diffusé.
  Lumo ne propose pas de rattrapage… ». L'action est toujours le direct de la chaîne : « Regarder » sur le programme
  en cours, « Regarder X maintenant » sinon ; à son début ou à sa fin seul le libellé change, le focus reste (la
  règle GD-07 ne vaut plus que pour le téléphone). Dans le guide, **OK sur le programme en cours lance la chaîne**,
  sur un autre ouvre la fiche. **Programme de la chaîne** : panneau à droite, une heure en arrière et douze en
  avant, focus sur le programme en cours, OK en cours regarde, OK ailleurs ouvre la fiche par-dessus ; ouvert par
  **Menu sur une chaîne** du Direct (aide des touches à jour) et par **Menu → Options de lecture → Programme de la
  chaîne** dans le lecteur, où la fiche n'a que *Fermer*. Un cache vide attend le serveur avant de dire « Cette
  chaîne n'annonce pas ses programmes. ». Corrigé en passant : fermer la fiche rendait le focus au rail, qui
  s'ouvrait ; la case du guide le reprend. Tests : `ChannelScheduleTest` (fenêtre, lignes, arrivée, minutes,
  chargement), `ProgrammeSheetTvFocusTest` réécrit (libellé à la fin, note, sans action, piège du focus) et passé
  sur émulateur ; lint et build verts. Vu sur émulateur (20/12/2026) avec le banc : fiche d'un programme à venir,
  OK sur le programme en cours qui lance la chaîne, Menu sur une chaîne, fiche depuis le programme, « Regarder X
  maintenant », options de lecture et programme dans le lecteur, Retour à chaque étage.
  Reste : fiche d'un programme passé et chaîne sans programme non vues à l'écran (tests seulement) ; Menu dans la
  grille du guide (le prototype ne le montre pas) ; textes en français non relus à l'écran ; non vérifié sur
  appareil

**Avancement global ≈ 81 %** : Direct en trois colonnes (S19-01), aperçu vidéo (S19-02), guide (S19-03) et lecteur direct (S19-04) à 80 %, livrés sur `dev`, en recette (reste la box pour l'aperçu) ; fiche programme et programme de la chaîne (S19-05) à 85 %, livré sur `dev`, en recette. Tous les tickets du sprint sont livrés.

## Objectif

Dans le Direct, on sait ce qui passe avant de lancer ; dans le lecteur, on zappe et on retrouve une
chaîne sans revenir en arrière.

## Tâches

| ID | Travail | Surfaces / dépendance |
|---|---|---|
| S19-01 | Vue Chaînes en trois colonnes : catégories (Favoris et Récentes en tête, puis les groupes de la source, avec leur nombre), liste des chaînes (numéro, logo `logo_url`, nom, ★ favori, programme en cours et sa progression), aperçu (numéro, groupe, qualité, programme en cours avec horaires et temps restant, résumé, deux programmes suivants). Les catégories filtrent dès qu'elles ont le focus. La liste garde la chaîne en cours en 4e position ; en revenant du lecteur, le focus est sur la chaîne regardée, même après un zapping. Une chaîne sans logo a une pastille générée à partir de son nom ; sans guide, « Pas de programme annoncé ». Hors ligne, les chaînes sont grisées et OK l'explique | Android TV ; contrat : `logo_url` existe |
| S19-02 | Aperçu vidéo dans la colonne de droite : démarre quand le focus reste 0,9 s sur une chaîne, son coupé, s'arrête en quittant la chaîne. **Commencer par un essai de performance** sur l'émulateur et une box d'entrée de gamme (défilement, décodage de deux flux) ; s'il échoue, l'aperçu reste une image et le ticket le dit. Le réglage qui le désactive est en S21-03 | Android TV ; ExoPlayer ; flux du banc uniquement |
| S19-03 | Vue Guide : onglets Chaînes / Guide des programmes en tête, jours (Hier, Aujourd'hui, Demain, …, Maintenant) et filtre de catégorie partagé avec la vue Chaînes ; ligne cyan à l'heure actuelle ; le programme en cours porte sa progression ; un programme coupé par le bord gauche garde son titre lisible ; une chaîne sans guide a une seule case lançable. Les règles de déplacement actuelles (`GuideFocus.kt`) sont gardées | Android TV |
| S19-04 | Lecteur direct. Bandeau d'information : logo, numéro, nom, ★, badge DIRECT, programme en cours avec horaires et progression, « Ensuite », qualité, audio et sous-titres à droite. ▲ ▼ zappent (▲ = numéro inférieur, comme dans la liste) ; ◀ ouvre la liste des chaînes sur la chaîne en cours, la vidéo continue derrière, OK change de chaîne, ▶ ou Retour ferment ; 0-9 compose un numéro ; Menu ouvre audio et sous-titres. **Retirer les boutons factices** Sous-titres, Qualité et Guide (`PlayerTvScreen.kt`, `LumoMockNotImplemented`). Erreur de lecture : « Réessayer » seulement si un nouvel essai peut réussir (pas pour un flux remplacé par une page web, S16B-10) ; ▲ ▼ changent de chaîne sans quitter | Android TV |
| S19-05 | Fiche programme restylée : un programme en cours se lance directement ; un programme à venir dit dans combien de temps il commence et que Lumo ne propose ni rappel ni enregistrement ; un programme passé dit que le rattrapage n'est pas pris en charge. « Programme de la chaîne » depuis Menu sur une chaîne, focus sur le programme en cours | Android TV |

## Démo et sortie

Avec les flux du banc : parcourir les catégories, voir l'aperçu démarrer, ouvrir une chaîne, zapper
trois fois, ouvrir la liste avec ◀, composer un numéro, revenir au Direct sur la chaîne regardée.
Guide : passer d'un jour à l'autre, ouvrir un programme à venir.
