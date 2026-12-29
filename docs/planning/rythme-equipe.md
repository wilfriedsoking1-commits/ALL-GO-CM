# Rythme de l'équipe — ALL GO CM

**Version 3.0 — 29 décembre 2026**
**Remplace :** `docs/planning/PLAN-ACTION-IMMEDIAT.md` (v2) et `docs/git/strategie-branches.md` (v2).
**S'applique avec :** `docs/01-cahier-des-charges.md` (v3.0),
`docs/product/cadrage-mvp-agences-2026-12-29.md`,
`docs/product/etude-probleme-paiement-places-2026-12-29.md`.
**Suivi horodaté :** `docs/planning/journal-integration.md`.

---

## 1. Pourquoi ce rythme

L'audit du 29 décembre 2026 montre que le projet n'a pas échoué sur la technique. Il a
échoué sur l'intégration : chacun a poussé ses gros blocs sans point de rendez-vous, `dev`
a perdu le backend, `main` a reçu des PR directes sans revue, et rien n'a été assemblé.

Le rythme règle trois choses, et rien d'autre :

1. **Une seule branche d'intégration :** `feature/integration-mvp`. Seul M3 y fusionne.
2. **Un petit lot par jour ouvré :** une tâche = une branche = une PR.
3. **Une trace horodatée par étape :** commit daté, PR, revue, journal d'intégration.

---

## 2. Branches (état au 29 décembre 2026)

| Branche | Propriétaire | Rôle | Qui pousse | Qui fusionne |
|---|---|---|---|---|
| `main` | équipe | Livraison finale. **Gelée** jusqu'à la fin. | personne | M3, uniquement la PR finale `dev` → `main` |
| `dev` | équipe | Intégration continue. **Inutilisable** (backend supprimé). Reconstruite en Onde 3. | M3 uniquement | M3, via PR depuis `feature/integration-mvp` |
| `feature/integration-mvp` | M3 | **Branche d'intégration unique.** Base : `codex/pretest-readiness-20261212` (28e2187) + migration `006`. | M3 uniquement | M3, via PR des branches `feature/*` de M1 et M2 |
| `feature/android-mvp-v2` | M1 | Travail mobile. Créée **depuis** `feature/integration-mvp`. | M1 uniquement | M3 (PR vers `feature/integration-mvp`) |
| `feature/backend-agencies` | M2 | Correctifs serveur. Créée **depuis** `feature/integration-mvp`. | M2 uniquement | M3 (PR vers `feature/integration-mvp`) |
| `feature/database-booking` | M2 | Migrations et seed. Créée **depuis** `feature/integration-mvp`. | M2 uniquement | M3 (PR vers `feature/integration-mvp`) |
| `backend+database`, `feature/android-mvp`, `codex/...` | archives | Lecture seule. | personne | – |

**Interdits, sans exception :**

- Pousser directement sur `main`, `dev` ou `feature/integration-mvp`.
- Ouvrir une PR vers `main` ou `dev`. Toute PR cible `feature/integration-mvp`.
- Fusionner sa propre PR. **Seul M3 fusionne.**
- Force-push, `push --force`, `reset --hard`, suppression de branche, `rebase` sur une
  branche partagée.
- Réutiliser une ancienne branche (`backend+database`, `feature/android-mvp`) pour du
  nouveau travail : les conflits de l'historique supprimé empoisonneraient tout.

---

## 3. Calendrier : 1 jour de mise en place + 6 ondes de 2 jours ouvrés

Une **onde** = 2 jours ouvrés, terminée par un **point d'intégration** à 18h00
(Africa/Douala). Heures et dates sont des engagements d'équipe.

J0 = mardi 29/12/2026. J1 à J12 = jours ouvrés suivants (vendredi 1er janvier férié).

| Onde | Jours | Dates | M1 (mobile) | M2 (serveur / base) | M3 (intégration) |
|---|---|---|---|---|---|
| **0** | J0 | mar. 29/12 | Lit ce document et le cahier v3 | Lit ce document et le cahier v3 | Crée `feature/integration-mvp` + 006 ; publie cahier v3, rythme, journal ; crée les issues ; gèle `main` |
| **1** | J1–J2 | mer. 30/12 – jeu. 31/12 | Branche `feature/android-mvp-v2` ; build ; session/jeton ; config serveur ; clé de reprise stable | Sortie d'impasse (voir §9) ; PR-1 `REGISTER` ; PR-2 `updateDepart` | CI `mobile-ci` + `mvp-ci` ; cause du job Ubuntu rouge ; revue PR-1 et PR-2 |
| **2** | J3–J4 | lun. 04/01 – mar. 05/01 | Agences proches par le serveur + Google Maps ; détail agence ; tarifs `GET_DEPART` | PR-3 annulation départ passé ; PR-4 filtre départs passés + tests horloge réelle | Revue ; tests rejeu / perte / doublon ; journal |
| **3** | J5–J6 | mer. 06/01 – jeu. 07/01 | Historique et billet serveur ; reçu PDF ; reprise `GET_REQUEST_STATUS` | PR-5 manager unique ; PR-6 `ADMIN_UPDATE_AGENCY` ; PR-7 seed J+1..J+7, 4 agences Yaoundé | Reconstruit `dev` depuis l'intégration (PR, sans force-push) ; journal ; revue |
| **4** | J7–J8 | ven. 08/01 – lun. 11/01 | Admin minimale ; README mobile ; tests unitaires ; préparation DTLS | PR-8 contrainte/transaction manager (migration `007` si besoin) ; PR-9 tests concurrence + README serveur/base | Harnais perte / doublon / concurrence (I03) ; docs README, limites ; revue |
| **5** | J9–J10 | mar. 12/01 – mer. 13/01 | Client DTLS Android avec M3 ; certificat ; capture | Corrige les défauts remontés par l'intégration ; appui démo | DTLS Android (I02) ; capture Wireshark ; mauvais certificat refusé ; journal |
| **6** | J11–J12 | jeu. 14/01 – ven. 15/01 | APK final ; parcours complet sur téléphone réel | Rejoue migrations + seed + tests depuis zéro | PR finale `dev` → `main` (3 validations) ; tag `v1.0-mvp` ; démonstration ; rapport |

**Jalons bloquants (gate) :**

- Fin Onde 1 : M2 a quitté `backend+database` ; `feature/backend-agencies` existe et
  contient au moins une PR ouverte ; les CI mobile et MVP existent.
- Fin Onde 3 : `dev` reconstruite et contient backend + mobile réel + migration `006`.
- Fin Onde 4 : le seed produit des départs futurs à la date réelle ; 4 agences à Yaoundé.
- Fin Onde 5 : DTLS testé sur téléphone, ou limite écrite acceptée (décision C2).
- Fin Onde 6 : définition de « prêt pour la démonstration » (cahier §9) entièrement cochée.

---

## 4. Rituels horodatés (heure Africa/Douala)

| Heure | Qui | Quoi | Où |
|---|---|---|---|
| 08h30 | M1, M2 | Message de début : onde, ID de tâche, fichiers prévus, heure de push | Fil d'équipe (ou commentaire de la PR) |
| avant 17h00 | M1, M2 | Push de la branche + PR ouverte (brouillon accepté pendant 24h) | GitHub |
| 17h00–18h00 | M3 (ou M1/M2 pour une PR de M3) | Revue ; demande de correction précise | PR GitHub |
| 18h00, fin d'onde | M3 | Fusion des PR validées dans `feature/integration-mvp` ; entrée dans le journal | `docs/planning/journal-integration.md` |
| 18h30 | M1, M2 | Rapport de 3 lignes : Fait / Preuve / Blocage | Fil d'équipe |

- Une PR sans activité ni explication pendant 24 h est fermée par M3 avec un commentaire.
  Elle se rouvre avec un lot propre.
- **Pas de « je pousserai demain » sans PR.** Un travail non poussé n'existe pas pour
  l'équipe.
- M3 ne fusionne pas une PR qu'il n'a pas relue. M3 ne fusionne pas une PR dont la CI est
  rouge sans justification écrite dans la PR et acceptée.

---

## 5. Procédure Git obligatoire par tâche

Valable pour M1 et M2. Chaque commande est à exécuter dans l'ordre.

```bash
# 1. Vérifier son état. Si la branche courante n'est pas la sienne, STOP.
git status
git branch --show-current

# 2. Mettre à jour sans toucher au travail local
git fetch origin
git stash push -m "wip"        # seulement s'il y a des modifications non commitées
git merge origin/feature/integration-mvp
git stash pop                  # seulement si on a fait un stash

# 3. Travailler UNIQUEMENT dans sa branche et sur les fichiers de son périmètre (voir §8)
#    Petits commits, un par idée testable
git add <fichiers précis>      # jamais "git add -A" sans avoir lu git status
git commit -m "fix(server): B-03 refuse update of a booked departure"

# 4. Relancer les tests de la tâche AVANT de pousser
#    (commande indiquée dans la tâche ou dans le README du module)

# 5. Pousser sa branche
git push origin feature/backend-agencies   # ou feature/android-mvp-v2

# 6. Ouvrir la PR vers feature/integration-mvp (jamais main ni dev)
gh pr create --base feature/integration-mvp --head feature/backend-agencies \
  --title "fix(server): B-03 refuse update of a booked departure" \
  --body-file .github/pull_request_template.md

# 7. Se synchroniser chaque matin et avant toute nouvelle PR
git merge origin/feature/integration-mvp
```

**Si la branche est en retard et qu'une fusion est nécessaire :** `git merge
origin/feature/integration-mvp`, résoudre les conflits, relancer les tests, committer la
fusion, pousser. **Jamais** de `rebase` ni de force-push.

**Première création des branches (à faire une seule fois, après que M3 a publié
`feature/integration-mvp`) :**

```bash
# M1
git fetch origin
git checkout -b feature/android-mvp-v2 origin/feature/integration-mvp
git push -u origin feature/android-mvp-v2

# M2 (deux branches)
git fetch origin
git checkout -b feature/backend-agencies origin/feature/integration-mvp
git push -u origin feature/backend-agencies
git checkout -b feature/database-booking origin/feature/integration-mvp
git push -u origin feature/database-booking
```

---

## 6. Commits, PR, taille des lots

**Message de commit** (en anglais, présent, impératif) :

```text
<type>(<scope>): <ID-tâche> <description courte>
```

- `type` : `feat`, `fix`, `test`, `docs`, `refactor`, `chore`, `ci`.
- `scope` : `server`, `mobile`, `database`, `protocol`, `dtls`, `ci`, `docs`.
- `ID-tâche` : l'identifiant de la feuille de route (`M2-B03`, `M1-S2`, `M3-CI1`...).
- Exemples : `fix(server): M2-B03 refuse update of a booked departure`,
  `feat(mobile): M1-S3 call SEARCH_AGENCIES and open Maps`.

**PR :**

- Titre : même format que le commit principal.
- Corps : Tâche (ID), Ce qui change, Preuves de test (commandes + résultat), Captures si
  UI, Limites connues, cases de la Definition of Done cochées.
- **Taille :** 1 PR = 1 tâche, ≤ 10 fichiers, ≤ 300 lignes hors tests et docs. Au-delà, on
  découpe. Une PR fourre-tout est renvoyée sans revue.
- Une PR ne mélange jamais `mobile/` et `server/` (sauf demande écrite de M3).
- Aucun fichier généré (`build/`, `.gradle/`, `.env`, `.p12`, `*.key`, `.lab/`).

---

## 7. Definition of Done d'une PR (toutes cases obligatoires)

- [ ] La PR cible `feature/integration-mvp` et part de sa dernière version (`merge` fait).
- [ ] Elle traite **une seule** tâche de la feuille de route, avec son ID dans le titre.
- [ ] Les fichiers touchés sont dans le périmètre du propriétaire (§8).
- [ ] Un test couvre le changement (ou la preuve manuelle est décrite si l'UI ne se teste pas).
- [ ] Les commandes de test sont dans la PR, avec leur résultat recopié.
- [ ] La CI est verte (ou l'échec est expliqué et accepté par M3 dans la PR).
- [ ] `python scripts/security_guard.py` passe ; aucun secret, `.env`, clé ou jeton.
- [ ] La documentation liée est mise à jour (README du module, contrat JSON si besoin).
- [ ] La revue est approuvée par M3 (ou M1/M2 pour une PR de M3).
- [ ] La fusion est faite **par M3**, avec le message de fusion standard.

---

## 8. Périmètre de fichiers par membre

| Chemin | Propriétaire | Autre membre autorisé ? |
|---|---|---|
| `mobile/**` | M1 | Non, sauf demande écrite de M1 dans la PR |
| `server/**`, `database/**` | M2 | Non |
| `common/**`, `protocol/**`, `dtls/**`, `scripts/**`, `.github/**` | M3 | Non |
| `docs/integration/contrat-mobile-backend.md` | M3 | M1 et M2 proposent en commentaire de PR ; seul M3 modifie |
| `docs/01-cahier-des-charges.md`, `docs/planning/rythme-equipe.md`, `docs/planning/journal-integration.md` | M3 | Non |
| `mobile/README.md` | M1 | – |
| `server/README.md`, `database/README.md` | M2 | – |

Si une tâche oblige à sortir de son périmètre : **STOP**, écrire dans la PR
« BLOQUÉ — besoin de <fichier> par <membre> », attendre. Ne jamais modifier le fichier
d'un autre.

---

## 9. Sortie d'impasse de M2 (Onde 1, J1–J2)

M2 a livré le backend en deux commits massifs, directement fusionnés dans `main` via la
PR #10, sur une branche `backend+database` que le processus n'attendait pas. Résultat :
le backend est bon mais hors du flux ; `dev` ne le contient plus ; plusieurs règles
métier sont violées ; la traçabilité tâche → commit → test est absente. M2 ne peut plus
avancer sans casser davantage.

**Ce que M2 fait, dans l'ordre :**

1. **Ne touche plus à `main`, `dev` ni `backend+database`.** Ces branches sont gelées ou
   archivées. Elles ne servent plus de base de travail.
2. **Travaille uniquement sur `feature/backend-agencies`**, créée depuis
   `feature/integration-mvp` que M3 publie le 29/12 (commandes au §5).
3. **Découpe tout en tâches** de la feuille de route (`M2-B01` à `M2-B09`), une PR par
   tâche, une preuve de test par PR. Plus de commit massif.
4. **Répond à chaque demande de revue sous 24 h** (l'audit ne montre aucune revue de sa
   part, ni revue de ses PR).
5. **Ne refait pas ce qui est déjà dans l'intégration** : le backend y est déjà (issu de
   `main`). M2 ne recopie rien, il corrige.

La liste exacte des PR de sortie d'impasse, avec fichiers et preuves, est dans la
**feuille de route** remise à M1 et M2. Le journal d'intégration note chaque PR fusionnée.

---

## 10. Journal d'intégration (horodatage)

Fichier : `docs/planning/journal-integration.md`. **Seul M3 l'écrit**, à chaque point
d'intégration et à chaque fusion de PR.

Une entrée par fusion :

```text
| 2026-12-30 18:05 | Onde 1 | M2-B01 | PR #21 | commit abc1234 | backend-postgres PASS ; REGISTER rejeu test PASS | Fusionné |
```

Ce journal est la référence pour prouver qui a fait quoi, quand, avec quelle preuve. Un
travail absent du journal n'est pas réputé intégré.

---

## 11. Ce qui change pour chacun

- **M1** : ne pousse plus jamais directement sur `main` ni `dev` ; travaille sur
  `feature/android-mvp-v2` ; une PR par écran ou correctif ; ne fusionne plus ses PR ;
  fournit un test ou une preuve pour chaque PR.
- **M2** : sort de `backend+database` ; une PR par correctif ; chaque règle métier
  violée (R2, R3, R4, R5, R6, R7, R4 seed) est corrigée avec un test ; ne pousse plus
  de gros blocs.
- **M3** : ne fait plus de développement massif à côté ; publie la branche d'intégration,
  la CI, les issues ; relit chaque PR ; fusionne uniquement ce qui est vert et conforme ;
  tient le journal ; refuse toute PR hors rythme, y compris venant de lui-même.

---

## 12. Consignes à coller dans votre IA

### Pour M1

```text
Tu travailles sur le dépôt wilfriedsoking1-commits/ALL-GO-CM, branche feature/android-mvp-v2 uniquement.
Avant toute action : git status && git branch --show-current && git fetch origin.
Tu ne pousses QUE sur feature/android-mvp-v2. Jamais sur main, dev ou feature/integration-mvp.
Jamais de force-push, reset --hard, rebase ou suppression de branche.
Tu ne modifies QUE des fichiers sous mobile/ (sauf demande écrite dans la PR).
Une tâche = une branche = une PR vers feature/integration-mvp. Tu ne fusionnes jamais ta PR.
Commits en anglais : <type>(mobile): <ID> <description>. Un commit = une idée testable.
Livre une preuve pour chaque PR : commande de test ou parcours décrit.
Si un besoin sort de mobile/ ou du contrat JSON : STOP et écris BLOQUÉ dans la PR.
Lis docs/01-cahier-des-charges.md, docs/planning/rythme-equipe.md et la feuille de route avant de coder.
```

### Pour M2

```text
Tu travailles sur le dépôt wilfriedsoking1-commits/ALL-GO-CM, branche feature/backend-agencies uniquement
(ou feature/database-booking pour les migrations et le seed).
Avant toute action : git status && git branch --show-current && git fetch origin.
Tu ne pousses QUE sur ta branche. Jamais sur main, dev, feature/integration-mvp ni backend+database.
Jamais de force-push, reset --hard, rebase ou suppression de branche.
Tu ne modifies QUE des fichiers sous server/ et database/ (sauf demande écrite dans la PR).
Une tâche = une PR vers feature/integration-mvp. Tu ne fusionnes jamais ta PR.
Commits en anglais : <type>(server|database): <ID> <description>. Un commit = un correctif testé.
Chaque correction de règle métier vient avec un test qui échouait avant et passe après.
Si un besoin sort de server/ ou database/ : STOP et écris BLOQUÉ dans la PR.
Lis docs/01-cahier-des-charges.md, docs/planning/rythme-equipe.md et la feuille de route avant de coder.
```
