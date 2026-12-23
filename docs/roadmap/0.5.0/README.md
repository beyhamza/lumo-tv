# Roadmap 0.5.0 — L'application TV au rendu du prototype

Date de cadrage : 17 décembre 2026. Statut : **validée par Hamza le 17 décembre 2026** (décisions de
`S18-00`). Mode de travail : rapide (décision du 15/10) — tests automatisés et vérification du chemin
principal par lot, recette approfondie groupée sur la candidate.

## Objectif

Donner à l'application Android TV le rendu et la prise en main du
[prototype TV](../../design/prototypes/tv/app.html) : un écran qu'on lit du canapé, un menu qui
s'efface, un accueil qui montre ce qu'on va regarder, un Direct où l'on sait ce qui passe avant de
lancer, des lecteurs qui se pilotent entièrement à la télécommande.

Le prototype reproduit surtout le **comportement livré** ; l'écart avec l'application est d'abord
visuel. Les **propositions** qu'il porte (marquées « Proposition » dans ses annotations) n'entrent
dans le produit que par les tickets ci-dessous (AGENTS.md §11).

## Story

| Story | Besoin | Surfaces |
|---|---|---|
| [US-028](../../backlog/stories/US-028-tv-prototype-rendering.md) | Une application TV lisible à trois mètres, au rendu du prototype | Android TV |

Ni le téléphone ni le web ne changent dans cette version. `core/designsystem` est partagé avec
l'application mobile : les changements de typographie et de focus se limitent aux composants TV.

## Constat de départ (17/12/2026)

Comparaison du prototype et de l'application sur `dev` (`cfbe0fa`), écran par écran.

| | Application | Prototype |
|---|---|---|
| Échelle | Titres à 56 sp, corps à 26 sp : libellés tronqués (« Applicati… »), peu de contenu visible | Environ moitié moins grand : un écran 1080p fait 960 × 540 dp, le prototype est dessiné en pixels sur 1920 × 1080 |
| Menu | Colonne de texte fixe de 244 dp, sans icônes, « Rechercher » en 5e position, deux entrées « Ma bibliothèque » et « Ma liste » | Icônes seules, libellés au focus et contenu assombri ; Rechercher en tête ; une seule « Ma bibliothèque » |
| Focus | Contour cyan à certains endroits, fond cyan à d'autres (filtres Films/Séries, boutons de fiche, filtres de Ma liste) | Un seul langage : fond clair plein et léger agrandissement pour boutons et menu, carte agrandie à 1,08 |
| Accueil | Titre « Accueil », rangées de cartes texte ; OK sur Continuer lance la lecture | Zone d'aperçu qui décrit la carte sous le focus, cartes illustrées ; OK ouvre la fiche, Menu les options |
| Direct | Colonne de catégories et grille de 4 cartes texte, sans logo ni progression | Catégories, liste avec numéro, logo et progression, aperçu vidéo de la chaîne |
| Lecteur direct | Pas de zapping ; Sous-titres, Qualité et Guide sont factices (`[mock]`) | Zapping ▲▼, liste des chaînes avec ◀, touches 0-9, Menu = audio et sous-titres |
| Films, séries | Une seule rangée d'affiches ; fiche affiche + texte | Grille de 7 colonnes et filtres ; fiche plein écran, « Dans le même genre », épisodes illustrés |
| Lecteur film | Pas de lecture/pause ni de touches média ; ±10 s seulement | Barre de contrôle complète, heure de fin, Audio et sous-titres, Depuis le début |
| Recherche | Clavier système | Clavier à l'écran, recherches récentes |

## Découpage proposé

| Sprint | Contenu | Taille |
|---|---|---|
| [S18](../../backlog/sprint-18.md) — Fondations et coque | Décisions ; échelle et typographie TV ; focus unifié ; menu repliable à icônes ; aide des touches et horloge ; accueil avec zone d'aperçu ; dialogue Quitter | L |
| [S19](../../backlog/sprint-19.md) — Direct et lecteur direct | Direct en trois colonnes, aperçu vidéo, guide restylé, lecteur direct (zapping, liste des chaînes, pistes), fiche programme | L |
| [S20](../../backlog/sprint-20.md) — Films, séries et lecteur film | Grilles et filtres, fiche film plein écran, fiche série, lecteur film et épisode | L |
| [S21](../../backlog/sprint-21.md) — Recherche, bibliothèque, réglages, finitions | Clavier à l'écran, Ma bibliothèque à onglets, réglages restylés, activation et états, documentation | M |

S18 vient en premier : l'échelle, le focus et le menu changent tous les écrans à la fois, et les
sprints suivants s'appuient sur ses composants. S19, S20 et S21 sont indépendants entre eux une fois
S18 livré.

La 0.5.0 peut avancer pendant la qualification de la 0.4.0 ([S17](../../backlog/sprint-17.md)), qui
repose surtout sur la recette sur appareils. Elle part de `dev` ; la 0.4.0 sort de
`release/0.4.0`.

## Décisions prises le 17/12/2026 (S18-00)

1. **Police : la police système.** `docs/design/design-system.md` a écarté Sora sur Android (poids de
   l'APK, différence invisible à trois mètres) ; le prototype est en Sora. On garde ce choix : à trois
   mètres, l'échelle compte plus que la police.
2. **OK sur une carte de l'accueil ouvre la fiche**, et Menu les options, au lieu de lancer la
   lecture (proposition du prototype, comportement livré modifié). Le bouton principal de la fiche
   reprend à la bonne position : OK OK suffit.
3. **Version : une 0.5.0 dédiée**, après la 0.4.0.
4. **Deux réglages ajoutés, tels que le prototype les montre** : taille des sous-titres (Petite,
   Moyenne, Grande, Très grande ; Moyenne par défaut) et aperçu vidéo dans le Direct (activé par
   défaut). Hamza a laissé le détail à l'équipe, sous réserve de ses retours. Enregistrés sur
   l'appareil comme les réglages de lecture actuels : aucun changement de contrat. Faits en S21-03.

## Ce que le contrat ne couvre pas

À vérifier dans `packages/contracts/openapi.yaml` avant d'ouvrir les tickets concernés ; un manque
devient une tâche de contrat ou une escalade (AGENTS.md §3), jamais un champ inventé côté client.

| Besoin du prototype | État du contrat | Ticket |
|---|---|---|
| Logo de chaîne | `logo_url` existe (`tvg-logo` de la playlist) | S19-01 |
| Image d'épisode | **Absente** : `Episode` n'a pas de `poster_url` (vérifié en S20-00) ; la carte prend l'affiche de la série | S20-03 |
| Image de fond d'une fiche | Absente : la fiche utilise l'affiche, floutée | S20-02 |
| Langues audio et sous-titres avant la lecture | Absentes des films et des épisodes (S20-00) : la fiche ne les annonce pas | S20-02 |
| Tri « Ajoutés récemment », rangée « Les mieux notés » | Aucun paramètre de tri, aucune date d'ajout, `rating` en chaîne libre (S20-00) : **hors 0.5.0**, story [US-029](../../backlog/stories/US-029-vod-sorting.md) | S20-01, S21-01 |
| Filtre « À l'antenne » de la recherche | Le contrat ne cherche pas dans le guide ; `/sources/{id}/epg` lit 100 chaînes au plus : **hors 0.5.0**, story [US-030](../../backlog/stories/US-030-on-air-search.md) | S21-01 |
| « Dans le même genre » | Liste par `categoryId`, qui existe | S20-02 |
| « Marquer comme vu », onglet Historique | « Vu » : `PUT /me/progress` à la fin, durée connue requise ; pas de « non vu » (S20-00). Historique : `GET /me/progress` et `GET /me/recent-channels` suffisent (S21-02) ; rien ne permet de l'effacer (`api-gaps.md`, H1) | S20-02, S21-02 |

## Risques

- **L'aperçu vidéo du Direct** fait tourner un second lecteur pendant la navigation. Sur une box
  modeste, il peut ralentir le défilement ou échouer à décoder deux flux. Un essai de performance
  ouvre S19-02 ; s'il échoue, l'aperçu reste une image et le réglage le désactive.
- **Les images viennent des sources des utilisateurs**, souvent absentes ou de mauvaise taille. Chaque
  carte du prototype doit avoir un rendu sans image, aussi soigné que l'autre.
- **Le partage de `core/designsystem` avec le mobile** : une modification de typographie ou de focus
  qui déborde sur le téléphone est une régression, même si elle semble mieux.

## Hors périmètre de la 0.5.0

Les applications mobile et web (leur alignement sur leurs prototypes viendra dans une version
suivante) ; tout ce que le prototype dit lui-même ne pas faire : rappel, enregistrement, rattrapage,
contrôle parental, abonnement (AGENTS.md §6) ; le Picture-in-Picture et Chromecast sur la TV
(ADR 0013).

## Sortie

Candidate `release/0.5.0`, recette groupée sur une vraie TV à la télécommande, chaque écran comparé à
son pendant du prototype. Une proposition livrée perd son marquage dans le prototype.
