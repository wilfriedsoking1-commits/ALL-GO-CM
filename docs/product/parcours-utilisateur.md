# Parcours utilisateur — MVP Agences
Version 2.0 — 18 novembre 2026.

## Écrans du MVP

```text
[Accueil]
  ├── [Recherche trajets]
  │     └── [Résultats de recherche]
  │           ├── [Détail agence]
  │           │     └── [Liste de départs]
  │           └── [Comparateur de prix]
  ├── [Mes réservations]
  │     └── [Détail billet]
  │           └── [Reçu PDF / Partage]
  ├── [Admin] (si rôle admin)
  │     ├── [Gérer agences]
  │     ├── [Gérer départs]
  │     └── [Voir réservations]
  └── [Paramètres / Déconnexion]
```

## Détail par écran

### 1. Accueil
**Affiche** :
- Champs de recherche (ville départ, ville destination, date)
- Bouton « Rechercher »
- Accès rapide : Mes réservations, Admin (si admin), Paramètres
- **Bandeau** : « Données de démonstration — non affilié aux opérateurs »

**Interactions** :
- Taper dans les champs de ville : autocomplétion (recherche `SEARCH_CITIES` si ajoutée au protocole,
  ou saisie libre)
- Appui sur « Rechercher » → transition vers `Résultats de recherche`

---

### 2. Résultats de recherche
**Entrées reçues** : ville départ, ville destination, date optionnelle.
**Appel API** : `SEARCH_TRAJETS` (publique ; un item par couple `départ/tarif`, à regrouper par `departureId` pour l'affichage par départ).

**Affiche** :
- Liste paginée des départs : agence, heure, catégorie, prix, places restantes
- Barre de tri : prix croissant / heure / agence
- État vide : « Aucun départ trouvé pour cette recherche »

**Interactions** :
- Tap sur un départ → `Détail agence`
- Pagination : bouton « Plus » ou scroll infini

---

### 3. Détail agence
**Appel API** : `GET_AGENCY` + `SEARCH_DEPARTS` (pour cette agence, ce trajet, cette date).

**Affiche** :
- Nom, ville, district, adresse, services proposés
- Distance (si GPS autorisé) : « À 2,4 km (à vol d'oiseau) »
- Bouton « Ouvrir dans Google Maps » (intent Android, aucune données de passager)
- Liste des départs disponibles pour cette agence

**Interactions** :
- Tap sur un départ → écran de réservation ou `Comparateur`

---

### 4. Comparateur de prix
**Affiche** :
- Tableau des départs identiques ou proches (même trajet, même date) :
  agence, heure, catégorie, prix XAF, places restantes
- Ligne gagnante (prix le plus bas, places suffisantes) surlignée

**Interactions** :
- Tap sur une ligne → `Réservation`

---

### 5. Réservation
**Appel API** : `CREATE_BOOKING` avec `departureId` + `tarifId` ; le `requestId` d'idempotence est celui de l'**enveloppe** (jamais un champ du payload), conservé jusqu'à la réponse.

**Affiche** :
- Récapitulatif : agence, trajet, heure, prix, catégorie
- Formulaire passager : nom (prérempli), téléphone (optionnel)
- État de paiement : « Non payé » (aucun paiement réel au MVP)
- Bouton « Confirmer la réservation »

**Interactions** :
- Confirmation → `Confirmation`
- Si `UnknownOutcomeException` : « Résultat inconnu — vérifiez le statut » + bouton « Vérifier le statut »

---

### 6. Confirmation
**Affiche** :
- Référence de réservation (ex. `ALLGO-7K3F9M`)
- État : CONFIRMÉ
- Détails : agence, trajet, heure, prix
- Boutons : « Voir le billet », « Mes réservations »

---

### 7. Mes réservations
**Appel API** : `LIST_MY_BOOKINGS`.

**Affiche** :
- Liste paginée, tri `created_at DESC`
- Carte par réservation : référence, trajet, heure, état (CONFIRMÉ / CANCELLED / DÉPARTÉ), prix

**Interactions** :
- Tap → `Détail billet`

---

### 8. Détail billet
**Appel API** : `GET_BOOKING_RECEIPT`.

**Affiche** :
- Référence, agence, trajet, date/heure, prix, état, état paiement
- Bouton « Télécharger le reçu PDF » (génération locale, FileProvider)
- Bouton « Partager » (sélecteur Android)
- Bouton « Annuler la réservation » (si CONFIRMÉ et avant le départ)

**Interactions** :
- Annulation → confirmation → `CANCELLED`
- Le statut affiché est **toujours** celui retourné par le serveur, jamais le contenu d'un PDF ancien

---

### 9. Écrans admin
**Conditions d'accès** : rôle `PLATFORM_ADMIN` ou `AGENCY_MANAGER` (pour son agence).

#### 9a. Gérer agences
**Appel API** : `ADMIN_CREATE_AGENCY`, `ADMIN_UPDATE_AGENCY`, `ADMIN_ASSIGN_MANAGER`.
**Affiche** : liste des agences, formulaire de création/édition.

#### 9b. Gérer départs
**Appel API** : `ADMIN_CREATE_DEPART`, `ADMIN_UPDATE_DEPART` (à ajouter au protocole v2),
`ADMIN_DISABLE_OFFER` (contrat v1).
**Affiche** : liste des départs, formulaire de création/édition.

#### 9c. Voir réservations
**Appel API** : `ADMIN_LIST_BOOKINGS`.
**Affiche** : liste paginée des réservations de l'agence (ou globales si admin global).

---

## Règles transversales

| Règle | Détail |
|---|---|
| Géolocalisation | Demandée uniquement à l'étape 3 (proximité) ; refus → repli manuel, pas de blocage |
| États chargement | Skeleton ou indicateur sur tous les appels réseau |
| États erreurs | Message d'erreur lisible, pas de stack trace, pas de code SQL |
| État inconnu | Après `UnknownOutcomeException` : « Vérifier le statut », jamais « Réservation échouée » |
| Pagination | `limit` ≤ 10, `cursor` nullable (null = dernière page) |
| Prix | Toujours en XAF, entier, jamais de décimale |
| Dates | Affichées en `Africa/Douala` à l'écran ; `UTC ISO 8601` dans les échanges |
| Données démo | Bandeau « Données de démonstration » sur tous les écrans de catalogue |
