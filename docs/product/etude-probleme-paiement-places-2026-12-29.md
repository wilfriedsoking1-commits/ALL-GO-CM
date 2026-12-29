# Étude — Problème visé, paiement et places restantes

**Date :** 29 décembre 2026
**Statut :** proposition à discuter avant de figer le cadrage
**Complète :** `docs/product/cadrage-mvp-agences-2026-12-29.md` (§1 et §5)
**Sources :** `docs/10-extension-agences-recus.md`, `docs/01-cahier-des-charges.md`,
`docs/integration/limites-et-evolutions.md`, `database/migrations/005_schema_reservations.sql`,
le code serveur et les documents du dépôt.

Ce n'est pas une étude de marché. Aucune agence réelle n'a été consultée. C'est un
raisonnement produit, appuyé sur ce que le dépôt contient déjà. Il sert à répondre à
trois questions et à choisir une règle commune.

---

## 1. Les trois questions

1. Les compagnies ont déjà leur réservation en ligne, le paiement et le reçu.
   Qu'apporte notre application ?
2. Notre application ne prend pas le paiement. Comment le dire, et jusqu'où ?
3. Les places sont aussi vendues ailleurs. Comment compter les places restantes ?

---

## 2. Réponse courte

- **Nous ne remplaçons pas le système d'une compagnie.** Nous servons un voyageur qui ne
  sait pas quelle agence vend son trajet, à quelle heure, à quel prix, ni laquelle est
  proche de lui. Il garde une place avant de se déplacer. Il paie à l'agence.
- **Le paiement en ligne est un autre métier.** Il demande un contrat Mobile Money, une
  réconciliation, des remboursements et des rappels HTTPS. Ce n'est pas faisable dans le
  temps restant et ça ne sert pas l'objectif technique du projet. Nous ne le simulons pas.
- **Nous ne pouvons pas connaître les places vendues ailleurs.** Au MVP, les agences sont
  fictives et ne vendent que dans ALL-GO : le stock affiché est donc exact pour notre seul
  canal. En réel, il faudrait un quota de places alloué par l'agence. Nous n'affichons
  jamais « places restantes dans le bus » sans source réelle.

---

## 3. Notre place à côté des systèmes existants

### 3.1 Ce que fait déjà une compagnie

Une compagnie de transport (avion, bus, train) qui a son propre système sait réserver,
encaisser et délivrer un reçu. Ce système sert **ses** places, sur **son** canal. Il est
complet pour elle. On ne peut pas, et on ne veut pas, le « supprimer ».

### 3.2 Le problème que nous visons

> Un voyageur à Yaoundé ne sait pas quelle agence vend son trajet, à quelle heure, à quel
> prix, ni laquelle est proche de lui. Il veut garder une place avant de se déplacer,
> sans payer en ligne.

Précisions :

- Le problème n'est pas « les compagnies n'ont pas de système ». Le problème est que
  chaque système sert son propre canal, et que le voyageur doit comparer plusieurs
  agences qui ne partagent pas leur information.
- **Hypothèse à valider** : toutes les agences n'ont pas leur propre système de
  réservation en ligne. Le MVP vise aussi ces agences-là.
- Le trajet de démonstration est Yaoundé → Douala, avec plusieurs agences fictives dans
  plusieurs quartiers réels de Yaoundé.

### 3.3 Notre spécificité

1. **La proximité.** L'application montre l'agence la plus proche, avec la distance à vol
   d'oiseau et un lien vers le quartier dans Google Maps.
2. **La comparaison entre agences.** Pour un même trajet, le voyageur voit l'heure, la
   catégorie, le prix et les places de plusieurs agences au même endroit.
3. **La pré-réservation fiable sur un réseau qui perd des messages.** Référence unique,
   reprise après réponse perdue, aucune double réservation, aucune survente de notre
   stock.
4. **La preuve technique.** Le projet est académique. Il démontre un transport UDP borné,
   un codec JSON strict, DTLS, l'idempotence et l'anti-survente en base. Cette preuve
   reste valable même si le modèle commercial n'est pas encore validé.

Notre différence n'est donc **pas** « mieux réserver » ni « payer en ligne ». C'est
« trouver la bonne agence, comparer, et garder une place de façon fiable ».

### 3.4 Ce que nous ne sommes pas

- Nous ne remplaçons pas le système d'une compagnie.
- Nous ne sommes pas une billetterie payante.
- Nous ne sommes pas un système de stock en temps réel de toutes les agences.
- Nous ne sommes pas un produit prêt à vendre : aucun partenariat n'est signé et les
  données sont fictives. Un vrai produit demanderait 2 ou 3 agences partenaires, un quota
  de places et l'engagement de consulter les réservations reçues.

| | Système d'une compagnie | ALL-GO (MVP) |
|---|---|---|
| Places | Les siennes | Celles de notre canal de démonstration |
| Paiement | En ligne | Aucun : paiement à l'agence |
| Reçu | Preuve de paiement | Reçu de réservation, mention « Non payé » |
| Données | Réelles | Fictives et étiquetées |
| But | Vendre des billets | Démontrer le parcours et la fiabilité réseau |

---

## 4. Le paiement

### 4.1 Réserver n'est pas payer

C'est déjà la règle écrite dans `docs/10-extension-agences-recus.md` : « réservation
confirmée et paiement confirmé sont deux états différents ». Le schéma prévoit
`payment_state` avec `UNPAID`, `PAID`, `REFUNDED`. Aujourd'hui, aucun parcours ne permet
de passer à `PAID` : toutes les réservations créées restent `UNPAID`.

### 4.2 Deux lectures de « sans paiement en ligne »

- **Lecture A — retenue.** L'application n'encaisse pas. Elle met une place de côté. Le
  voyageur règle à l'agence, en espèces ou par le Mobile Money de l'agence. On ne
  supprime pas le paiement : **on le déplace au guichet**.
- **Lecture B — écartée.** L'application dispense le voyageur de payer. C'est faux : tant
  qu'on n'encaisse pas, il paie toujours. Et si une agence exige un paiement en ligne,
  notre application ne peut pas s'y substituer.

Il faut donc dire « pré-réservation » ou « réservation non payée », jamais « billet
payé ».

### 4.3 Pourquoi nous n'intégrons pas Mobile Money

- Il faut un compte marchand et un contrat par agence, avec des secrets à protéger.
- Le paiement est asynchrone : il faut confirmer, réconcilier, gérer les échecs.
- Les rappels du prestataire passent par HTTPS, hors de notre transport UDP.
- Il faut gérer les remboursements, les litiges, les frais et la conformité.
- Et surtout : cela ne change rien à la preuve technique que le projet doit apporter.

Conclusion : le paiement reste hors MVP. Il ne doit pas être « simulé comme réussi ».

### 4.4 Conséquence sur les mots et sur le PDF

- Le PDF s'appelle **« reçu de réservation »**, pas « preuve de paiement ».
- Il porte la mention **« Non payé — à régler à l'agence »**.
- L'état de paiement affiché vient du serveur (`UNPAID`).
- Aucun écran ni aucun document ne dit « payé » sans un encaissement réel.

---

## 5. Les places restantes

### 5.1 Le fait

Notre base ne voit que les réservations prises dans **notre** application. Les ventes au
guichet, par téléphone ou sur un autre site sont invisibles. Donc :

`places_dispo = capacité − nos réservations` **n'est pas** le stock réel du bus.

Le risque n'est pas que le chiffre monte : c'est qu'il reste **trop haut**.
L'application peut afficher 20 places alors que le bus est complet. Diminuer notre
compteur est correct pour nos propres ventes, pas pour celles des autres.

### 5.2 Quatre modèles

| Modèle | Qui vend ? | Ce que signifie le stock | Risque | Verdict |
|---|---|---|---|---|
| **1. Canal unique** | L'agence fictive ne vend que via ALL-GO | Capacité − nos réservations | Aucun sur notre canal | **Retenu pour le MVP** |
| **2. Quota alloué** | L'agence vend ailleurs et réserve N places à ALL-GO | Quota − nos réservations | Le bus peut être complet ailleurs ; nous ne le savons pas | **Évolution réaliste** |
| **3. Lecture du système de l'agence** | L'agence vend partout ; ALL-GO lit son stock | Stock réel du bus | Demande une API et un partenariat | Hors de portée |
| **4. Saisie manuelle** | Le manager met le stock à jour à la main | Stock estimé | Périmé, risque de survente | Rejeté |

Détail du modèle 2 : l'agence réserve par exemple 10 places sur 70 à ALL-GO. Quand les
10 sont vendues, l'écran dit « Complet sur ALL-GO — l'agence peut encore avoir des
places ». Le serveur ne peut jamais vendre plus que le quota. C'est le modèle habituel
d'un revendeur : il ne voit que son propre stock.

### 5.3 Ce que nous affichons

- **MVP (modèle 1)** : « places disponibles » avec le bandeau « Données de
  démonstration ». Dans une évolution réelle, le libellé devient « places ALL-GO ».
- **Quota épuisé** : « Complet sur ALL-GO — l'agence peut encore avoir des places ».
- **Interdit** : « il reste X places dans le bus », sauf si une source réelle le confirme.
- Dans le modèle 2, il faut un champ distinct pour le **quota alloué**. On ne réutilise
  pas la capacité totale du bus pour compter nos ventes.

### 5.4 Ce que le serveur garantit, et ce qu'il ne garantit pas

**Il garantit :**

- ne jamais vendre au-delà de notre stock ;
- ne jamais rendre le stock négatif ;
- une seule victoire quand deux clients prennent la dernière place ;
- une place rendue une seule fois après annulation.

**Il ne garantit pas :**

- une place dans le bus si le voyageur n'est pas passé par notre canal ;
- la disponibilité réelle chez l'agence.

Le stock réel appartient à l'agence. Un revendeur ne voit que son quota.

---

## 6. Sans paiement, une réservation bloque une place

### 6.1 Le problème

Si rien n'expire, un voyageur peut réserver une place et ne jamais payer. En démonstration
(agences fictives, faible volume), c'est acceptable. En réel, cela bloque des places.

### 6.2 Règle MVP proposée

Une réservation `CONFIRMED` bloque la place jusqu'à son annulation ou jusqu'au départ.
Il n'y a **pas d'expiration automatique** au MVP. Cela ne demande aucun changement de
schéma : les états prévus sont `CONFIRMED`, `CANCELLED`, `DEPARTED` (migration 005), et
aucune action ne permet de marquer un paiement. La limite est écrite dans le cadrage
(§5) et dite à la démonstration.

### 6.3 Évolution réaliste (v2, pas maintenant)

La réservation serait « en attente » pendant une durée limitée (par exemple 2 heures, ou
jusqu'à une heure avant le départ). Le manager confirme le paiement au guichet. Sinon,
la réservation expire et la place revient une seule fois. Cela demande un état
supplémentaire, une action manager « marquer payé » et des tests. Ce n'est pas dans le
MVP.

---

## 7. Décisions proposées

Chaque ligne a une proposition par défaut. Si personne ne contredit, elle devient la
règle écrite.

| # | Sujet | Proposition par défaut |
|---|---|---|
| 1 | **Positionnement** | Guichet mobile de proximité et de pré-réservation. Pas un concurrent des billetteries des compagnies. |
| 2 | **Paiement** | Aucun paiement en ligne au MVP. Toute réservation est « Non payé ». On ne simule jamais `PAID`. |
| 3 | **Stock affiché** | MVP : stock de notre seul canal (agences fictives, ventes uniquement dans ALL-GO). Réel : quota alloué, affiché « places ALL-GO ». Jamais « places du bus » sans source réelle. |
| 4 | **Réservation non payée** | Une réservation confirmée bloque la place jusqu'au départ ou à l'annulation. Pas d'expiration au MVP ; l'expiration est une évolution v2. |
| 5 | **Stock manuel** | Aucune saisie manuelle du stock par le manager au MVP. |
| 6 | **Vocabulaire** | « Pré-réservation non payée », « reçu de réservation », « places ALL-GO ». Jamais « billet payé » ni « preuve de paiement ». |

---

## 8. Limites de cette étude

- Elle s'appuie sur les documents et le code du dépôt, pas sur une enquête de terrain.
- Elle ne chiffre pas de marché et ne décide pas d'un modèle économique.
- Elle ne remplace pas la décision des trois membres sur le positionnement. Elle rend
  ce choix explicite pour éviter de promettre ce que l'application ne peut pas tenir.
