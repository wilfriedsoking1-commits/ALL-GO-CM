# Repartition des responsabilites — M1, M2, M3
Version 2.0 — 18 novembre 2026.

## M1 — Frontend Android
**Responsable du module** : `mobile/`
**Branche principale** : `feature/android-mvp`
**Dependances** : contrat JSON (A02), client reseau (M03), serveur (B01)

### Taches principales
- M01 : Projet Android compilable
- M02 : Ecrans de recherche et resultats
- M03 : Integration du client reseau (avec M3)
- M04 : Ecrans de reservation et confirmation
- M05 : Ecran historique et billet
- M06 : Geolocalisation et proximite
- M07 : Ecrans admin

### Livrables attendus
- Application Android compilable et installable
- Ecrans navigables (recherche, reservation, historique)
- Captures d'ecran pour le rapport
- Tests UI elementaires (manuel ou Espresso)
- Documentation d'execution (mobile/README.md)

### Ce que M1 ne doit pas faire
- Ne pas ecriver de SQL ni d'acces base directe
- Ne pas stocker de mot de passe ni de secret dans le code
- Ne pas faire d'appel reseau sur le thread UI
- Ne pas confondre distance a vol d'oiseau et distance routiere

## M2 — Backend et base de donnees
**Responsable du module** : `server/`, `database/`
**Branche principale** : `feature/backend-agencies` (+ `feature/database-booking` pour les migrations)
**Dependances** : migrations (A01), seed (A03), LoginService (B07)

### Taches principales
- A01 : Migrations SQL (modele de donnees)
- A03 : Seed de demonstration
- B01 : Projet serveur Java (listener UDP)
- B02 : Repositories PostgreSQL
- B03 : Handlers de recherche
- B04 : Handler de reservation et annulation transactionnelle
- B05 : Handlers admin
- B06 : Serveur multi-client DTLS (avec M3)
- B07 : Connexion du LoginService a PostgreSQL

### Livrables attendus
- Serveur demarrable avec une commande
- Base initialisable (migrations + seed)
- Tests de reservation (concurrence, idempotence)
- Documentation d'installation (server/README.md)

### Ce que M2 ne doit pas faire
- Ne pas construire le Principal depuis le JSON (toujours depuis la session)
- Ne pas exposer de SQL dans les reponses d'erreur
- Ne pas creer de thread non borne par datagramme
- Ne pas simuler un paiement comme reussi sans integration effective

## M3 — Securite, reseau, integration et coordination
**Responsable du module** : `common/`, `protocol/`, `dtls/`, `scripts/`
**Branche principale** : `feature/udp-security` (+ `feature/booking-protocol` pour le contrat)
**Role** : architecture reseau, securite, contrats, CI, coordination des branches

### Taches principales
- A02 : Adapter le contrat JSON v1 au modele agences
- S01 : Adapter DTLS pour le serveur multi-pair
- S02 : Tests d'integration reseau
- S03 : Revue de securite et controle des secrets
- S04 : CI et workflow d'integration
- I01-I04 : Integration finale et verification de la demo
- D03-D04 : Rapport final et guide d'exploitation

### Livrables attendus
- Contrat JSON partagé et testé
- Serveur DTLS multi-pair
- Tests d'integration reseau (perte, doublon, concurrence)
- CI complète (Android + backend + DTLS)
- Rapport final avec preuves
- Coordination Git et revue des branches

### Ce que M3 ne doit pas faire
- Ne pas remplacer les implementations M1/M2 par des squelettes
- Ne pas fusionner les branches sans validation de l'equipe
- Ne pas pousser de changements distants sans autorisation
- Ne pas considerer que le socle autonome = application securisee

## Regles transverses
- Chaque tache a une issue sur GitHub
- Pas de developpement direct sur main ou dev
- Une PR = une tache ou une partie coherente
- Revue par un autre membre avant fusion
- CI verte obligatoire avant fusion
- Pas de force-push sur les branches partagees
