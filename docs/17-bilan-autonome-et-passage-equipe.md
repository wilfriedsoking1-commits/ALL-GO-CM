# Bilan de la partie autonome M3 et passage à l’équipe

## Réalisé sans attendre le frontend ou PostgreSQL
| Lot | Résultat |
|---|---|
| Transport et droits | UDP borné, reprises, annulation, isolation utilisateur/agence |
| Authentification préparée | Hachage, sessions, login, quotas, validation GPS |
| Canal chiffré | DTLS mono-client, certificat et identité DNS validés |
| Contrat de messages | Codec JSON strict, payloads de 26 actions (contrat v2 agences), réponses corrélées |
| Test d’assemblage | DTLS → JSON → login → session → accès autorisé/refusé → logout |
| Garde-fous Git | Contrôle des exclusions de secrets, clés et caches ; tests négatifs |
| Vérification reproductible | Une commande Python, CI Linux et Windows sur JDK 17 |
| Preuve utilisateur | Tests et démo DTLS réussis sur Windows, document 15 |
| Transport multi-pair | `DtlsMultiServer` borné (32 canaux, cookie avant état, expiration), 5 scénarios |
| Perte et doublons | Proxy de fautes déterministe, 6 auto-tests, scénarios T04-T09 prêts |
| Limites et évolutions | Guide `docs/integration/limites-et-evolutions.md` (D04) |

108 scénarios Java (38 socle + 12 DTLS + 5 DTLS multi-pair + 45 JSON + 8 intégration),
6 tests du garde-fou et 6 scénarios du proxy de fautes UDP.
Les totaux sont comptés depuis la ligne `ALL PASS: N …` de chaque suite par
`scripts/verify_all.py` ; aucune suite ne peut être comptée deux fois.
Les workflows peuvent réexécuter les mêmes scénarios ; ne pas compter ces répétitions
comme de nouveaux tests uniques. Le nombre seul ne prouve pas l’absence de vulnérabilité.

## Une commande sur ton PC
```powershell
python scripts/verify_all.py
```
Elle vérifie les fichiers Git, compile et teste le socle, DTLS et JSON/intégration.
La première exécution télécharge les jars officiels verrouillés ; les suivantes les réutilisent.
Aucune ouverture de port LAN, désactivation du pare-feu ou modification des paramètres
Windows n’est faite par cette commande. Les sockets de test sont locaux et éphémères.
Le garde-fou est une détection élémentaire de signatures et chemins sensibles ; il
ne remplace pas une vraie analyse de secrets ni une revue des changements.

## Ce qu’il reste avec M1
- Projet Android compilable, SDK/outils fixés, intégration des bibliothèques.
- Test téléphone → PC sous DTLS, certificat incorrect refusé, cycle de vie et reconnexion.
- Permissions GPS, choix manuel, reçu local/FileProvider, partage annulable et données privées.

## Ce qu’il reste avec M2
- Repository PostgreSQL branché au service de connexion et rôle construit depuis la BDD.
- Dispatch JSON, contrôles de session/droits sur chaque action et serveur multi-client borné.
- Réservation/annulation et résultat idempotent dans une transaction, test dernière place.
- Révocation cohérente des sessions lors des changements de rôle et désactivation.

## Travail M3 encore autonome mais non nécessaire pour cette livraison
Une analyse de dépendances approfondie et une revue externe peuvent enrichir ce socle,
mais ne remplacent pas l’intégration. Éviter d’ajouter d’autres fonctionnalités avant
que le parcours téléphone → serveur → réservation soit disponible.
Le 27 novembre 2026, les deux derniers blocs autonomes utiles ont été livrés : le
transport DTLS multi-pair (S01, côté transport) et le harnais de perte/doublons (S02/I03).
Le détail des tâches restantes et de leur propriétaire est dans
`docs/audits/rapport-finalisation-m3.md`.

## Décision d’intégration
La PR reste en brouillon vers dev. Faire relire code et contrat par les consommateurs,
résoudre les remarques, puis décider ensemble de la fusion. Aucun code dans main
avant la réception finale. Les protections de branches du dépôt privé n’étant pas
appliquées avec l’offre actuelle, cette discipline reste une règle de l’équipe.

## Définition de « sécurité terminée »
Application réelle testée : chaîne Android/DTLS/JSON/session/BDD, accès d’autrui refusé,
aucune double réservation, preuves de panne/reprise, contrôle des exports et permissions.
Le socle autonome ne permet pas à lui seul de déclarer l’application prête en production.
