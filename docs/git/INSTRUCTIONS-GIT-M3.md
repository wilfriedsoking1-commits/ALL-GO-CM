# Instructions Git — M3 (Sécurité, Réseau, Intégration)
Version 2.0 — 18 novembre 2026.

## Ta situation actuelle
Tu travailles déjà sur `feature/udp-security` avec 5 commits au-delà de `dev`.
Cette branche contient le socle complet : UDP transport borné, sessions, DTLS 1.2,
contrat JSON strict, tests d'assemblage, CI cross-platform, garde-fou secrets.

**Objectif immédiat** : faire fusionner `feature/udp-security` dans `dev` (PR brouillon
d'abord, puis PR finale après validation).

## Cycle de travail M3

### Phase A — Avant la fusion dans dev
```powershell
# Vérifier que tout est à jour
git checkout feature/udp-security
git fetch origin
git status

# Vérifier que les tests passent
python scripts/verify_all.py
python scripts/security_guard.py
```

### Phase B — Après la fusion du socle dans dev
```powershell
# Créer ta branche de protocole v2 (A02)
git checkout dev
git pull origin dev
git checkout -b feature/booking-protocol
git push -u origin feature/booking-protocol

# Créer ta branche d'intégration finale
git checkout dev
git pull origin dev
git checkout -b feature/integration-mvp
git push -u origin feature/integration-mvp
```

## Tâches et branches associées
| Tâche | Branche | Dépendance |
|---|---|---|
| A02 (contrat JSON v2) | `feature/booking-protocol` | A01 (migrations) |
| S01 (DTLS multi-pair) | `feature/udp-security` (extension) | B06 |
| S02 (tests intégration) | `feature/booking-protocol` | A02, B04 |
| S04 (CI) | `feature/integration-mvp` | M01 |
| I01-I04 (intégration) | `feature/integration-mvp` | M03, B01, B03, B04 |
| D03-D04 (rapport) | `feature/integration-mvp` | I04 |

## Ce que tu fais en tant que coordinateur

### Revue des PR
Avant chaque fusion, vérifier :
- [ ] Le contrat JSON est cohérent (si modification de `JsonProtocol`)
- [ ] `security_guard.py` passe
- [ ] Les tests de la tâche passent
- [ ] Aucun secret ni `.env` dans les fichiers modifiés
- [ ] `docs/integration/contrat-mobile-backend.md` est à jour

### Gestion des conflits inter-branches
Si M1 et M2 ont des conflits sur le contrat JSON :
1. Écrire un commentaire clair dans la PR qui pose le problème
2. Proposer la résolution dans `docs/integration/contrat-mobile-backend.md`
3. Demander à M1 et M2 de mettre à jour leur code
4. Relancer les tests

### Commit de coordination
Les commits de M3 sur `feature/udp-security` utilisent le préfixe :
```text
feat: [description du composant réseau ou sécurité]
docs: mise à jour [nom du document]
test: ajout de tests [nom des tests]
ci: modification du workflow [nom du job]
```

## Droits nécessaires sur GitHub
- **Write** sur le dépôt (tu es probablement déjà propriétaire ou admin)
- Pousser sur toutes les branches feature de M3
- Ouvrir et gérer les PR
- Inviter M1 et M2 comme collaborateurs
- Configurer les protections de branches (si l'offre le permet)

## À faire dès maintenant
```powershell
# 1. Vérifier que la branche est à jour
git checkout feature/udp-security
git fetch origin
git log --oneline -5

# 2. Vérifier que les tests passent
python scripts/verify_all.py

# 3. Ajouter les documents de restructuration (déjà faits en local)
git add docs/ CLAUDE.md GUIDE-M1-FRONTEND.md GUIDE-M2-BACKEND.md GUIDE-M3-SECURITE-INTEGRATION.md
git add .github/pull_request_template.md .github/ISSUE_TEMPLATE.md
git add docs/git/REGLES-REVUE-FUSION.md docs/git/INSTRUCTIONS-GIT-*.md
git status

# 4. Committer les documents
git commit -m "docs: add MVP restructure documents, CI plan, git guides and templates"

# 5. Pousser
git push origin feature/udp-security

# 6. Ouvrir la PR brouillon vers dev
gh pr create \
  --repo wilfriedsoking1-commits/ALL-GO-CM \
  --base dev \
  --head feature/udp-security \
  --draft \
  --title "M3: Network security socle + MVP restructure documents" \
  --body "Socle UDP + DTLS + JSON + tests + documentation de restructuration
Tâche : A02 (partie socle)
Cette PR contient le socle réseau/sécurité complet et les documents de restructuration MVP.
À fusionner avant que M1 et M2 commencent leur travail."
```

## Ce que tu ne fais PAS
- Ne pas merger la PR toi-même avant validation de M1 et M2
- Ne pas créer de branches pour M1 ou M2
- Ne pas simuler les tests d'intégration : attendre que M1 et M2 livrent leur partie
- Ne pas ajouter de dépendance à `common/` (JDK standard uniquement)
