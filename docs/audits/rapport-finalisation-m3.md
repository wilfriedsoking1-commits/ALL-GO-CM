# Audit et finalisation M3 — ALL GO CM

Rapport d'exécution, 27 novembre 2026. Périmètre : rôle M3 (réseau, sécurité, protocoles,
contrats d'intégration, coordination technique).

Base auditée : commit `fce34b737a0cd18cd9078867ec684c6a5ef23a57`
(`feat(protocol): finalize agency booking JSON contract`), branche `feature/booking-protocol`.
Le commit de finalisation est le dernier commit de cette branche (voir `git log --oneline -5`).

---

## 1. Méthode

1. Inventaire du dépôt, de l'historique Git, des branches locales et distantes.
2. Lecture des documents de cadrage, du backlog, des guides M1/M2/M3, des contrats et des
   rapports de livraison.
3. Recompilation et réexécution **réelle** de toutes les suites, sans faire confiance aux
   totaux annoncés.
4. Classement de chaque tâche dans la matrice A–G de la section 3.
5. Exécution de tout ce qui est réalisable sans inventer le comportement de M1 ou de M2.
6. Documentation des preuves, des limites et des dépendances restantes.

Aucune issue, milestone ni Pull Request n'était accessible depuis cet environnement : le
dépôt distant ne contient que `main` (voir section 6). L'inventaire des tâches a donc été
établi depuis `docs/planning/backlog-mvp.md`, `docs/planning/repartition-equipe.md`,
`docs/planning/dependances.md`, les guides `GUIDE-M*.md` et `docs/git/INSTRUCTIONS-GIT-M3.md`.

---

## 2. État réel constaté au point de départ

| Élément annoncé | Vérification | Résultat |
|---|---|---|
| Branche `feature/booking-protocol` | `git branch -v` | Présente, tip `fce34b7` |
| Commit `fce34b7`, 13 fichiers | `git diff --stat 96fe735 fce34b7` | Exact (13 fichiers, contrat + tests) |
| 101 scénarios Java | `python scripts/verify_all.py` | **Confirmé** : 17 + 21 + 12 + 43 + 8 = 101 |
| 6 contrôles Python | idem | **Confirmé** |
| Aucun push | `git ls-remote`, fetch authentifié | **Confirmé** : `main` seule sur GitHub, à `8ac5207` |
| `docs/audits/` non suivi | arborescence | Absent du commit ; recréé ici et versionné |

Conclusion : l'état annoncé était exact. Rien n'était publié, et la CI distante n'avait
donc jamais vu ce code.

---

## 3. Matrice des tâches M3

Légende : **A** terminée et vérifiée · **B** terminée mais non publiée · **C** incomplète mais
réalisable indépendamment · **D** non commencée mais réalisable indépendamment ·
**E** bloquée par M1 · **F** bloquée par M2 · **G** bloquée par une décision collective ou métier.

| Tâche | Intitulé | État avant | État après cette session | Classe |
|---|---|---|---|---|
| A02 | Contrat JSON v2 agences | Livré localement, 43 scénarios | 45 scénarios, 2 divergences de contrat corrigées | **A/B** |
| S01 | DTLS multi-pair | Non commencé (seul `acceptOnce` mono-client existait) | `DtlsMultiServer` + 5 scénarios de transport | **C** (partie transport faite, dispatch métier = M2) |
| S02 | Tests d'intégration réseau (perte, doublon, concurrence) | Non commencé | Harnais proxy de fautes + 6 auto-tests | **C** (scénarios métier = B04) |
| S03 | Revue de sécurité et contrôle des secrets | En continu | Garde-fou exécuté et vert, `.gitignore` vérifié | **A** (aucune PR M1/M2 à relire) |
| S04 | CI d'intégration (Android + PostgreSQL + DTLS) | 4 workflows M3 seulement | Inchangé : les jobs Gradle/PostgreSQL exigent M01/B01 | **C** |
| D04 | Guide d'exploitation et limites | Non commencé | `docs/integration/limites-et-evolutions.md` | **D → A** |
| I01 | Intégration téléphone → serveur (UDP clair) | Non commencé | — | **E + F** |
| I02 | Intégration téléphone → serveur (DTLS) | Non commencé | — | **E + F** |
| I03 | Tests perte/doublons/concurrence sur le vrai parcours | Non commencé | Harnais prêt, scénarios non exécutables | **F** |
| I04 | Vérification de la démo finale | Non commencé | — | **E + F** |
| D03 | Rapport final et démonstration | Non commencé | — | **F** (dépend de I04) |
| Coordination | Revue de branches, contrats, modèles de PR/issue | Guides et modèles livrés | Inchangé, en attente de PR M1/M2 | **B** |

Tâches **hors périmètre M3** (ne pas les revendiquer) : A01, A03, B01-B07, M01-M07, D01, D02.
Les fichiers `server/` et `database/` ne contiennent que leur README : aucune ligne de code
M2 n'existe dans cette branche, et aucune ligne de code Android dans `mobile/`.

### Travail exécuté dans cette session

1. **A02 — deux divergences de contrat corrigées** (le codec refusait ce que le contrat
   d'intégration promettait à M1/M2) :
   - `ADMIN_LIST_BOOKINGS` accepte maintenant le champ optionnel `agencyId`
     (filtre d'agence pour un `PLATFORM_ADMIN`), conforme à
     `docs/integration/contrat-mobile-backend.md` ; action toujours privée.
   - `SEARCH_AGENCIES` accepte l'absence de `service` (recherche par ville ou par
     coordonnées), conforme au même document ; `city` ou le couple `lat`/`lon` reste
     obligatoire, et une valeur `service` invalide reste refusée.
   - 2 scénarios ajoutés, 1 exemple JSON ajouté, documents 16 et contrat d'intégration
     alignés. Aucun champ existant renommé, aucune action retirée : compatibilité ascendante.
2. **S01 — `dtls/src/main/java/cm/allgo/dtls/DtlsMultiServer.java`** : listener DTLS 1.2
   multi-pair borné sur **une seule socket**.
   - un canal par couple (adresse IP, port) ; **32 canaux** simultanés par défaut ;
   - **8 handshakes** en attente au maximum ; au-delà, refus silencieux comptabilisé ;
   - cookie `HelloVerifyRequest` lié à l'adresse **avant** toute allocation d'état DTLS ;
   - expiration d'inactivité **10 min** par canal (paramétrable), slot libéré ;
   - file entrante bornée (128 datagrammes) par pair, messages applicatifs 1..1200 octets ;
   - `send()` sérialisé avec la lecture du canal, taille refusée hors bornes, aucun repli clair ;
   - 5 scénarios réels sur sockets loopback : 2 pairs concurrents avec réponses corrélées,
     refus au-delà de la borne de canaux, expiration d'inactivité + réutilisation du slot,
     datagramme clair jamais livré au handler, bornes de `send()`.
3. **S02/I03 — `scripts/udp_fault_proxy.py`** : proxy UDP de fautes déterministe
   (suppression de la première réponse, duplication de requête, délai, duplication de
   réponse) qui **ne réécrit jamais** les octets, avec 6 auto-tests sur serveur écho réel.
   Il rend reproductibles les scénarios T04-T09 de `docs/integration/plan-tests.md`.
4. **D04 — `docs/integration/limites-et-evolutions.md`** : limites UDP/DTLS/sécurité,
   évolutions hors périmètre, conditions pour parler de « sécurité terminée ».
5. **CI** : les deux nouvelles suites sont exécutées par `scripts/verify_all.py`, donc par
   le job `security-preflight` (Linux + Windows) et par `protocol/scripts/test.py`.

---

## 4. Preuves d'exécution

Environnement : Linux (conteneur), Temurin **JDK 17.0.21.1**, **Python 3.12.3**,
dépendances Maven verrouillées et vérifiées par SHA-256 (Bouncy Castle 1.86 /
bctls 1.86.2, Jackson Core 2.23.0). Aucun Android SDK, aucun PostgreSQL, aucun téléphone.

Commande unique :

```bash
python scripts/verify_all.py
```

Résultat obtenu :

```text
  scenarios: 17                        (transport UDP + politiques d'accès)
  security component scenarios: 21     (hachage, sessions, quotas, login, GPS)
  DTLS scenarios: 12                   (certificat, chiffrement, altération, rejeu)
  DTLS multi-pair scenarios: 5         (NOUVEAU — S01)
  JSON protocol scenarios: 45          (A02, 43 avant + 2)
  secure JSON flow scenarios: 8        (assemblage DTLS/JSON/session/droits)
PASS independent security checks: 108 Java scenarios in 6 suites, 6 guard tests
     and 6 UDP fault-injection proxy scenarios
```

Code de sortie `0`. Les totaux sont lus depuis la ligne `ALL PASS: N …` de chaque suite :
aucun nombre n'est écrit en dur, et une suite exécutée deux fois interrompt la commande.

**Non vérifié, et non revendiqué** : compilation Android, migration/seed PostgreSQL,
transaction de réservation, concurrence sur la dernière place, idempotence après
redémarrage, session réelle en base, capture Wireshark sur téléphone. Aucun test manuel
d'interface n'a été effectué (aucune interface n'existe dans cette branche).

---

## 5. Ce qui reste, et pourquoi ce n'est pas fait ici

Chaque ligne indique la dépendance **précise**, pas une dépendance vague.

| Reste à faire | Responsable | Ce qu'il faut exactement | Pourquoi M3 ne peut pas le faire seul |
|---|---|---|---|
| Brancher `DtlsMultiServer` sur le serveur métier | M2 (B06) | classe principale, dispatch JSON, sessions par canal | le serveur n'existe pas ; inventer son dispatch reviendrait à écrire B01/B03/B04 |
| Réservation transactionnelle + idempotence | M2 (B04) | table `request_results`, `SELECT FOR UPDATE`, décrément de `places_dispo` | aucune base, aucun schéma exécutable dans la branche |
| Scénarios T04-T09 sur le vrai parcours | M3 après B04 | serveur démarré + base seedée | le harnais est prêt, la cible n'existe pas |
| Projet Android compilable et client réseau | M1 (M01, M03) | `mobile/` Gradle, `ApiClient` hors thread UI | M1 possède le module ; aucune version SDK choisie |
| CI Gradle + PostgreSQL | M3 (S04) après M01/B01 | `mobile/gradlew`, tests BDD | un job qui échoue en permanence ne serait pas une CI utile |
| Parcours E2E, démo finale, rapport D03 | M3 après I01-I04 | téléphone + PC + base | dépend entièrement de M1 et M2 |
| Revue des PR M1/M2 | M3 (S03) | PR ouvertes | aucune PR n'existe |
| Fusion vers `dev` | équipe (G) | accord des 3 membres | règle d'équipe explicite : pas de fusion sans validation |
| Création de la branche `dev` distante | équipe (G) | décision de la stratégie de branches | `dev` est la cible des PR mais n'existe pas sur GitHub |

---

## 6. État de publication GitHub

Constat vérifié par fetch authentifié : `origin` = `https://github.com/wilfriedsoking1-commits/ALL-GO-CM.git`,
une seule référence distante, `main`, à `8ac5207` (`chore: initialize ALL GO CM project`).

Conséquences :
- aucune branche `dev`, `feature/udp-security`, `feature/booking-protocol` ni
  `feature/integration-mvp` n'existe à distance ;
- l'intégralité du travail M3 (socle, DTLS, JSON, documentation, CI) est **local** ;
- une PR vers `dev` est impossible tant que `dev` n'existe pas : la branche
  `feature/booking-protocol` doit donc être poussée d'abord, puis `dev` créée depuis
  `main`, puis la PR ouverte — la création de `dev` et la fusion relèvent de la décision
  collective (classe G).

Publication effectuée dans cette session : `feature/booking-protocol` poussée sur `origin`
avec les travaux ci-dessus. Aucune fusion, aucun push sur `main`.

---

## 7. Décisions prises et points à confirmer par M1/M2

Décisions prises (dans le périmètre du contrat M3, compatibles avec l'existant) :

1. `ADMIN_LIST_BOOKINGS.agencyId` est **optionnel** et ne change pas l'autorisation :
   `AGENCY_MANAGER` reste limité à sa propre agence par le serveur. Aucun `agencyId`
   client ne devient une preuve d'appartenance.
2. `SEARCH_AGENCIES.service` est **optionnel** ; `city` ou `lat`+`lon` reste obligatoire.
3. L'ordre de grandeur des pages reste **2 items** mesurés, décision déjà figée par les tests.

Points à confirmer explicitement par M1 et M2 (déjà signalés dans les documents, non
tranchés unilatéralement) :

1. Maintenir `SEARCH_DEPARTS` (publique) et `LIST_DEPARTS` (privée) comme deux actions
   plutôt qu'un drapeau `includeInactive`.
2. Conserver `agencyId` obligatoire dans `LIST_DEPARTS` (pas de vue inter-agences pour
   un `PLATFORM_ADMIN`).
3. Attribution de l'administration des tarifs en cours de projet (personne aujourd'hui).
4. Le client regroupe obligatoirement les items par `departureId` avant affichage.

---

## 8. Conclusion

Tout ce qui était réalisable sans inventer le travail de M1 ou de M2 a été exécuté :
contrat aligné et testé (45 scénarios), serveur DTLS multi-pair borné (5 scénarios),
harnais de fautes reproductible (6 scénarios), guide des limites, CI étendue, et ce rapport.
Le socle est passé de 101 à **108 scénarios Java** vérifiés, plus 6 tests de garde-fou et
6 scénarios de proxy.

Le projet n'est **pas** une application fonctionnelle : il n'existe ni serveur métier, ni
base, ni application Android. Aucun document de ce dépôt ne doit laisser croire le
contraire, et c'est pourquoi les limites sont répétées ici et dans
`docs/integration/limites-et-evolutions.md`.
