# Contrat JSON exécutable v1 — complément du contrat UDP

Ce complément fixe les détails désormais testés dans protocol/. Il complète les
documents 03 et 10. Il est à relire ensemble avant l’intégration ; le code frontend
et backend doit utiliser la même version, pas réinventer un format parallèle.

## Enveloppes et bornes
- UTF-8 strict, au plus 1200 octets ; un seul objet JSON, aucun document supplémentaire.
- Champs dupliqués refusés à tous les niveaux, commentaires et syntaxe non JSON refusés.
- v est l’entier 1 (pas 1.0), requestId est un UUID canonique en minuscules.
- Requête : v, requestId, action, payload ; sessionToken optionnel pour les actions publiques.
- Les actions privées exigent la forme d’un token de 43 caractères base64url ; seul
  SessionStore prouve qu’il existe et n’est pas expiré.
- Champs non prévus refusés. Pas de role, ownerId ou identité déclarée par le client.
- Profondeur maximale 8 ; noms 64 caractères ; chaînes génériques 512 ; tableaux 50 éléments ;
  objets 40 champs ; représentation numérique bornée. Les contraintes métier sont plus strictes.
- Succès : v, requestId, ok:true, data objet. Erreur : v, requestId, ok:false, error
  objet contenant uniquement code et message (1..160 caractères).
- Les données de succès doivent encore être validées par le consommateur selon l’action.
- Les erreurs de parsing restent génériques et ne contiennent jamais l’entrée reçue.
  Ne pas refléter une entrée invalide vers une IP non authentifiée : rejeter sans réponse
  si l’identifiant ne peut pas être corrélé de façon fiable.

## Payloads
| Action | Champs obligatoires | Champs optionnels |
|---|---|---|
| PING, LOGOUT | aucun | aucun |
| REGISTER | email, password, displayName | aucun |
| LOGIN | email, password | aucun |
| SEARCH_OFFERS | mode, origin, destination, date | agencyId, cursor, limit |
| SEARCH_TRAJETS | originCity, destCity | date, cursor, limit |
| SEARCH_DEPARTS | agencyId | date, cursor, limit |
| LIST_DEPARTS | agencyId | date, cursor, limit |
| GET_DEPART | departureId | aucun |
| GET_OFFER, ADMIN_DISABLE_OFFER | offerId | aucun |
| CREATE_BOOKING | departureId, tarifId | aucun |
| ADMIN_CREATE_DEPART | agencyId, trajetId, service, date, time, capacity | aucun |
| ADMIN_UPDATE_DEPART | departureId et au moins un champ modifié | date, time, capacity |
| GET_REQUEST_STATUS | originalRequestId | aucun |
| LIST_MY_BOOKINGS | aucun | cursor, limit |
| ADMIN_LIST_BOOKINGS | aucun | agencyId, cursor, limit |
| CANCEL_BOOKING, GET_BOOKING_RECEIPT | bookingId | aucun |
| ADMIN_CREATE_OFFER | agencyId, mode, operator, origin, destination, departureAt, priceXaf, capacity | aucun |
| ADMIN_UPDATE_OFFER | offerId et au moins un champ modifié | mode, operator, origin, destination, departureAt, priceXaf, capacity |
| SEARCH_AGENCIES | city ou le couple lat/lon | service, district, cursor, limit |
| GET_AGENCY | agencyId | aucun |
| ADMIN_CREATE_AGENCY | name, service, city, district, address, latitude, longitude | description, active |
| ADMIN_UPDATE_AGENCY | agencyId et au moins un champ modifié | name, service, city, district, address, latitude, longitude, description, active |
| ADMIN_ASSIGN_MANAGER | userId, agencyId | aucun |

Deux précisions ajoutées le 27 novembre 2026 (alignement sur le contrat d'intégration,
sans champ renommé ni action retirée) :
- `ADMIN_LIST_BOOKINGS` accepte un `agencyId` **optionnel** (filtre d'agence pour un
  `PLATFORM_ADMIN`). L'action reste privée et l'autorisation reste vérifiée par le serveur :
  un `agencyId` transmis par le client ne prouve aucune appartenance.
- `SEARCH_AGENCIES` accepte l'**absence de `service`** (recherche d'une ville entière ou
  par coordonnées) ; `city` ou le couple `lat`/`lon` reste obligatoire et un `service`
  fourni doit appartenir à la liste BUS, MOTO, TAXI, TRAIN, AVION.

Identifiants de ressources (offerId, bookingId, agencyId, userId, departureId, tarifId,
trajetId) : 1..64 caractères alphanumériques, tiret ou underscore, commençant par un
caractère alphanumérique (un UUID est accepté). Cursor : null ou chaîne 1..80 ;
limit entier 1..10. Prix XAF entier 0..10 000 000, capacité entière 1..500.
Mode/service : BUS, MOTO, TAXI, TRAIN, AVION. Dates ISO locales (AAAA-MM-JJ),
heure locale stricte HH:MM:SS (8 caractères exactement, 00:00:00 à 23:59:59),
départs en Instant ISO UTC. `originCity` et `destCity` sont des chaînes 1..80 :
l’inégalité des deux villes est une règle serveur, pas une règle de syntaxe.
Coordonnées finies et bornées ; jamais une seule coordonnée d’une paire.
Les compteurs de stock, les annulations et les conditions de vente restent des règles serveur.

## Valeurs null
- Un champ **obligatoire** ne peut être ni absent, ni `null`, ni d’un autre type :
  `BAD_REQUEST` dans les trois cas (`departureId`, `tarifId`, `agencyId`, `originCity`,
  `destCity`, `date`, `time`, `capacity`, `service`…).
- Un champ **optionnel** s’**omet** ; il ne s’envoie pas à `null` (`date`, `limit`,
  `capacity` ou `time` d’ADMIN_UPDATE_DEPART). Envoyer `null` est un `BAD_REQUEST`.
- Seule exception : `cursor` accepte `null` (première page) **ou** une chaîne de 1..80
  caractères.
- `sessionToken: null` est accepté pour une action **publique** (il vaut absence) ; il
  est refusé en `UNAUTHENTICATED` pour une action **privée**.
- `payload: null`, un tableau à la place d’un objet, ou un champ inconnu : `BAD_REQUEST`.

## Autorité du requestId
L’identifiant d’idempotence existe uniquement dans l’enveloppe (`requestId`, UUID
canonique). Aucun payload n’accepte `requestId` : un tel champ est refusé comme champ
non prévu, y compris pour CREATE_BOOKING. L’unicité serveur reste (utilisateur,
requestId) avec empreinte de l’action et du contenu (docs/03, docs/architecture/modele-donnees.md).
CREATE_BOOKING ne transporte jamais `priceXaf`, `departureAt` ni `offerId` : le serveur
lit le prix et l’horaire dans le tarif et le départ, et répond NOT_FOUND si l’un des
deux identifiants est inconnu. **Le couple doit être cohérent** : le serveur vérifie
`tarif.depart_id = departureId` **dans la transaction de réservation** ; un `tarifId`
qui appartient à un autre départ est refusé (`NOT_FOUND`) avant tout calcul de prix ou
de place. Ce contrôle appartient à B04 (M2) et n’est pas couvert par le codec.

TEMPORARILY_UNAVAILABLE complète les codes du document 03. Un FORBIDDEN valide doit
être affiché comme refus et accepté par le matcher, sans nouvelle tentative réseau.

## Tarifs : mécanisme prévu (A02 ne crée aucune action)
- **Ce qui existe** : `tarif` est une table du modèle (`depart_id`, `categorie`,
  `prix_xaf`, unicité `(depart_id, categorie)`, 4 catégories au maximum) ; le codec
  valide `tarifId` et refuse tout prix envoyé par le client. **Aucune action de
  protocole** ne crée, modifie ou supprime un tarif, et A02 n’en ajoute pas.
- **Ce qui est prévu au MVP** : les tarifs sont initialisés par la migration et le seed
  de démonstration (`database/`, responsabilité M2 / A01).
- **Ce qui reste à attribuer** : l’administration des tarifs en cours de projet
  (création ou modification après le seed) n’est affectée à personne dans le backlog
  actuel. Elle relèvera soit d’un SQL d’exploitation M2, soit d’une action de protocole
  ultérieure. Cette attribution n’est pas tranchée dans A02 et ne bloque pas le contrat
  de réservation.

## Horaires dans les réponses
Trois formes coexistent avec une règle unique : `departureAt` (Instant ISO UTC) fait
**foi** pour les échanges ; `departureDate` (AAAA-MM-JJ) et `departureTime` (HH:MM:SS)
sont les colonnes locales `date_depart` / `heure_depart` du modèle, fournies pour
l’affichage et l’édition administrateur. Toute liste de départs expose `departureAt` ;
l’écran affiche en `Africa/Douala`. Un client ne reconstruit jamais un `departureAt` à
partir de la date et de l’heure locales.

## Actions publiques
PING, REGISTER, LOGIN, SEARCH_OFFERS, GET_OFFER, SEARCH_AGENCIES, GET_AGENCY,
SEARCH_TRAJETS, SEARCH_DEPARTS, GET_DEPART.
Toutes les autres nécessitent une session puis le contrôle de droits approprié.

LIST_DEPARTS est **privée** alors que SEARCH_DEPARTS est publique, bien que les deux
partagent la même forme de payload (`agencyId` obligatoire, `date`, `cursor`, `limit`).
La distinction est une règle de **permission**, pas de syntaxe ni de confidentialité :
SEARCH_DEPARTS sert la recherche publique (départs `OPEN` uniquement) ; LIST_DEPARTS
sert la gestion administrative d’une agence et n’est ouverte qu’aux rôles autorisés
(`AGENCY_MANAGER` de cette agence, `PLATFORM_ADMIN`). Sans session, le codec renvoie
UNAUTHENTICATED ; avec une session sans le rôle requis, le **serveur** répond FORBIDDEN.
Les champs `status`, `capacity` et `remainingSeats` ne sont pas des secrets (GET_DEPART,
publique, les expose déjà pour un départ connu) : ce qui est protégé est l’**énumération
en masse** de tous les départs d’une agence, y compris `DEPARTED`, `CANCELLED` et `FULL`.
**Décision métier à confirmer par M1/M2** : le maintien de deux actions distinctes
plutôt qu’un drapeau `includeInactive` dans SEARCH_DEPARTS.
REGISTER ne crée jamais un rôle admin choisi par l’utilisateur. ADMIN_ASSIGN_MANAGER
requiert un administrateur global ; l’affectation d’agence vient du serveur.

## Taille et reçu
Le reçu reste transmis sous forme de données JSON compactes, puis rendu en PDF côté
Android. Ni le PDF ni ses fragments ne sont envoyés dans les datagrammes de ce contrat.
Une liste trop grande est paginée ; ne pas tronquer silencieusement les octets JSON.

## Budget de page mesuré (26 novembre 2026)
Mesures réelles du codec (`JsonProtocol.success`, Jackson Core, UTF-8, plafond de
1200 octets), avec une ligne de recherche complète du contrat v2 : departureId,
tarifId, agencyId, agencyName, operator, service, origin, destination, departureAt,
priceXaf, remainingSeats, category (environ 396 octets par ligne).

| Contenu de la réponse | Octets |
|---|---|
| page vide (`items: []`) | 106 |
| 1 ligne de recherche | 501 |
| 2 lignes | 897 |
| 2 lignes + cursor de 80 caractères | 1033 |
| 3 lignes | refusée (RESPONSE_TOO_LARGE) |
| 4 tarifs d’un même départ (4 lignes) | 2 pages de 2 lignes ; 3 lignes refusées |
| 1 ligne avec noms et villes longs | 688 |
| 2 lignes avec noms et villes longs | refusée |
| GET_DEPART avec 4 tarifs | 929 |
| LIST_DEPARTS, 3 lignes d’administration | 1065 |
| LIST_DEPARTS, 3 lignes + cursor de 80 caractères | refusée |

Conséquences contractuelles :
- **La page utile est de 2 lignes**, pas de 10, pour SEARCH_TRAJETS, SEARCH_DEPARTS et
  LIST_DEPARTS. `limit` reste borné à 1..10 côté codec (indication du client), mais le
  serveur remplit la page jusqu’au budget et fixe `nextCursor` en conséquence : il ne
  tronque jamais les octets d’un élément, il renvoie RESPONSE_TOO_LARGE si un seul
  élément dépasse le plafond.
- `limit` est facultatif ; la valeur par défaut serveur est 10 (plafonnée en pratique
  par le budget d’octets), le maximum accepté par le codec est 10.
- **Décision retenue** : les résultats restent **plats**, un item par couple
  `(departureId, tarifId)`. Un départ porteur de plusieurs tarifs **peut être réparti
  entre plusieurs pages** : c’est accepté et mesuré (4 tarifs d’un même départ ⇒
  page 1 = couples 1-2, page 2 = couples 3-4). L’alternative « un objet départ par page
  avec `tariffs[]` » n’est pas retenue pour les listes ; `GET_DEPART` reste la vue
  atomique d’un départ.
- Ce que le **serveur (M2)** doit garantir : un ordre total **stable** sur
  `(departureId, tarifId)`, un curseur **opaque** qui reprend exactement au couple
  suivant, et **aucun doublon ni aucune perte** entre deux pages. Le codec ne peut pas
  vérifier ces règles : elles relèvent de B03/B04 et ne sont pas testées par A02.
- Ce que le **client (M1)** doit faire : **regrouper les items par `departureId`** avant
  de construire une vue par départ ; un même départ peut apparaître sur deux pages
  consécutives.
- Un cursor qui encoderait deux UUID en base64url dépasserait 80 caractères : le serveur
  doit utiliser un cursor opaque court (référence serveur) ou un encodage compact.
- L’enveloppe ET le cursor comptent dans les 1200 octets : une page de 2 lignes avec un
  cursor plein reste à 1033 octets.
