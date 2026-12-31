# Contrat d'integration mobile - backend
Version 2.2 — 29 décembre 2026. Ce document est la reference pour M1 (mobile) et M2 (backend).
Mise à jour M3-I1 : format des enveloppes, authentification, actions d'administration,
preuves de rejeu / perte / doublon exécutées sur le serveur métier.
Alignement A02 (`JsonProtocol`) : `requestId` reste dans l'enveloppe uniquement, les items
portent `departureId` **et** `tarifId`, `LIST_DEPARTS` est privee, `GET_DEPART` renvoie
`tariffs[]`, `time` est strictement `HH:MM:SS`, la page utile mesuree est de 2 items.

## Actions du protocole JSON v2 (a ajouter au contrat v1 existant)

### Operations de recherche

#### SEARCH_TRAJETS (nouvelle)
- **Authentification** : publique
- **Payload** : `{ "originCity": string(1..80), "destCity": string(1..80), "date": string(10) ISO date (optional), "cursor": string|null, "limit": int(1..10) }`
- **Reponse data** : `{ "items": [ { "departureId": string, "tarifId": string, "agencyId": string, "agencyName": string, "operator": string, "service": string, "origin": string, "destination": string, "departureAt": string(ISO 8601), "priceXaf": int, "remainingSeats": int, "category": string } ], "nextCursor": string|null }`
  - **Un item par couple (departureId, tarifId)** : un depart avec deux tarifs produit deux items distincts, chacun avec son `tarifId`. Le client ne peut pas reserver sans ce `tarifId`.
- **Codes d'erreur** : `BAD_REQUEST` (champs invalides), `NOT_FOUND` (pas de trajet)
- **Idempotence** : aucune (recherche)
- **Limites** : `limit` est facultatif (defaut serveur 10, maximum accepte 10) mais la **page utile mesuree est de 2 items** : une ligne complete pese environ 396 octets, deux lignes 897 octets, trois lignes depassent 1200 octets. Le serveur remplit la page jusqu'au budget et renvoie `nextCursor` ; il ne tronque jamais un item.
- **Depart a plusieurs tarifs** : les tarifs d'un meme depart peuvent etre **repartis entre plusieurs pages** (4 tarifs = deux pages de deux couples). Le client doit **regrouper les items par `departureId`** pour construire une vue par depart ; il ne suppose jamais qu'un depart tient dans une seule page.

#### SEARCH_DEPARTS (nouvelle)
- **Authentification** : publique
- **Payload** : `{ "agencyId": string(1..64), "date": string(10) (optional), "cursor": string|null, "limit": int(1..10) }`
- **Reponse data** : meme structure que SEARCH_TRAJETS (avec `tarifId`) mais filtre par agence
- **Codes d'erreur** : `BAD_REQUEST`, `NOT_FOUND`
- **Acces** : publique, uniquement des departs `OPEN` et actifs (regle serveur)
- **Limites** : meme budget de page que SEARCH_TRAJETS (2 items mesures) ; meme regle de regroupement par `departureId` cote client

#### LIST_DEPARTS (nouvelle, privee)
- **Authentification** : session obligatoire. Roles autorises : `AGENCY_MANAGER` pour **sa propre** agence, `PLATFORM_ADMIN`. Le codec exige un token (sans token : `UNAUTHENTICATED`) ; c'est le **serveur** qui verifie le role et l'appartenance de l'agence, et repond `FORBIDDEN` sinon. Le handler de test en memoire reproduit ce refus, pas un routeur de production.
- **Payload** : `{ "agencyId": string(1..64), "date": string(10) (optional), "cursor": string|null, "limit": int(1..10) }` (meme forme que SEARCH_DEPARTS). `agencyId` est **obligatoire** : A02 ne couvre pas la consultation inter-agences d'un `PLATFORM_ADMIN` ; cette portee reste a decider si le besoin apparait.
- **Reponse data** : `{ "items": [ { "departureId": string, "agencyId": string, "trajetId": string, "service": string, "origin": string, "destination": string, "departureAt": string(ISO 8601), "departureDate": string(10), "departureTime": string(8), "capacity": int, "remainingSeats": int, "status": "OPEN"|"DEPARTED"|"CANCELLED"|"FULL" } ], "nextCursor": string|null }`
- **Codes d'erreur** : `UNAUTHENTICATED`, `FORBIDDEN`, `BAD_REQUEST`, `NOT_FOUND`
- **Pourquoi une action separee** : c'est une question de **permissions et de besoin d'administration**, pas de donnees sensibles. SEARCH_DEPARTS est ouverte a tous et ne liste que les departs `OPEN` ; LIST_DEPARTS sert la gestion d'agence (tous les statuts, capacite, places, annulations) et exige un role autorise. Les champs `status`/`capacity`/`remainingSeats` ne sont pas secrets en eux-memes (`GET_DEPART` public les expose pour un depart connu) : ce qui est protege, c'est l'enumeration en masse de tous les departs d'une agence. Meme forme de payload, droits differents, verifie par les tests `list departs is private while search departs is public` et les deux etapes DTLS ajoutees.
- **Decision metier a confirmer par M1/M2** : maintenir deux actions plutot qu'un drapeau `includeInactive` dans SEARCH_DEPARTS.

#### GET_DEPART (nouvelle)
- **Authentification** : publique
- **Payload** : `{ "departureId": string(1..64) }`
- **Reponse data** : `{ "departure": { "departureId": string, "agencyId": string, "agencyName": string, "operator": string, "service": string, "origin": string, "destination": string, "departureDate": string(10), "departureTime": string(8), "departureAt": string(ISO 8601), "capacity": int, "remainingSeats": int, "status": string, "tariffs": [ { "tarifId": string, "category": "STANDARD"|"VIP"|"AFFAIRE"|"TOURISTE", "priceXaf": int, "remainingSeats": int } ] } }`
- **Codes d'erreur** : `BAD_REQUEST`, `NOT_FOUND`
- **Limites** : un depart avec 4 tarifs mesure 929 octets (tient dans une reponse) ; ecran de detail a preferer pour les departs a 3 tarifs et plus, qui ne tiennent pas sur une page de liste.

#### SEARCH_AGENCIES (existante, a completer)
- **Authentification** : publique
- **Payload** : `{ "service": string (optional), "city": string (optional), "lat": double (optional), "lon": double (optional), "cursor": string|null, "limit": int(1..10) }`
  - Contrainte verifiee par le codec (27 novembre 2026) : `service` **optionnel**, mais `city` **ou** le couple `lat`/`lon` est obligatoire ; une seule des deux coordonnees est refusee (`BAD_REQUEST`), et un `service` hors BUS/MOTO/TAXI/TRAIN/AVION est refuse.
- **Reponse data** : `{ "items": [ { "agencyId": string, "name": string, "operator": string, "city": string, "district": string|null, "address": string|null, "services": [string], "distanceKm": number|null, "active": boolean } ], "nextCursor": string|null }`
- **Note** : `distanceKm` est null si `lat`/`lon` non fournis ; sinon distance Haversine (a vol d'oiseau)

#### GET_AGENCY (existante)
- **Authentification** : publique
- **Payload** : `{ "agencyId": string }`
- **Reponse data** : `{ "agencyId": string, "name": string, "operator": string, "city": string, "district": string|null, "address": string|null, "latitude": number, "longitude": number, "services": [string], "active": boolean }`

### Operations de reservation

#### CREATE_BOOKING (existante, a adapter)
- **Authentification** : session voyageur (obligatoire)
- **Payload v2** : `{ "departureId": string(1..64), "tarifId": string(1..64) }`
  - **Aucun `requestId` dans le payload** : l'identifiant d'idempotence est celui de l'enveloppe (`requestId`, UUID canonique), seule source de verite ; un `requestId` dans le payload est refuse comme champ non prevu
  - Pas de `priceXaf`, `departureAt` ni `offerId` dans le payload : le serveur utilise les valeurs du depart et du tarif en BDD
  - **Appartenance obligatoire** : le serveur verifie `tarif.depart_id = departureId` **dans la transaction de reservation** ; un `tarifId` appartenant a un autre depart est refuse en `NOT_FOUND` avant tout calcul de prix ou de place (responsabilite M2 / B04)
- **Reponse data** : `{ "booking": { "id": string, "reference": string(16), "departureId": string, "tarifId": string, "priceXaf": int, "departureAt": string, "status": "CONFIRMED", "createdAt": string } }`
- **Codes d'erreur** : `UNAUTHENTICATED`, `FORBIDDEN` (pas voyageur), `NOT_FOUND` (depart inconnu), `NO_CAPACITY`, `ALREADY_DEPARTED`, `REQUEST_ID_CONFLICT` (meme UUID, contenu different), `BAD_REQUEST`
- **Semantique de retransmission** : meme `requestId` + meme payload = rejeu du resultat stocke (pas de double reservation)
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
  - `time` est strictement `HH:MM:SS` : 8 caracteres exactement, heures `00`..`23`, minutes et secondes `00`..`59`. `7:30:00`, `07:30`, `07:30:00.5`, `24:00:00` et `07:30:60` sont refuses en `BAD_REQUEST`
  - Le serveur initialise `places_dispo = capacity` a la creation (le modele declare `places_dispo DEFAULT 0` : M2 doit l'expliciter, sinon un depart cree est invendable)
- **Reponse data** : `{ "departureId": string }`

#### ADMIN_UPDATE_DEPART (nouvelle)
- **Authentification** : idem
- **Payload** : `{ "departureId": string, "date": string(optional), "time": string(optional), "capacity": int(optional) }`
  - Au moins un champ modifiable est exige en plus de `departureId` ; `time` suit la meme regle stricte `HH:MM:SS`
- **Reponse data** : `{ "departure": {...} }`

#### ADMIN_LIST_BOOKINGS (existante, a adapter)
- **Authentification** : session `AGENCY_MANAGER` (son agence) ou `PLATFORM_ADMIN`
- **Payload** : `{ "agencyId": string (optional pour admin global), "cursor": string|null, "limit": int(1..10) }`
  - Verifie avec le codec livre (27 novembre 2026) : `agencyId` optionnel est accepte ; l'action reste privee (`UNAUTHENTICATED` sans token). Un `agencyId` client n'est pas une preuve d'appartenance : le serveur verifie le role et l'agence en base.

### Enveloppe des messages

- Requête : `{ "v": 1, "requestId": UUID, "action": string, "sessionToken": string|null, "payload": { ... } }`
- Succès : `{ "v": 1, "requestId": UUID, "ok": true, "data": { ... } }`
- Erreur : `{ "v": 1, "requestId": UUID, "ok": false, "error": { "code": string, "message": string(1..160) } }`
- `requestId` identifie l'échange ; toute réponse dont le `requestId` ne correspond pas est ignorée par le client.

### Authentification et session

#### REGISTER (publique)
- **Payload** : `{ "email": string(3..254), "password": string(12..128), "displayName": string(1..100) }`
- **Réponse data** : `{ "userId": string }`
- **Codes d'erreur** : `BAD_REQUEST` (email déjà pris ou champs invalides), `REQUEST_ID_CONFLICT`, `RATE_LIMITED`
- **Idempotence** : table `registration_requests` (`request_id`, `email`, `request_hash`, `user_id`).
- **Corrigé le 31/12/2026 (PR #47, M2-B01)** : l'empreinte d'idempotence inclut le hash
  PBKDF2 du mot de passe. Au rejeu, le serveur vérifie le mot de passe et compare l'empreinte :
  même `requestId` avec un mot de passe, un email ou un nom différent → `REQUEST_ID_CONFLICT` ;
  rejeu identique → même `userId`. Le mot de passe en clair n'est jamais stocké ni haché dans l'empreinte.
- **Note mobile** : `ServerAuthService` enchaîne `REGISTER` puis `LOGIN` ; `REGISTER` ne renvoie pas de jeton.

#### LOGIN (publique)
- **Payload** : `{ "email": string, "password": string }`
- **Réponse data** : `{ "sessionToken": string(43), "expiresAt": string(ISO 8601) }`
- **Codes d'erreur** : `UNAUTHENTICATED` (identifiants invalides), `RATE_LIMITED`, `TEMPORARILY_UNAVAILABLE`
- **Session** : 30 minutes, pas de renouvellement glissant ; `LOGOUT` et `ADMIN_ASSIGN_MANAGER` révoquent
  immédiatement le jeton. Le rôle n'est pas renvoyé par `LOGIN` ; le serveur tranche chaque action protégée.

#### LOGOUT (session)
- **Payload** : `{}` — **Réponse data** : `{ "loggedOut": true }`

#### PING (publique)
- **Payload** : `{}` — **Réponse data** : `{ "serverTime": string }`

### Administration des agences

#### ADMIN_CREATE_AGENCY (admin plateforme)
- **Payload** : `{ "name": string(1..100), "service": string, "city": string(1..80), "district": string(1..80), "address": string(1..160), "latitude": number, "longitude": number, "description": string(0..200) (optional), "active": boolean (optional) }`
- **Réponse data** : `{ "agency": {...} }`

#### ADMIN_UPDATE_AGENCY (admin plateforme uniquement — décision C6)
- **Payload** : `{ "agencyId": string, "name"|"service"|"city"|"district"|"address"|"description"|"active" (au moins un), "latitude" + "longitude" (ensemble, optionnels) }`
- **Réponse data** : `{ "agency": {...} }`
- **Défaut suivi par M2-B06** : dans le code intégré du 29/12, `updateAgency` accepte aussi un
  `AGENCY_MANAGER` sur sa propre agence. M2-B06 le réserve à `PLATFORM_ADMIN` (`FORBIDDEN` sinon).

#### ADMIN_ASSIGN_MANAGER (admin plateforme)
- **Payload** : `{ "userId": string, "agencyId": string }`
- **Réponse data** : `{ "userId": string, "agencyId": string, "role": "AGENCY_MANAGER" }`
- **Effet** : la session active de l'utilisateur promu est révoquée immédiatement.
- **Défaut suivi par M2-B05** : dans le code intégré du 29/12, l'ancien manager d'une agence
  réaffectée n'est pas révoqué et deux managers peuvent coexister sur une agence.

## Regles transverses
- Toutes les reponses sont bornees a 1200 octets JSON
- `v` est toujours l'entier 1
- `requestId` est un UUID canonique minuscule
- `sessionToken` est un token de 43 caracteres (base64url sans padding)
- Les actions publiques n'ont pas besoin de `sessionToken`
- Les actions privees sans `sessionToken` sont refusees en `UNAUTHENTICATED` (rejeter en `BAD_REQUEST` un token de forme invalide)
- Les actions admin rejettent `FORBIDDEN` si le role ne suffit pas
- L'identite vient toujours de la session serveur, jamais du JSON
- Les dates sont en UTC ISO 8601 dans les echanges ; affichees en Africa/Douala a l'ecran
- `departureAt` (Instant ISO UTC) fait foi ; `departureDate`/`departureTime` sont les valeurs locales de la base, pour l'affichage et l'edition administrateur
- Champs obligatoires : ni absents, ni `null`, ni d'un autre type (`BAD_REQUEST`) ; champs optionnels : **omis** et jamais envoyes a `null`
- Seule exception : `cursor` accepte `null` (premiere page) ou une chaine 1..80
- `sessionToken: null` vaut absence : accepte pour une action publique, refuse en `UNAUTHENTICATED` pour une action privee
- Les actions `SEARCH_OFFERS`, `GET_OFFER` et `ADMIN_*_OFFER` appartiennent au modele « offre » v1, conserve pour compatibilite ; le MVP agences utilise la chaine trajet → depart → tarif

## Verification d'integration M3-I1 — 29 decembre 2026

Commande : `python3 scripts/test_mvp_flows.py` (serveur metier reel dans un processus Java,
PostgreSQL issu des migrations + seed, proxy `scripts/udp_fault_proxy.py` sur le fil).
Resultat observe le 29/12/2026 sur `feature/integration-mvp` (`c73cad6`) :
`ALL PASS: 4 MVP UDP flow scenarios`.

| Scenario | Ce qui est verifie | Resultat |
|---|---|---|
| Perte de la 1re reponse `CREATE_BOOKING` | Reponse coupee par le proxy ; rejeu identique (meme `requestId`, memes octets) : 1 reservation, 1 place, `GET_REQUEST_STATUS` = `COMPLETED` avec le meme billet | PASS |
| Doublon volontaire `CREATE_BOOKING` | Requete dupliquee sur le fil : 1 reservation, 1 place, 1 reponse exploitable | PASS |
| `CANCEL_BOOKING` idempotent | Annulation dupliquee, rejouee avec le meme `requestId`, puis avec un nouvel UUID : `CANCELLED` a chaque fois, 1 seule place rendue, statut BDD `CANCELLED` | PASS |
| 2 clients sur la derniere place | 2 voyageurs concurrents sur `places_dispo = 1` : 1 succes (`CONFIRMED`) + 1 `NO_CAPACITY` avec `message`, 0 place restante | PASS |
| Coherence contrat / serveur / mobile | Champs de `booking` conformes (`id`, `reference`, `departureId`, `tarifId`, `priceXaf` issu du tarif BDD, `departureAt`, `status`, `createdAt`), `remainingSeats` de `GET_DEPART` egal a la BDD ; cote mobile, `ApiClient`, `ApiBookingService`, `ServerAuthService` et `AdminService` utilisent les memes noms d'action et de champs | PASS |

Ecarts connus a la date du 29/12 : mobile pas encore branche sur `SEARCH_AGENCIES`, `GET_AGENCY`,
`GET_DEPART`, `LIST_MY_BOOKINGS` et `GET_BOOKING_RECEIPT` (taches M1-S3 a M1-S5) ;
`ADMIN_DISABLE_OFFER` v1 encore appele par l'ecran Administration (retrait M1-S7) ;
seed actuel date du 10/12 donc expire (corrige par M2-B07).

## Tarifs : mecanisme prevu (A02 ne cree aucune action)
- **Ce qui existe** : la table `tarif` du modele (`depart_id`, `categorie`, `prix_xaf`, unicite `(depart_id, categorie)`, 4 categories au maximum) ; le codec valide `tarifId` et refuse tout prix client. Aucune action de protocole ne cree, modifie ou supprime un tarif.
- **Ce qui est prevu au MVP** : creation par la migration et le seed de demonstration (`database/`, responsabilite M2 / A01).
- **Ce qui reste a attribuer** : l'administration des tarifs en cours de projet (apres le seed) n'est affectee a personne dans le backlog. Elle relevera d'un SQL d'exploitation M2 ou d'une action de protocole ulterieure ; cette attribution n'est pas tranchee dans A02.

## Responsabilites serveur (M2) issues de A02
1. Verifier `tarif.depart_id = departureId` dans la transaction de reservation (`NOT_FOUND` sinon).
2. Pagination stable, ordonnee sur `(departureId, tarifId)`, curseur opaque, sans doublon ni perte, meme quand les tarifs d'un depart sont repartis sur deux pages.
3. Reduire la page au budget de 1200 octets (2 items mesures) sans jamais tronquer un item ; `RESPONSE_TOO_LARGE` si un item seul depasse.
4. Controler les roles de `LIST_DEPARTS` (`AGENCY_MANAGER` de son agence, `PLATFORM_ADMIN`) et repondre `FORBIDDEN`.
5. Initialiser `places_dispo = capacity` a la creation d'un depart.

## Budget de page mesure (26 novembre 2026)
Mesures reelles avec le codec livre (`JsonProtocol.success`, plafond 1200 octets, UTF-8) :

| Contenu | Octets |
|---|---|
| page vide | 106 |
| 1 ligne de recherche complete | 501 |
| 2 lignes | 897 |
| 2 lignes + cursor de 80 caracteres | 1033 |
| 3 lignes | refusee (`RESPONSE_TOO_LARGE`) |
| 1 ligne avec noms et villes longs | 688 |
| 2 lignes avec noms et villes longs | refusee |
| GET_DEPART avec 4 tarifs | 929 |
| LIST_DEPARTS, 3 lignes d'administration | 1065 |
| LIST_DEPARTS, 3 lignes + cursor de 80 caracteres | refusee |

Regles qui en decoulent :
1. La page utile des listes de departs est de **2 items** (et non 10). `limit` reste une indication cliente bornee a 1..10 ; le serveur remplit la page jusqu'au budget d'octets, ne tronque jamais un item et renvoie `RESPONSE_TOO_LARGE` si un seul item depasse le plafond.
2. **Decision retenue** : les resultats restent plats, un item par couple `(departureId, tarifId)`. Un depart a 3 tarifs ou plus ne tient pas sur une page (3 × 396 octets + enveloppe > 1200) : ses tarifs sont **repartis entre plusieurs pages** (4 tarifs = 2 pages de 2 couples). L'alternative « un objet depart par page avec `tariffs[]` » n'est pas retenue pour les listes ; `GET_DEPART` reste la vue atomique d'un depart.
3. Le serveur doit garantir un ordre total **stable** sur `(departureId, tarifId)`, un curseur **opaque** reprenant exactement au couple suivant, et **aucun doublon ni aucune perte** entre deux pages. Le client regroupe par `departureId`. Ces regles ne sont pas verifiables par le codec et ne sont pas testees par A02 (aucun serveur n'existe).
4. Un cursor qui encoderait deux UUID en base64url depasserait 80 caracteres : le serveur doit utiliser un cursor opaque court ou un encodage compact.
5. L'enveloppe et le cursor comptent dans les 1200 octets.
