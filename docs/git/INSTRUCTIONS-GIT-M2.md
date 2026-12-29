# Instructions Git — M2 (Backend et BDD)
Version 2.0 — 18 novembre 2026.

## Tes branches principales
- `feature/backend-agencies` : serveur métier Java (B01 à B07)
- Pour les migrations BDD seules : `feature/database-booking` (A01, A03)

Les deux partent de `dev` **après** que le socle M3 sera fusionné.

## Setup initial (une seule fois)
```powershell
git clone https://github.com/wilfriedsoking1-commits/ALL-GO-CM.git
cd ALL-GO-CM
git config user.name "M2 NOM"
git config user.email "m2@exemple.com"
git fetch origin
```

## Créer tes branches
```powershell
# Branche principale backend
git checkout dev
git pull origin dev
git checkout -b feature/backend-agencies
git push -u origin feature/backend-agencies

# Branche temporaire migrations BDD (A01/A03)
git checkout dev
git pull origin dev
git checkout -b feature/database-booking
git push -u origin feature/database-booking
```

## Cycle de travail quotidien
```powershell
git checkout feature/backend-agencies
git fetch origin
git merge origin/dev

# Travailler sur les handlers, repositories ou migrations
git add server/src/main/java/cm/allgo/server/handlers/BookingHandler.java
git commit -m "feat: implement atomic booking transaction with idempotence"
git add database/migrations/004_users.sql
git commit -m "feat: add users table with normalized email constraint"

git push origin feature/backend-agencies
```

## Convention de commits
```text
feat: nouvelle fonctionnalité
fix: correction de bug
docs: documentation
test: ajout de tests
refactor: restructuration
chore: maintenance
```
Exemples :
- `feat: add UserRepository with normalized email lookup`
- `feat: implement FOR UPDATE lock on departure for last-seat concurrency`
- `fix: prevent double seat decrement on concurrent booking cancellation`
- `test: add last-seat concurrency test with 2 threads`

## Ouvrir une PR
```powershell
gh pr create \
  --repo wilfriedsoking1-commits/ALL-GO-CM \
  --base dev \
  --head feature/backend-agencies \
  --title "B04: Atomic booking with idempotence and anti-overbooking" \
  --body "Tâche : B04
Ce que je livre : transaction atomique de réservation
Tests passés : LastSeatTest, IdempotenceTest
Limites : [liste]"
```

## Ce que tu ne fais PAS
- Ne pas committer directement sur `dev` ou `main`
- Ne pas exposer le SQL dans les réponses d'erreur (INTERNAL_ERROR générique uniquement)
- Ne pas ajouter de mot de passe PostgreSQL dans le code ou dans Git
- Ne pas supprimer `feature/database-booking` tant que A01/A03 ne sont pas fusionnées
- Ne pas merger les deux branches entre elles : chaque PR va vers `dev` séparément

## Droits nécessaires sur GitHub
- **Write** sur le dépôt (ajouté par M3 dans Settings → Collaborators)
- Pousser sur `feature/backend-agencies` et `feature/database-booking`
- Ouvrir des PR vers `dev`
- M2 **ne doit pas** pouvoir pousser sur `dev` ou `main`

## Erreurs courantes
| Erreur | Solution |
|---|---|
| `permission denied (publickey)` lors du push | Vérifier que M2 a le rôle Write ; ou utiliser l'HTTPS avec token |
| Conflit sur `database/migrations/` | `git merge origin/dev`, résoudre, relancer les tests SQL |
| La CI est rouge sur PostgreSQL | Vérifier que les migrations s'exécutent dans le bon ordre ; vérifier le seed |
| Test de concurrence échoue aléatoirement | Ajouter plus d'itérations ; vérifier que `FOR UPDATE` est bien présent |

## Droits PostgreSQL locaux (pas dans Git)
Chaque membre M2 crée sa base locale avec un mot de passe **personnel** :
```sql
CREATE USER allgocm_m2 WITH PASSWORD 'motdepasse-local-m2';
CREATE DATABASE allgocm_m2 OWNER allgocm_m2;
```
Ce mot de passe **ne doit jamais** apparaître dans un commit. Il va dans `.env` local
(déjà dans `.gitignore`) ou dans la configuration locale du serveur.
