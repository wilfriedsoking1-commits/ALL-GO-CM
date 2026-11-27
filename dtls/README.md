# Preuve DTLS Java — étape M3

DTLS 1.2 sur UDP, ECDHE-ECDSA et AES-128-GCM, bibliothèque Bouncy Castle.
Le client valide une CA de laboratoire, le chemin PKIX, les dates, l’usage serveur,
l’usage de signature et le nom DNS exact du SAN. Aucun trust-all, aucun retour à UDP clair.
Le serveur utilise le cookie HelloVerifyRequest lié à l’adresse/port avant d’allouer
l’état du handshake. Ce module est une preuve **mono-client**, pas le serveur métier.

## Tester sous Windows
Prérequis : JDK 17+ et Python 3 accessibles dans le terminal, accès Maven Central.
Depuis la racine du dépôt :
```powershell
python dtls/scripts/test.py
```
Cela télécharge environ 10 Mo de dépendances officielles la première fois, vérifie
leurs SHA-256 verrouillés, compile et exécute 12 scénarios DTLS mono-client puis
5 scénarios multi-pair. Les exécutions
suivantes réutilisent les jars locaux si leurs empreintes sont correctes.
Les certificats/clefs des tests sont générés en mémoire, jamais publiés.

## Démo chiffrée dans deux terminaux
Préparer une identité locale de démonstration (valable une heure) :
```powershell
python dtls/scripts/test.py --prepare-lab
```
Le répertoire privé `dtls/.lab` est ignoré par Git et n’est jamais écrasé automatiquement.
Il contient `server.p12`, `server-password.txt` et `ca.pem`.
Ne jamais partager les deux premiers. Sur Windows, conserver ce dossier sous ton
compte utilisateur avec ACL privées ; le script ne change pas les ACL Windows.
Sur POSIX, le dossier est créé en 700 et les deux fichiers privés en 600.
La CA privée n’est pas conservée. Pour renouveler les certificats, créer une nouvelle
identité locale après avoir écarté l’ancienne ; mettre à jour la CA publique des clients.

Terminal serveur :
```powershell
java -cp "dtls/build;dtls/.deps/*" cm.allgo.dtls.DtlsDemo server dtls/.lab
```
Dans le terminal client, dans la minute qui suit :
```powershell
java -cp "dtls/build;dtls/.deps/*" cm.allgo.dtls.DtlsDemo client dtls/.lab
```
Attendu : PONG UUID et confirmation de validation du certificat. Le serveur s’arrête
après cet échange mono-client. Pour refaire le test, le relancer.
Le port DTLS est 50001 ; la démo UDP claire existante reste distincte sur 50000.
Sur Linux, remplacer le séparateur de classpath `;` par `:`.

Pour le futur essai entre deux machines, le serveur peut écouter sur une IP LAN
explicitement fournie ; le client reçoit **seulement ca.pem** par une voie de confiance.
Les secrets serveur ne vont jamais sur Android. Le nom d’identité du labo `allgo.test`
est vérifié dans le certificat, même si l’adresse de transport est une IP locale.
Cette identité attendue est une configuration de confiance, pas une valeur renvoyée
par le serveur inconnu. Ne pas désactiver le pare-feu pour ce test.

## Multi-pair : préparation du serveur (S01)
`DtlsMultiServer` écoute **une seule** socket et maintient un canal DTLS par couple
(adresse IP, port) : 32 canaux simultanés, 8 handshakes en attente, cookie
`HelloVerifyRequest` vérifié **avant** toute allocation d’état, expiration d’inactivité
de 10 min par canal, file entrante bornée par pair et messages applicatifs de 1..1200
octets. `send(peer, bytes)` répond dans le canal chiffré ; aucun repli vers UDP clair.

```java
try (DatagramSocket socket = new DatagramSocket(50001);
     DtlsMultiServer server = DtlsMultiServer.open(socket, certificate, privateKey, handler)) {
    // handler.onMessage(peer, message, server) tourne sur le thread du canal.
}
```

Ce module est le **transport** de S01 : le dispatch JSON, les sessions par canal, les
droits et l’idempotence transactionnelle restent à brancher par le serveur métier (B06).
Le handler s’exécute sur le thread du canal et ne doit pas bloquer ; une exception y
ferme ce pair uniquement.

## Tests prouvés
1. Échange chiffré et cookie, marqueur applicatif absent des datagrammes capturés.
2. Mauvaise CA refusée.
3. Mauvais nom DNS refusé.
4. Certificat expiré refusé.
5. Certificat pas encore valide refusé.
6. Usage serverAuth absent refusé.
7. Paquet chiffré altéré écarté ; un paquet valide suivant fonctionne.
8. Même enregistrement chiffré rejoué livré une seule fois.
9. Taille applicative bornée ; 1200 octets acceptés, 1201 refusés.
10. Reprise applicative identique et corrélation des réponses à travers DTLS.
11. Message UDP clair refusé sans repli.
12. Fermeture annulant une réception chiffrée en cours.

13. Deux pairs concurrents sur la même socket gardent des canaux et des réponses séparés.
14. Au-delà de la borne de canaux, un nouveau pair est refusé et comptabilisé.
15. Un canal inactif expire et libère son slot.
16. Un datagramme UDP clair n’atteint jamais le handler et n’ouvre aucun canal.
17. `send` refuse une taille hors 1..1200 octets et tout pair sans canal établi.

Le rejeu d’un **enregistrement DTLS** n’est pas la répétition d’une **requête métier** :
une reprise applicative est chiffrée dans un nouvel enregistrement et peut donc arriver
à nouveau au serveur. Il faut toujours une idempotence transactionnelle en BDD.
Le matcher JSON métier et les sessions applicatives restent à intégrer.

## Frontières et limites
- Trois tentatives applicatives 1/2/4 s ; handshake borné à 5 s après le cookie.
  La démo interactive attend jusqu’à 60 s le premier client ; les tests attendent 5 s.
- Un canal par pair, échanges sérialisés ; fermeture locale abrupte, close_notify
  de bonne volonté uniquement. Une fermeture n’est pas un LOGOUT applicatif.
- Le cookie réduit l’allocation prématurée ; ce n’est pas une protection DDoS complète.
- CA dédiée, certificats courts et révocation PKIX en ligne désactivée pour le labo
  isolé (aucun OCSP/CRL disponible). Prévoir rotation et révocation avant production.
- SAN DNS exact seulement : pas de wildcard ni de repli CN. Portée volontairement limitée.
- Le client n’est pas authentifié par certificat ; il doit ensuite se connecter dans
  le canal protégé avec LoginService et les sessions.
- Les adresses réseau et certificats publics ne sont pas cachés par le chiffrement.
- Compatibilité Android **non validée** ; voir document 14 avant toute intégration.

## Dépendances
`dependencies.lock.json` verrouille les versions et empreintes Maven : bctls 1.86.2,
bcprov/bcutil/bcpkix 1.86. bcpkix sert ici à générer les certificats de test, pas aux
requêtes mobiles. Les jars ne sont pas versionnés. Les mises à jour exigent de relire
les dépendances, vérifier leurs versions et rejouer les tests ; ne pas remplacer les
empreintes simplement pour contourner une erreur de vérification.
Licence Bouncy Castle : https://www.bouncycastle.org/licence.html
Sources API : https://www.bouncycastle.org/documentation/documentation-java/
