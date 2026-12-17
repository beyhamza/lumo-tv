# Lumo TV

Lecteur IPTV multi-plateformes. L'utilisateur apporte sa propre source (M3U ou Xtream
Codes) ; Lumo ne fournit aucun contenu.

| Surface | Dossier | Stack |
|---|---|---|
| lumo-tv.com | `apps/web` | Next.js App Router |
| iptv-lumo (Android) | `apps/android/app-mobile` | Kotlin, Compose, Media3 |
| iptv-lumo-tv (Android TV) | `apps/android/app-tv` | Kotlin, Compose for TV |
| lumo-api | `apps/api` | Spring Boot, PostgreSQL |

## Par où commencer

1. **[AGENTS.md](./AGENTS.md)** — règles pour les agents IA. À lire en premier.
2. **[docs/architecture.md](./docs/architecture.md)** — vue d'ensemble technique.
3. **[docs/domain-model.md](./docs/domain-model.md)** — vocabulaire, entités, API.
4. **[docs/adr/](./docs/adr/)** — décisions structurantes et leurs raisons.
5. **[docs/backlog/README.md](./docs/backlog/README.md)** — où en est le projet, et le
   cycle de vie des tickets.

Plan complet de la documentation : **[docs/README.md](./docs/README.md)**.

## Règles qui cassent le projet si on les ignore

1. `packages/contracts/openapi.yaml` fait foi. On ne modifie pas un type sans passer par lui.
2. Aucune chaîne, aucun logo de bouquet, aucune URL de flux réelle dans le dépôt.
3. Les droits d'accès sont calculés côté serveur, jamais demandés à un store.

## Structure

```
lumo-tv/
├─ apps/
│  ├─ android/           # projet Gradle unique, 2 modules applicatifs
│  ├─ web/               # Next.js (App Router)
│  └─ api/               # Spring Boot
├─ packages/
│  └─ contracts/         # openapi.yaml + génération des trois clients
├─ docs/                 # architecture, ADR, backlog, design, roadmap, releases, ops
├─ deploy/               # pile de production (VPS)
├─ .github/workflows/    # contract, api, android, web, images
├─ docker-data/          # état des conteneurs, sur disque et gitignoré
└─ docker-compose.yml    # postgres + api en local
```

La 0.2.0 est publiée (accueil, sources, Direct et Guide, recherche). La 0.3.0
(Ma liste, Continuer, lecteur et réglages) et la 0.4.0 (Picture-in-Picture,
Chromecast, préparation Google Play) sont sur `dev` et se qualifient ensemble en
sprint 17 — état détaillé dans le [backlog](./docs/backlog/README.md). Commandes de build et conventions propres à chaque
application dans son `AGENTS.md` : [`apps/api`](./apps/api/AGENTS.md),
[`apps/web`](./apps/web/AGENTS.md), [`apps/android`](./apps/android/AGENTS.md).

## Le contrat d'API

`packages/contracts/openapi.yaml` est écrit à la main et fait foi. Les trois clients
en sont **générés**, jamais l'inverse, et le code généré est committé : la CI le
régénère et échoue à la moindre différence (ADR 0001).

```bash
npm ci --prefix packages/contracts
```

```bash
npm --prefix packages/contracts run generate
```

Après toute modification du contrat, régénère et committe le résultat avec le
contrat. Détail du pipeline : [packages/contracts/README.md](./packages/contracts/README.md).

## Environnement local

PostgreSQL 16 + `lumo-api`, avec healthchecks. Le web et Android tournent nativement
et pointent vers `http://localhost:8080` (`10.0.2.2:8080` depuis l'émulateur Android).

```bash
cp apps/api/.env.example apps/api/.env
```

Renseigne au minimum `LUMO_JWT_SECRET` et `LUMO_ENCRYPTION_MASTER_KEY` — la stack
refuse de démarrer sans eux, plutôt que de tourner sur une clé connue de tous.

```bash
docker compose --env-file apps/api/.env up -d
```

L'état de la base vit dans `./docker-data/postgres`, pas dans un volume Docker :
`ls` le montre, `rm -rf docker-data` le remet à zéro, et un clone neuf démarre
vide. `POSTGRES_PASSWORD` n'est lu qu'au tout premier démarrage — le changer
ensuite ne change rien tant que ce répertoire existe.

Chaque application a son propre modèle d'environnement, chaque variable commentée :
[`apps/api/.env.example`](./apps/api/.env.example),
[`apps/web/.env.example`](./apps/web/.env.example),
[`apps/android/.env.example`](./apps/android/.env.example).
Les `.env` réels sont gitignorés et ne sont jamais committés.

## Licence

Propriétaire — tous droits réservés. Voir [LICENSE](./LICENSE).
