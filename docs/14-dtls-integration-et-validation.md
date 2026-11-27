# DTLS — preuve obtenue et intégration restante

## Résultat
12 scénarios DTLS mono-client et 5 scénarios multi-pair réussis sur de vrais sockets UDP
loopback, plus une démonstration CLI serveur/client avec identité locale PKCS12.
Avec le socle (38), le codec (45) et l’assemblage sécurisé (8), le projet possède
108 scénarios Java automatisés, plus 6 contrôles du garde-fou et 6 scénarios du proxy
de fautes. Ce total ne prouve pas une application Android fonctionnelle ni un serveur
de réservation sécurisé de bout en bout.
Les certificats sont générés au moment du test ; aucun secret n’est dans le dépôt.

## Organisation
`dtls/` est séparé de `common/` pour ne pas ajouter silencieusement les dépendances de
chiffrement au code des autres membres. Le transport UDP clair reste utilisable pour
l’apprentissage PING ; aucun identifiant réel ne doit y passer.
DtlsChannels.connect renvoie un Channel après validation du serveur. Channel.exchange
conserve les octets et le UUID pendant les reprises ; le matcher reste responsable
du JSON, de la version et du schéma de réponse. Une erreur métier valide doit être
acceptée et traitée, pas relancée comme un timeout.

## M1 : essai Android à faire avant d’annoncer une compatibilité
- Partager le projet Android compilable et les versions minSdk/targetSdk/Gradle/JDK.
- Intégrer seulement les sources runtime nécessaires et dépendances BC validées,
  pas les tests, bcpkix de génération, PKCS12 serveur ni mot de passe de clé.
- Ne pas remplacer globalement le provider cryptographique Android. Le module utilise
  l’API lightweight BC pour DTLS et la validation PKIX Java ; vérifier sur le terminal
  que les classes et providers attendus sont réellement disponibles.
- Embarquer la CA publique de labo via une ressource contrôlée, avec l’identité DNS
  attendue ; jamais télécharger une CA d’un serveur non vérifié pour lui faire confiance.
- Appeler connect/exchange hors thread UI et fermer le canal à la fin de son cycle de
  vie. Conserver la sémantique « résultat inconnu » après mutation et erreur réseau.
- Vérifier certificat erroné, rotation écran, changement Wi-Fi et reprise d’application.
  Une reconnexion DTLS n’authentifie pas à elle seule l’utilisateur.
- La configuration réseau Android destinée à HTTPS ne valide pas automatiquement
  ce transport DTLS personnalisé : le vérificateur explicite reste nécessaire.

## M2 : serveur métier à brancher sur le transport multi-pair
La preuve `acceptOnce` connecte la socket à un seul client et ne doit jamais être
appelée dans une boucle avec un thread par datagramme.

Le **transport** multi-pair est fourni depuis le 27 novembre 2026
(`DtlsMultiServer`, 5 scénarios) ; il couvre les points 1 à 4 ci-dessous. Ce qui reste
à faire est le **métier**, et c’est la responsabilité de M2 (B06) :
1. ~~Réception/démultiplexage par pair avec contrôle global des tailles et débits.~~
   Fait : une socket, un canal par couple (adresse, port), 32 canaux, 8 handshakes.
2. ~~Cookie DTLS vérifié avant allocation d’état et avant traitement métier.~~
   Fait : `HelloVerifyRequest` lié à l’adresse/port avant tout état de handshake.
3. ~~Nombre maximal de handshakes/canaux, files bornées, expiration des canaux inactifs.~~
   Fait : bornes 32/8, file de 128 datagrammes par pair, expiration 10 min.
4. ~~Une file sérialisée par canal ; aucune course de lectures/écritures.~~
   Fait : lecture et écriture sérialisées par canal.
5. JSON validé puis sessions/rôles, SQL paramétré, idempotence dans les transactions.
   **Reste à faire (M2)** : le codec existe, le dispatch et la base n’existent pas.
6. Une réponse non amplifiante et générique aux entrées non authentifiées.
   **Reste à faire (M2)** : politique de réponse à définir dans le serveur métier.
L’identité du transport n’est pas un compte utilisateur : LoginService et AccessPolicy
restent obligatoires pour chaque action sensible après établissement du canal.

## Réception finale
Téléphone → DTLS → JSON → session → BDD → réservation → reçu. Tester le parcours
complet et la dernière place concurrente, pas seulement un PING chiffré.
Tester qu’un jeton et un mot de passe de démonstration ne sont pas visibles dans une
capture réelle du téléphone ; les tests proxy actuels ne remplacent pas cet essai.
Le serveur doit encore rejeter une requête dupliquée après redémarrage au niveau BDD.

## Hors preuve
DTLS 1.3, certificat client/mTLS, multi-instance, révocation en ligne, publication sur
Internet, JSON métier et intégration Android ne sont pas livrés par ce module.
Le choix DTLS 1.2 est explicite et ne revient jamais à une version plus ancienne.
Le chiffrement n’autorise ni la collecte GPS permanente ni l’accès aux reçus d’autrui.
