# Serveur métier — ALL GO CM (M2 : B01–B09)

Serveur Java 17 UDP / DTLS 1.2 connecté à PostgreSQL avec transactions atomiques (`SELECT FOR UPDATE`), idempotence persistante (`request_results`, `registration_requests`), hachage PBKDF2 (`PasswordHasher`), sessions bornées (`SessionStore`) et contrôle d'accès par rôle (`AccessPolicy`).

## Structure
- `src/main/java/cm/allgo/server/` : `Main`, `ServerConfig`, `AllGoServer`, `UdpListener` (8 workers bornés, file 256), `DatagramDispatcher`, `PageBuilder` (budget 1200 octets), `DbPool`, `SessionResolver`, `IdempotenceHasher`, `ServiceException`.
- `src/main/java/cm/allgo/server/handlers/` : `AuthHandler`, `SearchHandler`, `BookingHandler`, `AdminHandler`.
- `src/main/java/cm/allgo/server/repositories/` : interfaces + implémentations PostgreSQL JDBC (`repositories/pg/`).
- `src/test/java/cm/allgo/server/ServerIntegrationTests.java` : suite d'intégration complète contre PostgreSQL (UDP + DTLS multi-pair, concurrence dernière place à 8 threads, idempotence persistante après redémarrage, annulation idempotente, horloge réelle, unicité manager et droits par rôle).

## Prérequis
1. **JDK 17+** (`javac` et `java` dans `PATH`).
2. **Python 3** (pour exécuter les scripts de build et de test).
3. **PostgreSQL 16/18** initialisé avec les migrations `001` à `007` et `seed_demo.sql` (voir [`database/README.md`](../database/README.md)).
4. Fichier **`.env`** à la racine du dépôt (copier `.env.example`, ne jamais commiter `.env`).

## Compilation et lancement des tests
Depuis la racine du dépôt :

```powershell
# 1. Valider la base PostgreSQL (2 passes idempotentes)
powershell -ExecutionPolicy Bypass -File .\database\verify.ps1

# 2. Télécharger/vérifier les dépendances (.deps) et exécuter tous les scénarios serveur
python server/scripts/test.py

# 3. Garde-fou secrets / fichiers ignorés
python scripts/security_guard.py
```

Sous Linux / macOS :
```bash
bash database/verify.sh
python3 server/scripts/test.py
python3 scripts/security_guard.py
```

## Démarrage manuel du serveur et test `PING`
`server/scripts/test.py` compile `server/build` et résout les bibliothèques dans `server/.deps`, `protocol/.deps` et `dtls/.deps`.  
Lancement en mode **UDP** local (`127.0.0.1:50000` par défaut ou arguments `<bind> <udpPort>`) :

```powershell
# Windows (PowerShell)
$cp = "server/build;server/.deps/postgresql-42.7.5.jar;protocol/.deps/jackson-core-2.23.0.jar;dtls/.deps/*"
java -cp $cp cm.allgo.server.Main 127.0.0.1 50000
```
```bash
# Linux / macOS
cp="server/build:server/.deps/postgresql-42.7.5.jar:protocol/.deps/jackson-core-2.23.0.jar:dtls/.deps/*"
java -cp "$cp" cm.allgo.server.Main 127.0.0.1 50000
```

Options supplémentaires prises en charge par `ServerConfig` (via `.env`, variables d'environnement ou CLI) :
- `SERVER_MODE=UDP|DTLS|BOTH` ou `--mode=DTLS`
- `SERVER_DTLS_PORT=50443` ou `--dtls-port=50443`
- `SERVER_P12_PATH`, `SERVER_P12_PASSWORD` (requis en mode `DTLS` ou `BOTH`)
- `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `ALLGO_TIMEZONE` (`Africa/Douala` par défaut)

Test rapide `PING` sur le port UDP démarré (`127.0.0.1:50000`) :
```python
python -c "import socket, uuid, json; s=socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.settimeout(3); req={'v':1,'requestId':str(uuid.uuid4()),'action':'PING','payload':{}}; s.sendto(json.dumps(req).encode(), ('127.0.0.1', 50000)); print(s.recvfrom(2048)[0].decode())"
```
Réponse attendue : `{"v":1,"requestId":"...","ok":true,"data":{"serverTime":"..."}}`.
