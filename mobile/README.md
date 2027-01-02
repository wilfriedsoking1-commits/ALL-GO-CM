# Android — M1 (frontend ALL GO CM)

Projet Android **Java/XML** du module `mobile/` (package `cm.allgo`, `minSdk 24`).
Branche de travail : `feature/android-mvp-v2` ; une tâche = un commit = une PR vers
`feature/integration-mvp` (fusion réservée à M3).

État livré : **M1-S1 → M1-S7** — authentification, recherche paginée et fiche
agence, pré-réservation non payée avec reprise après réponse perdue, historique et
« Reçu de réservation » lus sur le serveur, annulation idempotente, administration
minimale. Le parcours réel parle au serveur M2 en UDP JSON v1 (port **50000**) ;
les données de démonstration restantes sont explicitement signalées comme fictives.

---

## 1. Prérequis

- **Android Studio** (SDK Android **37.0**, build-tools **37.0.0**) et **JDK 25**
  (version utilisée par la CI `.github/workflows/mobile-ci.yml`).
- Un téléphone Android sur le **même Wi-Fi** que le PC qui héberge le serveur M2,
  ou un émulateur disposant d'un accès réseau au serveur.
- Sur le PC : serveur M2 lancé sur `0.0.0.0:50000` en UDP et **pare-feu UDP 50000 ouvert**
  pour le réseau local.
- Sur le téléphone : si un VPN / Knox / filtrage local bloque l'UDP sortant de
  `cm.allgo` (`EPERM`), **exempter `cm.allgo`** du filtrage ou utiliser un appareil
  sans filtrage UDP.

## 2. Ouvrir et compiler dans Android Studio

1. **File → Open…** → sélectionner le dossier `C:\Users\LENOVO\Documents\ALL-GO-CM\mobile`
   (et non la racine du dépôt).
2. Laisser **Gradle Sync** terminer ; si Android Studio le demande, installer
   `platforms;android-37.0` et `build-tools;37.0.0` via le SDK Manager.
3. **Build → Make Project** (`Ctrl+F9`), puis **Run → Run 'app'** (`Shift+F10`)
   sur l'appareil connecté.

En ligne de commande (équivalent, utilisé par la CI) :

```powershell
cd C:\Users\LENOVO\Documents\ALL-GO-CM\mobile
.\gradlew.bat assembleDebug testDebugUnitTest --console=plain
```

Résultat attendu : `BUILD SUCCESSFUL`, **33 tests unitaires / 0 échec**.

## 3. Produire et installer l'APK

```powershell
.\gradlew.bat assembleDebug "-Pandroid.injected.testOnly=false" --console=plain
```

- APK : `mobile/app/build/outputs/apk/debug/app-debug.apk`.
- L'option `-Pandroid.injected.testOnly=false` rend l'APK **installable à la main**
  (sans marqueur `testOnly`, sinon Android refuse l'installation manuelle).
- Installation par USB/ADB :

  ```powershell
  adb devices
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```

- Installation manuelle : copier l'APK sur le téléphone, ouvrir le fichier et
  autoriser « Installer des applications inconnues » pour le gestionnaire de
  fichiers utilisé.

## 4. Configurer l'adresse IP du serveur

1. Sur l'**accueil**, dans la carte **CONNEXION SERVEUR**, saisir l'**IP LAN du PC**
   (ex. `192.168.10.164`), puis appuyer sur **PING**.
2. Le port UDP est **50000** (`ApiClient.DEFAULT_PORT`) ; l'adresse est mémorisée
   dans `allgo_prefs` (`server_host`) et réutilisée par tous les écrans.
3. **Ne pas saisir `127.0.0.1`** : depuis le téléphone, cela désigne le téléphone,
   pas le PC.
4. Si le PC change de Wi-Fi / hotspot, l'IP LAN change : **ressaisir la nouvelle IP**
   sur l'accueil (aucune adresse n'est codée en dur dans l'application).
5. Un `PING` vert confirme le lien UDP ; un échec indique IP erronée, serveur
   arrêté, pare-feu UDP 50000 fermé ou `EPERM` côté téléphone (voir §1).

## 5. Parcours pas à pas (à valider sur appareil)

1. **Se connecter** : « Mon compte » → Connexion (`LOGIN`) avec un compte voyageur
   seedé. La session est chiffrée dans AndroidKeyStore (`SessionStore`).
2. **Rechercher** : saisir villes de départ/destination et la date `JJ/MM/AAAA` →
   `SEARCH_TRAJETS` (pagination `nextCursor`, regroupement par `departureId`).
3. **Choisir un départ** : « Détail agence » → `GET_DEPART` + `GET_AGENCY` →
   comparer les tarifs.
4. **Pré-réserver (non payé)** : « Réserver » → `CREATE_BOOKING` avec
   `departureId`, `tarifId` et l'UUID d'enveloppe stable de `BookingRequestStore`.
   En cas de réponse perdue, l'écran affiche « Résultat inconnu » et le bouton
   **Vérifier le statut** appelle `GET_REQUEST_STATUS` avec le **même `requestId`**
   (une seule réservation, jamais de nouvel UUID).
5. **Historique et reçu** : « Mes réservations » → `LIST_MY_BOOKINGS` ; ouvrir une
   ligne → `GET_BOOKING_RECEIPT` → affichage « Non payé — à régler à l'agence » et
   partage du **« Reçu de réservation »** PDF (`ReceiptPdfGenerator` + `FileProvider`).
6. **Annuler** : depuis la liste ou le billet → `CANCEL_BOOKING` (idempotent) ;
   le statut serveur `CANCELLED` est relu et prévaut.
7. **Administration** (compte `AGENCY_MANAGER` ou `PLATFORM_ADMIN`) : « Mon compte »
   → **Administration** → `ADMIN_CREATE_DEPART` et `ADMIN_LIST_BOOKINGS`. Un
   voyageur ou un manager d'une autre agence reçoit `FORBIDDEN` du serveur ; le
   formulaire est alors désactivé.

## 6. Organisation du code

| Chemin | Rôle |
|---|---|
| `cm/allgo/MainActivity.java` | Accueil, saisie IP serveur, PING, carte compte, navigation. |
| `cm/allgo/AuthActivity.java`, `session/ServerAuthService.java` | `REGISTER`, `LOGIN`, `LOGOUT`, messages d'erreur. |
| `cm/allgo/session/SessionStore.java`, `TokenCipher.java` | Jeton chiffré (AndroidKeyStore), expiration, clé de compte. |
| `cm/allgo/network/ServerConfig.java`, `ApiClient.java`, `ApiResult.java` | IP mémorisée, client UDP JSON asynchrone, enveloppes v1. |
| `cm/allgo/network/OfferMapper.java`, `DepartureMapper.java`, `AgencyMapper.java`, `BookingMapper.java` | Mapping JSON serveur, pagination, UTC → `Africa/Douala`. |
| `cm/allgo/SearchActivity.java`, `ResultsActivity.java`, `DetailActivity.java` | Recherche paginée, regroupement par départ, fiche agence et tarifs. |
| `cm/allgo/AgencyDetailActivity.java`, `NearbyAgenciesActivity.java` | Départs/tarifs d'une agence, agences proches (Haversine). |
| `cm/allgo/BookingActivity.java`, `ConfirmationActivity.java` | `CREATE_BOOKING` / `GET_REQUEST_STATUS`, confirmation. |
| `cm/allgo/booking/` | `ApiBookingService`, `BookingRequestStore`, `ServerBookingHistory`, `ReceiptPdfGenerator`. |
| `cm/allgo/MyBookingsActivity.java`, `TicketActivity.java` | Historique `LIST_MY_BOOKINGS` et reçu `GET_BOOKING_RECEIPT`. |
| `cm/allgo/AdminActivity.java`, `admin/` | `ADMIN_LIST_BOOKINGS`, `ADMIN_CREATE_DEPART`, `AdminDepartValidator`. |
| `cm/allgo/data/`, `model/` | Données de démonstration **fictives** et modèles. |

## 7. Administration minimale (M1-S7)

- Actions uniquement : **`ADMIN_LIST_BOOKINGS`** (liste paginée des réservations)
  et **`ADMIN_CREATE_DEPART`** (création d'un départ). L'ancien appel v1
  `ADMIN_DISABLE_OFFER` a été retiré du parcours mobile.
- Formulaire `ADMIN_CREATE_DEPART` : `agencyId`, `trajetId`, `service`
  (`BUS`/`MOTO`/`TAXI`/`TRAIN`/`AVION`), `date` (`AAAA-MM-JJ`), `time` strictement
  `HH:MM:SS`, `capacity` (1..500), validés localement par `AdminDepartValidator`
  avant envoi. Le `departureId` renvoyé par le serveur est affiché ; le départ
  apparaît ensuite dans la recherche (`SEARCH_TRAJETS`).
- **Accès selon le rôle renvoyé par le serveur** : aucune décision locale sur le
  rôle (`LOGIN` ne le renvoie pas) ; `FORBIDDEN` désactive le formulaire et affiche
  le message d'erreur. Un manager ne voit que les réservations de **sa** agence.

## 8. Tests et CI

- **CI mobile** (`.github/workflows/mobile-ci.yml`) : `./gradlew assembleDebug
  testDebugUnitTest`, incluant tous les tests unitaires du module (`BookingMapperTest`,
  `AdminDepartValidatorTest`, `DepartureMapperTest`, `AgencyMapperTest`,
  `OfferMapperTest`, `BookingRequestStoreTest`, `TokenCipherTest`,
  `ExampleUnitTest`, `OfferTest`), et artefact `allgo-debug-apk`.
- **Contrôle local** : `python scripts/security_guard.py` → PASS (aucun secret ni IP
  codée en dur).
- **Preuves UDP réelles** contre la pile locale (`127.0.0.1:50002`, PostgreSQL
  dédié) : M1-S4 (fiche agence/tarifs), M1-S5 (`CREATE_BOOKING` →
  `LIST_MY_BOOKINGS` → `GET_BOOKING_RECEIPT` `UNPAID` → `CANCELLED`),
  M1-S6 (proxy de coupure → `GET_REQUEST_STATUS` avec le même `requestId`, une
  seule réservation), M1-S7 (`ADMIN_LIST_BOOKINGS` cloisonné par agence +
  `ADMIN_CREATE_DEPART` avec `places_dispo = capacity`, visible dans
  `SEARCH_TRAJETS` dès qu'un tarif existe — à générer par défaut côté serveur M2).
- **Historique (daté)** : parcours démo vérifié sur téléphone TECNO BF6 les
  05/12, 06/12 et 10/12/2026 (UI, annulation, auth, administration v1). Ces
  captures et résultats ne valident pas les versions M1-S4 → M1-S7 ; aucun test
  sur téléphone n'est revendiqué pour la livraison actuelle (ADB `offline` /
  `Error [31]` et émulateur non booté).

## 9. Git et périmètre

- Modifier **uniquement `mobile/**`** ; ne pas toucher `server/`, `database/`,
  `docs/`, `protocol/`, `scripts/` ni les fichiers des autres membres.
- 1 tâche = 1 commit = 1 PR `feat(mobile): M1-Sx …` vers
  `feature/integration-mvp` ; jamais de push direct sur `main`, `dev` ou
  `feature/integration-mvp` ; ne jamais fusionner sa propre PR ; pas de
  force-push / `reset --hard` / rebase.
- Merge quotidien §9.1 : `git fetch origin` puis
  `git merge origin/feature/integration-mvp`.
- **Aucun push ni PR sans validation explicite** de la responsable M1.
- Vocabulaire : « pré-réservation non payée », « reçu de réservation »,
  « places ALL-GO » ; jamais « payé ».
