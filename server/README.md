# Serveur métier — ALL GO CM (M2 : B01–B07)

Serveur Java UDP / DTLS 1.2 connecté à PostgreSQL avec transactions atomiques (`SELECT FOR UPDATE`), idempotence persistante (`request_results`), hachage PBKDF2 (`PasswordHasher`), sessions bornées (`SessionStore`) et contrôle d'accès par rôle (`AccessPolicy`).

## Structure
- `src/main/java/cm/allgo/server/` : `Main`, `ServerConfig`, `AllGoServer`, `UdpListener` (8 workers bornés), `DatagramDispatcher`, `PageBuilder`, `DbPool`, `SessionResolver`, `IdempotenceHasher`.
- `src/main/java/cm/allgo/server/handlers/` : `AuthHandler`, `SearchHandler`, `BookingHandler`, `AdminHandler`.
- `src/main/java/cm/allgo/server/repositories/` : interfaces + implémentations PostgreSQL JDBC (`repositories/pg/`).
- `src/test/java/cm/allgo/server/` : suite complète de tests unitaires, concurrence dernière place, idempotence après redémarrage, droits/rôles, pagination 1200 octets, proxy de pertes UDP et DTLS multi-pair.

## Compilation et lancement
Configurer `.env` à la racine (copier `.env.example`, ne jamais commiter `.env`).

```powershell
# Lancer les tests serveur complets (télécharge/vérifie postgresql-42.7.5.jar et teste contre PostgreSQL)
python server/scripts/test.py
```

Démarrage manuel du serveur (mode UDP dev ou DTLS) :
```powershell
$cp = "server/build;server/.deps/postgresql-42.7.5.jar;protocol/.deps/jackson-core-2.23.0.jar;dtls/.deps/*"
java -cp $cp cm.allgo.server.Main 0.0.0.0 50000
```
Variables optionnelles pour le mode DTLS : `SERVER_MODE=DTLS` (ou `BOTH`), `SERVER_P12_PATH`, `SERVER_P12_PASSWORD`.
