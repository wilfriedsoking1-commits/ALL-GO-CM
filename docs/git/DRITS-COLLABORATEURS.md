# Droits collaborateurs GitHub — ALL GO CM
Version 2.0 — 18 novembre 2026.

## État actuel
Le dépôt est privé, appartenant au compte `wilfriedsoking1-commits`.
Avant que M1 et M2 ne puissent travailler, ils doivent être ajoutés comme
collaborateurs avec le rôle approprié.

## Procédure d'invitation (M3 exécute, avec autorisation du propriétaire)

### Étape 1 — Vérifier les comptes GitHub de M1 et M2
M3 doit connaître :
- Le nom d'utilisateur GitHub de M1
- Le nom d'utilisateur GitHub de M2

### Étape 2 — Ajouter comme collaborateurs
Sur GitHub :
```
https://github.com/wilfriedsoking1-commits/ALL-GO-CM/settings/collaborations
```
1. Champs "Add collaborators" : saisir le nom d'utilisateur de M1
2. Cliquer sur "Add"
3. Répéter pour M2
4. M1 et M2 reçoivent une invitation par email et dans GitHub Notifications

### Étape 3 — M1 et M2 acceptent l'invitation
Chacun doit accepter depuis :
```
https://github.com/notifications
```
ou directement :
```
https://github.com/wilfriedsoking1-commits/ALL-GO-CM/invitations
```

## Rôles à attribuer
| Membre | Rôle GitHub | Pouvoirs |
|---|---|---|
| Propriétaire (M3) | Owner | Tous les droits, y compris protections de branches |
| M1 | Write | Pousser sur ses branches feature, ouvrir PR, lire tout |
| M2 | Write | Pousser sur ses branches feature, ouvrir PR, lire tout |

**Note** : GitHub offre les rôles `Read`, `Write` et `Maintain`. Le rôle `Write`
suffit pour le développement. Le rôle `Maintain` (plus élevé) permet de gérer les
issues et les labels, mais pas les protections de branches.

## Protections de branches (si l'offre le permet)
Sur : `https://github.com/wilfriedsoking1-commits/ALL-GO-CM/settings/branches`

| Branche | Règle |
|---|---|
| `main` | Exiger PR + 1 approbation + CI verte + pas de force-push |
| `dev` | Exiger PR + 1 approbation + CI verte + pas de force-push |
| `feature/*` | Aucune protection (branches de travail personnelle) |

**Si l'offre gratuite ne permet pas les protections** : la règle d'équipe
(documentée dans `docs/git/REGLES-REVUE-FUSION.md`) prend le relais :
- Pas de push direct sur `dev` ou `main`
- Revue par un autre membre obligatoire
- CI verte obligatoire avant merge manuel

## Vérification après configuration
Chaque membre teste :
```powershell
# M1 teste
git clone https://github.com/wilfriedsoking1-commits/ALL-GO-CM.git
cd ALL-GO-CM
git push origin HEAD:refs/heads/test-m1-access
# Si succès, M1 a le rôle Write
git push origin --delete test-m1-access

# M2 teste de même
```
