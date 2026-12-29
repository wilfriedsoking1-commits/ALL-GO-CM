# Backlog MVP — ALL GO CM

> **Document historique (18 novembre 2026).** Il ne fait plus règle. La référence est
> `docs/01-cahier-des-charges.md` (v3.0), `docs/planning/rythme-equipe.md` (v3.0) et la
> feuille de route remise à M1, M2 et M3 le 29 décembre 2026.

Version 2.0 — 18 novembre 2026.

Ce backlog remplace le planning initial (docs/02-taches-et-planning.md). Les anciens
identifiants (C01, M01, B01, S01...) sont conserves dans la colonne Ancien ID pour
la traceabilite. Les taches sont classees par lot : A (architecture), M (mobile),
B (backend/BDD), S (securite/integration), I (integration finale), D (documentation/demo).

## Hypotheses de disponibilite
- Date de depart : 18 novembre 2026.
- Objectif de livraison : 12 decembre 2026 (4 semaines pleines).
- Disponibilite : 5 jours/semaine par membre ; les week-ends sont de la marge.
- Les jalons sont indicatifs ; aucun engagement date.

## Legende statuts
- A FAIRE : Non commence
- EN COURS : En cours sur une branche
- BLOQUE : Dependence non satisfaite
- FAIT + preuve : Termine, test execute, preuve dans un commit
- FAIT a valider : Termine, tests locaux passes, en attente de PR

---

## Lot A - Architecture et fondations

### A01 - Fixer le modele de donnees et les migrations
Responsable : M2 | Priorite : P0 | Dependances : -
Livrable : database/migrations/001 a 006 (voir docs/architecture/modele-donnees.md)
Branche : feature/database-booking
Critere : les 6 fichiers SQL s'executent sans erreur ; places_dispo jamais negative ; seed charge
Tests : script database/verify.sh
Estimation : 2 jours | Statut : A FAIRE | Ancien ID : B02

### A02 - Adapter le contrat JSON v1 au modele agences
Responsable : M3 | Priorite : P0 | Dependances : A01
Livrable : JsonProtocol mis a jour : SEARCH_TRAJETS, SEARCH_DEPARTS, GET_DEPART,
CREATE_BOOKING (mis a jour), LIST_DEPARTS, ADMIN_CREATE_DEPART, ADMIN_UPDATE_DEPART
Branche : feature/booking-protocol
Critere : tous les payloads valides ; tests round-trip ; bornes 1200 octets respectees
Tests : 20+ scenarios JSON (extension des 20 existants)
Estimation : 2 jours | Statut : A FAIRE | Ancien ID : C02 (extension)

### A03 - Preparer le seed de demonstration
Responsable : M2 | Priorite : P0 | Dependances : A01
Livrable : database/seed/seed_demo.sql : 5 villes, 3 entreprises, 6 agences,
8 trajets, 24 depart, 12 tarifs, 10 utilisateurs, 5 reservations
Branche : feature/database-booking
Critere : seed idempotent ; au moins 1 depart avec places_dispo=1 ; coordonees valides
Estimation : 1 jour | Statut : A FAIRE | Ancien ID : B02 (partie seed)

---

## Lot M - Mobile Android (M1)

### M01 - Creer le projet Android compilable
Responsable : M1 | Priorite : P0 | Dependances : A02
Livrable : mobile/ avec Gradle, manifeste, 1 ecran vide compilable, APK debug
Branche : feature/android-mvp
Critere : ./gradlew assembleDebug reussit ; manifeste INTERNET + ACCESS_COARSE_LOCATION ;
module common integre
Estimation : 1,5 jour | Statut : A FAIRE | Ancien ID : M01

### M02 - Ecrans de recherche et resultats
Responsable : M1 | Priorite : P0 | Dependances : M01, A02
Livrable : RechercheActivity + ResultatsActivity navigables
Branche : feature/android-mvp
Critere : saisie ville+destination+date declenche SEARCH_TRAJETS ; liste affichee avec
agence/heure/prix/places ; etat vide explicite ; pagination fonctionnelle
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : M02, M03

### M03 - Integration du client reseau
Responsable : M1 (avec M3) | Priorite : P0 | Dependances : M01, A02
Livrable : ApiClient avec ExecutorService (2 workers), appel UdpTransport ou DtlsChannels,
gestion des erreurs reseau
Branche : feature/android-mvp
Critere : aucun appel reseau sur thread UI ; token en memoire ; UnknownOutcomeException
affiche "resultat inconnu" ; retransmission meme UUID meme payload
Estimation : 1,5 jour | Statut : BLOQUE | Ancien ID : N01, M04

### M04 - Ecrans de reservation et confirmation
Responsable : M1 | Priorite : P0 | Dependances : M02, M03
Livrable : ReservationActivity + ConfirmationActivity
Branche : feature/android-mvp
Critere : formulaire valide ; confirmation affiche reference + CONFIRME ;
bouton "Verifier le statut" apres UnknownOutcomeException appelle GET_REQUEST_STATUS
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : M05

### M05 - Ecran historique et billet
Responsable : M1 | Priorite : P1 | Dependances : M04
Livrable : MesReservationsActivity + BilletActivity + generation PDF locale
Branche : feature/android-mvp
Critere : LIST_MY_BOOKINGS avec pagination ; GET_BOOKING_RECEIPT affiche tous les champs ;
PDF genere localement (pas envoye par UDP), partage via FileProvider ; etat serveur prevaut
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : M05 (partie historique)

### M06 - Geolocalisation et proximite
Responsable : M1 | Priorite : P1 | Dependances : M02
Livrable : Demande d'autorisation GPS + calcul distance + repli manuel
Branche : feature/android-mvp
Critere : permission demandee uniquement a la recherche d'agences proches ; si refus :
bouton "Saisir manuellement" ; distance en km mention "a vol d'oiseau" ; aucune position en logs
Estimation : 1,5 jour | Statut : BLOQUE | Ancien ID : (nouveau)

### M07 - Ecrans admin
Responsable : M1 | Priorite : P1 | Dependances : M02, B04
Livrable : AdminAgencesActivity + AdminDepartsActivity + AdminReservationsActivity
Branche : feature/android-mvp
Critere : acces reserve aux roles PLATFORM_ADMIN/AGENCY_MANAGER ; formulaires valides ;
ADMIN_ASSIGN_MANAGER fonctionnelle
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : M06

---

## Lot B - Backend et BDD (M2)

### B01 - Creer le projet serveur Java
Responsable : M2 | Priorite : P0 | Dependances : A01
Livrable : server/ avec classe principale, listener UDP, commande de demarrage
Branche : feature/backend-agencies
Critere : serveur demarre avec java -cp server/build Main 0.0.0.0 50000 ; PING repondu ;
port dans .env ; pool de 8 workers bornes
Estimation : 1 jour | Statut : A FAIRE | Ancien ID : B01

### B02 - Repositories PostgreSQL et migrations
Responsable : M2 | Priorite : P0 | Dependances : B01, A01
Livrable : server/src/.../repositories/ avec UserRepository, AgencyRepository,
DepartureRepository, BookingRepository, RequestResultRepository
Branche : feature/backend-agencies
Critere : PreparedStatement ; SELECT FOR UPDATE sur depart_programme ; unicite email
(minuscules + trim) ; tests avec PostgreSQL testcontainers
Estimation : 2,5 jours | Statut : BLOQUE | Ancien ID : B02, B03

### B03 - Handlers de recherche
Responsable : M2 | Priorite : P0 | Dependances : B02
Livrable : SearchHandler : SEARCH_TRAJETS, SEARCH_DEPARTS, GET_AGENCY, SEARCH_AGENCIES
Branche : feature/backend-agencies
Critere : filtre statut=OPEN uniquement ; pagination cursor ; distance Haversine cote serveur
si lat/lon ; prix du tarif (jamais invente)
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : B03

### B04 - Handler de reservation et annulation transactionnelle
Responsable : M2 | Priorite : P0 | Dependances : B02, A02
Livrable : BookingHandler : CREATE_BOOKING, CANCEL_BOOKING, GET_REQUEST_STATUS,
LIST_MY_BOOKINGS, GET_BOOKING_RECEIPT
Branche : feature/backend-agencies
Critere : creation atomique (capacite + idempotence + decrement + insert en 1 transaction) ;
retransmission meme UUID = resultat stocke (pas de double insert) ; 2 clients sur derniere
place = 1 succes + 1 NO_CAPACITY ; annulation idempotente (2 appels = 1 place restituee) ;
propriete verifiee (A ne peut pas annuler B)
Estimation : 3 jours | Statut : BLOQUE | Ancien ID : B05, B06

### B05 - Handlers admin
Responsable : M2 | Priorite : P1 | Dependances : B02
Livrable : AdminHandler : ADMIN_CREATE_AGENCY, ADMIN_UPDATE_AGENCY, ADMIN_ASSIGN_MANAGER,
ADMIN_CREATE_DEPART, ADMIN_UPDATE_DEPART, ADMIN_LIST_BOOKINGS
Branche : feature/backend-agencies
Critere : AGENCY_MANAGER ne gere que son agence ; PLATFORM_ADMIN tout ;
revokeUser apres changement de role/desactivation
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : B07

### B06 - Serveur multi-client DTLS
Responsable : M2 (avec M3) | Priorite : P0 | Dependances : B01
Livrable : adaptation de DtlsChannels.acceptOnce en multi-pair : demultiplexage par adresse,
cookies DTLS, bornes handshakes (32 max), expiration canaux inactifs
Branche : feature/backend-agencies
Critere : 2 clients DTLS simultanes ; 4 limites du docs/14 respectees ; canal inactif 10 min ferme
Estimation : 3 jours | Statut : BLOQUE | Ancien ID : S02 (partie serveur)

### B07 - Connexion du LoginService a PostgreSQL
Responsable : M2 | Priorite : P0 | Dependances : B01, A01
Livrable : AccountRepository implemente avec JDBC, branche sur LoginService de common/
Branche : feature/backend-agencies
Critere : login seed demo reussit ; mot de passe PBKDF2 ; session SessionStore ;
refus = INVALID_CREDENTIALS (pas FORBIDDEN)
Estimation : 1 jour | Statut : BLOQUE | Ancien ID : B04

---

## Lot S - Securite, reseau et integration (M3)

### S01 - Adapter DTLS pour le serveur multi-pair
Responsable : M3 | Priorite : P0 | Dependances : B06
Livrable : DtlsServer multi-pair dans dtls/src/.../ : demultiplexage, cookie DTLS, bornes,
tests 2 clients concurrents
Branche : feature/udp-security (extension)
Critere : tests existants dtls/ continuent de passer ; test 2 clients DTLS simultane reussit ;
canal inactif 10 min ferme
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : S01 (extension)

### S02 - Tests d'integration reseau
Responsable : M3 | Priorite : P0 | Dependances : A02, B04
Livrable : tests d'integration dans protocol/ : CREATE_BOOKING avec perte, rejeu,
derniere place concurrente, annulation idempotente
Branche : feature/booking-protocol
Critere : rejeu apres perte = 1 reservation (pas 2) ; 2 clients derniere place = 1 succes + 1
NO_CAPACITY ; 2 annulations = 1 place restituee ; reservation d'autrui = FORBIDDEN ;
session expiree = UNAUTHENTICATED
Tests : 12+ scenarios (extension des 6 existants)
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : S02, S03

### S03 - Revue de securite et controle des secrets
Responsable : M3 | Priorite : P0 | Dependances : B04
Livrable : verification que security_guard.py detecte les nouveaux fichiers a risque ;
revue de chaque PR avant fusion
Critere : aucun mot de passe/jeton/cle en logs ; security_guard.py passe ; .gitignore a jour
Estimation : 0,5 jour par PR | Statut : EN CONTINU | Ancien ID : S04

### S04 - CI et workflow d'integration
Responsable : M3 | Priorite : P0 | Dependances : M01
Livrable : workflow mvp-ci.yml : compilation Gradle mobile, tests protocol, tests server
(PostgreSQL testcontainers), tests dtls
Branche : feature/integration-mvp
Critere : CI verte sur dev ; tests Android Espresso executes ; tests PostgreSQL avec
testcontainers ou base locale
Estimation : 1,5 jour | Statut : BLOQUE | Ancien ID : S04

---

## Lot I - Integration finale

### I01 - Integration telephone vers serveur (UDP clair)
Responsable : M3 (coordination M1 + M2) | Priorite : P0 | Dependances : M03, B01, B03, B04
Livrable : parcours complet telephone vers serveur : recherche, reservation, historique, annulation
Branche : feature/integration-mvp
Critere : PING telephone a PC reponse correlee moins de 2 s ; recherche Yaounde a Douala au
moins 1 resultat ; reservation reference affichee etat CONFIRME ; historique visible ;
annulation etat CANCELLED place restituee
Estimation : 1,5 jour | Statut : BLOQUE | Ancien ID : Q01 (partie 1)

### I02 - Integration telephone vers serveur (DTLS)
Responsable : M3 (coordination M1 + M2) | Priorite : P0 | Dependances : I01, S01
Livrable : meme parcours que I01 mais sur DTLS ; aucun identifiant lisible en capture
Branche : feature/integration-mvp
Critere : certificat serveur valide (mauvais certificat refuse) ; identifiants non lisibles
en Wireshark ; reservation CONFIRME sur DTLS
Estimation : 1,5 jour | Statut : BLOQUE | Ancien ID : S01, Q01 (partie 2)

### I03 - Tests de perte, doublons et concurrence
Responsable : M3 | Priorite : P0 | Dependances : I01
Livrable : harnais de test de rejeu et concurrence (proxy local qui supprime/duplique des paquets)
Branche : feature/integration-mvp
Critere : perte premiere reponse CREATE_BOOKING = rejeu meme UUID 1 reservation ;
doublon volontaire = 1 reservation ; redemarrage serveur + rejeu = 1 reservation ;
2 clients derniere place = 1 succes + 1 NO_CAPACITY
Estimation : 2 jours | Statut : BLOQUE | Ancien ID : S03

### I04 - Verification de la demo finale
Responsable : M3 | Priorite : P0 | Dependances : I02, I03
Livrable : script scripts/demo_final.py qui execute le parcours complet
Branche : feature/integration-mvp
Critere : script passe de bout en bout sur dev ; chaque critere de docs/product/mvp-agences.md
verifie ; rapport demo-finale.md a jour
Estimation : 1 jour | Statut : BLOQUE | Ancien ID : Q01 (partie 3)

---

## Lot D - Documentation et demonstration

### D01 - Documentation d'installation
Responsable : M2 | Priorite : P1 | Dependances : B01, B07
Livrable : server/README.md mis a jour : installation PostgreSQL, migrations, seed, demarrage, test PING
Branche : feature/backend-agencies
Critere : suivre le README sur un PC vierge : serveur demarre et repond PING ; base initialisee
Estimation : 0,5 jour | Statut : BLOQUE

### D02 - Documentation d'execution mobile
Responsable : M1 | Priorite : P1 | Dependances : M01
Livrable : mobile/README.md : installation Android Studio, build APK, installation telephone,
configuration IP serveur
Branche : feature/android-mvp
Critere : suivre le README : APK installe et ecran de recherche accessible
Estimation : 0,5 jour | Statut : BLOQUE

### D03 - Rapport final et demonstration
Responsable : M3 | Priorite : P0 | Dependances : I04
Livrable : docs/integration/demo-finale.md + script de demo + rapport de tests
Branche : feature/integration-mvp
Critere : rapport consigne date/commit/environnement/procedure/attendu/observe/preuve ;
demo faisable en 10 minutes devant l'enseignant ; limites UDP/DTLS/donnees fictives mentionnees
Estimation : 1 jour | Statut : BLOQUE | Ancien ID : Q01 (partie 4)

### D04 - Guide d'exploitation et limites
Responsable : M3 | Priorite : P1 | Dependances : I04
Livrable : docs/integration/limites-et-evolutions.md
Branche : feature/integration-mvp
Critere : limites UDP (fiabilite, ordre, taille) documentees ; limites DTLS (mono-CA, pas de
revocation en ligne) documentees ; evolutions v2 (paiement, QR code, suivi GPS) liste
Estimation : 0,5 jour | Statut : BLOQUE

---

## Planification par semaine

| Semaine | Dates | M1 | M2 | M3 | Jalon |
|---|---|---|---|---|---|
| S1 | 18-24/11 | M01, M02 | A01, A03, B01, B02 | A02, S01 (prepa) | Serveur demarre, PING fonctionnel |
| S2 | 25/11-1/12 | M03, M04 | B03, B04 | A02 (suite), S02 (prepa) | Reservation fonctionnelle en local |
| S3 | 2-8/12 | M05, M06 | B05, B06, B07 | S01, S02 | Integration DTLS multi-client |
| S4 | 9-12/12 | M07 (si temps) | D01 | I01-I04, D03 | Version 1.0 testee sur dev |
| Marge | 13-15/12 | Corrections | Corrections | Reception | Depot et livrables |

## Criteres de blocage (ne pas fusionner si)
- CI rouge
- security_guard.py detecte un secret
- Un test d'integration S02 echoue
- Le parcours I01 echoue sur telephone reel

