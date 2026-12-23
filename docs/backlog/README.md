# Backlog — point d'entrée

Ce fichier dit **où en est le projet** et **comment un ticket vit**, de l'idée à la sortie.
Il remplace les conventions dispersées dans les anciens sprints et dans `docs/agents/`
(archivé). En cas de doute, il fait foi pour le processus ; `AGENTS.md` fait foi pour les
règles techniques.

État relu le **17 décembre 2026**.

---

## 1. Où on en est

| Version | Contenu | État |
|---|---|---|
| **0.2.0** | Accueil, sources, Direct et Guide, recherche (S8 → S10-bis) | **Publiée** le 14/10/2026, tag `v0.2.0` sur `main` |
| **0.3.0** | Ma liste, Continuer, lecteur et réglages (S11 → S13) | Code sur `dev`, **jamais publiée seule** ; recette groupée en S17 |
| **0.4.0** | Picture-in-Picture, Chromecast, préparation Google Play (S15 → S17) | En cours : code sur `dev`, branche `release/0.4.0`, test fermé Play ouvert |
| **0.5.0** | Application TV au rendu du prototype (S18 → S21) | Cadrage validé le 17/12/2026 (S18-00), sprints prévus |

### Sprints ouverts

| Sprint | Objet | Avancement |
|---|---|---|
| [S16](sprint-16.md) | Chromecast | ≈ 85 % — code livré ; ne reste que l'essai sur un vrai Chromecast (→ S17-02) |
| [S16-bis](sprint-16-bis.md) | Préparer le test Google Play | ≈ 73 % — restent surtout des décisions et actions de Hamza |
| [S17](sprint-17.md) | Qualification 0.4.0 | Prévu, 0 % |
| [S18](sprint-18.md) | TV : fondations et coque (0.5.0) | Ouvert le 17/12/2026, ≈ 81 % — cadrage fait ; S18-01 à S18-04 livrés, en recette ; accueil (S18-05) à 90 %, rangées du direct et du catalogue à relire ; Retour et « Quitter » (S18-06) livré, en recette |
| [S19](sprint-19.md) | TV : Direct et lecteur direct (0.5.0) | Ouvert le 19/12/2026, ≈ 81 % — les cinq tickets livrés sur `dev`, en recette |
| [S20](sprint-20.md) | TV : films, séries et lecteur film (0.5.0) | Ouvert le 20/12/2026, ≈ 88 % — contrat vérifié (S20-00), grilles Films et Séries (S20-01), fiche film (S20-02), fiche série (S20-03) et lecteurs film et épisode (S20-04) livrés, en recette |
| [S21](sprint-21.md) | TV : recherche, bibliothèque, réglages et finitions (0.5.0) | Ouvert le 21/12/2026, ≈ 88 % — recherche insensible aux accents (S21-00), recherche TV au clavier à l'écran (S21-01), Ma bibliothèque en trois onglets (S21-02), réglages restylés (S21-03), activation, états vides et erreurs (S21-04), documentation et prototype (S21-05) livrés, en recette ; « À l'antenne » devient US-030 |

### Sprints prévus

| Sprint | Objet | Version |
|---|---|---|
| — | Aucun : S21 est le dernier sprint écrit de la 0.5.0 | — |

Ce qui attend une décision ou une action de Hamza est regroupé dans S16-bis (S16B-00,
S16B-03, S16B-05, S16B-06, S16B-08) et S17-00 (0.3.0 seule ou dans la 0.4.0).

### Autres documents vivants

- [`DECISIONS-PRODUIT.md`](DECISIONS-PRODUIT.md) — une ligne datée par arbitrage.
- [`dette.md`](dette.md) — ce qui devra être fait et n'a pas de date. Relu à chaque ouverture de sprint.
- [`stories/`](stories/) — les user stories `US-017` → `US-030` (les précédentes vivent dans les sprints 1 à 7).
- [Roadmap 0.4.0](../roadmap/0.4.0/README.md) — la version en cours.
- [Roadmap 0.5.0](../roadmap/0.5.0/README.md) — la suivante, proposée : la TV au rendu du prototype.

### Archives

Les sprints **0 à 15** sont clos. Ils restent à leur place, parce que le code, les ADR et
les rapports de recette les citent par leur chemin ; chacun porte un bandeau « Archivé ».
On ne les met plus à jour : un report se fait dans le sprint ouvert, pas dans l'ancien.

| Sprints | Version | Fichiers |
|---|---|---|
| S0 → S7 | 0.1.0 (verticale, catalogue, EPG) | [`sprint-01`](sprint-01.md) → [`sprint-07`](sprint-07.md), avec leurs `-demo` et `-recette` |
| S8 → S10-bis, S14 | 0.2.0 | [`sprint-08`](sprint-08.md), [`sprint-09`](sprint-09.md), [`sprint-10`](sprint-10.md), [`sprint-10-bis`](sprint-10-bis.md), [`sprint-14`](sprint-14.md) |
| S11 → S13 | 0.3.0 | [`sprint-11`](sprint-11.md), [`sprint-12`](sprint-12.md), [`sprint-13`](sprint-13.md) |
| S15 | 0.4.0 | [`sprint-15`](sprint-15.md) |

---

## 2. Les identifiants

Un identifiant ne se réutilise jamais, même pour un ticket annulé.

| Type | Format | Exemple | Où il vit |
|---|---|---|---|
| Story (besoin utilisateur) | `US-NNN` — prochaine : **`US-031`** | `US-030` | `stories/US-NNN-slug.md` |
| Tâche de sprint | `S<sprint>-<nn>` — `S<sprint>-00` = cadrage/décisions | `S16-03` | ligne de la checklist du sprint |
| Bug | `BUG-<tâche ou sprint>-<nn>` | `BUG-S11-06-09` | ligne de la checklist du sprint qui le corrige, ou section « Bugs » de [`dette.md`](dette.md) s'il attend |
| Dette | `DETTE-n` | `DETTE-1` | [`dette.md`](dette.md) |

**Pas de nouveaux sprints « -bis ».** Un sprint inséré prend le numéro suivant libre ;
l'ordre de passage est donné par la roadmap, pas par le numéro. Le dernier sprint
ouvert est **S21** (21/12/2026) ; le prochain numéro libre est **S22**.

---

## 3. Le cycle de vie d'un ticket

```
Backlog ─► Todo ─► In Progress ─► En recette ─► Done
                                     │
   (à tout moment) ─► Cancelled      └─► rouvert : In Progress
```

| État (Plane) | Veut dire | Qui l'y met | Condition de sortie |
|---|---|---|---|
| `Backlog` | Le besoin est écrit, pas encore prêt | quiconque l'écrit | Critères d'acceptation vérifiables, surfaces nommées, contrat vérifié (`openapi.yaml` couvre le besoin, ou une tâche de contrat existe) |
| `Todo` | Prêt, affecté à un sprint ouvert | à l'ouverture du sprint | Le travail commence |
| `In Progress` | Une branche existe, puis une PR vers `dev` (CI, relecture) | qui code | PR fusionnée, CI verte |
| `En recette` | **Livré** : sur `dev`, mais pas encore vu sur un vrai appareil | qui fusionne | Recette sur appareils réels jouée (§4) |
| `Done` | **Fait** : livré et recetté | après la recette | — |
| `Cancelled` | Abandonné ou remplacé | décision de Hamza | Une ligne dans `DECISIONS-PRODUIT.md` qui dit pourquoi et ce qui le remplace |

Ces six états sont ceux du projet Plane ; il n'y a pas d'état de relecture séparé, une
PR ouverte est suivie sur GitHub.

Dans la checklist d'un sprint : `- [ ]` avec un **pourcentage** et une ligne « Reste : … »
tant que ce n'est pas `Done` ; `- [x]` seulement à `Done`. Un code qui existe n'est pas
un ticket fini.

---

## 4. Définition de fini — deux niveaux

Mode de travail en vigueur depuis le 15/10/2026 : on livre vite, la recette approfondie
est **groupée avant chaque sortie**, les bugs non bloquants vont au backlog.

**Livré** (`En recette`) — à chaque PR :

- tests automatisés de la logique métier, CI verte sur les quatre workflows ;
- chemin principal vérifié à l'écran (émulateur ou navigateur), ce qui n'a pas pu l'être
  est écrit « non vérifié sur appareil » ;
- chaînes FR et EN, aucun contenu réel (AGENTS.md §1) ;
- checklist du sprint, doc touchée et Plane mis à jour **dans la même PR / session**.

**Fait** (`Done`) — à la recette groupée de la version :

- joué sur un vrai téléphone, une vraie TV à la télécommande et un navigateur, selon les
  surfaces du ticket ;
- rapport court versé dans `docs/releases/<version>/qa-evidence/<id>-<objet>-<date>/RAPPORT.md` ;
- un défaut trouvé devient un `BUG-…` : bloquant → corrigé avant la sortie ; sinon → backlog.

---

## 5. Le cycle de vie d'un sprint

**Ouverture**

1. Relire [`dette.md`](dette.md).
2. Créer `sprint-NN.md` d'après le modèle (§7), avec la sélection de tickets `Todo`.
3. Une ligne dans `DECISIONS-PRODUIT.md` : « Sprint NN ouvert », objectif en une phrase.
4. Créer le cycle « Sprint NN » dans Plane et y affecter les tickets.

**Pendant** — la checklist et l'avancement global se mettent à jour dans le même commit
que le travail.

**Clôture**

1. Statut : `clos le JJ/MM/AAAA à ≈ X %`.
2. Tout ce qui n'est pas `Done` est **reporté nommément** : vers un sprint ouvert, vers la
   recette groupée de la version, ou vers `dette.md`. Rien ne glisse en silence.
3. Ajouter le bandeau d'archive en tête du fichier et déplacer la ligne dans le tableau
   « Archives » ci-dessus.
4. Une ligne dans `DECISIONS-PRODUIT.md` ; clore le cycle Plane.

---

## 6. Le cycle de vie d'une version

1. **Cadrage** : `docs/roadmap/<version>/README.md` — objectif, stories, découpage en
   sprints, hors périmètre. Validé par Hamza.
2. **Sprints** de fonctionnalités, PR vers `dev`.
3. **Candidate** : `dev → release/<version>`, tag `v<version>-rc.N` sur un commit vert.
4. **Recette groupée** sur la candidate (§4 « Fait »), correctifs sur `release/<version>`.
5. **Sortie** : notes dans `docs/releases/<version>/RELEASE-NOTES.md`, section du
   [`CHANGELOG.md`](../../CHANGELOG.md), `release/<version> → main`, tag `v<version>`,
   puis `main → dev`.

Le détail des branches et des tags est dans [`AGENTS.md`](../../AGENTS.md) §7.

---

## 7. Modèles

### Sprint

```markdown
# Sprint NN — Titre

Statut : **ouvert le JJ/MM/AAAA**, version **X.Y.Z**. Taille relative : S | M | L.
Référence : [roadmap X.Y.Z](../roadmap/X.Y.Z/README.md).

## Avancement

- [ ] SNN-00 — cadrage — 0 %
- [ ] SNN-01 — … — 0 %

**Avancement global ≈ 0 %**.

## Objectif

Une phrase, du point de vue de l'utilisateur.

## Tâches

| ID | Travail | Surfaces / dépendance |
|---|---|---|

## Démo et sortie

Ce qu'on doit pouvoir montrer à la fin.
```

### Story

```markdown
# US-NNN — Titre

Statut : <état Plane>. Version cible : X.Y.Z (sprint NN).
Surfaces : web | Android mobile | Android TV | API

## Besoin

En tant que …, je veux …, afin de …

## Critères d'acceptation

- Étant donné …, quand …, alors …

## Hors périmètre
```

### Bannière d'archive (sprint clos)

```markdown
> **Archivé** — sprint clos le JJ/MM/AAAA. Document historique, plus mis à jour.
> État courant et reports : [backlog](README.md).
```

---

## 8. Plane

Le backlog est recopié dans le Plane local (`AGENTS.md` §10) : un work item par
identifiant (`external_id`), un cycle par sprint. **Le dépôt fait foi.** Toute
modification d'état faite ici est reportée dans Plane dans la même session ; si Plane
ne répond pas, le compte rendu le dit et liste ce qui reste à reporter.
