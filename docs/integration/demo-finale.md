# Démo finale — ALL GO CM MVP
Version 2.0 — 18 novembre 2026.

## Objectif
Démontrer en 10 minutes devant l'enseignant le parcours complet :
recherche → agence → départ → réservation → billet → annulation, sur DTLS,
téléphone à PC.

## Préparation
- [ ] Serveur démarré sur PC (port UDP 50000, DTLS)
- [ ] Base PostgreSQL initialisée avec le seed démo
- [ ] APK installé sur le téléphone
- [ ] Certificat DTLS CA embarqué dans l'APK
- [ ] IP du PC saisie dans l'application
- [ ] Compte voyageur + compte admin créés dans le seed

## Script de démo (10 minutes)

### Minute 0-1 : Présentation
- Montrer l'écran d'accueil avec le bandeau « Données de démonstration »
- Expliquer : recherche interurbaine, réservation, UDP+DTLS

### Minute 1-3 : Recherche
- Saisir Yaoundé (départ) et Douala (destination), date = demain
- Afficher les résultats : 3 agences, 4 départs
- Cliquer sur une agence : afficher les détails (distance si GPS)

### Minute 3-5 : Comparaison et réservation
- Comparer 2 départs : heure et prix
- Sélectionner le départ le moins cher
- Remplir le formulaire passager
- Confirmer la réservation
- Montrer la référence de billet (ex. ALLGO-7K3F9M)

### Minute 5-6 : Billet
- Consulter le billet : agence, trajet, heure, prix, état CONFIRMÉ
- Montrer le bouton « Télécharger le PDF » (pas de partage)

### Minute 6-7 : Historique
- « Mes réservations » : la réservation apparaît en tête
- Montrer l'état CONFIRMÉ

### Minute 7-8 : Annulation
- Annuler la réservation
- Montrer l'état CANCELLED
- Reconsulter le billet : l'état serveur indique CANCELLED (pas le PDF)

### Minute 8-9 : Sécurité
- Montrer une capture Wireshark : les identifiants ne sont pas lisibles
- Montrer un mauvais certificat : l'application refuse la connexion
- Montrer une retransmission : 1 seule réservation (pas de doublon)

### Minute 9-10 : Limites
- UDP : fiabilité bornée, reprise par UUID
- DTLS : mono-CA, pas de révocation en ligne
- Données : fictives, non affiliées aux opérateurs
- Pas de paiement réel

## Consignations obligatoires
- Date et commit du code testé
- Environnement (versions Android, PC, JDK, PostgreSQL)
- Procédure exacte
- Attendu et observé pour chaque étape
- Captures d'écran ou vidéos

## Limites à mentionner
- Le serveur est mono-instance (pas de haute disponibilité)
- Les données sont fictives et étiquetées comme telles
- La preuve DTLS est sur réseau local (LAN), pas sur Internet
- Le PDF du reçu est local ; il ne fait pas foi si le statut serveur a changé
