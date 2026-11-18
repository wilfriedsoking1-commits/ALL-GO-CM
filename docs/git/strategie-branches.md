# Strategie Git et branches — ALL GO CM
Version 2.0 — 18 novembre 2026.

## Branches existantes
| Branche | Proprietaire | Etat |
|---|---|---|
| main | equipe | Version stable, livraison finale |
| dev | equipe | Integregation continue |
| feature/udp-security | M3 | Socle reseau/securite (5 commits au-delà de dev) |

## Branches a creer (semaine 1)
| Branche | Proprietaire | Pointe de depart |
|---|---|---|
| feature/database-booking | M2 | dev |
| feature/android-mvp | M1 | dev |
| feature/backend-agencies | M2 | dev |
| feature/booking-protocol | M3 | dev |
| feature/integration-mvp | M3 | dev |

## Regles
1. **Ne jamais** committer directement sur main ou dev.
2. **Ne jamais** faire de force-push sur les branches partagees.
3. **Ne jamais** supprimer une branche existante sans validation de l'equipe.
4. Toute PR part de dev et cible dev (sauf la PR finale dev → main).
5. Les branches feature repartent de dev à jour (git merge dev dans la branche avant la PR).
6. Une tache = une ou plusieurs PR coherentes, pas 50 commits.

## Convention de commits
```text
feat: nouvelle fonctionnalite (ex: feat: add booking handler with idempotence)
fix: correction de bug (ex: fix: prevent double seat decrement on concurrent bookings)
docs: mise a jour documentation
test: ajout/modification de tests
ci: modification des workflows GitHub Actions
refactor: restructuration sans changement de comportement
chore: tache de maintenance (deps, config)
```

## Convention de PR
- Titre : `<type>: <description courte>` (ex: `feat: implement agency search handler`)
- Corps : description, tache liee (ID du backlog), tests executes, captures si pertinent
- Template : `.github/pull_request_template.md`
- Pas de PR brouillon sans raison (ex: attendre une dependance)

## Politique de revue
- Au moins 1 autre membre relit avant fusion
- M3 relit les PR de M1/M2 (securite, protocole, tests)
- M1 et M2 relisent les PR de M3 (contrat, transport)
- La revue est une discussion, pas un blocage : M3 peut justifier un refus

## Crites de validation avant fusion
- [ ] CI verte
- [ ] `security_guard.py` passe
- [ ] Tests de la tache passes localement
- [ ] Revue d'au moins un autre membre
- [ ] Aucun secret ni `.env` dans les fichiers modifies
- [ ] Contrat JSON coherent (si modification de `JsonProtocol`)

## Gestion des conflits
1. `git fetch origin`
2. `git merge origin/dev` dans sa branche
3. Resoudre les conflits (pas de rebase interactive sur les branches partagees)
4. Relancer les tests apres merge
5. Pousser la branche mergee

## Synchronisation avec dev
- Au moins 2x par semaine, merge de dev dans chaque branche active
- Avant de creer une PR, toujours merge de dev dans la branche
- Si conflit avec dev : discuter avec le proprietaire de la branche avant de resoudre

## Protections de branches
- Si l'offre GitHub le permet : exiger PR + 1 approbation + CI verte pour dev et main
- Si non disponible (offre gratuite) : regle d'equipe, verification manuelle des PR
- Pas de push direct sur main et dev (regle equipe, pas forcement bloquee)
