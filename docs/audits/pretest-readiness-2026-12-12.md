# Audit de préparation aux tests — 12 décembre 2026

## Périmètre audité

- Dépôt : `wilfriedsoking1-commits/ALL-GO-CM`
- Branche par défaut : `main`
- Branche fonctionnelle la plus récente : `feature/android-mvp`
- Branche de travail isolée : `codex/pretest-readiness-20261212`
- Sources consultées : branches, documentation, issues, pull requests, code mobile,
  protocole, serveur, base de données et scripts de vérification.

La branche Android était trois commits devant `dev`, mais avait divergé de `main` :
le mobile et le backend n'existaient pas encore sur une même branche testable. La
branche de travail réunit ces deux lignes sans fusion vers `dev` ou `main`.

## Travaux réalisés

- Recherche mobile migrée de la compatibilité `SEARCH_OFFERS` vers le contrat v2
  `SEARCH_TRAJETS`.
- Conservation de `departureId` et `tarifId` dans le modèle, la navigation et la
  clé de reprise de réservation.
- Ajout du service de réservation serveur : `CREATE_BOOKING`,
  `GET_REQUEST_STATUS` et `CANCEL_BOOKING`.
- Réutilisation du même UUID d'enveloppe et des mêmes octets lors des tentatives.
- Le scénario « réponse perdue » ignore la première réponse valide puis rejoue la
  même demande, afin de vérifier l'idempotence serveur.
- Recherche serveur activée par défaut dès qu'une IP est configurée ; le repli
  démo reste explicite.
- Annulation serveur utilisée pour les identifiants UUID, sans casser les anciennes
  réservations fictives locales.
- Documentation racine et mobile remise en cohérence avec l'état réel.

## État des issues et pull requests

Les issues `#2` à `#7` sont encore ouvertes alors que plusieurs livrables associés
sont déjà présents sur `feature/android-mvp`, `feature/booking-protocol` et
`backend+database`, puis partiellement intégrés à `main`. Elles doivent être
requalifiées à partir des critères d'acceptation plutôt que considérées comme
entièrement non commencées.

Les PR Android `#13`, `#14` et `#15` se recouvrent. Avant fusion, conserver une seule
PR cible vers `dev`, avec une description et une preuve de tests à jour. La PR `#1`
historique ne reflète plus la topologie actuelle et doit être clôturée ou mise à jour.

## Vérifications exécutées

| Vérification | Résultat |
|---|---|
| `python scripts/security_guard.py` | Réussi |
| Tests du garde-fou de secrets | 6/6 réussis |
| Proxy UDP perte/doublon | 6/6 scénarios réussis |
| `python scripts/verify_all.py` | Réussi : 108 scénarios Java dans 6 suites |
| Compilation Java ciblée des classes mobile réseau/réservation | Réussie avec JDK 21, niveau Java 11, `android.jar` 36.1 |
| `git diff --check` | Réussi |
| Build Android complet | Bloqué localement : SDK 37 absent et téléchargement Google indisponible |
| Tests serveur PostgreSQL | Compilation réussie, exécution bloquée par l'absence de mot de passe local `allgocm_app` |

Deux exécutions UDP/DTLS intermédiaires ont été intermittentes sous Windows ; la
commande globale finale a ensuite réussi intégralement. Ce comportement doit être
surveillé en CI Linux/Windows.

## Restes avant recette E2E

1. Installer le SDK Android 37, puis exécuter `testDebugUnitTest`, `lintDebug` et
   `assembleDebug`.
2. Initialiser PostgreSQL avec les migrations et le seed, fournir les variables
   `DB_*`, puis relancer `python server/scripts/test.py`.
3. Exécuter sur téléphone le parcours recherche → réservation → reprise →
   annulation contre l'IP LAN du serveur.
4. Synchroniser « Mes réservations » avec `LIST_MY_BOOKINGS` et les reçus avec
   `GET_BOOKING_RECEIPT` pour couvrir un changement d'appareil.
5. Valider le parcours Android sur DTLS ; le client mobile métier utilise encore
   UDP clair.
