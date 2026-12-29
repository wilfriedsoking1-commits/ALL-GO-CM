# Android — M1 (frontend)

Projet Android **Java/XML** du module `mobile/` pour ALL GO CM.
Branche de travail : `feature/android-mvp` — Pull Requests vers `dev`.

**État : M01 → M06 + annulation (F07) + authentification (F01/F02) +
administration (F08/M06) implémentés et compilés.** L'interface est finalisée
(fond blanc, cartes, écran détail, mode sombre). **L'inscription, la connexion
et la déconnexion passent par le serveur réel** (`REGISTER`, `LOGIN`, `LOGOUT`) ;
aucun compte n'est stocké localement. **L'écran Administration interroge le
serveur réel** (`ADMIN_LIST_BOOKINGS`, `ADMIN_DISABLE_OFFER`) et le refus de
rôle est contrôlé côté serveur. La recherche, la réservation, la reprise et
l'annulation utilisent le serveur réel dès qu'une IP est configurée ; le mode
**démonstration** reste disponible explicitement si le serveur n'est pas joignable
(voir « Connexion au serveur M2 »). Les données
affichées en démonstration sont **fictives** et signalées comme telles dans
l'interface. Les exigences du cahier des charges non encore couvertes sont
listées dans « Limites connues / reste à faire ».

## Prérequis

- Android Studio avec SDK Android, JDK 17, **minSdk 24**.
- Package : `cm.allgo`.
- Téléphone physique en débogage USB, sur le **même réseau** que le serveur.
  Depuis le téléphone, `127.0.0.1` ne désigne pas le PC.

## Compiler et installer

```powershell
cd C:\Users\LENOVO\Documents\ALL-GO-CM\mobile
.\gradlew.bat assembleDebug --console=plain
```

Résultat attendu : `BUILD SUCCESSFUL`.
APK debug : `app/build/outputs/apk/debug/app-debug.apk`.

Dans Android Studio : **Run** sur le téléphone connecté.

## APK et installation

- APK produit : `app/build/outputs/apk/debug/app-debug.apk`.
- Installation par USB/ADB :

  ```powershell
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```

- **Installation manuelle** (copie du fichier sur le téléphone) : Gradle marque
  parfois l'APK `testOnly`, et Android refuse alors l'installation
  (« Application non installée »). Pour un APK installable à la main :

  ```powershell
  .\gradlew.bat assembleDebug "-Pandroid.injected.testOnly=false" --console=plain
  ```

- APK de démonstration fourni avec le rendu : `allgo-cm-m1-ui-v6-debug.apk`
  (SHA-256 `FC5F9B27FED4803F391CB25DCCF003F68648CDF224F520ED30BFEBBCDD924535`,
  **7 112 059 octets**). Cette version ajoute l'**administration** :
  ouverture depuis « Mon compte », liste des réservations
  (`ADMIN_LIST_BOOKINGS`), désactivation d'un départ
  (`ADMIN_DISABLE_OFFER`) avec confirmation et validation d'UUID. Le refus
  d'un voyageur est renvoyé par le serveur (`FORBIDDEN`) et affiché
  « Accès réservé aux administrateurs. »
- Versions précédentes conservées : `allgo-cm-m1-ui-v5-debug.apk`
  (authentification F01/F02 ; SHA-256
  `13FCD54145EDADD2CB899457CA9E23C79B5F80BE1205B9A7A5DD6ADDD604160E`),
  `allgo-cm-m1-ui-v4-debug.apk` (F07), `allgo-cm-m1-ui-v3-debug.apk`,
  `allgo-cm-m1-ui-v2-debug.apk`.

## Parcours disponible

```
Accueil
 ├─ Rechercher un départ → Résultats → Détail agence → Réserver → Confirmation
 ├─ Mes réservations → Billet → Partager le reçu PDF / Annuler
 ├─ Agences proches → position ou saisie manuelle
 ├─ Mon compte → Inscription / Connexion → Déconnexion
 └─ PING → état du serveur
```

- **Recherche** : départ, destination, date `JJ/MM/AAAA`. Champs vides → `setError`
  + `requestFocus()` + Toast « Champ obligatoire ».
- **Résultats** : cartes avec agence, trajet, date, heure, prix en **XAF**, places.
- **Détail** : récap complet + bouton **Réserver**.
- **Confirmation** : référence de réservation et identifiant de demande (UUID).

## Organisation du code

| Chemin | Rôle |
|---|---|
| `cm/allgo/MainActivity.java` | Accueil, IP du serveur, PING, carte compte, navigation. |
| `cm/allgo/AuthActivity.java` | Inscription (F01), connexion (F02), messages serveur. |
| `cm/allgo/session/ServerAuthService.java` | `REGISTER` → `LOGIN`, `LOGOUT`, mapping des erreurs. |
| `cm/allgo/session/SessionStore.java` | Jeton, e-mail, nom, expiration, clé de compte. |
| `cm/allgo/network/ServerConfig.java` | Adresse du serveur mémorisée (`allgo_prefs`). |
| `cm/allgo/SearchActivity.java` | Saisie et validation des filtres. |
| `cm/allgo/ResultsActivity.java` | Liste des offres, états chargement/erreur, pagination. |
| `cm/allgo/DetailActivity.java` | Détail d'une offre + accès à la réservation. |
| `cm/allgo/BookingActivity.java` | Réservation, reprises avec le même UUID. |
| `cm/allgo/ConfirmationActivity.java` | Confirmation. |
| `cm/allgo/MyBookingsActivity.java`, `TicketActivity.java` | Historique et billet. |
| `cm/allgo/NearbyAgenciesActivity.java` | Agences proches (GPS + saisie manuelle). |
| `cm/allgo/AdminActivity.java` | Écran Administration (F08) : liste, désactivation, erreurs. |
| `cm/allgo/admin/AdminService.java` | `ADMIN_LIST_BOOKINGS`, `ADMIN_DISABLE_OFFER`, rôle et erreurs. |
| `cm/allgo/admin/AdminBooking.java` | Modèle d'une réservation admin. |
| `cm/allgo/network/ApiClient.java` | Client UDP JSON asynchrone. |
| `cm/allgo/network/ApiResult.java` | États `OK` / `ERROR` / `TIMEOUT` / `INVALID_RESPONSE`. |
| `cm/allgo/network/OfferMapper.java` | JSON serveur → `Offer`, UTC → `Africa/Douala`, `nextCursor`. |
| `cm/allgo/booking/` | Service de réservation, UUID persistant, historique, génération PDF. |
| `cm/allgo/data/` | `DemoOffers`, `DemoAgencies` : **données fictives**. |
| `cm/allgo/model/` | `Offer`, `Agency`. |

## Données de démonstration

`DemoOffers` fournit 3 offres fictives (Agence Démo Express / Confort / Voyages,
07:00 / 09:30 / 13:00, 4000 / 5500 / 3500 XAF, 12 / 5 / 20 places).
`DemoAgencies` fournit 6 agences fictives avec coordonnées.
La date saisie est transmise et affichée ; sans date : « Non précisée ».
Les offres restent identiques quelle que soit la date tant qu'il n'y a pas de serveur.

## Réseau (M03)

- `ApiClient` utilise un `ExecutorService` mono-thread ; le callback est appelé sur
  le **thread UI** via `Handler(Looper.getMainLooper())`.
- Enveloppe v1 : `{"v":1,"requestId":"UUID","action":"...","sessionToken":null,"payload":{...}}`.
- Actions implémentées côté client : `PING`, `SEARCH_OFFERS` (prêt pour la réservation).
- 3 envois maximum, attentes 1 s / 2 s / 4 s, délai absolu ~7 s, **même UUID et mêmes
  octets** à chaque reprise. Réponses avec un autre `requestId` ignorées sans
  prolonger le délai.
- Tampon de 1201 octets : les datagrammes > 1200 octets sont rejetés.
- Adresse IP configurable sur l'accueil et mémorisée dans `allgo_prefs` (`server_host`) ;
  port par défaut **50000**.
- Sans serveur : « Délai dépassé : serveur injoignable (mode démonstration) »,
  l'application reste utilisable.

> Le serveur de `network-demo/` répond à un PING **texte** (`PING <uuid>`), pas au JSON.
> Le vrai PONG JSON nécessite le serveur M2 conforme à `docs/03-protocole-udp.md`.

## Authentification (F01/F02)

- **Serveur réel uniquement** : `ServerAuthService` envoie `REGISTER`
  (`email`, `displayName`, `password`), puis enchaîne automatiquement sur
  `LOGIN` car `REGISTER` ne renvoie que l'`userId` ; `LOGIN` fournit
  `sessionToken` et `expiresAt`.
- Le jeton est conservé dans les `SharedPreferences` privées de l'application
  (`allgo_session`) et joint aux requêtes privées. Aucun mot de passe n'est
  stocké et aucun compte local de secours n'existe.
- Le serveur ne renvoie pas le nom affiché dans `LOGIN` : l'application le
  mémorise localement pour l'e-mail concerné (`allgo_profiles`).
- **Déconnexion** : la session locale est effacée immédiatement, puis `LOGOUT`
  révoque le jeton côté serveur en arrière-plan (sans bloquer l'interface).
- **Isolation par compte** : `SessionStore.ownerKey` dérive une clé de l'e-mail
  connecté. Historique, UUID de reprise et réservations démo sont séparés par
  compte ; sans session, ils restent dans l'espace « invité ».
- Erreurs traduites : serveur non configuré, serveur injoignable, identifiants
  invalides, e-mail déjà utilisé, trop de tentatives, réponse incomplète.
- L'adresse du serveur se renseigne sur l'accueil (**CONNEXION SERVEUR**) et
  s'applique aussi à l'écran d'authentification.

> Parcours validé de bout en bout le 05/12/2026 depuis un téléphone physique,
> en Wi-Fi partagé avec le PC, contre une instance du code `origin/main`
> (serveur UDP + PostgreSQL). Voir les tests réalisés plus bas.

## Réservation (M04)

- Un UUID de demande est généré puis conservé dans `SharedPreferences` tant que le
  résultat n'est pas certain (`BookingRequestStore`).
- `DemoBookingService` est **idempotent** : un même UUID ne crée qu'une seule
  réservation. La case « Simuler une réponse perdue (test) » permet de vérifier le
  scénario critique.
- Réponse perdue → **« Résultat inconnu — vérifier le statut »**, jamais
  « réservation échouée ». Le bouton **Vérifier le statut** retrouve la même référence.
- `BookingService` est une interface : `DemoBookingService` sera remplacé par
  `ApiBookingService` (`CREATE_BOOKING` / `GET_REQUEST_STATUS`) sans changer les écrans.

## Historique, billet et PDF (M05)

- `BookingHistoryStore` enregistre les réservations confirmées, une seule fois par
  référence, et les affiche dans **Mes réservations**.
- `ReceiptPdfGenerator` crée le reçu en PDF avec `PdfDocument` (A4) dans
  `cacheDir/receipts/`, sans dépendance externe.
- Partage via `FileProvider` (`<applicationId>.fileprovider`, `<cache-path>` `receipts/`)
  et `Intent.ACTION_SEND` avec `FLAG_GRANT_READ_URI_PERMISSION`.

## Annulation (F07)

- Chaque réservation porte un **statut** (`CONFIRMED` / `CANCELLED`) et sa date
  d'annulation, persistés dans `BookingHistoryStore`.
- **Mes réservations** affiche une pastille de statut et un bouton **Annuler**
  (absent si la réservation est déjà annulée), avec confirmation.
- Le **billet** propose la même action et met à jour sa pastille après coup.
- L'annulation est **idempotente** : appeler `cancelBooking` deux fois renvoie le
  même état annulé sans second effet (aucune double restitution).
- `BookingService.cancelBooking(...)` et `ApiClient.cancelBooking(...)`
  (`CANCEL_BOOKING`, `bookingId`) préparent le branchement serveur ; la version
  réelle restituera la place côté serveur.

## Agences proches (M06)

- `ACCESS_COARSE_LOCATION` demandé **uniquement** quand on appuie sur
  « Utiliser ma position », avec justification si nécessaire.
- Position récente (`NETWORK_PROVIDER`, puis `GPS_PROVIDER`) ou écoute avec timeout 5 s.
- Distance **à vol d'oiseau** (Haversine) et tri par distance.
- Refus ou position indisponible → **saisie manuelle** d'une ville, sans accent requis.
- Aucune coordonnée n'est écrite dans Logcat.

## Administration (F08 / M06)

- **Accès** : carte « Mon compte » → bouton **Administration**, visible quand une
  session est ouverte. L'écran rappelle que chaque action est contrôlée par le
  serveur.
- **Liste** : `ApiClient.adminListBookings(cursor, limit)` envoie
  `ADMIN_LIST_BOOKINGS` et `AdminService` traduit chaque ligne (référence, statut,
  trajet, date/heure, agence, départ, prix XAF) dans `AdminBooking`. Pagination
  par `nextCursor` et bouton **Charger plus**.
- **Désactivation** : bouton **Désactiver** sur une carte ou saisie d'un UUID de
  départ dans le champ dédié, avec **dialogue de confirmation**. L'UUID est
  validé côté application avant l'envoi (`ADMIN_DISABLE_OFFER`).
- **Sécurité** : le serveur vérifie le rôle du jeton. Un voyageur reçoit
  `FORBIDDEN` et l'écran affiche « Accès réservé aux administrateurs. » ;
  aucune donnée admin n'est renvoyée.
- Erreurs traduites : `UNAUTHENTICATED` (reconnexion), `NO_SERVER`,
  `SERVER_UNREACHABLE`, `ERROR`.

## Tests et preuves

Vérifié le **05/12/2026** sur téléphone Android (TECNO BF6) :

- `assembleDebug` → **BUILD SUCCESSFUL** ;
- installation ADB → **Success**, APK sans `testOnly` ;
- parcours démo complet : accueil → recherche → résultats → détail → réservation
  → confirmation ;
- historique, billet/PDF et agences proches ouverts sans erreur ;
- mode sombre vérifié ;
- **annulation (F07) validée le 06/12/2026** : confirmation, statut « Annulée »
  persistant après redémarrage, bouton d'annulation masqué ensuite ; le billet
  affiche la pastille « Annulée ».
- **authentification (F01/F02) validée de bout en bout le 05/12/2026** depuis le
  téléphone contre une instance réelle (`origin/main` + PostgreSQL temporaire) :
  inscription (le serveur exige 12 caractères minimum), connexion automatique
  avec nom affiché, déconnexion confirmée (retour « Mode invité »), puis
  reconnexion avec le même compte. Côté PC, le même contrat a été vérifié :
  inscription, doublon refusé (`BAD_REQUEST`), connexion, mauvais mot de passe
  refusé (`UNAUTHENTICATED`), déconnexion et reconnexion.
- **administration (F08/M06) validée le 10/12/2026** sur téléphone contre le
  serveur réel + PostgreSQL temporaire : connexion admin, ouverture de
  l'écran Administration, liste de 3 réservations avec pagination
  (`nextCursor`), désactivation d'un départ après confirmation (bouton
  « Départ désactivé » et rafraîchissement de la liste), puis connexion
  voyageur et refus serveur `FORBIDDEN` affiché « Accès réservé aux
  administrateurs. ». Côté PC, le contrat admin a été vérifié
  (`admin-test.py`) : liste, désactivation (`offer.active=false`), refus
  voyageur sur les deux actions, UUID malformé `NOT_FOUND`.

| Scénario | Résultat attendu |
|---|---|
| Recherche vide | Message clair, possibilité de corriger le filtre. |
| Résultats | Agence, trajet, date, heure, prix XAF et places cohérents. |
| Détail | Récap complet + bouton Réserver. |
| Pas de serveur | Erreur compréhensible, application non bloquée pendant ~7 s. |
| Réponse perdue | Résultat inconnu, même UUID, une seule réservation. |
| Mes réservations | Ligne visible → billet → reçu PDF partagé. |
| Annulation | Confirmation → statut « Annulée » persistant ; seconde annulation sans effet. |
| Connexion sans serveur | Message « Serveur injoignable » après le délai, formulaire réutilisable. |
| Inscription serveur | Compte créé, connexion automatique, nom affiché sur l'accueil. |
| Déconnexion | Confirmation, retour « Mode invité », jeton révoqué côté serveur. |
| Administration (admin) | Liste des réservations, désactivation confirmée, statut mis à jour. |
| Administration (voyageur) | « Accès réservé aux administrateurs. », aucune donnée admin. |
| GPS refusé | Saisie manuelle toujours possible. |
| Agences proches | Liste triée par distance avec mention fictive. |

## Captures

Les captures de l'interface finale seront rangées dans `mobile/docs/captures/`
(dossier de livraison actuel : `Desktop\allgocm\captures`) :

| Écran | Fichier |
|---|---|
| Accueil | `01-accueil.png` |
| Recherche | `02-recherche.png` |
| Résultats | `03-resultats.png` |
| Détail | `04-detail.png` |
| Réservation | `05-reservation.png` |
| Confirmation | `06-confirmation.png` |
| Mes réservations | `07-mes-reservations.png` |
| Billet / PDF | `08-billet.png` |
| Billet annulé | `08-billet-annule.png` |
| Mon compte (accueil) | `09-mon-compte.png` |
| Authentification serveur | `10-auth-serveur.png` |
| Agences proches | `11-agences-proches.png` |
| Mode sombre | `12-mode-sombre.png` |
| Compte connecté (serveur réel) | `13-compte-connecte.png` |
| Administration (admin) | `14-admin.png` |
| Administration (refus voyageur) | `15-admin-refus.png` |

Les images seront ajoutées au dépôt après la dernière passe de captures sur
téléphone.

## Connexion au serveur M2

Le backend métier (**B01–B07**) est disponible dans `server/` sur la branche
`main` : serveur Java **UDP / DTLS 1.2** connecté à **PostgreSQL** (transactions
atomiques, idempotence persistante, sessions et rôles), port **50000**.
Références : `server/README.md` et `docs/03-protocole-udp.md`.

- Configurer `.env` à la racine (copier `.env.example`, **ne jamais commiter `.env`**).
- Démarrage (mode UDP dev ou DTLS) :

  ```powershell
  $cp = "server/build;server/.deps/postgresql-42.7.5.jar;protocol/.deps/jackson-core-2.23.0.jar;dtls/.deps/*"
  java -cp $cp cm.allgo.server.Main 0.0.0.0 50000
  ```

- Depuis le téléphone : saisir l'**IP LAN du PC** sur l'accueil, port **50000**,
  téléphone et PC sur le **même Wi-Fi**. `127.0.0.1` désigne le téléphone, pas le PC.
- Le contrat d'échange est `docs/integration/contrat-mobile-backend.md` (enveloppe v1,
  `SEARCH_TRAJETS`, `CREATE_BOOKING`, `GET_REQUEST_STATUS`).

**Branché côté mobile :**

1. Authentification F01/F02 (`REGISTER`, `LOGIN`, `LOGOUT`) — voir
   « Authentification (F01/F02) ».
2. Administration F08 (`ADMIN_LIST_BOOKINGS`, `ADMIN_DISABLE_OFFER`) — voir
   « Administration (F08 / M06) ».
3. Recherche réelle `SEARCH_TRAJETS`, avec conservation de `departureId` et `tarifId`.
4. Réservation, reprise et annulation réelles (`CREATE_BOOKING`,
   `GET_REQUEST_STATUS`, `CANCEL_BOOKING`) avec UUID d'enveloppe stable.
5. Session et jeton joints aux requêtes ; réservations isolées par compte.

**Reste à valider côté mobile :**

1. Tester le parcours complet recherche → réservation → annulation sur
   téléphone contre le vrai serveur et l'IP LAN (l'authentification est déjà
   validée de bout en bout).
2. Remplacer l'historique local par la synchronisation paginée `LIST_MY_BOOKINGS`
   et charger les reçus avec `GET_BOOKING_RECEIPT` au retour sur un autre appareil.
3. Valider le même parcours sur DTLS ; le client Android utilise encore UDP clair.

## Limites connues / reste à faire

État réel du mobile face au cahier des charges (`docs/01-cahier-des-charges.md`) :

| Exigence | État |
|---|---|
| F01 Inscription | Fait contre le serveur réel (`REGISTER` + `LOGIN`), testé de bout en bout sur téléphone. |
| F02 Connexion / déconnexion | Fait contre le serveur réel (`LOGIN`, `LOGOUT`), testé de bout en bout ; jeton et expiration gérés. |
| F03 Recherche | Branchée sur `SEARCH_TRAJETS` si une IP serveur est configurée ; repli démo explicite disponible. |
| F04 Détail | Fait. |
| F05 Réservation | Branchée sur `CREATE_BOOKING` avec `departureId`, `tarifId` et UUID stable ; démo conservée hors serveur. |
| F06 Mes réservations | Historique local isolé par compte ; synchronisation `LIST_MY_BOOKINGS` restante. |
| F07 Annulation | Branchée sur `CANCEL_BOOKING` pour les UUID serveur ; démo conservée pour les anciennes réservations fictives. |
| F08 Administration | Fait contre le serveur réel (`ADMIN_LIST_BOOKINGS`, `ADMIN_DISABLE_OFFER`), testé sur téléphone ; rôle vérifié côté serveur. |
| F09 Réseau | PING, authentification, recherche, réservation, annulation et administration branchés en UDP clair. |
| F10 Reprise | Branchée sur `GET_REQUEST_STATUS` avec le même UUID que la création. |

Ordre de validation : build/lint Android, base seedée, parcours E2E sur téléphone,
puis synchronisation de l'historique et validation DTLS. Le périmètre reste **bus uniquement**.

## Git

- Ne travailler que dans `mobile/` ; **ne pas ajouter** `dtls/`, `protocol/`, `scripts/`.
- Commit par étape cohérente **après accord explicite** ; ne pousser que si la
  demande « push » est écrite.
- Flux : branche `feature/*` → PR vers `dev` → `main`. Ne pas toucher `main`.
- `gh` n'est pas installé localement : ouvrir les PR depuis l'interface GitHub,
  base `dev`, compare `feature/android-mvp`.
- PR A : bootstrap Android. PR B : recherche, réservation et annulation. PR C :
  authentification serveur (F01/F02), isolation par compte et administration
  (F08/M06).
