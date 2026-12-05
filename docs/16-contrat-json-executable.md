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
| GET_OFFER, CREATE_BOOKING, ADMIN_DISABLE_OFFER | offerId | aucun |
| GET_REQUEST_STATUS | originalRequestId | aucun |
| LIST_MY_BOOKINGS, ADMIN_LIST_BOOKINGS | aucun | cursor, limit |
| CANCEL_BOOKING, GET_BOOKING_RECEIPT | bookingId | aucun |
| ADMIN_CREATE_OFFER | agencyId, mode, operator, origin, destination, departureAt, priceXaf, capacity | aucun |
| ADMIN_UPDATE_OFFER | offerId et au moins un champ modifié | mode, operator, origin, destination, departureAt, priceXaf, capacity |
| SEARCH_AGENCIES | service et city ou le couple lat/lon | district, cursor, limit |
| GET_AGENCY | agencyId | aucun |
| ADMIN_CREATE_AGENCY | name, service, city, district, address, latitude, longitude | description, active |
| ADMIN_UPDATE_AGENCY | agencyId et au moins un champ modifié | name, service, city, district, address, latitude, longitude, description, active |
| ADMIN_ASSIGN_MANAGER | userId, agencyId | aucun |

Identifiants de ressources : 1..64 caractères alphanumériques, tiret ou underscore,
commençant par un caractère alphanumérique (un UUID est accepté). Cursor : null ou
chaîne 1..80 ; limit entier 1..10. Prix XAF entier 0..10 000 000, capacité entière 1..500.
Mode/service : BUS, MOTO, TAXI, TRAIN, AVION. Dates ISO locales, départs en Instant ISO UTC.
Coordonnées finies et bornées ; jamais une seule coordonnée d’une paire.
Les compteurs de stock, les annulations et les conditions de vente restent des règles serveur.

TEMPORARILY_UNAVAILABLE complète les codes du document 03. Un FORBIDDEN valide doit
être affiché comme refus et accepté par le matcher, sans nouvelle tentative réseau.

## Actions publiques
PING, REGISTER, LOGIN, SEARCH_OFFERS, GET_OFFER, SEARCH_AGENCIES, GET_AGENCY.
Toutes les autres nécessitent une session puis le contrôle de droits approprié.
REGISTER ne crée jamais un rôle admin choisi par l’utilisateur. ADMIN_ASSIGN_MANAGER
requiert un administrateur global ; l’affectation d’agence vient du serveur.

## Taille et reçu
Le reçu reste transmis sous forme de données JSON compactes, puis rendu en PDF côté
Android. Ni le PDF ni ses fragments ne sont envoyés dans les datagrammes de ce contrat.
Une liste trop grande est paginée ; ne pas tronquer silencieusement les octets JSON.
