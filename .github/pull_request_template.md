## Tâche
<!-- ID de la feuille de route, ex. : M1-S3, M2-B02, M3-CI1. Une seule tâche par PR. -->

## Ce qui change
<!--
- Ce que cette PR fait
- Fichiers touchés
- Module (mobile / server / database / protocol / dtls / scripts / docs)
-->

## Preuves de test
<!--
Commandes exécutées et résultat recopié, ex. :
- (cd mobile && ./gradlew assembleDebug) → BUILD SUCCESSFUL
- python3 server/scripts/test.py → ALL PASS (13 scénarios)
- cas ajouté : ... → PASS
-->

## Limites connues
<!-- Ce qui reste à faire, tests non couverts, points à arbitrer -->

## Definition of Done
- [ ] PR vers `feature/integration-mvp`, base `origin/feature/integration-mvp` fusionnée (`git merge`)
- [ ] une seule tâche, ID dans le titre
- [ ] fichiers limités à mon périmètre (voir `docs/planning/rythme-equipe.md` §8)
- [ ] test ajouté ou preuve décrite, commandes et résultats recopiés
- [ ] CI verte (lien du job) ou échec expliqué et accepté par M3
- [ ] `python scripts/security_guard.py` passe ; aucun secret, `.env`, clé ou jeton
- [ ] documentation liée mise à jour (README du module, contrat JSON si besoin)
- [ ] revue M3 approuvée (rempli par M3)
- [ ] fusionnée par M3 (rempli par M3)

## Cible
- [x] `feature/integration-mvp` (unique cible autorisée)
- [ ] `dev` — réservé à M3, après l'Onde 3
- [ ] `main` — réservé à M3, PR finale uniquement
