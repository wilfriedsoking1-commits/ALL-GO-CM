# Réception sécurité — ce qui est prêt et ce qui bloque une vraie utilisation

## Tests reproductibles déjà automatisés
38 scénarios : 17 transport/droits, 21 hachage/sessions/quotas/localisation/login.
Les horloges injectables permettent de tester l’expiration sans attendre 30 minutes.
Les tests de quotas concurrents prouvent qu’un compteur ne dépasse pas le quota.
Le vecteur PBKDF2 Unicode est calculé indépendamment avec Python hashlib puis vérifié
par Java ; il utilise un mot de passe public fictif qui ne correspond à aucun compte.
Les tests login utilisent des repositories mémoire, pas une vraie BDD.

## Répartition d’intégration
| Sujet | Responsable principal | Critère de réception restant |
|---|---|---|
| JSON et dispatch | M2 avec M3 | types/tailles/actions stricts, rejet des inconnus |
| Repository comptes | M2 | SQL paramétré, email unique normalisé, statut et rôles BDD |
| Authentification | M2 avec M3 | LoginService appelé depuis canal protégé, session et erreurs |
| Android | M1 avec M3 | workers, état réseau incertain, pas de secret en logs |
| DTLS | M3 avec M1/M2 | connexion Android/serveur, certificat erroné refusé, aucune donnée claire |
| Réservation | M2 avec M3 | mutation + résultat idempotent dans la même transaction |
| GPS | M1 avec M3 | permission au premier plan, choix manuel, aucune collecte inutile |
| Reçu | M1/M2 avec M3 | autorisation serveur avant export, partage via FileProvider |

## Scénarios finaux obligatoires sur l’application réelle
- Un utilisateur ne lit ni n’annule une réservation appartenant à autrui.
- Le responsable de A ne consulte pas les réservations/départs de B.
- Le rôle envoyé par le téléphone est ignoré et ne permet aucune élévation.
- Un compte désactivé et une session expirée sont refusés.
- Un ancien token est refusé après logout/changement de rôle, selon la frontière de transaction.
- La dernière place réservée simultanément ne produit qu’un succès.
- Rejouer après redémarrage le même UUID ne double pas la réservation.
- Timeout après création : vérifier l’état au lieu de créer une nouvelle demande.
- Le PDF ancien ne fait pas foi après annulation ; l’état serveur prévaut.
- Mauvais certificat, serveur usurpé, paquets altérés : refus du canal DTLS.
- GPS refusé : recherche manuelle ; partage annulé : aucun envoi.
- Limites de taille/débit/exécuteurs vérifiées sous une charge locale bornée.

## Critères de blocage
Pas de mots de passe, de jetons ou de données personnelles réelles sur UDP clair.
Ne pas appeler la tâche « sécurité terminée » avant DTLS, intégration serveur et tests
sur téléphone. Aucun accès Internet entrant ni port de base exposé pour accélérer.
Le rôle M3 peut avancer sur les bibliothèques ; une preuve Android demande un projet
mobile compilable et les versions SDK choisies par M1. Ces éléments ne sont pas encore
présents dans la branche examinée.
