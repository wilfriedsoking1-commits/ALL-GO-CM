# Cadrage du MVP agences — décision d'équipe

**Date :** 29 décembre 2026
**Statut :** proposition à valider par M1, M2 et M3
**Références :** `docs/product/mvp-agences.md`, `docs/product/parcours-utilisateur.md`,
`docs/integration/contrat-mobile-backend.md`, `docs/audits/audit-etat-projet-2026-12-29.md`

Ce document fixe le but réel de l'application, le parcours unique de démonstration,
les limites volontaires et les décisions à trancher avant de distribuer le travail.
Il ne remplace pas les documents techniques. Il dit ce qu'on livre et ce qu'on ne livre pas.

---

## 1. Le but, en une phrase

**AIDER UN VOYAGEUR À YAOUNDÉ À TROUVER UNE AGENCE DE TRANSPORT, VOIR SES DÉPARTS ET
RÉSERVER SA PLACE SUR SON TÉLÉPHONE, SANS PAIEMENT EN LIGNE.**

L'application est un projet académique. Les agences, les horaires, les capacités et les
prix sont des **données de démonstration réalistes**, pas des données d'opérateurs réels.
Aucun partenariat avec une agence n'a été signé. Nous ne prétendons pas le contraire.

**Ce que l'application n'est pas.** Elle ne remplace pas le système de réservation d'une
compagnie. Elle n'encaisse pas le paiement : il se règle à l'agence. Elle n'affiche pas
le stock réel de tout le bus. Elle est un guichet mobile de proximité et de
pré-réservation, avec des agences fictives qui ne vendent que dans ALL-GO. Voir
`docs/product/etude-probleme-paiement-places-2026-12-29.md`.

---

## 2. Le parcours unique de démonstration (« la sortie »)

La démonstration finale montre un seul voyageur, un seul trajet : **Yaoundé → Douala**.
Tout le reste sert ce parcours ou l'administre.

| # | Écran | Ce que l'utilisateur fait | Ce qu'il voit | Ce que le serveur fait |
|---|---|---|---|---|
| 1 | Accueil | Ouvre l'application | Champs ville de départ, destination, date ; bandeau « Données de démonstration » | Rien |
| 2 | Agences proches | Autorise le GPS **ou** choisit son quartier à la main | Liste des agences de Yaoundé, classées par distance à vol d'oiseau (km) | `SEARCH_AGENCIES` avec `lat`/`lon` ou `city` |
| 3 | Détail agence | Touche une agence | Nom, quartier, adresse simulée, services, distance ; bouton « Ouvrir dans Google Maps » ; liste des départs de l'agence | `GET_AGENCY` + `SEARCH_DEPARTS` |
| 4 | Départs et prix | Touche un départ | Heure, catégorie, prix XAF, places restantes ; les autres agences pour le même trajet sont visibles pour comparer | `GET_DEPART` |
| 5 | Réservation | Choisit une catégorie, vérifie le récapitulatif, confirme | Récapitulatif : agence, trajet, heure, prix, catégorie, « Non payé » | `CREATE_BOOKING` (transaction, idempotence) |
| 6 | Confirmation | Lit la référence | `ALLGO-XXXXXX`, état CONFIRMÉ | — |
| 7 | Mes réservations | Ouvre l'historique | Liste paginée, la plus récente en premier | `LIST_MY_BOOKINGS` |
| 8 | Billet | Ouvre une réservation | Détail du billet, état serveur, bouton « Reçu PDF », bouton « Partager » | `GET_BOOKING_RECEIPT` |
| 9 | Annulation | Annule avant le départ | État CANCELLED, place restituée une seule fois | `CANCEL_BOOKING` |
| 10 | Côté agence (optionnel à la démo) | Se connecte comme manager | Réservations de son agence, création d'un départ | `ADMIN_LIST_BOOKINGS`, `ADMIN_CREATE_DEPART` |

**Deux scénarios de panne font partie de la démonstration :**

- **Réponse perdue** : le client renvoie le même `requestId`, l'application affiche
  « Vérifier le statut », puis le résultat stocké. Jamais de deuxième réservation.
- **Dernière place** : deux clients confirment en même temps. Un succès, un `NO_CAPACITY`.
  Le stock ne devient jamais négatif.

Le serveur reste la seule source de vérité. Le PDF est un rendu local d'un reçu serveur.
Un ancien PDF ne vaut pas preuve si le serveur dit CANCELLED.

---

## 3. Comment on simule les agences réelles de Yaoundé

Nous n'avons pas visité d'agence réelle. Nous simulons donc **la géographie réelle de
Yaoundé avec des agences fictives crédibles**. Règles de la simulation :

1. **Quartiers et coordonnées réels.** Les agences sont placées dans de vrais quartiers de
   Yaoundé : Mvan, Nsam, Ndokoti, Bonamoussadi par exemple. Les coordonnées sont celles du
   quartier ou du carrefour, pas celles d'un opérateur.
2. **Noms et opérateurs fictifs, toujours étiquetés.** Chaque nom contient `_DEMO` (ou
   `(DÉMO)` à l'écran) et le bandeau « Données de démonstration » reste visible sur tous
   les écrans de catalogue. Les entreprises et les prix ne recopient aucun opérateur réel.
3. **Assez d'agences pour que « la plus proche » ait un sens.** Le jeu de démonstration
   contient **au moins 4 agences à Yaoundé**, dans 4 quartiers distincts, pour que le
   classement par distance soit visible et différent selon la position.
4. **Google Maps pointe vers le quartier.** Le bouton « Ouvrir dans Google Maps » ouvre
   l'intention Android sur les coordonnées du quartier (ou une recherche « quartier,
   Yaoundé »). L'application dit clairement que l'agence est fictive.
5. **Les départs sont toujours futurs.** Le seed est calculé par rapport à la date du jour
   (J+1 à J+7) par un script de rafraîchissement. Un départ `OPEN` passé n'apparaît jamais
   dans la recherche.
6. **Des horaires plausibles, pas des horaires réels.** Départs tôt le matin et en fin de
   journée, durées et prix cohérents avec un trajet Yaoundé → Douala (environ 4 h, bus
   standard autour de 4 000 à 6 000 XAF). Aucune de ces valeurs n'est présentée comme un
   tarif réel.
7. **Ce que la simulation ne fait pas.** Pas de faux avis, pas de fausse photo d'agence,
   pas de faux numéro de téléphone d'un opérateur réel, pas de faux paiement.

---

## 4. Ce qui est DANS le périmètre (et son critère de réussite)

| Fonction | Contenu | Critère observable | Rôle principal |
|---|---|---|---|
| **Compte voyageur** | Inscription, connexion, déconnexion ; rôle imposé par le serveur | Un compte créé peut se connecter et réserver | M2 + M1 |
| **Agences proches** | Liste des agences par ville ou GPS, distance à vol d'oiseau, repli manuel si le GPS est refusé | Sans GPS, la liste s'affiche par quartier ; avec GPS, elle est classée par distance | M1 (mobile) + M2 (serveur prêt) |
| **Détail agence** | Fiche agence, lien Maps vers le quartier, départs de l'agence | Le bouton Maps ouvre le quartier dans Google Maps | M1 |
| **Recherche de départs** | Par trajet et date (optionnelle), avec comparaison agence / heure / catégorie / prix / places | Yaoundé → Douala à J+1 retourne au moins 3 départs d'agences différentes | M1 + M2 |
| **Réservation** | Création transactionnelle, prix figé, référence unique, idempotence, anti-survente | Rejeu et concurrence ne créent qu'une réservation | M2 (serveur prêt) + M1 (branchement) |
| **Historique et billet** | Liste serveur, détail serveur, reçu PDF généré depuis le reçu serveur, partage Android | Le billet affiche l'état serveur ; PDF et partage fonctionnent | M1 + M2 |
| **Annulation** | Avant le départ uniquement, place restituée une seule fois | Deux annulations = même résultat, une seule place rendue | M2 + M1 |
| **Reprise après perte** | Même `requestId`, écran « Vérifier le statut » | Coupure réseau simulée puis reprise sans doublon | M1 + M3 |
| **Administration d'agence (minimale)** | Le manager voit les réservations de son agence et crée un départ | Un manager ne voit pas les réservations d'une autre agence | M2 + M1 |
| **Sécurité du transport** | UDP + DTLS entre le téléphone et le serveur ; jetons et mots de passe jamais lisibles sur le réseau | Une capture réseau ne montre ni mot de passe ni jeton | M3 + M1 |

---

## 5. Ce qui est HORS périmètre (et ne sera pas défendu à la démonstration)

| Écarté | Raison |
|---|---|
| Paiement Mobile Money ou carte | Aucun prestataire intégré ; l'état de paiement reste « Non payé » |
| Vraies agences, vrais horaires, vrais tarifs | Aucun partenariat ; tout est simulé et étiqueté |
| Billet officiel, QR code, contrôle à l'embarquement | Prototype académique |
| GPS en direct, suivi du bus, arrière-plan | Collecte de données inutile |
| Notifications push | Hors MVP |
| Plusieurs agences par manager | Un manager = une agence au MVP |
| Création/modification des tarifs depuis l'application | Faite par le seed ou le SQL d'exploitation |
| Application iOS, site web, tableau de bord web | Une seule cible : Android Java/XML |
| Choix du siège, plusieurs passagers par réservation, remboursement | Hors MVP ; une réservation = une place |
| Temps de trajet routier, itinéraire | La distance est à vol d'oiseau, et l'écran le dit |
| Comptes réels, récupération de mot de passe, e-mail | Hors MVP |
| Gestion complète des agences dans l'application mobile | Création/édition d'agence et affectation de manager restent au serveur ou au SQL |

Si une idée n'apparaît ni dans le tableau du §4 ni dans celui du §5, elle n'est pas dans
le MVP. Elle attend une décision écrite.

---

## 6. Contraintes techniques non négociables

Ces choix sont déjà validés et ne se rouvrent pas sans accord des trois :

- Android **Java/XML**, serveur **Java 17**, base **PostgreSQL**.
- Transport **UDP + DTLS 1.2** avec le codec JSON strict, réponse bornée à 1200 octets.
- Identité uniquement depuis la session serveur, jamais depuis le JSON.
- Idempotence persistée en PostgreSQL sur `(user_id, request_id)`.
- Places décrémentées atomiquement ; aucune place négative.
- Un seul dépôt, une seule branche d'intégration, une CI qui compile le mobile et exécute
  les tests serveur + sécurité.

---

## 7. Décisions à trancher maintenant

Chaque ligne a une proposition par défaut. Si personne ne contredit, la proposition
s'applique et devient la règle écrite.

| # | Sujet | Proposition par défaut | À trancher par |
|---|---|---|---|
| 1 | **Branche d'intégration** | Créer `feature/integration-mvp` à partir de `main` + le mobile réel de `dev` + la migration `006` ; ensuite seulement, refaire `dev` proprement. On arrête de fusionner dans la `dev` actuelle. | M1, M2, M3 |
| 2 | **DTLS sur Android** | C'est un critère de livraison. Si le délai ne le permet pas avant la démo, la limite est écrite et acceptée par l'enseignant ; l'application n'est alors pas présentée comme « sécurisée ». | M3 + enseignant |
| 3 | **`ADMIN_UPDATE_AGENCY`** | Réservé à l'administrateur global, comme l'écrit `docs/10`. Le code M2 s'aligne. | M2, M3 |
| 4 | **Manager d'agence** | Un seul manager par agence. Une réaffectation révoque l'ancien. | M2 |
| 5 | **Départ déjà réservé** | Non modifiable (date, heure, capacité). On le désactive et on crée un nouveau départ. | M2 |
| 6 | **Sessions** | Le serveur garde les sessions en mémoire (perte au redémarrage acceptée pour le MVP). Le téléphone stocke le jeton de façon chiffrée et bloque la sauvegarde automatique. | M2 + M1 |
| 7 | **Administration mobile** | Limite au strict nécessaire : liste des réservations de l'agence + création d'un départ. Le reste se fait en SQL pendant la démo. | M1 |
| 8 | **Jeu de démonstration** | 4 agences à Yaoundé dans 4 quartiers, départs J+1 à J+7 générés par un script, 2 agences à Douala, 1 à Bafoussam, 1 à Bamenda, 1 à Garoua. | M2 |
| 9 | **Places restantes** | Au MVP, `places_dispo` est le stock de notre seul canal (agences fictives, ventes uniquement dans ALL-GO). En réel, l'agence allouerait un quota et l'écran dirait « places ALL-GO ». Jamais de saisie manuelle du stock du bus. | M1, M2, M3 |
| 10 | **Paiement** | Aucun paiement en ligne. Toute réservation reste « Non payé ». Le PDF est un reçu de réservation, pas une preuve de paiement. Le blocage des places non payées n'expire pas au MVP. | M1, M2, M3 |

---

## 8. Définition de « prêt pour la démonstration »

La démonstration est prête quand, sur **un seul commit**, sans retouche manuelle de la base :

1. Le serveur démarre avec PostgreSQL, le seed est chargé et les départs sont futurs.
2. Un téléphone Android installe l'APK, se connecte, et parcourt le §2 en entier.
3. La recherche Yaoundé → Douala à J+1 renvoie au moins 3 agences classées par distance.
4. Une réservation est créée, retrouvée dans l'historique serveur, et son PDF correspond au reçu serveur.
5. Une annulation avant départ rend la place une seule fois.
6. Le rejeu du même `requestId` et la course sur la dernière place donnent le résultat attendu.
7. La capture réseau ne montre ni mot de passe ni jeton en clair (si la décision 2 dit DTLS).
8. Les tests `verify_all.py`, backend PostgreSQL, migrations/seed et la compilation Android passent en CI.

Ce qui n'est pas coché n'est pas « presque prêt ». C'est non fait.

---

## 9. Ce que ce cadrage change par rapport aux documents existants

- `docs/product/mvp-agences.md` parlait d'un bandeau et d'agences fictives dispersées sur 5 villes. Ici, l'accent de la démo est **Yaoundé et sa proximité** : au moins 4 agences dans 4 quartiers.
- Le mobile d'administration est explicitement réduit à deux écrans.
- Le reçu PDF n'est accepté que s'il est généré depuis `GET_BOOKING_RECEIPT`.
- La liste du §5 sert de réponse commune à toutes les demandes « on pourrait aussi ajouter… ».
