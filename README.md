# ALL GO CM
Application mobile Android de recherche et réservation de transports au Cameroun.
Projet académique réalisé à trois, principalement en Java, communication mobile–serveur en UDP.

**État : mobile Android, serveur Java, PostgreSQL, protocole JSON et transport DTLS sont
réunis sur la branche de préparation aux tests. La validation E2E téléphone/serveur reste à exécuter.**

## Responsabilités
- Membre 1 : application Android Java, écrans et expérience utilisateur.
- Membre 2 : serveur Java, PostgreSQL, logique métier et transactions.
- Membre 3 : wilfriedsoking1-commits — coordination, sécurité, transport UDP côté client et CI.

## Commencer
1. Lire `docs/01-cahier-des-charges.md`.
2. Lire `docs/02-taches-et-planning.md` et prendre une tâche.
3. Respecter `CONTRIBUTING.md` et le contrat `docs/03-protocole-udp.md`.
4. Préparer PostgreSQL avec `database/README.md`, puis démarrer le serveur selon `server/README.md`.
5. Construire et configurer l'application selon `mobile/README.md`.

## Architecture cible
Android Java / XML → UDP JSON (DTLS à intégrer) → serveur Java → PostgreSQL.
Le lien serveur–base utilise le protocole PostgreSQL sur TCP. Aucune base exposée au téléphone.
L’interface administrateur reste dans l’application, avec contrôles serveur obligatoires.

## Périmètre
Taxi, moto, bus, train et avion ; données de démonstration, recherche, réservation,
consultation et annulation. Aucun paiement réel, GPS en direct ou billet officiel.

## Outils
VS Code et OpenCode pour le code et la documentation ; Android Studio recommandé pour
le SDK, Gradle et les tests Android. Utiliser un téléphone Android physique si
l’émulateur est trop lourd. Les assistants IA proposent ; les auteurs vérifient.
Ne jamais leur confier de secrets ou de données personnelles réelles.

## Branches
`feature/*` ou `fix/*` → PR vers `dev` → version vérifiée → PR vers `main`.
Pas de développement direct sur `main` ni `dev`.

## Publication
Compte cible : https://github.com/wilfriedsoking1-commits
Le dépôt distant n’est pas créé par cette archive. Voir `docs/06-demarrage-github.md`.


## Livraison réseau et nouveau parcours
Voir [common](common/README.md), [rapport réseau/sécurité](docs/11-rapport-reseau-securite.md) et [extension agences, reçus et guidage](docs/10-extension-agences-recus.md).
Le nouveau parcours ajoute la recherche géographique, le reçu PDF et l’ouverture de Maps ; les exclusions précédentes sont remplacées pour ces points.

## Authentification préparée
Hachage PBKDF2 standard Java, sessions expirantes/révocables, orchestration de connexion,
quotas bornés et validation GPS : composants serveur testés. Voir
[guide](docs/12-authentification-et-sessions.md). Une preuve DTLS séparée est disponible ; aucune application
métier complète n’est encore intégrée.

## Preuve DTLS Java
Le module [dtls](dtls/README.md) ajoute 12 scénarios de certificat, chiffrement,
altération et rejeu, ainsi qu’une démo PING chiffrée. Voir
[les limites d’intégration](docs/14-dtls-integration-et-validation.md).
`DtlsMultiServer` prépare le transport multi-pair (32 canaux, cookie avant état,
expiration d’inactivité) avec 5 scénarios supplémentaires ; le dispatch métier reste à
brancher côté serveur. Android et la base PostgreSQL restent absents.

## Validation complète de la partie autonome
```powershell
python scripts/verify_all.py
```
Codec JSON strict et assemblage DTLS/login/sessions : [protocol](protocol/README.md).
Voir le [bilan et passage à l’équipe](docs/17-bilan-autonome-et-passage-equipe.md).
Perte et doublons reproductibles : `scripts/udp_fault_proxy.py`.
Limites et évolutions : [docs/integration/limites-et-evolutions.md](docs/integration/limites-et-evolutions.md).
Audit et reste à faire : [docs/audits/rapport-finalisation-m3.md](docs/audits/rapport-finalisation-m3.md).
Les tests utilisent des données fictives. Le build Android requiert le SDK 37 et les tests
serveur requièrent une base PostgreSQL initialisée avec les identifiants locaux.
