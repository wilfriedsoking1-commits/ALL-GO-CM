#!/usr/bin/env python3
"""Create one GitHub issue per M1/M2/M3 task of the 29 December 2026 roadmap (M3-00).

Usage: GH_TOKEN=<token with issues:write> python3 scripts/create_mvp_issues.py
The token is never written to disk or printed. Existing issues with the same title are
skipped, so the script can be run again safely.
"""
from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.request

REPO = os.environ.get('GITHUB_REPOSITORY', 'wilfriedsoking1-commits/ALL-GO-CM')
API = f'https://api.github.com/repos/{REPO}/issues'
DOC = ('Feuille de route : docs/livrables/Feuille-de-route-equipe-ALL-GO-CM-2026-12-29.pdf — '
       'rythme : docs/planning/rythme-equipe.md — contrat : docs/integration/contrat-mobile-backend.md.')

TASKS = [
    ('M1-S1', 'M1', 'Onde 1 — J1 30/12', 'Jeton protégé et non sauvegardable',
     'session/SessionStore.java : jeton en mémoire ou chiffré (Keystore / EncryptedSharedPreferences). '
     'AndroidManifest.xml : allowBackup="false" et/ou exclusion de allgo_session dans backup_rules.xml et '
     'data_extraction_rules.xml. La déconnexion efface le jeton. Preuve : assembleDebug PASS + test décrit ; '
     'après déconnexion, le jeton est refusé par le serveur.'),
    ('M1-S2', 'M1', 'Onde 1 — J2 31/12', 'Configuration serveur et clé de reprise stable',
     'network/ServerConfig.java : supprimer l\'IP par défaut 172.20.10.3 ; adresse saisie ou lue dans une '
     'configuration explicite. booking/BookingRequestStore.java : la clé d\'idempotence ne contient que '
     'departureId + tarifId + identité du compte (jamais prix, places, libellés, horaires affichés). '
     'Preuve : test unitaire (changer prix/places ne change pas la clé) + assembleDebug PASS.'),
    ('M1-S3', 'M1', 'Onde 2 — J3 04/01', 'Agences proches depuis le serveur + Google Maps',
     'ApiClient : ajouter SEARCH_AGENCIES et GET_AGENCY. NearbyAgenciesActivity : remplacer DemoAgencies ; '
     'GPS → classement par distance à vol d\'oiseau (km) ; refus GPS → choix manuel du quartier ; bouton '
     '« Ouvrir dans Google Maps » vers le quartier (coordonnées de l\'agence) ; mention « agence fictive ». '
     'Preuve : 4 agences _DEMO à Yaoundé classées par distance ; Maps ouvre le quartier ; build PASS ; capture.'),
    ('M1-S4', 'M1', 'Onde 2 — J4 05/01', 'Détail agence, départs et tarifs',
     'GET_AGENCY + SEARCH_DEPARTS sur la fiche agence ; GET_DEPART pour les tarifs ; regrouper les items par '
     'departureId (tarifs répartis sur plusieurs pages) ; comparatif agence / heure / catégorie / prix XAF / places. '
     'Preuve : Yaoundé → Douala à J+1 : au moins 3 départs d\'agences différentes, tarifs comparables ; build PASS.'),
    ('M1-S5', 'M1', 'Onde 3 — J5 06/01', 'Historique et billet lus sur le serveur, reçu PDF',
     'Ajouter LIST_MY_BOOKINGS et GET_BOOKING_RECEIPT. MyBookingsActivity et TicketActivity lisent le serveur ; '
     'BookingHistoryStore n\'est plus la source de l\'historique ni du billet. PDF renommé « Reçu de réservation », '
     'généré depuis le reçu serveur, mention « Non payé — à régler à l\'agence », partage FileProvider. '
     'L\'état serveur prévaut (CANCELLED). Preuve : pré-réservation visible dans l\'historique serveur ; PDF conforme ; '
     'CANCELLED affiché après annulation ; build PASS.'),
    ('M1-S6', 'M1', 'Onde 3 — J6 07/01', 'Reprise après réponse perdue',
     'Écran « Vérifier le statut » branché sur GET_REQUEST_STATUS ; réutiliser le même requestId (clé stable M1-S2) ; '
     'jamais de nouvel UUID après une réponse perdue ; retirer DemoBookingService du parcours réel. '
     'Preuve : proxy de coupure (perte de la 1re réponse) : une seule réservation, l\'écran de reprise affiche le '
     'résultat stocké ; build PASS.'),
    ('M1-S7', 'M1', 'Onde 4 — J7–J8 08–11/01', 'Administration minimale et documentation mobile',
     'AdminActivity : ADMIN_LIST_BOOKINGS + ADMIN_CREATE_DEPART uniquement ; retirer l\'appel v1 ADMIN_DISABLE_OFFER ; '
     'accès selon le rôle renvoyé par le serveur. Mettre à jour mobile/README.md (Android Studio, build APK, '
     'installation, IP du serveur). Verser les tests unitaires dans la CI. Preuve : un manager ne voit pas les '
     'réservations d\'une autre agence ; départ créé visible dans la recherche ; CI mobile verte ; README suivi.'),
    ('M1-S8', 'M1', 'Onde 5 — J9–J10 12–13/01', 'Client DTLS Android (avec M3)',
     'Brancher le canal DTLS sur ApiClient : validation du certificat serveur, plus d\'échanges authentifiés en UDP clair. '
     'M3 fournit le transport et le test serveur ; M1 fournit l\'intégration Android. Preuve : recherche, pré-réservation '
     'et annulation depuis le téléphone en DTLS ; mauvais certificat refusé ; capture réseau sans jeton ni mot de passe ; build PASS.'),
    ('M1-S9', 'M1', 'Onde 6 — J11–J12 14–15/01', 'APK final et démonstration',
     'Geler le code mobile sauf correction bloquante validée par M3. Installer l\'APK sur le téléphone réel, dérouler le '
     'parcours complet, fournir les captures pour le rapport. Preuve : parcours §3 du cahier sans retouche manuelle de la base ; '
     'APK installable ; preuves consignées.'),
    ('M2-B01', 'M2', 'Onde 1 — J1 30/12', 'REGISTER : l\'empreinte inclut le mot de passe',
     'handlers/AuthHandler.java : ajouter le hash PBKDF2 du mot de passe (jamais le mot de passe en clair) dans l\'empreinte '
     'd\'idempotence ; refuser un rejeu dont le payload complet diffère. Test dans ServerIntegrationTests. Preuve : même '
     'requestId + même email/displayName + mot de passe différent → refus ou comportement décidé écrit ; même payload → même '
     'userId ; server/scripts/test.py PASS.'),
    ('M2-B02', 'M2', 'Onde 1 — J1–J2 30–31/12', 'Départ réservé non modifiable',
     'repositories/pg/PgDepartureRepository.java (updateDepart, et AdminHandler si besoin) : si au moins une réservation existe, '
     'refuser toute modification de date, heure ou capacité. La désactivation reste permise. Preuve : départ avec réservation → '
     'modification refusée ; départ sans réservation → modification acceptée ; suite PASS.'),
    ('M2-B03', 'M2', 'Onde 2 — J3 04/01', 'Annulation refusée après l\'heure de départ',
     'repositories/pg/PgBookingRepository.java (cancelBookingAtomic) : refuser si l\'heure de départ est passée, même si le statut '
     'est resté OPEN. Aucune place rendue dans ce cas. Preuve horloge réelle : départ passé resté OPEN → annulation refusée ; '
     'départ futur → annulation acceptée, une seule place rendue ; suite PASS.'),
    ('M2-B04', 'M2', 'Onde 2 — J3–J4 04–05/01', 'Aucun départ passé dans la recherche',
     'PgDepartureRepository (searchTrajets, searchDeparts) : exclure tout départ dont la date et l\'heure sont antérieures à '
     'l\'heure réelle, avec ou sans date dans la requête. Les tests ne doivent plus figer l\'horloge pour masquer un départ passé. '
     'Preuve : J-1 absent ; J+1 présent ; sans date, aucun départ passé ; test de fraîcheur du seed ; suite PASS.'),
    ('M2-B05', 'M2', 'Onde 3 — J5 06/01', 'Un seul manager par agence',
     'repositories/pg/PgUserRepository.java (assignAgencyManager) : dans une même transaction, révoquer l\'ancien manager '
     '(rôle, agency_id, lien manager_user_id), affecter le nouveau, garantir un seul manager et un seul agency_id par manager. '
     'Si AccessPolicy doit changer : le demander à M3 en commentaire. Preuve : réaffectation → l\'ancien manager reçoit FORBIDDEN '
     'sur son ancienne agence ; un seul manager actif ; suite PASS.'),
    ('M2-B06', 'M2', 'Onde 3 — J6 07/01', 'ADMIN_UPDATE_AGENCY réservé à l\'administrateur global',
     'handlers/AdminHandler.java (updateAgency) : n\'autoriser que PLATFORM_ADMIN ; un AGENCY_MANAGER reçoit FORBIDDEN, même sur '
     'sa propre agence. Preuve : manager → FORBIDDEN ; admin global → succès ; suite PASS.'),
    ('M2-B07', 'M2', 'Onde 3 — J5–J6 06–07/01', 'Seed futur et agences de Yaoundé',
     'database/seed/ : 4 agences à Yaoundé dans 4 quartiers réels distincts (Mvan, Nsam, Ndokoti, Bonamoussadi), 2 à Douala, '
     '1 à Bafoussam, 1 à Bamenda, 1 à Garoua ; départs J+1 à J+7 générés par un script relatif à la date du jour ; noms _DEMO ; '
     'idempotence conservée ; garder au moins un départ avec places_dispo = 1. Preuve : database/verify.sh 2 passes PASS ; à la '
     'date du jour, Yaoundé → Douala à J+1 renvoie au moins 3 agences différentes ; aucun départ OPEN passé.'),
    ('M2-B08', 'M2', 'Onde 4 — J7–J8 08–11/01', 'Migration 007 si nécessaire',
     'La migration 006_reservation_pending.sql est déjà dans l\'intégration : ne pas la renommer ni la réécrire. Ajouter '
     '007_<sujet>.sql seulement si une contrainte de base est nécessaire (unicité du manager). Sinon, acter par écrit dans la PR '
     'qu\'aucune migration n\'est requise. Preuve : migrations appliquées deux fois sans erreur ; database/verify.sh PASS ; décision '
     'écrite dans la PR.'),
    ('M2-B09', 'M2', 'Onde 4 — J7–J8 08–11/01', 'Tests complets et documentation serveur/base',
     'Rejouer et compléter : concurrence dernière place, rejeu après redémarrage, annulation idempotente, droits. Mettre à jour '
     'server/README.md et database/README.md : installation PostgreSQL, migrations dans l\'ordre, seed, démarrage du serveur, '
     'commandes de test. Preuve : server/scripts/test.py PASS (12 scénarios ou plus) ; README suivi sur une base vide : serveur '
     'démarré et PING répondu.'),
    ('M3-00', 'M3', 'Onde 0 — J0 29/12', 'Mise en place de l\'intégration',
     'Geler main ; créer feature/integration-mvp depuis origin/codex/pretest-readiness-20261212 + 006 ; tag v0.9-base-integration ; '
     'publier cahier v3, rythme v3, journal ; créer une issue par tâche ; annoncer le fil d\'équipe.'),
    ('M3-CI1', 'M3', 'Onde 1 — J1 30/12', 'CI mobile et CI MVP',
     '.github/workflows/mobile-ci.yml : assembleDebug + tests unitaires. mvp-ci.yml : garde-fou secrets, verify_all.py, '
     'migrations + seed, tests serveur PostgreSQL, flux UDP réels, build mobile. Preuve : workflows verts sur '
     'feature/integration-mvp.'),
    ('M3-CI2', 'M3', 'Onde 1 — J2 31/12', 'Job Ubuntu rouge security-preflight',
     'Trouver la cause du job security-preflight (ubuntu-latest) en échec sur 28e2187, relancer, corriger ou stabiliser. '
     'Consigner la cause.'),
    ('M3-R1', 'M3', 'Onde 1 → 6 — en continu', 'Revue continue des PR',
     'Relire chaque PR sous 24 h : périmètre, test, vocabulaire, règle métier, secret, taille. Fusionner seulement si la '
     'Definition of Done est cochée. Refuser toute PR hors rythme. Mettre le journal à jour à chaque fusion.'),
    ('M3-I1', 'M3', 'Onde 2 — J3–J4 04–05/01', 'Tests de rejeu, perte, doublon et cohérence du contrat',
     'Rejeu de CREATE_BOOKING après perte de la première réponse, doublon volontaire, CANCEL_BOOKING idempotent, 2 clients sur '
     'la dernière place. Vérifier la cohérence contrat JSON / serveur / mobile. Preuve : scripts/test_mvp_flows.py PASS ; '
     'docs/integration/contrat-mobile-backend.md à jour.'),
    ('M3-DEV1', 'M3', 'Onde 3 — J5–J6 06–07/01', 'Reconstruire dev',
     'Ouvrir la PR feature/integration-mvp → dev et la fusionner après CI verte. En cas de conflit, résoudre dans une branche '
     'dédiée puis PR ; jamais de force-push. Preuve : dev contient mobile/ server/ database/ common/ protocol/ dtls/ scripts/ '
     'docs/ ; CI verte sur dev.'),
    ('M3-H1', 'M3', 'Onde 4 — J7–J8 08–11/01', 'Harnais et documentation',
     'Harnais perte / doublon / concurrence sur la version intégrée (I03). Réécrire README.md racine et '
     'docs/integration/limites-et-evolutions.md pour décrire l\'état réel du 29/12. Preuve : README exact, démo reproductible ; '
     'tests I03 PASS.'),
    ('M3-DTLS', 'M3', 'Onde 5 — J9–J10 12–13/01', 'DTLS Android (avec M1)',
     'Fournir et vérifier le transport DTLS côté mobile ; mauvais certificat refusé ; capture réseau. Si le délai ne suffit pas : '
     'rédiger la limite acceptée par l\'enseignant (décision C2) et l\'inscrire dans le cadrage/rapport. Jamais « sécurisé » sans preuve.'),
    ('M3-DEMO', 'M3', 'Onde 6 — J11–J12 14–15/01', 'Démonstration et livraison',
     'Déroulé/script de démonstration, rapport final et limites (D03, D04). PR finale dev → main avec validation de M1, M2 et M3 '
     'et CI verte. Tag v1.0-mvp. Preuve : les 8 critères « prêt pour la démonstration » cochés sur un même commit ; PR finale tracée ; '
     'journal complet.'),
]


def call(method: str, url: str, token: str, body=None):
    data = None if body is None else json.dumps(body).encode('utf-8')
    req = urllib.request.Request(url, data=data, method=method, headers={
        'Accept': 'application/vnd.github+json',
        'Authorization': 'Bearer ' + token,
        'X-GitHub-Api-Version': '2022-11-28',
        'Content-Type': 'application/json',
        'User-Agent': 'allgo-m3-issue-script',
    })
    try:
        with urllib.request.urlopen(req, timeout=30) as response:
            return json.loads(response.read().decode('utf-8'))
    except urllib.error.HTTPError as error:
        message = error.read().decode('utf-8', errors='replace')[:300]
        raise RuntimeError(f'GitHub API {method} {url} -> HTTP {error.code}: {message}') from error


def main() -> int:
    token = os.environ.get('GH_TOKEN') or os.environ.get('GITHUB_TOKEN')
    if not token:
        print('GH_TOKEN is not set. Save a GitHub token with issues:write as a project secret, '
              'then run: GH_TOKEN=<token> python3 scripts/create_mvp_issues.py', file=sys.stderr)
        return 2
    existing = call('GET', API + '?state=all&per_page=100', token)
    titles = {issue['title'] for issue in existing}
    created = skipped = 0
    for task_id, member, onde, short, detail in TASKS:
        title = f'[{task_id}] {short}'
        if title in titles:
            skipped += 1
            print('SKIP ' + title)
            continue
        body = (f'**Tâche :** {task_id} — {member} — {onde}\n\n{detail}\n\n{DOC}\n\n'
                f'Branche et PR : voir docs/planning/rythme-equipe.md. Une tâche = une PR vers '
                f'feature/integration-mvp.')
        issue = call('POST', API, token, {'title': title, 'body': body})
        created += 1
        print(f"CREATED #{issue['number']} {title}")
    print(f'Issues created: {created}, skipped (already existing): {skipped}')
    return 0


if __name__ == '__main__':
    try:
        sys.exit(main())
    except Exception as error:  # noqa: BLE001 - keep the token out of the traceback
        print('ERROR: ' + str(error), file=sys.stderr)
        sys.exit(1)
