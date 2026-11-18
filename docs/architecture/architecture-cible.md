# Architecture cible — ALL GO CM MVP
Version 2.0 — 18 novembre 2026. Remplace l'orientation multi-modes du cahier des charges v1
par une priorité « agences de transport interurbain, trajets, départs et billets ».
Le socle existant (UDP + DTLS + JSON + sessions) est conservé et réutilisé ; ce document
décrit comment il s'articule avec le backend métier et le mobile.

## 1. Décision produit

L'application se concentre d'abord sur les **agences de transport interurbain** :
rechercher les agences et leurs départs entre deux villes (ex. Yaoundé → Douala),
comparer prix, heures, catégories et places restantes, réserver un départ,
recevoir une référence de billet, consulter l'historique.

Les cinq modes techniques historiques (TAXI, MOTO, BUS, TRAIN, AVION) deviennent des
**types de service d'agence**, pas des catégories principales de recherche.
BUS est le mode de démonstration principal ; les autres sont conservés comme options.

| Élément | Décision |
|---|---|
| Mode principal démo | BUS (interurbain) |
| Modes secondaires | MOTO, TRAIN, AVION, TAXI (optionnels, non bloquants) |
| Paiement | Architecture prête (champ `payment_state`), aucune intégration réelle au MVP |
| Géolocalisation | Optionnelle : consentement au premier plan ; repli manuel garanti |
| QR code billet | Facultatif au MVP |
| Données | Catalogue de démonstration fictif, explicitement étiqueté comme tel |

## 2. Vue d'ensemble des modules

```text
all-go-cm/
├── mobile/          → Android natif Java/XML (M1)
├── server/          → Serveur Java métier + UDP + DTLS + dispatch (M2, revu par M3)
├── common/          → Contrat JSON, transport UDP, sécurité, politique (M3, partagé)
├── protocol/        → Codec JSON strict + tests d'assemblage (M3)
├── dtls/            → Preuve DTLS 1.2 + vérificateur de certificat (M3, à adapter)
├── database/        → Migrations SQL + seed de démonstration (M2)
├── network-demo/    → Démo PING brute, isolée du protocole métier
├── docs/            → Cadrage, architecture, planning, guides
└── scripts/         → verify_all.py, security_guard.py, tests Python
```

## 3. Architecture de communication (UDP + DTLS + JSON)

Le transport conserve UDP comme exigence académique ; la fiabilité applicative
est assurée par la couche JSON/protocol, pas par UDP seul.

### 3.1 Chaîne de traitement d'une requête

```text
Téléphone Android (thread worker)
  │  JsonProtocol.request(UUID, action, token, payload)
  ▼
DtlsChannels.Channel.exchange(id, bytes, matcher)
  │  UDP borné (3 tentatives : 1 s, 2 s, 4 s)
  ▼
Serveur UDP/DTLS (un canal par pair, files bornées)
  │  JsonProtocol.decodeRequest(bytes)
  │  → Request { id, action, sessionToken, payload }
  ▼
SessionResolver : sessions.find(sessionToken) → Principal (ou UNAUTHENTICATED)
  ▼
AccessPolicy : vérification de droits par action (ou FORBIDDEN)
  ▼
Action handler métier (recherche, réservation, annulation, admin)
  │  → PostgreSQL (transactions, idempotence, verrous)
  ▼
JsonProtocol.success(id, data) / error(id, code, message)
```

### 3.2 Évaluation critique : UDP pour la réservation

**Problème** : UDP ne garantit ni livraison ni ordre ni unicité. Une réservation
perdue puis rejouée peut créer deux réservations si le serveur n'est pas idempotent.

**Solution retenue (déjà documentée dans docs/03)** :
- Le client génère un `requestId` UUID avant l'envoi et le conserve en mémoire.
- Pour une mutation (CREATE_BOOKING, CANCEL_BOOKING), le client **ne change jamais**
  `requestId` ni le payload lors des retransmissions : les 3 tentatives utilisent
  exactement les mêmes octets.
- Le serveur persiste `(user_id, request_id, result_json)` dans la table `request_results`
  **dans la même transaction** que la mutation. Un replay avec le même UUID retourne
  le résultat déjà stocké, pas une nouvelle réservation.
- Après épuisement des 3 tentatives, `UnknownOutcomeException` est levée ; le client
  affiche « résultat inconnu » et propose GET_REQUEST_STATUS avec le même UUID,
  jamais « échec » ou un nouvel UUID.

**Limites connues** :
- La preuve DTLS actuelle (`acceptOnce`) est mono-client ; le serveur métier doit
  être multi-pair avec démultiplexage, bornes de handshakes et files sérialisées par canal.
- Le `request_results` doit persister au moins la durée du projet ; un cache mémoire
  ne suffit pas après redémarrage du serveur.
- Le contrôle par IP UDP est nécessaire mais **suffisant en combinaison** avec DTLS
  et sessions ; l'IP seule ne prouve pas l'identité.

### 3.3 DTLS : état et adaptation nécessaire

| Élément | État | Action |
|---|---|---|
| DtlsChannels.connect (client) | Existant et testé | À réutiliser dans mobile/ et server/ |
| DtlsChannels.acceptOnce (serveur) | Preuve mono-client | À adapter en multi-pair avant intégration M2 |
| ServerCertificateVerifier (PKIX + SAN DNS) | Existant et testé | À réutiliser |
| CA labo (dtls/.lab/ca.pem) | Générée localement, non dans Git | À régénérer pour chaque équipe si nécessaire |
| Intégration Android (Bouncy Castle) | Non testée | À faire dans M01 (docs/14) |

## 4. Architecture du serveur métier (M2, cadre M3)

Le serveur Java doit exposer **une seule classe d'entrée** : le listener UDP/DTLS
multi-pair. Les couches internes sont séparées :

```text
UdpListener (multi-pair, cookies DTLS, files bornées)
  └── DatagramDispatcher
        └── ProtocolDecoder (JsonProtocol.decodeRequest)
        └── SessionResolver (SessionStore.find)
        └── AccessPolicyGuard
        └── ActionHandlers
              ├── SearchHandler      (recherche villes, agences, trajets, départs)
              ├── BookingHandler     (création, statut, historique, annulation, reçu)
              ├── AuthHandler        (LOGIN, LOGOUT, REGISTER)
              └── AdminHandler       (CRUD agences, offres, affectation managers)
        └── Repositories (JDBC/PostgreSQL, transactions, idempotence)
```

### 4.1 Contraintes de conception
- **Aucun thread non borné par datagramme** : un pool fixe (ex. 8 workers) + files bornées.
- **Requête SQL paramétrée** ; jamais de concaténation de chaînes.
- **Identité exclusivement côté serveur** : le `Principal` est dérivé de la session,
  jamais d'un champ JSON.
- **Idempotence transactionnelle** : mutation + résultat stockés dans la même transaction.
- **Limites de taille** : datagrammes ≤ 1200 octets applicatifs ; réponse trop grande →
  `RESPONSE_TOO_LARGE`, pas de fragmentation.

## 5. Architecture mobile (M1, cadre M3)

```text
UI (Activity/Fragment Java + XML)
  └── ViewModel / Controller
        └── ApiClient (ExecutorService borné, 2 workers)
              ├── UdpTransport ou DtlsChannels.Channel
              ├── JsonProtocol (encode/décode, matcher)
              └── SessionManager (token en mémoire, effacé à LOGOUT)
```

### 5.1 Règles Android
- `INTERNET` dans le manifeste ; `ACCESS_COARSE_LOCATION` pour la proximité (optionnel).
- DatagramSocket **jamais** sur le thread UI.
- Token de session **en mémoire uniquement** (variable), effacé à LOGOUT ou à la fin.
- Reprise d'une mutation incertaine : conserver le `requestId` dans le ViewModel ;
  ne pas le persister dans les logs ni dans le code du reçu.
- Repli manuel de géolocalisation si la permission est refusée.

## 6. Séparation des responsabilités par module

| Module | Possède | Ne possède pas |
|---|---|---|
| `common/` | UdpTransport, AccessPolicy, SessionStore, PasswordHasher, LocationPolicy, FixedWindowRateLimiter | Tests, DTLS, JSON, dépendances BC |
| `protocol/` | JsonProtocol + tests d'assemblage | DTLS, sessions, transport |
| `dtls/` | DtlsChannels, ServerCertificateVerifier, LabIdentityTool | common/network, protocol |
| `mobile/` | API Android, UI, session mémoire | SQL, secrets, DTLS serveur |
| `server/` | Listener UDP/DTLS, dispatch, handlers, repos | UI, protocole de test |
| `database/` | Migrations, seed, scripts de vérif | Code Java applicatif |

## 7. Décisions techniques validées (non révisables sans accord des 3)

| Décision | Justification |
|---|---|
| Java 17 pour le code partagé et serveur | Compatibilité Android et JDK serveur |
| Bouncy Castle Jdk18on pour DTLS 1.2 | Preuve existante et verrouillée |
| PBKDF2-SHA256 600 000 itérations | Standard JDK, sans dépendance native ; à confirmer avant vrais comptes |
| Token session 256 bits, hash SHA-256 stocké | Jamais de jeton clair en BDD ni en log |
| UDP + JSON strict 1200 octets | Contrainte du cahier des charges, borne fixée et testée |
| Idempotence par `(user_id, request_id)` persistante | Élimine la double réservation sans verrou global |
| PostgreSQL `remaining_seats` décrémenté atomiquement | `UPDATE ... WHERE remaining_seats > 0` dans la transaction |
