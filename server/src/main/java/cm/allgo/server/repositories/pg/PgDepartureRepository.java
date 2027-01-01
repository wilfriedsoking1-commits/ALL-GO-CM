package cm.allgo.server.repositories.pg;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.server.DbPool;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.AdminDepartureRow;
import cm.allgo.server.model.DomainModels.DepartureDetailView;
import cm.allgo.server.model.DomainModels.DepartureSearchRow;
import cm.allgo.server.model.DomainModels.OfferView;
import cm.allgo.server.model.DomainModels.TariffView;
import cm.allgo.server.repositories.DepartureRepository;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Implementation PostgreSQL JDBC de DepartureRepository. */
public final class PgDepartureRepository implements DepartureRepository {
    private final DbPool pool;
    private final ZoneId zoneId;

    public PgDepartureRepository(DbPool pool, ZoneId zoneId) {
        this.pool = pool;
        this.zoneId = zoneId;
    }

    @Override
    public List<DepartureSearchRow> searchTrajets(
            String originCity,
            String destCity,
            LocalDate date,
            Instant now,
            UUID afterDepartureId,
            UUID afterTarifId,
            int limitPlusOne) {
        StringBuilder sql = new StringBuilder(
                "SELECT d.id AS departure_id, t.id AS tarif_id, a.id AS agency_id, "
                        + "a.nom AS agency_name, e.nom AS operator_name, d.type_service, "
                        + "vo.nom AS origin_city, vd.nom AS dest_city, "
                        + "d.date_depart, d.heure_depart, t.prix_xaf, d.places_dispo, t.categorie "
                        + "FROM depart_programme d "
                        + "JOIN tarif t ON t.depart_id = d.id "
                        + "JOIN agence a ON a.id = d.agence_id "
                        + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                        + "JOIN trajet tr ON tr.id = d.trajet_id "
                        + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                        + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                        + "WHERE d.statut = 'OPEN' AND a.active = true AND d.places_dispo > 0 "
                        + "AND LOWER(vo.nom) = LOWER(?) AND LOWER(vd.nom) = LOWER(?)");
        List<Object> params = new ArrayList<>();
        params.add(originCity.trim());
        params.add(destCity.trim());
        appendNotDepartedFilter(sql, params, now);
        if (date != null) {
            sql.append(" AND d.date_depart = ?");
            params.add(Date.valueOf(date));
        }
        if (afterDepartureId != null && afterTarifId != null) {
            sql.append(" AND (d.id > ? OR (d.id = ? AND t.id > ?))");
            params.add(afterDepartureId);
            params.add(afterDepartureId);
            params.add(afterTarifId);
        }
        sql.append(" ORDER BY d.id ASC, t.id ASC LIMIT ?");
        params.add(limitPlusOne);
        return querySearchRows(sql.toString(), params);
    }

    @Override
    public List<DepartureSearchRow> searchDeparts(
            UUID agencyId,
            LocalDate date,
            Instant now,
            UUID afterDepartureId,
            UUID afterTarifId,
            int limitPlusOne) {
        StringBuilder sql = new StringBuilder(
                "SELECT d.id AS departure_id, t.id AS tarif_id, a.id AS agency_id, "
                        + "a.nom AS agency_name, e.nom AS operator_name, d.type_service, "
                        + "vo.nom AS origin_city, vd.nom AS dest_city, "
                        + "d.date_depart, d.heure_depart, t.prix_xaf, d.places_dispo, t.categorie "
                        + "FROM depart_programme d "
                        + "JOIN tarif t ON t.depart_id = d.id "
                        + "JOIN agence a ON a.id = d.agence_id "
                        + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                        + "JOIN trajet tr ON tr.id = d.trajet_id "
                        + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                        + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                        + "WHERE d.agence_id = ? AND d.statut = 'OPEN' AND a.active = true AND d.places_dispo > 0");
        List<Object> params = new ArrayList<>();
        params.add(agencyId);
        appendNotDepartedFilter(sql, params, now);
        if (date != null) {
            sql.append(" AND d.date_depart = ?");
            params.add(Date.valueOf(date));
        }
        if (afterDepartureId != null && afterTarifId != null) {
            sql.append(" AND (d.id > ? OR (d.id = ? AND t.id > ?))");
            params.add(afterDepartureId);
            params.add(afterDepartureId);
            params.add(afterTarifId);
        }
        sql.append(" ORDER BY d.id ASC, t.id ASC LIMIT ?");
        params.add(limitPlusOne);
        return querySearchRows(sql.toString(), params);
    }

    @Override
    public boolean agencyExists(UUID agencyId) {
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM agence WHERE id = ?")) {
                    ps.setObject(1, agencyId);
                    try (ResultSet rs = ps.executeQuery()) {
                        return rs.next();
                    }
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public List<AdminDepartureRow> listDeparts(
            UUID agencyId,
            LocalDate date,
            UUID afterDepartureId,
            int limitPlusOne) {
        StringBuilder sql = new StringBuilder(
                "SELECT d.id, d.agence_id, d.trajet_id, d.type_service, "
                        + "vo.nom AS origin_city, vd.nom AS dest_city, "
                        + "d.date_depart, d.heure_depart, d.capacite_totale, d.places_dispo, d.statut "
                        + "FROM depart_programme d "
                        + "JOIN trajet tr ON tr.id = d.trajet_id "
                        + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                        + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                        + "WHERE d.agence_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(agencyId);
        if (date != null) {
            sql.append(" AND d.date_depart = ?");
            params.add(Date.valueOf(date));
        }
        if (afterDepartureId != null) {
            sql.append(" AND d.id > ?");
            params.add(afterDepartureId);
        }
        sql.append(" ORDER BY d.id ASC LIMIT ?");
        params.add(limitPlusOne);

        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    for (int i = 0; i < params.size(); i++) {
                        ps.setObject(i + 1, params.get(i));
                    }
                    List<AdminDepartureRow> list = new ArrayList<>();
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            list.add(mapAdminDeparture(rs));
                        }
                    }
                    return list;
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public Optional<DepartureDetailView> getDepart(UUID departureId) {
        String depSql = "SELECT d.id, d.agence_id, a.nom AS agency_name, e.nom AS operator_name, "
                + "d.type_service, vo.nom AS origin_city, vd.nom AS dest_city, "
                + "d.date_depart, d.heure_depart, d.capacite_totale, d.places_dispo, d.statut "
                + "FROM depart_programme d "
                + "JOIN agence a ON a.id = d.agence_id "
                + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                + "JOIN trajet tr ON tr.id = d.trajet_id "
                + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                + "WHERE d.id = ?";
        String tarSql = "SELECT id, categorie, prix_xaf FROM tarif WHERE depart_id = ? ORDER BY id ASC";
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(depSql)) {
                    ps.setObject(1, departureId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) return Optional.empty();
                        LocalDate date = rs.getDate("date_depart").toLocalDate();
                        LocalTime time = rs.getTime("heure_depart").toLocalTime();
                        int remaining = rs.getInt("places_dispo");
                        List<TariffView> tariffs = new ArrayList<>();
                        try (PreparedStatement tps = conn.prepareStatement(tarSql)) {
                            tps.setObject(1, departureId);
                            try (ResultSet trs = tps.executeQuery()) {
                                while (trs.next()) {
                                    tariffs.add(new TariffView(
                                            (UUID) trs.getObject("id"),
                                            trs.getString("categorie"),
                                            trs.getInt("prix_xaf"),
                                            remaining));
                                }
                            }
                        }
                        return Optional.of(new DepartureDetailView(
                                (UUID) rs.getObject("id"),
                                (UUID) rs.getObject("agence_id"),
                                rs.getString("agency_name"),
                                rs.getString("operator_name"),
                                rs.getString("type_service"),
                                rs.getString("origin_city"),
                                rs.getString("dest_city"),
                                date,
                                time,
                                PgHelper.toUtcInstant(date, time, zoneId),
                                rs.getInt("capacite_totale"),
                                remaining,
                                rs.getString("statut"),
                                tariffs));
                    }
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public UUID createDepart(
            UUID agencyId,
            UUID trajetId,
            String service,
            LocalDate date,
            LocalTime time,
            int capacity) {
        try {
            return pool.inTransaction(conn -> {
                try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM agence WHERE id = ?")) {
                    ps.setObject(1, agencyId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new ServiceException(ErrorCode.NOT_FOUND, "Agence introuvable");
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM trajet WHERE id = ?")) {
                    ps.setObject(1, trajetId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new ServiceException(ErrorCode.NOT_FOUND, "Trajet introuvable");
                    }
                }
                UUID departureId = UUID.randomUUID();
                // places_dispo initialise explicitement a capacity (sinon DEFAULT 0 rend le depart invendable)
                String sql = "INSERT INTO depart_programme "
                        + "(id, agence_id, trajet_id, type_service, date_depart, heure_depart, "
                        + "capacite_totale, places_dispo, statut) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'OPEN')";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setObject(1, departureId);
                    ps.setObject(2, agencyId);
                    ps.setObject(3, trajetId);
                    ps.setString(4, service);
                    ps.setDate(5, Date.valueOf(date));
                    ps.setTime(6, Time.valueOf(time));
                    ps.setInt(7, capacity);
                    ps.setInt(8, capacity);
                    ps.executeUpdate();
                }
                return departureId;
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            if (PgHelper.isUniqueViolation(ex)) {
                throw new ServiceException(ErrorCode.BAD_REQUEST, "Un depart identique existe deja");
            }
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public AdminDepartureRow updateDepart(
            UUID departureId,
            LocalDate date,
            LocalTime time,
            Integer capacity) {
        try {
            return pool.inTransaction(conn -> {
                String lockSql = "SELECT d.id, d.agence_id, d.trajet_id, d.type_service, "
                        + "vo.nom AS origin_city, vd.nom AS dest_city, "
                        + "d.date_depart, d.heure_depart, d.capacite_totale, d.places_dispo, d.statut "
                        + "FROM depart_programme d "
                        + "JOIN trajet tr ON tr.id = d.trajet_id "
                        + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                        + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                        + "WHERE d.id = ? FOR UPDATE OF d";
                LocalDate curDate;
                LocalTime curTime;
                int curCap;
                int curDispo;
                String curStatut;
                try (PreparedStatement ps = conn.prepareStatement(lockSql)) {
                    ps.setObject(1, departureId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new ServiceException(ErrorCode.NOT_FOUND, "Depart introuvable");
                        curDate = rs.getDate("date_depart").toLocalDate();
                        curTime = rs.getTime("heure_depart").toLocalTime();
                        curCap = rs.getInt("capacite_totale");
                        curDispo = rs.getInt("places_dispo");
                        curStatut = rs.getString("statut");
                    }
                }
                LocalDate newDate = date != null ? date : curDate;
                LocalTime newTime = time != null ? time : curTime;
                int booked = curCap - curDispo;
                if (booked > 0 || hasReservation(conn, departureId)) {
                    throw new ServiceException(ErrorCode.BAD_REQUEST,
                            "Un depart deja reserve ne peut plus changer de date, heure ou capacite");
                }
                int newCap = capacity != null ? capacity : curCap;
                if (newCap < booked) {
                    throw new ServiceException(ErrorCode.BAD_REQUEST,
                            "Capacite inferieure aux places deja reservees");
                }
                int newDispo = newCap - booked;
                String newStatut = curStatut;
                if ("OPEN".equals(curStatut) && newDispo == 0) newStatut = "FULL";
                else if ("FULL".equals(curStatut) && newDispo > 0) newStatut = "OPEN";

                try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE depart_programme SET date_depart = ?, heure_depart = ?, "
                                + "capacite_totale = ?, places_dispo = ?, statut = ? WHERE id = ?")) {
                    upd.setDate(1, Date.valueOf(newDate));
                    upd.setTime(2, Time.valueOf(newTime));
                    upd.setInt(3, newCap);
                    upd.setInt(4, newDispo);
                    upd.setString(5, newStatut);
                    upd.setObject(6, departureId);
                    upd.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(lockSql.replace(" FOR UPDATE OF d", ""))) {
                    ps.setObject(1, departureId);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        return mapAdminDeparture(rs);
                    }
                }
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            if (PgHelper.isUniqueViolation(ex)) {
                throw new ServiceException(ErrorCode.BAD_REQUEST, "Conflit d'horaire sur l'agence");
            }
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public List<OfferView> searchOffersV1(
            String mode,
            String origin,
            String destination,
            LocalDate date,
            Instant now,
            UUID agencyId,
            UUID afterDepartureId,
            UUID afterTarifId,
            int limitPlusOne) {
        StringBuilder sql = new StringBuilder(
                "SELECT d.id AS departure_id, t.id AS tarif_id, d.type_service, "
                        + "vo.nom AS origin_city, vd.nom AS dest_city, "
                        + "d.date_depart, d.heure_depart, t.prix_xaf, d.places_dispo, "
                        + "e.nom AS operator_name, (d.statut = 'OPEN' AND a.active = true) AS is_active "
                        + "FROM depart_programme d "
                        + "JOIN tarif t ON t.depart_id = d.id "
                        + "JOIN agence a ON a.id = d.agence_id "
                        + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                        + "JOIN trajet tr ON tr.id = d.trajet_id "
                        + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                        + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                        + "WHERE d.statut = 'OPEN' AND a.active = true AND d.places_dispo > 0 "
                        + "AND d.type_service = ? AND LOWER(vo.nom) = LOWER(?) "
                        + "AND LOWER(vd.nom) = LOWER(?) AND d.date_depart = ?");
        List<Object> params = new ArrayList<>();
        params.add(mode);
        params.add(origin.trim());
        params.add(destination.trim());
        params.add(Date.valueOf(date));
        appendNotDepartedFilter(sql, params, now);
        if (agencyId != null) {
            sql.append(" AND d.agence_id = ?");
            params.add(agencyId);
        }
        if (afterDepartureId != null && afterTarifId != null) {
            sql.append(" AND (d.id > ? OR (d.id = ? AND t.id > ?))");
            params.add(afterDepartureId);
            params.add(afterDepartureId);
            params.add(afterTarifId);
        }
        sql.append(" ORDER BY d.id ASC, t.id ASC LIMIT ?");
        params.add(limitPlusOne);
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                    List<OfferView> rows = new ArrayList<>();
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            rows.add(mapOffer(rs));
                        }
                    }
                    return rows;
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public Optional<OfferView> getOfferV1(UUID offerId) {
        String sql = "SELECT d.id AS departure_id, d.type_service, vo.nom AS origin_city, "
                + "vd.nom AS dest_city, d.date_depart, d.heure_depart, "
                + "COALESCE((SELECT MIN(prix_xaf) FROM tarif WHERE depart_id = d.id), 0) AS prix_xaf, "
                + "d.places_dispo, e.nom AS operator_name, "
                + "(d.statut = 'OPEN' AND a.active = true) AS is_active "
                + "FROM depart_programme d "
                + "JOIN agence a ON a.id = d.agence_id "
                + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                + "JOIN trajet tr ON tr.id = d.trajet_id "
                + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                + "WHERE d.id = ?";
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setObject(1, offerId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) return Optional.empty();
                        return Optional.of(mapOffer(rs));
                    }
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public OfferView createOfferV1(
            UUID agencyId,
            String mode,
            String operator,
            String origin,
            String destination,
            Instant departureAt,
            int priceXaf,
            int capacity) {
        try {
            return pool.inTransaction(conn -> {
                UUID trajetId = findTrajetByCities(conn, origin, destination);
                ZonedDateTime local = departureAt.atZone(zoneId);
                UUID depId = UUID.randomUUID();
                String insDep = "INSERT INTO depart_programme "
                        + "(id, agence_id, trajet_id, type_service, date_depart, heure_depart, "
                        + "capacite_totale, places_dispo, statut) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'OPEN')";
                try (PreparedStatement ps = conn.prepareStatement(insDep)) {
                    ps.setObject(1, depId);
                    ps.setObject(2, agencyId);
                    ps.setObject(3, trajetId);
                    ps.setString(4, mode);
                    ps.setDate(5, Date.valueOf(local.toLocalDate()));
                    ps.setTime(6, Time.valueOf(local.toLocalTime()));
                    ps.setInt(7, capacity);
                    ps.setInt(8, capacity);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO tarif (id, depart_id, categorie, prix_xaf) VALUES (?, ?, 'STANDARD', ?)")) {
                    ps.setObject(1, UUID.randomUUID());
                    ps.setObject(2, depId);
                    ps.setInt(3, priceXaf);
                    ps.executeUpdate();
                }
                return new OfferView(depId, mode, origin, destination, departureAt, priceXaf, capacity, operator, true);
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            if (PgHelper.isUniqueViolation(ex)) {
                throw new ServiceException(ErrorCode.BAD_REQUEST, "Un depart identique existe deja");
            }
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public OfferView updateOfferV1(
            UUID offerId,
            String mode,
            String operator,
            String origin,
            String destination,
            Instant departureAt,
            Integer priceXaf,
            Integer capacity) {
        LocalDate d = departureAt == null ? null : departureAt.atZone(zoneId).toLocalDate();
        LocalTime t = departureAt == null ? null : departureAt.atZone(zoneId).toLocalTime();
        updateDepart(offerId, d, t, capacity);
        if (priceXaf != null) {
            try {
                pool.withConnection(conn -> {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE tarif SET prix_xaf = ? WHERE depart_id = ? AND categorie = 'STANDARD'")) {
                        ps.setInt(1, priceXaf);
                        ps.setObject(2, offerId);
                        ps.executeUpdate();
                    }
                    return null;
                });
            } catch (SQLException ex) {
                throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
            }
        }
        return getOfferV1(offerId).orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Offre introuvable"));
    }

    @Override
    public OfferView disableOfferV1(UUID offerId) {
        try {
            pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE depart_programme SET statut = 'CANCELLED' WHERE id = ?")) {
                    ps.setObject(1, offerId);
                    if (ps.executeUpdate() == 0) {
                        throw new ServiceException(ErrorCode.NOT_FOUND, "Offre introuvable");
                    }
                }
                return null;
            });
            return getOfferV1(offerId).orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Offre introuvable"));
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    private void appendNotDepartedFilter(StringBuilder sql, List<Object> params, Instant now) {
        ZonedDateTime zdt = ZonedDateTime.ofInstant(now, zoneId);
        Date today = Date.valueOf(zdt.toLocalDate());
        Time currentTime = Time.valueOf(zdt.toLocalTime());
        sql.append(" AND (d.date_depart > ? OR (d.date_depart = ? AND d.heure_depart > ?))");
        params.add(today);
        params.add(today);
        params.add(currentTime);
    }

    private static boolean hasReservation(java.sql.Connection conn, UUID departureId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM reservation WHERE depart_id = ? LIMIT 1")) {
            ps.setObject(1, departureId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static UUID findTrajetByCities(java.sql.Connection conn, String origin, String destination)
            throws SQLException {
        String sql = "SELECT tr.id FROM trajet tr "
                + "JOIN ville vo ON vo.id = tr.origine_ville_id "
                + "JOIN ville vd ON vd.id = tr.destination_ville_id "
                + "WHERE LOWER(vo.nom) = LOWER(?) AND LOWER(vd.nom) = LOWER(?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, origin.trim());
            ps.setString(2, destination.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return (UUID) rs.getObject("id");
            }
        }
        throw new ServiceException(ErrorCode.NOT_FOUND, "Trajet introuvable");
    }

    private List<DepartureSearchRow> querySearchRows(String sql, List<Object> params) {
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                    List<DepartureSearchRow> rows = new ArrayList<>();
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            LocalDate date = rs.getDate("date_depart").toLocalDate();
                            LocalTime time = rs.getTime("heure_depart").toLocalTime();
                            rows.add(new DepartureSearchRow(
                                    (UUID) rs.getObject("departure_id"),
                                    (UUID) rs.getObject("tarif_id"),
                                    (UUID) rs.getObject("agency_id"),
                                    rs.getString("agency_name"),
                                    rs.getString("operator_name"),
                                    rs.getString("type_service"),
                                    rs.getString("origin_city"),
                                    rs.getString("dest_city"),
                                    PgHelper.toUtcInstant(date, time, zoneId),
                                    rs.getInt("prix_xaf"),
                                    rs.getInt("places_dispo"),
                                    rs.getString("categorie")));
                        }
                    }
                    return rows;
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    private AdminDepartureRow mapAdminDeparture(ResultSet rs) throws SQLException {
        LocalDate date = rs.getDate("date_depart").toLocalDate();
        LocalTime time = rs.getTime("heure_depart").toLocalTime();
        return new AdminDepartureRow(
                (UUID) rs.getObject("id"),
                (UUID) rs.getObject("agence_id"),
                (UUID) rs.getObject("trajet_id"),
                rs.getString("type_service"),
                rs.getString("origin_city"),
                rs.getString("dest_city"),
                PgHelper.toUtcInstant(date, time, zoneId),
                date,
                time,
                rs.getInt("capacite_totale"),
                rs.getInt("places_dispo"),
                rs.getString("statut"));
    }

    private OfferView mapOffer(ResultSet rs) throws SQLException {
        LocalDate date = rs.getDate("date_depart").toLocalDate();
        LocalTime time = rs.getTime("heure_depart").toLocalTime();
        return new OfferView(
                (UUID) rs.getObject("departure_id"),
                rs.getString("type_service"),
                rs.getString("origin_city"),
                rs.getString("dest_city"),
                PgHelper.toUtcInstant(date, time, zoneId),
                rs.getInt("prix_xaf"),
                rs.getInt("places_dispo"),
                rs.getString("operator_name"),
                rs.getBoolean("is_active"));
    }
}
