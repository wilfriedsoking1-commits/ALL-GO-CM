# Guide M2 — Backend et BDD ALL GO CM
Version 2.0 — 18 novembre 2026.

## Objectif
Construire le serveur Java qui :
- reçoit les requêtes UDP (clair ou DTLS)
- valide le protocole JSON
- résout la session et les droits d'accès
- exécute les opérations métier (recherche, réservation, admin)
- persiste dans PostgreSQL avec transactions et idempotence

## Démarrage rapide

### 1. Prérequis
- JDK 17+
- PostgreSQL 15+ (local ou Docker)
- Le module `common/` (déjà dans le dépôt)

### 2. Créer le projet
```bash
cd all-go-cm
git fetch origin
git checkout -b feature/database-booking origin/dev
```

Structure attendue :
```text
server/
├── src/main/java/cm/allgo/server/
│   ├── Main.java              # Point d'entrée, listener UDP
│   ├── UdpListener.java       # Réception multi-pair
│   ├── DatagramDispatcher.java# Route vers le bon handler
│   ├── ProtocolDecoder.java   # JsonProtocol.decodeRequest
│   ├── SessionResolver.java   # SessionStore.find
│   ├── handlers/
│   │   ├── SearchHandler.java
│   │   ├── BookingHandler.java
│   │   ├── AuthHandler.java
│   │   └── AdminHandler.java
│   └── repositories/
│       ├── UserRepository.java
│       ├── AgencyRepository.java
│       ├── DepartureRepository.java
│       ├── BookingRepository.java
│       └── RequestResultRepository.java
├── src/test/java/cm/allgo/server/
├── build/
└── README.md
```

### 3. Lancer le serveur
```bash
javac --release 17 -d server/build $(find server/src/main -name '*.java')
java -cp server/build cm.allgo.server.Main 0.0.0.0 50000
```

## Initialisation de la base

```sql
-- Utilisateur et base
CREATE USER allgocm_app WITH PASSWORD 'REPLACE_LOCALLY';
CREATE DATABASE allgocm OWNER allgocm_app;

-- Migrations (dans l'ordre)
psql -U allgocm_app -d allgocm -f database/migrations/001_villes.sql
psql -U allgocm_app -d allgocm -f database/migrations/002_entreprises.sql
psql -U allgocm_app -d allgocm -f database/migrations/003_trajets.sql
psql -U allgocm_app -d allgocm -f database/migrations/004_users.sql
psql -U allgocm_app -d allgocm -f database/migrations/005_reservations.sql
psql -U allgocm_app -d allgocm -f database/seed/seed_demo.sql
```

## Règle d'or de la réservation (B04)

La création d'une réservation est une **transaction unique** :

```java
void createBooking(Long userId, UUID requestId, String departureId, String tarifId) {
    // 1. Verrouiller le départ
    Departure dep = departureRepo.lockForUpdate(departureId);
    if (dep == null) throw new NotFound();
    if (dep.getStatut().equals("OPEN") && dep.getPlacesDispo() > 0) {
        // 2. Vérifier l'idempotence
        Optional<Result> existing = requestResultRepo.find(userId, requestId);
        if (existing.isPresent()) return existing.get(); // Rejeu, pas de double
        // 3. Décrémenter atomiquement
        int updated = departureRepo.decrementPlaces(dep.getId());
        if (updated == 0) throw new NoCapacity();
        // 4. Insérer la réservation
        Booking b = bookingRepo.insert(userId, dep, tarifId, requestId);
        // 5. Stocker le résultat pour l'idempotence future
        requestResultRepo.insert(userId, requestId, b);
        return b;
    } else {
        throw new NoCapacity() / AlreadyDeparted;
    }
}
```

## Erreurs courantes à éviter
- **Créer un thread par datagramme** : utiliser un pool fixe (8 workers)
- **Construire le Principal depuis le JSON** : l'identité vient de la session
- **Exposer le SQL dans les messages d'erreur** : renvoyer `INTERNAL_ERROR` générique
- **Oublier `FOR UPDATE`** : la dernière place peut être réservée par deux clients
- **Oublier `request_results`** : le redémarrage du serveur ne doit pas créer de double
- **Accepter un prix ou une date du client** : le serveur utilise les valeurs BDD

## Tests minimums avant PR
```bash
# Test de concurrence dernière place (2 threads)
java -cp server/build cm.allgo.server.test.LastSeatTest

# Test d'idempotence (rejeu meme UUID)
java -cp server/build cm.allgo.server.test.IdempotenceTest

# Test de droits (A ne peut pas lire B)
java -cp server/build cm.allgo.server.test.AccessTest
```
