# Revue indépendante — contribution A02, branche `feature/booking-protocol`

Date : 26 novembre 2026. Auteur : revue indépendante (M3).
Base de comparaison : `96fe735` (tête de `feature/udp-security`). Arbre de travail non commité.
Aucun fichier n'a été modifié par cette revue, hormis la création de ce rapport.

## 1. Verdict

**PR READY AFTER MINOR FIXES.**

- Aucun défaut de code trouvé dans `JsonProtocol.java` : le diff est minimal (23 lignes), réutilise
  les validateurs et les 13 codes d'erreur existants, et n'introduit aucune action ni aucun
  protocole parallèle.
- Les deux commandes de vérification passent : `protocol/scripts/test.py` exit 0 (59 scénarios)
  et `scripts/verify_all.py` exit 0 (97 scénarios Java, 6 contrôles de sécurité), sans double
  comptage (contrôle 8).
- **Mais la PR ne doit pas être ouverte avec la rédaction actuelle des anomalies A1 et A2** :
  les deux concernent le point de conception le plus structurant pour M1/M2 (séparation des
  tarifs d'un départ) et l'une des deux affirmations est factuellement fausse (mesurée).

## 2. Inventaire du diff (contrôle 1)

`git diff --stat 96fe735` : **11 fichiers, +452 / −32**, aucun ajout ni suppression de fichier.

| # | Fichier | +/− | Nature |
|---|---|---|---|
| 1 | `docs/03-protocole-udp.md` | +26/−1 | table d'actions, budget de page, autorité du requestId |
| 2 | `docs/11-rapport-reseau-securite.md` | +5/−2 | compteurs de tests |
| 3 | `docs/16-contrat-json-executable.md` | +83/−3 | payloads, requestId, actions publiques, budget mesuré |
| 4 | `docs/17-bilan-autonome-et-passage-equipe.md` | +6/−2 | compteurs, 26 actions |
| 5 | `docs/integration/contrat-mobile-backend.md` | +62/−8 | contrat v2.1 (A02) |
| 6 | `protocol/README.md` | +23/−3 | comptes de tests, budget, requestId |
| 7 | `protocol/request-examples.json` | +52/−0 | 5 exemples ajoutés |
| 8 | `protocol/src/main/java/cm/allgo/protocol/JsonProtocol.java` | +23/−2 | 6 actions, 3 publiques, 6 payloads, 3 validateurs |
| 9 | `protocol/src/test/java/cm/allgo/dtls/SecureJsonFlowTests.java` | +11/−2 | 2 étapes DTLS |
| 10 | `protocol/src/test/java/cm/allgo/protocol/ProtocolTests.java` | +157/−0 | 19 scénarios (20 → 39) |
| 11 | `scripts/verify_all.py` | +36/−3 | total calculé au lieu d'un nombre en dur |

- `git diff --name-status 96fe735` ne liste que des `M` ; aucun fichier hors `protocol/`,
  `scripts/verify_all.py` et `docs/`. **`mobile/`, `server/` et `database/` ne sont pas touchés**
  (vérifié : ils ne contiennent d'ailleurs que leur `README.md`).
- Le seul élément non suivi est `docs/audits/` (rapport d'audit antérieur), hors périmètre A02.
- `ProtocolTests.java` est en ajout pur (0 suppression) : les 20 scénarios d'origine sont intacts.
- Les 12 scénarios DTLS (`DtlsIntegrationTests`) et les 6 tests de flux d'origine sont préservés ;
  le flux passe de 6 à 8 évaluations.

## 3. Cohérence codec ↔ tests ↔ exemples ↔ documents (contrôle 2)

Vérifié par lecture croisée et par exécution.

| Élément du codec | Documenté | Testé | Exemple JSON |
|---|---|---|---|
| `SEARCH_TRAJETS` (originCity, destCity ; date, cursor, limit) | docs/16:31, contrat:8-14 | oui (4 scénarios) | oui |
| `SEARCH_DEPARTS` (agencyId ; date, cursor, limit) | docs/16:32, contrat:16-26 | oui (3 scénarios + 1 étape DTLS) | oui |
| `GET_DEPART` (departureId) | docs/16:34, contrat:36-41 | oui (2 scénarios) | oui |
| `LIST_DEPARTS` (agencyId ; date, cursor, limit) | docs/16:33, contrat:28-34 | oui (codec + 1 étape DTLS) | oui |
| `ADMIN_CREATE_DEPART` (agencyId, trajetId, service, date, time, capacity) | docs/16:37, contrat:88-96 | oui (12 rejets) | non (pas d'exemple) |
| `ADMIN_UPDATE_DEPART` (departureId + ≥1 champ) | docs/16:38, contrat:98-102 | oui (5 cas) | non |
| `CREATE_BOOKING` (departureId, tarifId) | docs/16:36, contrat:56-60 | oui (5 scénarios) | oui |
| `time` strict `HH:mm:ss` | docs/16:54-55, contrat:95 | oui (8 rejets + bornes 00:00:00/23:59:59) | oui |
| `cursor` 1..80 | docs/16:52 | partiel (jamais 81 caractères) | oui (null) |
| `limit` 1..10 | docs/16:53 | oui (0 et 11 rejetés) | oui |

- Les **8 exemples** de `protocol/request-examples.json` ont été décodés un par un avec le codec
  réel : **8/8 acceptés**, actions conformes. Aucun test ne lit ce fichier (voir A10).
- Longueur du `sessionToken` des exemples : 43 caractères (conforme).
- Enum `Action` : **26 valeurs** (20 + 6), toutes couvertes par un cas de `validatePayload` ;
  aucune action orpheline, aucun `default` atteignable en pratique.

## 4. `CREATE_BOOKING` : `offerId` → `departureId` + `tarifId` (contrôle 3)

Changement au codec :

```diff
-            case GET_OFFER:case CREATE_BOOKING:case ADMIN_DISABLE_OFFER:fields(p,"offerId","");break;
+            case GET_OFFER:case ADMIN_DISABLE_OFFER:fields(p,"offerId","");break;
+            case CREATE_BOOKING:fields(p,"departureId tarifId","");break;
```

Risques de compatibilité, vérifiés dans le dépôt :

| Risque | Constat | Niveau |
|---|---|---|
| Rupture d'un code existant | `git grep` sur `96fe735` : **aucun** code (main ou test) n'envoie `CREATE_BOOKING` ; seuls l'enum et le `case` le mentionnaient | **nul** |
| Rupture de données persistées | Aucune base, aucun `request_results` existant (`server/` = README) | **nul** |
| Rupture documentaire | `docs/16` v1 imposait `offerId` ; un client codé depuis cette version serait rejeté `BAD_REQUEST` | **réel, externe** (M1/M2 n'ont pas encore de code) |
| Double modèle dans le codec | `GET_OFFER`, `ADMIN_*_OFFER` restent acceptés à côté du modèle départ/tarif | **moyen** → A7 |
| Cohérence des paires | Rien n'impose `tarif.depart_id == departureId` | **moyen** → A4 |
| Prix/horaire client | `priceXaf`, `departureAt`, `offerId` refusés comme champs non prévus (testé) | **couvert** |

Conclusion : la bascule est sûre techniquement (aucun consommateur dans le dépôt), mais elle laisse
deux trous contractuels qui appartiennent à B04 (A4) et à la documentation (A7).

## 5. Pagination (contrôle 4) — et point critique

Mesures refaites dans cette revue avec le codec réel (`JsonProtocol.success`, plafond 1200 octets,
UTF-8), en reconstruisant des lignes du contrat v2 (12 champs, ~396 octets/ligne).

| Contenu | Octets | Résultat |
|---|---|---|
| page vide | 106 | acceptée |
| 1 ligne | 501 | acceptée |
| 2 lignes | 893–897 | acceptée |
| 2 lignes + cursor de 80 caractères | 1033 | acceptée |
| 3 lignes | — | **RESPONSE_TOO_LARGE** |
| 10 lignes | — | **RESPONSE_TOO_LARGE** |
| 1 ligne avec noms/villes longs | 688 | acceptée |
| 2 lignes avec noms/villes longs | — | **RESPONSE_TOO_LARGE** |
| `LIST_DEPARTS`, 3 lignes admin | 1065 | acceptée |
| `LIST_DEPARTS`, 3 lignes + cursor 80 | — | **RESPONSE_TOO_LARGE** |

- **Budget 1200 octets** : appliqué par le codec à l'encodage (`RESPONSE_TOO_LARGE`) et à la
  réception (`message.length > 1200` → `BAD_REQUEST`). Conforme à `docs/03` et `docs/16`.
- **Taille réelle** : la page utile est bien de **2 lignes**, pas 10. `docs/16:95-133` et
  `contrat:118-133` publient ces mesures : exactes.
- **Limite 1..10** : `limit` est refusé à 0 et à 11 (mesuré). Le codec applique 1..10 ; le serveur
  devra réduire à ce qui tient.
- **Item individuel trop volumineux** : le codec n'a pas de contrôle par item ; une réponse dont
  un seul item dépasse 1200 octets échoue globalement en `RESPONSE_TOO_LARGE`, ce qui est la
  règle documentée (`docs/16:118-119`). Comportement correct, mais non testé spécifiquement
  (le test existant « encoding rejects overlarge response » utilise 3 chaînes de 500 octets).
- **Plusieurs tarifs pour un même départ** : voir §6, c'est le point non résolu.
- **Reprise par cursor** : **aucun code** n'implémente ni ne teste la reprise. Le contrat
  (`docs/16:124-126`) l'affirme comme règle serveur ; rien dans le dépôt ne la vérifie
  (voir A2). Ni doublon ni perte ne peuvent donc être constatés aujourd'hui : il n'existe
  pas de serveur (`server/` ne contient qu'un README).

## 6. Point critique — quatre tarifs pour un même départ

Mesure demandée, un départ unique (même `departureId`), quatre tarifs (`STANDARD`, `VIP`,
`AFFAIRE`, `TOURISTE`), une ligne par couple :

| Page | Octets | Résultat |
|---|---|---|
| 1 couple | 501 | acceptée |
| 2 couples | 893 | acceptée |
| **3 couples** | — | **RESPONSE_TOO_LARGE** |
| **4 couples** | — | **RESPONSE_TOO_LARGE** |

**L'affirmation « les tarifs d'un départ ne sont pas séparés grâce à une pagination par couple
`(departureId, tarifId)` » est fausse.** Avec quatre tarifs, la page 1 contient les couples 1 et 2,
la page 2 contient les couples 3 et 4 : **le groupe est bien réparti sur deux pages**. La
pagination par couple garantit seulement que les couples restent **contigus** et que le curseur
peut reprendre au couple suivant — elle ne garantit aucune atomicité du groupe.

Note de cadrage : le modèle de données plafonne un départ à **4 tarifs**
(`docs/architecture/modele-donnees.md:99-102`, `UNIQUE (depart_id, categorie)` sur 4 catégories).
Le cas à quatre tarifs est donc le pire cas réel, pas un cas théorique.

### Deux solutions possibles, conséquences — décision au responsable métier

**Solution A — conserver une ligne par couple (état actuel du contrat) et assumer la répartition.**
- Page = 2 lignes. Un départ à 3–4 tarifs occupe deux pages consécutives, dans l'ordre.
- Le client doit **fusionner par `departureId`** entre deux pages : un même départ peut apparaître
  deux fois dans la liste, ou n'afficher qu'une partie de ses tarifs jusqu'à la page suivante.
- Le comparateur de prix doit fonctionner sur une liste partielle, ou attendre la seconde page.
- Avantages : deux couples (donc souvent deux départs) par page, plus de résultats par écran ;
  aucune modification du modèle de réponse déjà transmis à M1/M2.
- Conditions de correction : ordre total stable `(departureId, tarifId)`, curseur positionné sur
  le dernier couple émis, aucune page vide, aucun item sauté. **Ces conditions ne sont ni
  implémentées ni testées** aujourd'hui.
- Risque résiduel : un item modifié entre deux pages peut produire un doublon si l'ordre n'est pas
  strictement stable (offset implicite).

**Solution B — un objet départ par page avec `tariffs[]` imbriqué (forme de `GET_DEPART`).**
- Mesuré dans cette revue : **4 tarifs groupés = 929 octets** (valeurs réalistes) et
  **1110 octets** avec noms d'agence, opérateur et villes à rallonge : tient sous 1200, marge 90 o.
- Atomicité garantie : les tarifs d'un départ sont toujours dans la même réponse, jamais répartis.
- Le client n'a aucune logique de fusion ; l'écran de comparaison reçoit tous les prix d'un coup.
- Coût : **un seul départ par page** (contre deux couples en A) ; le nombre de départs par écran
  est divisé par deux environ ; la forme des items change (impact direct sur M1 et M2, qui ont
  déjà la forme plate de D1) ; la marge de 90 octets est faible si les libellés s'allongent.
- Condition de sûreté : le plafond de 4 tarifs du modèle doit être maintenu (ou l'action doit
  refuser un 5e tarif).

Aucune des deux solutions n'est retenue dans ce rapport : le choix appartient au responsable
métier (M1/M2 concernés), comme indiqué dans `docs/16:126` et `contrat:34`.

## 7. `SEARCH_DEPARTS` / `GET_DEPART` / `LIST_DEPARTS` (contrôle 5)

| Action | Payload | Auth. codec | Testé | Réellement prouvé |
|---|---|---|---|---|
| `SEARCH_DEPARTS` | `agencyId` + `date`/`cursor`/`limit` | **publique** (`requiresSession` = false) | oui | payload + absence de session acceptée |
| `GET_DEPART` | `departureId` | **publique** | oui | payload, rejets, détail à 4 tarifs (929 o) |
| `LIST_DEPARTS` | identique à `SEARCH_DEPARTS` | **privée** (`requiresSession` = true) | oui | sans session → `UNAUTHENTICATED` ; session voyageur → `FORBIDDEN` (handler de test) |

- Les trois actions sont cohérentes entre `docs/16:31-34`, `docs/16:73-86` et
  `contrat:16-41` : mêmes formes de payload, mêmes règles d'authentification.
- La distinction `LIST_DEPARTS` privée / `SEARCH_DEPARTS` publique est **correctement
  implémentée dans le codec** et vérifiée par deux tests unitaires + une étape DTLS.
- **Limite du test** : le refus `FORBIDDEN` est produit par le handler de test en mémoire
  (`SecureJsonFlowTests`), pas par un routeur de production. Aucun contrôle de rôle réel
  (`AccessPolicy`) n'est exercé au-delà de `canManageAgenciesAndRoles`.
- Incohérence de justification : voir **A3**. Incohérence de portée : voir **A8**.
- `GET_DEPART` (publique) renvoie `status`, `capacity` et `remainingSeats` : c'est précisément
  l'argument utilisé pour rendre `LIST_DEPARTS` privée. La justification actuelle ne tient pas.

## 8. Validations des nouveaux champs (contrôle 6)

Exécuté dans cette revue, en plus des tests existants.

| Champ | Règle du codec | Comportement vérifié | Testé |
|---|---|---|---|
| `departureId`, `tarifId`, `trajetId` | 1..64, `[A-Za-z0-9][A-Za-z0-9_-]{0,63}` | vide, espace, 65 car., `_` initial → `BAD_REQUEST` | oui (65 car. seulement pour `departureId`) |
| `originCity`, `destCity` | chaîne 1..80 | 81 car., vide, type numérique → `BAD_REQUEST` | **non** (A11) |
| `time` | 8 car. exactement + `HH:mm:ss` 00–23/00–59/00–59 | `00:00:00` et `23:59:59` acceptés ; `7:30:00`, `07:30`, `.5`, `24:00:00`, `07:60:00`, `07:30:60`, `073000`, `Z`, numérique → `BAD_REQUEST` | oui (les rejets) ; bornes hautes testées ici seulement |
| `service` | BUS/MOTO/TAXI/TRAIN/AVION | `BOAT` → `BAD_REQUEST` | oui |
| `date` | ISO 10 car. | `2026-02-30` → `BAD_REQUEST` | oui |
| `capacity` | 1..500 | 0 et 501 → `BAD_REQUEST` | 0 oui, 501 **non** |
| `cursor` | null ou 1..80 | null accepté, 81 → `BAD_REQUEST` | **non** (A11) |
| `limit` | 1..10 | 0 et 11 → `BAD_REQUEST` | oui |
| Champs non prévus | refus strict | `requestId` dans payload, `status`, `agencyId` en trop → `BAD_REQUEST` | oui |
| **`date: null`** | refusé (ce n'est pas `cursor`) | **`BAD_REQUEST`** alors que `cursor: null` est accepté | non → **A6** |
| Origine = destination | accepté (règle serveur) | accepté par le codec, conforme à `docs/16:56-57` | non (assumé) |

Aucun défaut de validation trouvé. Les écarts sont des **trous de test** et une **ambiguïté
documentaire sur `null`**, pas des failles.

## 9. Références obsolètes (contrôle 7)

Recherche exhaustive `offerId|GET_OFFER|CREATE_BOOKING|SEARCH_OFFERS` sur `*.md` et `*.json`.

| Fichier:ligne | Contenu | Verdict |
|---|---|---|
| `docs/03-protocole-udp.md:57` | « Réservation : id, **offerId**, status… » | **obsolète et contradictoire** avec la ligne 45 du même fichier → A7 |
| `docs/03-protocole-udp.md:51-53` | `ADMIN_CREATE/OFFER_UPDATE/DISABLE_OFFER` | actions encore valides au codec, mais aucun mot sur le modèle hérité → A7 |
| `docs/10-extension-agences-recus.md:32` | `SEARCH_OFFERS` + agencyId | hérité, non mis à jour → A7 |
| `docs/product/parcours-utilisateur.md:41` | « SEARCH_TRAJETS (nouvelle action **à ajouter**) » | périmé : elle existe → A7 |
| `docs/product/parcours-utilisateur.md:80` | « CREATE_BOOKING (contrat v1) avec `requestId` UUID persisté » | ambigu (payload vs enveloppe) → A7 |
| `server/README.md:4` | « Commencer par SEARCH_OFFERS » | hors périmètre A02 (module M2), à signaler à M2 |
| `protocol/request-examples.json:22` | exemple `SEARCH_OFFERS` | légitime (action toujours acceptée), mais devrait être marqué « v1 » |
| `docs/16:35,42-43,74` | `GET_OFFER`, `ADMIN_*_OFFER` | corrects (actions existantes) ; pas de mention « hérité » |

Aucune trace de `offerId` dans un payload de réservation actif, ni dans le code, ni dans
`request-examples.json`, ni dans `contrat-mobile-backend.md`.

## 10. Tests réexécutés (contrôle 8)

Environnement : JDK 17 (Temurin 17.0.21.1), Python 3.12, `protocol/.deps` déjà verrouillé.

```
python3 protocol/scripts/test.py   → EXIT 0
  ALL PASS: 12 DTLS scenarios
  ALL PASS: 39 JSON protocol scenarios
  ALL PASS: 8 secure JSON flow scenarios
  59 lignes PASS, 59 scénarios (12 + 39 + 8)

python3 scripts/verify_all.py      → EXIT 0
  scenarios (NetworkSecurityTests)            : 17
  security component scenarios                : 21
  DTLS scenarios                              : 12
  JSON protocol scenarios                     : 39
  secure JSON flow scenarios                  : 8
  somme indépendante des lignes ALL PASS      : 97
  « Ran 6 tests » (test_security_guard.py)    : 6
  PASS independent security checks: 97 Java scenarios in 5 suites and 6 guard tests
```

- **97 scénarios Java et 6 contrôles de sécurité confirmés**, par recomptage indépendant des
  lignes `ALL PASS: N …` (pas par lecture du message final du script).
- **Aucun double comptage** : chaque étiquette de suite apparaît une seule fois ; `verify_all.py`
  interrompt la commande si une suite se répète. `DtlsIntegrationTests` n'est lancé qu'une fois
  (via `protocol/scripts/test.py`), `NetworkSecurityTests` et `SecurityComponentsTests` une seule
  fois (via `verify_all.py`).
- Répartition avant A02 : 17 + 21 + 12 + 20 + 6 = **76** (le « 76 » historiquement affiché était
  juste ; le chiffre « 59 » du précédent rapport était une erreur de comptage, désormais corrigée
  dans les documents).
- Coïncidence à ne pas confondre : `59` est aussi le total du **module protocol/dtls seul**
  (12 + 39 + 8). Ce n'est pas le total du dépôt.

## 11. Ce qui est testé, et à quel niveau (contrôle 9)

| Niveau | Fichier | Prouvé | Non prouvé |
|---|---|---|---|
| **Codec (unitaire)** | `protocol/src/test/java/cm/allgo/protocol/ProtocolTests.java` (39) | syntaxe des enveloppes, champs autorisés, types, bornes, tailles réelles, refus des champs non prévus, actions publiques/privées | aucune règle métier : ni prix, ni stock, ni droits, ni pagination, ni idempotence |
| **Handler de test en mémoire** | `protocol/src/test/java/cm/allgo/dtls/SecureJsonFlowTests.java` (8) | assemblage DTLS → JSON → `LoginService` → `SessionStore` → `AccessPolicy` ; refus d'un voyageur sur `LIST_DEPARTS` ; `UNAUTHENTICATED` après logout | pas un routeur : compte et repository fictifs, aucun accès SQL, aucune pagination, aucun handler par action |
| **Production** | *aucun* (`server/` ne contient qu'un README) | — | `nextCursor`, reprise sans doublon, `NOT_FOUND`, `NO_CAPACITY`, `REQUEST_ID_CONFLICT`, contrôle de rôle réel, vérification `tarif.depart_id = departureId`, initialisation de `places_dispo` |

Conséquence à assumer : **A02 livre un contrat et des tests de codec, pas un comportement de
service**. Les affirmations de pagination, de reprise et de droits restent des règles à
implémenter et à tester en B03/B04.

## 12. Anomalies

| ID | Sévérité | Fichier:ligne | Problème | Impact | Correction recommandée |
|---|---|---|---|---|---|
| **A1** | **Majeur** | `docs/16-contrat-json-executable.md:122-129` ; `docs/integration/contrat-mobile-backend.md:26` | « La règle “ne jamais séparer les tarifs d’un même départ” est tenue comme contiguïté » : faux pour 3–4 tarifs (mesuré : 4 tarifs ⇒ 2 pages) | M1 construit un écran supposant un départ = une ligne ; M2 peut implémenter une règle impossible (attendre que le groupe tienne ⇒ page vide, item perdu ou boucle) | Remplacer par : « un départ à 3 tarifs ou plus est réparti sur plusieurs pages ; seules la contiguïté et la reprise ordonnée sont garanties ». Puis faire trancher A/B (§6) |
| **A2** | **Majeur** | `protocol/src/test/java/cm/allgo/protocol/ProtocolTests.java:240` | Le test « three tariffs of one departure need ordered resume » n’assert que `RESPONSE_TOO_LARGE` ; aucune reprise par curseur n’existe | Couverture surestimée : ni doublon ni perte ne sont testés, alors que le nom le suggère | Renommer (« …exceed the reply budget ») et écrire noir sur blanc que la reprise est une règle serveur non couverte par A02 |
| **A3** | Moyen | `docs/16:82` ; `contrat-mobile-backend.md:33` | `LIST_DEPARTS` justifiée privée parce qu’elle « expose `status`, `capacity`, `remainingSeats` » — champs que `GET_DEPART` public renvoie déjà (`contrat:39`) | Justification contradictoire : M2 peut en conclure que rien n’est sensible, ou l’inverse et bloquer `GET_DEPART` | Justifier par l’**énumération en masse** des départs non `OPEN` (DEPARTED/CANCELLED/FULL) d’une agence, pas par la nature des champs |
| **A4** | Moyen | `docs/16:66-68` ; `contrat:56-60` | Aucune règle n’impose `tarif.depart_id == departureId` | Un client peut réserver un tarif bon marché rattaché à un autre départ si le serveur valide les deux identifiants séparément : prix incohérent, billet faux, perte de revenu | Ajouter la règle : la paire doit appartenir au même départ, sinon `NOT_FOUND` (ou `BAD_REQUEST`) ; test à écrire en B04 |
| **A5** | Moyen | Contrat A02 + `docs/planning/backlog-mvp.md:34-39` | Aucune action `ADMIN_*_TARIF` : les tarifs ne peuvent pas être créés par le protocole, et aucun document ne dit qu’ils viennent du seed SQL | Un départ créé par `ADMIN_CREATE_DEPART` reste invendable ; M2 risque d’inventer une action hors contrat | Documenter « tarifs créés par migration/seed au MVP ; action dédiée hors A02 » ou planifier l’action |
| **A6** | Moyen | `docs/16:52-56` ; `contrat:22,30` | Un champ optionnel ne peut pas être `null` : `date: null` ⇒ `BAD_REQUEST`, alors que `cursor: null` est accepté (mesuré) | M1 enverra naturellement `"date": null` sur 3 actions → `BAD_REQUEST` en série | Ajouter une phrase : « les champs optionnels s’omettent ; seul `cursor` accepte `null` » |
| **A7** | Moyen | `docs/03:57` (+ `:51-53`) ; `docs/10:32` ; `docs/product/parcours-utilisateur.md:41,80` ; `server/README.md:4` | Réservation encore décrite avec `offerId` ; actions `*_OFFER` sans mention « hérité » ; « SEARCH_TRAJETS à ajouter » alors qu’elle existe ; « CREATE_BOOKING v1 avec requestId » ambigu | M2 implémente le mauvais modèle ; M1 documente une action inexistante | Corriger `docs/03:57`, annoter le modèle `*_OFFER` comme hérité, corriger les deux lignes de `parcours-utilisateur.md` ; signaler `server/README.md` à M2 (hors périmètre A02) |
| **A8** | Faible | `contrat:30` vs `contrat:106` | `LIST_DEPARTS` exige toujours `agencyId` ; `ADMIN_LIST_BOOKINGS` le rend optionnel pour `PLATFORM_ADMIN` | Un administrateur global ne peut pas lister les départs toutes agences | Décider : `agencyId` optionnel pour `PLATFORM_ADMIN`, ou documenter la restriction |
| **A9** | Faible | `contrat:14,31,39` | Trois représentations du temps : `departureAt` (instant) ; `departureDate` + `departureTime` ; les deux | Conversions client, risque de bug de fuseau (Africa/Douala) | Énoncer la règle de conversion ou unifier |
| **A10** | Faible | `protocol/request-examples.json` | Aucun test ne lit ce fichier (`grep` : 0 occurrence hors du fichier) | Dérive silencieuse entre exemples et codec (8/8 valides aujourd’hui, vérifiés à la main) | Ajouter un test qui décode chaque exemple via `Files` |
| **A11** | Faible | `ProtocolTests.java` | Cas limites corrects mais non verrouillés : `tarifId` 65 car., `originCity` 81/vide/non-chaîne, `capacity` 501, `cursor` 81 sur les nouvelles actions | Régression possible sans détection | Ajouter ces rejets aux scénarios existants |
| **A12** | Info (hors A02, pour M2) | `docs/architecture/modele-donnees.md:86` | `places_dispo INTEGER NOT NULL DEFAULT 0` alors que `ADMIN_CREATE_DEPART` ne transporte que `capacity` ; le contrat ne dit pas que le handler doit initialiser `places_dispo = capacity` | Tout départ créé par l’admin naît avec 0 place ⇒ `NO_CAPACITY` systématique | Note explicite dans le contrat + règle d’initialisation côté B05/migration |

Points **sans anomalie**, vérifiés : les 11 fichiers annoncés ; l’absence de régression sur les
20 scénarios et les 6 étapes d’origine ; les 26 actions et les 13 codes d’erreur ; le refus strict
des champs non prévus ; l’autorité du `requestId` en enveloppe seule ; les exemples JSON ; le
comptage calculé des scénarios ; l’absence de modification de `mobile/`, `server/`, `database/`.

## 13. Ce qui n'a pas pu être vérifié ici

| Élément | Raison | Statut |
|---|---|---|
| Comportement réel de pagination et de reprise | Aucun serveur (`server/` = README) | **NON TESTABLE** |
| Vérification `tarif.depart_id = departureId`, `NOT_FOUND`, `NO_CAPACITY`, idempotence | Aucun handler métier | **NON TESTABLE** |
| Contrôle de rôle réel (`AGENCY_MANAGER` de *son* agence) | `AccessPolicy` n’est exercé que sur `canManageAgenciesAndRoles` | **NON TESTÉ** |
| PostgreSQL / migrations / seed | `database/` = README | **NOT RUN** |
| Android (affichage, conversion horaire) | Aucun SDK, hors périmètre | **NOT RUN** |
| PR, CI GitHub, revue de la PR | Aucune PR ouverte ; workflows non exécutés ici | **NON VÉRIFIABLE** |

## 14. Conditions de sortie avant ouverture de la PR

1. **Obligatoire** : A1 (reformuler la règle de pagination) et A2 (renommer le test trompeur).
2. **Obligatoire** : faire trancher la solution A ou B du §6 par le responsable métier et l’écrire
   dans `docs/16` + `contrat-mobile-backend.md`, sans choisir à sa place.
3. **Recommandé dans la même PR (documentaire)** : A3, A4, A6, A7.
4. **Recommandé avant B03/B04** : A5, A8, A9, A12.
5. **Suivi possible après la PR** : A10, A11.
6. Vérification finale : `python3 protocol/scripts/test.py` et `python3 scripts/verify_all.py`
   doivent rester à exit 0, avec 97 scénarios et 6 contrôles.

Aucune correction n’a été appliquée : ce rapport est une revue, pas un correctif.
