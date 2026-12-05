# Contrat d'integration mobile - backend
Version 2.0 — 18 novembre 2026. Ce document est la reference pour M1 (mobile) et M2 (backend).

## Actions du protocole JSON v2 (a ajouter au contrat v1 existant)

### Operations de recherche

#### SEARCH_TRAJETS (nouvelle)
- **Authentification** : publique
- **Payload** : `{ "originCity": string(1..80), "destCity": string(1..80), "date": string(10) ISO date (optional), "cursor": string|null, "limit": int(1..10) }`
- **Reponse data** : `{ "items": [ { "departureId": string, "agencyId": string, "agencyName": string, "operator": string, "service": string, "origin": string, "destination": string, "departureAt": string(ISO 8601), "priceXaf": int, "remainingSeats": int, "category": string } ], "nextCursor": string|null }`
- **Codes d'erreur** : `BAD_REQUEST` (champs invalides), `NOT_FOUND` (pas de trajet)
- **Idempotence** : aucune (recherche)
- **Limites** : max 10 items par page ; si la page depasse 1200 octets, reducer `limit`

#### SEARCH_DEPARTS (nouvelle)
- **Authentification** : publique
- **Payload** : `{ "agencyId": string(1..64), "date": string(10) (optional), "cursor": string|null, "limit": int(1..10) }`
- **Reponse data** : meme structure que SEARCH_TRAJETS mais filtre par agence
- **Codes d'erreur** : `BAD_REQUEST`, `NOT_FOUND`

#### SEARCH_AGENCIES (existante, a completer)
- **Authentification** : publique
- **Payload** : `{ "service": string (optional), "city": string (optional), "lat": double (optional), "lon": double (optional), "cursor": string|null, "limit": int(1..10) }`
- **Reponse data** : `{ "items": [ { "agencyId": string, "name": string, "operator": string, "city": string, "district": string|null, "address": string|null, "services": [string], "distanceKm": number|null, "active": boolean } ], "nextCursor": string|null }`
- **Note** : `distanceKm` est null si `lat`/`lon` non fournis ; sinon distance Haversine (a vol d'oiseau)

#### GET_AGENCY (existante)
- **Authentification** : publique
- **Payload** : `{ "agencyId": string }`
- **Reponse data** : `{ "agencyId": string, "name": string, "operator": string, "city": string, "district": string|null, "address": string|null, "latitude": number, "longitude": number, "services": [string], "active": boolean }`

### Operations de reservation

#### CREATE_BOOKING (existante, a adapter)
- **Authentification** : session voyageur (obligatoire)
- **Payload v2** : `{ "departureId": string(1..64), "tarifId": string(1..64), "requestId": string(UUID) }`
  - `requestId` dans le payload pour l'idempotence serveur
  - Pas de `priceXaf` ni de `departureAt` dans le payload : le serveur utilise les valeurs de la BDD
- **Reponse data** : `{ "booking": { "id": string, "reference": string(16), "departureId": string, "tarifId": string, "priceXaf": int, "departureAt": string, "status": "CONFIRMED", "createdAt": string } }`
- **Codes d'erreur** : `UNAUTHENTICATED`, `FORBIDDEN` (pas voyageur), `NOT_FOUND` (depart inconnu), `NO_CAPACITY`, `ALREADY_DEPARTED`, `REQUEST_ID_CONFLICT` (meme UUID, contenu different), `BAD_REQUEST`
- **Ssemantique de retransmission** : meme `requestId` + meme payload = rejeu du resultat stocke (pas de double reservation)
- **Idempotence** : table `request_results` : `UNIQUE(user_id, request_id)`

#### CANCEL_BOOKING (existante, a adapter)
- **Authentification** : session du proprietaire
- **Payload** : `{ "bookingId": string }`
- **Reponse data** : `{ "booking": { "id": string, "status": "CANCELLED", "cancelledAt": string } }`
- **Codes d'erreur** : `UNAUTHENTICATED`, `FORBIDDEN` (pas le proprietaire), `NOT_FOUND`
- **Idempotence** : 2e annulation = meme reponse CANCELLED, pas de 2e restitution de place

#### GET_REQUEST_STATUS (existante)
- **Authentification** : session du meme utilisateur
- **Payload** : `{ "originalRequestId": string(UUID) }`
- **Reponse data** : `{ "state": "COMPLETED"|"NOT_FOUND", "booking": {...} (si COMPLETED) }`
- **Note** : NOT_FOUND n'est pas une preuve definitive d'echec ; rejeu possible

#### LIST_MY_BOOKINGS (existante)
- **Authentification** : session voyageur
- **Payload** : `{ "cursor": string|null, "limit": int(1..10) }`
- **Reponse data** : `{ "items": [ { "id": string, "reference": string, "departureId": string, "agencyName": string, "origin": string, "destination": string, "departureAt": string, "priceXaf": int, "status": string, "createdAt": string } ], "nextCursor": string|null }`

#### GET_BOOKING_RECEIPT (existante)
- **Authentification** : session du proprietaire ou manager de l'agence
- **Payload** : `{ "bookingId": string }`
- **Reponse data** : `{ "reference": string, "departure": { "agencyName": string, "operator": string, "origin": string, "destination": string, "departureAt": string, "priceXaf": int, "category": string }, "passenger": { "displayName": string }, "status": string, "paymentState": string, "issuedAt": string }`
- **Note** : les donnees sont pour generation PDF locale (max 1000 octets) ; pas de jeton ni GPS

### Operations admin

#### ADMIN_CREATE_DEPART (nouvelle)
- **Authentification** : session `AGENCY_MANAGER` (son agence) ou `PLATFORM_ADMIN`
- **Payload** : `{ "agencyId": string, "trajetId": string, "service": string, "date": string(10), "time": string(8), "capacity": int(1..500) }`
- **Reponse data** : `{ "departureId": string }`

#### ADMIN_UPDATE_DEPART (nouvelle)
- **Authentification** : idem
- **Payload** : `{ "departureId": string, "date": string(optional), "time": string(optional), "capacity": int(optional) }`
- **Reponse data** : `{ "departure": {...} }`

#### ADMIN_LIST_BOOKINGS (existante, a adapter)
- **Authentification** : session `AGENCY_MANAGER` (son agence) ou `PLATFORM_ADMIN`
- **Payload** : `{ "agencyId": string (optional pour admin global), "cursor": string|null, "limit": int(1..10) }`

## Regles transverses
- Toutes les reponses sont bornees a 1200 octets JSON
- `v` est toujours l'entier 1
- `requestId` est un UUID canonique minuscule
- `sessionToken` est un token de 43 caracteres (base64url sans padding)
- Les actions publiques n'ont pas besoin de `sessionToken`
- Les actions privees rejettent `BAD_REQUEST` si le token est absent
- Les actions admin rejettent `FORBIDDEN` si le role ne suffit pas
- L'identite vient toujours de la session serveur, jamais du JSON
- Les dates sont en UTC ISO 8601 dans les echanges ; affichees en Africa/Douala a l'ecran
