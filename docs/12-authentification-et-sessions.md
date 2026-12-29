# Authentification et sessions — composants serveur

## Livré
- PasswordHasher : PBKDF2-HMAC-SHA256 via JCA, 600 000 itérations, sel aléatoire de
  16 octets, dérivé de 32 octets, comparaison MessageDigest.isEqual, format versionné.
- SessionStore : 32 octets aléatoires par jeton, expiration absolue de 30 minutes,
  empreintes SHA-256 seulement dans le store, révocation individuelle ou par utilisateur.
- FixedWindowRateLimiter : quota par fenêtre, horloge monotone, clés et mémoire bornées,
  synchronisation des appels concurrents. Un store plein refuse une nouvelle clé au
  lieu d’évincer une clé permettant de remettre son quota à zéro.
- LoginService : assemble vérification de mot de passe, compte activé, identité serveur,
  quotas et émission de session. Le repository reste à connecter à PostgreSQL.
- LocationPolicy : validation des coordonnées et distance à vol d’oiseau, sans stockage GPS.

## Choix du hachage
Le cahier initial proposait Argon2id via une dépendance dédiée. Ce lot fournit une
alternative PBKDF2 standard disponible dans le JDK, sans ajouter une bibliothèque native.
Ce n’est pas une certification FIPS ni une affirmation que PBKDF2 est préférable à
Argon2id. Avant vrais comptes, l’équipe doit figer le choix et mesurer le coût sur le PC.
Ne pas réduire silencieusement les itérations. Le format empêche un enregistrement
malformé de choisir un coût de calcul arbitraire. Si le format évolue, ajouter une
migration explicite et une réécriture après connexion réussie.
Politique actuelle : création 12..128 caractères ; espaces et Unicode conservés,
pas de trim du mot de passe. Utiliser un char[] et l’effacer côté appelant en finally.
Le choix définitif de longueur/blocage des mots de passe compromis reste à valider.

## Initialiser UNE FOIS au démarrage du serveur
```java
SessionStore sessions = new SessionStore();
LoginService login = new LoginService(accountRepository, sessions);
```
Ne pas créer ces objets à chaque paquet : cela réinitialiserait sessions et quotas.
Le repository recherche un email normalisé (trim + minuscules Locale.ROOT), avec la
même normalisation à l’inscription, contrainte UNIQUE et SQL paramétré. Il renvoie
le hash, le statut activé et un Principal construit depuis la BDD, jamais le JSON.
Les composants cm.allgo.security sont destinés au serveur ; ne pas embarquer
PasswordHasher, SessionStore ou LoginService dans l’APK.

## Ordre du traitement réseau
1. Filtre global très léger avant parsing ; limiter taille/datagrammes et exécuteurs.
2. Canal DTLS établi et serveur validé par le client avant tout identifiant sensible.
3. Validation stricte de l’enveloppe JSON et idempotence/reprise LOGIN par canal + UUID.
4. login.login(email, passwordChars, packet.getAddress()) sur worker borné.
5. SUCCESS → renvoyer token et expiresAt ; INVALID_CREDENTIALS → message générique
   identique pour compte inconnu, désactivé ou mauvais mot de passe.
6. RATE_LIMITED → pas de retry automatique en boucle ; TEMPORARILY_UNAVAILABLE →
   message temporaire. Une exception du repository devient une INTERNAL_ERROR générique
   côté protocole, sans stack trace ni SQL vers le client. Le permit est libéré.

Quotas actuels du LoginService : 60 essais/minute globalement, 10/source/minute,
5/compte/minute, deux traitements coûteux simultanés. Ils constituent un point de départ
à tester en groupe, pas une garantie anti-DDoS. Un quota par IP peut gêner plusieurs
étudiants derrière le même NAT ; conserver des réglages explicites lors de l’évolution.
Les fenêtres fixes peuvent autoriser une rafale autour d’une frontière : ne pas
présenter ce limiteur comme une régulation lisse ou une protection réseau complète.
Une IP UDP peut être usurpée ; le contrôle d’IP ne remplace pas DTLS.

## Requêtes authentifiées
```java
Optional<AccessPolicy.Principal> principal = sessions.find(sessionToken);
// Si absent : UNAUTHENTICATED.
// Charger ownerId et agencyId depuis la BDD pour bookingId.
// Si !AccessPolicy.canReadBooking(principal.get(), ownerId, agencyId) : FORBIDDEN.
```
Vérifier avant détails, PDF/reçu, listes et modification ; ne pas faire confiance au
propriétaire fourni dans le JSON. Changement de rôle/agence, désactivation, changement
de mot de passe : sessions.revokeUser(userId) AVANT le succès de l’action admin ; gérer
la cohérence avec la transaction backend et les requêtes concurrentes.
Une session déjà résolue par un autre worker peut finir son opération : les opérations
critiques doivent revalider état/droits dans la transaction. Ne pas promettre une
révocation rétroactive des opérations déjà en cours.
LOGOUT : sessions.revoke(token) ; répétition sans effet supplémentaire.
Le stockage est en mémoire et mono-serveur : redémarrage = déconnexion de tous.
Pour multi-instance/persistance, implémenter un store partagé avec les mêmes garanties.

## Ne jamais journaliser
Mot de passe, dérivé de mot de passe, token brut, contenu du reçu, position précise,
ou datagramme complet. Journaliser uniquement événement, résultat, UUID et référence
interne nécessaire avec accès restreint. Les objets Grant et Result masquent le jeton
dans toString, mais cela ne protège pas un appel explicite à getToken() dans un log.

## Sources
- https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html
- https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html
La primitive est fournie par Java ; aucun chiffrement maison n’est ajouté.
