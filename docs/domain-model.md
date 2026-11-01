# Modèle de domaine — Lumo TV

Vocabulaire commun aux trois applications. Les noms d'entités et de champs ci-dessous
sont ceux qui doivent apparaître dans le code, dans `openapi.yaml` et dans les schémas
de base. Pas de synonymes.

---

## 1. Glossaire

| Terme | Définition |
|---|---|
| **Source** | Ce que l'utilisateur enregistre pour accéder à son contenu : une playlist M3U ou un compte Xtream Codes. Un utilisateur peut en avoir plusieurs. |
| **M3U / M3U8** | Fichier playlist texte. Universel mais pauvre : pas de catalogue structuré, pas d'info de compte. Attributs utiles portés par `#EXTINF` : `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`. |
| **Xtream Codes** | API HTTP (`player_api.php`) exposée par la plupart des panels. Entrée : `host` + `username` + `password`. Retourne un catalogue structuré (Live / VOD / Séries), l'EPG et les infos de compte. **Format privilégié** : bien meilleure UX. |
| **Stalker / MAG** | Portail ancien, identification par adresse MAC. Hors périmètre v1. |
| **XMLTV** | Format standard du guide des programmes, souvent servi gzippé. |
| **Channel** | Une chaîne live. |
| **Stream URL** | URL du flux. **Donnée sensible** : jamais loguée, jamais exposée hors du contexte de l'utilisateur propriétaire. |
| **Entitlement** | Droit d'accès d'un utilisateur à une offre. Calculé côté serveur, seule source de vérité. |
| **Device** | Une installation de l'app liée à un compte. |
| **Device code** | Code court affiché par la TV pour s'appairer via le web. |

---

## 2. Entités

### `user`
| Champ | Type | Note |
|---|---|---|
| `id` | uuid | |
| `email` | citext unique | |
| `password_hash` | text nullable | null si compte SSO uniquement |
| `display_name` | text nullable | |
| `locale` | text | `fr`, `en` |
| `is_admin` | boolean | accès à l'administration, relu à chaque requête ; aucun endpoint ne l'écrit (ADR 0015) |
| `email_verified_at` | timestamptz nullable | |
| `created_at` / `updated_at` | timestamptz | |

Hachage : Argon2id.

### `oauth_identity`
`id`, `user_id` → user, `provider` (`GOOGLE` | `APPLE`), `provider_user_id`, `created_at`.
Unique sur `(provider, provider_user_id)`.

Un même email arrivant par SSO puis par mot de passe doit **fusionner** sur le compte
existant, jamais en créer un second.

### `device`
`id`, `user_id`, `platform` (`ANDROID_MOBILE` | `ANDROID_TV` | `WEB`), `name`,
`model`, `app_version`, `last_seen_at`, `created_at`.

### `refresh_token`
`id`, `user_id`, `device_id`, `token_hash`, `expires_at`, `revoked_at`, `replaced_by`.

Rotation : chaque usage émet un nouveau token et révoque l'ancien. La réutilisation d'un
token révoqué révoque **toute la chaîne** du device — c'est la détection de vol.

### `user_token`
`id`, `user_id`, `purpose` (`EMAIL_VERIFICATION` | `PASSWORD_RESET`), `token_hash`,
`expires_at`, `consumed_at` nullable, `created_at`.

Le lien envoyé par email porte le secret en clair ; la base n'en garde que le hash,
et `consumed_at` le rend à usage unique. Un même compte peut avoir plusieurs jetons
en vie (l'utilisateur clique deux fois sur « renvoyer »), c'est `token_hash` qui est
unique, pas `(user_id, purpose)`.

### `device_authorization`
`id`, `device_code_hash`, `user_code` (8 car.), `platform`, `status`
(`PENDING` | `APPROVED` | `DENIED` | `EXPIRED` | `CONSUMED`), `user_id` nullable,
`expires_at` (10 min), `interval_seconds` (5), `last_polled_at` nullable,
`created_at`.

`last_polled_at` porte le `SLOW_DOWN` de la RFC 8628 : un poll arrivé moins de
`interval_seconds` après le précédent est refusé. La colonne est nulle tant que la
TV n'a pas interrogé une seule fois — le premier poll n'est jamais trop rapide.

### `source`
| Champ | Type | Note |
|---|---|---|
| `id` | uuid | |
| `user_id` | uuid | |
| `label` | text | nom donné par l'utilisateur |
| `kind` | enum | `M3U_URL` \| `M3U_FILE` \| `XTREAM` |
| `host` | text nullable | Xtream : base URL |
| `username` | text nullable | Xtream |
| `password_encrypted` | bytea nullable | Xtream, AES-256-GCM |
| `m3u_url` | text nullable | |
| `epg_url` | text nullable | XMLTV |
| `status` | enum | `PENDING` \| `SYNCING` \| `READY` \| `ERROR` |
| `error_code` | text nullable | code stable, pas un message libre |
| `last_error_at` | timestamptz nullable | date de l'échec qui a posé `error_code` |
| `last_synced_at` | timestamptz nullable | dernière ingestion **réussie**, inchangée par un échec |
| `expires_at` | timestamptz nullable | Xtream : expiration du compte |
| `max_connections` | int nullable | Xtream |
| `https_port` | int nullable | Xtream : port https annoncé par le panel à la dernière synchronisation, non vérifié ; null si aucun |
| `auto_sync` | boolean NOT NULL DEFAULT true | le serveur resynchronise-t-il seul |

**`auto_sync` est sur la source**, pas sur le compte ni sur l'appareil. La
resynchronisation est un travail serveur qui frappe le serveur IPTV de
l'utilisateur : la décision appartient donc à la source qu'elle frappe — on peut
vouloir rafraîchir une playlist qui bouge et laisser tranquille un abonnement
stable. Rangée sur l'appareil, elle serait à régler une fois par appareil et ne
décrirait toujours pas ce que le serveur fait quand tous sont éteints.

| `sync_step` | text nullable | étape de l'ingestion en cours, `NULL` hors `SYNCING` |

**`sync_step` est une colonne, contrairement à ce que ce document a d'abord
dit.** L'idée de la garder en mémoire du travail de fond ne survit pas à une
deuxième instance : le client interroge `GET /sources/{id}` sans garantie de
tomber sur celle qui ingère, et l'étape serait visible d'un appel sur deux. Une
contrainte `CHECK` la force à rester nulle hors `SYNCING` — tout écrivain de
`status` doit donc l'effacer dans la même instruction, et l'oubli échoue en base
plutôt que de produire « récupération du guide » à côté d'une source en erreur
depuis une heure.

**`category_count` n'est pas une colonne**, lui. Il se dérive comme
`channel_count`, exposé par l'API sans être stocké : compté à la lecture, il ne
peut pas diverger des lignes qu'il compte.

**Chiffrement.** `password_encrypted` utilise AES-256-GCM avec une clé de données
elle-même chiffrée par une clé maître hors base (variable d'environnement en dev, KMS
en production). Le nonce est stocké avec le ciphertext. Le mot de passe en clair ne
quitte jamais la couche `source`, n'est **jamais** renvoyé par l'API — même à son
propriétaire — et n'apparaît dans aucun log.

### `category`
`id`, `source_id`, `external_id`, `name`, `content_type` (`LIVE` | `VOD` | `SERIES`),
`position`.

### `channel`
`id`, `source_id`, `category_id` nullable, `external_id`, `name`, `logo_url`,
`tvg_id`, `stream_url`, `number` nullable, `quality` nullable, `position`,
`is_adult`.

`number` est le numéro attribué par le fournisseur (`tvg-chno` en M3U, champ
propre aux panels Xtream) — **pas** `position`, qui est un index d'affichage
réattribué à chaque ingestion. Les deux divergent dès qu'une chaîne disparaît de
la playlist, et c'est `number` que l'utilisateur tape à la télécommande.

`quality` est une **chaîne libre**, jamais une énumération : les sources
écrivent `HD`, `FHD`, `UHD`, `4K`, `H265`, parfois dans le nom de la chaîne. Une
énumération obligerait à ranger l'inconnu dans une case, c'est-à-dire à mentir.

Index : `(source_id, category_id, position)` et un index trigram sur `name` pour la recherche.

### `epg_programme`
`id`, `source_id`, `tvg_id`, `starts_at`, `ends_at`, `title`, `description`, `category`.

Index : `(source_id, tvg_id, starts_at)`. Purge automatique au-delà de J+3 / J-1.

### `favorite_group`
`id`, `user_id`, `name`, `position`.
Un groupe par défaut (« Favoris ») est créé au premier ajout.

### `favorite`
`id`, `group_id`, `user_id`, `source_id`, `channel_id`, `position`.

### `playback_progress`
`id`, `user_id`, `source_id`, `item_type` (`VOD` | `EPISODE`), `item_ref`, `position_ms`,
`duration_ms`, `updated_at`, `observed_at`, `watched_ms`, `legacy_watched_ms`, `hidden_at`,
`restarted_after_hide`, `last_session_started_at`. Le live n'a pas de progression.

Continuer (ADR 0012) : la dernière observation (`observed_at`) gagne la position ;
`watched_ms` est l'union des intervalles de `playback_watched_interval`
(`progress_id`, `started_at`, `ended_at`), fusionnés à l'écriture, plus le crédit des
progressions antérieures à la 0.3.0 ; une carte masquée (`hidden_at`) revient au
premier démarrage réel postérieur au masquage. `in_continue` est calculé à la lecture.

### `recent_channel`
`id`, `user_id`, `source_id`, `channel_id`, `watched_at`. Unique sur
`(user_id, channel_id)` : revoir une chaîne la remonte, elle ne l'ajoute pas.

Table distincte de `playback_progress`, et non une valeur `LIVE` de plus sur
`item_type`. Une position de lecture ne veut rien dire sur un flux continu, et
`position_ms` deviendrait obligatoire sans valeur possible. Les deux alimentent
le même rail sur la TV ; ce n'est pas une raison pour partager une table.

Fenêtre glissante par compte, purgée en silence : ça alimente un rail, pas un
historique.

### `watchlist_item`
`id`, `user_id`, `source_id`, `content_type` (`VOD` | `SERIES`), `external_id`,
`title`, `poster_url`, `added_at`. Unique sur
`(user_id, source_id, content_type, external_id)` (ADR 0011).

La liste « À regarder » : une sélection volontaire, distincte des favoris de
chaînes et de la progression. L'identité est celle que la source donne au contenu,
jamais son titre ni l'id de la ligne du catalogue — un film qui disparaît puis
revient change d'id. Pas de clé étrangère vers le catalogue : la disponibilité se
calcule à la lecture par jointure, et `title`/`poster_url` sont l'instantané pris à
l'ajout, affiché quand le contenu n'existe plus. Supprimer la source supprime ses
éléments.

### `watchlist_intention`
`user_id`, `idempotency_key`, `request_fingerprint`, `response_status`,
`response_body`, `accepted_at`. Clé primaire `(user_id, idempotency_key)`.

La réponse enregistrée pour chaque écriture acceptée sur la liste : rejouer une
clé renvoie cette réponse sans rien changer (« un réessai n'est pas une nouvelle
intention »). Gardée 24 h, purgée à l'écriture suivante du compte.

### `legal_document_version`
Une version d'un document légal, les deux langues dans la même ligne (ADR 0015).

| Champ | Type | Note |
|---|---|---|
| `id` | uuid | |
| `document_type` | text | `PRIVACY_POLICY`, `TERMS_OF_USE` (CGU), `TERMS_OF_SALE` (CGV) |
| `status` | text | `DRAFT`, `PUBLISHED`, `ARCHIVED` ; au plus un brouillon et une version en vigueur par document |
| `version` | int nullable | attribué à la publication, null pour un brouillon |
| `title_fr` / `title_en` / `body_fr` / `body_en` | text | Markdown restreint ; requis à la publication |
| `change_summary` | text nullable | ce qui change |
| `requires_acceptance` | boolean | choisi à la publication, CGU seulement : cette version redemande l'acceptation (ADR 0016) |
| `published_at` | timestamptz nullable | |
| `created_at` / `updated_at` | timestamptz | |

Une version publiée ne change plus et ne se supprime pas.

### `legal_acceptance`
Qui a accepté quelle version des CGU, et quand (ADR 0016). Clé primaire `(user_id, version_id)` ;
`accepted_at` garde la première date. Aucune adresse, aucun appareil. Supprimée avec le compte.

Un compte est invité à accepter quand des CGU sont en vigueur et qu'il n'en a jamais accepté, ou que
sa dernière version acceptée est plus ancienne que la dernière publiée avec `requires_acceptance`.
L'invitation ne bloque rien : aucun autre endpoint ne lit cet état.

### `app_settings`
Une seule ligne, une colonne par réglage (ADR 0015) : `support_email` (public, nullable),
`registration_open`, `updated_at`. Les quotas d'offre n'y sont pas.

### `entitlement`
`id`, `user_id`, `plan` (`FREE` | `PREMIUM`), `status` (`ACTIVE` | `TRIALING` |
`PAST_DUE` | `CANCELED` | `EXPIRED`), `provider` (`STRIPE` | `PLAY` | `MANUAL`),
`provider_ref`, `billing_customer_ref`, `current_period_end`, `trial_ends_at`,
`updated_at`.

Un seul entitlement actif par utilisateur. **La plupart des comptes n'ont aucune
ligne** : ne jamais avoir souscrit, c'est être `FREE`, et une ligne par
inscription ferait une table dont la taille suit les inscriptions au lieu des
abonnements. L'absence est lue comme la valeur par défaut ; la ligne apparaît
quand un client de facturation existe.

`provider_ref` nomme l'**abonnement** — c'est la clé sur laquelle arrive un
webhook. `billing_customer_ref` nomme le **client**, ce dont le portail a besoin,
et les deux n'existent pas au même moment : qui a abandonné un paiement a un
client et pas d'abonnement. Les confondre rendrait
`BILLING_CUSTOMER_NOT_FOUND` insaisissable pour exactement la personne à qui il
s'adresse.

Alimenté par les webhooks Stripe (v1), puis par les RTDN Play (v2) — **le
webhook n'existe pas encore**, il est absent du contrat et la décision est
remontée dans [`design/api-gaps.md`](./design/api-gaps.md). Tant qu'il manque,
un paiement réussi ne change rien.

`TRIALING` accorde les fonctions premium au même titre qu'`ACTIVE`. C'est un
statut à part et pas un drapeau sur `ACTIVE` parce que les deux produisent des
écrans différents : « votre essai se termine dans 3 jours » invite à saisir une
carte, « renouvellement le 14 » rassure. `trial_ends_at` n'est renseigné que
pendant l'essai ; `current_period_end` date la fin d'une période **payée**, ce
qui n'est pas la même chose.

**Les quotas ne sont pas des colonnes.** `max_sources` et `max_devices`, exposés
par `GET /me/entitlement`, se **dérivent du `plan`** : les stocker par ligne
inviterait la dérive entre deux utilisateurs de la même offre, et la valeur qui
compte est celle de l'offre, pas celle du compte. `null` signifie illimité. Un
client ne calcule jamais ces plafonds lui-même (AGENTS.md §1). Ils vivent dans
`lumo.plans.*` (`apps/api/src/main/resources/application.yml`), un seul endroit
dans tout le produit.

Ils suivent le **couple `plan` + `status`**, pas le plan seul : un `PREMIUM` en
`CANCELED` retrouve les plafonds du gratuit, alors que la réponse continue de
dire `PREMIUM` / `PAST_DUE` — « votre paiement a échoué » a besoin des deux
moitiés.

**Un appareil occupe une place tant qu'il tient une session vivante**, pas tant
qu'il a une ligne. Chaque connexion insère un `device` : compter les lignes
refuserait sa troisième connexion à une offre à deux appareils pour toujours, y
compris depuis le navigateur dont l'utilisateur s'est déconnecté la semaine
dernière. Se déconnecter libère la place, laisser expirer le jeton aussi — c'est
ce que quelqu'un veut dire par « cet appareil n'est plus le mien ».

---

## 3. Surface API v1

Base `/v1`. Auth par `Authorization: Bearer <access_token>` sauf mention contraire.

### Auth
```
POST   /auth/register              public
POST   /auth/login                 public
POST   /auth/refresh               public (refresh token)
POST   /auth/logout
POST   /auth/oauth/google          public — échange d'un id_token Google
GET    /auth/verify-email          public
POST   /auth/password/forgot       public
POST   /auth/password/reset        public

POST   /auth/device/code           public — la TV demande un code
POST   /auth/device/approve        authentifié web — valide le user_code
POST   /auth/device/token          public — polling par la TV
```

### Compte
```
GET    /me
PATCH  /me
GET    /me/entitlement
GET    /me/devices
DELETE /me/devices/{id}
GET    /me/terms-acceptance
POST   /me/terms-acceptance
```

### Sources
```
GET    /sources
POST   /sources                    validation puis ingestion asynchrone
GET    /sources/{id}
PATCH  /sources/{id}
DELETE /sources/{id}
POST   /sources/{id}/sync          resynchronisation forcée
```

### Catalogue
```
GET    /sources/{id}/categories?contentType=LIVE
GET    /sources/{id}/channels?categoryId=&q=&page=&size=
GET    /channels/{id}/playback     retourne la stream URL, à la demande
GET    /channels/{id}/epg?from=&to=
```

`GET /channels/{id}/playback` est **délibérément séparé** du listing : la stream URL
n'est émise qu'au moment de la lecture, avec vérification de propriété. Une liste de
1 000 chaînes ne transporte pas 1 000 URL de flux.

### Données utilisateur
```
GET    /me/favorites
POST   /me/favorites
DELETE /me/favorites/{id}
GET    /me/favorite-groups
POST   /me/favorite-groups
PUT    /me/progress
POST   /me/progress/hide
GET    /me/watchlist
POST   /me/watchlist            (en-tête Idempotency-Key)
DELETE /me/watchlist/{id}       (en-tête Idempotency-Key)
```

### Format d'erreur

RFC 7807 (`application/problem+json`), avec un champ `code` **stable et machine-readable**
que les clients traduisent. Le champ `detail` est destiné aux logs, jamais affiché brut.

```json
{
  "type": "https://lumo-tv.com/errors/source-unreachable",
  "title": "Source unreachable",
  "status": 422,
  "code": "SOURCE_UNREACHABLE",
  "detail": "Connection timed out after 10s",
  "instance": "/v1/sources"
}
```

Codes d'erreur d'ingestion à couvrir dès la v1, chacun avec un message utilisateur
actionnable en FR et EN :

`SOURCE_UNREACHABLE` · `SOURCE_AUTH_FAILED` · `SOURCE_EXPIRED` ·
`SOURCE_MAX_CONNECTIONS` · `SOURCE_INVALID_FORMAT` · `SOURCE_EMPTY` ·
`SOURCE_TOO_LARGE`

C'est le point de friction n°1 de l'onboarding. « Une erreur est survenue » y perd des
utilisateurs ; « Vos identifiants ont été refusés par le serveur » les récupère.
