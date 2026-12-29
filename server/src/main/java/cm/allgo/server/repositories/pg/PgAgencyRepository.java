package cm.allgo.server.repositories.pg;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.security.LocationPolicy;
import cm.allgo.server.DbPool;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.AgencyView;
import cm.allgo.server.repositories.AgencyRepository;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Implementation PostgreSQL JDBC de AgencyRepository. */
public final class PgAgencyRepository implements AgencyRepository {
    private final DbPool pool;

    public PgAgencyRepository(DbPool pool) {
        this.pool = pool;
    }

    @Override
    public List<AgencyView> searchAgencies(
            String service,
            String city,
            String district,
            Double lat,
            Double lon,
            int offset,
            int limitPlusOne) {
        StringBuilder sql = new StringBuilder(
                "SELECT a.id, a.nom, e.nom AS operator_name, v.nom AS city_name, "
                        + "a.district, a.adresse, a.latitude, a.longitude, a.services, a.active "
                        + "FROM agence a "
                        + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                        + "JOIN ville v ON v.id = a.ville_id "
                        + "WHERE a.active = true");
        List<Object> params = new ArrayList<>();
        if (service != null) {
            sql.append(" AND ? = ANY(a.services)");
            params.add(service);
        }
        if (city != null) {
            sql.append(" AND LOWER(v.nom) = LOWER(?)");
            params.add(city.trim());
        }
        if (district != null) {
            sql.append(" AND LOWER(COALESCE(a.district, '')) = LOWER(?)");
            params.add(district.trim());
        }
        sql.append(" ORDER BY a.nom ASC, a.id ASC");

        try {
            List<AgencyView> all = pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    for (int i = 0; i < params.size(); i++) {
                        ps.setObject(i + 1, params.get(i));
                    }
                    List<AgencyView> rows = new ArrayList<>();
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            double aLat = rs.getDouble("latitude");
                            double aLon = rs.getDouble("longitude");
                            Double dist = (lat != null && lon != null)
                                    ? Math.round(LocationPolicy.distanceKm(lat, lon, aLat, aLon) * 100.0) / 100.0
                                    : null;
                            rows.add(mapAgency(rs, dist));
                        }
                    }
                    return rows;
                }
            });
            if (lat != null && lon != null) {
                all.sort(Comparator.comparing(AgencyView::distanceKm)
                        .thenComparing(AgencyView::agencyId));
            }
            if (offset >= all.size()) return List.of();
            int end = Math.min(all.size(), offset + limitPlusOne);
            return all.subList(offset, end);
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public Optional<AgencyView> getAgency(UUID agencyId) {
        String sql = "SELECT a.id, a.nom, e.nom AS operator_name, v.nom AS city_name, "
                + "a.district, a.adresse, a.latitude, a.longitude, a.services, a.active "
                + "FROM agence a "
                + "JOIN entreprise_transport e ON e.id = a.entreprise_id "
                + "JOIN ville v ON v.id = a.ville_id "
                + "WHERE a.id = ?";
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setObject(1, agencyId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) return Optional.empty();
                        return Optional.of(mapAgency(rs, null));
                    }
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public UUID createAgency(
            String name,
            String service,
            String city,
            String district,
            String address,
            double latitude,
            double longitude,
            String description,
            boolean active) {
        if (!LocationPolicy.valid(latitude, longitude)) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "Coordonnees invalides");
        }
        try {
            return pool.inTransaction(conn -> {
                UUID cityId = findOrThrowCity(conn, city);
                UUID entrepriseId = ensureDefaultCompany(conn, description);
                UUID agencyId = UUID.randomUUID();
                String sql = "INSERT INTO agence (id, entreprise_id, nom, ville_id, district, adresse, "
                        + "latitude, longitude, services, active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setObject(1, agencyId);
                    ps.setObject(2, entrepriseId);
                    ps.setString(3, name.trim());
                    ps.setObject(4, cityId);
                    ps.setString(5, district.trim());
                    ps.setString(6, address.trim());
                    ps.setDouble(7, latitude);
                    ps.setDouble(8, longitude);
                    ps.setArray(9, conn.createArrayOf("varchar", new String[]{service}));
                    ps.setBoolean(10, active);
                    ps.executeUpdate();
                }
                return agencyId;
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public AgencyView updateAgency(
            UUID agencyId,
            String name,
            String service,
            String city,
            String district,
            String address,
            Double latitude,
            Double longitude,
            String description,
            Boolean active) {
        if (latitude != null && longitude != null && !LocationPolicy.valid(latitude, longitude)) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "Coordonnees invalides");
        }
        try {
            pool.inTransaction(conn -> {
                try (PreparedStatement lock = conn.prepareStatement("SELECT id FROM agence WHERE id = ? FOR UPDATE")) {
                    lock.setObject(1, agencyId);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) throw new ServiceException(ErrorCode.NOT_FOUND, "Agence introuvable");
                    }
                }
                UUID cityId = city == null ? null : findOrThrowCity(conn, city);
                String sql = "UPDATE agence SET "
                        + "nom = COALESCE(?, nom), "
                        + "ville_id = COALESCE(?, ville_id), "
                        + "district = COALESCE(?, district), "
                        + "adresse = COALESCE(?, adresse), "
                        + "latitude = COALESCE(?, latitude), "
                        + "longitude = COALESCE(?, longitude), "
                        + "services = COALESCE(?, services), "
                        + "active = COALESCE(?, active) "
                        + "WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, name == null ? null : name.trim());
                    ps.setObject(2, cityId);
                    ps.setString(3, district == null ? null : district.trim());
                    ps.setString(4, address == null ? null : address.trim());
                    if (latitude != null && longitude != null) {
                        ps.setDouble(5, latitude);
                        ps.setDouble(6, longitude);
                    } else {
                        ps.setObject(5, null);
                        ps.setObject(6, null);
                    }
                    if (service != null) {
                        ps.setArray(7, conn.createArrayOf("varchar", new String[]{service}));
                    } else {
                        ps.setObject(7, null);
                    }
                    ps.setObject(8, active);
                    ps.setObject(9, agencyId);
                    ps.executeUpdate();
                }
                if (description != null) {
                    try (PreparedStatement updEnt = conn.prepareStatement(
                            "UPDATE entreprise_transport SET description = ? "
                                    + "WHERE id = (SELECT entreprise_id FROM agence WHERE id = ?)")) {
                        updEnt.setString(1, description);
                        updEnt.setObject(2, agencyId);
                        updEnt.executeUpdate();
                    }
                }
                return null;
            });
            return getAgency(agencyId).orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Agence introuvable"));
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    private static UUID findOrThrowCity(Connection conn, String cityName) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM ville WHERE LOWER(nom) = LOWER(?)")) {
            ps.setString(1, cityName.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return (UUID) rs.getObject("id");
            }
        }
        throw new ServiceException(ErrorCode.NOT_FOUND, "Ville inconnue");
    }

    private static UUID ensureDefaultCompany(Connection conn, String description) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id FROM entreprise_transport ORDER BY created_at ASC LIMIT 1")) {
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return (UUID) rs.getObject("id");
            }
        }
        UUID id = UUID.randomUUID();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO entreprise_transport (id, nom, description) VALUES (?, 'ALL GO Transport _DEMO', ?)")) {
            ps.setObject(1, id);
            ps.setString(2, description);
            ps.executeUpdate();
        }
        return id;
    }

    private static AgencyView mapAgency(ResultSet rs, Double distanceKm) throws SQLException {
        Array arr = rs.getArray("services");
        String[] services = arr == null ? new String[0] : (String[]) arr.getArray();
        return new AgencyView(
                (UUID) rs.getObject("id"),
                rs.getString("nom"),
                rs.getString("operator_name"),
                rs.getString("city_name"),
                rs.getString("district"),
                rs.getString("adresse"),
                rs.getDouble("latitude"),
                rs.getDouble("longitude"),
                Arrays.asList(services),
                distanceKm,
                rs.getBoolean("active"));
    }
}
