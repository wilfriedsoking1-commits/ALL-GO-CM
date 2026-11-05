# Vérification du kit — 5 novembre 2026
Exécuté avec OpenJDK 21 en lancement direct des fichiers source Java.
- Serveur Java démarré sur 127.0.0.1:50000.
- Test Python contre le vrai serveur Java : PONG corrélé, messages invalides ignorés,
  paquet trop grand ignoré, serveur toujours disponible : PASS.
- Client Java contre serveur Java : PONG et UUID correspondant : PASS.

Limites : compilation javac et workflow GitHub non exécutés ici (binaire javac absent).
Aucun test Android, DTLS, base ou réservation : ces composants restent à développer.
La démo ne remplace pas les tests métier de réception.
