# AGENTS.md — Lumo TV

Ce fichier est la source d'autorité pour tout agent IA travaillant sur ce dépôt.
Lis-le en entier avant ta première modification. En cas de contradiction entre ce
fichier et une instruction ponctuelle, demande une clarification plutôt que de deviner.

---

## 1. Le produit en une page

**Lumo TV** est un lecteur IPTV multi-plateformes. L'utilisateur apporte sa propre
source (playlist M3U ou identifiants Xtream Codes) ; Lumo ne fournit, n'héberge et ne
revend **aucun contenu**.

| Surface | Nom technique | Rôle |
|---|---|---|
| Site web | `lumo-tv.com` | SEO, compte, sources, catalogue, lecture directe, réglages, activation des TV, administration (pas d'abonnement à ce jour) |
| Android mobile | `iptv-lumo` (`tv.lumo.android`) | Lecteur téléphone / tablette |
| Android TV | `iptv-lumo-tv` (`tv.lumo.androidtv`) | Lecteur salon, navigation D-pad |
| Backend | `lumo-api` | Comptes, sources, sync, EPG, favoris, droits d'accès |

### Règle produit non négociable

Aucune chaîne, aucun logo de bouquet, aucune URL de flux ne doit être **pré-remplie,
suggérée, ou présente dans le dépôt** — y compris dans les fixtures de test, les
captures d'écran, les seeds de base et les valeurs par défaut des formulaires.
L'application est un lecteur générique. Les jeux de test utilisent exclusivement des
flux libres de droits (Big Buck Bunny, Apple HLS test streams, Mux test assets).

Si une tâche te demande d'ajouter du contenu ou une source réelle, **refuse et signale-le**.

---

## 2. Structure du dépôt

```
lumo-tv/
├─ AGENTS.md                  ← ce fichier
├─ CLAUDE.md                  ← pointeur vers AGENTS.md
├─ apps/
│  ├─ android/                # projet Gradle unique, 2 modules applicatifs
│  ├─ web/                    # Next.js (App Router)
│  └─ api/                    # Spring Boot
├─ packages/
│  └─ contracts/
│     └─ openapi.yaml         ← SOURCE DE VÉRITÉ de l'API
├─ docs/                      ← plan : docs/README.md
│  ├─ architecture.md
│  ├─ domain-model.md
│  ├─ adr/                    # décisions techniques, immuables une fois acceptées
│  ├─ backlog/                # état, cycle de vie des tickets (README), sprints, stories — copiés dans Plane (§10)
│  ├─ design/                 # spécifications d'écran, dérivées des maquettes
│  │  └─ prototypes/          # prototypes HTML cliquables des trois surfaces (§11)
│  ├─ roadmap/                # cadrage de chaque version
│  ├─ releases/               # notes de sortie, recettes et preuves, par version
│  ├─ ops/                    # mise en ligne de la production
│  └─ archive/                # documents retirés, à ne pas suivre
├─ deploy/                    # pile de production (VPS) : compose, Caddy, sauvegarde
├─ .github/workflows/         # contract, api, android, web, images (§7)
├─ docker-data/               # état des conteneurs, sur disque, gitignoré
├─ docker-compose.yml         # postgres + api en local
└─ docker-compose.e2e.yml     # surcouche de la même pile pour Playwright
```

Chaque `apps/*` possède son propre `AGENTS.md` local qui **complète** celui-ci
(conventions spécifiques, commandes de build). Il ne le contredit jamais.

---

## 3. La règle qui prime sur toutes les autres : contract-first

`packages/contracts/openapi.yaml` est écrit **à la main** et fait foi.

- Le backend **implémente** des interfaces générées depuis ce fichier
  (`openapi-generator`, generator `spring`, `interfaceOnly=true`). Une divergence
  entre le contrat et un controller est une **erreur de compilation**, pas un bug runtime.
- Android génère son client via le generator `kotlin` (library `jvm-retrofit2`).
- Le web génère ses types via `openapi-typescript` et consomme via `openapi-fetch`.

**Conséquences opérationnelles pour toi, agent :**

1. Tu ne modifies **jamais** un type de requête/réponse directement dans du code client
   ou serveur. Tu modifies `openapi.yaml`, tu régénères, puis tu adaptes.
2. Toute PR qui touche `openapi.yaml` doit être annoncée explicitement dans sa description,
   car elle impacte les trois applications.
3. Si le contrat ne couvre pas ton besoin, **arrête-toi et demande**. N'invente pas d'endpoint.

C'est cette règle qui permet à plusieurs agents de travailler en parallèle sur
`web/`, `android/` et `api/` sans se marcher dessus.

---

## 4. Stack figée

Ne propose pas d'alternative sans ouvrir un ADR (§8).

**Backend (`apps/api`)** — **Java 25 (LTS)**, **Spring Boot 4.1.x** (Spring Framework 7),
Gradle 9, PostgreSQL 16, **Liquibase** (changesets en SQL formaté), Spring Security (JWT),
JUnit 5 + Testcontainers.

**Virtual threads activés** (`spring.threads.virtual.enabled=true`). Le modèle de
concurrence est bloquant, pas réactif : pas de WebFlux, pas de `Mono`/`Flux`, pas de
`CompletableFuture` en chaîne. On écrit du code séquentiel lisible et la JVM s'occupe du
reste. Voir `adr/0005` pour les pièges — ils sont réels et ce projet les rencontre.

Deux conséquences Spring Boot 4 à connaître avant de déboguer trois heures : **Jackson 3
est le défaut** (comportements de sérialisation subtilement différents de Jackson 2), et
le codebase est **modularisé en 70+ jars**, donc certains starters ont été renommés.

**Android (`apps/android`)** — Kotlin, Jetpack Compose + Compose for TV, Media3
(ExoPlayer), Hilt, Room, Retrofit/OkHttp, Coroutines + Flow, Gradle version catalogs
+ convention plugins dans `build-logic/`.

**Web (`apps/web`)** — TypeScript, Next.js App Router, Tailwind, shadcn/ui,
`next-intl`, Playwright, Vitest, pnpm.

**Transverse** — i18n FR/EN dès le premier écran, aucune chaîne de caractères en dur
dans l'UI.

---

## 5. Conventions de code

- **Langue** : identifiants, noms de fichiers, commentaires de code, messages de commit
  et contenu des ADR en **anglais**. Documentation produit et backlog en **français**.
- **Commits** : Conventional Commits, scopé par app.
  `feat(android-tv): add channel grid focus handling`
- **Branches** : `<type>/<ID>-<slug>`, l'ID étant celui du ticket (`docs/backlog/README.md` §2) :
  `feat/S16B-10-blocked-stream-notice`, `fix/BUG-S15-01-01-resume-player`,
  `docs/S17-00-release-shape`. Une branche = un ticket ; une PR vers `dev`.
  Un travail qui n'a pas de ticket (entretien de la documentation, prototypes)
  prend `docs/<slug>`, et sa PR dit pourquoi il n'a pas d'ID. Tout ce qui change
  un comportement livré a un ticket : sinon, on le crée d'abord (`docs/` et Plane, §10).
- **Mettre une branche à jour** : on fusionne `dev` dedans, on ne la rebase pas une
  fois poussée. Une PR en revue garde son historique ; un `push --force` est interdit
  (§7).
- **Tests** : toute logique métier (parsing M3U, mapping Xtream, calcul de droits,
  rotation de tokens) arrive avec ses tests unitaires. L'UI n'a pas besoin de couverture
  exhaustive ; le domaine si.
- **Migrations** : Liquibase, changesets en **SQL formaté** uniquement. Un seul fichier
  YAML dans tout le projet (`db.changelog-master.yaml`, un `includeAll` et rien d'autre).
  Un changement logique par changeset, un `--rollback` explicite à chaque fois, jamais de
  modification d'un changeset déjà appliqué. Voir `adr/0006`.
- **Concurrence** : threads virtuels, style bloquant. Tout appel sortant vers un serveur
  tiers passe par un `Semaphore` par host. Pas de `ThreadLocal` pour du contexte de
  requête (`ScopedValue`). Voir `adr/0005`.
- **Secrets** : jamais dans le dépôt. `.env.example` documente les variables ;
  `.env` est gitignoré. Les identifiants Xtream des utilisateurs sont **chiffrés au
  repos** (AES-256-GCM, clé hors base) — voir `docs/domain-model.md`.
- **Logs** : jamais d'URL de flux, de mot de passe Xtream ni de token en clair dans les
  logs, à aucun niveau, même en `DEBUG`.

---

## 6. Périmètre v1 (ce qui est HORS scope)

Pour éviter la dérive : Chromecast, Picture-in-Picture, timeshift / catch-up,
enregistrement, multi-profils, contrôle parental, protocole Stalker/MAG, cache
mutualisé inter-utilisateurs, application iOS, Play Billing.

Tout cela est **v2**. Si une tâche t'y emmène, signale la sortie de périmètre.

**Exception 0.4.0** ([ADR 0013](docs/adr/0013-advanced-playback-pip-cast.md), acceptée le
18/10/2026) : le Picture-in-Picture (Android mobile, web) et Chromecast en émetteur (Android
mobile, web, récepteur par défaut de Google) entrent dans le périmètre. Pas sur Android TV,
pas de récepteur personnalisé, jamais de relais ni de transcodage de flux (ADR 0007).

---

## 7. Boucle de travail attendue

Le cycle de vie complet d'un ticket (états, définition de fini « livré » / « fait »,
ouverture et clôture d'un sprint, sortie d'une version) est dans
[`docs/backlog/README.md`](docs/backlog/README.md). En pratique, pour chaque ticket :

1. Lire le ticket dans le sprint ouvert (`docs/backlog/README.md` §1) et sa story.
2. Vérifier si `openapi.yaml` couvre le besoin. Sinon → escalade.
3. Brancher depuis `dev`, écrire le test qui échoue, puis le code.
4. Lancer le build et les tests de l'app concernée (commandes dans son `AGENTS.md` local) ;
   vérifier le chemin principal à l'écran. C'est tout ce qu'exige une PR : la recette
   approfondie se joue une fois, sur la candidate de la version (`docs/backlog/README.md`
   §4). Ce qui n'a pas été vu sur un appareil s'écrit « non vérifié sur appareil », et un
   bug trouvé en route va au backlog plutôt que de bloquer le lot.
5. Mettre à jour la checklist du sprint (pourcentage, « Reste : … ») et la doc si un
   comportement observable change, dans la même PR.
6. Reporter dans Plane tout changement de backlog fait dans `docs/` (§10).
7. Commits atomiques, messages conventionnels, PR vers `dev`.

**Ne fais jamais** : de refactor opportuniste hors du périmètre de la story ; de mise à
jour de version de dépendance non demandée ; de `git push --force` ; de modification
d'un ADR accepté.

### Branches et sorties

- `dev` est la branche d'intégration par défaut : **toute contribution passe par une
  pull request vers `dev`**. `main` ne reçoit jamais de push direct, et un commit sur
  `dev` doit être vert sans PR.
- Une sortie se prépare sur `release/<version>` : `dev → release/<version>`, la
  **recette approfondie se joue sur la candidate**, puis `release/<version> → main`.
- Après le merge de la candidate sur `main`, `main` est reportée sur `dev` pour
  récupérer les correctifs faits sur la branche de sortie.
- Un tag de version ne se pose que sur un commit dont le run CI est **vert**. Un tag
  de **pré-release** (`-rc.N`) sert à figer une candidate pour la recette
  approfondie ; un tag **final** (`vX.Y.Z`) attend que la recette de sortie le
  justifie et ne se pose jamais « au cas où ».

### Ce que la CI vérifie

Cinq workflows dans `.github/workflows/`. Les quatre premiers gardent une règle écrite ailleurs
dans ce fichier — si tu la casses, tu l'apprends sur ta pull request et pas trois
semaines plus tard :

| Workflow | Ce qu'il empêche |
|---|---|
| `contract` | Un client généré qui diverge de `openapi.yaml` (§3). Et, second job, une chaîne, un logo ou une URL de flux réelle committée (§1) |
| `api` | Un build cassé, un test rouge. La suite démarre un vrai PostgreSQL |
| `android` | Un build cassé, **et** une chaîne ajoutée en anglais sans sa traduction française : `MissingTranslation` est fatal (§5) |
| `web` | Lint, types, tests unitaires, build, Playwright — **et** une page marketing qui cesse d'être servie statiquement (`docs/architecture.md` §4) |
| `images` | Rien : il construit et publie sur GHCR les images de l'API et du site, sur un tag de version ou à la main ([`docs/ops/deploy-vps.md`](docs/ops/deploy-vps.md)) |

Le `web` est celui qu'on casse sans le voir : un `useState` dans un composant
partagé, une lecture de `cookies()` dans un layout, et la route devient dynamique
en silence. Rien dans le code ne le dit ; seule la sortie du build le montre.

---

## 8. Décisions (ADR)

`docs/adr/` contient les décisions structurantes, numérotées et datées. Un ADR accepté
ne se modifie pas : il se **remplace** par un nouvel ADR qui le supersede.

Une seule exception, et elle ne porte jamais sur la décision elle-même : une **erreur
factuelle** dans un en-tête — un ADR qui dit superseder ce qui n'a jamais existé, une
date fausse, une référence morte — se corrige par un amendement daté, écrit dans
l'en-tête, qui cite le texte remplacé et dit ce qui n'a pas bougé. Voir l'ADR 0006.
Ça reste un point d'escalade (§9) : c'est un humain qui décide, pas toi.

Ouvre un ADR quand tu veux : changer une brique de la stack, changer le modèle
d'authentification, changer la stratégie de persistance ou de cache, ou introduire une
dépendance lourde.

---

## 9. Points d'escalade obligatoires

Arrête-toi et demande à un humain si :

- la tâche implique d'ajouter du contenu, une source ou un logo de bouquet réel ;
- la tâche demande un endpoint absent de `openapi.yaml` ;
- la tâche touche au chiffrement des identifiants ou à la logique de droits d'accès ;
- la tâche implique de contourner une politique de store ;
- tu constates une incohérence entre ce fichier et le code existant.

---

## 10. Le backlog vit à deux endroits : `docs/` et Plane

Les user stories et les sprints sont décrits **deux fois** :

1. dans le dépôt — `docs/backlog/` (sprints, stories, dette), `docs/roadmap/`,
   `docs/releases/` ;
2. dans une instance **Plane locale** — `http://localhost:8585/lumo-tv`
   (workspace `lumo-tv`, projet « lumo tv », identifiant `LUMOTV`,
   id `7c52f258-8226-4f83-a956-faac0a389773`).

**Toi, agent, tu décris et tu mets à jour les deux.** Une story créée, reformulée,
replanifiée, terminée ou annulée dans `docs/` est reportée dans Plane dans la même
session de travail, et inversement. Une tâche qui ne touche qu'un seul des deux côtés
n'est pas terminée.

En cas de divergence, **le dépôt fait foi** : Plane est une copie. Tu corriges Plane
d'après `docs/`, jamais l'inverse sans l'accord d'un humain.

### Correspondance

| Dans `docs/` | Dans Plane |
|---|---|
| `docs/backlog/sprint-NN.md` | cycle « Sprint NN » |
| story, tâche de sprint, dette (`US-xx`, `Sx-yy`, `SRV-xx`, `R020-xx`, `DETTE-n`…) | work item avec `external_source=lumo-docs` et `external_id` = l'ID du dépôt |
| thème fonctionnel | module |
| document Markdown | page |
| case cochée / pourcentage de la checklist | état du work item, selon le cycle de vie de [`docs/backlog/README.md`](docs/backlog/README.md) §3 (« En recette » = livré sur `dev`, pas encore recetté sur appareil) |

Pour mettre à jour un item, **retrouve-le par son `external_id`** ; ne le recrée pas.
Les pages n'ont pas d'`external_id` : elles se retrouvent par leur nom
(`GET pages/?per_page=100`) et commencent par « Importé depuis le dépôt : `<chemin>` ».
Leur contenu est `description_html`. Aucun outil de synchronisation n'est dans le dépôt :
chaque report se fait par l'API.

### Accès à l'API

API REST : `http://localhost:8585/api/v1/workspaces/lumo-tv/projects/<id>/…`, en-tête
`X-API-Key`. Limite : 60 requêtes par minute. Depuis un script Python, appelle
`127.0.0.1` plutôt que `localhost` : sous Windows, la résolution de `localhost` coûte
environ deux secondes par requête.

La clé ne figure **pas** dans le dépôt (§5). Elle se lit dans `.env.plane`, à la racine,
gitignoré :

```
PLANE_BASE_URL=http://localhost:8585
PLANE_WORKSPACE=lumo-tv
PLANE_PROJECT_ID=7c52f258-8226-4f83-a956-faac0a389773
PLANE_API_KEY=<clé générée dans Plane : Settings → API tokens>
```

Si `.env.plane` est absent ou si Plane ne répond pas, **dis-le** dans ton compte rendu
et liste ce qui reste à reporter — ne passe pas la synchronisation sous silence.

---

## 11. Prototypes interactifs

[`docs/design/prototypes/`](docs/design/prototypes/README.md) contient des prototypes
HTML cliquables des trois surfaces : l'application TV à la télécommande, l'application
mobile, le site et l'application web dans un navigateur simulé, et les parcours
d'activation et d'ajout d'une source. Point d'entrée : `index.html`, servi en local.

**Ce qu'ils sont.** Une reproduction du comportement livré — textes de
`apps/web/src/messages/fr.json` et des `strings.xml`, codes d'erreur du contrat, états
réels — sur laquelle se posent des **propositions**, marquées comme telles (un libellé
violet « Proposition : » dans les annotations, un badge « proposition » à l'écran,
souvent derrière un état à cocher).

**Ce qu'ils ne sont pas.** Une spécification. Le code fait foi pour ce qui est livré ;
une proposition n'entre dans le produit que par un ticket (`docs/backlog/`, Plane), et
elle se retire alors du prototype ou perd son marquage.

**Règles :**

- **§1 s'applique à la lettre** : noms de chaînes générés, domaines `exemple.test` et
  `example.com`, aucun logo ni flux réel. Le job `no-content` de la CI **exclut
  `docs/**`** : rien ne te rattrapera, vérifie toi-même avant de commiter.
- Un texte repris de l'application est copié de `fr.json` ou des `strings.xml`, pas
  reformulé. Ce qui n'existe pas dans le produit est une proposition.
- On avance par étapes, chacune montrée et validée par un humain avant la suivante,
  et chaque étape se joue dans un navigateur : parcours, états, affichage étroit,
  console sans erreur.
- Quand un comportement change dans le produit, le prototype qui le montre est mis à
  jour dans la même PR, ou la PR dit qu'il ne l'est pas.

Architecture, conventions et pièges : [`docs/design/prototypes/README.md`](docs/design/prototypes/README.md).

---

## 12. Poste de développement et environnement de test

Ce qui a coûté du temps et ne se déduit pas du code.

- **Le poste est sous Windows.** Les commandes du dépôt sont écrites pour Git Bash.
  Git Bash réécrit les chemins qui commencent par `/` passés à un programme Windows :
  `MSYS_NO_PATHCONV=1` devant une commande `adb` qui cite `/sdcard/…`.
- **Une source de test qui « ne lit plus » est d'abord une affaire de DNS.** Les DNS des
  fournisseurs d'accès français bloquent certains serveurs IPTV (blocage ARCOM) : le
  serveur répond `301` vers une page de l'offre légale, le lecteur suit la redirection et
  échoue sur un format illisible. Avant de soupçonner le lecteur, compare
  `nslookup <hôte>` avec le DNS système et avec `1.1.1.1`.
- **L'ingestion refuse les adresses privées** (garde anti-SSRF). Une playlist servie
  depuis la machine (`http://host.docker.internal:…`) ne se lit que si l'API tourne avec
  `LUMO_INGEST_ALLOW_PRIVATE_HOSTS=true`, à `false` partout ailleurs. Relancer l'API avec
  ce réglage est une décision humaine : demande-la.
- **Le compte de test et ses sources ne sont jamais écrits dans le dépôt**, pas plus que
  leurs identifiants. Les sources du compte de test sont réelles : leurs noms de chaînes
  et leurs affiches n'entrent dans aucune capture (§1).
- **Une capture d'écran d'émulateur se prend l'application au premier plan.** Le lanceur
  Android TV affiche de vraies affiches de films.
- Piloter l'émulateur TV (chemin d'`adb`, `adb reverse`, paquet de debug, reprise
  quand il se fige) : [`apps/android/AGENTS.md`](apps/android/AGENTS.md) §6.
