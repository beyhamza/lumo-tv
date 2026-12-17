# CLAUDE.md

Les instructions de ce dépôt sont centralisées dans **[AGENTS.md](./AGENTS.md)**.

Lis-le intégralement avant toute modification, ainsi que le `AGENTS.md` local de
l'application sur laquelle tu interviens (`apps/android/`, `apps/web/`, `apps/api/`).

Rappel des trois règles qui cassent le projet si on les ignore :

1. `packages/contracts/openapi.yaml` fait foi. On ne modifie pas un type côté client
   ou serveur sans passer par lui.
2. Aucune chaîne, aucun logo de bouquet, aucune URL de flux réelle dans le dépôt —
   fixtures et captures d'écran comprises.
3. Les droits d'accès (`Entitlement`) sont calculés côté serveur. Un client ne demande
   jamais au store s'il est premium.

Et deux habitudes que la revue rattrape trop tard :

4. Un changement de backlog se fait dans `docs/backlog/` **et** dans Plane, dans la même
   session (AGENTS.md §10). Le cycle de vie d'un ticket est dans
   [`docs/backlog/README.md`](./docs/backlog/README.md).
5. Les prototypes de `docs/design/prototypes/` suivent la règle 2 comme le reste ; la CI
   ne les contrôle pas (AGENTS.md §11).
