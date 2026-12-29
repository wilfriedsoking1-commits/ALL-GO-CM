# Sécurité et réception
## Menaces et mesures
| Risque | Mesure | Responsable réalisation | Vérification M3 |
|---|---|---|---|
| Écoute et falsification réseau | DTLS et validation certificat serveur ; aucun chiffrement inventé | M3 + M2, intégration M1 | Capture et mauvais certificat |
| Vol de mots de passe en base | Argon2id via bibliothèque maintenue, sel géré par la bibliothèque, coût mesuré | M2 | Aucun mot de passe clair, vérification login |
| Accès aux données d’autrui | Contrôle propriétaire et rôle dans chaque action serveur | M2 | Utilisateur A essaie réservation B |
| Injection SQL | Paramètres préparés, contraintes et validation serveur | M2 | Entrées contenant guillemets et SQL |
| Double réservation | Transaction, capacité atomique et idempotence persistante | M2 | Doublon et concurrence |
| Épuisement ressources | Taille, débit, files et caches bornés ; pas de thread illimité par paquet | M2 + M3 | Rafale bornée sur labo autorisé |
| Fuite Git/logs | .env ignoré, placeholders, logs expurgés, revue | Tous | Recherche de secrets avant PR |
| Erreur d’intégration | CI compilation/tests, revue avant fusion | M3 | PR de contrôle |

Les tests DTLS sont une condition de validation de la protection réseau ; ils ne
sont pas couverts par la démo PING. Ne pas publier un port UDP sur Internet pour ce TP.
Créer l’admin par script local contrôlé, jamais par paramètre du formulaire public.
Jeton en mémoire côté Android pour le MVP, effacé à la déconnexion ; aucune clé privée
serveur dans l’APK. Aucun compte ou mot de passe réel pour la démonstration.

## Matrice de réception
| Test | Résultat attendu |
|---|---|
| PING téléphone → PC | Réponse corrélée, interface réactive |
| Serveur éteint | Fin des tentatives et message réseau après délai borné |
| Réponse au mauvais requestId | Ignorée, délai initial respecté |
| Perdre la première réponse CREATE_BOOKING | Reprise même UUID, une seule réservation |
| Redémarrer le serveur puis rejouer CREATE_BOOKING | Même résultat, aucune place supplémentaire consommée |
| Deux clients réservent la dernière place | Un succès, un NO_CAPACITY, stock jamais négatif |
| Deux annulations de la même réservation | Une seule place restituée |
| A annule la réservation de B | Refus, aucune modification |
| Voyageur demande une action ADMIN | Refus même si l’interface est contournée |
| Session expirée ou inventée | UNAUTHENTICATED |
| JSON invalide / paquet > limite | Aucun crash ni traitement métier |
| Offre passée, désactivée ou inexistante | Réservation refusée |
| Recherche cinq catégories | Données fictives et absence de résultats correctement affichées |
| Certificat serveur incorrect | Connexion protégée refusée |
| Connexion légitime sous DTLS | Fonctionne et aucun identifiant lisible dans la capture |
| Installation depuis README sur autre PC | Serveur + base + APK utilisables |

Consigner : date, commit, environnement, procédure, attendu, observé et preuve.
Les scénarios perte/doublon doivent être reproduits via un harnais ou proxy de test
local ; ne pas attendre une panne Wi-Fi aléatoire. Le harnais est fourni :
`scripts/udp_fault_proxy.py` (`--drop-first-response`, `--duplicate-request N`,
`--duplicate-response`, `--delay-ms`), auto-testé par `scripts/test_udp_fault_proxy.py`.
Exemple : `python scripts/udp_fault_proxy.py --server 127.0.0.1:50000 --drop-first-response`
puis pointer le client sur le port affiché par le proxy. Les tests de charge restent limités
aux machines possédées ou explicitement autorisées.

## DevSecOps progressif
S1 : compilation et démo réseau dans CI ; S2 : tests métier, droits et dépendances ;
S3 : tests pertes/doublons/concurrence ; S4 : réception APK, versions et rapport.
La CI initiale ne compile pas Android : ajouter le job Gradle et les tests une fois
le projet mobile créé, en versionnant le wrapper et en fixant les outils compatibles.
