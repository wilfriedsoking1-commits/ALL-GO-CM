package cm.allgo.server.repositories.pg;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.security.AccessPolicy;
import cm.allgo.security.AccessPolicy.Principal;
import cm.allgo.server.DbPool;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.BookingDetail;
import cm.allgo.server.model.DomainModels.BookingListRow;
import cm.allgo.server.model.DomainModels.ReceiptView;
import cm.allgo.server.model.DomainModels.RequestStatusView;
import cm.allgo.server.repositories.BookingRepository;
import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Implementation PostgreSQL JDBC atomique et idempotente de BookingRepository. */
public final class PgBookingRepository implements BookingRepository {
    private static final char[] REF_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private final SecureRandom random = new SecureRandom();
    private final DbPool pool;
    private final ZoneId zoneId;

    public PgBookingRepository(DbPool pool, ZoneId zoneId) {
        this.pool = pool;
        this.zoneId = zoneId;
    }

    @Override
    public BookingDetail createBookingAtomic(
            UUID userId,
            UUID requestId,
            String requestHash,
            UUID departureId,
            UUID tarifId,
            Instant now) {
        try {
            return pool.inTransaction(conn -> {
                // 1. Verifier d'abord l'idempotence persistante (meme utilisateur + meme requestId)
                Optional<BookingDetail> replay = findExistingResult(
                        conn, userId, requestId, "CREATE_BOOKING", requestHash);
                if (replay.isPresent()) {
                    return replay.get();
                }

                // 2. Verrouiller le depart (SELECT FOR UPDATE : empeche le surbooking derniere place)
                String depSql = "SELECT d.id, d.date_depart, d.heure_depart, d.places_dispo, d.statut, "
                        + "a.nom AS agency_name, e.nom AS operator_name, "
                        + "vo.nom AS origin_city, vd.nom AS dest_city "
                        + "FROM depart_programme d "
                        + "JOIN agence a ON a.id = d.agence_id "
                        + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                        + "JOIN trajet tr ON tr.id = d.trajet_id "
                        + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                        + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                        + "WHERE d.id = ? FOR UPDATE OF d";
                LocalDate depDate;
                LocalTime depTime;
                int placesDispo;
                String depStatut;
                String agencyName;
                String operatorName;
                String originCity;
                String destCity;
                try (PreparedStatement ps = conn.prepareStatement(depSql)) {
                    ps.setObject(1, departureId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new ServiceException(ErrorCode.NOT_FOUND, "Depart introuvable");
                        }
                        depDate = rs.getDate("date_depart").toLocalDate();
                        depTime = rs.getTime("heure_depart").toLocalTime();
                        placesDispo = rs.getInt("places_dispo");
                        depStatut = rs.getString("statut");
                        agencyName = rs.getString("agency_name");
                        operatorName = rs.getString("operator_name");
                        originCity = rs.getString("origin_city");
                        destCity = rs.getString("dest_city");
                    }
                }

                // 3. Verifier que le tarif appartient bien a ce depart (tarif.depart_id = departureId)
                String category;
                int priceXaf;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT categorie, prix_xaf FROM tarif WHERE id = ? AND depart_id = ?")) {
                    ps.setObject(1, tarifId);
                    ps.setObject(2, departureId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new ServiceException(ErrorCode.NOT_FOUND, "Tarif introuvable pour ce depart");
                        }
                        category = rs.getString("categorie");
                        priceXaf = rs.getInt("prix_xaf");
                    }
                }

                // 4. Verifier statut, horaire et capacite
                Instant departureAt = PgHelper.toUtcInstant(depDate, depTime, zoneId);
                if ("DEPARTED".equals(depStatut) || "CANCELLED".equals(depStatut) || departureAt.isBefore(now)) {
                    throw new ServiceException(ErrorCode.ALREADY_DEPARTED, "Depart deja passe ou annule");
                }
                if ("FULL".equals(depStatut) || placesDispo <= 0) {
                    throw new ServiceException(ErrorCode.NO_CAPACITY, "Aucune place disponible");
                }

                // 5. Decrement atomique
                String decSql = "UPDATE depart_programme "
                        + "SET places_dispo = places_dispo - 1, "
                        + "    statut = CASE WHEN places_dispo - 1 = 0 THEN 'FULL' ELSE statut END "
                        + "WHERE id = ? AND places_dispo > 0 AND statut = 'OPEN'";
                try (PreparedStatement ps = conn.prepareStatement(decSql)) {
                    ps.setObject(1, departureId);
                    if (ps.executeUpdate() == 0) {
                        throw new ServiceException(ErrorCode.NO_CAPACITY, "Aucune place disponible");
                    }
                }

                // 6. Charger le nom du passager et inserer la reservation + le billet
                String passengerName = loadPassengerDisplayName(conn, userId);
                UUID bookingId = UUID.randomUUID();
                String reference = generateReference();
                BookingDetail created = new BookingDetail(
                        bookingId, reference, departureId, tarifId, priceXaf,
                        departureAt, "CONFIRMED", now, null);

                String insRes = "INSERT INTO reservation "
                        + "(id, reference, user_id, depart_id, tarif_id, prix_xaf, "
                        + "date_depart_fige, statut, payment_state, created_at, request_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, 'CONFIRMED', 'UNPAID', ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(insRes)) {
                    ps.setObject(1, bookingId);
                    ps.setString(2, reference);
                    ps.setObject(3, userId);
                    ps.setObject(4, departureId);
                    ps.setObject(5, tarifId);
                    ps.setInt(6, priceXaf);
                    ps.setTimestamp(7, Timestamp.from(departureAt));
                    ps.setTimestamp(8, Timestamp.from(now));
                    ps.setObject(9, requestId);
                    ps.executeUpdate();
                }

                String receiptJson = PgHelper.serializeReceiptData(
                        reference, agencyName, operatorName, originCity, destCity,
                        departureAt, priceXaf, category, passengerName, "CONFIRMED", "UNPAID");
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO billet (id, reservation_id, data_structured, generated_at) "
                                + "VALUES (?, ?, ?::jsonb, ?)")) {
                    ps.setObject(1, UUID.randomUUID());
                    ps.setObject(2, bookingId);
                    ps.setString(3, receiptJson);
                    ps.setTimestamp(4, Timestamp.from(now));
                    ps.executeUpdate();
                }

                // 7. Persister le resultat pour l'idempotence future (meme apres redemarrage)
                storeResult(conn, userId, requestId, "CREATE_BOOKING", requestHash,
                        PgHelper.serializeBooking(created), now);

                return created;
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            if (PgHelper.isUniqueViolation(ex)) {
                return resolveConcurrentReplay(userId, requestId, "CREATE_BOOKING", requestHash);
            }
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public BookingDetail cancelBookingAtomic(
            Principal principal,
            UUID requestId,
            String requestHash,
            UUID bookingId,
            Instant now) {
        UUID actorId = PgHelper.parseUuidOrNotFound(principal.getUserId(), "Utilisateur introuvable");
        try {
            return pool.inTransaction(conn -> {
                Optional<BookingDetail> replay = findExistingResult(
                        conn, actorId, requestId, "CANCEL_BOOKING", requestHash);
                if (replay.isPresent()) {
                    return replay.get();
                }

                String lockSql = "SELECT r.id, r.reference, r.user_id, r.depart_id, r.tarif_id, "
                        + "r.prix_xaf, r.date_depart_fige, r.statut, r.created_at, r.cancelled_at, "
                        + "d.statut AS dep_statut, d.date_depart, d.heure_depart "
                        + "FROM reservation r "
                        + "JOIN depart_programme d ON d.id = r.depart_id "
                        + "WHERE r.id = ? FOR UPDATE OF r, d";

                String reference;
                UUID ownerId;
                UUID departId;
                UUID tarifId;
                int priceXaf;
                Instant departureAt;
                String rStatut;
                Instant createdAt;
                Instant cancelledAt;
                String depStatut;
                Instant realDepartureAt;

                try (PreparedStatement ps = conn.prepareStatement(lockSql)) {
                    ps.setObject(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new ServiceException(ErrorCode.NOT_FOUND, "Reservation introuvable");
                        }
                        reference = rs.getString("reference");
                        ownerId = (UUID) rs.getObject("user_id");
                        departId = (UUID) rs.getObject("depart_id");
                        tarifId = (UUID) rs.getObject("tarif_id");
                        priceXaf = rs.getInt("prix_xaf");
                        departureAt = PgHelper.toInstant(rs.getTimestamp("date_depart_fige"));
                        rStatut = rs.getString("statut");
                        createdAt = PgHelper.toInstant(rs.getTimestamp("created_at"));
                        cancelledAt = PgHelper.toInstant(rs.getTimestamp("cancelled_at"));
                        depStatut = rs.getString("dep_statut");
                        LocalDate depDate = rs.getDate("date_depart").toLocalDate();
                        LocalTime depTime = rs.getTime("heure_depart").toLocalTime();
                        realDepartureAt = PgHelper.toUtcInstant(depDate, depTime, zoneId);
                    }
                }

                if (!AccessPolicy.canCancelOwnBooking(principal, ownerId.toString())) {
                    throw new ServiceException(ErrorCode.FORBIDDEN, "Annulation refusee");
                }
                if ("DEPARTED".equals(rStatut) || "DEPARTED".equals(depStatut) || !realDepartureAt.isAfter(now)) {
                    throw new ServiceException(ErrorCode.ALREADY_DEPARTED, "Depart deja effectue");
                }

                if ("CANCELLED".equals(rStatut)) {
                    BookingDetail already = new BookingDetail(
                            bookingId, reference, departId, tarifId, priceXaf,
                            departureAt, "CANCELLED", createdAt,
                            cancelledAt != null ? cancelledAt : now);
                    storeResult(conn, actorId, requestId, "CANCEL_BOOKING", requestHash,
                            PgHelper.serializeBooking(already), now);
                    return already;
                }

                int updated;
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE reservation SET statut = 'CANCELLED', cancelled_at = ? "
                                + "WHERE id = ? AND statut = 'CONFIRMED'")) {
                    ps.setTimestamp(1, Timestamp.from(now));
                    ps.setObject(2, bookingId);
                    updated = ps.executeUpdate();
                }
                if (updated == 1) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE depart_programme "
                                    + "SET places_dispo = places_dispo + 1, "
                                    + "    statut = CASE WHEN statut = 'FULL' THEN 'OPEN' ELSE statut END "
                                    + "WHERE id = ? AND places_dispo < capacite_totale")) {
                        ps.setObject(1, departId);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE billet SET data_structured = jsonb_set(data_structured, '{status}', '\"CANCELLED\"'::jsonb) "
                                    + "WHERE reservation_id = ?")) {
                        ps.setObject(1, bookingId);
                        ps.executeUpdate();
                    }
                }

                BookingDetail result = new BookingDetail(
                        bookingId, reference, departId, tarifId, priceXaf,
                        departureAt, "CANCELLED", createdAt, now);
                storeResult(conn, actorId, requestId, "CANCEL_BOOKING", requestHash,
                        PgHelper.serializeBooking(result), now);
                return result;
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            if (PgHelper.isUniqueViolation(ex)) {
                return resolveConcurrentReplay(actorId, requestId, "CANCEL_BOOKING", requestHash);
            }
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public RequestStatusView getRequestStatus(UUID userId, UUID originalRequestId) {
        String sql = "SELECT action, result_json::text FROM request_results "
                + "WHERE user_id = ? AND request_id = ?";
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setObject(1, userId);
                    ps.setObject(2, originalRequestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            return new RequestStatusView("NOT_FOUND", null);
                        }
                        BookingDetail booking = PgHelper.deserializeBooking(rs.getString("result_json"));
                        return new RequestStatusView("COMPLETED", booking);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public List<BookingListRow> listMyBookings(
            UUID userId,
            Instant afterCreatedAt,
            UUID afterId,
            int limitPlusOne) {
        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.reference, r.depart_id, a.nom AS agency_name, "
                        + "vo.nom AS origin_city, vd.nom AS dest_city, "
                        + "r.date_depart_fige, r.prix_xaf, r.statut, r.created_at "
                        + "FROM reservation r "
                        + "JOIN depart_programme d ON d.id = r.depart_id "
                        + "JOIN agence a ON a.id = d.agence_id "
                        + "JOIN trajet tr ON tr.id = d.trajet_id "
                        + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                        + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                        + "WHERE r.user_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (afterCreatedAt != null && afterId != null) {
            sql.append(" AND (r.created_at < ? OR (r.created_at = ? AND r.id < ?))");
            Timestamp ts = Timestamp.from(afterCreatedAt);
            params.add(ts);
            params.add(ts);
            params.add(afterId);
        }
        sql.append(" ORDER BY r.created_at DESC, r.id DESC LIMIT ?");
        params.add(limitPlusOne);
        return queryBookingList(sql.toString(), params);
    }

    @Override
    public List<BookingListRow> listAdminBookings(
            UUID optionalAgencyId,
            Instant afterCreatedAt,
            UUID afterId,
            int limitPlusOne) {
        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.reference, r.depart_id, a.nom AS agency_name, "
                        + "vo.nom AS origin_city, vd.nom AS dest_city, "
                        + "r.date_depart_fige, r.prix_xaf, r.statut, r.created_at "
                        + "FROM reservation r "
                        + "JOIN depart_programme d ON d.id = r.depart_id "
                        + "JOIN agence a ON a.id = d.agence_id "
                        + "JOIN trajet tr ON tr.id = d.trajet_id "
                        + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                        + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                        + "WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (optionalAgencyId != null) {
            sql.append(" AND d.agence_id = ?");
            params.add(optionalAgencyId);
        }
        if (afterCreatedAt != null && afterId != null) {
            sql.append(" AND (r.created_at < ? OR (r.created_at = ? AND r.id < ?))");
            Timestamp ts = Timestamp.from(afterCreatedAt);
            params.add(ts);
            params.add(ts);
            params.add(afterId);
        }
        sql.append(" ORDER BY r.created_at DESC, r.id DESC LIMIT ?");
        params.add(limitPlusOne);
        return queryBookingList(sql.toString(), params);
    }

    @Override
    public ReceiptView getBookingReceipt(Principal principal, UUID bookingId) {
        String sql = "SELECT r.reference, r.user_id, d.agence_id, a.nom AS agency_name, "
                + "e.nom AS operator_name, vo.nom AS origin_city, vd.nom AS dest_city, "
                + "r.date_depart_fige, r.prix_xaf, t.categorie, u.display_name, "
                + "r.statut, r.payment_state, COALESCE(b.generated_at, r.created_at) AS issued_at "
                + "FROM reservation r "
                + "JOIN depart_programme d ON d.id = r.depart_id "
                + "JOIN agence a ON a.id = d.agence_id "
                + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                + "JOIN trajet tr ON tr.id = d.trajet_id "
                + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                + "JOIN tarif t ON t.id = r.tarif_id "
                + "JOIN users u ON u.id = r.user_id "
                + "LEFT JOIN billet b ON b.reservation_id = r.id "
                + "WHERE r.id = ?";
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setObject(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new ServiceException(ErrorCode.NOT_FOUND, "Reservation introuvable");
                        }
                        String ownerId = rs.getObject("user_id").toString();
                        String agencyId = rs.getObject("agence_id").toString();
                        if (!AccessPolicy.canReadBooking(principal, ownerId, agencyId)) {
                            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
                        }
                        return new ReceiptView(
                                rs.getString("reference"),
                                rs.getString("agency_name"),
                                rs.getString("operator_name"),
                                rs.getString("origin_city"),
                                rs.getString("dest_city"),
                                PgHelper.toInstant(rs.getTimestamp("date_depart_fige")),
                                rs.getInt("prix_xaf"),
                                rs.getString("categorie"),
                                rs.getString("display_name"),
                                rs.getString("statut"),
                                rs.getString("payment_state"),
                                PgHelper.toInstant(rs.getTimestamp("issued_at")));
                    }
                }
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    private Optional<BookingDetail> findExistingResult(
            java.sql.Connection conn,
            UUID userId,
            UUID requestId,
            String expectedAction,
            String requestHash) throws SQLException {
        String sql = "SELECT action, request_hash, result_json::text FROM request_results "
                + "WHERE user_id = ? AND request_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, userId);
            ps.setObject(2, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                String action = rs.getString("action");
                String hash = rs.getString("request_hash");
                if (!expectedAction.equals(action) || !requestHash.equals(hash)) {
                    throw new ServiceException(ErrorCode.REQUEST_ID_CONFLICT, "Conflit sur requestId");
                }
                return Optional.of(PgHelper.deserializeBooking(rs.getString("result_json")));
            }
        }
    }

    private BookingDetail resolveConcurrentReplay(
            UUID userId, UUID requestId, String expectedAction, String requestHash) {
        try {
            return pool.withConnection(conn -> findExistingResult(
                    conn, userId, requestId, expectedAction, requestHash)
                    .orElseThrow(() -> new ServiceException(ErrorCode.REQUEST_ID_CONFLICT, "Conflit sur requestId")));
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    private static void storeResult(
            java.sql.Connection conn,
            UUID userId,
            UUID requestId,
            String action,
            String requestHash,
            String resultJson,
            Instant now) throws SQLException {
        String sql = "INSERT INTO request_results (user_id, request_id, action, request_hash, result_json, created_at) "
                + "VALUES (?, ?, ?, ?, ?::jsonb, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, userId);
            ps.setObject(2, requestId);
            ps.setString(3, action);
            ps.setString(4, requestHash);
            ps.setString(5, resultJson);
            ps.setTimestamp(6, Timestamp.from(now));
            ps.executeUpdate();
        }
    }

    private static String loadPassengerDisplayName(java.sql.Connection conn, UUID userId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT display_name FROM users WHERE id = ?")) {
            ps.setObject(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString("display_name");
            }
        }
        throw new ServiceException(ErrorCode.UNAUTHENTICATED, "Utilisateur introuvable");
    }

    private List<BookingListRow> queryBookingList(String sql, List<Object> params) {
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                    List<BookingListRow> list = new ArrayList<>();
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            list.add(new BookingListRow(
                                    (UUID) rs.getObject("id"),
                                    rs.getString("reference"),
                                    (UUID) rs.getObject("depart_id"),
                                    rs.getString("agency_name"),
                                    rs.getString("origin_city"),
                                    rs.getString("dest_city"),
                                    PgHelper.toInstant(rs.getTimestamp("date_depart_fige")),
                                    rs.getInt("prix_xaf"),
                                    rs.getString("statut"),
                                    PgHelper.toInstant(rs.getTimestamp("created_at"))));
                        }
                    }
                    return list;
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    private String generateReference() {
        StringBuilder sb = new StringBuilder("ALLGO-");
        for (int i = 0; i < 6; i++) {
            sb.append(REF_ALPHABET[random.nextInt(REF_ALPHABET.length)]);
        }
        return sb.toString();
    }
}
