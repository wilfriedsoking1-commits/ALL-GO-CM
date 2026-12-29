# Plan de tests et d'integration — ALL GO CM MVP
Version 2.0 — 18 novembre 2026.

## Stratégie de test par couche

| Couche | Responsable | Outil | Quand |
|---|---|---|---|
| Unitaires (Java) | M2 | JUnit + mock | Semaine 2-3 |
| Intégration BDD | M2 | PostgreSQL testcontainers | Semaine 2-3 |
| Intégration réseau | M3 | Socket UDP local + proxy de test | Semaine 3 |
| UI mobile | M1 | Test manuel / Espresso | Semaine 3-4 |
| E2E téléphone | M3 | Téléphone + PC réels | Semaine 4 |

## Matrice des tests d'intégration (S02 + I03)

| ID | Scénario | Attendu | Outil |
|---|---|---|---|
| T01 | PING UDP clair | Réponse corrélée < 2s | network-demo |
| T02 | PING DTLS | Réponse chiffrée, aucun identifiant lisible | dtls/ |
| T03 | SEARCH_TRAJETS Yaoundé→Douala | ≥ 1 résultat avec agence et prix | serveur local |
| T04 | CREATE_BOOKING dernier place, 2 clients concurrents | 1 CONFIRMED + 1 NO_CAPACITY | test Java concurrents |
| T05 | CREATE_BOOKING rejeu meme UUID | Résultat stocké retourné, pas de double insert | proxy de test |
| T06 | CANCEL_BOOKING 2x | 1 place restituée, pas 2 | test Java |
| T07 | GET_BOOKING_RECEIPT d'autrui | FORBIDDEN | test Java |
| T08 | Session expirée sur CREATE_BOOKING | UNAUTHENTICATED | test Java horloge injectée |
| T09 | Redémarrage serveur + rejeu | Résultat persistant (PostgreSQL) | test manuel |
| T10 | Certificat serveur incorrect | Refus du canal DTLS | dtls/ |
| T11 | GPS refusé sur recherche | Repli manuel, aucune erreur bloquante | test Android |
| T12 | JSON invalide (>1200 octets) | Pas de crash serveur, abandon silencieux | test Java |

## Harnais de test de perte/doublon
- Proxy local (Python ou Java) qui :
  - Supprime la première réponse de CREATE_BOOKING → le client doit rejouer avec le même UUID
  - Duplique un paquet CREATE_BOOKING → le serveur doit traiter 1 seule fois
  - Retarde une réponse de 5s → le client doit expirer et afficher « résultat inconnu »

## Critères de validation
- Chaque test a un nom unique (T01-T12)
- Chaque test est reproductible (seed fixe, horloge injectée quand possible)
- Les résultats sont consignés dans docs/integration/demo-finale.md
- Le rapport final cite les tests passés, les tests non couverts et les limitations

## Tests non couverts (limitations connues)
- Test sur réseau Wi-Fi réel avec perte aléatoire (ne pas attendre une panne)
- Test de charge au-delà des machines possédées
- Test de révocation DTLS en ligne (hors périmètre MVP)
- Test d'intégration iOS (hors périmètre)
