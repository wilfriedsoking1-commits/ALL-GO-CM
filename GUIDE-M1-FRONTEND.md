# Guide M1 — Frontend Android ALL GO CM
Version 2.0 — 18 novembre 2026.

## Objectif
Construire l'application Android native en Java qui permet à un voyageur de :
- rechercher des agences et des départs entre deux villes
- réserver un départ
- consulter son billet et son historique
- annuler une réservation

## Démarrage rapide

### 1. Prérequis
- Android Studio (version actuelle)
- JDK 17
- Téléphone Android minSdk 24 (Android 7.0)
- Accès au réseau LAN du PC serveur

### 2. Créer le projet
```bash
cd all-go-cm
git fetch origin
git checkout -b feature/android-mvp origin/dev
```

Dans Android Studio : New Project → Empty Views Activity → Java
- Package : `cm.allgo`
- minSdk : 24
- targetSdk : 34
- Dossier : `all-go-cm/mobile`

### 3. Intégrer le module common
Dans `mobile/build.gradle` :
```gradle
dependencies {
    implementation project(':common')
    // ou : implementation files('../common/build')
}
```
Le module `common` contient `UdpTransport`, `SessionStore`, `AccessPolicy`.
Ne pas copier les sources : référencer le module.

### 4. Manifest
Ajouter dans `AndroidManifest.xml` :
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
```

## Architecture de l'application

```text
Activity (UI)
  └── ViewModel ou Controller
        └── ApiClient (ExecutorService, 2 workers)
              ├── UdpTransport (UDP clair) ou DtlsChannels.Channel (DTLS)
              ├── JsonProtocol (encode/décode)
              └── SessionManager (token en mémoire)
```

### Règles absolues
- **Aucun** appel réseau sur le thread UI
- **Aucun** jeton de session dans les logs
- **Aucun** mot de passe stocké en clair
- Le `requestId` d'une mutation est conservé dans le ViewModel (pas dans les logs)
- `UnknownOutcomeException` → afficher « Résultat inconnu — vérifier le statut », PAS « échec »

## Écrans à construire (ordre)

| Ordre | Écran | Action API | Priorité |
|---|---|---|---|
| 1 | Accueil + recherche | — | P0 |
| 2 | Résultats de recherche | SEARCH_TRAJETS | P0 |
| 3 | Détail agence | GET_AGENCY | P0 |
| 4 | Comparateur de prix | — (local) | P0 |
| 5 | Réservation | CREATE_BOOKING | P0 |
| 6 | Confirmation | — | P0 |
| 7 | Mes réservations | LIST_MY_BOOKINGS | P0 |
| 8 | Détail billet | GET_BOOKING_RECEIPT | P1 |
| 9 | Géolocalisation | — | P1 |
| 10 | Admin | ADMIN_* | P1 |

## Appeler le serveur

### UDP clair (développement)
```java
UdpTransport transport = new UdpTransport(
    new InetSocketAddress("192.168.1.100", 50000));
UUID requestId = UUID.randomUUID();
byte[] payload = JsonProtocol.request(requestId, Action.SEARCH_TRAJETS, null,
    Map.of("originCity", "Yaoundé", "destCity", "Douala", "limit", 5));
byte[] response = transport.exchange(requestId, payload, JsonProtocol::matches);
JsonProtocol.Response resp = JsonProtocol.decodeResponse(response);
```

### DTLS (production)
```java
DtlsChannels.Channel channel = DtlsChannels.connect(
    new DatagramSocket(),
    new InetSocketAddress("192.168.1.100", 50000),
    certificateVerifier);
byte[] response = channel.exchange(requestId, payload, JsonProtocol::matches);
```

## Pièges courants
- `127.0.0.1` sur téléphone = le téléphone lui-même, pas le PC → utiliser l'IP LAN du PC
- Ne pas confondre `limit` (nombre d'items) et `limit` de taille du datagramme
- Les prix sont des entiers XAF, pas des doubles
- Les dates dans les échanges sont UTC ISO 8601 ; afficher en `Africa/Douala`
- Si la permission GPS est refusée : ne jamais bloquer, proposer le repli manuel
- Le PDF du reçu est généré localement, PAS envoyé par UDP
