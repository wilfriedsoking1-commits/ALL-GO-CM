# Travailler ensemble
1. Prendre une issue et préciser les critères de réception.
2. Mettre à jour dev, puis créer feature/numero-description ou fix/numero-description.
3. Commits petits et compréhensibles : feat:, fix:, docs:, test:, ci:.
4. Tester localement et ouvrir une PR vers dev avec résultat des vérifications.
5. Un autre membre relit ; corriger les remarques ; CI verte avant fusion.
6. Supprimer la branche fusionnée. Les nouvelles branches repartent de dev à jour.
7. Version stabilisée : PR dev → main, test final puis tag v1.0.0.

```bash
git switch dev
git pull --ff-only origin dev
git switch -c feature/01-nom-tache
# modifier et tester
git add chemin-du-fichier
git commit -m "feat: description precise"
git push -u origin feature/01-nom-tache
```
Éviter git add . sans revue ; jamais de push --force sur les branches partagées.
M1 et M2 relisent aussi le travail de M3. Les modifications du protocole nécessitent
l’accord des consommateurs mobile et serveur et une mise à jour du contrat.
Pas de mot de passe, clé, .env, APK ni export de base personnelle dans Git.
Les APK de livraison vont dans une release ou le dossier de rendu prévu, pas dans le code.
