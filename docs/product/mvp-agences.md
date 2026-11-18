# MVP Agences — spécification fonctionnelle
Version 2.0 — 18 novembre 2026. Ce document fixe le périmètre fonctionnel du MVP.
Il remplace les exclusions antérieures du cahier des charges v1 concernant la recherche
géographique et les reçus (voir docs/10 pour la transition).

## 1. Public cible

Voyageur qui souhaite réserver un trajet interurbain au Cameroun (ex. Yaoundé → Douala)
en trouvant la bonne agence, le bon départ, le meilleur prix.

## 2. Parcours utilisateur principal (scénario de démonstration)

| Étape | Action utilisateur | Résultat attendu |
|---|---|---|
| 1 | Saisit la ville de départ (Yaoundé) et la destination (Douala), optionnellement la date | Liste des agences et départs correspondants |
| 2 | Autorise la géolocalisation ou saisit manuellement sa position | Agences classées par distance à vol d'oiseau, distance affichée en km |
| 3 | Consulte les départs disponibles : heure, catégorie, places restantes, prix XAF | Écran comparatif des offres |
| 4 | Sélectionne une agence et un départ, renseigne ses informations passager | Formulaire de réservation |
| 5 | Confirme la réservation | Référence unique de billet affichée, état CONFIRMÉ |
| 6 | Consulte ses réservations / son billet | Billet numérique consultable, reçu téléchargeable en PDF |
| 7 | Annule la réservation (si CONFIRMÉ et avant le départ) | État CANCELLED, place restituée, statut idempotent |

## 3. Fonctions du MVP (F01–F07)

### F01 — Recherche de trajets
**Entrée** : ville de départ, ville de destination, date optionnelle.
**Sortie** : liste paginée des départs disponibles pour ce trajet.
**Règles** :
- Uniquement les départs `OPEN` (pas `DEPARTED`, `CANCELLED` ni `FULL`).
- Filtre par date : si date saisie, n'afficher que les départs de cette date.
- Pagination : `limit` ≤ 10 par défaut, `cursor` pour la suite.
- Si aucun résultat : état vide explicite, pas d'erreur.

### F02 — Recherche d'agences
**Entrée** : ville, quartier ou coordonnées GPS (lat/lon), service optionnel.
**Sortie** : liste paginée des agences avec nom, ville, distance calculée (si GPS fourni), services.
**Règles** :
- La distance est **à vol d'oiseau** (formule de Haversine via `LocationPolicy.distanceKm`)
  et est affichée comme telle, jamais comme temps de trajet ou distance routière.
- Si la géolocalisation est refusée : choix manuel de ville/quartier, aucune distance calculée.
- Les agences `active = false` ne sont pas affichées.

### F03 — Proximité géographique
- Demande d'autorisation GPS uniquement au moment de la recherche d'agences proches.
- La position n'est **jamais stockée** dans les logs ni dans l'historique par défaut.
- Repli manuel obligatoire : si la permission est refusée ou le GPS indisponible,
  l'utilisateur peut saisir sa ville et son quartier.
- Le classement par distance n'implique pas le prix le plus bas ; l'UI doit le mentionner.

### F04 — Comparaison des prix
- Les prix sont en XAF (FCFA) et sont liés à une offre (départ + catégorie) identifiée.
- L'UI compare : agence, heure, catégorie, places restantes, prix.
- Pas de prix sans contexte (une seule offre isolée n'est pas comparable).
- Le prix affiché est le prix au moment de l'affichage ; la réservation fige le prix au moment de la création.

### F05 — Réservation
**Entrée** : `departId`, `tarifId` (ou catégorie), informations passager.
**Sortie** : `booking` avec référence unique, état CONFIRMÉ, prix figé, heure figée.
**Règles** :
- Vérification de la disponibilité en base (transaction, `FOR UPDATE` sur le départ).
- **Idempotence** : retransmission avec le même `requestId` renvoie le résultat stocké,
  jamais une seconde réservation.
- **Antisurvente** : `places_dispo` décrémenté atomiquement ; deux clients concurrents sur
  la dernière place → un succès, un `NO_CAPACITY`, stock jamais négatif.
- Réponse perdue : le client utilise `GET_REQUEST_STATUS` avec le même UUID, pas un nouvel UUID.
- Références uniques : format `ALLGO-XXXXXX` (6 caractères alphanumériques, non prévisibles).

### F06 — Billet et historique
- Le billet est une structure JSON ≤ 1000 octets, consultable via `GET_BOOKING_RECEIPT`.
- L'UI locale peut générer un PDF (Android FileProvider, partage via sélecteur Android).
- L'état serveur prévaut toujours sur le PDF (un billet ancien ne fait pas foi si la réservation est annulée).
- Historique : `LIST_MY_BOOKINGS` retourne les réservations de l'utilisateur, paginé, tri par `created_at DESC`.

### F07 — Données de démonstration
- Toutes les données du catalogue sont fictives.
- Chaque donnée de démo est étiquetée : le nom des agences inclut `(DÉMO)` ou le champ `is_fictif = true`.
- Les prix ne correspondent à aucun opérateur réel.
- L'UI doit afficher un bandeau « Données de démonstration » sur les écrans de catalogue.

## 4. Hors périmètre MVP

| Fonction | Raison | Quand |
|---|---|---|
| Paiement Mobile Money réel | Exige intégration prestataire | v2 |
| GPS en direct / suivi en arrière-plan | Collecte de données personnelles inutile | jamais pour l'instant |
| Billet officiel / titre de transport | Prototype académique | hors périmètre |
| QR code sur billet | Facultatif, complexe à générer côté Android | v2 |
| Notifications push | Hors périmètre | v2 |
| Multi-agences par manager | Simplification MVP | v2 |

## 5. Critères d'acceptation du MVP (définition de « terminé »)

Le MVP est terminé quand les quatre conditions suivantes sont observables sur l'application réelle :

1. **Recherche fonctionnelle** : l'utilisateur trouve au moins une agence et un départ
   pour le trajet Yaoundé → Douala depuis le téléphone.
2. **Réservation confirmée** : la réservation est créée, la référence est affichée,
   l'historique la contient, le billet est consultable.
3. **Aucune double réservation** : retransmission avec le même UUID ou deux clients
   concurrents sur la dernière place ne créent pas deux réservations.
4. **Reçu cohérent** : le reçu local (PDF) et le contenu serveur sont conformes ;
   après annulation, le contenu serveur indique CANCELLED.
