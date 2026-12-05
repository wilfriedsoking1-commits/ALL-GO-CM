> Mise à jour du 10 novembre : voir [extension agences et reçus](10-extension-agences-recus.md). Les exclusions antérieures concernées sont remplacées par ce complément.

# Cahier des charges — ALL GO CM
Version 1.0 — 5 novembre 2026 — document initial à partager à l’équipe.

## 1. Contexte et objectif
Développer en un mois, à trois étudiants, une application mobile Android qui centralise
la recherche et la réservation d’offres de transport au Cameroun. Le projet démontre
explicitement le fonctionnement d’UDP, ses limites et les mécanismes ajoutés pour
obtenir un comportement applicatif fiable. Il ne prétend pas gérer les réseaux réels
ni être affilié aux opérateurs représentés.

## 2. Périmètre et utilisateurs
Voyageur : inscription, connexion, recherche, réservation, historique et annulation.
Administrateur : ajout/modification/désactivation des offres et consultation des réservations.
Pas de comptes chauffeur ou compagnie pour cette première version.
Les cinq catégories techniques sont TAXI, MOTO, BUS, TRAIN, AVION.
Taxi et moto : offres de démonstration avec origine/destination fixes, sans affectation
instantanée d’un chauffeur. Train, bus et avion : départs programmés.
Prix affichés en FCFA/XAF ; date et heure locales Africa/Douala à l’écran,
instants normalisés UTC dans les échanges et le stockage.

## 3. Exigences fonctionnelles
| ID | Exigence | Critère de réception |
|---|---|---|
| F01 | Inscription | Identifiant unique, entrées invalides rejetées, aucun rôle admin choisi par le client |
| F02 | Connexion et déconnexion | Session expirante, jeton invalide/expiré refusé |
| F03 | Recherche | Filtrer mode, origine, destination, date ; liste paginée et état vide |
| F04 | Détail | Référence, opérateur fictif, horaire, prix XAF, places restantes |
| F05 | Réservation | Une place par réservation, référence unique, propriétaire authentifié |
| F06 | Mes réservations | Chaque voyageur ne voit que ses réservations |
| F07 | Annulation | Avant départ ; restitue exactement une place ; répétition sans nouvel effet |
| F08 | Administration | Créer, modifier, désactiver une offre ; accès serveur réservé à ADMIN |
| F09 | Réseau | Délais, nouvelles tentatives bornées, réponses corrélées, erreur compréhensible |
| F10 | Reprise | Vérifier une réservation dont la réponse a été perdue |

Les réservations existantes conservent le prix et l’horaire validés à la création.
Une offre déjà réservée ne change plus de prix/horaire/capacité : la désactiver pour
les nouvelles ventes et créer une nouvelle offre. Pas de suppression des historiques.
Annuler deux fois une réservation retourne son état annulé sans augmenter à nouveau le stock.

## 4. Contraintes techniques et qualité
- Android natif, Java et interfaces XML. iOS hors périmètre.
- Serveur Java ; PostgreSQL ; dépendances et versions figées après essai de compilation en S1.
- UDP unicast pour les requêtes/réponses mobiles, format JSON UTF-8.
- DTLS : preuve de faisabilité Android/serveur avant J5 ; certificat serveur validé.
  En cas de blocage, documenter le problème avec l’enseignant. Un prototype UDP clair
  reste uniquement une démonstration isolée à données fictives, jamais une version sûre.
- Réseau hors thread UI ; ressources sockets et exécuteurs libérées.
- Pas d’accès réseau permanent en arrière-plan : requêtes pendant les écrans actifs.
- Datagrammes applicatifs ≤ 1200 octets ; pagination et taille réelle UTF-8 contrôlées.
- Requêtes SQL paramétrées ; mots de passe hachés par bibliothèque dédiée ; droits serveur.
- Secrets hors Git ; journaux sans mots de passe, jetons ni données sensibles.
- Objectif de test LAN : réponse courante en moins de 2 s sans perte ; mesure à consigner,
  pas une garantie Internet. Première tentative : 1 s ; puis 2 s ; puis 4 s.

## 5. Hors périmètre
Paiements et remboursements réels, GPS, dispatch de chauffeurs, notifications push,
connexion aux compagnies, publication Play Store, intégration iOS et service national.
Une confirmation de réservation du prototype n’est pas un titre de transport officiel.

## 6. Livrables et réception
Code sur GitHub ; APK installable ; serveur démarrable ; migrations et jeu fictif ;
README d’installation ; contrat UDP ; rapport de tests ; rapport sécurité ; démonstration.
La réception nécessite un téléphone parlant au serveur sur deux machines, les cinq
catégories consultables, réservation/annulation, refus d’accès non autorisé, et preuve
qu’une réponse perdue ou un doublon ne crée pas deux réservations.
DTLS ou sa limitation démontrée doit être explicitement présenté ; aucune revendication
« sécurisé » si les identifiants circulent en clair.

