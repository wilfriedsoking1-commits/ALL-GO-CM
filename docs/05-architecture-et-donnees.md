# Architecture et modèle de données
## Modules
- mobile/ : Android Java/XML ; écrans → services → client UDP ; aucune requête SQL.
- server/ : transport → validation → authentification/autorisation → services → repositories.
- common/ : contrat et types Java partageables sans dépendance Android.
- database/ : migrations numérotées et données fictives reproductibles.
- network-demo/ : preuve PING séparée du futur protocole métier.

Préférer Java 17 pour le code partagé et serveur, sans API Java indisponible sur Android.
Figer JDK/Gradle/SDK Android compatibles lors de l’initialisation Android ; ne pas
supposer que la version Java du serveur détermine celle du plugin Android.

## Modèle logique à convertir en migrations par M2
| Table | Champs clés et contraintes |
|---|---|
| users | id PK, email UNIQUE normalisé, password_hash, display_name, role USER/ADMIN |
| offers | id PK, mode, operator, origin, destination, departure_at, price_xaf >=0, capacity >0, remaining_seats entre 0 et capacity, active |
| bookings | id PK, user_id FK, offer_id FK, status, price_xaf, departure_at, created_at |
| sessions | token_hash UNIQUE, user_id FK, expires_at ; jamais de jeton clair dans logs |
| request_results | user_id FK, request_id, request_hash, response_json, created_at ; UNIQUE(user_id,request_id) |

Réserver : vérifier session et offre ; obtenir le droit exclusif de traiter le couple
utilisateur/UUID via unicité transactionnelle ; diminuer remaining_seats avec condition
remaining_seats > 0 ; créer booking ; enregistrer le résultat ; commit. En cas de course
sur l’UUID, relire le résultat de la transaction gagnante. Si erreur, rollback complet.
Annuler : transition conditionnelle CONFIRMED → CANCELLED ; seule la transaction
qui effectue cette transition restitue une place. Toujours vérifier le propriétaire.
Dates, prix et capacité vérifiés côté serveur, jamais acceptés comme vérité du mobile.

## Développement Android
Créer une activité Java avec vues XML plutôt qu’un modèle Compose en Kotlin.
Ajouter INTERNET au manifeste et exécuter DatagramSocket dans un ExecutorService,
jamais sur le thread UI. Reporter les résultats sur le thread UI ; gérer rotation,
annulation et destruction des écrans. Pas de boucle de réception infinie dans une activité.
Sur téléphone, 127.0.0.1 désigne le téléphone : saisir l’IP LAN du PC serveur.
Autoriser seulement le port UDP choisi et le réseau de test dans le pare-feu ; ne pas
le désactiver. Attention à l’isolation Wi-Fi et aux permissions réseau local selon
le SDK/OS ciblés : vérifier sur les versions réellement utilisées.

## Sources techniques
- https://developer.android.com/reference/java/net/DatagramSocket
- https://developer.android.com/develop/connectivity/network-ops/connecting
Ces références ne valident pas à elles seules une bibliothèque DTLS ; l’essai
interopérable Android/serveur reste à réaliser avant J5.
