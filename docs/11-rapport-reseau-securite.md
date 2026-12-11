# Livraison réseau/sécurité — 10 novembre 2026

## Réalisé et testé
17 scénarios avec de vrais sockets UDP loopback : réponse UTF-8 corrélée, perte de
première réponse et répétition identique, mauvais UUID/mauvaise réponse, paquet
surdimensionné/vide, source étrangère, trois tentatives puis résultat inconnu,
flux invalide sans prolongement du délai, requête trop grande, fermeture et annulation,
interruption, appels concurrents, accès anonyme, propriétaire, autre voyageur,
isolement d’agence, privilèges globaux et annulation propriétaire, données manquantes.

Exécution locale : OpenJDK 21, compilation -source 17 -target 17 avec le compilateur
Java intégré ; ce runtime ne possède pas les symboles nécessaires à --release 17.
Un job CI JDK 17 utilise --release 17 pour vérifier la cible réelle.
Les tests ne dépendent pas d’un serveur fixe : ports éphémères et arrêt automatique.

## Livrables
- Transport réutilisable et indépendant du codec dans common.
- Politique d’autorisation pure, à intégrer côté serveur après authentification.
- Scripts Windows/Linux et workflow network-security.
- Guide d’intégration Android et extension de contrat pour agences/reçus.

## Limites explicites
Pas de JSON métier testé, de DTLS, de comptes/sessions réels, de base transactionnelle,
de débit serveur limité ou de PDF signé. Aucun test Android physique effectué.
Le filtrage de source réduit les réponses parasites mais ne protège pas contre
l’usurpation réseau. Les tests ne prouvent pas l’absence de double réservation en BDD.

## Suite par responsable
M1 : projet Android Java/XML + adaptateur JSON + intégration réseau hors thread UI.
M2 : serveur JSON/BDD, session → Principal, droits par action, idempotence persistante.
M3 : essai DTLS interopérable sur les versions choisies, tests serveur réels, CI et
revue des permissions GPS, export du reçu et partage.

Prêt pour revue dans une PR vers dev ; aucune fusion automatique.

## Deuxième lot — composants d’authentification
Ajout de PasswordHasher, SessionStore, LoginService, FixedWindowRateLimiter et
LocationPolicy. 21 scénarios supplémentaires, soit 38 au total. Les composants sont
testés indépendamment ; la limitation du premier lot « pas de sessions » est remplacée
par « sessions fournies, pas encore intégrées au serveur ». Les détails actuels sont
dans les documents 12 et 13.

## Troisième lot — DTLS Java
Preuve DTLS 1.2 mono-client séparée dans dtls/, 12 scénarios et démo CLI chiffrée
réussis localement. Le total atteint 50 scénarios à ce lot. Les mentions historiques « pas de
DTLS » ci-dessus décrivent les lots précédents ; le document 14 précise l’état actuel
et les intégrations Android/multi-client encore absentes.

## Quatrième lot — JSON, assemblage et garde-fous
Codec JSON strict, 43 scénarios depuis A02 (20 avant le contrat v2) ; parcours
DTLS/JSON/login/session/droits/logout en mémoire, 8 scénarios depuis A02 (6 avant).
Total Java : 101 à ce lot, plus 6 tests du garde-fou Git. La limite
historique « pas de JSON » est remplacée par « codec fourni, backend métier non intégré ».
Voir documents 16 et 17. Aucun endpoint PostgreSQL ou Android n’est ajouté.

## Cinquième lot — transport multi-pair et harnais de fautes (27 novembre 2026)
`DtlsMultiServer` : une socket, un canal DTLS par couple (adresse, port), 32 canaux,
8 handshakes en attente, cookie vérifié avant allocation d’état, expiration 10 min,
files bornées, messages 1..1200 octets ; 5 scénarios réels (2 pairs concurrents,
refus au-delà de la borne, expiration d’inactivité, UDP clair jamais livré, bornes de
`send`). `scripts/udp_fault_proxy.py` : suppression de la première réponse, duplication
de requête, délai et duplication de réponse, octets jamais réécrits ; 6 auto-tests.
Le codec passe à 45 scénarios (2 précisions de contrat : `ADMIN_LIST_BOOKINGS.agencyId`
optionnel, `SEARCH_AGENCIES.service` optionnel).
Total Java : 108, plus 6 garde-fous et 6 scénarios de proxy. Le serveur métier, la base
et Android restent absents.
