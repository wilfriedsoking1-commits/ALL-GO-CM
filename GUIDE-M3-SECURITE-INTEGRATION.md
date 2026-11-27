# Guide M3 — Sécurité, réseau et intégration ALL GO CM
Version 2.0 — 18 novembre 2026.

## Ton rôle
Tu es responsable de :
- La conservation et l'adaptation du socle UDP + DTLS + JSON
- Le contrat partagé entre mobile et serveur
- La sécurité des réservations (idempotence, anti-survente, droits)
- Les tests d'intégration réseau
- La CI et la revue des branches
- La coordination de l'équipe sur les aspects techniques
- La préparation de la démonstration finale

## Ce que tu fais SANS attendre M1 ou M2
| Tâche | Quand | Livrable |
|---|---|---|
| A02 : adapter JsonProtocol | Semaine 1 | `JsonProtocol.java` + 45 tests — **livré** |
| S01 : DTLS multi-pair (prépa) | Semaine 1-2 | `DtlsMultiServer.java` + 5 tests — **livré (transport)** ; dispatch métier = M2/B06 |
| S02 : tests intégration (prépa) | Semaine 2 | `scripts/udp_fault_proxy.py` + 6 auto-tests — **livré** ; scénarios métier après B04 |
| S03 : revue sécurité | En continu | Commentaires sur PRs |
| S04 : CI | Semaine 2-3 | `mvp-ci.yml` |
| I01-I04 : intégration | Semaine 4 | Parcours complet |
| D03-D04 : rapport final | Semaine 4 | Documentation |

## Ce que tu NE fais PAS
- Ne pas écrire l'UI Android (M1)
- Ne pas écrire les repositories PostgreSQL (M2)
- Ne pas remplacer le socle existant par un squelette
- Ne pas fusionner sans validation de l'équipe
- Ne pas simuler le paiement

## Contrats à surveiller
Chaque modification de `JsonProtocol` doit :
1. Avoir le consentement de M1 et M2
2. Être documentée dans `docs/integration/contrat-mobile-backend.md`
3. Avoir un test dans `protocol/src/test/`
4. Passer les tests existants (pas de régression)

## Le serveur multi-pair DTLS (S01)

La preuve actuelle (`acceptOnce`) est mono-client. Pour le MVP, il faut :

```java
// Pseudocode du serveur multi-pair
class DtlsMultiServer {
    final Map<InetSocketAddress, Channel> channels; // borné, max 32
    final int MAX_CHANNELS = 32;
    final Duration INACTIVITY_TIMEOUT = Duration.ofMinutes(10);

    void onDatagram(DatagramPacket pkt) {
        InetSocketAddress peer = pkt.getSocketAddress();
        Channel ch = channels.get(peer);
        if (ch == null) {
            if (channels.size() >= MAX_CHANNELS) return; // Refus silencieux
            ch = DtlsChannels.acceptOnce(socket, cert, key);
            channels.put(peer, ch);
        }
        ch.processIncoming(pkt.getData());
    }

    void onInactivity(Channel ch) {
        ch.close();
        channels.remove(ch.getPeer());
    }
}
```

Règles :
- Un canal par pair (adresse IP + port)
- Maximum 32 canaux simultanés
- Expiration après 10 min d'inactivité
- File sérialisée par canal (pas de course de lectures/écritures)
- Les cookies DTLS sont vérifiés **avant** l'allocation d'état

## Tests d'intégration (S02)

| Test | Outil | Ce qu'on vérifie |
|---|---|---|
| Perte 1re réponse CREATE_BOOKING | Proxy Python | Rejeu même UUID = 1 réservation |
| Doublon volontaire | Proxy Python | 2 paquets identiques = 1 réservation |
| 2 clients dernière place | Test Java concurrents | 1 succès + 1 NO_CAPACITY |
| Redémarrage serveur | Manuel | Résultat persistant (PostgreSQL) |
| Certificat incorrect | Test dtls/ | Refus du canal |

## Revue des PR (S03)
Avant de fusionner, vérifier :
- [ ] `python scripts/security_guard.py` passe
- [ ] Aucun mot de passe, jeton ou clé dans les logs
- [ ] Le contrat JSON est cohérent (si modification)
- [ ] Les tests de la tâche sont présents et passent
- [ ] Le merge de `dev` a été fait

## Préparation de la démo (D03)
Le script `scripts/demo_final.py` doit :
1. Lancer le serveur local
2. Initialiser la base avec le seed
3. Exécuter le parcours : PING → SEARCH → CREATE_BOOKING → GET_RECEIPT → CANCEL
4. Vérifier chaque étape
5. Afficher un rapport final (PASS/FAIL par étape)

## Références utiles
- `docs/03-protocole-udp.md` : contrat v1
- `docs/04-securite-et-tests.md` : matrice de réception
- `docs/09-integration-reseau-android.md` : règles Android
- `docs/12-authentification-et-sessions.md` : composants LoginService
- `docs/14-dtls-integration-et-validation.md` : limites DTLS
- `docs/16-contrat-json-executable.md` : détails du codec
