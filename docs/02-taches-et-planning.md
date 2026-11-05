# Tâches et planning — quatre semaines
Départ proposé : 5 novembre 2026. Objectif interne : 2 décembre ; marge jusqu’au
5 décembre 2026. Confirmer la date officielle de remise sans changer le démarrage.
M1 = mobile ; M2 = serveur/BDD ; M3 = sécurité/coordination.

## Backlog détaillé
| ID | Responsable | Travail et livrable | Dépendance | Estimation |
|---|---|---|---|---|
| C01 | M3 | Dépôt, règles de contribution, issues, tableau Todo/In progress/Review/Done | — | 0,5 j |
| C02 | M3, validation M1/M2 | Figer contrat JSON et codes d’erreur | — | 0,5 j |
| M01 | M1 | Projet Android Java/XML qui compile, APK sur téléphone | — | 1 j |
| B01 | M2 | Projet serveur Java et commande de démarrage | — | 0,5 j |
| N01 | M3 | Adapter client UDP au contrat, délais et corrélation ; essai avec M1 | C02 | 1,5 j |
| S01 | M3 avec M2 | Essai DTLS Android/Java, validation certificat et essai certificat incorrect | M01,B01 | 2 j |
| M02 | M1 | Maquettes : connexion, recherche, résultats, détail, réservations, admin | C02 | 1 j |
| B02 | M2 | Migrations, contraintes, données fictives des cinq catégories | B01 | 1 j |
| B03 | M2 | Recherche paginée et détail des offres | B02,C02 | 1 j |
| M03 | M1 | Recherche/résultats/détail, états chargement/vide/erreur | M02,N01,B03 | 2 j |
| B04 | M2 | Inscription, hachage, sessions, rôles et déconnexion | B02,S01 | 2 j |
| M04 | M1 | Connexion/inscription et session en mémoire | M02,B04 | 1 j |
| B05 | M2 | Réservation transactionnelle, idempotence persistante, statut | B04 | 2 j |
| M05 | M1 | Réserver, vérifier résultat inconnu, historique et annuler | M03,M04,B05 | 2 j |
| B06 | M2 | Annulation idempotente et restitution de place | B05 | 1 j |
| B07 | M2 | Actions admin et garde de rôle | B04 | 1 j |
| M06 | M1 | Écran admin simple, erreurs et validation de formulaire | B07 | 1 j |
| S02 | M3 | Tests accès à autrui, rôle falsifié, sessions expirées, JSON et taille invalides | B04,B05 | 1,5 j |
| S03 | M3 avec M2 | Pertes, doublons, réordonnancement, concurrence dernière place | B05,B06 | 1,5 j |
| S04 | M3 | CI Java, revue des dépendances/secrets et procédure de lancement | B01 | 1 j |
| Q01 | Tous, pilotage M3 | Test APK+serveur réels, corrections, rapport et soutenance | Tous | 3 j |

Estimations en jours de travail effectifs, pas promesses de dates. Une tâche peut être
fractionnée en plusieurs PR ; une PR doit rester relisible. Si surcharge, retirer le
raffinement visuel et la modification d’offres avant de retirer les tests réseau.

## Jalons
| Période | M1 | M2 | M3 | Sortie vérifiable |
|---|---|---|---|---|
| S1 : 5–11 nov. | Android, écrans, client intégré | Serveur, BDD, recherche | Git, contrat, UDP, essai DTLS | Téléphone → serveur : PING puis recherche |
| S2 : 12–18 nov. | Connexion et réservation | Comptes, sessions, réservation | Revue droits, CI et tests réseau | Bus recherché et réservé de bout en bout |
| S3 : 19–25 nov. | Historique, annulation, admin | Annulation, admin, cinq modes | Doublons, concurrence, limites, sécurité | Toutes les fonctions obligatoires intégrées |
| S4 : 26 nov.–2 déc. | Corrections Android, APK | Corrections, installation | Réception, rapport, démonstration | Version v1.0 testée sur main |
| Marge : 3–5 déc. | Corrections bloquantes uniquement | Idem | Vérification livraison | Dépôt et livrables accessibles |

## Fonctionnement du groupe
Point quotidien de 10 minutes : fait, à faire, blocage. Aucun blocage silencieux > 24 h.
Une issue = responsable principal, objectif, critères de réception et dépendances.
Au plus une grosse tâche active par personne. Deux intégrations courtes par semaine
minimum ; ne pas attendre la dernière semaine pour connecter mobile et serveur.
M3 coordonne et peut bloquer une fusion justifiée ; chaque auteur reste responsable
techniquement de son code. La sécurité n’est pas déléguée entièrement à M3.
