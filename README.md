# ALL GO CM
Application mobile Android de recherche et réservation de transports au Cameroun.
Projet académique réalisé à trois, principalement en Java, communication mobile–serveur en UDP.

**État initial : cadrage et test réseau PING uniquement. L’application métier reste à développer.**

## Responsabilités
- Membre 1 : application Android Java, écrans et expérience utilisateur.
- Membre 2 : serveur Java, PostgreSQL, logique métier et transactions.
- Membre 3 : wilfriedsking1-commits — coordination, sécurité, transport UDP côté client et CI.

## Commencer
1. Lire `docs/01-cahier-des-charges.md`.
2. Lire `docs/02-taches-et-planning.md` et prendre une tâche.
3. Respecter `CONTRIBUTING.md` et le contrat `docs/03-protocole-udp.md`.
4. Tester le réseau avec `network-demo/README.md`.
5. Créer le projet Android dans `mobile/` et le serveur métier dans `server/`.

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
Compte cible : https://github.com/wilfriedsking1-commits
Le dépôt distant n’est pas créé par cette archive. Voir `docs/06-demarrage-github.md`.
