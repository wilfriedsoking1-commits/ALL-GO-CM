# Limites connues et évolutions — ALL GO CM

Version 1.0 — 27 novembre 2026. Document D04, périmètre M3.
Il décrit ce que le socle réseau/sécurité **ne garantit pas** et ce qu'il faudrait ajouter
ensuite. Il ne remplace pas `docs/14-dtls-integration-et-validation.md` (limites DTLS
détaillées) ni `docs/13-reception-securite.md` (critères de réception).

## 1. Limites du transport UDP

| Limite | Conséquence réelle | Mesure en place | Ce qu'il faudrait |
|---|---|---|---|
| Pas de fiabilité | Un datagramme perdu n'est jamais retransmis par le réseau | 3 envois applicatifs 1 s / 2 s / 4 s, même `requestId`, mêmes octets | Rien de plus au MVP ; au-delà, un transport à accusé applicatif |
| Pas d'ordre | Deux réponses peuvent arriver inversées | Corrélation stricte par `requestId`, réponses non corrélées ignorées | File d'attente par `requestId` si le client lance plusieurs mutations |
| Pas de déduplication réseau | Un doublon peut arriver au serveur | Idempotence persistante `(user_id, request_id)` **à implémenter par M2 (B04)** | Transaction + table `request_results` ; testé seulement en mémoire aujourd'hui |
| Taille bornée | 1200 octets applicatifs, page utile mesurée de 2 items | Codec strict, `RESPONSE_TOO_LARGE`, pagination par curseur opaque | Un transport TCP/TLS si les volumes grandissent |
| Pas de contrôle de congestion | Une rafale peut saturer le lien local | Bornes de canaux (32), handshakes (8), files (128), quotas de connexion | Limitation de débit par IP côté serveur |
| Pas de NAT traversal | Téléphone et PC doivent être sur le même LAN autorisé | Documentation d'intégration Android | Serveur public + relais, hors périmètre académique |
| Résultat inconnu | Après expiration, l'issue d'une mutation est indéterminée | `UnknownOutcomeException` + `GET_REQUEST_STATUS`, jamais « échec » affiché à tort | Idempotence BDD (B04) pour rendre la reprise sûre |
| UDP clair | Aucune confidentialité | Réservé à la démo `network-demo/` ; aucun identifiant réel | DTLS obligatoire pour tout échange authentifié |

Un paquet UDP forgé peut toujours saturer une bande passante : le socle réduit
l'amplification et l'allocation, il ne protège pas contre un déni de service volumétrique.

## 2. Limites DTLS

| Limite | État |
|---|---|
| Version | DTLS 1.2 uniquement, jamais de repli vers 1.0 ni vers UDP clair |
| Authentification du client | Aucune (pas de mTLS) : l'identité vient de `LoginService` **après** le canal |
| Révocation | Pas d'OCSP/CRL en ligne ; CA de laboratoire dédiée, certificats courts |
| Nom du serveur | SAN DNS exact `allgo.test`, ni wildcard ni repli sur le CN |
| Multi-pair | `DtlsMultiServer` fourni et testé (5 scénarios) : 32 canaux, 8 handshakes, expiration 10 min. Le **dispatch métier** reste à brancher par M2 (B06) |
| Renégociation | Refusée ; une session DTLS dure le temps du canal |
| Android | **Non validé** : aucune compilation ni test sur terminal à ce jour |
| Cookies | `HelloVerifyRequest` lié à l'adresse/port avant allocation d'état : réduit l'amplification, ne remplace pas un anti-DDoS |
| Fermeture | `close_notify` de bonne volonté ; une fermeture de canal n'est pas un `LOGOUT` applicatif |
| Métadonnées | Adresses IP, ports, tailles et horaires restent visibles sur le fil |

## 3. Limites de sécurité applicative

- Le codec JSON garantit la **forme** des messages, jamais les droits : `SessionStore` et
  `AccessPolicy` restent obligatoires sur chaque action privée.
- Aucun test n'a été exécuté contre PostgreSQL : atomicité, décrément de place et
  idempotence restent à prouver (B04). Les tests actuels de réservation sont **en mémoire**.
- Aucune session n'a été testée contre une base réelle, ni la révocation après changement
  de rôle (B05/B07).
- Le garde-fou `scripts/security_guard.py` est une détection élémentaire de signatures et
  de chemins sensibles. Ce n'est ni une analyse de secrets complète ni un audit.
- Aucun test de charge au-delà de la machine locale ; aucun test sur réseau Wi-Fi réel
  avec perte aléatoire (le proxy de fautes rend ces scénarios reproductibles à la place).
- Le reçu PDF sera généré côté Android : un PDF ancien ne fait pas foi, l'état serveur prime.

## 4. Ce que le harnais de fautes permet désormais de prouver

`scripts/udp_fault_proxy.py` supprime la première réponse, duplique une requête,
retarde une réponse ou duplique une réponse, sans jamais modifier les octets. Ses
6 auto-tests vérifient ces modes. Les scénarios T04-T09 de
`docs/integration/plan-tests.md` peuvent donc être rejoués sur le serveur métier dès
que B04 existe, sans dépendre d'une panne réseau aléatoire.

## 5. Évolutions hors périmètre MVP

1. **Paiement** : aucune intégration, aucun statut de paiement simulé comme réussi.
2. **QR code / billet officiel** : le reçu reste une donnée JSON rendue en PDF local.
3. **Suivi GPS temps réel** : la géolocalisation sert uniquement à trier les agences proches.
4. **Multi-instance / haute disponibilité** : serveur mono-instance, pas de réplication.
5. **DTLS 1.3, mTLS, révocation en ligne** : à réévaluer avant toute exposition Internet.
6. **Administration des tarifs** : non attribuée dans le backlog (SQL d'exploitation M2 ou
   action de protocole ultérieure) ; A02 n'ajoute aucune action de tarif.
7. **Pagination inter-agences pour `PLATFORM_ADMIN`** : `LIST_DEPARTS` exige `agencyId` ;
   la consultation globale reste à décider si le besoin apparaît.

## 6. Conditions pour parler de « sécurité terminée »

Aucune de ces conditions n'est remplie à ce jour : parcours Android → DTLS → JSON →
session → PostgreSQL → réservation testé sur terminal réel, accès d'autrui refusé,
aucune double réservation après perte et redémarrage, preuves de panne/reprise
consignées avec date, commit, environnement, attendu et observé.
Le socle autonome décrit dans `docs/17-bilan-autonome-et-passage-equipe.md` ne suffit
pas à déclarer l'application prête.
