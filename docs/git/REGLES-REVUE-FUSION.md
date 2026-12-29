# Règles de revue et de fusion — ALL GO CM
Version 2.0 — 18 novembre 2026.

## Règles fondamentales
1. **Jamais de commit direct sur `main` ou `dev`.**
2. **Jamais de force-push sur une branche partagée.**
3. **Une PR = une tâche ou une partie cohérente** du backlog.
4. **La CI doit être verte** avant toute fusion.
5. **Au moins un autre membre relit** avant fusion.
6. **Le merge de `dev`** dans la branche est obligatoire avant l'ouverture de la PR.

## Politique de revue

### Qui relit qui ?
| Auteur | Relecteur principal | Relecteur secondaire |
|---|---|---|
| M1 (mobile) | M3 (protocole, Android) | M2 (contrat JSON) |
| M2 (backend) | M3 (sécurité, transaction) | M1 (contrat, usage mobile) |
| M3 (sécurité/protocole) | M1 (usage) | M2 (usage serveur) |

### Ce que le relecteur vérifie
- Le contrat JSON est respecté (pas de champ inconnu, pas de type invalide)
- Les secrets ne sont pas exposés (`.env`, mots de passe, clés)
- Les tests de la tâche sont présents et passent
- La sémantique réseau est correcte (reprise, idempotence, erreurs)
- L'UI ne bloque pas (pas de thread UI pour le réseau, pas de crash)
- La BDD est correcte (transactions, `FOR UPDATE`, `PreparedStatement`)

## Critères de fusion (checklist)
Avant de fusionner, **tous** ces critères doivent être cochés :

- [ ] `git merge origin/dev` effectué dans la branche (pas de conflit résolu sans tests)
- [ ] CI GitHub Actions : tous les jobs verts
- [ ] `python scripts/security_guard.py` : PASS
- [ ] `python scripts/verify_all.py` : PASS (pour les modifications de `common/`, `protocol/`, `dtls/`)
- [ ] Les tests de la tâche passent localement
- [ ] Le relecteur principal a approuvé la PR
- [ ] Le contrat `docs/integration/contrat-mobile-backend.md` est à jour si le JSON a changé
- [ ] Aucun fichier `.env`, `.p12`, `*.key`, `build/` ou `.lab/` n'est ajouté
- [ ] Les logs ne contiennent ni token, ni mot de passe, ni datagramme complet

## Gestion des conflits
1. `git fetch origin`
2. `git merge origin/dev` dans la branche
3. Résoudre les conflits **sans perdre de tests**
4. Relancer les tests complets
5. Push la branche
6. Le relecteur relit les conflits résolus

## Rôles et responsabilités de fusion
- **M3** : peut bloquer une fusion si un critère de sécurité n'est pas respecté
- **M1** : valide que l'APK compile et que les tests UI passent
- **M2** : valide que les tests backend et les transactions passent
- **L'équipe** : la version finale (`dev` → `main`) nécessite l'aval des trois membres

## CI adaptée par module

| Module | Job CI | Déclencheur |
|---|---|---|
| `common/` | `network-security` (tests UDP + sécurité) | PR touchant common/ |
| `protocol/` | `security-preflight` (tests JSON + DTLS) | PR touchant protocol/ ou dtls/ |
| `dtls/` | `dtls` (12 scénarios DTLS) | PR touchant dtls/ |
| `server/` | `backend-ci` (tests JDBC + PostgreSQL testcontainers) | PR touchant server/ |
| `mobile/` | `mobile-ci` (gradle assembleDebug + tests Espresso) | PR touchant mobile/ |
| `database/` | `database-ci` (migrations + vérification seed) | PR touchant database/ |
| `scripts/` | `security-guard` (détection de secrets) | Toute PR |

Le workflow `mvp-ci.yml` est créé par la tâche S04 (M3). Les workflows existants
(`ci.yml`, `dtls.yml`, `network-security.yml`, `security-preflight.yml`) restent actifs.
