# US-028 — Une application TV lisible à trois mètres, au rendu du prototype

Statut : `Backlog`, validée par Hamza le 17/12/2026. Version cible : 0.5.0
(sprints 18 à 21). Surfaces : Android TV. Référence : [roadmap 0.5.0](../../roadmap/0.5.0/README.md),
[prototype TV](../../design/prototypes/tv/app.html).

## Besoin

En tant qu'utilisateur assis dans mon canapé, télécommande en main, je veux une application qui
montre ce que je vais regarder avant que je le lance, qui se lit d'un coup d'œil et qui se pilote
entièrement à la croix, afin de choisir et de regarder sans chercher où je suis ni ce que fait une
touche.

## Critères d'acceptation

- **Échelle.** Chaque écran reprend les proportions du prototype (taille du prototype en pixels sur
  1920 × 1080, divisée par deux, en dp/sp). Aucun libellé de menu, de bouton ou de section n'est
  tronqué en français. Le corps de texte ne descend pas sous le plancher de la charte.
- **Un seul focus.** Boutons, entrées du menu et éléments de liste : fond clair plein et léger
  agrandissement ; cartes : agrandissement à 1,08. Plus aucun fond cyan au focus.
- **Menu.** Replié en icônes, il s'ouvre avec ses libellés quand il a le focus et assombrit le
  contenu ; Rechercher, Accueil, Direct, Films, Séries, Ma bibliothèque, puis Réglages et la source
  en bas. Films et Séries disparaissent si la source active n'en a pas. ▲ ▼ ne changent pas
  l'écran ; OK l'ouvre.
- **Retour.** Depuis le contenu, il ouvre le menu ; depuis le menu hors Accueil, il ouvre l'Accueil ;
  depuis le menu sur l'Accueil, il propose de quitter, focus sur « Rester ».
- **Accueil.** Une zone d'aperçu décrit la carte sous le focus (titre, méta, position, synopsis) ;
  rangées Continuer, Ma liste, Chaînes favorites, En direct maintenant, puis le catalogue ; une
  rangée vide n'existe pas ; un compte neuf n'arrive jamais sur une impasse.
- **Direct.** Catégories, liste des chaînes avec numéro, logo et progression du programme en cours,
  aperçu de la chaîne sous le focus ; le lecteur direct zappe avec ▲ ▼, ouvre la liste des chaînes
  avec ◀, accepte un numéro, et n'a plus aucun bouton factice.
- **Films et séries.** Grille et filtres ; fiche plein écran dont le bouton principal dit ce qu'il
  fera (Lecture, Reprendre à 52:00, Revoir) ; épisodes illustrés, focus sur l'épisode à regarder.
- **Lecteur film.** Lecture/pause au bouton OK et aux touches média, barre de progression, heure de
  fin, Audio et sous-titres, Depuis le début.
- **Réglages.** Taille des sous-titres (Petite à Très grande, appliquée par les trois lecteurs) et
  aperçu vidéo du Direct (activé par défaut, désactivable) dans Lecture.
- **Aide des touches.** En bas à droite, ce que font OK, Menu et Retour sur l'élément sous le focus.
- **Sans image.** Toute carte et toute fiche ont un rendu soigné quand la source ne fournit ni
  affiche, ni logo, ni image d'épisode.
- Les textes de l'application TV en FR et EN ; aucun contenu réel dans les captures (AGENTS.md §1).

## Hors périmètre

Applications mobile et web ; rappel, enregistrement, rattrapage ; Picture-in-Picture et Chromecast
sur la TV.
