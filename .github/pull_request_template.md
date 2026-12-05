# PR — [titre descriptif court]

## Issue / Tâche liée
<!-- ID du backlog, ex : M01, B04, A02 -->

## Description des changements
<!--
- Ce que cette PR fait
- Fichiers touchés
- Modules affectés (mobile / server / database / common / protocol / dtls / scripts)
-->

## Vérifications réalisées
- [ ] Compilation réussie (`./gradlew assembleDebug` ou `javac --release 17`)
- [ ] Tests appropriés passés localement
- [ ] Contrat UDP/JSON mis à jour si nécessaire (docs/integration/contrat-mobile-backend.md)
- [ ] Aucun secret ajouté (mot de passe, clé, .env)
- [ ] Droits et entrées contrôlés côté serveur si concernés
- [ ] `python scripts/security_guard.py` passe
- [ ] Branche `dev` mergee dans cette branche avant ouverture

## Limites restantes / preuve du résultat
<!--
- Ce qui est encore à faire
- Tests non couverts
- Captures d'écran ou sorties de terminal pertinentes
-->

## Cible
- [ ] `dev` (défaut)
- [ ] `main` (livraison uniquement, après validation de `dev`)
