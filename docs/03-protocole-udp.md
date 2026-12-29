> Contrat désormais testé par le codec protocol/ : voir [bornes et payloads exacts](16-contrat-json-executable.md).

> Mise à jour du 10 novembre : voir [extension agences et reçus](10-extension-agences-recus.md). Les exclusions antérieures concernées sont remplacées par ce complément.

# Contrat UDP cible — v1
Ce document décrit le protocole métier à implémenter. La démo PING est volontairement
plus simple et n’implémente ni JSON ni authentification.

## Transport
UDP unicast ; port de développement 50000 configurable ; JSON UTF-8 ≤ 1200 octets
applicatifs. Pour DTLS, mesurer la taille chiffrée et réduire le plafond si nécessaire
pour éviter la fragmentation sur le chemin de test. Aucun broadcast ni découverte automatique.
IP serveur configurable ; téléphone et PC sur un réseau où l’UDP entre clients est autorisé.

## Enveloppes
Requête :
```json
{"v":1,"requestId":"UUID","action":"SEARCH_OFFERS","sessionToken":null,"payload":{"mode":"BUS","origin":"Yaoundé","destination":"Douala","date":"2026-12-10","cursor":null,"limit":5}}
```
Réponse :
```json
{"v":1,"requestId":"UUID","ok":true,"data":{"items":[],"nextCursor":null}}
```
Erreur :
```json
{"v":1,"requestId":"UUID","ok":false,"error":{"code":"NO_CAPACITY","message":"Aucune place disponible"}}
```
L’identité et le rôle viennent de la session serveur, jamais d’un userId/role fourni
pour autoriser une action. UUID généré avant l’envoi et conservé pour les reprises.
Chaque réponse correspond à une seule requête ; la réponse vaut accusé de réception.

## Actions et données spécifiques
| Action | Entrée payload | Sortie data | Droit |
|---|---|---|---|
| PING | {} | serverTime | Public, limité |
| REGISTER | email,password,displayName | userId | Public, limité |
| LOGIN | email,password | sessionToken,expiresAt | Public, limité |
| LOGOUT | {} | loggedOut | Session |
| SEARCH_OFFERS | mode,origin,destination,date,cursor,limit | items,nextCursor | Public |
| SEARCH_TRAJETS | originCity,destCity,date,cursor,limit | items,nextCursor | Public |
| SEARCH_DEPARTS | agencyId,date,cursor,limit | items,nextCursor | Public |
| LIST_DEPARTS | agencyId,date,cursor,limit | items,nextCursor | Admin (privée) |
| GET_DEPART | departureId | departure avec tariffs[] | Public |
| GET_OFFER | offerId | offer | Public |
| CREATE_BOOKING | departureId,tarifId | booking | Voyageur |
| ADMIN_CREATE_DEPART | agencyId,trajetId,service,date,time,capacity | departureId | Admin |
| ADMIN_UPDATE_DEPART | departureId et date,time,capacity | departure | Admin |
| GET_REQUEST_STATUS | originalRequestId | state,booking si disponible | Même utilisateur |
| LIST_MY_BOOKINGS | cursor,limit | items,nextCursor | Voyageur |
| CANCEL_BOOKING | bookingId | booking | Propriétaire |
| ADMIN_CREATE_OFFER | mode,origin,destination,departureAt,priceXaf,capacity,operator | offerId | Admin |
| ADMIN_UPDATE_OFFER | offerId et champs autorisés | offer | Admin |
| ADMIN_DISABLE_OFFER | offerId | offer | Admin |
| ADMIN_LIST_BOOKINGS | cursor,limit | items,nextCursor | Admin |

Offre : id, mode, origin, destination, departureAt (UTC ISO 8601), priceXaf (entier),
remainingSeats, operator, active. Réservation : id, departureId, tarifId, status (CONFIRMED/CANCELLED),
priceXaf et departureAt figés, createdAt. Jamais de mots de passe dans les réponses.
Les noms ont des bornes de longueur ; les listes diminuent leur page si le JSON dépasse
le plafond. Si un élément seul est trop grand : RESPONSE_TOO_LARGE, pas de fragmentation maison.

Chaîne agences : entreprise → agence → trajet → départ → tarif. Un résultat de
SEARCH_TRAJETS ou SEARCH_DEPARTS est un **couple (departureId, tarifId)** : un départ
proposant deux tarifs produit deux items, identifiés chacun par leur tarifId. Le
payload CREATE_BOOKING transporte donc departureId et tarifId ; le serveur en déduit
le prix et l’horaire et ne fait jamais confiance à un prix client. GET_DEPART renvoie
un départ unique avec ses tarifs dans un tableau `tariffs[]`. LIST_DEPARTS est privée
(gestion administrative) alors que SEARCH_DEPARTS est publique : mêmes champs, droits
différents, et la vérification des rôles appartient au serveur ; cette séparation est une
décision métier à confirmer par M1/M2.

Les actions `SEARCH_OFFERS`, `GET_OFFER`, `ADMIN_CREATE_OFFER`, `ADMIN_UPDATE_OFFER` et
`ADMIN_DISABLE_OFFER` appartiennent au modèle « offre » du contrat v1. Elles restent
acceptées par le codec pour compatibilité, mais le MVP agences utilise la chaîne
trajet → départ → tarif (`SEARCH_TRAJETS`, `SEARCH_DEPARTS`, `GET_DEPART`,
`CREATE_BOOKING` v2). Un nouveau client ne doit pas implémenter les actions « offre ».

Mesure du 26 novembre 2026 : une ligne de recherche complète pèse environ 396 octets,
deux lignes 897 octets, trois lignes dépassent le plafond de 1200 octets. La page utile
des listes de départs est donc de **2 items** (2 items + cursor de 80 caractères =
1033 octets). `limit` reste une indication cliente bornée à 1..10 ; le serveur remplit
la page jusqu’au budget d’octets. Détail : docs/16.

Un départ porteur de plusieurs tarifs **peut donc être réparti entre plusieurs pages** :
c'est accepté et mesuré (4 tarifs d'un même départ ⇒ deux pages de deux couples). Ce
qui est exigé du serveur n'est pas l'atomicité du groupe mais un ordre total stable
(departureId, tarifId), un curseur **opaque** reprenant exactement au couple suivant, et
l'absence de doublon comme de perte. Le client regroupe les couples par `departureId`
pour reconstruire une vue par départ ; `GET_DEPART` reste la vue atomique d'un départ.

## Délais et idempotence
Trois envois maximum : attentes 1 s, 2 s, 4 s, petite gigue possible. Même requestId
et contenu identique pour une reprise. Socket connectée à l’adresse et au port serveur,
réponses avec mauvais identifiant ignorées sans prolonger le délai absolu.
Le client garde l’identifiant d’une réservation non résolue jusqu’à consultation du statut.
Après expiration : montrer « résultat inconnu, vérifier », pas « réservation échouée ».
GET_REQUEST_STATUS : COMPLETED / NOT_FOUND. NOT_FOUND n’est pas une preuve définitive
d’échec : un paquet original peut arriver tard ; reprendre le même identifiant ou vérifier à nouveau.

Serveur : unicité (utilisateur, requestId), empreinte de l’action et du contenu ;
contenu différent avec même identifiant → REQUEST_ID_CONFLICT. Le requestId
d’idempotence est exclusivement celui de l’enveloppe : aucun payload ne le répète.
Pour `CREATE_BOOKING`, le serveur vérifie en outre `tarif.depart_id = departureId` dans
la même transaction que la décrémentation de place ; un `tarifId` d’un autre départ est
refusé (`NOT_FOUND`) avant tout calcul de prix. Ce contrôle est une responsabilité M2
(B04) et n’est pas couvert par le codec.

Champs et `null` : un champ obligatoire ne peut être ni absent, ni `null`, ni d’un autre
type (`BAD_REQUEST`) ; un champ optionnel s’omet et n’est pas envoyé à `null`, sauf
`cursor` qui accepte `null` (première page). `sessionToken: null` vaut absence : accepté
pour une action publique, refusé en `UNAUTHENTICATED` pour une action privée.

Horaires : `departureAt` (Instant ISO UTC) fait foi dans les échanges ;
`departureDate` / `departureTime` sont les valeurs locales de la base, réservées à
l’affichage et à l’édition administrateur (affichage en `Africa/Douala`). La mutation et son résultat
sont stockés dans la même transaction. Conserver l’historique des demandes de réservation
pendant toute la durée du projet ; pas seulement dans un cache mémoire.
Pour REGISTER : unicité email, aucun second compte lors d’une reprise. LOGIN/LOGOUT
peuvent utiliser un cache court par session DTLS ; plafonner tous les caches et leurs durées.
Jamais de cache global fondé uniquement sur un requestId envoyé par un client.

## Erreurs
BAD_REQUEST, UNSUPPORTED_VERSION, UNKNOWN_ACTION, UNAUTHENTICATED, FORBIDDEN,
NOT_FOUND, NO_CAPACITY, ALREADY_DEPARTED, REQUEST_ID_CONFLICT, RATE_LIMITED,
RESPONSE_TOO_LARGE, INTERNAL_ERROR. Pas de trace SQL ou Java dans une réponse.
Datagramme trop grand ou non interprétable : abandon silencieux si aucune corrélation
fiable n’est possible, journal agrégé. Ne pas amplifier des paquets anonymes.

## Sécurité
L’adresse IP et le requestId ne prouvent pas l’identité. DTLS doit vérifier le serveur ;
les sessions applicatives définissent l’utilisateur. Sessions expirantes, aléatoires,
invalidées à la déconnexion. Reprises bornées et limitation de débit côté serveur.

