# Messages JSON stricts et preuve d’intégration

Le module fournit `cm.allgo.protocol.JsonProtocol` : Jackson Core streaming, aucune
instanciation automatique de classes depuis JSON. Le parseur vérifie les enveloppes,
les champs autorisés des requêtes, leurs types, limites, identifiants et coordonnées.
Le parseur ne donne jamais une autorisation. Un token syntaxiquement correct n’est
pas une session valide : SessionStore et AccessPolicy restent obligatoires.

## Tester
Depuis la racine avec Java 17 et Python :
```powershell
python protocol/scripts/test.py
```
Cette commande vérifie les dépendances verrouillées, exécute les 12 tests DTLS,
puis les 20 tests JSON et les 6 étapes d’intégration sécurisée. Jackson Core est
verrouillé dans dependency.lock.json ; environ 0,6 Mo s’ajoute au cache DTLS existant.
Les jars téléchargés sont ignorés par Git.

## Utiliser le codec
```java
UUID id = UUID.randomUUID();
byte[] request = JsonProtocol.request(id, JsonProtocol.Action.PING, null, Map.of());
byte[] reply = channel.exchange(id, request, JsonProtocol::matches);
JsonProtocol.Response response = JsonProtocol.decodeResponse(reply);
```
Le même id ET les mêmes octets doivent être réutilisés après une réponse perdue.
Le matcher accepte aussi les réponses d’erreur valides : FORBIDDEN n’est pas un timeout.
`getBody()` d’une réponse réussie expose les données à valider selon l’action métier.
Le codec garantit la forme de l’enveloppe, pas le contenu métier de toutes les réponses.
Utiliser des vues texte normales et une validation d’affichage ; ce n’est pas un filtre HTML.

## Portée du test sécurisé
SecureJsonFlowTests est un **handler de test en mémoire** : compte fictif, repository
fictif et réservation appartenant à autrui simulée par une référence fixe. Il démontre
que DTLS, JSON, LoginService, SessionStore et AccessPolicy fonctionnent ensemble,
mais n’est pas un serveur métier prêt à exposer et ne valide aucune transaction SQL.
Aucun écran Android ou code de réservation du collaborateur n’est modifié.

## Référence
Voir [contrat exécutable](../docs/16-contrat-json-executable.md), les exemples JSON et
https://github.com/FasterXML/jackson-core . Cette version a été figée depuis Maven
Central ; les mises à jour doivent être vérifiées et testées avec leurs empreintes.
