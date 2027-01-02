package cm.allgo.server;

import cm.allgo.dtls.DtlsChannels;
import cm.allgo.dtls.ServerCertificateVerifier;
import cm.allgo.network.UdpTransport;
import cm.allgo.protocol.JsonProtocol;
import cm.allgo.protocol.JsonProtocol.Action;
import cm.allgo.protocol.JsonProtocol.Response;
import cm.allgo.security.AccessPolicy.Role;
import cm.allgo.security.SessionStore;
import cm.allgo.server.repositories.AgencyRepository;
import cm.allgo.server.repositories.BookingRepository;
import cm.allgo.server.repositories.DepartureRepository;
import cm.allgo.server.repositories.UserRepository;
import cm.allgo.server.repositories.pg.PgAgencyRepository;
import cm.allgo.server.repositories.pg.PgBookingRepository;
import cm.allgo.server.repositories.pg.PgDepartureRepository;
import cm.allgo.server.repositories.pg.PgUserRepository;
import java.math.BigInteger;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/**
 * Suite d'integration reelle du serveur M2 contre PostgreSQL (UDP + DTLS + concurrence + idempotence).
 */
public final class ServerIntegrationTests {
    private static final String AGENCY_MVAN = "b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51";
    private static final String AGENCY_AKWA = "b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52";
    private static final String TRAJET_YDE_DLA = "9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a";
    private static final String DEP_4_TARIFS = "d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31";
    private static final String DEP_LAST_SEAT = "d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d32";
    private static final String DEP_DEPARTED = "d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d47";
    private static final String TARIF_4_1 = "7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a70";
    private static final String TARIF_LAST_SEAT = "7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a74";
    private static final String TARIF_OTHER_DEP = "7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a75";
    private static final String DEMO_PASS = "AllGoDemo#2026";
    private static final ZoneId DOUALA = ZoneId.of("Africa/Douala");

    private static int passed;

    private static final class MutableClock extends Clock {
        private Instant instant;
        MutableClock(Instant initial) { this.instant = initial; }
        void advance(Duration d) { instant = instant.plus(d); }
        @Override public ZoneId getZone() { return DOUALA; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return instant; }
    }

    private record CertIdentity(KeyPair key, X509Certificate cert) {}

    public static void main(String[] args) throws Exception {
        ServerConfig cfg = ServerConfig.load(new String[0]);
        try (DbPool pool = new DbPool(cfg.getJdbcUrl(), cfg.getDbUser(), cfg.getDbPassword(), 16)) {
            resetTestFixtures(pool);
            try {
                runAllTests(pool);
            } finally {
                resetTestFixtures(pool);
            }
        }
        System.out.println("ALL PASS: " + passed + " backend PostgreSQL/UDP/DTLS scenarios");
    }

    private static void runAllTests(DbPool pool) throws Exception {
        MutableClock clock = new MutableClock(Instant.now());
        CertIdentity ca = issueCert(null, "ALLGO Test CA", true, null);
        CertIdentity srvCert = issueCert(ca, "ALLGO Test Server", false, "allgo.test");

        try (AllGoServer authServer = startServer(pool, clock, srvCert);
             UdpTransport udpAuth = new UdpTransport(authServer.udpAddress(), new int[]{9000, 9000, 9000})) {

            test("T01/B01 PING UDP retourne serverTime correle", () -> {
                Response res = sendUdp(udpAuth, Action.PING, null, Map.of());
                check(res.isOk(), "PING ok");
                check(res.getBody().get("serverTime") != null, "serverTime absent");
            });

            test("B07 LOGIN seed demo, mauvais mot de passe et LOGOUT", () -> {
                Response bad = sendUdp(udpAuth, Action.LOGIN, null,
                        Map.of("email", "voyageur1@allgo-demo.cm", "password", "WrongPass123!"));
                check(!bad.isOk() && "UNAUTHENTICATED".equals(bad.getBody().get("code")),
                        "mauvais mot de passe doit renvoyer UNAUTHENTICATED, recu: " + bad.getBody());

                String token = login(udpAuth, "voyageur1@allgo-demo.cm");
                check(token != null && token.length() == 43, "token 43 chars");

                Response myBookings = sendUdp(udpAuth, Action.LIST_MY_BOOKINGS, token, Map.of("limit", 5));
                check(myBookings.isOk(), "LIST_MY_BOOKINGS avec session valide");

                Response out = sendUdp(udpAuth, Action.LOGOUT, token, Map.of());
                check(out.isOk() && Boolean.TRUE.equals(out.getBody().get("loggedOut")), "LOGOUT ok");

                Response afterOut = sendUdp(udpAuth, Action.LIST_MY_BOOKINGS, token, Map.of("limit", 5));
                check(!afterOut.isOk() && "UNAUTHENTICATED".equals(afterOut.getBody().get("code")),
                        "session revoquee refusee");
            });

            test("B07 REGISTER idempotent sur rejeu et conflit sur payload different", () -> {
                UUID regId = UUID.randomUUID();
                String email = "test.reg." + regId.toString().substring(0, 8) + "@allgo-demo.cm";
                Map<String, Object> payload = Map.of(
                        "email", email,
                        "password", "SuperSecure#2026",
                        "displayName", "Testeur Nguegni");
                Response r1 = sendUdpWithId(udpAuth, regId, Action.REGISTER, null, payload);
                check(r1.isOk(), "REGISTER 1 ok");
                String userId1 = (String) r1.getBody().get("userId");

                Response r2 = sendUdpWithId(udpAuth, regId, Action.REGISTER, null, payload);
                check(r2.isOk() && userId1.equals(r2.getBody().get("userId")),
                        "rejeu REGISTER meme UUID doit retourner le meme userId");

                Response conflict = sendUdpWithId(udpAuth, regId, Action.REGISTER, null, Map.of(
                        "email", email,
                        "password", "SuperSecure#2026",
                        "displayName", "Autre Nom"));
                check(!conflict.isOk() && "REQUEST_ID_CONFLICT".equals(conflict.getBody().get("code")),
                        "meme requestId + payload different -> REQUEST_ID_CONFLICT, recu: " + conflict.getBody());

                Response dupEmail = sendUdp(udpAuth, Action.REGISTER, null, payload);
                check(!dupEmail.isOk() && "BAD_REQUEST".equals(dupEmail.getBody().get("code")),
                        "email deja pris avec nouvel UUID -> BAD_REQUEST, recu: " + dupEmail.getBody());

                String newToken = loginWithPass(udpAuth, email, "SuperSecure#2026");
                check(newToken.length() == 43, "connexion du nouvel inscrit reussie");
            });

            test("M2-B01 REGISTER meme requestId et email/displayName mais mot de passe different -> REQUEST_ID_CONFLICT", () -> {
                try (AllGoServer regServer = startServer(pool, clock, srvCert);
                     UdpTransport udpReg = new UdpTransport(regServer.udpAddress(), new int[]{9000, 9000, 9000})) {
                    UUID regId = UUID.randomUUID();
                    String email = "test.b01." + regId.toString().substring(0, 8) + "@allgo-demo.cm";
                    Map<String, Object> payload = Map.of(
                            "email", email,
                            "password", "SuperSecure#2026",
                            "displayName", "Testeur M2-B01");

                    Response r1 = sendUdpWithId(udpReg, regId, Action.REGISTER, null, payload);
                    check(r1.isOk(), "M2-B01 REGISTER initial ok");
                    String userId = (String) r1.getBody().get("userId");

                    Response replay = sendUdpWithId(udpReg, regId, Action.REGISTER, null, payload);
                    check(replay.isOk() && userId.equals(replay.getBody().get("userId")),
                            "M2-B01 rejeu identique doit retourner le meme userId");

                    Response diffPassword = sendUdpWithId(udpReg, regId, Action.REGISTER, null, Map.of(
                            "email", email,
                            "password", "DifferentPass#2026",
                            "displayName", "Testeur M2-B01"));
                    check(!diffPassword.isOk() && "REQUEST_ID_CONFLICT".equals(diffPassword.getBody().get("code")),
                            "M2-B01 meme requestId + mot de passe different -> REQUEST_ID_CONFLICT, recu: " + diffPassword.getBody());
                }
            });

            test("T08 Session expiree sans renouvellement glissant", () -> {
                String token = login(udpAuth, "voyageur2@allgo-demo.cm");
                clock.advance(Duration.ofMinutes(31));
                Response expired = sendUdp(udpAuth, Action.CREATE_BOOKING, token,
                        Map.of("departureId", DEP_4_TARIFS, "tarifId", TARIF_4_1));
                check(!expired.isOk() && "UNAUTHENTICATED".equals(expired.getBody().get("code")),
                        "session expiree attendue");
            });

            test("B06 DTLS multi-pair : 2 clients concurrents + rejet UDP clair sur le port DTLS", () -> {
                ServerCertificateVerifier verifier = new ServerCertificateVerifier(ca.cert(), "allgo.test");
                try (DtlsChannels.Channel c1 = DtlsChannels.connect(new DatagramSocket(), authServer.dtlsAddress(), verifier);
                     DtlsChannels.Channel c2 = DtlsChannels.connect(new DatagramSocket(), authServer.dtlsAddress(), verifier)) {
                    Response p1 = sendDtls(c1, Action.PING, null, Map.of());
                    Response p2 = sendDtls(c2, Action.LOGIN, null,
                            Map.of("email", "voyageur3@allgo-demo.cm", "password", DEMO_PASS));
                    check(p1.isOk() && p2.isOk(), "2 clients DTLS simultanes servis");
                    String tok2 = (String) p2.getBody().get("sessionToken");
                    Response search2 = sendDtls(c2, Action.SEARCH_TRAJETS, tok2,
                            Map.of("originCity", "Yaoundé", "destCity", "Douala", "limit", 2));
                    check(search2.isOk(), "recherche chiffree DTLS ok");
                }
                try (DatagramSocket plain = new DatagramSocket()) {
                    byte[] forged = JsonProtocol.request(UUID.randomUUID(), Action.PING, null, Map.of());
                    plain.send(new DatagramPacket(forged, forged.length, authServer.dtlsAddress()));
                    plain.setSoTimeout(300);
                    DatagramPacket pkt = new DatagramPacket(new byte[1201], 1201);
                    boolean gotPlain = true;
                    try { plain.receive(pkt); } catch (java.net.SocketTimeoutException ignored) { gotPlain = false; }
                    check(!gotPlain, "aucun repli en clair sur le port DTLS");
                }
            });
        }

        LocalDate jMinus1 = LocalDate.now(DOUALA).minusDays(1);
        LocalDate j1 = LocalDate.now(DOUALA).plusDays(1);
        LocalDate j10 = LocalDate.now(DOUALA).plusDays(10);
        LocalDate j11 = LocalDate.now(DOUALA).plusDays(11);
        try (AllGoServer server = startServer(pool, Clock.systemUTC(), srvCert)) {
            try (UdpTransport udp = new UdpTransport(server.udpAddress(), new int[]{9000, 9000, 9000})) {
                String tokV1 = login(udp, "voyageur1@allgo-demo.cm");
                String tokV2 = login(udp, "voyageur2@allgo-demo.cm");
                String tokV3 = login(udp, "voyageur3@allgo-demo.cm");
                String tokV4 = login(udp, "voyageur4@allgo-demo.cm");
                String tokV5 = login(udp, "voyageur5@allgo-demo.cm");
                String tokMvan = login(udp, "manager.mvan@allgo-demo.cm");
                String tokAdmin = login(udp, "admin1@allgo-demo.cm");

                test("T03/B03 SEARCH_TRAJETS, pagination 4 tarifs sur 2 pages (<=1200o), GET_DEPART, SEARCH_AGENCIES et v1", () -> {
                    Response trajets = sendUdp(udp, Action.SEARCH_TRAJETS, null,
                            Map.of("originCity", "Yaoundé", "destCity", "Douala", "date", j1.toString(), "limit", 10));
                    check(trajets.isOk(), "SEARCH_TRAJETS ok");
                    List<?> tItems = (List<?>) trajets.getBody().get("items");
                    check(!tItems.isEmpty(), "au moins 1 resultat Yaounde -> Douala");

                    // Depart a 4 tarifs : doit etre decoupe sur 2 pages de 2 items sans doublon ni perte
                    Set<String> seenTarifs = new HashSet<>();
                    String cursor = null;
                    int pages = 0;
                    do {
                        Map<String, Object> p = new java.util.LinkedHashMap<>();
                        p.put("agencyId", AGENCY_MVAN);
                        p.put("date", j1.toString());
                        p.put("limit", 10);
                        if (cursor != null) p.put("cursor", cursor);
                        Response page = sendUdp(udp, Action.SEARCH_DEPARTS, null, p);
                        check(page.isOk(), "SEARCH_DEPARTS page ok");
                        @SuppressWarnings("unchecked")
                        List<Map<String, Object>> items = (List<Map<String, Object>>) page.getBody().get("items");
                        check(items.size() <= 2, "budget 1200 octets limite a <= 2 items, recu " + items.size());
                        for (Map<String, Object> row : items) {
                            if (DEP_4_TARIFS.equals(row.get("departureId"))) {
                                check(seenTarifs.add((String) row.get("tarifId")), "doublon de tarif detecte");
                            }
                        }
                        cursor = (String) page.getBody().get("nextCursor");
                        check(cursor == null || cursor.length() <= 80, "cursor > 80 chars");
                        pages++;
                    } while (cursor != null);
                    check(seenTarifs.size() == 4 && pages >= 2,
                            "les 4 tarifs doivent etre repartis sur >=2 pages sans perte, vus=" + seenTarifs.size());

                    Response detail = sendUdp(udp, Action.GET_DEPART, null, Map.of("departureId", DEP_4_TARIFS));
                    check(detail.isOk(), "GET_DEPART ok");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> depObj = (Map<String, Object>) detail.getBody().get("departure");
                    check(((List<?>) depObj.get("tariffs")).size() == 4, "GET_DEPART retourne les 4 tarifs");

                    Response agDist = sendUdp(udp, Action.SEARCH_AGENCIES, null,
                            Map.of("lat", 3.848, "lon", 11.502, "service", "BUS", "limit", 5));
                    check(agDist.isOk(), "SEARCH_AGENCIES geo ok");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> agItems = (List<Map<String, Object>>) agDist.getBody().get("items");
                    check(!agItems.isEmpty() && agItems.get(0).get("distanceKm") != null, "distanceKm calculee");

                    Response offersV1 = sendUdp(udp, Action.SEARCH_OFFERS, null,
                            Map.of("mode", "BUS", "origin", "Yaoundé", "destination", "Douala", "date", j1.toString(), "limit", 5));
                    check(offersV1.isOk() && !((List<?>) offersV1.getBody().get("items")).isEmpty(),
                            "compatibilite v1 SEARCH_OFFERS ok");
                });

                test("B04 Appartenance tarif->depart verifiee en transaction (NOT_FOUND)", () -> {
                    int before = queryPlacesDispo(pool, DEP_4_TARIFS);
                    Response badTarif = sendUdp(udp, Action.CREATE_BOOKING, tokV1,
                            Map.of("departureId", DEP_4_TARIFS, "tarifId", TARIF_OTHER_DEP));
                    check(!badTarif.isOk() && "NOT_FOUND".equals(badTarif.getBody().get("code")),
                            "tarif d'un autre depart doit renvoyer NOT_FOUND");
                    check(queryPlacesDispo(pool, DEP_4_TARIFS) == before, "aucune place decrementee");
                });

                test("T04 Concurrence derniere place (8 threads sur places_dispo=1 : 1 succes + 7 NO_CAPACITY)", () -> {
                    String[] tokens = {
                        tokV1, tokV2, tokV3, tokV4, tokV5, tokV1, tokV2, tokV3
                    };

                    CyclicBarrier barrier = new CyclicBarrier(8);
                    ExecutorService exec = Executors.newFixedThreadPool(8);
                    List<Future<Response>> futures = new ArrayList<>();
                    for (int i = 0; i < 8; i++) {
                        final String tok = tokens[i];
                        futures.add(exec.submit(() -> {
                            barrier.await();
                            return sendUdp(udp, Action.CREATE_BOOKING, tok,
                                    Map.of("departureId", DEP_LAST_SEAT, "tarifId", TARIF_LAST_SEAT));
                        }));
                    }
                    int okCount = 0;
                    int noCapCount = 0;
                    for (Future<Response> f : futures) {
                        Response r = f.get();
                        if (r.isOk()) okCount++;
                        else if ("NO_CAPACITY".equals(r.getBody().get("code"))) noCapCount++;
                        else throw new AssertionError("Reponse inattendue: " + r.getBody());
                    }
                    exec.shutdownNow();
                    check(okCount == 1 && noCapCount == 7,
                            "attendu 1 succes et 7 NO_CAPACITY, recu ok=" + okCount + " noCap=" + noCapCount);
                    check(queryPlacesDispo(pool, DEP_LAST_SEAT) == 0, "places_dispo doit valoir 0");
                });

                test("T05/T09 Idempotence persistante apres redemarrage serveur + GET_REQUEST_STATUS + T06 double annulation", () -> {
                    UUID reqId = UUID.randomUUID();
                    int before = queryPlacesDispo(pool, DEP_4_TARIFS);

                    Response b1 = sendUdpWithId(udp, reqId, Action.CREATE_BOOKING, tokV4,
                            Map.of("departureId", DEP_4_TARIFS, "tarifId", TARIF_4_1));
                    check(b1.isOk(), "CREATE_BOOKING initial ok");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> bookingMap = (Map<String, Object>) b1.getBody().get("booking");
                    String bookingId = (String) bookingMap.get("id");
                    check(queryPlacesDispo(pool, DEP_4_TARIFS) == before - 1, "places_dispo decremente de 1");

                    // Simule un redemarrage complet du serveur (nouveau DbPool + nouveau SessionStore + nouveau AllGoServer)
                    try (DbPool restartedPool = new DbPool(
                            ServerConfig.load(new String[0]).getJdbcUrl(),
                            ServerConfig.load(new String[0]).getDbUser(),
                            ServerConfig.load(new String[0]).getDbPassword(), 8);
                         AllGoServer restarted = startServer(restartedPool, Clock.systemUTC(), srvCert);
                         UdpTransport udp2 = new UdpTransport(restarted.udpAddress(), new int[]{9000, 9000, 9000})) {
                        String tokenAfterRestart = login(udp2, "voyageur4@allgo-demo.cm");
                        String otherTokenAfterRestart = login(udp2, "voyageur5@allgo-demo.cm");

                        Response replay = sendUdpWithId(udp2, reqId, Action.CREATE_BOOKING, tokenAfterRestart,
                                Map.of("departureId", DEP_4_TARIFS, "tarifId", TARIF_4_1));
                        check(replay.isOk(), "rejeu apres redemarrage doit reussir");
                        @SuppressWarnings("unchecked")
                        Map<String, Object> b2 = (Map<String, Object>) replay.getBody().get("booking");
                        check(bookingId.equals(b2.get("id")), "rejeu doit retourner exactement le meme bookingId");
                        check(queryPlacesDispo(restartedPool, DEP_4_TARIFS) == before - 1,
                                "aucune double decrementation apres redemarrage");

                        Response conflict = sendUdpWithId(udp2, reqId, Action.CREATE_BOOKING, tokenAfterRestart,
                                Map.of("departureId", DEP_4_TARIFS, "tarifId", "7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a71"));
                        check(!conflict.isOk() && "REQUEST_ID_CONFLICT".equals(conflict.getBody().get("code")),
                                "payload different sur meme requestId -> REQUEST_ID_CONFLICT");

                        Response statusOk = sendUdp(udp2, Action.GET_REQUEST_STATUS, tokenAfterRestart,
                                Map.of("originalRequestId", reqId.toString()));
                        check(statusOk.isOk() && "COMPLETED".equals(statusOk.getBody().get("state")),
                                "GET_REQUEST_STATUS doit retourner COMPLETED");

                        Response statusOther = sendUdp(udp2, Action.GET_REQUEST_STATUS, otherTokenAfterRestart,
                                Map.of("originalRequestId", reqId.toString()));
                        check(statusOther.isOk() && "NOT_FOUND".equals(statusOther.getBody().get("state")),
                                "utilisateur B ne doit pas voir la requete de A");

                        // T07 : A ne peut pas lire le recu de B ni annuler B
                        Response foreignCancel = sendUdp(udp2, Action.CANCEL_BOOKING, otherTokenAfterRestart,
                                Map.of("bookingId", bookingId));
                        check(!foreignCancel.isOk() && "FORBIDDEN".equals(foreignCancel.getBody().get("code")),
                                "annulation par un tiers -> FORBIDDEN, recu: " + foreignCancel.getBody());

                        Response foreignReceipt = sendUdp(udp2, Action.GET_BOOKING_RECEIPT, otherTokenAfterRestart,
                                Map.of("bookingId", bookingId));
                        check(!foreignReceipt.isOk() && "FORBIDDEN".equals(foreignReceipt.getBody().get("code")),
                                "recu d'autrui -> FORBIDDEN");

                        // Proprietaire peut lire son recu
                        Response ownReceipt = sendUdp(udp2, Action.GET_BOOKING_RECEIPT, tokenAfterRestart,
                                Map.of("bookingId", bookingId));
                        check(ownReceipt.isOk() && bookingMap.get("reference").equals(ownReceipt.getBody().get("reference")),
                                "recu proprietaire valide");

                        // T06 : Annulation idempotente (meme UUID + nouvel UUID) => 1 seule place restituee
                        UUID cancelReq = UUID.randomUUID();
                        Response c1 = sendUdpWithId(udp2, cancelReq, Action.CANCEL_BOOKING, tokenAfterRestart,
                                Map.of("bookingId", bookingId));
                        check(c1.isOk(), "annulation 1 ok");
                        Response c2 = sendUdpWithId(udp2, cancelReq, Action.CANCEL_BOOKING, tokenAfterRestart,
                                Map.of("bookingId", bookingId));
                        check(c2.isOk(), "annulation 2 meme UUID ok");
                        Response c3 = sendUdp(udp2, Action.CANCEL_BOOKING, tokenAfterRestart,
                                Map.of("bookingId", bookingId));
                        check(c3.isOk(), "annulation 3 nouvel UUID ok");
                        check(queryPlacesDispo(restartedPool, DEP_4_TARIFS) == before,
                                "exactement 1 place restituee apres annulations multiples");
                    }
                });

                test("B05 Droits admin, isolement AGENCY_MANAGER, places_dispo=capacity et revocation session", () -> {
                    // Voyageur refuse sur routes admin
                    Response travList = sendUdp(udp, Action.LIST_DEPARTS, tokV1, Map.of("agencyId", AGENCY_MVAN));
                    check(!travList.isOk() && "FORBIDDEN".equals(travList.getBody().get("code")), "voyageur LIST_DEPARTS refuse");

                    // Manager Mvan autorise sur Mvan (voit aussi DEPARTED/CANCELLED) mais refuse sur Akwa
                    Response mvanList = sendUdp(udp, Action.LIST_DEPARTS, tokMvan, Map.of("agencyId", AGENCY_MVAN, "limit", 10));
                    check(mvanList.isOk(), "manager Mvan LIST_DEPARTS ok");

                    Response mvanCross = sendUdp(udp, Action.LIST_DEPARTS, tokMvan, Map.of("agencyId", AGENCY_AKWA));
                    check(!mvanCross.isOk() && "FORBIDDEN".equals(mvanCross.getBody().get("code")),
                            "manager Mvan refuse sur Akwa");

                    Response mvanBookingsCross = sendUdp(udp, Action.ADMIN_LIST_BOOKINGS, tokMvan,
                            Map.of("agencyId", AGENCY_AKWA));
                    check(!mvanBookingsCross.isOk() && "FORBIDDEN".equals(mvanBookingsCross.getBody().get("code")),
                            "manager Mvan refuse sur ADMIN_LIST_BOOKINGS Akwa");

                    // ADMIN_CREATE_DEPART initialise places_dispo = capacity
                    Response createdDep = sendUdp(udp, Action.ADMIN_CREATE_DEPART, tokMvan, Map.of(
                            "agencyId", AGENCY_MVAN,
                            "trajetId", TRAJET_YDE_DLA,
                            "service", "BUS",
                            "date", j10.toString(),
                            "time", "06:15:00",
                            "capacity", 45));
                    check(createdDep.isOk(), "ADMIN_CREATE_DEPART ok");
                    String newDepId = (String) createdDep.getBody().get("departureId");
                    check(queryPlacesDispo(pool, newDepId) == 45, "places_dispo doit etre initialise a capacity=45");

                    // ADMIN_UPDATE_DEPART modifie horaire et capacite quand aucune reservation n'existe
                    Response updDep = sendUdp(udp, Action.ADMIN_UPDATE_DEPART, tokMvan, Map.of(
                            "departureId", newDepId, "time", "07:00:00", "capacity", 50));
                    check(updDep.isOk() && queryPlacesDispo(pool, newDepId) == 50, "ADMIN_UPDATE_DEPART ok");

                    // M2-B02 : depart avec reservation -> modification refusee ; desactivation reste permise
                    Response bookedUpd = sendUdp(udp, Action.ADMIN_UPDATE_DEPART, tokMvan, Map.of(
                            "departureId", DEP_4_TARIFS, "date", j11.toString(), "time", "09:30:00", "capacity", 90));
                    check(!bookedUpd.isOk() && "BAD_REQUEST".equals(bookedUpd.getBody().get("code")),
                            "M2-B02 depart reserve ne doit pas etre modifiable, recu: " + bookedUpd.getBody());

                    Response disableBooked = sendUdp(udp, Action.ADMIN_DISABLE_OFFER, tokMvan,
                            Map.of("offerId", DEP_4_TARIFS));
                    check(disableBooked.isOk(),
                            "M2-B02 la desactivation d'un depart reserve doit rester permise: " + disableBooked.getBody());
                    // Restore DEP_4_TARIFS status for subsequent tests in this run
                    pool.withConnection(conn -> {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "UPDATE depart_programme SET statut = 'OPEN' WHERE id = ?")) {
                            ps.setObject(1, UUID.fromString(DEP_4_TARIFS));
                            ps.executeUpdate();
                        }
                        return null;
                    });

                    // ADMIN_ASSIGN_MANAGER revoque immediatement la session de l'utilisateur promu
                    Response regTarget = sendUdp(udp, Action.REGISTER, null, Map.of(
                            "email", "promote.test@allgo-demo.cm",
                            "password", "SuperSecure#2026",
                            "displayName", "Future Manager"));
                    String promotedUserId = (String) regTarget.getBody().get("userId");
                    String promotedTok = loginWithPass(udp, "promote.test@allgo-demo.cm", "SuperSecure#2026");

                    Response assign = sendUdp(udp, Action.ADMIN_ASSIGN_MANAGER, tokAdmin,
                            Map.of("userId", promotedUserId, "agencyId", AGENCY_MVAN));
                    check(assign.isOk() && "AGENCY_MANAGER".equals(assign.getBody().get("role")),
                            "ADMIN_ASSIGN_MANAGER ok");

                    Response oldTokAfterPromote = sendUdp(udp, Action.LIST_DEPARTS, promotedTok,
                            Map.of("agencyId", AGENCY_MVAN));
                    check(!oldTokAfterPromote.isOk() && "UNAUTHENTICATED".equals(oldTokAfterPromote.getBody().get("code")),
                            "ancienne session revoquee apres promotion");

                    String newMgrTok = loginWithPass(udp, "promote.test@allgo-demo.cm", "SuperSecure#2026");
                    Response mgrOk = sendUdp(udp, Action.LIST_DEPARTS, newMgrTok, Map.of("agencyId", AGENCY_MVAN));
                    check(mgrOk.isOk(), "nouvelle session manager autorisee");
                });

                test("T12 Datagramme invalide ou >1200 octets ignore silencieusement sans fuite", () -> {
                    long beforeDrops = server.dispatcher().getDroppedInvalidPackets();
                    try (DatagramSocket raw = new DatagramSocket()) {
                        raw.setSoTimeout(300);
                        byte[] junk = "NOT_JSON_AT_ALL".getBytes(StandardCharsets.UTF_8);
                        raw.send(new DatagramPacket(junk, junk.length, server.udpAddress()));
                        byte[] big = ("{\"v\":1,\"requestId\":\"" + UUID.randomUUID() + "\",\"action\":\"PING\",\"payload\":{}"
                                + " ".repeat(1200) + "}").getBytes(StandardCharsets.UTF_8);
                        raw.send(new DatagramPacket(big, big.length, server.udpAddress()));
                        byte[] buf = new byte[1201];
                        DatagramPacket reply = new DatagramPacket(buf, buf.length);
                        boolean received = true;
                        try { raw.receive(reply); } catch (java.net.SocketTimeoutException timeout) { received = false; }
                        check(!received, "datagrammes invalides/trop grands ne doivent recevoir aucune reponse");
                    }
                    Thread.sleep(100);
                    check(server.dispatcher().getDroppedInvalidPackets() >= beforeDrops + 2,
                            "compteur d'abandons incremente");
                });

                test("B04 Depart deja passe refuse en ALREADY_DEPARTED sans decrement (horloge reelle)", () -> {
                    UUID pastDepId = UUID.randomUUID();
                    UUID pastTarifId = UUID.randomUUID();
                    LocalTime sixAm = LocalTime.of(6, 0);
                    pool.inTransaction(conn -> {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO depart_programme "
                                        + "(id, agence_id, trajet_id, type_service, date_depart, heure_depart, capacite_totale, places_dispo, statut) "
                                        + "VALUES (?, ?, ?, 'BUS', ?, ?, 10, 8, 'OPEN')")) {
                            ps.setObject(1, pastDepId);
                            ps.setObject(2, UUID.fromString(AGENCY_MVAN));
                            ps.setObject(3, UUID.fromString(TRAJET_YDE_DLA));
                            ps.setDate(4, java.sql.Date.valueOf(jMinus1));
                            ps.setTime(5, java.sql.Time.valueOf(sixAm));
                            ps.executeUpdate();
                        }
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO tarif (id, depart_id, categorie, prix_xaf) VALUES (?, ?, 'STANDARD', 5000)")) {
                            ps.setObject(1, pastTarifId);
                            ps.setObject(2, pastDepId);
                            ps.executeUpdate();
                        }
                        return null;
                    });
                    try {
                        String freshTok = login(udp, "voyageur2@allgo-demo.cm");
                        Response late = sendUdp(udp, Action.CREATE_BOOKING, freshTok,
                                Map.of("departureId", pastDepId.toString(), "tarifId", pastTarifId.toString()));
                        check(!late.isOk() && "ALREADY_DEPARTED".equals(late.getBody().get("code")),
                                "depart passe doit renvoyer ALREADY_DEPARTED, recu: " + late.getBody());
                        check(queryPlacesDispo(pool, pastDepId.toString()) == 8, "aucune place decrementee");
                    } finally {
                        pool.inTransaction(conn -> {
                            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM tarif WHERE depart_id = ?")) {
                                ps.setObject(1, pastDepId);
                                ps.executeUpdate();
                            }
                            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM depart_programme WHERE id = ?")) {
                                ps.setObject(1, pastDepId);
                                ps.executeUpdate();
                            }
                            return null;
                        });
                    }
                });

                test("M2-B04 Aucun depart passe dans SEARCH_TRAJETS/SEARCH_DEPARTS (J-1 absent, J+1 present, fraicheur seed)", () -> {
                    // 1. Fraicheur du seed a J+1 : Yaounde -> Douala renvoie >= 3 agences distinctes
                    Set<String> j1Agencies = new HashSet<>();
                    String curJ1 = null;
                    do {
                        Map<String, Object> req = new java.util.LinkedHashMap<>();
                        req.put("originCity", "Yaoundé");
                        req.put("destCity", "Douala");
                        req.put("date", j1.toString());
                        req.put("limit", 10);
                        if (curJ1 != null) req.put("cursor", curJ1);
                        Response r = sendUdp(udp, Action.SEARCH_TRAJETS, null, req);
                        check(r.isOk(), "SEARCH_TRAJETS J+1 ok");
                        @SuppressWarnings("unchecked")
                        List<Map<String, Object>> items = (List<Map<String, Object>>) r.getBody().get("items");
                        for (Map<String, Object> row : items) {
                            j1Agencies.add((String) row.get("agencyId"));
                        }
                        curJ1 = (String) r.getBody().get("nextCursor");
                    } while (curJ1 != null);
                    check(j1Agencies.size() >= 3,
                            "fraicheur seed : Yaounde -> Douala J+1 doit renvoyer >= 3 agences, recu " + j1Agencies.size());

                    // 2. Inserer un depart J-1 reste OPEN et verifier qu'il n'apparait ni avec date=J-1 ni sans date
                    UUID pastOpenDepId = UUID.randomUUID();
                    UUID pastOpenTarifId = UUID.randomUUID();
                    pool.inTransaction(conn -> {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO depart_programme "
                                        + "(id, agence_id, trajet_id, type_service, date_depart, heure_depart, capacite_totale, places_dispo, statut) "
                                        + "VALUES (?, ?, ?, 'BUS', ?, ?, 20, 15, 'OPEN')")) {
                            ps.setObject(1, pastOpenDepId);
                            ps.setObject(2, UUID.fromString(AGENCY_MVAN));
                            ps.setObject(3, UUID.fromString(TRAJET_YDE_DLA));
                            ps.setDate(4, java.sql.Date.valueOf(jMinus1));
                            ps.setTime(5, java.sql.Time.valueOf(LocalTime.of(6, 0)));
                            ps.executeUpdate();
                        }
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO tarif (id, depart_id, categorie, prix_xaf) VALUES (?, ?, 'STANDARD', 5000)")) {
                            ps.setObject(1, pastOpenTarifId);
                            ps.setObject(2, pastOpenDepId);
                            ps.executeUpdate();
                        }
                        return null;
                    });
                    try {
                        Instant threshold = Instant.now().minusSeconds(2);
                        Response pastTrajets = sendUdp(udp, Action.SEARCH_TRAJETS, null,
                                Map.of("originCity", "Yaoundé", "destCity", "Douala", "date", jMinus1.toString(), "limit", 10));
                        check(pastTrajets.isOk() && ((List<?>) pastTrajets.getBody().get("items")).isEmpty(),
                                "J-1 doit etre absent de SEARCH_TRAJETS avec date=J-1, recu: " + pastTrajets.getBody());

                        Response pastDeparts = sendUdp(udp, Action.SEARCH_DEPARTS, null,
                                Map.of("agencyId", AGENCY_MVAN, "date", jMinus1.toString(), "limit", 10));
                        check(pastDeparts.isOk() && ((List<?>) pastDeparts.getBody().get("items")).isEmpty(),
                                "J-1 doit etre absent de SEARCH_DEPARTS avec date=J-1, recu: " + pastDeparts.getBody());

                        String curT = null;
                        do {
                            Map<String, Object> req = new java.util.LinkedHashMap<>();
                            req.put("originCity", "Yaoundé");
                            req.put("destCity", "Douala");
                            req.put("limit", 10);
                            if (curT != null) req.put("cursor", curT);
                            Response r = sendUdp(udp, Action.SEARCH_TRAJETS, null, req);
                            check(r.isOk(), "SEARCH_TRAJETS sans date ok");
                            @SuppressWarnings("unchecked")
                            List<Map<String, Object>> items = (List<Map<String, Object>>) r.getBody().get("items");
                            for (Map<String, Object> row : items) {
                                check(!pastOpenDepId.toString().equals(row.get("departureId")),
                                        "depart J-1 OPEN ne doit pas apparaitre dans SEARCH_TRAJETS sans date");
                                Instant depAt = Instant.parse((String) row.get("departureAt"));
                                check(depAt.isAfter(threshold), "aucun depart passe sans date: " + row);
                            }
                            curT = (String) r.getBody().get("nextCursor");
                        } while (curT != null);

                        String curD = null;
                        do {
                            Map<String, Object> req = new java.util.LinkedHashMap<>();
                            req.put("agencyId", AGENCY_MVAN);
                            req.put("limit", 10);
                            if (curD != null) req.put("cursor", curD);
                            Response r = sendUdp(udp, Action.SEARCH_DEPARTS, null, req);
                            check(r.isOk(), "SEARCH_DEPARTS sans date ok");
                            @SuppressWarnings("unchecked")
                            List<Map<String, Object>> items = (List<Map<String, Object>>) r.getBody().get("items");
                            for (Map<String, Object> row : items) {
                                check(!pastOpenDepId.toString().equals(row.get("departureId")),
                                        "depart J-1 OPEN ne doit pas apparaitre dans SEARCH_DEPARTS sans date");
                                Instant depAt = Instant.parse((String) row.get("departureAt"));
                                check(depAt.isAfter(threshold), "aucun depart passe SEARCH_DEPARTS sans date: " + row);
                            }
                            curD = (String) r.getBody().get("nextCursor");
                        } while (curD != null);
                    } finally {
                        pool.inTransaction(conn -> {
                            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM tarif WHERE depart_id = ?")) {
                                ps.setObject(1, pastOpenDepId);
                                ps.executeUpdate();
                            }
                            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM depart_programme WHERE id = ?")) {
                                ps.setObject(1, pastOpenDepId);
                                ps.executeUpdate();
                            }
                            return null;
                        });
                    }
                });
            }
        }

        try (AllGoServer realServer = startServer(pool, Clock.systemUTC(), srvCert);
             UdpTransport udpReal = new UdpTransport(realServer.udpAddress(), new int[]{9000, 9000, 9000})) {
            test("M2-B03 Annulation refusee apres heure de depart (meme OPEN) sans rendre de place, horloge reelle", () -> {
                UUID pastDepId = UUID.randomUUID();
                UUID pastTarifId = UUID.randomUUID();
                UUID pastResId = UUID.randomUUID();
                UUID pastReqId = UUID.randomUUID();
                UUID futureDepId = UUID.randomUUID();
                UUID futureTarifId = UUID.randomUUID();
                UUID voyageur1Id = UUID.fromString("33333333-3333-4333-8333-333333333306");
                LocalDate yesterday = LocalDate.now(DOUALA).minusDays(1);
                LocalDate inTwoDays = LocalDate.now(DOUALA).plusDays(2);
                LocalTime sixAm = LocalTime.of(6, 0);
                LocalTime tenAm = LocalTime.of(10, 0);
                Instant pastDepUtc = yesterday.atTime(sixAm).atZone(DOUALA).toInstant();

                pool.inTransaction(conn -> {
                    String insDep = "INSERT INTO depart_programme "
                            + "(id, agence_id, trajet_id, type_service, date_depart, heure_depart, capacite_totale, places_dispo, statut) "
                            + "VALUES (?, ?, ?, 'BUS', ?, ?, 10, ?, 'OPEN')";
                    try (PreparedStatement ps = conn.prepareStatement(insDep)) {
                        ps.setObject(1, pastDepId);
                        ps.setObject(2, UUID.fromString(AGENCY_MVAN));
                        ps.setObject(3, UUID.fromString(TRAJET_YDE_DLA));
                        ps.setDate(4, java.sql.Date.valueOf(yesterday));
                        ps.setTime(5, java.sql.Time.valueOf(sixAm));
                        ps.setInt(6, 9);
                        ps.executeUpdate();

                        ps.setObject(1, futureDepId);
                        ps.setDate(4, java.sql.Date.valueOf(inTwoDays));
                        ps.setTime(5, java.sql.Time.valueOf(tenAm));
                        ps.setInt(6, 10);
                        ps.executeUpdate();
                    }
                    String insTarif = "INSERT INTO tarif (id, depart_id, categorie, prix_xaf) VALUES (?, ?, 'STANDARD', 5000)";
                    try (PreparedStatement ps = conn.prepareStatement(insTarif)) {
                        ps.setObject(1, pastTarifId);
                        ps.setObject(2, pastDepId);
                        ps.executeUpdate();

                        ps.setObject(1, futureTarifId);
                        ps.setObject(2, futureDepId);
                        ps.executeUpdate();
                    }
                    String insRes = "INSERT INTO reservation "
                            + "(id, reference, user_id, depart_id, tarif_id, prix_xaf, date_depart_fige, statut, payment_state, request_id) "
                            + "VALUES (?, ?, ?, ?, ?, 5000, ?, 'CONFIRMED', 'UNPAID', ?)";
                    try (PreparedStatement ps = conn.prepareStatement(insRes)) {
                        ps.setObject(1, pastResId);
                        ps.setString(2, "ALLGO-B03T1");
                        ps.setObject(3, voyageur1Id);
                        ps.setObject(4, pastDepId);
                        ps.setObject(5, pastTarifId);
                        ps.setTimestamp(6, Timestamp.from(pastDepUtc));
                        ps.setObject(7, pastReqId);
                        ps.executeUpdate();
                    }
                    return null;
                });

                try {
                    String tok = login(udpReal, "voyageur1@allgo-demo.cm");
                    Response lateCancel = sendUdp(udpReal, Action.CANCEL_BOOKING, tok,
                            Map.of("bookingId", pastResId.toString()));
                    check(!lateCancel.isOk() && "ALREADY_DEPARTED".equals(lateCancel.getBody().get("code")),
                            "annulation depart passe (meme OPEN) doit renvoyer ALREADY_DEPARTED, recu: " + lateCancel.getBody());
                    check(queryPlacesDispo(pool, pastDepId.toString()) == 9,
                            "aucune place rendue pour un depart passe");

                    Response okBook = sendUdp(udpReal, Action.CREATE_BOOKING, tok,
                            Map.of("departureId", futureDepId.toString(), "tarifId", futureTarifId.toString()));
                    check(okBook.isOk(), "reservation future echouee: " + okBook.getBody());
                    check(queryPlacesDispo(pool, futureDepId.toString()) == 9, "places_dispo doit decrementer a 9");

                    String futureBookingId = (String) ((Map<?, ?>) okBook.getBody().get("booking")).get("id");
                    Response okCancel = sendUdp(udpReal, Action.CANCEL_BOOKING, tok,
                            Map.of("bookingId", futureBookingId));
                    check(okCancel.isOk(), "annulation future echouee: " + okCancel.getBody());
                    check(queryPlacesDispo(pool, futureDepId.toString()) == 10,
                            "annulation future doit rendre 1 place (10)");
                } finally {
                    pool.inTransaction(conn -> {
                        for (String sql : new String[]{
                            "DELETE FROM billet WHERE reservation_id IN (SELECT id FROM reservation WHERE depart_id IN (?, ?))",
                            "DELETE FROM reservation WHERE depart_id IN (?, ?)",
                            "DELETE FROM tarif WHERE depart_id IN (?, ?)",
                            "DELETE FROM depart_programme WHERE id IN (?, ?)"
                        }) {
                            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                                ps.setObject(1, pastDepId);
                                ps.setObject(2, futureDepId);
                                ps.executeUpdate();
                            }
                        }
                        return null;
                    });
                }
            });
        }

        try (AllGoServer b05Server = startServer(pool, Clock.systemUTC(), srvCert);
             UdpTransport udpB05 = new UdpTransport(b05Server.udpAddress(), new int[]{9000, 9000, 9000})) {
            test("M2-B05 Un seul manager actif par agence et revocation de l'ancien manager", () -> {
                resetTestFixtures(pool);
                String adminTok = login(udpB05, "admin1@allgo-demo.cm");
                String oldMvanTok = login(udpB05, "manager.mvan@allgo-demo.cm");

                Response reg = sendUdp(udpB05, Action.REGISTER, null, Map.of(
                        "email", "b05.manager@allgo-demo.cm",
                        "password", "SuperSecure#2026",
                        "displayName", "Manager B05 Test"));
                check(reg.isOk(), "REGISTER b05.manager ok");
                String newMgrId = (String) reg.getBody().get("userId");

                Response assignMvan = sendUdp(udpB05, Action.ADMIN_ASSIGN_MANAGER, adminTok,
                        Map.of("userId", newMgrId, "agencyId", AGENCY_MVAN));
                check(assignMvan.isOk(), "M2-B05 assignation Mvan ok");

                // L'ancien manager perd sa session active et recoit FORBIDDEN meme apres reconnexion
                Response oldSess = sendUdp(udpB05, Action.LIST_DEPARTS, oldMvanTok, Map.of("agencyId", AGENCY_MVAN));
                check(!oldSess.isOk() && "UNAUTHENTICATED".equals(oldSess.getBody().get("code")),
                        "M2-B05 session de l'ancien manager doit etre revoquee, recu: " + oldSess.getBody());

                String oldMvanRelogin = login(udpB05, "manager.mvan@allgo-demo.cm");
                Response oldMvanForbidden = sendUdp(udpB05, Action.LIST_DEPARTS, oldMvanRelogin,
                        Map.of("agencyId", AGENCY_MVAN));
                check(!oldMvanForbidden.isOk() && "FORBIDDEN".equals(oldMvanForbidden.getBody().get("code")),
                        "M2-B05 ancien manager doit recevoir FORBIDDEN, recu: " + oldMvanForbidden.getBody());

                int mvanCount = pool.withConnection(conn -> {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT COUNT(*) FROM users WHERE agency_id = ? AND role = 'AGENCY_MANAGER'")) {
                        ps.setObject(1, UUID.fromString(AGENCY_MVAN));
                        try (ResultSet rs = ps.executeQuery()) {
                            rs.next();
                            return rs.getInt(1);
                        }
                    }
                });
                check(mvanCount == 1, "M2-B05 doit garder 1 seul manager actif sur Mvan, recu: " + mvanCount);

                // Reaffectation du meme manager vers Akwa : Mvan n'a plus de manager_user_id et Akwa revoque l'ancien
                Response moveToAkwa = sendUdp(udpB05, Action.ADMIN_ASSIGN_MANAGER, adminTok,
                        Map.of("userId", newMgrId, "agencyId", AGENCY_AKWA));
                check(moveToAkwa.isOk(), "M2-B05 reaffectation vers Akwa ok");

                String movedTok = loginWithPass(udpB05, "b05.manager@allgo-demo.cm", "SuperSecure#2026");
                Response oldAgencyAccess = sendUdp(udpB05, Action.LIST_DEPARTS, movedTok,
                        Map.of("agencyId", AGENCY_MVAN));
                check(!oldAgencyAccess.isOk() && "FORBIDDEN".equals(oldAgencyAccess.getBody().get("code")),
                        "M2-B05 manager deplace doit recevoir FORBIDDEN sur ancienne agence, recu: " + oldAgencyAccess.getBody());
                Response newAgencyAccess = sendUdp(udpB05, Action.LIST_DEPARTS, movedTok,
                        Map.of("agencyId", AGENCY_AKWA));
                check(newAgencyAccess.isOk(), "M2-B05 manager deplace doit gerer Akwa");

                String oldAkwaRelogin = login(udpB05, "manager.akwa@allgo-demo.cm");
                Response oldAkwaForbidden = sendUdp(udpB05, Action.LIST_DEPARTS, oldAkwaRelogin,
                        Map.of("agencyId", AGENCY_AKWA));
                check(!oldAkwaForbidden.isOk() && "FORBIDDEN".equals(oldAkwaForbidden.getBody().get("code")),
                        "M2-B05 ancien manager Akwa doit recevoir FORBIDDEN, recu: " + oldAkwaForbidden.getBody());

                boolean validInDb = pool.withConnection(conn -> {
                    boolean mvanCleared;
                    try (PreparedStatement ps = conn.prepareStatement("SELECT manager_user_id FROM agence WHERE id = ?")) {
                        ps.setObject(1, UUID.fromString(AGENCY_MVAN));
                        try (ResultSet rs = ps.executeQuery()) {
                            rs.next();
                            mvanCleared = rs.getObject(1) == null;
                        }
                    }
                    int akwaCount;
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT COUNT(*) FROM users WHERE agency_id = ? AND role = 'AGENCY_MANAGER'")) {
                        ps.setObject(1, UUID.fromString(AGENCY_AKWA));
                        try (ResultSet rs = ps.executeQuery()) {
                            rs.next();
                            akwaCount = rs.getInt(1);
                        }
                    }
                    return mvanCleared && akwaCount == 1;
                });
                check(validInDb, "M2-B05 lien manager_user_id nettoye et 1 seul manager actif sur Akwa");
            });
        }

        try (AllGoServer b06Server = startServer(pool, Clock.systemUTC(), srvCert);
             UdpTransport udpB06 = new UdpTransport(b06Server.udpAddress(), new int[]{9000, 9000, 9000})) {
            test("M2-B06 ADMIN_UPDATE_AGENCY reserve a PLATFORM_ADMIN (FORBIDDEN pour AGENCY_MANAGER)", () -> {
                resetTestFixtures(pool);
                String adminTok = login(udpB06, "admin1@allgo-demo.cm");
                String mvanMgrTok = login(udpB06, "manager.mvan@allgo-demo.cm");

                Response created = sendUdp(udpB06, Action.ADMIN_CREATE_AGENCY, adminTok, Map.of(
                        "name", "Agence B06 Test _DEMO",
                        "service", "BUS",
                        "city", "Yaoundé",
                        "district", "Bastos",
                        "address", "Rue B06 _DEMO",
                        "latitude", 3.8900,
                        "longitude", 11.5100));
                check(created.isOk(), "creation agence B06 ok: " + created.getBody());
                String tempAgencyId = (String) created.getBody().get("agencyId");

                Response mgrSelfUpdate = sendUdp(udpB06, Action.ADMIN_UPDATE_AGENCY, mvanMgrTok, Map.of(
                        "agencyId", AGENCY_MVAN,
                        "district", "Mvan-Modifie"));
                check(!mgrSelfUpdate.isOk() && "FORBIDDEN".equals(mgrSelfUpdate.getBody().get("code")),
                        "M2-B06 AGENCY_MANAGER meme sur sa propre agence doit recevoir FORBIDDEN, recu: " + mgrSelfUpdate.getBody());

                Response mgrOtherUpdate = sendUdp(udpB06, Action.ADMIN_UPDATE_AGENCY, mvanMgrTok, Map.of(
                        "agencyId", tempAgencyId,
                        "district", "Bastos-Modifie"));
                check(!mgrOtherUpdate.isOk() && "FORBIDDEN".equals(mgrOtherUpdate.getBody().get("code")),
                        "M2-B06 AGENCY_MANAGER sur autre agence doit recevoir FORBIDDEN, recu: " + mgrOtherUpdate.getBody());

                Response adminUpdate = sendUdp(udpB06, Action.ADMIN_UPDATE_AGENCY, adminTok, Map.of(
                        "agencyId", tempAgencyId,
                        "name", "Agence B06 Maj _DEMO",
                        "district", "Etoa-Meki"));
                check(adminUpdate.isOk(),
                        "M2-B06 PLATFORM_ADMIN ADMIN_UPDATE_AGENCY doit reussir, recu: " + adminUpdate.getBody());
            });

            test("M2-B08 Contrainte unique PostgreSQL 007 refuse un second manager sur la meme agence", () -> {
                resetTestFixtures(pool);
                boolean uniqueViolationCaught = pool.inTransaction(conn -> {
                    var sp = conn.setSavepoint("sp_b08_uq");
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE users SET role = 'AGENCY_MANAGER', agency_id = ? WHERE id = ?")) {
                        ps.setObject(1, UUID.fromString(AGENCY_MVAN));
                        ps.setObject(2, UUID.fromString("33333333-3333-4333-8333-333333333306"));
                        ps.executeUpdate();
                        conn.rollback(sp);
                        return false;
                    } catch (SQLException ex) {
                        conn.rollback(sp);
                        return "23505".equals(ex.getSQLState());
                    }
                });
                check(uniqueViolationCaught,
                        "M2-B08 l'index unique uq_users_one_manager_per_agency doit rejeter un 2e manager (23505)");
            });
        }
    }

    private static AllGoServer startServer(DbPool pool, Clock clock, CertIdentity srvCert) throws Exception {
        UserRepository users = new PgUserRepository(pool);
        AgencyRepository agencies = new PgAgencyRepository(pool);
        DepartureRepository departures = new PgDepartureRepository(pool, DOUALA);
        BookingRepository bookings = new PgBookingRepository(pool, DOUALA);
        SessionStore sessions = new SessionStore(clock, Duration.ofMinutes(30), 1024);
        InetAddress loop = InetAddress.getLoopbackAddress();
        return new AllGoServer(
                null, sessions, users, agencies, departures, bookings, clock,
                new InetSocketAddress(loop, 0),
                new InetSocketAddress(loop, 0),
                srvCert.cert(), srvCert.key().getPrivate(),
                8, 256);
    }

    private static String login(UdpTransport udp, String email) throws Exception {
        return loginWithPass(udp, email, DEMO_PASS);
    }

    private static String loginWithPass(UdpTransport udp, String email, String password) throws Exception {
        Response res = sendUdp(udp, Action.LOGIN, null, Map.of("email", email, "password", password));
        check(res.isOk(), "LOGIN echoue pour " + email + ": " + res.getBody());
        return (String) res.getBody().get("sessionToken");
    }

    private static Response sendUdp(UdpTransport udp, Action action, String token, Map<String, ?> payload)
            throws Exception {
        return sendUdpWithId(udp, UUID.randomUUID(), action, token, payload);
    }

    private static Response sendUdpWithId(
            UdpTransport udp, UUID id, Action action, String token, Map<String, ?> payload) throws Exception {
        byte[] req = JsonProtocol.request(id, action, token, payload);
        byte[] resp = udp.exchange(id, req, JsonProtocol::matches);
        return JsonProtocol.decodeResponse(resp);
    }

    private static Response sendDtls(
            DtlsChannels.Channel ch, Action action, String token, Map<String, ?> payload) throws Exception {
        UUID id = UUID.randomUUID();
        byte[] req = JsonProtocol.request(id, action, token, payload);
        byte[] resp = ch.exchange(id, req, JsonProtocol::matches);
        return JsonProtocol.decodeResponse(resp);
    }

    private static int queryPlacesDispo(DbPool pool, String departureId) throws SQLException {
        return pool.withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT places_dispo FROM depart_programme WHERE id = ?")) {
                ps.setObject(1, UUID.fromString(departureId));
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new AssertionError("depart absent: " + departureId);
                    return rs.getInt(1);
                }
            }
        });
    }

    private static void resetTestFixtures(DbPool pool) throws SQLException {
        pool.inTransaction(conn -> {
            String[] cleanups = {
                "DELETE FROM billet WHERE reservation_id IN (SELECT id FROM reservation WHERE id::text NOT LIKE '44444444-%')",
                "DELETE FROM reservation WHERE id::text NOT LIKE '44444444-%'",
                "DELETE FROM request_results",
                "DELETE FROM registration_requests",
                "DELETE FROM tarif WHERE depart_id::text NOT LIKE 'd3f1c2a4-%'",
                "DELETE FROM depart_programme WHERE id::text NOT LIKE 'd3f1c2a4-%'",
                "UPDATE agence SET district = 'Mvan' WHERE id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'",
                "UPDATE agence SET manager_user_id = NULL WHERE id::text LIKE 'b1c2d3e4-%'",
                "DELETE FROM agence WHERE id::text NOT LIKE 'b1c2d3e4-%'",
                "DELETE FROM users WHERE id::text NOT LIKE '33333333-%'",
                "UPDATE users SET role = 'AGENCY_MANAGER', agency_id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51' WHERE id = '33333333-3333-4333-8333-333333333303'",
                "UPDATE users SET role = 'AGENCY_MANAGER', agency_id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52' WHERE id = '33333333-3333-4333-8333-333333333304'",
                "UPDATE users SET role = 'AGENCY_MANAGER', agency_id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53' WHERE id = '33333333-3333-4333-8333-333333333305'",
                "UPDATE agence SET manager_user_id = '33333333-3333-4333-8333-333333333303' WHERE id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'",
                "UPDATE agence SET manager_user_id = '33333333-3333-4333-8333-333333333304' WHERE id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52'",
                "UPDATE agence SET manager_user_id = '33333333-3333-4333-8333-333333333305' WHERE id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53'",
                "UPDATE depart_programme SET places_dispo = 1, statut = 'OPEN' WHERE id = 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d32'"
            };
            for (String sql : cleanups) {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.executeUpdate();
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE depart_programme SET date_depart = ?, heure_depart = '07:30:00', "
                            + "capacite_totale = 70, places_dispo = 20, statut = 'OPEN' WHERE id = 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31'")) {
                ps.setDate(1, java.sql.Date.valueOf(LocalDate.now(DOUALA).plusDays(1)));
                ps.executeUpdate();
            }
            return null;
        });
    }

    private static CertIdentity issueCert(CertIdentity issuer, String cn, boolean ca, String dns) throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("EC");
        gen.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair key = gen.generateKeyPair();
        X500Name subject = new X500Name("CN=" + cn);
        X500Name issuerName = issuer == null ? subject : new X500Name(issuer.cert().getSubjectX500Principal().getName());
        Instant now = Instant.now();
        JcaX509v3CertificateBuilder b = new JcaX509v3CertificateBuilder(
                issuerName, new BigInteger(120, new SecureRandom()).add(BigInteger.ONE),
                Date.from(now.minusSeconds(60)), Date.from(now.plusSeconds(3600)), subject, key.getPublic());
        b.addExtension(Extension.basicConstraints, true, new BasicConstraints(ca));
        b.addExtension(Extension.keyUsage, true, new KeyUsage(ca ? KeyUsage.keyCertSign : KeyUsage.digitalSignature));
        if (!ca) {
            b.addExtension(Extension.subjectAlternativeName, false,
                    new GeneralNames(new GeneralName(GeneralName.dNSName, dns)));
            b.addExtension(Extension.extendedKeyUsage, false, new ExtendedKeyUsage(KeyPurposeId.id_kp_serverAuth));
        }
        X509Certificate cert = new JcaX509CertificateConverter().getCertificate(b.build(
                new JcaContentSignerBuilder("SHA256withECDSA").build(issuer == null ? key.getPrivate() : issuer.key().getPrivate())));
        return new CertIdentity(key, cert);
    }

    @FunctionalInterface
    interface TestBody { void run() throws Exception; }

    private static void test(String name, TestBody body) throws Exception {
        body.run();
        passed++;
        System.out.println("PASS " + name);
    }

    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }
}
