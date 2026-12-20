# US-029 — Trier les films et les séries

Statut : `Backlog`, ouverte le 20/12/2026 (S20-00). Version cible : à fixer (après la 0.5.0).
Surfaces : contrat, API, puis Android TV (grilles de S20-01), Android mobile et web.
Origine : [S20-00](../sprint-20.md), décision du 20/12/2026 dans
[`DECISIONS-PRODUIT.md`](../DECISIONS-PRODUIT.md).

## Besoin

En tant qu'utilisateur devant un catalogue de plusieurs milliers de films, je veux voir d'abord
ce qui vient d'arriver, ou ranger la grille par année ou par titre, afin de trouver quelque chose
à regarder sans faire défiler tout le catalogue dans l'ordre du fournisseur.

## Ce qui manque aujourd'hui (constat de S20-00)

- `GET /sources/{id}/vod` et `GET /sources/{id}/series` n'ont **aucun paramètre de tri** ; l'ordre
  est fixe : catégorie, puis `position`, puis nom.
- **Aucune date d'ajout** n'est stockée ni exposée : l'ingestion Xtream ne lit pas le champ
  d'ajout que donnent `get_vod_streams` et `get_series`.
- `rating` est une chaîne recopiée telle quelle (`7.4`, `PG-13`, `★★★★`) : « Les mieux notés »
  n'a pas de sens sans décider ce que le fournisseur voulait dire, ce que le contrat refuse.

## Critères d'acceptation

- Le contrat ajoute un paramètre `sort` aux deux listes, avec au moins « ajoutés récemment »,
  « année » et « titre » ; l'ordre par défaut reste celui d'aujourd'hui.
- « Ajoutés récemment » repose sur une date d'ajout tirée de la source quand elle en donne une ;
  un titre sans date passe après ceux qui en ont, et le contrat le dit.
- La pagination reste stable : deux pages d'un même tri ne se recouvrent pas.
- Une source M3U, qui ne donne pas de date, trie quand même par année et par titre.
- Pas de tri par note tant que `rating` reste une chaîne libre.

## Hors périmètre

Le tri par note ; le tri des chaînes ; un tri calculé côté client sur une liste paginée.
