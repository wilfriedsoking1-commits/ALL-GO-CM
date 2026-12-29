# Validation DTLS sur Windows

Date : 10 novembre 2026  
Branche : `feature/udp-security`  
Commit testé : `dbaae98`

## Environnement et preuve

Exécution effectuée par Wilfried sur son PC Windows, depuis PowerShell, dans le dossier :

```text
C:\Users\Wilfried\Downloads\ALL-GO-CM-demarrage\all-go-cm
```

Les résultats ci-dessous sont consignés à partir des sorties de terminal transmises par l’utilisateur ; ils ne proviennent pas d’une prise de contrôle distante du PC.

## Tests automatiques

Commande :

```powershell
python dtls/scripts/test.py
```

Résultat : `ALL PASS: 12 DTLS scenarios`.

Scénarios validés : échange chiffré avec CA et DNS valides ; refus d’une mauvaise CA, d’un mauvais DNS, d’un certificat expiré ou pas encore valide et d’un usage serverAuth absent ; rejet d’un paquet altéré et du rejeu d’un enregistrement ; limites de taille ; corrélation et reprise ; refus du protocole clair sans repli ; fermeture annulant une réception.

## Démonstration client/serveur

Commande client :

```powershell
java -cp "dtls/build;dtls/.deps/*" cm.allgo.dtls.DtlsDemo client dtls/.lab
```

Sortie observée :

```text
PONG cd1f57b2-ad91-4be4-b192-980bda818e75
DTLS certificate chain and DNS identity validated
```

Résultat : échange DTLS local Java → Java réussi, avec validation de la chaîne du certificat et de l’identité DNS du serveur.

## Limites de cette validation

- Test effectué sur le même PC, en loopback ; aucune validation téléphone ou réseau distant n’est revendiquée.
- Démonstration mono-client ; JSON métier, sessions intégrées, PostgreSQL et réservation de bout en bout restent à vérifier.
- Le rejet du rejeu d’un enregistrement DTLS ne remplace pas l’idempotence transactionnelle des réservations.
- Aucun fichier privé de laboratoire, mot de passe de clé ou jeton de session n’est inclus dans ce rapport.
