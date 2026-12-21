# US-030 — Chercher ce qui passe en ce moment

Statut : `Backlog`, ouverte le 21/12/2026 (S21-01). Version cible : à fixer (après la 0.5.0).
Surfaces : contrat, API, puis Android TV (recherche de S21-01), Android mobile et web.
Origine : [S21-01](../sprint-21.md), décision du 21/12/2026 dans
[`DECISIONS-PRODUIT.md`](../DECISIONS-PRODUIT.md).

## Besoin

En tant qu'utilisateur qui cherche un match ou une émission, je veux taper son nom et voir les
chaînes qui le diffusent en ce moment, afin de le regarder sans parcourir le guide chaîne par
chaîne.

## Ce qui manque aujourd'hui (constat de S21-01)

- Le contrat ne sait chercher que dans les **noms** de chaînes, de films et de séries (`q`).
- Le guide se lit par chaîne : `GET /channels/{id}/epg`, ou `GET /sources/{id}/epg` pour
  **100 chaînes au plus** par appel. Une source réelle en compte des dizaines de milliers : un
  client ne peut pas chercher dans le guide de toute la source sans des centaines d'appels.
- Le prototype TV dessine pourtant un filtre « À l'antenne » dans la recherche.

## Critères d'acceptation

- Le contrat ajoute une recherche dans les programmes **en cours** d'une source (titre du
  programme, insensible à la casse et aux accents comme `q`), paginée, qui renvoie la chaîne et
  le programme avec ses horaires.
- Elle lit le guide déjà importé par le serveur : elle ne contacte jamais le fournisseur.
- Une source sans guide importé répond une liste vide, pas une erreur, et le client n'affiche
  pas le filtre.
- La recherche TV affiche le filtre « À l'antenne » et son compte, comme les trois autres.

## Hors périmètre

La recherche dans les programmes à venir ou passés ; le rappel d'un programme.
