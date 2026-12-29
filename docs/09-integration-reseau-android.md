# M3 — intégration réseau Android

## État livré
Transport UDP Java et règles d’accès testés sur loopback. Aucun écran Android n’est
encore présent dans dev au moment de cette livraison. Aucun test téléphone n’est revendiqué.
Les rôles v1 USER/ADMIN deviennent, dans l’extension proposée, TRAVELER/AGENCY_MANAGER/
PLATFORM_ADMIN ; le backend doit adopter une correspondance explicite avant intégration.

## Pour M1 (frontend)
1. Ajouter les sources `cm.allgo.network` comme bibliothèque/source partagé au projet
   Android sans copier les tests. Conserver une seule source canonique dans `common`.
2. Ajouter la permission INTERNET au manifeste. Vérifier les règles réseau local selon
   les versions Android/target SDK réellement utilisées. Aucun besoin de localisation
   pour un PING ; la demande de GPS appartient uniquement au parcours agences proches.
3. Créer un ExecutorService borné (par exemple deux workers) ; ne jamais appeler
   `exchange` depuis le thread UI. Désactiver le bouton pendant la demande pour éviter
   deux opérations, sans supposer que cela remplace l’idempotence serveur.
4. Instancier `UdpTransport` avec l’IP LAN du PC et 50000. Résoudre l’hôte sur le worker
   si un nom DNS est utilisé. 127.0.0.1 sur téléphone désigne le téléphone lui-même.
5. Construire le JSON une seule fois avec une bibliothèque JSON, UUID compris, puis
   encoder en UTF-8. Vérifier la taille en octets, pas le nombre de caractères.
6. Fournir un matcher JSON strict. Vérifier version et requestId ainsi que types des
   champs ; retourner false pour une réponse mal formée. Les erreurs métier valides
   (`ok:false`) doivent être acceptées puis affichées comme erreurs métier.
7. Publier le résultat sur le thread UI si l’écran est encore actif. Garder la demande
   et son UUID dans un ViewModel ; pour une réservation incertaine, persister la
   référence de reprise dans le stockage privé avant l’envoi (jamais le mot de passe).
8. Annuler le Future pour interrompre un appel ; le transport vérifie l’interruption
   au plus toutes les 100 ms entre réceptions. `close()` interrompt tous les appels
   de cette instance. Fermer l’exécuteur et le transport selon leur cycle de vie.

## Sémantique des erreurs
- UnknownOutcomeException : vérifier le statut avec son requestId, pas créer un nouvel UUID.
- IOException après un envoi, annulation ou fermeture de l’écran : le résultat peut
  également être inconnu ; une SocketException ne prouve pas un échec métier.
- L’utilisateur peut réessayer une recherche ; une mutation doit garder la même
  identité et le même contenu jusqu’à résolution. Ne pas exposer les jetons dans les logs.
- Le matcher est un composant de confiance borné ; un matcher qui bloque ou accepte
  tout invalide les garanties de délai/corrélation. Aucun callback réseau sur le thread UI.

## Pour M2 (backend)
La session serveur produit un Principal ; ne jamais construire ce Principal depuis
un role/userId/agencyId non vérifié fourni par le téléphone. Charger le propriétaire
et l’agence de la réservation depuis la base avant d’appeler AccessPolicy.
Appliquer `canReadBooking` aussi au reçu, aux détails et au partage/export.
Les actions admin globales utilisent `canManageAgenciesAndRoles` ; les départs et
réservations d’agence utilisent `canManageAgency`. Refuser par défaut.
La recherche de référence doit être limitée en débit : un identifiant lisible n’est
pas un secret d’authentification. Un PDF modifié ne doit jamais valider une réservation.

## Sécurité avant vrais comptes
Le hachage, les sessions et les quotas sont fournis dans common (voir document 12),
mais doivent être branchés sur le serveur. DTLS, certificat serveur validé, transactions
et idempotence en BDD restent à implémenter.
Ne pas activer de comptes réels ni publier ce serveur clair sur Internet.

## Validation téléphone restante
PC et téléphone sur LAN autorisé, IP saisie, port UDP limité au réseau de test,
PING, serveur indisponible, rotation écran, déconnexion/reconnexion, permission GPS
refusée sans bloquer la recherche manuelle. Ne pas désactiver le pare-feu du PC.

Références : https://developer.android.com/reference/java/net/DatagramSocket
et https://developer.android.com/develop/connectivity/network-ops/connecting
