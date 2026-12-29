# Cahier des charges — ALL GO CM

**Version 3.0 — 29 décembre 2026**
**Remplace :** la version 1.0 du 5 novembre 2026 (modes TAXI, MOTO, BUS, TRAIN, AVION) et
l'extension du 10 novembre. Ces versions sont conservées dans l'historique Git.
**Décisions appliquées :** toutes les décisions du cadrage du 29 décembre 2026 (§7, n° 1 à 10)
et toutes les décisions de l'étude du 29 décembre 2026 (§7, n° 1 à 6).
**Documents liés :**
- Rythme de travail et règles Git : `docs/planning/rythme-equipe.md`
- Cadrage du MVP : `docs/product/cadrage-mvp-agences-2026-12-29.md`
- Étude problème, paiement, places : `docs/product/etude-probleme-paiement-places-2026-12-29.md`
- Audit de l'état réel : `docs/audits/audit-etat-projet-2026-12-29.md`
- Contrat JSON mobile / serveur : `docs/integration/contrat-mobile-backend.md`
- Modèle de données : `docs/architecture/modele-donnees.md`

Ce document fixe le périmètre, les règles et la réception. Le rythme et les procédures
Git ne sont pas ici : ils sont dans `docs/planning/rythme-equipe.md`.

---

## 1. Contexte et objectif

Projet académique, trois étudiants, un seul dépôt GitHub. L'objectif initial « un mois »
est dépassé ; la date cible retenue le 29 décembre 2026 est le **vendredi 15 janvier 2027**
(voir le calendrier du rythme).

**But en une phrase.** Aider un voyageur à Yaoundé à trouver une agence de transport, voir
ses départs et pré-réserver sa place sur son téléphone, **sans paiement en ligne**.

**Ce que l'application n'est pas :**

- Elle ne remplace pas le système de réservation d'une compagnie.
- Elle n'encaisse pas le paiement : il se règle à l'agence.
- Elle n'affiche pas le stock réel de tout le bus.
- Elle n'est pas un produit prêt à vendre : aucune agence réelle n'a été consultée et
  aucun partenariat n'est signé.

L'application est un **guichet mobile de proximité et de pré-réservation**. Sa valeur est
de trouver la bonne agence, de comparer, et de garder une place de façon fiable sur un
réseau qui perd des messages.

**Simulation des agences.** La géographie est réelle, les agences sont fictives :

1. Au moins 4 agences à Yaoundé, dans 4 quartiers réels distincts (Mvan, Nsam, Ndokoti,
   Bonamoussadi). Les coordonnées sont celles du quartier, pas d'un opérateur.
2. Chaque nom contient `_DEMO` (ou « (DÉMO) » à l'écran). Le bandeau « Données de
   démonstration » reste visible sur tous les écrans de catalogue.
3. Les départs sont toujours futurs : J+1 à J+7 à partir de la date du jour. Aucun départ
   passé n'apparaît dans la recherche.
4. « Ouvrir dans Google Maps » ouvre le quartier. L'écran dit que l'agence est fictive.
5. Pas de faux avis, pas de fausse photo d'agence, pas de faux numéro d'opérateur réel,
   pas de faux paiement.

---

## 2. Acteurs et rôles

| Rôle | Qui | Droits |
|---|---|---|
| **Voyageur** | Compte créé dans l'application | Rechercher, pré-réserver, voir et annuler **ses** réservations |
| **Manager d'agence** (`AGENCY_MANAGER`) | Compte affecté par l'administrateur global | Voir les réservations et créer un départ pour **son** agence ; rien de plus |
| **Administrateur global** (`PLATFORM_ADMIN`) | Compte d'exploitation | Gérer agences, managers et départs de toutes les agences |

- L'identité vient **toujours** de la session serveur, jamais du JSON.
- Un seul manager par agence. Un seul `agency_id` par manager. Une réaffectation révoque
  l'ancien manager (rôle et lien) dans la même transaction.
- Au MVP, la création de comptes manager et l'affectation se font en SQL d'exploitation.
  L'administration mobile est réduite à deux actions (F09).

---

## 3. Parcours unique de démonstration

Un voyageur, un trajet : **Yaoundé → Douala**.

Accueil → agences proches → détail agence → départ et tarif → pré-réservation →
confirmation (`ALLGO-XXXXXX`) → mes réservations → billet et reçu de réservation →
annulation. Deux pannes font partie de la démonstration : **réponse perdue** (rejeu du
même `requestId`, jamais de doublon) et **dernière place** (un succès, un `NO_CAPACITY`).

Le détail des 10 écrans est dans `docs/product/cadrage-mvp-agences-2026-12-29.md` §2.
Le serveur est la seule source de vérité. Un PDF local ne vaut pas preuve si le serveur
dit `CANCELLED`.

---

## 4. Fonctions du MVP

Cette table est la **référence unique** de numérotation. Les anciens identifiants
(`docs/01` v1 et `docs/product/mvp-agences.md`) sont remplacés.

| ID | Fonction | Règle principale | Critère observable | Responsable |
|---|---|---|---|---|
| **F01** | Compte voyageur | Inscription, connexion, déconnexion ; rôle imposé par le serveur ; refus = `INVALID_CREDENTIALS` | Un compte créé se connecte et pré-réserve | M2 + M1 |
| **F02** | Agences proches | `SEARCH_AGENCIES` par ville ou GPS ; distance à vol d'oiseau ; repli manuel si GPS refusé | Sans GPS, liste par quartier ; avec GPS, classement par distance | M2 + M1 |
| **F03** | Détail agence et Maps | `GET_AGENCY` + `SEARCH_DEPARTS` ; bouton « Ouvrir dans Google Maps » vers le quartier | Le bouton ouvre le quartier ; les départs de l'agence s'affichent | M1 + M2 |
| **F04** | Recherche de départs et comparaison | `SEARCH_TRAJETS`, `GET_DEPART` ; regrouper les items par `departureId` ; afficher agence, heure, catégorie, prix XAF, places | Yaoundé → Douala à J+1 : au moins 3 départs d'agences différentes, comparables | M1 + M2 |
| **F05** | Pré-réservation | `CREATE_BOOKING` transactionnel ; prix figé ; référence unique ; idempotence ; anti-survente | Rejeu et concurrence ne créent qu'une réservation | M2 + M1 |
| **F06** | Historique et billet | `LIST_MY_BOOKINGS`, `GET_BOOKING_RECEIPT` ; reçu PDF généré depuis le reçu serveur ; partage Android | Le billet affiche l'état serveur ; PDF et partage fonctionnent | M1 + M2 |
| **F07** | Annulation | `CANCEL_BOOKING` avant le départ uniquement ; place restituée une seule fois | Deux annulations = même résultat, une seule place rendue | M2 + M1 |
| **F08** | Reprise après perte | Même `requestId`, puis `GET_REQUEST_STATUS` ; écran « Vérifier le statut » | Coupure réseau simulée puis reprise sans doublon | M1 + M3 |
| **F09** | Administration d'agence minimale | `ADMIN_LIST_BOOKINGS`, `ADMIN_CREATE_DEPART` | Un manager ne voit pas les réservations d'une autre agence | M2 + M1 |
| **F10** | Sécurité du transport | UDP + DTLS 1.2 ; jetons et mots de passe jamais lisibles sur le réseau ; jeton protégé sur le téléphone | Capture réseau sans mot de passe ni jeton ; certificat incorrect refusé | M3 + M1 |
| **F11** | Données de démonstration | Voir §1 (simulation) | Agences `_DEMO`, bandeau démo, départs J+1 à J+7, 4 agences à Yaoundé | M2 |

**Correspondance avec les anciens identifiants**

| Nouveau | `docs/01` v1 | `mvp-agences.md` |
|---|---|---|
| F01 | F01 + F02 | – |
| F02 | F03 (recherche) | F02 + F03 |
| F03 | F04 (détail) | – |
| F04 | F03 + F04 | F01 + F04 |
| F05 | F05 | F05 |
| F06 | F06 | F06 |
| F07 | F07 | – |
| F08 | F10 | – |
| F09 | F08 | – |
| F10 | F09 | – |
| F11 | – | F07 |

**Décision 2 du cadrage.** DTLS sur Android est un critère de livraison. Si le délai ne le
permet pas avant la démonstration, la limite est écrite et acceptée par l'enseignant.
L'application n'est alors **pas** présentée comme « sécurisée ».

---

## 5. Règles métier opposables

| # | Règle |
|---|---|
| R1 | Le prix et l'horaire sont figés à la création de la réservation. Le serveur n'accepte jamais un prix, une date ou une capacité venus du client. |
| R2 | Un départ qui a au moins une réservation ne change plus de date, d'heure ni de capacité. On le désactive pour les nouvelles ventes et on crée un nouveau départ. |
| R3 | Annulation seulement avant le départ. Si l'heure de départ est passée, l'annulation est refusée même si le statut est encore `OPEN`. Deux annulations donnent le même état et une seule place rendue. |
| R4 | Un départ passé n'est jamais renvoyé par la recherche et n'est jamais réservable. Le seed ne produit que des départs futurs. |
| R5 | Un manager par agence, une agence par manager. La réaffectation révoque l'ancien manager dans la même transaction. |
| R6 | `ADMIN_UPDATE_AGENCY` est réservé à l'administrateur global. |
| R7 | Idempotence persistée en PostgreSQL sur `(user_id, request_id)` pour toute mutation. Pour `REGISTER`, l'empreinte inclut le mot de passe haché. Un rejeu identique renvoie le résultat stocké. |
| R8 | Anti-survente : décrément atomique du stock, jamais de place négative, une seule victoire quand deux clients prennent la dernière place. |
| R9 | **Places restantes.** Au MVP, `places_dispo = capacité − réservations ALL-GO` : les agences sont fictives et ne vendent que dans ALL-GO (canal unique). En réel, l'agence allouerait un quota et l'écran dirait « places ALL-GO ». Interdit : « il reste X places dans le bus » sans source réelle. Aucune saisie manuelle du stock. Le quota est hors MVP. |
| R10 | **Paiement.** Aucun paiement en ligne au MVP. Toute réservation reste `UNPAID`. Jamais de `PAID` simulé. Aucun écran ni document ne dit « payé ». |
| R11 | **Blocage.** Une réservation `CONFIRMED` bloque la place jusqu'à son annulation ou jusqu'au départ. Pas d'expiration automatique au MVP. Les états restent `CONFIRMED`, `CANCELLED`, `DEPARTED` ; `payment_state` reste `UNPAID`. L'expiration est une évolution v2. |
| R12 | Sessions serveur en mémoire (la perte au redémarrage est acceptée). Le téléphone garde le jeton en mémoire ou chiffré (Keystore / `EncryptedSharedPreferences`), et la sauvegarde automatique des préférences de session est bloquée. |
| R13 | **Vocabulaire.** « Pré-réservation non payée », « reçu de réservation », « places ALL-GO ». Jamais « billet payé » ni « preuve de paiement ». Le PDF porte « Non payé — à régler à l'agence ». |
| R14 | Droits : un voyageur ne lit et n'annule que ses réservations ; un reçu étranger est refusé (`FORBIDDEN`) ; un manager ne voit que son agence ; toute action non autorisée est refusée par défaut. |
| R15 | Une erreur interne renvoie `INTERNAL_ERROR`. Jamais de SQL, de trace ni de détail interne dans une réponse. Les journaux ne contiennent ni mot de passe, ni jeton, ni datagramme complet. |

---

## 6. Contraintes techniques non négociables

- Android natif **Java/XML**, `minSdk 24`, cible 34 ; serveur **Java 17** ; base **PostgreSQL**.
- Transport **UDP + DTLS 1.2** avec codec JSON strict ; réponse bornée à 1200 octets ;
  page utile mesurée à 2 items pour la recherche.
- Identité uniquement depuis la session serveur.
- Idempotence persistée en PostgreSQL sur `(user_id, request_id)`.
- Stock décrémenté atomiquement ; aucune place négative.
- `SELECT ... FOR UPDATE` sur le départ dans la transaction de réservation.
- Requêtes SQL paramétrées (`PreparedStatement`) ; mot de passe haché PBKDF2-SHA256.
- Aucun secret dans Git (`.env`, clé, mot de passe) ; `scripts/security_guard.py` passe
  avant chaque PR.
- Réseau hors du thread UI Android ; pool de threads borné côté serveur.
- Aucune dépendance ajoutée à `common/` (JDK standard uniquement).
- Une seule branche d'intégration, une CI qui compile le mobile et exécute les tests
  serveur, base et sécurité.
- Les tests serveur ne figent plus l'horloge pour masquer un départ passé : un test doit
  couvrir la fraîcheur du seed et le refus des départs passés.
- Les dates s'échangent en UTC ISO 8601 ; l'écran affiche en `Africa/Douala`.

---

## 7. Hors périmètre

| Écarté | Raison |
|---|---|
| Paiement Mobile Money ou carte, remboursement | Aucun prestataire intégré ; l'état reste « Non payé » |
| Vraies agences, vrais horaires, vrais tarifs | Aucun partenariat ; tout est simulé et étiqueté |
| Billet officiel, QR code, contrôle à l'embarquement | Prototype académique |
| Quota de places, expiration des réservations non payées | Évolution v2 |
| GPS en direct, suivi du bus, arrière-plan | Collecte de données inutile |
| Notifications push | Hors MVP |
| Plusieurs agences par manager | Un manager = une agence au MVP |
| Création ou modification des tarifs depuis l'application | Seed ou SQL d'exploitation |
| Application iOS, site web, tableau de bord web | Une seule cible : Android Java/XML |
| Choix du siège, plusieurs passagers, remboursement | Une réservation = une place |
| Distance ou temps de trajet routier | La distance est à vol d'oiseau, et l'écran le dit |
| Comptes réels, récupération de mot de passe, e-mail | Hors MVP |
| Gestion complète des agences dans l'application mobile | Création, édition, affectation : SQL ou serveur |

Si une idée n'est ni dans le §4 ni dans le §7, elle n'est pas dans le MVP. Elle attend une
décision écrite.

---

## 8. Décisions retenues le 29 décembre 2026

| # | Sujet | Décision |
|---|---|---|
| C1 | Branche d'intégration | Créer `feature/integration-mvp` à partir de `codex/pretest-readiness-20261212` (backend de `main` + mobile réel) + migration `006`. Ne plus fusionner dans `dev` avant sa reconstruction. |
| C2 | DTLS Android | Critère de livraison ; limite écrite acceptée par l'enseignant si le délai ne suffit pas ; jamais présentée comme sécurisée sans DTLS. |
| C3 | `ADMIN_UPDATE_AGENCY` | Administrateur global uniquement. |
| C4 | Manager d'agence | Un seul manager par agence ; la réaffectation révoque l'ancien. |
| C5 | Départ déjà réservé | Non modifiable (date, heure, capacité) ; désactiver et créer un nouveau départ. |
| C6 | Sessions | En mémoire côté serveur ; jeton protégé et non sauvegardable côté téléphone. |
| C7 | Administration mobile | Liste des réservations de l'agence + création d'un départ, rien de plus. |
| C8 | Jeu de démonstration | 4 agences à Yaoundé dans 4 quartiers ; 2 à Douala, 1 à Bafoussam, 1 à Bamenda, 1 à Garoua ; départs J+1 à J+7 par script. |
| C9 | Places restantes | Canal unique au MVP ; quota alloué en réel, affiché « places ALL-GO » ; jamais de saisie manuelle. |
| C10 | Paiement | Aucun paiement en ligne ; jamais de `PAID` simulé ; PDF = reçu de réservation ; pas d'expiration au MVP. |
| E1 | Positionnement | Guichet mobile de proximité et de pré-réservation. Pas un concurrent des billetteries des compagnies. |
| E2 | Paiement | Aucun paiement en ligne ; toute réservation reste « Non payé ». |
| E3 | Stock affiché | MVP : stock de notre seul canal ; réel : quota affiché « places ALL-GO ». |
| E4 | Réservation non payée | Bloque la place jusqu'au départ ou à l'annulation ; expiration = v2. |
| E5 | Stock manuel | Aucune saisie manuelle par le manager. |
| E6 | Vocabulaire | « Pré-réservation non payée », « reçu de réservation », « places ALL-GO ». |

---

## 9. Livrables et réception

**Livrables :** code sur GitHub ; APK installable ; serveur démarrable avec une commande ;
migrations `001` à `007` selon besoin + script de rafraîchissement du seed ; README
d'installation (serveur, base, mobile) ; contrat JSON à jour ; rapport de tests ; rapport
sécurité ; journal d'intégration ; démonstration.

**La CI doit être verte sur la branche d'intégration :** tests protocole / sécurité /
DTLS, migrations + seed sur PostgreSQL, tests serveur d'intégration, compilation Android
(`assembleDebug`) et tests unitaires, garde-fou secrets.

**Prêt pour la démonstration** (sur un seul commit, sans retouche manuelle de la base) :

1. Le serveur démarre avec PostgreSQL, le seed est chargé et les départs sont futurs.
2. Un téléphone Android installe l'APK, se connecte et parcourt le parcours du §3 en entier.
3. Yaoundé → Douala à J+1 renvoie au moins 3 agences classées par distance.
4. Une pré-réservation est retrouvée dans l'historique serveur ; son PDF correspond au reçu serveur.
5. Une annulation avant départ rend la place une seule fois.
6. Le rejeu du même `requestId` et la course sur la dernière place donnent le résultat attendu.
7. La capture réseau ne montre ni mot de passe ni jeton en clair (si DTLS est livré).
8. Les tests `verify_all.py`, backend PostgreSQL, migrations/seed et la compilation Android passent en CI.

**Preuves à consigner dans le rapport final :** date, commit, environnement et versions ;
téléphone réel et PC sur le même réseau ; serveur en DTLS ; recherche à une date future ;
agence proche avec GPS et repli manuel ; pré-réservation confirmée avec référence ; reçu
PDF issu du reçu serveur ; historique paginé ; annulation avec restitution unique ;
réponse perdue reprise avec le même UUID ; deux clients sur la dernière place (un succès,
un `NO_CAPACITY`) ; refus d'un reçu d'autrui ; refus d'un mauvais certificat DTLS ;
capture réseau. Sans ces preuves, l'application n'est ni « sécurisée » ni « MVP terminé ».

---

## 10. Gouvernance et documents de référence

| Sujet | Document de référence |
|---|---|
| Périmètre, règles, réception | ce document (v3.0) |
| Rythme, branches, PR, journal | `docs/planning/rythme-equipe.md` (v3.0) |
| Décisions de cadrage et parcours | `docs/product/cadrage-mvp-agences-2026-12-29.md` |
| Positionnement, paiement, places | `docs/product/etude-probleme-paiement-places-2026-12-29.md` |
| État réel au 29 décembre 2026 | `docs/audits/audit-etat-projet-2026-12-29.md` |
| Contrat JSON | `docs/integration/contrat-mobile-backend.md` |
| Modèle de données | `docs/architecture/modele-donnees.md` |
| Suivi horodaté | `docs/planning/journal-integration.md` |
| Archives (ne font plus règle) | `docs/01` v1, `docs/02-taches-et-planning.md`, `docs/product/mvp-agences.md`, `docs/planning/backlog-mvp.md`, `docs/planning/PLAN-ACTION-IMMEDIAT.md`, `docs/git/strategie-branches.md` v2 |

Une règle qui contredit ce document ou le rythme n'est plus applicable. Seul un accord
écrit des trois membres, consigné dans le journal d'intégration, peut les modifier.

---

## 11. Historique

| Version | Date | Contenu |
|---|---|---|
| 1.0 | 5 novembre 2026 | Cahier initial (5 modes, UDP clair, paiement hors périmètre) |
| 3.0 | 29 décembre 2026 | Réécriture complète : MVP agences Yaoundé, décisions C1–C10 et E1–E6, règles métier R1–R15, numérotation F01–F11 unifiée, réception et preuves |
