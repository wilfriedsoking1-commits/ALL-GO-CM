# Créer et publier le dépôt
Le nom de compte fourni est wilfriedsking1-commits. Aucun dépôt distant n’est encore
créé par ce kit ; les commandes sont à exécuter depuis le dossier extrait all-go-cm.

## Option simple : navigateur et terminal VS Code
1. Ouvrir https://github.com/new avec le bon compte connecté.
2. Nom : all-go-cm ; visibilité privée pour démarrer. Ne pas cocher README, licence ou .gitignore,
   car ils sont fournis ici. Créer le dépôt vide.
3. Dans VS Code, ouvrir le dossier all-go-cm et son terminal PowerShell :
```powershell
git --version
git init -b main
git add .
git commit -m "chore: initial project charter and UDP demo"
git remote add origin https://github.com/wilfriedsking1-commits/all-go-cm.git
git push -u origin main
git switch -c dev
git push -u origin dev
```
Si git demande ton identité : configurer user.name et user.email avec tes propres
valeurs, éventuellement l’adresse noreply fournie par GitHub. Ne pas copier une identité inventée.
L’authentification se fait via le gestionnaire Git du navigateur ; jamais envoyer de
mot de passe ou token dans un chat. Si le dépôt existe déjà et contient des commits,
ne pas forcer le push : cloner le dépôt, copier les fichiers puis faire une PR.

## Réglages
- Settings → Collaborators : inviter les deux membres (à faire par le propriétaire).
- Settings → Branches / Rulesets : protéger main et dev si disponible pour votre offre.
- Exiger PR, une approbation, résolution des discussions et contrôle `udp-smoke`.
- Exécuter d’abord la CI pour rendre le nom du contrôle disponible dans GitHub.
- Pas de force-push ni suppression des branches principales.
- En dépôt privé, certaines protections dépendent de l’offre GitHub. Si indisponibles,
  conserver la règle d’équipe et vérifier manuellement les PR, sans prétendre à un blocage technique.
- Garder main comme branche de livraison ; chaque PR de fonctionnalité doit cibler dev.
- Créer les issues C01 à Q01 à partir du tableau du planning, avec les responsables.

## Vérification
```powershell
git remote -v
git branch -a
git status
```
L’URL attendue après création est https://github.com/wilfriedsking1-commits/all-go-cm ;
elle ne devient un dépôt réel qu’après la création réussie sur GitHub.
