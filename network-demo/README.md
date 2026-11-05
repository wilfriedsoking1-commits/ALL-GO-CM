# Première preuve UDP — sans dépendance
Java 17+ avec JDK (javac nécessaire). Démo isolée : PING/PONG texte, sans JSON,
sans comptes, sans chiffrement, sans fonctionnalité de réservation.

Depuis la racine, dans PowerShell :
```powershell
New-Item -ItemType Directory -Force network-demo/build
javac -d network-demo/build network-demo/src/UdpServer.java network-demo/src/UdpClient.java
java -cp network-demo/build UdpServer
```
Dans un autre terminal :
```powershell
java -cp network-demo/build UdpClient 127.0.0.1 50000
```
Attendu : PONG et le même UUID. Pour écouter sur le LAN, lancer explicitement :
```powershell
java -cp network-demo/build UdpServer 0.0.0.0 50000
```
Puis lancer le client depuis un autre PC en remplaçant 127.0.0.1 par l’IP LAN serveur.
Autoriser seulement UDP 50000 pour le réseau de test dans le pare-feu. Ctrl+C arrête
le serveur. Aucun mot de passe à envoyer à cette démo. La prochaine étape est de porter
ce client dans un ExecutorService Android, puis d’implémenter le contrat JSON.
Le serveur ne répond qu’à PING UUID, limite la taille et ne renvoie pas de contenu arbitraire.
