# Stratégie Git et branches — ALL GO CM

**Version 3.0 — 29 décembre 2026**
**Remplace :** la version 2.0 du 18 novembre 2026.

Ce document est un résumé opérationnel. La règle complète (rituels, Definition of Done,
procédure par tâche, consignes pour les IA) est dans **`docs/planning/rythme-equipe.md`**.

## Branches

| Branche | Propriétaire | Rôle | Qui pousse | Qui fusionne |
|---|---|---|---|---|
| `main` | équipe | Livraison finale, **gelée** | personne | M3 (PR finale `dev` → `main`, 3 validations) |
| `dev` | M3 | Intégration continue, reconstruite en Onde 3 | M3 | M3 (PR depuis `feature/integration-mvp`) |
| `feature/integration-mvp` | M3 | **Branche d'intégration unique** (base : backend de `main` + mobile réel + migration `006`) | M3 | M3 (PR depuis les branches `feature/*`) |
| `feature/android-mvp-v2` | M1 | Travail mobile | M1 | M3 |
| `feature/backend-agencies` | M2 | Correctifs serveur | M2 | M3 |
| `feature/database-booking` | M2 | Migrations et seed | M2 | M3 |
| `backend+database`, `feature/android-mvp`, `codex/...` | archives | Lecture seule | personne | – |

## Règles

1. Toute PR cible `feature/integration-mvp`. Aucune PR vers `main` ou `dev`, sauf la PR finale de M3.
2. Seul M3 fusionne. Aucun membre ne fusionne sa propre PR.
3. Une tâche = une branche = une PR (≤ 10 fichiers, ≤ 300 lignes hors tests et docs).
4. La branche doit contenir `origin/feature/integration-mvp` à jour avant la PR (`git merge`, jamais de `rebase`).
5. Jamais de commit direct sur `main`, `dev` ou `feature/integration-mvp`.
6. Jamais de force-push, `reset --hard` ou suppression de branche.
7. CI verte obligatoire ; `python scripts/security_guard.py` passe ; aucun secret ni `.env`.
8. Revue par M3 (ou M1/M2 pour une PR de M3) avant fusion.
9. Chaque fusion est inscrite dans `docs/planning/journal-integration.md` par M3.

## Convention de commits

```text
<type>(<scope>): <ID-tâche> <description courte>
```

Exemples : `feat(mobile): M1-S2 call SEARCH_AGENCIES and open Maps`,
`fix(server): M2-B03 refuse update of a booked departure`,
`test(server): M2-B07 seed freshness check on real clock`.

Types : `feat`, `fix`, `test`, `docs`, `refactor`, `chore`, `ci`.

## Voir aussi

- Rythme complet : `docs/planning/rythme-equipe.md`
- Cahier des charges : `docs/01-cahier-des-charges.md`
- Droits GitHub : `docs/git/DRITS-COLLABORATEURS.md`
