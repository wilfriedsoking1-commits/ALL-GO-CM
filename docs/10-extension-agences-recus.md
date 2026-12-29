# Extension du périmètre — agences, position et reçus
Décision utilisateur du 10 novembre 2026. Ce document remplace les exclusions de
l’ancien cahier concernant la recherche géographique, le reçu et le guidage.
Le paiement réel reste hors périmètre : réservation confirmée et paiement confirmé
sont deux états différents. Les maquettes ne constituent pas du code livré.

## Livraison minimale du mois
1. Choisir BUS, MOTO, AVION, TRAIN ; TAXI peut être conservé comme catégorie supplémentaire.
2. Rechercher une agence par ville/quartier, ou position autorisée au premier plan.
3. Trier les agences par distance à vol d’oiseau, explicitement indiquée. Ne pas afficher
   cette distance comme un temps ou une distance routière. Sans GPS : choix manuel.
4. Comparer les départs pour la même destination/date ; les prix d’agences différentes
   ne se comparent pas sans ce contexte. La proximité n’implique pas le prix minimum.
5. Réserver ; télécharger un reçu PDF et le partager via le sélecteur Android.
6. Ouvrir une application de cartographie externe vers les coordonnées de l’agence.
   L’affichage de tuiles et le calcul d’itinéraire internes ne sont pas requis au MVP.

## Données et autorisations
agencies : id, name, service, city, district, address, latitude, longitude, active.
agency_memberships : user_id, agency_id, rôle limité. Pour ce MVP, un responsable
est affecté à une seule agence ; multi-agences = évolution ultérieure.
offers.agency_id obligatoire. Chaque reçu relie réservation, propriétaire et agence.
Coordonnées : nombres finis, latitude -90..90, longitude -180..180 ; entrées validées.
Position voyageur non conservée dans les journaux ni l’historique par défaut, pas de
suivi en arrière-plan. Un responsable ne voit pas la position courante du voyageur.

## Complément du contrat JSON v1 — à implémenter avec M1/M2
| Action | Entrée | Résultat | Droit |
|---|---|---|---|
| SEARCH_AGENCIES | service, city ou lat/lon, cursor, limit | agences, nextCursor | Public, limité |
| GET_AGENCY | agencyId | coordonnées et détails publics | Public |
| SEARCH_OFFERS | agencyId optionnel + filtres v1 | offres avec agencyId | Public |
| GET_BOOKING_RECEIPT | bookingId | données structurées du reçu | Propriétaire / personnel autorisé |
| ADMIN_CREATE_AGENCY | données validées | agencyId | Administrateur global |
| ADMIN_UPDATE_AGENCY | agencyId + données | agence | Administrateur global |
| ADMIN_ASSIGN_MANAGER | userId, agencyId | affectation | Administrateur global |

> Les actions de ce tableau restent valides au codec, mais `SEARCH_OFFERS` appartient au
> modèle « offre » v1. Le MVP agences utilise `SEARCH_TRAJETS`, `SEARCH_DEPARTS`,
> `GET_DEPART` et `CREATE_BOOKING` v2 (chaîne trajet → départ → tarif), détaillés dans
> [le contrat JSON exécutable](16-contrat-json-executable.md).

Les données du reçu restent ≤1200 octets : Android construit le PDF localement.
Ne pas envoyer un PDF entier dans un datagramme ni inventer un protocole de fragments.
Le reçu contient référence, trajet, agence, passager autorisé, montant XAF, état de
réservation, état de paiement, date d’émission. Pas de jeton, mot de passe ni coordonnées GPS.
Avant partage, laisser l’utilisateur choisir l’application destinataire via Android ;
utiliser un URI FileProvider avec permission temporaire, pas un fichier public permanent.
La vérification d’authenticité se fait auprès du serveur avec session autorisée et
référence, pas en faisant confiance à un PDF ou à un code-barres décoratif.

## Frontière UDP
Les échanges métier de l’application vers notre serveur restent UDP. Les tuiles de
carte/services externes peuvent utiliser HTTPS et Maps son propre réseau : expliquer
cette frontière à l’enseignant avant d’affirmer que toute l’application utilise UDP.
Les coordonnées de l’agence suffisent pour lancer Maps ; ne pas y ajouter le nom du
voyageur ni sa référence de réservation. L’utilisateur déclenche cette ouverture.

## Tests à réaliser à l’intégration
Refus GPS → recherche manuelle ; aucune agence → état vide ; coordonnées invalides →
refus ; reçu d’un autre voyageur → refus ; responsable agence A lit réservation B →
refus ; partage annulé → aucun envoi ; reçu hors ligne → ne pas le déclarer actualisé ;
réservation annulée → le statut serveur prévaut sur un ancien PDF confirmé.
