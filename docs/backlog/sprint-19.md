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
- [ ] S19-02 — aperçu vidéo de la chaîne sous le focus — 50 % : l'aperçu démarre quand le focus reste 0,9 s sur
  une chaîne de la liste et s'arrête dès qu'il la quitte, quand l'écran passe en arrière-plan, hors ligne, dans le
  Guide ou sous la feuille des groupes (`LivePreview.kt`). Il passe par **le lecteur unique de l'application** :
  pas de second décodeur ni de seconde connexion au fournisseur. En mode aperçu (`PlaybackRequest.preview`), le son
  est coupé, le focus audio n'est pas pris, l'image est plafonnée à 480p et rien n'est envoyé à un Chromecast ;
  `stopPreview` n'arrête qu'un aperçu, jamais la chaîne qu'on vient d'ouvrir. Étiquette « Aperçu » sur l'image,
  « Aperçu indisponible » si le flux ne démarre pas. Tests (attente, arrêt, échec, jamais envoyé au Chromecast),
  lint et build verts. Vu sur émulateur hors ligne : aucune demande de flux, « Hors ligne : pas d'aperçu ».
  Reste : **l'essai de performance n'est pas fait** — il demande l'API et des flux joignables (le banc, ce qui
  suppose `LUMO_INGEST_ALLOW_PRIVATE_HOSTS`, décision de Hamza ; la source de test est bloquée par le DNS du FAI)
  et une box d'entrée de gamme ; l'aperçu n'a donc jamais été vu jouer ; s'il échoue, on revient au logo seul
  (une ligne à retirer dans `LiveTvScreen`) ; le réglage qui le coupe est en S21-03
- [ ] S19-03 — guide des programmes restylé — 0 %
- [ ] S19-04 — lecteur direct : zapping, liste des chaînes, pistes — 0 %
- [ ] S19-05 — fiche programme et programme de la chaîne — 0 %

**Avancement global ≈ 26 %** : Direct en trois colonnes (S19-01) à 80 %, livré sur `dev`, en recette ; aperçu vidéo (S19-02) à 50 %, en PR, l'essai de performance reste à faire.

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
