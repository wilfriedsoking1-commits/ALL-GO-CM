# Instructions Git — M1 (Frontend Android)
Version 2.0 — 18 novembre 2026.

## Ta branche principale
`feature/android-mvp` — elle partira de `dev` **après** que le socle M3 (UDP + DTLS + JSON)
sera fusionné dans `dev`. Ne commence pas ce travail avant cette fusion.

## Setup initial (une seule fois)
```powershell
# Installer le clone sur ton PC
git clone https://github.com/wilfriedsoking1-commits/ALL-GO-CM.git
cd ALL-GO-CM

# Configurer ton identité Git
git config user.name "M1 NOM"
git config user.email "m1@exemple.com"

# Récupérer les branches distantes
git fetch origin
```

## Créer ta branche (après fusion du socle M3 dans dev)
```powershell
git checkout dev
git pull origin dev
git checkout -b feature/android-mvp
git push -u origin feature/android-mvp
```

## Cycle de travail quotidien
```powershell
# 1. Avant de commencer : synchroniser avec dev
git checkout feature/android-mvp
git fetch origin
git merge origin/dev

# 2. Travailler : commits réguliers et documentés
git add mobile/src/main/java/cm/allgo/ui/RechercheActivity.java
git commit -m "feat: add search screen with city picker and date input"

# 3. Pousser régulièrement
git push origin feature/android-mvp
```

## Convention de commits
```text
feat: nouvelle fonctionnalité (ex: "feat: add booking confirmation screen")
fix: correction de bug
docs: mise à jour documentation
test: ajout de tests
refactor: restructuration sans changement de comportement
chore: maintenance (déps, config)
```
**Toujours** en anglais, au présent, sans point final.

## Ouvrir une PR
```powershell
# Sur GitHub, clic sur "Compare & pull request"
# OU en ligne de commande :
gh pr create \
  --repo wilfriedsoking1-commits/ALL-GO-CM \
  --base dev \
  --head feature/android-mvp \
  --title "M01: Android project compilable with PING" \
  --body "Tâche : M01
Ce que je livre : [description]
Tests passés : [liste]
Limites : [liste]"
```

## Ce que tu ne fais PAS
- Ne pas committer directement sur `dev` ou `main`
- Ne pas faire de force-push sur ta branche
- Ne pas supprimer ta branche avant qu'elle soit fusionnée
- Ne pas merger `feature/android-mvp` dans `dev` toi-même : c'est après revue et CI verte
- Ne pas ajouter de `.env`, mot de passe ou clé dans les commits

## Droits nécessaires sur GitHub
- **Write** sur le dépôt `wilfriedsoking1-commits/ALL-GO-CM`
- M3 (propriétaire) doit t'ajouter comme collaborateur avec le rôle **Write** :
  `Settings → Collaborators → Add people → M1 username`
M1 doit pouvoir :
- Pousser sur sa branche `feature/android-mvp`
- Ouvrir des PR vers `dev`
- Lire les issues et les commentaires
- Voir les résultats de CI
M1 **ne doit pas** pouvoir :
- Pousser directement sur `dev` ou `main`
- Supprimer des branches ou des PR d'autres membres
- Changer les protections de branches

## Erreurs courantes
| Erreur | Cause | Solution |
|---|---|---|
| `rejected: non-fast-forward` | Quelqu'un a poussé sur ta branche | `git pull --rebase origin feature/android-mvp` |
| `permission denied` | Pas de droits Write | Demander à M3 de vérifier les collaborateur settings |
| Conflit à la fusion avec dev | Dev a évolué pendant que tu travaillais | `git merge origin/dev` et résoudre les conflits |
| La CI est rouge sur ta PR | Un test échoue | Lire les logs GitHub, corriger, repousser |
