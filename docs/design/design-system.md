# Design system — direction « Spectre »

Source des valeurs : `lumo-tokens.json` (projet Claude Design). **Aucune valeur
ne doit être redéfinie ailleurs** : les plateformes dérivent, elles ne
réinventent pas.

## Principe

Thème sombre par défaut — une application vidéo se regarde dans le noir. Les
surfaces sont **translucides et superposées**, jamais ombrées : l'élévation se
lit en opacité, pas en ombre portée. La couleur de marque est un dégradé
cyan → violet, réservé à trois usages (marque, focus, progression) et **jamais
utilisé en fond**.

Le thème clair existe, et seulement sur le web marketing.

## Couleur

| Token | Valeur | Usage |
|---|---|---|
| `bg` | `#0D0C12` | Fond application |
| `surface-1` | `rgba(255,255,255,0.05)` | Cartes, lignes de liste |
| `surface-2` | `rgba(255,255,255,0.09)` | Élément sélectionné, bouton secondaire |
| `surface-3` | `rgba(255,255,255,0.13)` | État pressé |
| `border` | `#26232F` | Séparateurs, contours de champs |
| `text-primary` | `#F2F0F7` | 17,1:1 sur `bg` — AAA |
| `text-secondary` | `#A29FB3` | 7,2:1 sur `bg` — AAA |
| `text-muted` | `#6D6980` | **Décoratif uniquement.** Jamais seul porteur d'information |
| `accent-cyan` | `#6EE7F0` | Focus, liens, état actif |
| `accent-violet` | `#A78BFA` | Second point du dégradé |
| `gradient-brand` | `linear-gradient(90deg,#6EE7F0,#A78BFA)` | Marque, focus, progression |
| `on-accent` | `#0D0C12` | Texte posé sur un accent |
| `danger` | `#FF7A8A` | Erreur |

**Thème clair — web marketing uniquement** : `bg #F7F6FA`, `surface-1 #FFFFFF`,
`text-primary #17141F`, `text-secondary #55516A`.

Le `text-muted` mérite son avertissement : sur la maquette W3 il porte
« 1 248 chaînes · vérifiée il y a 2 h ». C'est acceptable parce que la même
information est portée ailleurs (la pastille d'état) ; ce ne le serait pas si
c'était le seul indice.

## Espacement

Base 4. Échelle : `1`=4, `2`=8, `3`=12, `4`=16, `5`=24, `6`=32, `7`=48, `8`=64.

## Rayons

`sm`=8, `md`=14, `lg`=20, `pill`=999. Sur TV, ×1,5 — la distance de visionnage
aplatit la perception des courbes.

## Typographie

**Sora** (fallback `system-ui, sans-serif`) pour tout. **Space Mono** pour les
métadonnées techniques uniquement : débit, codec, horodatage, code
d'activation, compteurs.

| Rôle | Taille | Graisse | Interlignage | Approche |
|---|---|---|---|---|
| `display` | 32 | 600 | 1.1 | −0.02em |
| `title` | 20 | 600 | 1.2 | — |
| `body` | 15 | 300 | 1.5 | — |
| `detail` | 12 | 500 | 1.4 | +0.1em, capitales |

La graisse 300 en corps de texte est un choix, pas un oubli : c'est ce qui
distingue Lumo des lecteurs IPTV existants, tous en 400/500 serré.

## Mouvement

| Token | Valeur | Portée |
|---|---|---|
| `duration-fast` | 120 ms | focus, survol |
| `duration-base` | 260 ms | transitions de vue, rails |
| `duration-slow` | 420 ms | entrée du lecteur, overlays |
| `easing-standard` | `cubic-bezier(0.3,0.7,0,1)` | — |
| `easing-exit` | `cubic-bezier(0.4,0,1,1)` | — |

## Élévation et focus

Transparence superposée, jamais d'ombre portée. Le focus est un
**outline 2 px `accent-cyan`, offset 3 px**, posé sur `surface-2`.

**Sur la TV, le focus a deux formes, celles du prototype (S18-02).** Une
**carte** (affiche, tuile de chaîne) grandit à 1,08 et prend le contour cyan,
décalé de l'élément ; son image n'est jamais recouverte (`lumoTvFocus`). Un
**contrôle** — bouton, puce, onglet, entrée du menu, ligne de liste ou de
réglage — se remplit de la couleur du texte (`#F2F0F7`), son encre passe au
sombre (`#0D0C12`) et il grandit légèrement : 1,06 pour un bouton, 1,03 pour une
ligne, 1,015 pour une ligne pleine largeur (`lumoTvControlFocus`). Le cyan reste
à la sélection (« ceci est ouvert ») et au contour des cartes ; seul le bouton
principal d'un écran se remplit de cyan au focus. Durées et courbe :
`fast` 120 ms, `base` 260 ms, `cubic-bezier(.3, .7, 0, 1)` (`LumoMotion`).

**Le menu latéral de la TV se replie (S18-03).** Au repos : le logo et une colonne
d'icônes au trait (`LumoTvIcons`, dessinées pour Lumo, trait 1,8 sur une grille de
24), 100 dp de large, posée sur le bord gauche du contenu. Au focus, il s'ouvre à
260 dp par-dessus le contenu, les libellés apparaissent et le contenu passe à 45 %
d'opacité (`base`). La destination active est en encre cyan avec une barre de 2 dp
au dégradé de marque (`LumoBrush.BrandVertical`) ; c'est l'un des trois usages que
la charte autorise au dégradé.

**Aide des touches et horloge (S18-04).** En bas à droite de chaque écran de
navigation, une pastille sombre (encre à 88 %) liste les touches utiles et ce
qu'elles font : la touche sur une pastille cerclée, son effet en texte secondaire.
Elle suit l'élément sous le focus (`Modifier.tvKeyHints`) et retombe sur « OK
Ouvrir · Retour Revenir ». L'horloge, en haut à droite, est en chasse fixe 13 sp,
au format de l'appareil. Ni l'une ni l'autre ne prend le focus, et aucune ne
s'affiche sur un lecteur.

**Accueil avec zone d'aperçu (S18-05).** L'accueil TV s'ouvre sur une zone fixe
de 200 dp (`HomePreviewZone`) qui décrit la carte sous le focus : surtitre (type et
année, ou numéro de chaîne avec le badge « En direct »), titre en `displayMedium`,
une ligne (épisode, créneau), barre de progression dégradée et temps restant,
synopsis sur deux lignes quand la donnée l'a. L'affiche couvre les 70 % de droite,
recouverte d'un dégradé d'encre depuis la gauche et vers le bas. Les cartes
Continuer passent en paysage 16:9 (210 dp), l'affiche recadrée par `LumoPoster`
(`ratio`). Rien n'est inventé : une donnée absente est une ligne de moins.
Sous les rangées du compte, celles de la source : « En direct maintenant », « Films »,
« Séries » (affiches de 80 dp, tuile de fin). La carte de chaîne est `.card.channel`
du prototype (168 × 94 dp) : numéro en mono, nom, puis au pied le programme en cours
et sa barre ; sans guide, le pied est vide.

**Retour et « Quitter » (S18-06).** `BACK` à la racine d'une destination du rail
suit le prototype : contenu → rail sur la destination active → Accueil → dialogue
« Quitter Lumo ? » (`LumoTvConfirmDialog`, focus sur *Rester*). Chaque destination
l'appelle en tête (`TvTopLevelBackHandler`), pour que ses propres retours passent
avant ; la règle elle-même est une fonction pure de la coquille (`tvBack`).

**Direct en trois colonnes (S19-01).** Catégories (150 dp), liste (320 dp), aperçu
(le reste), en `LiveChannelsTv.kt`. Une catégorie (`.cat`, 31 dp) : ouverte en
cyan avec la barre de marque, nombre en mono. Une chaîne (`.ch`, 48 dp) : numéro en
mono, logo 30 dp — ou une pastille générée (initiales, teinte tirée du nom) quand
`logo_url` manque ou ne charge pas —, nom, ★ violet pour un favori, programme en
cours et sa barre, sinon « Pas de programme annoncé ». L'aperçu : cadre 16:9 (logo,
ou « Hors ligne : pas d'aperçu »), numéro · nom · catégorie · qualité, titre en
cours, créneau, barre et minutes restantes, résumé sur trois lignes, deux
programmes suivants. Hors ligne, les lignes passent à 45 % d'opacité. Les onglets
Chaînes / Guide / Depuis l'appareil prennent la pastille `.tab` du prototype.

**Aperçu vidéo (S19-02).** Le cadre 16:9 de l'aperçu montre la vidéo de la chaîne
sous le focus, son coupé, après 0,9 s : **une seule surface** pour tout le Direct,
posée sous le logo, qui s'efface (`LumoMotion.BaseMillis`) au premier rendu —
une surface par chaîne figeait la liste jusqu'à une seconde (essai du 19/12/2026). Étiquette « Aperçu » en haut
à gauche (8 sp, encre à 70 %), pour qu'une image muette ne passe pas pour une image
figée ; « Aperçu indisponible » quand le flux ne démarre pas.

**Lecteur direct (S19-04).** Barre en bas de l'image sur un dégradé d'encre : logo
60 dp, numéro en mono 13 sp, nom, ★ violet, étiquette « ● DIRECT » (`danger` à
16 %) ; titre 22 sp ; créneau en mono 10 sp autour d'une barre de marque de 380 dp ;
« Ensuite » 11 sp ; à droite les étiquettes en pastille fine (qualité, audio,
sous-titres, « En pause ») ; dessous les touches (9,5 sp). Liste des chaînes : 330 dp
sur un voile qui s'efface vers la droite, lignes de 42 dp (`#16141D` à 90 %), bord
cyan de 2 dp sur la chaîne en cours. Numéro tapé : mono 36 sp sur encre à 75 %, en
haut à droite. Échec : voile d'encre à 82 %, pastille « ! » `danger`, titre
« X ne répond pas » 17,5 sp, boutons en ligne.

**Fiche programme et programme de la chaîne (S19-05).** Fiche : dialogue de 520 dp
au centre (`#1A1822`, coins 15 dp) sur un voile d'encre à 60 % ; chaîne 12 sp en
`muted`, titre 17,5 sp, jour et créneau en mono 12 sp, description, note sur
`surface` (11 sp) pour ce que Lumo ne fait pas ; boutons en pastille, l'action en
`primary`. Programme de la chaîne et options de lecture : panneau à droite (390 dp et
320 dp, `#16141D`), titre 17,5 sp, lignes de 38 dp à coins de 10 dp — heure en mono
10 sp, titre 12 sp, « En cours » en cyan ; un programme passé à 55 %.

**Guide des programmes (S19-03).** Barre de pastilles (`.gday`, 27 dp, 10,5 sp) :
jours et « Maintenant » à gauche, le jour ouvert teinté de cyan à 12 % ; pastille de
catégorie « Toutes les chaînes ▾ » à droite, qui ouvre une couche « Catégorie »
(430 dp, ✓ cyan et nombre en mono). Zone d'information fixe (84 dp) : numéro · chaîne
· date en capitales, titre 17 sp, créneau en mono, durée, puis « En cours · reste … »
en cyan, « Dans … » ou « Déjà diffusé », résumé sur deux lignes. Grille : chaîne
170 dp (logo 24 dp, numéro en mono, nom), lignes de 36 dp espacées de 3 dp, heures
toutes les 30 min avec un filet ; case 7 dp, relevée (`SurfaceRaised`) quand le
programme est en cours, avec une barre de marque de 2 dp jusqu'à l'heure actuelle ;
un programme passé est atténué, un programme coupé par le bord gauche perd ses
coins gauches et garde son titre. **Ligne de l'heure** : 1,5 dp cyan et un point de
6,5 dp sur l'en-tête.

**Grilles Films et Séries (S20-01).** Composants `LumoTvPosterGrid.kt`. En-tête :
titre 22 sp, pastille de catégorie (27 dp, 10,5 sp, « ▾ », 180 dp au plus), statut
de la source, nombre de titres en mono 9,5 sp à droite (gardé hors de l'horloge).
Sous l'en-tête, le titre de l'affiche sous le focus (15 sp) et sa méta (11 sp :
année · durée · catégorie · ★ note). Grille de 7 colonnes, affiches 98 × 147 dp
espacées de 18 dp et 22 dp ; ✓ Ma liste en cercle de 17 dp en haut à droite, barre
de progression de 2,5 dp en dégradé de marque (4 % au moins). Panneaux à droite
(320 dp, `#16141D`, voile `#050408` à 60 %) : rappel 12 sp, titre 17,5 sp, lignes de
38 dp à coins de 10 dp, une entrée occupée à 45 % d'opacité.

**Ma bibliothèque (S21-02).** Onglets `LumoTvTabs.kt` : pastilles de 30 dp, 12 sp
Medium, espacées de 6 dp, compte en mono 9 sp ; ouvert = `surfaceRaised`, focus = fond
clair. Sous les onglets, une ligne de 27 dp (filtres 10,5 sp, note 10 sp). Ma liste
reprend la grille de Films, avec « Indisponible » en étiquette d'angle. Historique :
rangées titrées 14 sp, cartes En cours 210 × 118 dp, chaînes 150 × 84 dp, affiches de
la grille.

**Fiche film (S20-02).** Composants `LumoTvSheet.kt`. Plein écran sur l'encre ; fond
= l'affiche de la source sur les deux tiers droits (flou de 24 dp dès l'API 31,
atténuée en dessous), fondue dans l'encre vers la gauche et vers le bas ; pas
d'affiche, pas de fond. Corps à 60 dp du bord, 50 dp du haut, 570 dp de large :
« FILM » cyan 10,5 sp en capitales, titre 32 sp SemiBold, méta 12 sp en `muted`,
synopsis 12,5 sp sur trois lignes (520 dp au plus), progression (barre de 120 × 3 dp
en dégradé de marque et « Reste … » 11 sp, ou « Vu »). Boutons en pastille de 32 dp,
12 sp Medium, espacés de 9 dp : le principal teinté de cyan à 16 % puis cyan au
focus, les autres sur `SurfaceRaised` puis blancs au focus, grossis de 6 %.
« Dans le même genre » à 360 dp du haut, affiches de la grille espacées de 14 dp ; le
haut de la fiche monte de 150 dp et passe à 35 % quand le focus y descend
(`LumoMotion.SlowMillis`, 420 ms, le `--slow` du prototype).

**Fiche série (S20-03).** Le haut de la fiche film, « SÉRIE » en tête et le nombre de
saisons dans la méta. En bas, à 360 dp : onglets de saison en pastilles de 27 dp
(10,5 sp Medium ; ouverte en cyan sur cyan à 12 %, blanche au focus), puis les cartes
d'épisode de 180 dp de large (cadre au rapport 360 / 203), espacées de 14 dp :
l'affiche de la série (l'épisode n'a pas d'image, S20-00) sous un voile léger, le
numéro en bas à gauche (15 sp Bold, ombré), « Vu » en haut à gauche ou une barre de
2,5 dp en dégradé de marque ; titre 11 sp Medium, « 45 min · reste 20 min » 9,5 sp.
Sous la rangée, le résumé de l'épisode focalisé (12 sp SemiBold, puis 11 sp sur deux
lignes). Les options d'un épisode reprennent le panneau de droite des grilles.

**Lecteurs film et épisode (S20-04).** Une seule barre pour les deux, `TvVodControls`
(`core:player`). Deux dégradés d'encre : en haut (85 % sur le premier quart de l'écran)
et en bas (92 % sur les 42 % du bas). En haut à gauche, le type ou la série en
petites capitales (10,5 sp Medium), puis le titre (22 sp SemiBold). En bas, la barre de
progression : 3 dp au repos, 5 dp au focus, remplie du dégradé de marque, grisée
quand le serveur refuse de se déplacer. Le curseur blanc passe de 9 à 19 dp avec un
halo cyan au focus. Au-dessus, la bulle du pas (« +30 s », 10 sp mono, blanc). Dessous,
la position, « Fin à 19:40 » et « −32:10 » (10 sp mono), puis les boutons du système.
Au centre, un disque de 75 dp montre ▶ ou ❚❚ pendant 0,7 s. La carte « Épisode
suivant » fait 380 dp en bas à droite (encre à 96 %, rayon 15 dp). Elle porte l'affiche
de la série au rapport 250 / 141, sur 125 dp, et le décompte en cyan.

**Recherche (S21-01).** Deux colonnes. À gauche (296 dp), le champ, qui n'est qu'un
affichage (42 dp, rayon 11 dp, texte 16 sp Medium et un curseur cyan ; sans texte, une
aide qui suit le filtre), puis le clavier : sept colonnes de touches de 38 dp espacées
de 5 dp, rayon 8 dp, a–z, `'`, `-`, 1–9, 0, puis « Espace » et ⌫ sur deux colonnes.
Une touche au focus prend le fond clair et grandit de 10 %. Dessous, « 🎤 Dicter »
(seulement si la box a un reconnaisseur vocal) et « Tout effacer », puis la ligne
« Dans <source> · les accents ne comptent pas » (10 sp). Pas de touche accentuée : la
recherche ignore les accents (S21-00). À droite, les filtres en pastilles avec leur
compte en chiffres à chasse fixe ; un compte à zéro grise la pastille à 45 % sans la
déplacer. Vue Tout : une rangée par type (titre 12 sp et total), jusqu'à douze cartes,
puis une carte « Tout voir » en pointillés. Un seul type : une grille. Champ vide : les
recherches récentes en pastilles « ↺ texte ». La rangée « Les films les mieux notés » du
prototype attend le tri (US-029), et le filtre « À l'antenne » attend la story US-030.

**Réglages (S21-03).** Deux colonnes. À gauche, les sections avec leur icône : fond clair
au focus, cyan avec un trait à gauche quand la section est ouverte et que le focus est
dans son contenu ; un `!` rouge sur Mes sources si l'une est en erreur. À droite, le
titre de la section, une phrase au besoin, puis des lignes : libellé et aide à gauche,
valeur actuelle écrite à droite, suivie de `›` si la ligne ouvre quelque chose ou d'un
interrupteur (« Activé », « Désactivé » toujours écrits). Une ligne sans action n'a pas de
fond et n'est pas un arrêt. Un choix s'ouvre dans le panneau de droite partagé ; celui de
la taille des sous-titres montre un aperçu à la taille réelle. Tailles, en part de la
hauteur de l'image : 3,45 %, 4,5 % (Moyenne), 5,8 % et 7,15 %. Ce qui se fait ailleurs
s'ouvre en dialogue avec un code QR et l'adresse : `LumoTvQrCode`, partagé avec
l'activation.

**Activation et messages (S21-04).** Activation : marge de 80 dp, titre 28 sp, trois
étapes numérotées (disque de 22 dp), le code en huit cases de 46 × 58 dp, et à droite un
code QR de 170 dp. Un écran sans contenu (`LumoTvStateMessage`) commence au bord gauche
du contenu : titre 28 sp, puis le fait du moment (cyan avec un anneau qui tourne pendant
une importation, rouge pour un échec), une phrase sur 490 dp au plus, les boutons, et à
droite un code QR quand la suite est sur un téléphone. Le bandeau de source
(`LumoTvSourceNotice`) est une ligne sur fond clair : une marque ronde, le titre en gras,
le message, les boutons. La marque est neutre pour une panne : l'ambre du prototype n'est
pas dans la charte.

## Dérivations

| Plateforme | Type | Espace | Rayon | Notes |
|---|---|---|---|---|
| mobile | ×1,0 | ×1,0 | ×1,0 | cible tactile ≥ 44 |
| tv | ×1,75 | ×1,5 | ×1,5 | focus obligatoire, AAA partout, overscan 5 % — `body` ≥ 24 px non négociable à 3 m |
| web | ×1,1 | ×1,0 | ×1,0 | deux thèmes : `dark`, `light-marketing` |

Valeurs web dérivées : `display` 35, `title` 22, `body` 16, `detail` 13.

**Les valeurs TV sont des pixels d'une image 1080p.** `display` 56, `title` 35,
`body` 26, `detail` 21, et les espacements et rayons ×1,5, se mesurent sur
1920 × 1080 — l'image sur laquelle le [prototype TV](prototypes/tv/app.html) est
dessiné. Android TV met une dalle 1080p en page à 320 dpi, soit **960 × 540 dp** :
un dp vaut deux de ces pixels. La règle sur Android est donc **pixels de la
charte ou du prototype ÷ 2 = dp / sp** (S18-01) : `display` 28 sp, `title`
17,5 sp, `body` 13 sp (26 px, au-dessus du plancher), `detail` 10,5 sp ; rayons
6 / 10,5 / 15 dp ; espacement TV = celui du téléphone × 0,75
(`LumoTvSpacing`) ; contour de focus 1,5 dp à 2,5 dp de l'élément. Tous les rôles
de la typographie TV Material sont définis (`LumoTvTypography`), aucun ne retombe
sur les valeurs par défaut de la bibliothèque.

## État de l'implémentation

| Surface | État |
|---|---|
| `apps/web` | ✅ aligné le 26 août 2026 |
| `apps/android` | ✅ aligné le 27 août 2026 — `S2-00` |

**Web.** `apps/web/src/app/globals.css` porte la charte : palette complète dans
les deux thèmes, Sora et Space Mono via `next/font`, rayons, durées et courbes,
et la signature de focus en outline cyan décollé de 3 px.

Deux décisions de mise en œuvre valent d'être connues avant d'y toucher.

**Le thème clair est sur `:root`, le sombre sur `.dark`** — l'inverse de la
lecture littérale de la charte. Sur le web, et seulement là, le marketing est
clair et l'applicatif est sombre ; garder la convention shadcn évite de
réécrire le variant `dark:` que les composants utilisent déjà. La classe `dark`
est posée par les layouts des zones compte, authentification et activation, sur
un conteneur qui remplit la hauteur : `<body>` prend le fond de `:root`, donc un
conteneur sombre qui ne couvre pas tout laisse une bande claire.

**`--radius` vaut 14 px et l'échelle shadcn se dérive de là.** Les trois valeurs
de la charte retombent sur `rounded-sm` (8), `rounded-lg` (14) et `rounded-xl`
(20). Écrire 8/14/20 directement dans `--radius-sm/md/lg` paraît plus direct et
donne un résultat faux : `sm`, `md`, `lg` sont des noms de tokens, pas des noms
d'utilitaires Tailwind, et cette lecture a doublé le rayon de tous les champs de
saisie d'un coup.

**Une dérivation assumée.** La charte ne définit `danger` que pour le sombre.
`#FF7A8A` sur `#F7F6FA` tombe à 2,5:1, illisible ; le thème clair utilise
`#C2334A`, même teinte, assombrie jusqu'à passer AA en texte courant.

**Android.** `LumoTokens.kt` et `LumoTypography.kt` portent la charte : palette
Spectre, rayons 8/14/20, échelles mobile et TV telles que la charte les dérive.
Fait **avant le premier écran** du sprint 2, ce qui était tout l'intérêt de la
tâche.

Quatre points à connaître avant d'y toucher.

**La typographie est tranchée : police système sur Android, Sora sur le web.**
La charte demande Sora et déclare elle-même `system-ui, sans-serif` comme
repli ; les deux applications prennent le repli. Embarquer une famille coûte un
téléchargement d'APK à chaque utilisateur — sur une box TV, sur une connexion
que personne n'a choisie — pour une différence invisible à trois mètres. Sur le
web, une police coûte une requête mise en cache et les pages marketing sont la
porte d'entrée du produit : elle y reste. Les deux plateformes divergent ici
exprès.

**Le `body` TV vaut 13 sp, soit 26 px.** La charte écrit `body ≥ 24 px non
négociable à 3 m`. En S2-00 il est passé de 20 sp à 26 sp pour respecter ce
plancher, en lisant ses pixels comme des sp : toute la TV était dessinée au
double de la charte (titres de 56 sp, libellés tronqués). S18-01 a corrigé
l'unité, pas le plancher : 13 sp donnent les 26 px voulus sur une dalle 1080p.

**Les surfaces translucides sont aplaties.** La charte modélise l'élévation par
transparence superposée (5 %, 9 %, 13 % de blanc). Compose sait l'exprimer
littéralement, et c'est le mauvais choix pour un `ColorScheme` Material :
`surface` est donné à des composants qui le dessinent sur un parent quelconque,
donc une valeur translucide se compose avec ce qui se trouve derrière et pas
avec le fond. Aplati : `#19181E` et `#232227` — ce dernier est exactement le
`--popover` du web, qui avait dû faire le même calcul.

**Le cyan ne remplit rien.** `primary` vaut `text-primary` sur les deux
plateformes, comme sur le site. Le cyan est la signature de focus : un bouton
plein en cyan met la couleur qui veut dire « la télécommande est ici » sur
quelque chose qui est simplement présent, et sur une télévision une grille de
tuiles cyan rend la tuile focalisée introuvable.

**Un désaccord reste ouvert, et il n'est pas de la couleur.** La charte pose
« transparence superposée, **jamais d'ombre portée** » ; `docs/architecture.md`
§3 exige un focus TV en « échelle + bordure + élévation », et `lumoTvFocus`
dessine une ombre. Les deux se réconcilient si « élévation » veut dire surface
plus claire — mais c'est un changement de structure, pas de valeur, donc hors
de S2-00. À trancher avant que la grille TV soit construite dessus (`S2-13`).
