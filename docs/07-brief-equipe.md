# Brief pour la première réunion
ALL GO CM est une application Android Java. Le téléphone parle en UDP à notre serveur
Java ; seul le serveur parle à PostgreSQL. Nous faisons un prototype académique avec
des offres fictives taxi, moto, bus, train et avion, sans paiement ni GPS réel.

M1 construit l’application mobile. M2 construit le serveur et la base. M3 coordonne,
prépare le réseau côté client, la sécurité, la CI et les tests transversaux. Chacun
reste responsable de la qualité et de la sécurité de son propre code.

Nous commençons par un échange téléphone–serveur puis une recherche de bus fonctionnelle.
Le format JSON est défini ensemble avant d’avancer séparément. UDP peut perdre ou
répéter les messages : le client réessaie avec le même identifiant et le serveur
empêche les doubles réservations. Les messages métier et les erreurs sont documentés.

Chaque tâche a une issue. On part de dev pour créer sa branche feature, on ouvre une
PR vers dev, un autre membre relit puis on fusionne avec les contrôles réussis.
main reçoit uniquement une version stabilisée depuis dev. Pas de code direct dans main.

Aujourd’hui : M1 crée le projet Android et un écran de connexion réseau ; M2 démarre
le serveur et prépare le schéma ; M3 publie le dépôt, ouvre les premières issues et
organise le test UDP. Premier résultat : un PONG reçu sur le téléphone avant d’élargir.
