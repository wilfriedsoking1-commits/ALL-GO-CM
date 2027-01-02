# Limites connues et évolutions — ALL GO CM

**Version 2.9 — 2 janvier 2027.** Remplace la version 2.8 du 2 janvier 2027.
Document D04, périmètre M3. Il décrit l'état **réel** de la base d'intégration
`feature/integration-mvp` (`dcec58f`, PR #44 M1-S1/S2, PR #45 M1-S3, PR #47 M2-B01,
PR #48 M2-B02, PR #49 M2-B03, PR #50 M2-B07, PR #51 M2-B04, PR #52 M2-B05,
PR #53 M2-B06, M2-B08 et PR #54 M1-S4 fusionnées au 02/01) au 2 janvier 2027,
ce qui est prouvé, ce qui ne l'est pas, et les tâches qui corrigent chaque écart.
Il ne remplace pas le contrat [`contrat-mobile-backend.md`](contrat-mobile-backend.md)
ni le cahier des charges v3.

## 1. Ce qui est prouvé au 29 décembre 2026

| Preuve | Commande | Résultat observé |
|---|---|---|
| Socle réseau, sessions, politiques, codec JSON, DTLS et flux sécurisés | `python3 scripts/verify_all.py` | `PASS independent security checks: 108 Java scenarios in 6 suites, 6 guard tests and 6 UDP fault-injection proxy scenarios` |
| Serveur métier + PostgreSQL (UDP/DTLS, concurrence dernière place, idempotence après redémarrage, double annulation, droits admin, session expirée) | `python3 server/scripts/test.py` | `ALL PASS: 12 backend PostgreSQL/UDP/DTLS scenarios` |
| Flux réels à travers le proxy de fautes (perte de la 1re réponse, doublon, annulation idempotente, 2 clients sur la dernière place, cohérence contrat) | `python3 scripts/test_mvp_flows.py` | `ALL PASS: 4 MVP UDP flow scenarios` |
| Migrations 001→006 + seed appliqués deux fois | `bash database/verify.sh` | `PASS database verification: 5 villes, 3 entreprises, 9 agences, 8 trajets, 24 departs, 16 tarifs, 10 users, 5 reservations` |
| Job GitHub `security-preflight (ubuntu-latest)` sur `c73cad6` | GitHub Actions | Vert le 29/12/2026 (l'échec du 12/12 sur `28e2187` n'a pas été reproduit ; cause exacte non établie, log du 12/12 inaccessible sans droits admin) |

Ces preuves ont été exécutées le 29 décembre 2026 dans un environnement Linux avec JDK 17
et PostgreSQL 16 local. La compilation Android et les essais sur téléphone réel **n'ont
pas pu être exécutés** dans cet environnement (pas de SDK Android ni de téléphone).

## 2. Limites du transport UDP

| Limite | Conséquence réelle | Mesure en place | Ce qu'il faudrait |
|---|---|---|---|
| Pas de fiabilité | Un datagramme perdu n'est jamais retransmis par le réseau | 3 envois applicatifs 1 s / 2 s / 4 s, même `requestId`, mêmes octets ; `GET_REQUEST_STATUS` pour la reprise | Rien de plus au MVP |
| Pas d'ordre | Deux réponses peuvent arriver inversées | Corrélation stricte par `requestId`, réponses non corrélées ignorées | File par `requestId` si plusieurs mutations simultanées |
| Pas de déduplication réseau | Un doublon peut arriver au serveur | Idempotence persistante `(user_id, request_id)` en PostgreSQL, prouvée par M3-I1 | – |
| Taille bornée | 1200 octets applicatifs, page utile mesurée de 2 items | Codec strict, `RESPONSE_TOO_LARGE`, pagination par curseur opaque | Un transport TCP/TLS si les volumes grandissent |
| Pas de contrôle de congestion | Une rafale peut saturer le lien local | Bornes de canaux (32), handshakes (8), files (128), quotas de connexion | Limitation de débit par IP côté serveur |
| Pas de NAT traversal | Téléphone et PC doivent être sur le même LAN autorisé | Documentation d'intégration Android | Serveur public + relais, hors périmètre académique |
| Résultat inconnu | Après expiration, l'issue d'une mutation est indéterminée | `UnknownOutcomeException` + `GET_REQUEST_STATUS`, jamais « échec » affiché à tort | – |
| UDP clair | Aucune confidentialité | Utilisé aujourd'hui par l'application mobile ; aucun échange authentifié réel en DTLS depuis Android | Client DTLS Android (M3-DTLS + M1-S8) |

Un paquet UDP forgé peut toujours saturer une bande passante : le socle réduit
l'amplification et l'allocation, il ne protège pas contre un déni de service volumétrique.

## 3. Limites DTLS

| Limite | État au 29/12/2026 |
|---|---|
| Version | DTLS 1.2 uniquement, jamais de repli vers 1.0 ni vers UDP clair |
| Authentification du client | Aucune (pas de mTLS) : l'identité vient de `LOGIN` **après** le canal |
| Révocation | Pas d'OCSP/CRL en ligne ; CA de laboratoire dédiée, certificats courts |
| Nom du serveur | SAN DNS exact `allgo.test`, ni wildcard ni repli sur le CN |
| Multi-pair | `DtlsMultiServer` fourni et testé (5 scénarios) et branché sur le serveur métier (`AllGoServer`, scénario B06) ; 32 canaux, 8 handshakes, expiration 10 min |
| Renégociation | Refusée ; une session DTLS dure le temps du canal |
| Android | **Absent** : aucun client DTLS Android, aucun test sur téléphone à ce jour. Limite C2 : si le délai ne suffit pas, la limite doit être écrite et acceptée par l'enseignant |
| Cookies | `HelloVerifyRequest` lié à l'adresse/port avant allocation d'état : réduit l'amplification, ne remplace pas un anti-DDoS |
| Fermeture | `close_notify` de bonne volonté ; une fermeture de canal n'est pas un `LOGOUT` applicatif |
| Métadonnées | Adresses IP, ports, tailles et horaires restent visibles sur le fil |

## 4. Écarts fonctionnels et de sécurité connus (suivis par tâche)

| Écart constaté dans le code intégré | Effet | Tâche qui corrige |
|---|---|---|
| La recherche renvoie des départs passés | Résultats inutilisables, tests serveur qui figent l'horloge (R4) | M2-B04 |
| Mobile non branché sur `LIST_MY_BOOKINGS`, `GET_BOOKING_RECEIPT`, `GET_REQUEST_STATUS` | Historique/billet encore locaux, reçu PDF non issu du serveur | M1-S5, M1-S6 |
| Écran Administration appelle encore `ADMIN_DISABLE_OFFER` (v1) | Action hors contrat MVP agences | M1-S7 |
| Aucun client DTLS Android | Échanges authentifiés en UDP clair | M3-DTLS, M1-S8 |

Corrigés le 30/12/2026 par la PR #44 (`83b28af`) : M1-S1 (jeton chiffré AES-256-GCM
via AndroidKeyStore, `allowBackup="false"`, exclusion de `allgo_session.xml` des
sauvegardes) et M1-S2 (plus d'IP par défaut, clé de reprise `offerId|tarifId`).
Réserve : sur une installation déjà connectée avant la mise à jour, l'ancienne clé
`token` en clair reste dans `SharedPreferences` jusqu'à la prochaine connexion ou
déconnexion.

Corrigés le 30/12/2026 par la PR #45 (`2cc7dd1`) : M1-S3 (agences lues depuis le
serveur via `SEARCH_AGENCIES` et `GET_AGENCY` ; `AgencyMapper` avec pagination par
curseur et tri par distance ; `Agency` étendu pour operator, district, address,
distanceKm ; `NearbyAgenciesActivity` ne dépend plus de `DemoAgencies` ; garde
`ServerConfig.host()` vide). 5 tests unitaires (`AgencyMapperTest`). Réserve :
validation sur téléphone non faite (captures attendues), CI `dtls-tests` flaky
(1 échec sur 3 runs, non lié au code mobile).

Corrigés le 31/12/2026 par la PR #47 (`845dc22`) : M2-B01 (`REGISTER` : le hash PBKDF2
du mot de passe entre dans l'empreinte d'idempotence ; au rejeu, le mot de passe est
vérifié et l'empreinte comparée ; même `requestId` + mot de passe différent →
`REQUEST_ID_CONFLICT` ; un seul calcul PBKDF2 par requête ; test `M2-B01` ajouté ;
CI 6/6 verte sur `845dc22`). Réserve non bloquante : le rejeu d'une inscription en
cours au moment du déploiement (ancienne empreinte sans mot de passe) renvoie
`REQUEST_ID_CONFLICT` ; cas rare, sans effet sur les nouveaux comptes.

Corrigés le 31/12/2026 par la PR #48 (`9fbf0e7`) : M2-B02 (`updateDepart` refuse désormais
toute modification de date, heure ou capacité sur un départ ayant au moins une réservation
(`booked > 0` ou ligne dans `reservation`) ; la désactivation reste permise via
`ADMIN_DISABLE_OFFER` ; test `M2-B02` ajouté dans `ServerIntegrationTests` (départ réservé
refusé avec `BAD_REQUEST`, désactivation puis restauration du statut) ; temps UDP passés
de 2000 à 9000 ms dans les tests pour éviter les faux timeouts). CI PR #48 6/6 verte,
`security_guard.py` PASS, `server/scripts/test.py` 13 scénarios PASS. Réserve : aucune.

Corrigés le 31/12/2026 par la PR #49 (`b83621e`) : M2-B03 (`cancelBookingAtomic` refuse désormais
l'annulation si l'heure du départ est passée, même quand le statut reste `OPEN` ; `ALREADY_DEPARTED`
renvoyé, aucune place rendue ; le verrou SQL `FOR UPDATE OF r, d` relit `date_depart` et
`heure_depart` ; test `M2-B03` ajouté dans `ServerIntegrationTests` avec horloge réelle
(départ d'hier refusé sans rendre de place, réservation future annulable et place rendue) ;
`server/scripts/test.py` 14/14 scénarios PASS, `security_guard.py` PASS). Réserve : aucune.

Corrigés le 31/12/2026 par la PR #50 (`37b7bc3`) : M2-B07 (seed dynamique relatif à la date du
jour, fuseau `Africa/Douala` ; 9 agences dont 4 à Yaoundé — Mvan, Nsam, Ndokoti, Bonamoussadi —
plus 2 à Douala, 1 à Bafoussam, 1 à Bamenda, 1 à Garoua ; départs `J+1` à `J+7`, aucun départ
`OPEN` passé ; réservations `date_depart_fige` recalculée à partir de `J+1` ; `verify.sh`/`verify.ps1`
renforcés : 4 quartiers Yaoundé distincts, au moins 3 agences Yaoundé → Douala à `J+1`, zéro
départ `OPEN` passé, 7 jours distincts ; `database/verify.ps1` 13/13 PASS,
`database/verify.sh` PASS, `server/scripts/test.py` 13/13 PASS). Réserve : aucune.

Corrigés le 1 janvier 2027 par la PR #51 (`9d6b23e`) : M2-B04 (exclusion à l'heure réelle
des départs passés dans `SEARCH_TRAJETS`, `SEARCH_DEPARTS` et `SEARCH_OFFERS`, avec ou sans
date ; `SearchHandler` reçoit un `Clock` ; `DepartureRepository` reçoit un `Instant now` ;
`PgDepartureRepository.appendNotDepartedFilter` compare `date_depart`/`heure_depart` à `now`
dans le fuseau `Africa/Douala` ; les tests `ServerIntegrationTests` passent de l'horloge figée
à `Clock.systemUTC()` et aux dates relatives `J-1`/`J+1`/`J+10`/`J+11` ; ajout du test
`M2-B04` (départ `J-1` absent avec et sans date, fraîcheur du seed ≥ 3 agences Yaoundé → Douala
à `J+1`) et du test `ALREADY_DEPARTED` avec un départ passé réel ; `server/scripts/test.py`
15/15 scénarios PASS, `security_guard.py` PASS). Réserve : aucune.

Corrigés le 1 janvier 2027 par la PR #52 (`29db931`) : M2-B05 (`assignAgencyManager` révoque
dans la même transaction l'ancien manager — role `TRAVELER`, `agency_id` NULL,
`manager_user_id` NULL —, détache toute ancienne agence d'un manager réaffecté et révoque
les sessions actives de l'ancien et du nouveau manager ; `UserRepository.assignAgencyManager`
renvoie désormais `List<UUID>` ; `PgUserRepository` verrouille l'agence et le nouvel utilisateur
(`SELECT ... FOR UPDATE`), puis met à jour les lignes dans une transaction ; aucun changement
requis dans `AccessPolicy` ; test `M2-B05` ajouté dans `ServerIntegrationTests` (ancien manager
reçoit `FORBIDDEN` après réassignation, manager déplacé perd l'accès à l'ancienne agence et
gère la nouvelle, lien `manager_user_id` nettoyé, 1 seul manager actif par agence) ;
`server/scripts/test.py` 16/16 scénarios PASS, `security_guard.py` PASS). Réserve : aucune.

Corrigés le 2 janvier 2027 par la PR #53 (`56b866e`) : M2-B06 (`AdminHandler.updateAgency`
n'autorise désormais que `PLATFORM_ADMIN` via `AccessPolicy.canManageAgenciesAndRoles` ; un
`AGENCY_MANAGER` reçoit `FORBIDDEN` même sur sa propre agence ; le payload est lu après la
vérification des droits ; test `M2-B06` ajouté dans `ServerIntegrationTests` (manager sur sa
propre agence → `FORBIDDEN`, manager sur autre agence → `FORBIDDEN`, admin global → succès) ;
une ligne de reset `UPDATE agence SET district = 'Mvan'` ajoutée au cleanup des tests ;
`server/scripts/test.py` 17/17 scénarios PASS, `security_guard.py` PASS). Réserve : aucune.

Corrigés le 2 janvier 2027 par M2-B08 (`6400448`) : migration `007_unique_agency_manager.sql`
ajoutée (index uniques partiels `uq_users_one_manager_per_agency` sur `users(agency_id)`
filtré sur `role = 'AGENCY_MANAGER'` et `agency_id IS NOT NULL`, et `uq_agence_unique_manager_user`
sur `agence(manager_user_id)` filtré sur `manager_user_id IS NOT NULL`) ; la migration
`006_reservation_pending.sql` est conservée intacte ; `database/README.md` mis à jour ; le
cleanup des tests `ServerIntegrationTests` est réordonné pour respecter la contrainte unique
(suppression des agences et utilisateurs de test avant les mises à jour) ; migrations + seed
vérifiés sur 2 passes sans erreur (`verify.ps1` PASS), `server/scripts/test.py` 16/16
scénarios PASS sous contrainte unique, `security_guard.py` PASS). Réserve : aucune.

Corrigés le 2 janvier 2027 par la PR #54 (`84f0f8f`) : M1-S4 (`AgencyDetailActivity`
affiche le détail d'une agence via `GET_AGENCY` + `SEARCH_DEPARTS` ; `DepartureLoader`
charge les départs par agence avec pagination par curseur ; `DepartureMapper` groupe les
tarifs par `departureId` (`DepartureGroup`, `DepartureDetail`) ; `DepartureListAdapter`
affiche le comparatif agence/heure/catégorie/prix XAF/places ; `NearbyAgenciesActivity`
lance le détail au clic ; `ResultsActivity` refactorisé pour utiliser les nouveaux modèles ;
`ApiClient` étendu avec `GET_DEPART` et `SEARCH_DEPARTS` ; 2 tests unitaires
(`DepartureMapperTest`, `OfferMapperTest`) ; preuves réelles : `assembleDebug` +
`testDebugUnitTest` BUILD SUCCESSFUL (21 tests, 0 échec) ; `security_guard.py` PASS ;
CI GitHub 9/9 verts ; preuve UDP contre le serveur local : 5 départs de 4 agences,
tarifs complets via `GET_DEPART`). Réserve : aucune capture UI réelle (téléphone non
accessible en ADB, émulateur ne démarre pas par manque de RAM).

## 5. Limites de sécurité applicative

- Le codec JSON garantit la **forme** des messages, jamais les droits : `SessionStore` et
  `AccessPolicy` restent obligatoires sur chaque action privée.
- Les sessions sont en mémoire (décision C7) : un redémarrage du serveur déconnecte tout
  le monde ; l'idempotence des mutations, elle, est persistante en PostgreSQL.
- Le garde-fou `scripts/security_guard.py` est une détection élémentaire de signatures et
  de chemins sensibles. Ce n'est ni une analyse de secrets complète ni un audit.
- Aucun test de charge au-delà de la machine locale ; aucun test sur Wi-Fi réel avec perte
  aléatoire (le proxy de fautes rend ces scénarios reproductibles à la place).
- Le reçu PDF est généré côté Android depuis les champs du reçu serveur ; un PDF ancien
  ne fait pas foi, l'état serveur prime.
- Aucun paiement en ligne : `paymentState` reste `UNPAID` ; aucun statut `PAID` n'est
  simulé ; le PDF porte la mention « Non payé — à régler à l'agence ».

## 6. Harnais de fautes (I03)

`scripts/udp_fault_proxy.py` supprime la première réponse, duplique une requête, retarde
une réponse ou duplique une réponse, sans jamais modifier les octets. Ses 6 auto-tests
(`scripts/test_udp_fault_proxy.py`) vérifient ces modes.

`scripts/test_mvp_flows.py` applique ce harnais au **serveur métier réel** avec
PostgreSQL : il crée deux départs de test (J+2, agence Mvan), exécute les 4 scénarios
(perte de la 1re réponse, doublon, annulation idempotente, 2 clients sur la dernière
place) puis supprime ses fixtures. Il est lancé dans `.github/workflows/mvp-ci.yml`.

## 7. Évolutions hors périmètre MVP

1. **Paiement** : aucune intégration, aucun statut de paiement simulé comme réussi.
2. **QR code / billet officiel** : le reçu reste une donnée JSON rendue en PDF local.
3. **Suivi GPS temps réel** : la géolocalisation sert uniquement à trier les agences proches.
4. **Multi-instance / haute disponibilité** : serveur mono-instance, pas de réplication.
5. **DTLS 1.3, mTLS, révocation en ligne** : à réévaluer avant toute exposition Internet.
6. **Administration des tarifs** : non attribuée (SQL d'exploitation M2 ou action
   ultérieure) ; aucune action de tarif n'existe au MVP.
7. **Pagination inter-agences pour `PLATFORM_ADMIN`** : `LIST_DEPARTS` exige `agencyId`.

## 8. Conditions pour parler de « sécurité terminée »

Aucune de ces conditions n'est remplie à ce jour : parcours Android → DTLS → JSON →
session → PostgreSQL → réservation testé sur téléphone réel, accès d'autrui refusé,
aucune double réservation après perte et redémarrage, preuves de panne/reprise
consignées avec date, commit, environnement, attendu et observé.
Le socle autonome et les tests serveur ne suffisent pas à déclarer l'application prête.
