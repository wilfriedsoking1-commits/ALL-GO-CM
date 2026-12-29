# Graphique des dependances — ALL GO CM MVP
Version 2.0 — 18 novembre 2026.

## Arborescence des dependances

```text
A01 (migrations)
 ├── A03 (seed)
 ├── B01 (serveur)
 │    ├── B02 (repositories)
 │    │    ├── B03 (recherche)
 │    │    ├── B04 (reservation) ◄── A02 (contrat)
 │    │    │    └── S02 (tests integration)
 │    │    ├── B05 (admin)
 │    │    └── B07 (login)
 │    └── B06 (DTLS multi-client)
 │         └── S01 (DTLS serveur)
 │              └── I02 (integration DTLS)
 ├── M01 (Android compilable)
 │    ├── M02 (recherche)
 │    │    ├── M03 (client reseau)
 │    │    │    ├── M04 (reservation)
 │    │    │    │    └── M05 (historique/billet)
 │    │    │    └── I01 (integration UDP)
 │    │    ├── M06 (geolocalisation)
 │    │    └── M07 (admin)
 │    └── S04 (CI)
 └── I03 (tests perte/concurrence)
      └── I04 (verification demo)
           └── D03 (rapport final)
```

## Chemin critique
A01 → B01 → B04 → I01 → I02 → I04 → D03

## Taches qui peuvent se faire en parallele
- A01/A03 et B01 peuvent commencer immediatement (M2)
- M01 peut demarrer des que le projet Android est cree (M1)
- A02 (contrat) peut se faire par M3 en parallele avec A01
- S03 (revue securite) est en continu, pas bloquant

## Ce qui est bloque avant la semaine 2
- M02-M04 : besoin de M01 + A02
- B03-B04 : besoin de B01 + B02
- S01 : besoin de B06
- I01-I02 : besoin de M03 + B03 + B04

## Hypothes de disponibilite
- 3 membres, 5 jours/semaine chacun = 15 jours-homme/semaine
- Semaine 1 : fondations (A01, A03, B01, M01, A02)
- Semaine 2 : core (B02, B03, B04, M02, M03)
- Semaine 3 : extensions (B05, B06, B07, M04, M05, M06, S01, S02)
- Semaine 4 : integration (I01-I04, D03, D04, S04)
- Marge : 13-15 decembre (corrections uniquement)
