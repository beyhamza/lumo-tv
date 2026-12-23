# Carte du parcours de focus — Android TV

Livrable de `S2-13`, au même titre que les écrans, et tenu à jour par chaque tâche
qui ouvre une surface de focus — `S4-07` pour la couche modale, `S5-09` pour les
trois surfaces des films.

## À quoi ça sert

Le défaut le plus courant des applications TV n'est pas une erreur de logique :
c'est **un contrôle qu'aucune séquence de touches n'atteint**. Il ne plante pas,
il ne lève rien, aucun test unitaire ne le voit, et il ne se découvre qu'avec une
télécommande en main — souvent après la publication.

Ce document existe pour que la question se pose **avant** l'écran plutôt qu'après :
pour chaque surface, quel élément a le focus à l'arrivée, et où mène chaque
direction depuis chaque zone. Une case vide dans un tableau ci-dessous est un
défaut, pas une omission de rédaction.

## Les règles qui valent partout

Elles viennent de `docs/architecture.md` §3 et d'`apps/android/AGENTS.md` §6, et
sont rappelées ici parce que c'est le document qu'on lit en concevant un écran.

1. **Tout écran a au moins une cible focalisable.** Sans ça `BACK` devient la seule
   touche qui fait quelque chose, et l'utilisateur est piégé. La seule exception est
   un écran sans aucun contrôle — l'activation — et elle est justifiée ligne à ligne
   plus bas.
2. **Le focus a deux formes, et deux seulement (S18-02).** Une carte grandit et prend
   le contour cyan (`Modifier.lumoTvFocus`) ; un contrôle — bouton, onglet, entrée du
   menu, ligne — se remplit de clair, encre sombre, et grandit
   (`Modifier.lumoTvControlFocus`). Jamais une simple variation de teinte : elle
   disparaît sur une dalle mal calibrée et pour un daltonien.
3. **Focus ≠ sélection.** Le focus est où se trouve la télécommande ; la sélection
   est ce qui est ouvert. Les confondre donne l'impression que l'application a
   navigué alors qu'on ne fait que parcourir.
4. **Le focus suit la disposition visuelle.** Compose cherche le focus dans la
   direction de la touche : c'est pour ça que la coquille TV met le rail à gauche du
   contenu, et non une barre en bas. Depuis S18-03 le rail est dessiné par-dessus le
   bord gauche du contenu et s'ouvre par-dessus lui, sans le déplacer.
5. **Overscan 5 % sur les bords externes.** Un élément focalisable dans la bande
   rognée est un élément que certains utilisateurs ne verront jamais, même en
   l'atteignant.
6. **`clickable` suffit.** Il rend focalisable *et* lie la touche centrale. Ajouter
   `focusable()` en plus crée deux cibles sur un seul élément.

---

## Coquille — rail latéral

Présent sur toutes les surfaces **sauf quand personne n'est connecté**, où il est
masqué : il proposerait le catalogue et les réglages d'un compte qui n'existe pas,
et sur une TV il est le premier endroit où la D-pad atterrit.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | BACK |
|---|---|---|---|---|---|---|
| Un élément du rail | élément précédent (l'écran ne change pas) | élément suivant (l'écran ne change pas) | — (bord) | revient dans le contenu, **sur le dernier élément quitté** | ouvre la destination | hors Accueil : **ouvre l'Accueil**, le focus reste dans le rail sur Accueil ; sur l'Accueil : **« Quitter Lumo ? »** |
| Le contenu, élément le plus à gauche | — | — | **ouvre le rail sur la destination active** | — | — | comme ailleurs dans le contenu |
| Le contenu d'une destination du rail, n'importe où | — | — | — | — | — | **ouvre le rail sur la destination active** (S18-06), après les retours propres à l'écran |
| Dialogue « Quitter Lumo ? » | — | — | *Quitter* | *Rester* | valide | *Rester* : ferme, focus rendu à Accueil dans le rail |

**Menu repliable (S18-03).** Au repos, le rail n'est qu'une colonne d'icônes et le
logo. Dès que la télécommande y entre, il s'ouvre par-dessus le contenu : libellés,
nom de la source, et le contenu s'assombrit. La destination active est en encre cyan
avec une barre dégradée à gauche ; l'élément focalisé a le fond clair des contrôles.
`RIGHT` revient sur l'élément du contenu qu'on a quitté,
quelle que soit l'entrée du rail d'où l'on part. Depuis S21-03, la coque ne le fait que
pour un appui sur la croix (`restoreFocusOnKeys`) : la demande de focus d'un écran qui
s'ouvre va là où il la vise. Avant, elle pouvait partir vers la carte de l'écran quitté,
et le focus finissait sur Recherche.

**Aide des touches (S18-04).** La bande en bas à droite dit ce que font les touches
sur l'élément focalisé ; elle n'est jamais une cible. Un élément qui a un geste que
l'écran ne dessine pas (« Maintenir OK ») le publie avec `Modifier.tvKeyHints`, posé
sur la cible elle-même. Les lignes d'aide en texte des écrans ont disparu.

Ordre depuis S18-03 : **Rechercher · Accueil · Direct · Films · Séries · Ma
bibliothèque**, puis **Réglages** et la source au pied. « Ma liste » a quitté le
rail avec S18-05 : on la rejoint par la rangée Ma liste de l'accueil et sa tuile
*Voir tout*, et c'est le premier onglet de Ma bibliothèque (S21-02). Depuis S8-04 l'application s'ouvre sur Accueil.

**Retour (S18-06), la règle du prototype.** À la racine d'une destination du rail,
`BACK` depuis le contenu ouvre le rail sur la destination active ; depuis le rail
hors Accueil, il ouvre l'Accueil ; depuis le rail sur l'Accueil, il demande
« Quitter Lumo ? », focus sur *Rester*. Un écran qui a son propre pas en arrière le
garde et passe avant : une fiche, un lecteur, la feuille d'un programme, le panneau
des Réglages vers leur menu. Mes sources, hors du rail, garde l'ancien
`BACK` vers l'écran d'où l'on vient. Là où les sections ci-dessous disent encore
« quitte l'application », « revient à l'accueil » ou « revient aux chaînes » pour
`BACK` au niveau d'une destination du rail, lire **« ouvre le rail »** : c'est
l'historique de chaque écran, pas la règle en vigueur.

**Source a quitté le rail.** Elle s'ouvre depuis *Mes sources* du sélecteur au pied
du rail, et depuis Réglages, panneau Sources, ligne *Mes sources* — là c'est un
empilement : `BACK` revient aux Réglages. La recherche est entrée dans le rail en
S10-02 et en tient la tête depuis S18-03 : `LEFT` arrive sur la destination active,
Accueil le plus souvent, et Direct reste à un `DOWN`.

*Historique, plus vrai aujourd'hui : Films et Séries sont toujours dans le rail (`TvDestinations`), parce que les masquer a fait conclure à un utilisateur que la fonction n'existait pas. Le prototype les masque sans VOD ; S18-03 ne l'a pas repris, la décision reste à prendre.* **Films n'apparaissait que si la source en avait** (US-13, `S5-09`). L'argument du téléphone
pèse davantage ici : une entrée de rail est un arrêt obligatoire en descendant, donc
une porte sur une pièce vide coûte un appui à chaque spectateur, à chaque trajet.
La réponse vient de `CatalogueSections`, qui la tient d'une seule requête, et elle
est `false` tant que rien n'a dit le contraire — un rail qui gagne une entrée vaut
mieux qu'un rail qui retire un arrêt sous la D-pad.

### Source active, au pied du rail (`SourceSwitcherTv`) — S8-03

Le nom de la source active est épinglé **au pied du rail**, sous les destinations
(`LumoTvNavRail`, paramètre `footer`). Au pied et pas en tête : le trajet le plus
fréquent — rail → contenu — ne gagne aucun arrêt, et le sélecteur ne crée pas de
nouvelle zone de focus, il prolonge celle du rail.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | BACK |
|---|---|---|---|---|---|---|
| Source active, **une seule source** | — | — | — | — | — | — |
| Source active, plusieurs sources | dernière destination | — (bord bas) | — (bord) | entre dans le contenu | ouvre la liste | quitte l'application |
| Liste : une source | source précédente | source suivante / *Mes sources* | — | — | la rend active et ferme | ferme, **focus rendu au déclencheur** |
| Liste : *Mes sources* | dernière source | — (bord bas) | — | — | ouvre la destination Source | ferme, focus rendu au déclencheur |

- Avec une seule source, le nom est un **texte, pas un arrêt** : rien à choisir, donc
  rien sous la D-pad.
- La liste est une **fenêtre de dialogue** : le focus ne peut pas fuir vers l'écran
  du dessous. À l'ouverture il est sur **la source active**, qui porte la coche.
- Quand il faut choisir — plusieurs sources et aucun choix valide sur cet appareil
  (US-018) — la liste s'ouvre d'elle-même, **sans présélection**, et `BACK` ne la
  ferme pas : il n'y a pas de catalogue à montrer derrière.
- Choisir une source depuis une fiche (film, série) ramène à la grille
  correspondante de la nouvelle source ; une grille reste où elle est, filtres remis
  à zéro.
- Le sélecteur est masqué sur les lecteurs, comme le rail.

À vérifier à la télécommande en S8-07 : lisibilité du nom à trois mètres, et retour
du focus au déclencheur après `BACK`.

---

## Accueil (`HomeTvScreen`) — S8-04, refait en S18-05

**Zone d'aperçu (S18-05).** En haut, fixe pendant que les rangées défilent dessous,
elle décrit la dernière carte focalisée. Elle n'est jamais une cible et ne change
rien aux déplacements ; quand le focus passe sur une tuile, un bouton ou le rail,
elle garde la dernière carte.

Six rangées pour la source active, dans cet ordre : **Continuer, Ma liste,
Favoris, En direct maintenant, Films, Séries** (« Direct » quand le guide ne dit rien
de plus que les chaînes regardées). Une rangée sans contenu n'existe pas — ni titre, ni arrêt. C'est le seul
écran TV à rangées : la règle de `S2-13`/`S4-08` qui les écarte des grilles reste
entière pour Direct, Films et Séries (arbitrage du 19 septembre 2026).

Focus à l'arrivée : première carte de Continuer ; à défaut, première carte de la
première rangée affichée ; aucune carte (hors ligne sur un appareil neuf), *Toutes les
chaînes* ; état vierge, *Direct* ; sans source, *Vérifier
maintenant* ; indisponible, *Réessayer*. Au retour d'un lecteur ou d'une fiche, **la
carte qui l'a lancé**. Le focus n'est jamais repris une fois que le spectateur a
bougé.

`RIGHT` depuis le rail ouvert : la carte **ou la tuile** quittée, sinon la première
carte. L'écran s'en charge lui-même : le rail ouvert recouvre une affiche entière, et
la recherche spatiale l'aurait sautée.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | OK long | BACK |
|---|---|---|---|---|---|---|---|
| Carte Continuer, 1re | bouton du bandeau d'erreur, sinon bord | carte la plus proche de la rangée suivante | **rail** | carte suivante | **ouvre la fiche**, dont le bouton principal reprend (OK OK reprend) ; contenu retiré : l'explication | options (Fiche, Retirer, Annuler), comme **Menu** | quitte l'application |
| Carte Continuer, autre | idem | idem | carte précédente | carte suivante, ou bord | fiche | options | quitte |
| Carte Ma liste | rangée du dessus | rangée du dessous | carte précédente, ou **rail** | carte suivante, puis *Voir tout* | ouvre la fiche du film ou de la série ; titre retiré du catalogue : Ma liste | — | quitte |
| Carte Films ou Séries | rangée du dessus | rangée du dessous, ou bord | carte précédente, ou **rail** | carte suivante, puis *Tous les films* / *Toutes les séries* | ouvre la fiche | — | quitte |
| Carte Favoris ou Direct, 1re | rangée du dessus, ou bandeau | rangée du dessous, ou bord | **rail** | carte suivante | lance le direct | — | quitte |
| Carte Favoris ou Direct, autre | idem | idem | carte précédente | carte suivante, puis tuile de fin | lance le direct | — | quitte |
| Tuile de fin (*Voir tout* / *Voir tous* / *Toutes les chaînes* / *Guide TV* / *Tous les films* / *Toutes les séries*) | rangée du dessus | rangée du dessous | dernière carte | bord | ouvre Ma bibliothèque sur l'onglet Ma liste / Chaînes favorites, Direct (Chaînes ou Guide), Films ou Séries | — | quitte |
| Bouton *Mes sources* du bandeau d'erreur | bord | première rangée, ou boutons de l'état vierge | **rail** | bord | ouvre la destination Source | — | quitte |
| État vierge : *Direct*, *Films*, *Séries* | bandeau, ou bord | bord | bouton précédent, ou rail | bouton suivant | ouvre l'entrée | — | quitte |
| *Vérifier maintenant* / *Réessayer* | bord | bord | **rail** | bord | relit la liste des sources | — | quitte |

- **OK = fiche, Menu = options** sur Continuer depuis S18-05 (décision S18-00) ;
  l'appui long ouvre aussi les options, pour une télécommande sans touche Menu.
  Avant S18-05, OK reprenait et l'appui long ouvrait la fiche (historique).
- *Voir tous* et *Toutes les chaînes* sont des **tuiles en fin de rangée**, pas des
  boutons d'en-tête, qui auraient inséré une ligne de focus entre deux rangées.
- Le bandeau de synchronisation est un texte, pas un arrêt. Quand il faut choisir
  une source, la fenêtre du sélecteur tient le focus : l'accueil n'a pas de cible.

À vérifier à la télécommande en S8-07 : défilement vertical quand la page dépasse
l'écran, conservation de la colonne entre rangées, appui long, et le retour du focus
sur la carte lancée — la carte qu'on vient de regarder passe en tête au rechargement.

---

## Ma bibliothèque (`LibraryTv.kt`) — S21-02

Trois onglets : **Ma liste** (`WatchlistTvScreen`), **Chaînes favorites**
(`FavoritesTvScreen`), **Historique** (`HistoryTvScreen`).

**Focus à l'arrivée : le contenu**, jamais les onglets — première carte, ou la carte
quittée au retour d'une fiche ou d'un lecteur ; onglet vide, son bouton s'il en a un.
**OK sur un onglet y laisse le focus** : ▼ entre dans le contenu. On remonte toujours
sur l'onglet **ouvert**, pas sur celui qui est au-dessus de la carte. L'onglet ouvert
est gardé d'une visite à l'autre ; les « Voir tout » de l'accueil ouvrent le leur.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | Menu | BACK |
|---|---|---|---|---|---|---|---|
| Onglet | bord | contenu (filtres d'abord) | onglet précédent, ou **rail** | onglet suivant | affiche l'onglet, le focus reste | — | ouvre le rail |
| Filtre de Ma liste | onglet ouvert | grille | filtre précédent, ou **rail** | filtre suivant | filtre, le focus reste | — | ouvre le rail |
| Affiche de Ma liste | affiche du dessus, puis filtres ou onglet | affiche du dessous | précédente, ou **rail** | suivante | fiche ; titre indisponible : panneau | panneau : *Ouvrir la fiche*, *Retirer*, *Fermer* | ouvre le rail |
| Groupe de favoris | groupe du dessus, puis onglet | groupe du dessous | **rail** | grille | affiche le groupe | options du groupe (aussi : maintenir OK) | ouvre le rail |
| Chaîne favorite | carte du dessus, puis onglet | carte du dessous | précédente, puis colonne des groupes | suivante | lance le direct | options de la chaîne (aussi : maintenir OK) | ouvre le rail |
| Carte de l'historique | rangée du dessus, puis onglet | rangée du dessous | précédente, ou **rail** | suivante | titre : sa fiche ; chaîne : lance le direct | — | ouvre le rail |

**Après un retrait** (Ma liste) : l'affiche voisine ; après le dernier, le titre
« Votre liste est vide », qui n'est un arrêt qu'à ce moment-là. Un filtre devenu vide
donne le focus à *Voir tout* ; dès que la liste revient, sa première affiche le prend.

---

## Activation (`AuthTvScreen`) — écran d'entrée, déconnecté

**Focus à l'arrivée : aucun. C'est le flux, pas un oubli.**

Il n'y a aucun contrôle sur cet écran : on lit un code, on approuve sur un
téléphone, et le téléviseur avance seul quand c'est fait. Ajouter un bouton pour
que quelque chose puisse prendre le focus serait ajouter une chose à presser sans
raison, sur un écran dont tout l'argument est que la télécommande est le mauvais
instrument.

La règle 1 est donc respectée par sa raison plutôt que par sa lettre : l'utilisateur
n'est pas piégé, parce qu'il n'y a rien à atteindre. Le rail étant masqué, `BACK`
reste ce qu'il est toujours sur une TV — la sortie de l'application.

| Depuis | Toutes directions | OK | BACK |
|---|---|---|---|
| L'écran | rien ne bouge | rien | quitte l'application |

---

## Chaînes (`LiveTvScreen`) — l'écran principal, en trois colonnes depuis S19-01

**Focus à l'arrivée : la première chaîne de la liste — sauf au retour du lecteur,
où c'est la chaîne qu'on regardait (US-10, voir *Lecteur de chaîne* plus bas).**

Depuis S19-01 la vue Chaînes suit le prototype (`tv/live.js`) : **catégories** à
gauche, **liste des chaînes** au milieu, **aperçu** de la chaîne sous le focus à
droite. La grille de cartes et la bande de puces ont disparu.

| Depuis | UP | DOWN | LEFT | RIGHT | OK |
|---|---|---|---|---|---|
| Catégorie | catégorie au-dessus, ou bandeau et onglets | catégorie en dessous | **rail** | **la chaîne retenue de la liste** (la 1re après un changement de catégorie) | — (le focus a déjà filtré) |
| Chaîne | chaîne au-dessus, ou champ de recherche | chaîne en dessous | **la catégorie ouverte** | bord | lance la chaîne ; hors ligne, explique ; **Menu : programme de la chaîne** (S19-05) |
| Champ de recherche | bandeau et onglets | 1re chaîne | catégorie | bord | ouvre le clavier |

**Une catégorie filtre dès qu'elle tient le focus**, après un court repos (220 ms)
pour que parcourir six catégories ne demande pas six listes. C'est l'exception du
prototype à « le focus n'est pas une sélection », pour un filtre qui ne coûte rien.
Ordre : **[groupes de favoris] · Récentes · Toutes les chaînes · [catégories de la
source]**, chacune avec son nombre ; « Récentes » n'existe pas tant que rien n'a été
regardé, un groupe vide n'existe pas.

**`RIGHT` depuis une catégorie va dans la liste, pas dans le champ de recherche**,
qui est au même niveau que les premières catégories et ouvrirait le clavier. Une
autre catégorie, c'est une autre liste : elle s'ouvre sur sa première chaîne (le
`FOCUS.forget` du prototype). La liste est recréée à chaque changement de
catégorie ou de recherche — sinon la liste rend le focus à la ligne qu'elle avait,
et une ligne indexée par chaîne est la même d'une catégorie à l'autre (vu sur
émulateur).

**`LEFT` depuis une chaîne revient sur la catégorie ouverte**, pas sur celle qui est
à la même hauteur.

**La chaîne sous le focus reste en 4e position** dans la liste quand on descend ;
l'aperçu la suit. **Hors ligne** (« Lumo n'a pas pu être joint »), les chaînes sont
grisées et `OK` ouvre une explication au lieu de lancer un lecteur qui échouerait.

**L'aperçu vidéo (S19-02) suit le focus, il ne le prend jamais.** Il démarre quand
le focus reste 0,9 s sur une chaîne de la liste, son coupé, et s'arrête dès que le
focus quitte la chaîne — pour une autre chaîne, pour les catégories ou le champ de
recherche. Rien à focaliser dans la colonne de droite : `RIGHT` depuis une chaîne
reste un bord.

`BACK` suit la règle commune (S18-06) : rail sur Direct, puis Accueil.

**Une ligne de remplacement n'est pas focalisable.** Paging dessine des fenêtres non
chargées à la bonne taille ; si elles prenaient le focus, la D-pad s'arrêterait sur
des culs-de-sac qui apparaissent et disparaissent au défilement.

---

## Guide des programmes (`GuideGridTv`) — restylé en S19-03

**Focus à l'arrivée : la case de la 1re chaîne à l'heure de référence** — maintenant
pour aujourd'hui, **20 h** pour un autre jour (le prototype ouvre la soirée), le
début du jour s'il finit avant. La grille s'ouvre sur la demi-heure qui précède,
pour que la ligne cyan et la progression du programme en cours soient visibles.
Au retour du lecteur ou de la fiche, la case qu'on avait (GD-09).

De haut en bas : onglets **Chaînes / Guide des programmes**, puis une barre — jours
(Hier, Aujourd'hui, Demain, les jours suivants, **Maintenant**) à gauche, pastille de
catégorie à droite —, la zone d'information de la case sous le focus, la grille.

| Depuis | UP | DOWN | LEFT | RIGHT | OK |
|---|---|---|---|---|---|
| Case de la grille | case au-dessus ; **depuis la 1re chaîne, le jour ouvert** | case en dessous | case précédente, ou fenêtre précédente | case suivante, ou fenêtre suivante | **programme en cours : lance la chaîne** ; autre programme : ouvre la fiche ; chaîne sans guide : la lance |
| Jour, Maintenant | onglets | **la case retenue** | pastille à gauche | pastille à droite | ouvre ce jour ; Maintenant : aujourd'hui, à l'heure actuelle |
| Pastille de catégorie | onglets | la case retenue | dernier jour | bord | ouvre « Catégorie » |
| Catégorie (couche modale) | entrée au-dessus | entrée en dessous | — | — | filtre et ferme ; `BACK` ferme sans rien changer |

Les déplacements dans la grille sont ceux de `GuideFocus.kt` (0.2.0,
`docs/design/0.2.0/guide-interactions.md`), inchangés.

**Choisir un jour ou une catégorie laisse le focus sur la barre**, comme le
prototype : on peut parcourir les jours avec ◀ ▶ et voir la grille changer. La case
retenue n'est plus éclairée tant que le focus est sur la barre, pour qu'il n'y ait
jamais deux contrôles allumés ; ▼ la retrouve.

**Le filtre de catégorie est celui de la vue Chaînes** : en choisir un dans l'une le
choisit dans l'autre. **Pas de champ de recherche dans le Guide** tant qu'aucune
recherche n'est en cours ; une recherche commencée dans Chaînes reste affichée, et
s'efface. « Voir les chaînes » a quitté la barre : l'onglet Chaînes fait la même chose.

**Une chaîne sans guide a une seule case**, qui dit qu'elle n'annonce pas ses
programmes ; `OK` la lance (hors ligne, explique).

**Quand la fiche se ferme, la case reprend le focus** (S19-05). Sans cela le focus
que tenait la fiche était effacé, tombait sur le rail et l'ouvrait (vu sur émulateur).

---

## Fiche programme (`ProgrammeSheetTv`) — restylée en S19-05

Un dialogue au milieu de l'écran (prototype `programmeSheet`), par-dessus le guide, le
programme de la chaîne ou le lecteur. **Focus à l'arrivée : l'action**, ou *Fermer*
quand il n'y en a pas.

| Depuis | UP / DOWN | LEFT | RIGHT | OK | BACK |
|---|---|---|---|---|---|
| L'action | — (gardés) | — | *Fermer* | lance **le direct de la chaîne** | ferme |
| *Fermer* | — (gardés) | l'action | — | ferme | ferme |

**L'action est toujours là** : « Regarder » pour le programme en cours, « Regarder
<chaîne> maintenant » pour un autre — c'est le direct, jamais le programme. À son début
ou à sa fin seul le libellé change et le focus ne bouge pas : la règle GD-07 (le focus
rejoint *Fermer* quand l'action disparaît) ne s'applique plus à la TV ; le téléphone la
garde. Dans le lecteur, qui est déjà sur la chaîne, il n'y a que *Fermer*.

**Ce que Lumo ne fait pas est dit** : avant le début, « Commence dans 12 min. Lumo ne
propose ni rappel ni enregistrement. » (le compte se met à jour chaque minute) ; après
la fin, « Déjà diffusé. Lumo ne propose pas de rattrapage… ».

---

## Programme de la chaîne (`ChannelScheduleTv`) — couche modale, S19-05

Panneau à droite (prototype `channelSchedule`), ouvert par **Menu sur une chaîne** du
Direct ou par **Menu → Programme de la chaîne** dans le lecteur. Une heure en arrière,
douze en avant. **Focus à l'arrivée : le programme en cours**, sinon le prochain.

| Depuis | UP | DOWN | LEFT / RIGHT | OK | BACK |
|---|---|---|---|---|---|
| Programme | programme au-dessus | programme en dessous | — (gardés) | en cours : **regarde la chaîne** (dans le lecteur : revient à l'image) ; autre : **ouvre la fiche** | ferme ; le focus revient sur la chaîne d'où Menu a été pressé |

La fiche s'ouvre par-dessus le panneau ; la fermer rend le focus au programme qu'on
avait. Une chaîne sans programme le dit (« Cette chaîne n'annonce pas ses
programmes. ») ; un cache vide attend la réponse du serveur avant de le dire.

---

## Groupes de favoris (`LumoTvFavoriteGroupSheet`) — couche modale

Livrée par `S4-07`. Ouverte par un **appui long sur `OK`** depuis une carte de la
grille, et c'est la seule surface de ce document qui se superpose à une autre.

**Focus à l'arrivée : la première ligne.** Toute surface doit en avoir une, sinon
`BACK` devient la seule touche qui fait quelque chose — c'est la règle 1 de ce
document, et une couche modale n'y échappe pas.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | BACK |
|---|---|---|---|---|---|---|
| Ligne de groupe, 1re | — (bord haut) | groupe suivant | — | — | ajoute ou retire | ferme, sans rien changer |
| Ligne de groupe, autre | groupe précédent | groupe suivant / — (bord bas) | — | — | ajoute ou retire | ferme, sans rien changer |

**Trois décisions qui se voient à la télécommande et nulle part ailleurs :**

- **`LEFT` et `RIGHT` ne font rien, exprès.** Il n'y a rien à côté de cette liste,
  et un focus qui s'échapperait latéralement atterrirait sur la grille *pendant*
  que la feuille est ouverte — deux couches actives, et l'utilisateur ne saurait
  plus laquelle reçoit ses touches.
- **Pas de bouclage aux extrémités.** Une liste qui reboucle n'a pas de fin, et
  personne ne peut savoir qu'il a tout vu.
- **La case n'est pas une seconde cible.** `OK` sur la ligne bascule le groupe. Une
  case à cocher focalisable doublerait la longueur du parcours dans une liste dont
  on cherche à sortir.

**Le geste qui l'ouvre, et pourquoi ce geste-là.** `OK` court lance la chaîne —
c'est US-10 et ça ne bouge pas. Un second bouton dessiné sur chaque carte donnerait
**deux cibles de focus par carte** dans une grille qui en compte des centaines : le
parcours horizontal doublerait de longueur pour une action qu'on fait une fois par
chaîne dans une vie. Le cœur affiché sur une carte favorite est un **état dessiné**,
jamais focalisable.

---

## Films (`VodTvScreen`) — la grille d'affiches

Livrée par `S5-09`, **refaite en S20-01** sur le prototype (`tv/vod.js`) : une grille
de **7 colonnes** d'affiches (98 × 147 dp) au lieu d'une rangée unique, et la bande
de puces remplacée par **une pastille de catégorie** dans l'en-tête. **Toujours
présente dans le rail**, que la source propose des films ou non.

> **Cette section disait le contraire.** L'entrée était conditionnelle, au nom d'un
> argument qui reste vrai : une entrée de rail est un arrêt obligatoire en
> descendant, donc une porte sur une pièce vide coûte un appui à chaque spectateur,
> à chaque trajet. Un usage réel a montré que ce coût est le plus petit des deux —
> le propriétaire d'un panel de cent quarante et un mille films ne les a pas trouvés
> et a conclu que la fonction n'existait pas. **Sur une télévision il n'y a nulle
> part ailleurs où aller vérifier** : pas de second écran, pas de barre d'adresse.
> Une source sans films ouvre sur une grille qui le dit, ce qui est un appui dépensé
> pour une réponse plutôt que pour rien.

**Focus à l'arrivée : la première affiche — sauf au retour de la fiche, où c'est le
film qu'on regardait.** La grille défile pour que ce film soit sur la deuxième
rangée visible, et la demande de focus est répétée jusqu'à ce que ce soit bien lui
qui l'ait : à l'arrivée, la première affiche le prend avant que la bonne soit posée.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | MENU |
|---|---|---|---|---|---|---|
| Affiche, 1re colonne | rangée du dessus, sinon **pastille** | rangée du dessous | **rail** | affiche suivante | ouvre la **fiche** | panneau **Options** |
| Affiche, ailleurs | rangée du dessus, sinon **pastille** | rangée du dessous | affiche précédente | affiche suivante | ouvre la **fiche** | panneau **Options** |
| Pastille de catégorie | — (bord haut) | affiche qui avait le focus | **rail** | — | panneau **Catégorie** | — |

`BACK` depuis la grille revient aux chaînes, qui sont la destination de départ.

**Deux panneaux à droite, et ce sont des couches.** Ils prennent le focus en
s'ouvrant (sur l'option cochée, ou sur « ▶ Ouvrir la fiche ») et gardent ◀ ▶ :
on n'en sort que par `BACK`, qui ferme le panneau et rend le focus à l'affiche ou à
la pastille d'où il était parti.

- **Catégorie** : **Toutes les catégories · [Reprendre] · [catégories de la
  source]**, chacune avec son nombre en mono et un ✓ sur celle qui est choisie.
  « Reprendre » n'y est que s'il contient quelque chose (`S5-11`). Choisir ferme le
  panneau, remet la grille en tête et le focus sur la pastille. **Le choix reste**
  quand on quitte l'écran et revient (il vit dans le `ViewModel`).
- **Options** (Menu sur une affiche) : « ▶ Ouvrir la fiche », puis « + Ajouter à
  ma liste » ou « − Retirer de ma liste ». Pendant la requête l'entrée reste
  focalisable mais ne répond pas : une entrée qui perd le focus le jette au rail.

**Pas de tri** (S20-00, story US-029) : la grille garde l'ordre de la source.

**Pas de `canFocus = false` derrière un panneau.** C'était la première idée, et elle
faisait perdre le focus à l'élément qui l'avait (la pastille), qui le rendait à une
affiche avant que le panneau puisse le prendre : `DOWN` + `OK` ouvrait alors la
fiche du film derrière. Le panneau prend le focus lui-même, et redemande tant que
ce n'est pas lui qui l'a — l'élément qui avait le focus peut disparaître
pendant que le panneau s'ouvre, et emporter une première demande.

**`OK` ouvre la fiche, il ne lance pas le film.** C'est le seul endroit où cet écran
s'écarte de la grille des chaînes, et c'est ce qu'est un film : une chaîne se lance,
un film se **choisit**, et choisir demande une année, une durée et un synopsis
qu'aucune carte n'a la place de porter.

**Pas d'appui long.** La grille des chaînes s'en sert pour classer un favori ; un
film n'a pas de favori en v1, et le Menu porte déjà Ma liste.

**Sept colonnes, et ce n'est plus l'arithmétique de S5-09.** La rangée unique
venait d'une règle de lisibilité à trois mètres ; le prototype montre que 98 dp
d'affiche se lisent, parce que le titre et la méta du film sous le focus sont
écrits en clair dans l'en-tête (15 sp et 11 sp) et que l'affiche n'a plus à porter
seule la reconnaissance.

**Une carte de remplacement n'est pas focalisable**, comme dans la grille des
chaînes : Paging dessine les fenêtres non chargées à la bonne taille pour que la
grille garde sa forme, et une carte sans film derrière serait un cul-de-sac qui
apparaît et disparaît au défilement.

---

## Fiche d'un film (`VodDetailTvScreen`)

Livrée par `S5-09`, **refaite en S20-02** sur le prototype (`tv/vod.js`,
`sheetHtml`) : une fiche **plein écran** qui couvre le rail, comme la couche
`.is-sheet` du prototype. L'aide des touches reste dessinée par-dessus ; l'horloge
et le rail reviennent avec `BACK`.

**Focus à l'arrivée : le bouton principal**, qui dit ce qu'il fera — *Regarder*,
*Reprendre à 52:00* ou *Revoir*. `OK OK` depuis la grille lance donc le film.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | BACK |
|---|---|---|---|---|---|---|
| Bouton de la rangée d'actions | — (bord haut) | rangée **Dans le même genre** | bouton précédent, sinon — | bouton suivant, sinon — | valide | **grille, sur ce film** |
| Affiche de *Dans le même genre* | rangée d'actions | — (bord bas) | affiche précédente | affiche suivante | **fiche de ce film**, par-dessus | **grille, sur ce film** |

**La rangée d'actions** : le bouton principal ; *Recommencer* à côté quand il y a une
position (`S5-11` : reprendre est proposé, jamais imposé) ; *+ Ma liste* ou *✓ Dans
ma liste*, avec *Réessayer* quand la dernière modification n'a pas été confirmée ;
*✓ Marquer comme vu*, **seulement quand la durée est connue** et que le film n'est
pas déjà vu. Marquer comme vu enregistre une position à la fin par `PUT
/me/progress` ; il n'y a pas de retour en arrière (pas de « non vu » en 0.5.0,
S20-00). Le bouton disparaît, la ligne de progression dit *Vu* et le focus revient
sur le bouton principal, devenu *Revoir*. Un bouton occupé reste focalisable et
ignore les appuis : un bouton qui perdrait son focus le jetterait ailleurs.

**`DOWN` remonte la fiche.** Quand le focus descend dans *Dans le même genre*, le
haut de la fiche glisse de 150 dp vers le haut et passe à 35 % d'opacité
(`.sheet-page.is-low`). La rangée porte les films de la même catégorie de la source
(le « genre » est la catégorie, S20-00), quatorze au plus, le film lui-même exclu.
`OK` ouvre la fiche de ce film par-dessus ; `BACK` revient à la première.

**Le focus se déplace quand l'offre change.** La position vient du serveur un
instant après le premier rendu, et *Marquer comme vu* retire un bouton : la demande
de focus sur le bouton principal est refaite à chaque fois, et répétée tant qu'elle
n'a pas abouti.

**`BACK` revient sur le film qu'on regardait dans la grille**, pas en tête (US-10).
La fiche écrit son `filmId` dans le `SavedStateHandle` de l'entrée du dessous avant
de dépiler ; la grille le lit, y place le focus et l'efface.

**Le synopsis est plafonné à trois lignes** (`-webkit-line-clamp: 3`), comme dans le
prototype : un bloc défilant serait une seconde zone de focus dont le seul rôle est
de faire défiler du texte. Le synopsis complet est sur le téléphone.

**Pas de langues audio ni de sous-titres** : le contrat ne les donne pas avant la
lecture (S20-00), et le lecteur les propose.

---

## Lecteur de film (`VodPlayerTvScreen`) — barre de contrôle depuis S20-04

Livré par `S5-09`, refait en S20-04 sur le prototype (`.vplayer` de
`prototypes/tv/vod.js`). La barre est `TvVodControls` (`core:player`), **la même pour
le film et l'épisode**. En haut, le type (« FILM ») et le titre. En bas, la barre de
progression, la position, « Fin à 19:40 » et le temps restant. Dessous, trois boutons :
*Lecture/Pause*, *Audio et sous-titres*, *Depuis le début*.

**La barre s'ouvre avec le lecteur**, puis part après **cinq secondes de lecture** sans
touche. Elle ne part **jamais en pause** : une image en pause, c'est quelqu'un qui
s'est arrêté pour regarder la barre. Une pause arrivée d'ailleurs (touche média,
retour au premier plan) la rouvre.

**Focus à l'arrivée : la surface vidéo.** Trois arrêts ensuite :

| Depuis | UP | DOWN | LEFT / RIGHT | OK | BACK |
|---|---|---|---|---|---|
| La surface (barre cachée ou non) | ouvre la barre, focus sur la progression | idem | ouvre la barre **et** recule / avance | lecture ↔ pause, ouvre la barre sur la progression | barre visible : la cache ; sinon retour à la fiche |
| Barre de progression | — | bouton *Lecture/Pause* | recule / avance | lecture ↔ pause | cache la barre, focus sur la surface |
| Boutons | barre de progression | — | bouton voisin | l'action du bouton | cache la barre, focus sur la surface |
| Bouton *Réessayer* (échec) | — (seule cible) | — | — | relance la lecture | retour à la fiche |

**Partout :** les **touches média** (lecture/pause, lecture, pause) mettent en lecture ou
en pause, où que soit le focus. **Menu** ouvre le panneau *Audio, sous-titres et
qualité* ; à la fermeture, le focus revient sur la barre de progression. L'ancien `UP`
vers l'audio disparaît : `UP` sert maintenant à naviguer dans la barre.

**Le pas grandit quand on réappuie.** Un appui déplace de 10 s. Quand les appuis se
suivent à moins de 0,7 s, le pas passe à 30 s, 1 min, 2 min puis 5 min. Le pas
s'affiche au-dessus du curseur (« +30 s »). Les appuis rapides s'additionnent depuis la
**dernière cible**, pas depuis la position que donne le lecteur : celle-ci est en
retard pendant qu'on garde la touche enfoncée. Testé dans `TvSeekAccumulatorTest`.

**Lecture ou pause fait apparaître ▶ ou ❚❚** dans un disque au centre de l'image,
pendant 0,7 s.

**Les touches sont interceptées en `onPreviewKeyEvent` sur la surface**, sinon Compose
en ferait une recherche de focus et ne trouverait rien sur une image plein écran.
L'interception ne vaut que quand le focus est **sur la surface elle-même**. Sur la
barre et les boutons, les touches suivent leur chemin normal. L'interception est
coupée pendant un échec, le dialogue « source supprimée » et le panneau des pistes.

**Quand le serveur refuse de se déplacer** (pas de requêtes `Range`), la barre est
grisée et la phrase s'affiche dessous. *Depuis le début* est désactivé, car c'est aussi
un déplacement. Un contrôle désactivé reste focalisable.

**Pas de question « Reprendre ? » dans le lecteur :** la fiche l'a déjà posée, et la
route porte la réponse (`resumeFromMs`).

**Ce qui ne se vérifie qu'à la télécommande :** le pas qui grandit quand on garde la
touche enfoncée, et la phrase « déplacement refusé » au premier appui sur un serveur
sans `Range`.

---

## Séries (`SeriesTvScreen`) — la grille d'affiches

Livrée par `S6-06`, refaite en S20-01. **C'est la grille des films, sans une ligne
de différence de forme**, et cette section existe pour le dire plutôt que pour la
redécrire : même grille de 7 colonnes, même pastille de catégorie, mêmes panneaux
Catégorie et Options (« ▶ Ouvrir la fiche », Ma liste), même arrivée sur la
première affiche et même retour sur la série qu'on regardait. La méta sous le focus
n'a pas de durée (une série n'en a pas).

| Depuis | UP | DOWN | LEFT | RIGHT | OK | MENU |
|---|---|---|---|---|---|---|
| Affiche, 1re colonne | rangée du dessus, sinon **pastille** | rangée du dessous | **rail** | affiche suivante | ouvre la **fiche** | panneau **Options** |
| Affiche, ailleurs | rangée du dessus, sinon **pastille** | rangée du dessous | affiche précédente | affiche suivante | ouvre la **fiche** | panneau **Options** |
| Pastille de catégorie | — (bord haut) | affiche qui avait le focus | **rail** | — | panneau **Catégorie** | — |

`BACK` revient aux chaînes, destination de départ ; dans un panneau, il le ferme.

**Ce que le panneau Catégorie porte, et ce qu'il ne porte pas.**

- **« Reprendre »** depuis `S6-08`, en deuxième position et seulement s'il contient
  quelque chose : **Toutes les catégories · [Reprendre] · [catégories de la
  source]**, comme les films. `OK` sur une de ces affiches ouvre la série, où le
  focus tombe sur l'épisode à reprendre.
- **Pas de recherche.** Le téléphone a un champ parce qu'il a un clavier ; une
  télévision a une D-pad, et un clavier à l'écran est le problème de
  `feature:search`, pas une seconde solution construite ici.

**Une grille vide dit de quelle sorte de vide il s'agit** — et ici plus qu'ailleurs,
parce qu'un spectateur devant sa télévision n'a pas de second écran pour aller
vérifier. Une playlist M3U **ne peut pas** porter de séries (`adr/0010`) ; un panel
Xtream qui n'en propose pas n'en propose simplement pas. Deux phrases distinctes,
parce que ce sont deux faits distincts.

---

## Fiche d'une série (`SeriesDetailTvScreen`) — trois arrêts verticaux

Livrée par `S6-06` (le premier écran à deux zones de focus), **refaite en S20-03**
sur le prototype (`tv/vod.js`, `sheetHtml` côté série, `epCards`, `episodeOptions`) :
plein écran comme la fiche d'un film, le rail couvert, l'aide des touches dessinée
par-dessus.

**Focus à l'arrivée : le bouton principal**, qui nomme son épisode — celui en cours,
sinon le suivant du dernier vu (`seriesSheetPlayOf`) : *Reprendre S1 · É2*, *Lire
S2 · É1*, *Commencer S1 · É1*, *Revoir depuis S1 · É1*. `OK OK` depuis la grille
lance donc le bon épisode. Le prototype fait le même choix ; `S6-06` posait le focus
sur un épisode parce que la fiche n'avait pas encore de bouton principal.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | Menu | BACK |
|---|---|---|---|---|---|---|---|
| Bouton de la rangée d'actions | — (bord haut) | **onglet de la saison ouverte**, sinon l'épisode à regarder | bouton précédent | bouton suivant | valide | — | grille, sur cette série |
| Onglet de saison | **premier bouton** | **épisode à regarder** de cette saison | onglet précédent | onglet suivant | ouvre la saison | — | grille, sur cette série |
| Carte d'épisode | onglet de la saison ouverte, sinon le premier bouton | — (bord bas) | carte précédente | carte suivante | **lit l'épisode** là où il en était, sinon du début | **options de l'épisode** | grille, sur cette série |
| Option de l'épisode | option précédente | option suivante | — | — | valide et ferme | — | ferme, **le focus revient sur la carte** |

**Les déplacements verticaux sont écrits, pas laissés à la recherche géométrique.**
Les onglets ne forment **pas** un groupe de focus : comme groupe, ils rendaient le
focus à la dernière carte visitée au lieu de le prendre (vu sur l'émulateur), et
`DOWN` depuis les boutons sautait la rangée d'onglets.

**La rangée suit l'onglet qui a le focus**, 200 ms après (le `selectSeason` du
prototype), pour que traverser dix saisons ne redessine pas dix rangées. `OK` sur un
onglet ouvre la saison sans attendre.

**La fiche s'ouvre sur la saison de l'épisode à regarder**, et la rangée est entrée
sur lui (`is-next`), pas sur le premier de la saison. Dans une autre saison, choisie à
la main, l'entrée est son premier épisode. Quand le focus quitte la rangée, elle
revient sur l'épisode d'entrée, pour que le `DOWN` suivant le trouve dessiné.

**Les onglets disparaissent sous deux saisons** : un onglet seul est un appui dépensé
pour rien. `DOWN` depuis les boutons va alors droit à l'épisode.

**Les options d'un épisode** (`Menu`, panneau de droite) : *Reprendre à 12:00* ou
*Lecture* ; *Lire depuis le début* quand il y a une position ; *Marquer comme vu* et
*Marquer la saison N comme vue*, **seulement pour les épisodes dont la durée est
connue** et qui ne sont pas déjà vus (S20-00 ; pas de « non vu » en 0.5.0). Marquer
enregistre une position à la fin par `PUT /me/progress`, épisode par épisode dans
l'ordre de la saison. La saison affichée ne bouge pas, même quand le bouton principal
passe à la saison suivante ; le focus revient sur la carte d'où le menu est parti.

**`DOWN` remonte la fiche**, comme sur celle d'un film : le haut glisse de 150 dp et
passe à 35 %. Le résumé de l'épisode focalisé s'écrit sous la rangée.

**L'écran n'est jamais vide pendant que l'arbre charge** : titre et informations
viennent de la liste, le bouton principal dit « Chargement de la série… » et attend.
Arbre indisponible : *Réessayer* prend la place du bouton principal et le focus.

---

## Lecteur d'épisode (`EpisodePlayerTvScreen`) — barre de contrôle depuis S20-04

Livré par `S6-06`. C'est le lecteur de film avec **une chose en plus**, et cette
chose est ce qui fait d'une application une application de séries. La barre est la
même (`TvVodControls`, tableau du lecteur de film). En haut, la série et le numéro
(« LES FALAISES · S1 · É2 ») au-dessus du titre de l'épisode.

**Focus à l'arrivée : la surface vidéo** — sauf quand la carte « Épisode suivant » est
là, et alors c'est son bouton.

| Depuis | UP/DOWN | LEFT | RIGHT | OK | BACK |
|---|---|---|---|---|---|
| Surface, barre, boutons | comme le lecteur de film | | | | |
| Bouton *▶ Lire maintenant* de la carte | — (seule cible) | — | — | **lance l'épisode suivant** | retour à la fiche |
| Bouton *Réessayer* (échec) | — (seule cible) | — | — | relance la lecture | retour à la fiche |

**La carte, comme le prototype (`.vp-next`)** : un fond sombre en bas à droite, avec
l'affiche **de la série** (un épisode n'a pas d'image, S20-00). Dessus, « Épisode
suivant · dans 8 s » avec le nombre en cyan, puis « S1 · É3 · titre » et « Reprise à
12:04 » si l'épisode était commencé. Enfin le bouton *▶ Lire maintenant*. Quand elle
apparaît, la barre se cache sans reprendre le focus. Le « Voir le générique » du
prototype n'est pas dessiné : la carte arrive quand le fichier est fini, il n'y a plus
de générique à voir.

**La fin d'un épisode se voit enfin (S20-04).** ExoPlayer annonce la fin, puis « ne joue
plus » ; le second appel écrasait la fin en « pause » avant que l'écran la lise
(`afterIsPlaying` dans `core:player`). Sans cette correction, ni la carte ni le retour à
la fiche après le dernier épisode ne se produisaient.

**« Épisode suivant », et le comportement par défaut est tout l'enjeu.** À la fin
d'un épisode une carte propose le suivant et **décompte dix secondes**. `OK` le lance
tout de suite, `BACK` revient à la fiche.

**Le décompte s'arrête au premier appui, et la carte reste.** Quelqu'un qui appuie
sur une touche est quelqu'un qui regarde — il a pris la télécommande *parce que* le
générique a commencé — et lancer un épisode sous son doigt est le genre de chose
qu'on ne pardonne pas. Ce qu'il perd est la partie automatique ; la proposition est
toujours là et `OK` la prend.

**N'importe quelle touche**, pas seulement les quatre que cet écran utilise. Le
décompte est annulé en `onPreviewKeyEvent`, avant tout le reste : une touche que
l'écran ignore reste une main sur la télécommande.

**La carte prend le focus quand elle apparaît et le rend quand elle part.** C'est la
moitié qu'une carte de focus existe pour attraper : une carte qui s'en irait avec le
focus dessus laisserait un écran où `OK` ne fait rien.

**Avancer ne navigue pas.** L'épisode est remplacé dans cet écran, donc six épisodes
enchaînés laissent **une** entrée de pile et `BACK` est à un appui de la fiche au
lieu de six. L'enchaînement d'une saison à la suivante et l'arrêt à la fin d'une
série sont dans `EpisodePlayerViewModel`, partagés avec le téléphone, et la règle
elle-même est testée dans `core:data`.

**Le dernier épisode d'une série ne propose rien et revient à la fiche.** Une image
figée sur la dernière image d'une série est, à trois mètres, une application qui a
cessé de répondre.

**Pas de bouton *Annuler* sur la carte**, contrairement au téléphone : `BACK` est une
touche physique qui revient déjà à la fiche, et en dessiner un serait une cible que
ce tableau devrait décrire comme le chemin long vers un appui. Le téléphone en a un
parce que son geste de retour quitte le lecteur entièrement.

**Dix secondes ici, cinq sur le téléphone.** Une télécommande peut être sur
l'accoudoir ou sous un coussin ; un téléphone est déjà dans la main. C'est la seule
différence entre les deux surfaces.

**Ce qui ne se vérifie qu'à la télécommande, sur cet écran :** que le décompte
s'arrête au premier appui **quelle que soit la touche**, et qu'après cet appui la
carte est toujours là avec `OK` qui fonctionne.

---

## Recherche (`SearchTvScreen`) — clavier à l'écran depuis S21-01

Deux colonnes, comme le prototype (`tv/lib.js`). Le champ n'est pas focalisable :
c'est un affichage, le clavier est la saisie.

| Élément | `UP` | `DOWN` | `LEFT` | `RIGHT` | `OK` | `BACK` |
|---|---|---|---|---|---|---|
| Touche du clavier | touche au-dessus | touche en dessous, puis Dicter / Tout effacer | touche à gauche ; 1re colonne : rail | touche à droite ; **dernière colonne : résultats** | tape la lettre (Espace, ⌫) | ouvre le rail |
| Dicter, Tout effacer | ⌫ / dernière rangée | — | voisin | voisin, puis résultats | dictée ; vide la saisie | ouvre le rail |
| Pastille de filtre | — | résultats | pastille voisine ; la 1re : clavier | pastille voisine | filtre | **dernière touche utilisée** |
| Carte de résultat, « Tout voir » | rangée au-dessus, puis filtres | rangée en dessous | carte voisine ; la 1re : clavier | carte voisine, puis « Tout voir » | ouvre (chaîne : lecture ; film, série : fiche) ; « Tout voir » ouvre le filtre | **dernière touche utilisée** |
| Recherche récente | filtres | — | clavier | pastille voisine | relance la recherche | **dernière touche utilisée** |

- **Arrivée sur `a`**, une fois ; une réponse qui arrive ne déplace jamais le focus.
- Un clavier physique tape aussi, tant que le focus est dans la colonne de gauche.
- **Ouvrir un résultat retient la recherche** (minuscules, deux caractères au moins,
  six au plus, par compte et par source, sur l'appareil seulement).
- **Retour d'une fiche ou d'un lecteur : le focus revient sur la carte quittée.**
  La restauration n'a lieu qu'au retour : la carte est retenue au moment du clic,
  écran encore affiché, et une restauration immédiate la consommerait.
- Une recherche récente et « Tout voir » disparaissent dès qu'on les valide : le focus
  passe à la pastille du filtre (Tout pour une recherche récente), qui reste.
- Hors ligne, les filtres viennent du cache : un type absent du cache de la source
  n'a pas de pastille (`BUG-S10-05-02`, corrigé en S21-01).

## Mes sources (`SourceTvScreen`) — S8-05

Remplace la carte unique d'avant : la TV **choisit** et **actualise** ses sources,
et renvoie au téléphone ou à lumo.tv pour ajouter, renommer, supprimer ou régler
l'actualisation automatique (US-024). Ce guidage ne parle pas d'activation : gérer
une source et appairer un téléviseur sont deux choses.

Les **boutons** sont les cibles, jamais les cartes : une carte focalisable qui
contient deux boutons donnerait trois arrêts pour deux actions. Focus à l'arrivée :
*Actualiser* de la source active ; sans choix encore fait, le premier bouton de la
première source ; sans source, *Vérifier maintenant* ; indisponible, *Réessayer*.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | BACK |
|---|---|---|---|---|---|---|
| *Utiliser cette source* (source non active) | bouton de la source précédente, ou bord | bouton de la source suivante, ou bord | **rail** si ouvert depuis le rail, sinon bord | *Actualiser* de la même source | rend la source active ; **le focus passe sur *Actualiser* de cette source** | Réglages si empilé depuis Réglages, sinon accueil |
| *Actualiser* / *Réessayer* | idem | idem | *Utiliser cette source* s'il existe, sinon rail ou bord | bord | lance l'actualisation ; `409` = déjà en cours ; `429` = phrase d'attente sous les boutons, avec le délai du serveur | idem |
| *Actualisation en cours…* | idem | idem | idem | bord | rien — **reste focalisable** : une seule source en cours d'actualisation n'est pas un cul-de-sac | idem |
| Bloc « Ajouter, renommer ou supprimer » | texte, pas un arrêt | | | | | |
| *Vérifier maintenant* / *Réessayer* (aucune source, indisponible) | bord | bord | **rail** | bord | relit la liste | idem |

### Écrans de message (`LumoTvStateMessage`, S21-04)

« Il ne manque qu'une source » est le même écran partout. Sur Accueil et Mes sources, le
bouton prend le focus à l'arrivée ; sur Direct, Films et Séries le focus reste dans le
rail et `RIGHT` l'atteint. Le rail **ouvert** recouvre le premier bouton : l'entrée par
`RIGHT` est donc dirigée vers le bouton principal, sinon la recherche de focus prend le
second.

### Ce que S8-05 ajoute aux grilles et aux lecteurs

- **Grilles (Chaînes, Films, Séries)** — le bandeau de source est un texte pendant
  une actualisation. Après un échec il porte un bouton *Mes sources* : `UP` depuis la
  bande de catégories l'atteint, `DOWN` y revient, `LEFT` va au rail, `OK` empile Mes
  sources (`BACK` revient à la grille). L'état de première importation a le même
  bouton comme seule cible. « Cette section n'a pas pu être chargée » a *Réessayer* :
  `UP` rejoint la bande sur Films et Séries ; sur Chaînes c'est la seule cible.
- **Panneaux d'échec des trois lecteurs** — « Identifiants refusés » : *Mes sources*
  est la seule cible ; `OK` quitte le lecteur et ouvre Mes sources. Pas de *Chaîne
  suivante* dans ce cas : elle serait refusée pour la même raison.

### Source supprimée pendant une lecture — couche modale sur les trois lecteurs

Une fenêtre de dialogue qui tient le focus, comme le sélecteur de source. La lecture
est **déjà arrêtée** quand elle s'ouvre, et seul un `404 SOURCE_NOT_FOUND` l'ouvre :
une panne de réseau ne prouve rien (C4, P6).

| Depuis | Directions | OK | BACK |
|---|---|---|---|
| *Continuer* (seule cible, focus à l'arrivée) | — | résout la source active puis quitte le lecteur : une source restante → elle, plusieurs → le sélecteur, aucune → Source. Aucun autre contenu n'est lancé | identique à OK |

À vérifier à la télécommande en S8-07 : arrivée du focus et passage *Utiliser* →
*Actualiser*, hauteur du bandeau compact au-dessus des grilles, et prise du focus par
le dialogue au-dessus de chaque lecteur.

---

## Réglages (`SettingsTvScreen`) — S8-06, refait en S21-03

Les sections à gauche — **Compte et appareils · Mes sources · Lecture · Application ·
Aide et informations** — et leur contenu à droite. Focus à l'arrivée : l'entrée de la
section ouverte, *Compte et appareils* la première fois. Une section s'ouvre dès que
son entrée est focalisée ; `OK` n'a rien à ajouter.

| Depuis | UP | DOWN | LEFT | RIGHT | OK | BACK |
|---|---|---|---|---|---|---|
| Entrée de section | entrée précédente, ou bord | entrée suivante, ou bord | **rail** | **première ligne** du contenu, quelle que soit la hauteur de l'entrée | — | rail |
| Ligne du contenu | ligne précédente, ou bord | ligne suivante, ou bord | **l'entrée de la section ouverte** | bord | voir dessous | l'entrée de la section ouverte |
| Panneau de choix (langue, taille) | choix précédent, ou bord | choix suivant, ou bord | bloqué | bloqué | retient le choix et ferme, focus rendu à la ligne | ferme, focus rendu à la ligne |
| Dialogue avec code QR | — | — | — | — | *Terminé* : ferme, focus rendu à la ligne | ferme |
| Confirmation (déconnexion, suppression du compte) | — | — | — | — | focus à l'arrivée sur *Annuler* | annule |

`OK` sur une ligne :

- un interrupteur change de valeur sur place ; couper les sous-titres retire leur langue
  et leur taille, le focus reste sur l'interrupteur ;
- un réglage à plusieurs valeurs ouvre le panneau de choix, sur la valeur actuelle ;
- une source empile Mes sources (`BACK` revient aux Réglages) ;
- un autre appareil, *Ajouter une source*, *Renommer…* et les lignes d'aide montrent un
  code QR : ces gestes se font sur le téléphone ou lumo-tv.com.

- `LEFT` va à l'entrée de **sa** section, pas à celle qui est à la même hauteur : passer
  sur une autre entrée l'ouvrirait.
- « Ce téléviseur », la version, la qualité vidéo et la note sur les contenus sont du
  texte, pas des arrêts.

Après la déconnexion, `BACK` ne doit pas ramener dans un compte qui n'existe plus.

---

## Lecteur de chaîne (`PlayerTvScreen`) — refait en S19-04

**Focus à l'arrivée : la surface vidéo elle-même, et rien d'autre à focaliser.**

La surface est `focusable()` bien qu'elle ne soit pas un contrôle : elle donne à la
télécommande un endroit où être. Depuis S19-04 le lecteur suit le prototype
(`tv/live.js`, « Lecteur direct ») : **les touches agissent sur l'image**, la barre
d'information n'a plus de boutons. Les pastilles Pause, Sous-titres, Qualité et Guide
sont parties — les trois dernières étaient des maquettes (`[mock]`).

| Depuis | UP / DOWN | LEFT | RIGHT / OK | 0-9 | Menu | BACK |
|---|---|---|---|---|---|---|
| L'image | **chaîne précédente / suivante** (▲ = numéro inférieur), en boucle | **liste des chaînes** | affiche ou masque la barre | numéro de chaîne | **options de lecture** | **quitte le lecteur** |
| Options de lecture (couche) | entrée au-dessus / en dessous | — | OK : *Audio, sous-titres et qualité* ou *Programme de la chaîne* | — | — | ferme |
| Liste des chaînes (couche) | chaîne au-dessus / en dessous | — | ▶ ferme ; OK **change de chaîne** et ferme | — | — | ferme sans rien changer |
| Panneau d'échec | **change de chaîne** | bouton précédent | bouton suivant ; OK l'active | numéro de chaîne | — | quitte le lecteur |

**▲ ▼ suivent l'ordre de la source**, celui de « Toutes les chaînes » : le lecteur ne
sait pas de quelle catégorie on vient. La barre nomme la nouvelle chaîne tout de suite ;
le flux n'est demandé qu'une fois les appuis arrêtés (**0,65 s**) — dix chaînes
traversées ne sont pas dix flux ouverts chez le fournisseur ni dix « Récentes ».

**La liste (◀)** s'ouvre sur la chaîne en cours, marquée d'un bord cyan ; la vidéo
continue derrière. Chaque ligne : numéro, logo, nom, programme en cours.

**Le numéro** : trois chiffres, ou 1,5 s après le dernier, en haut à droite ; un
numéro absent le dit (« Aucune chaîne 999 »). C'est le numéro du fournisseur, pas la
position dans la liste.

**La barre** paraît 5 s à l'ouverture, 4 s après un changement de chaîne, 6 s sur OK.
**Menu** ouvre « Options de lecture » (S19-05) : *Audio, sous-titres et qualité* quand
le flux offre un choix, sinon une phrase qui le dit, et *Programme de la chaîne*.
La touche lecture/pause de la télécommande met en pause (« En pause » dans la barre) ;
ce n'est pas du différé.

**Échec** : *Réessayer* seulement quand un nouvel essai peut réussir (jamais pour un
flux remplacé par une page web, S16B-10), *Chaîne suivante*, *Quitter le lecteur* ; le
focus va sur le premier. ▲ ▼ et les chiffres changent de chaîne sans quitter.

**`BACK` quitte le lecteur directement**, comme dans le prototype (la barre ne
s'intercale plus), et ramène la liste sur la chaîne qu'on regardait (US-10) — celle
d'après le zapping. Le lecteur écrit son `channelId` dans le `SavedStateHandle` de
l'entrée du dessous avant de dépiler.

Le rail et les touches de la coquille sont masqués sur cette destination.

---

## Comment on vérifie

À la télécommande, sur un appareil réel. C'est la Definition of Done du sprint et
elle ne s'allège pas : **une souris produit du survol, pas du focus**, et le survol
masque exactement les défauts que ce document existe pour éviter.

Le filet de sécurité sur émulateur, qui ne remplace rien :

```bash
adb shell input keyevent 19  # UP
adb shell input keyevent 20  # DOWN
adb shell input keyevent 21  # LEFT
adb shell input keyevent 22  # RIGHT
adb shell input keyevent 23  # OK
```
