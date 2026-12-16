# Journal des versions

Format inspiré de [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/).
Versionnage sémantique : tant que la version majeure est `0`, rien n'est stable.

**Deux numéros à ne pas confondre.** La dernière version publiée est `0.2.0` ; les
applications Android se construisent en `0.4.0` (`LUMO_VERSION_NAME`). Le préfixe d'URL de l'API reste `/v1` : c'est la version
majeure de la surface HTTP, elle ne bouge que sur rupture, et elle n'a rien à voir
avec la maturité du produit.

---

## [Non publié]

Tout ce qui suit est sur `dev` et sortira avec la 0.4.0, ou une 0.3.0 d'abord selon
la décision S17-00. Détail et reste à faire : [`docs/backlog/README.md`](./docs/backlog/README.md).

### Ajouté — fonctionnalités (0.3.0, sprints 11 à 13)

- **Ma liste** (US-022) : films et séries enregistrés, partagés entre appareils, carte
  « Indisponible » pour un contenu disparu ; favoris de chaînes organisés en groupes
  (ajout, retrait, réordonnancement), sans doublon entre sources.
- **Continuer** (US-019) : rail unifié piloté par le serveur, fiches Regarder /
  Reprendre / Recommencer / Revoir, masquage partagé entre appareils.
- **Lecteur et réglages** (US-023, US-025) : audio, sous-titres et qualité avec états
  honnêtes, préférences et replis, enchaînement des épisodes, cinq rubriques de
  réglages, lecture bloquée hors Wi-Fi sur mobile.

### Ajouté — fonctionnalités (0.4.0, sprints 15 à 16-bis)

- **Picture-in-Picture** (US-026, ADR 0013) sur Android mobile et le web.
- **Chromecast en émetteur** (US-027) sur Android mobile et les navigateurs Chromium,
  récepteur par défaut de Google, télécommande, reprise locale, message unique pour un
  flux refusé. Pas encore essayé sur un vrai Chromecast.
- **Suppression de compte** dans les trois applications et page publique
  `/delete-account` ; **politique de confidentialité**, CGU et CGV publiées depuis
  l'**administration du site** (`/app/admin`, comptes administrateurs seulement).
- **Lecture web en https** quand le panel Xtream annonce un port https.
- Android : un flux remplacé par une page web (blocage du fournisseur d'accès) est
  nommé comme tel ; progression du premier téléchargement du catalogue.
- **Pile de production** (`deploy/`) : PostgreSQL, API, site, Caddy, sauvegarde
  quotidienne ; images publiées sur GHCR par le workflow `images`.

### Ajouté — contrat (touche les trois applications)

- `POST /me/delete`, confirmé par le mot de passe (S16B-02, ADR 0014).
- `secure_stream_url` sur les trois réponses de lecture (S16B-07).
- `User.is_admin`, `GET /legal/{document_type}`, `GET /config`,
  `/admin/legal/versions`, `/admin/settings`, `403 REGISTRATION_CLOSED`
  (S16B-08, ADR 0015).

**Contrat — liste « À regarder » (S11-01, ADR 0011).** Touche les trois
applications. `GET /me/watchlist`, `POST /me/watchlist` et
`DELETE /me/watchlist/{id}` : films et séries enregistrés par le compte, partagés
entre appareils, les plus récents d'abord. Un contenu disparu du catalogue reste
listé, `available: false`, avec son titre ; supprimer la source supprime ses
éléments. Les écritures portent un en-tête `Idempotency-Key` : un réessai renvoie
la réponse enregistrée et ne change rien. Deux codes d'erreur :
`WATCHLIST_ITEM_NOT_FOUND`, `IDEMPOTENCY_KEY_REUSED`. Serveur, migration et
clients générés ; les écrans arrivent avec S11-04.

**Contrat — Continuer, C3 (S12-01, ADR 0012).** Touche les trois applications.
`PUT /me/progress` accepte `watched_segments` (intervalles de lecture effective),
`observed_at` et `session_started_at`, tous facultatifs ; `POST /me/progress/hide`
masque une carte sur tous les appareils en gardant la progression ;
`PlaybackProgress` porte `watched_ms`, `hidden` et `in_continue`, calculés par le
serveur (30 s réellement regardées, cumulées entre appareils, secondes simultanées
comptées une fois ; plus de 95 % = terminé). Les progressions enregistrées avant la
mise à jour gardent leur place dans le rail.

### Corrigé

- API : un en-tête obligatoire absent répond `400 VALIDATION_FAILED` au lieu de
  `500`.
- API : les positions des favoris restent un index contigu, comme le promet le
  contrat. Un retrait, ou une chaîne effacée par une synchronisation ou avec sa
  source, laissait un trou ; un favori déplacé vers le bas dans son groupe
  atterrissait une place trop haut.
- API : un groupe de favoris déplacé vers le bas atterrit exactement à l'index
  demandé (il restait une place trop haut, ou ne bougeait pas d'un cran).

## [0.2.0] — 2026-10-14

**Périmètre livré : S8 (accueil, navigation, sources), S9 (Direct et Guide) et
S10 (recherche unifiée), sur web, Android mobile et Android TV.** Le détail des
lots, des preuves et des réserves est dans
[`docs/backlog/sprint-08.md`](./docs/backlog/sprint-08.md),
[`sprint-09.md`](./docs/backlog/sprint-09.md) et
[`sprint-10.md`](./docs/backlog/sprint-10.md), ainsi que dans les
[notes de sortie](./docs/releases/0.2.0/RELEASE-NOTES.md).

### Ajouté

**Contrat — lot C1 : le guide de plusieurs chaînes en une requête.** Touche les
trois applications, donc annoncé ici (AGENTS.md §3). `GET /sources/{id}/epg`
répond une entrée par chaîne demandée, dans l'ordre demandé, listes vides
comprises, avec la fiche d'import du guide de la source (`EpgImportStatus` :
configuré, dernier import réussi, dernière tentative et son état). Deux plafonds
indépendants — 5 000 occurrences, 4 Mio non compressés — répondent
`422 EPG_WINDOW_TOO_LARGE` plutôt qu'un `200` tronqué ; le client réduit le lot
ou la fenêtre. La lecture unitaire `GET /channels/{id}/epg` gagne la même fiche
en champ optionnel. « Dernier import du guide » n'est pas « programmes à jour » :
la date mesure notre import, pas la fraîcheur du fournisseur. Détail :
`docs/roadmap/0.2.0/c1-grouped-epg.md` §8.

**lumo-api — une fiche d'import EPG par source.** Changeset 0020 : chaque tentative
écrit `RUNNING` avec son propre identifiant avant le premier lot, et ne publie
`SUCCEEDED` ou `FAILED` que si cet identifiant tient encore — une source
reconfigurée pendant l'import ne reçoit pas un succès périmé. Une tentative
bloquée est `INTERRUPTED` par le balayage. Les sources existantes restent
`UNKNOWN`, sans recopier `last_synced_at`.

### Modifié

**Contrat — lot C4 : l'ancien catalogue reste consultable.** Touche les trois
applications, donc annoncé ici (AGENTS.md §3) ; aucun schéma, champ, chemin ni
code d'erreur nouveau — des descriptions et des réponses déclarées. Les listes
du catalogue répondent dès qu'une ingestion a réussi (`last_synced_at` non nul),
pendant une actualisation comme après un échec ; `409 SOURCE_NOT_READY` ne
concerne plus que la première ingestion. `channel_count` et `category_count`
suivent la même règle. La lecture reste fermée pendant une ingestion ; après un
échec elle est rouverte si un catalogue précédent existe, sauf
`SOURCE_AUTH_FAILED` et `SOURCE_EXPIRED`, qui répondent avec leur propre code.
Un `auto_sync` nocturne qui échouait sur une panne passagère du fournisseur
bloquait jusque-là toute lecture. `DELETE /sources/{id}` décrit enfin tout ce
qu'il emporte. Trois réponses alignées sur le serveur : `/series/{id}` perd un
`409` jamais émis, `/sources/{id}/episodes` et `PUT /me/progress` déclarent
ceux qu'ils émettaient. Détail : `docs/roadmap/0.2.0/c4-previous-catalogue.md`.

**lumo-api — `429 SOURCE_SYNC_RATE_LIMITED` existe.** Au contrat depuis des mois,
émis par rien. Une synchronisation manuelle par source toutes les cinq minutes
(`LUMO_MANUAL_SYNC_INTERVAL`), avec dans `Retry-After` le temps qui reste
vraiment. L'actualisation automatique et la correction d'identifiants ne
comptent pas.

### Ajouté

**Contrat — `ids` sur `GET /sources/{id}/channels`.** Touche les trois
applications, donc annoncé ici (AGENTS.md §3). Répétable, borné à cent, il
résout des identifiants de chaîne en chaînes. `Favorite` et `RecentChannel` ne
portent volontairement aucun nom — un nom recopié serait celui que la prochaine
ingestion a déjà changé — et jusqu'ici seul un client à catalogue local (Room,
sur Android) savait les lire. Les identifiants inconnus, ceux d'une autre source
ou d'un autre compte sont absents de la réponse, jamais une erreur : un favori
devenu obsolète ne casse pas un écran, et l'opération ne permet pas de sonder
l'existence d'un identifiant.

**lumo.tv — favoris et chaînes récentes sur le catalogue.** Une étoile sur
chaque ligne, et deux rails en haut de l'écran. L'étoile est un formulaire et
une Server Action : elle fonctionne sans JavaScript, et le token reste hors du
navigateur. Les deux rails coûtent **une** requête, pas une par entrée.

**lumo-api — les trois tags qui n'avaient pas de contrôleur en ont un.**
`account` (`/me`, appareils, droits d'accès), `userdata` (favoris, groupes,
progression, chaînes récentes) et `billing` (session de paiement, portail).
Aucun chemin du contrat ne répond plus 404.

**Droits d'accès et quotas, côté serveur uniquement.** `GET /me/entitlement`
renvoie l'offre, son statut, l'essai et ses plafonds. Dépasser un plafond
répond `SOURCE_LIMIT_REACHED` ou `DEVICE_LIMIT_REACHED` — jamais un `CONFLICT`
générique, qui ne dirait pas à l'utilisateur quoi faire. Les plafonds vivent
dans `lumo.plans.*`, un seul endroit dans tout le produit.

**Une place d'appareil est tenue par une session vivante**, pas par une ligne.
Se déconnecter la libère.

**Diagnostic d'une source.** L'étape de l'ingestion en cours (`sync_step`), la
date de l'échec qui a posé `error_code` (`last_error_at`), le nombre de
catégories. Une contrainte en base empêche une étape de survivre à l'ingestion
qui l'a écrite.

**Numéro et qualité de chaîne**, lus dans la playlist ou dans le panel —
`tvg-chno`, `num`, et le badge tel que la source l'écrit, jamais réinterprété.

**Resynchronisation automatique** des sources qui l'ont demandée, bornée par
balayage et par hôte : `auto_sync` n'était jusqu'ici branché sur rien.

### Connu, et volontairement non traité

**Un paiement réussi ne change encore rien.** Ouvrir une session Stripe
fonctionne, le client de facturation est créé, mais le webhook qui écrirait le
droit d'accès est absent de `openapi.yaml` — un endpoint que le contrat ne
couvre pas ne s'invente pas (AGENTS.md §3). Décision à prendre, tracée dans
`docs/design/api-gaps.md`.

Une instance sans clé Stripe reste un état supporté : les deux endpoints
`/billing/*` répondent 503, tout le reste fonctionne.

### Corrigé (sprint 10-bis et recette de sortie)

- Sécurité de l'API : redirections suivies à la main et contrôlées à chaque saut
  (SSRF), `X-Forwarded-For` lu seulement derrière un proxy de confiance, plafond de
  connexion par email.
- Android : la lecture se met en pause quand l'app passe en arrière-plan ; le lecteur
  suit les redirections http ↔ https et rejoint le direct après `BEHIND_LIVE_WINDOW`.
- Web : rafraîchissement de session robuste aux requêtes concurrentes et sur `/api/*`.
- Déconnexion : le cache local (TV, mobile) et les cookies de préférence (web) du compte
  précédent sont purgés.
- Android : le premier affichage d'un catalogue n'est plus tronqué aux favoris et
  récentes ; la grille « All » du Direct TV n'est plus vide après la première synchro.
- Plan gratuit **sans plafond** de sources ni d'appareils par défaut, comme en 0.1.0.
- Web : formulaire pour corriger l'adresse ou les identifiants d'une source ; une
  source supprimée ailleurs n'est plus affichée comme une panne. TV : le bandeau
  d'échec de source est visible sur le Direct.

### Recette — limites connues

Les verrous de sortie (isolation entre comptes `R020-01`, mise à jour depuis la 0.1.0
`R020-16`) et les lignes `R020-03`, `R020-14`, `R020-15` sont **conformes**. Les lignes
`R020-02`, `R020-04`, `R020-05` et `R020-13` sont **partielles** et sortent comme limites
connues, par décision du 14/10/2026 ; leur détail, avec les preuves sur appareil
manquantes de `S10B-03`/`S10B-04`, est dans les
[notes de sortie](./docs/releases/0.2.0/RELEASE-NOTES.md#limites-connues-et-assumées).

**Hors périmètre de la 0.2.0** (repris en 0.3.0) : S11 bibliothèque / liste à
regarder (`US-022`), S12 reprise, S13 lecteur et réglages, cascade finale
`US-024`, fin `US-020` hors EPG. Google OAuth et les paiements Stripe restent
hors périmètre, leurs dettes tracées.

---

## [0.1.0] — 2026-08-26

Première version numérotée. Elle marque un socle complet et une verticale **non
terminée** : le serveur tient le parcours de bout en bout, les clients ne l'exposent
pas encore.

### Ajouté

**Contrat** — `packages/contracts/openapi.yaml`, écrit à la main, source de vérité
unique. Trois clients générés et commités : interfaces Spring, client Kotlin
Retrofit, types TypeScript. Un workflow CI régénère et refuse toute divergence.

**lumo-api** — Comptes par email et par Google, sessions à rotation de token avec
détection de réutilisation, activation de téléviseur (RFC 8628), enregistrement de
sources M3U et Xtream avec ingestion asynchrone et sept codes d'erreur actionnables,
catalogue paginé, guide des programmes, URL de lecture délivrée à la demande.

**lumo.tv** — Pages marketing servies statiquement, guides, inscription, connexion,
réinitialisation et vérification d'email, activation d'un téléviseur, espace compte
en lecture seule.

**Android** — Deux applications échafaudées, avec leurs couches basses réelles et
testées : session chiffrée par le Keystore, rotation de token sous mutex, cache Room,
lecteur Media3, design system décliné mobile et TV, navigation.

**Documentation** — Architecture, modèle de domaine, six ADR, design system et
spécifications d'écran, backlog des sprints 1 et 2, recette et plan de démo.

**Outillage** — `docker-compose` (PostgreSQL + API), quatre workflows CI dont un qui
refuse toute chaîne, tout logo de bouquet et toute URL de flux réelle dans le dépôt.

### Sécurité

- Le mot de passe Xtream est chiffré en AES-256-GCM avant persistance et n'est
  renvoyé par aucune opération de l'API — **pas même à son propriétaire**.
- Les URL de flux et les tokens sont typés de sorte que les générateurs les masquent
  dans `toString()` : ils ne peuvent pas atteindre un log par accident, y compris en
  `DEBUG`.
- Les flux ne transitent jamais par notre infrastructure : le lecteur ouvre le serveur
  de l'utilisateur en direct.
- Les droits d'accès sont calculés côté serveur. Aucun client ne demande à un store
  s'il est premium.

### Ce que cette version ne fait pas

Écrit ici plutôt que laissé à découvrir.

- **Les deux applications Android sont des placeholders.** Chaque écran affiche un
  gabarit d'attente ; aucune des dix stories du sprint 1 n'est utilisable sur un
  téléphone ou un téléviseur. Le travail est décrit dans
  [`docs/backlog/sprint-02.md`](./docs/backlog/sprint-02.md).
- `/me`, `/me/entitlement`, `/me/devices`, les favoris et la progression existent dans
  le contrat et **n'ont aucun contrôleur**. L'API répond 404 avec le code générique
  `NOT_FOUND`, que le web affiche comme « écran en cours de construction ».
- Les quotas d'offre, l'essai et les sessions Stripe sont **dans le contrat
  seulement**. Aucun paiement n'est possible.
- Les écrans web dessinés au sprint de design — tarifs, FAQ, espace compte en
  écriture — ne sont pas construits. Voir
  [`docs/design/web-sprint-1.md`](./docs/design/web-sprint-1.md).
- VOD, séries et recherche : hors périmètre de la verticale.
- Hors périmètre v1 et inchangé : Chromecast, PiP, timeshift, enregistrement,
  multi-profils, contrôle parental, Stalker, application iOS, Play Billing.

### Note de conformité

Lumo ne fournit, n'héberge et ne revend aucun contenu. Les jeux de test utilisent
exclusivement des flux libres de droits.
