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
Cette commande vérifie les dépendances verrouillées, exécute les 12 tests DTLS mono-client,
les 5 scénarios DTLS multi-pair, puis les 45 tests JSON et les 8 étapes d’intégration
sécurisée, soit 70 scénarios (12 + 5 + 45 + 8). Jackson Core est verrouillé dans
dependency.lock.json ; environ 0,6 Mo s’ajoute au cache DTLS existant. Les jars
téléchargés sont ignorés par Git.

`python scripts/verify_all.py` ajoute les 38 scénarios de `common/` (17 + 21), les
6 tests garde-fou et les 6 auto-tests du proxy de fautes UDP, soit 108 scénarios Java
au total. Les totaux sont désormais comptés à partir de la ligne
`ALL PASS: N …` de chaque suite : aucun total n’est écrit en dur, et une suite
lancée deux fois interrompt la commande au lieu de compter deux fois.

## Utiliser le codec
```java
UUID id = UUID.randomUUID();
byte[] request = JsonProtocol.request(id, JsonProtocol.Action.PING, null, Map.of());
byte[] reply = channel.exchange(id, request, JsonProtocol::matches);
JsonProtocol.Response response = JsonProtocol.decodeResponse(reply);
```
Le même id ET les mêmes octets doivent être réutilisés après une réponse perdue ;
le `requestId` d’idempotence est uniquement celui de l’enveloppe, aucun payload ne
le répète (`CREATE_BOOKING` n’accepte que `departureId` et `tarifId`).
Le matcher accepte aussi les réponses d’erreur valides : FORBIDDEN n’est pas un timeout.
`getBody()` d’une réponse réussie expose les données à valider selon l’action métier.
Le codec garantit la forme de l’enveloppe, pas le contenu métier de toutes les réponses.
Utiliser des vues texte normales et une validation d’affichage ; ce n’est pas un filtre HTML.

## Budget de page mesuré
Une ligne de recherche complète du contrat v2 pèse environ 396 octets : deux lignes
mesurent 897 octets, trois dépassent le plafond de 1200 octets. La page utile est donc
de 2 items (1033 octets avec un cursor de 80 caractères), et non de 10. Les tests
`ten full search rows can never fit one reply`, `two full search rows fit and a third
does not` et `three tariffs of one departure exceed the reply budget` verrouillent cette
mesure. Détail et tableau complet : [docs/16](../docs/16-contrat-json-executable.md).

Les résultats restent **plats** : un item par couple `(departureId, tarifId)`. Un départ
porteur de plusieurs tarifs **peut donc être réparti entre plusieurs pages** (4 tarifs =
deux pages de deux couples). Ce qui est exigé du serveur est un ordre total stable, un
curseur opaque reprenant au couple suivant, et l’absence de doublon comme de perte ; le
client regroupe par `departureId`. `GET_DEPART` reste la vue atomique d’un départ.

Le test `four tariffs split at pair boundaries keep every pair in order` vérifie
seulement que la **représentation** supporte ce découpage sans perte ni doublon : il ne
teste ni serveur ni curseur, qui n’existent pas encore. Le test
`documented request examples decode with the real codec` décode chaque exemple de
`request-examples.json` avec le codec réel, pour éviter une dérive silencieuse.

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
