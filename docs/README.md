# docs — plan de la documentation

Relu le 17 décembre 2026. Pour savoir **où en est le projet** et **comment un ticket
avance**, commence par le [backlog](backlog/README.md).

| Dossier / fichier | Contenu | Statut |
|---|---|---|
| [`backlog/README.md`](backlog/README.md) | État des versions et des sprints, cycle de vie des tickets, définition de fini, modèles | **Vivant — point d'entrée** |
| [`backlog/`](backlog/) | Sprints, [stories](backlog/stories/), [décisions produit](backlog/DECISIONS-PRODUIT.md), [dette](backlog/dette.md) | Sprints 16, 16-bis, 17 vivants ; 0 → 15 archivés sur place |
| [`architecture.md`](architecture.md) | Vue d'ensemble technique, zones du site web | Vivant |
| [`domain-model.md`](domain-model.md) | Vocabulaire, entités, règles de chiffrement | Vivant |
| [`adr/`](adr/) | Décisions techniques numérotées. Une ADR acceptée ne se modifie pas : elle se remplace | Vivant (0014 et 0015 encore à l'état proposé) |
| [`design/`](design/README.md) | Spécifications d'écran dérivées des maquettes, carte de focus TV, système de design, [prototypes cliquables](design/prototypes/README.md) des trois surfaces | Vivant ; `design/0.2.0/` décrit des écrans livrés et reste la référence de leur comportement |
| [`roadmap/`](roadmap/) | Cadrage d'une version : [0.4.0](roadmap/0.4.0/README.md) en cours, [0.5.0](roadmap/0.5.0/README.md) proposée, [0.2.0](roadmap/0.2.0/README.md) historique (ses `decisions.md` sont citées par le code) | 0.4.0 vivant |
| [`releases/`](releases/) | Par version : notes de sortie, matrice de recette, preuves (`qa-evidence/`), dossier Google Play (`0.4.0/play/`) | Un dossier par version, figé après sa sortie |
| [`ops/deploy-vps.md`](ops/deploy-vps.md) | Mise en ligne et mise à jour de la pile de production | Vivant |
| [`archive/`](archive/README.md) | Organisation à quatre agents, prompts d'initialisation | Retiré, ne pas suivre |

Règles transverses (langue, contrat d'abord, aucun contenu réel) : [`AGENTS.md`](../AGENTS.md).
