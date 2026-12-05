# Socle réseau et politiques d’accès

Code Java sans dépendance externe. Cible Java 17 ; aucune dépendance Android dans ce module.

- `network/UdpTransport` : appel bloquant, socket par requête, trois tentatives maximum,
  payload identique, réponse contrôlée par un adaptateur, limite 1200 octets, annulation.
- `security/AccessPolicy` : règles pures à appeler **côté serveur**, après validation de session.
- `src/test` : tests UDP réels sur loopback et droits entre voyageurs/agences.

## Tests
Depuis la racine, JDK 17 :
```powershell
powershell -ExecutionPolicy Bypass -File common/scripts/test.ps1
```
Le Bypass est limité à ce processus de test ; aucune stratégie système n’est modifiée.
Ou, sans changer de politique d’exécution, copier les commandes du script dans le terminal.
Linux / CI :
```bash
bash common/scripts/test.sh
```

## Ce qui reste à intégrer
Le transport reçoit des octets encodés et un `ResponseMatcher`. Il ne parse pas JSON.
Les tests utilisent des fixtures texte ; ce ne sont pas les messages métier.
Le frontend doit fournir un adaptateur JSON qui vérifie strictement `v == 1`, le UUID,
le booléen `ok`, puis `data` ou `error`, et rejette les messages invalides. Une erreur
métier valide est une réponse : ne pas la considérer comme une perte réseau.
Ne pas extraire les identifiants avec une expression régulière.

Voir [guide Android](../docs/09-integration-reseau-android.md) et
[contrat complémentaire](../docs/10-extension-agences-recus.md).

**Pas de DTLS, de JSON métier ni de persistance de réservation ici. Les sessions serveur sont fournies comme composants à intégrer.**
Le filtrage d’adresse ne prouve pas l’identité du serveur. La logique serveur doit
encore garantir l’idempotence transactionnelle : les retries ne suffisent pas.

## Composants serveur supplémentaires
PasswordHasher, SessionStore, LoginService, FixedWindowRateLimiter et LocationPolicy.
Voir [intégration authentification](../docs/12-authentification-et-sessions.md) et
[réception sécurité](../docs/13-reception-securite.md). Le JSON, DTLS, la BDD et les
écrans restent des intégrations distinctes. Les sessions existent dans ce module,
mais ne sont pas encore branchées sur un endpoint serveur.

La [preuve DTLS séparée](../dtls/README.md) fournit un canal chiffré expérimental ; elle ne modifie pas automatiquement UdpTransport.

Le [codec JSON séparé](../protocol/README.md) permet maintenant de fournir JsonProtocol::matches au transport ; aucune intégration automatique dans les écrans n’est revendiquée.
