package cm.allgo.server.repositories.pg;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.security.AccessPolicy.Role;
import cm.allgo.server.DbPool;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.UserAccount;
import cm.allgo.server.repositories.UserRepository;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Implementation PostgreSQL JDBC de UserRepository. */
public final class PgUserRepository implements UserRepository {
    private final DbPool pool;

    public PgUserRepository(DbPool pool) {
        this.pool = pool;
    }

    @Override
    public Optional<UserAccount> findUserByNormalizedEmail(String email) {
        String sql = "SELECT id, email, password_hash, display_name, role, agency_id, enabled "
                + "FROM users WHERE email = ?";
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, email);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) return Optional.empty();
                        return Optional.of(mapUser(rs));
                    }
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public Optional<UserAccount> findUserById(UUID userId) {
        String sql = "SELECT id, email, password_hash, display_name, role, agency_id, enabled "
                + "FROM users WHERE id = ?";
        try {
            return pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setObject(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) return Optional.empty();
                        return Optional.of(mapUser(rs));
                    }
                }
            });
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public UUID registerTravelerIdempotent(
            UUID requestId,
            String normalizedEmail,
            String displayName,
            RegistrationCrypto crypto) {
        try {
            return pool.inTransaction(conn -> {
                Optional<UUID> existing = findAndVerifyRegistration(conn, requestId, crypto);
                if (existing.isPresent()) {
                    return existing.get();
                }

                String checkEmail = "SELECT id FROM users WHERE email = ?";
                try (PreparedStatement ps = conn.prepareStatement(checkEmail)) {
                    ps.setString(1, normalizedEmail);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            throw new ServiceException(ErrorCode.BAD_REQUEST,
                                    "Un compte existe deja pour cet email");
                        }
                    }
                }

                String passwordHash = crypto.newPasswordHash();
                String requestHash = crypto.idempotenceHash(passwordHash);

                UUID newUserId = UUID.randomUUID();
                String insertUser = "INSERT INTO users (id, email, password_hash, display_name, role, agency_id, enabled) "
                        + "VALUES (?, ?, ?, ?, 'TRAVELER', NULL, true)";
                try (PreparedStatement ps = conn.prepareStatement(insertUser)) {
                    ps.setObject(1, newUserId);
                    ps.setString(2, normalizedEmail);
                    ps.setString(3, passwordHash);
                    ps.setString(4, displayName);
                    ps.executeUpdate();
                }

                String insertReq = "INSERT INTO registration_requests (request_id, email, request_hash, user_id) "
                        + "VALUES (?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(insertReq)) {
                    ps.setObject(1, requestId);
                    ps.setString(2, normalizedEmail);
                    ps.setString(3, requestHash);
                    ps.setObject(4, newUserId);
                    ps.executeUpdate();
                }
                return newUserId;
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            if (PgHelper.isUniqueViolation(ex)) {
                try {
                    Optional<UUID> replay = pool.withConnection(
                            conn -> findAndVerifyRegistration(conn, requestId, crypto));
                    if (replay.isPresent()) {
                        return replay.get();
                    }
                } catch (ServiceException replayConflict) {
                    throw replayConflict;
                } catch (SQLException ignored) {
                    // Fall through to generic BAD_REQUEST below.
                }
                throw new ServiceException(ErrorCode.BAD_REQUEST, "Inscription deja en cours ou email utilise");
            }
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    private static Optional<UUID> findAndVerifyRegistration(
            java.sql.Connection conn,
            UUID requestId,
            RegistrationCrypto crypto) throws SQLException {
        String checkReq = "SELECT r.request_hash, r.user_id, u.password_hash "
                + "FROM registration_requests r "
                + "JOIN users u ON u.id = r.user_id "
                + "WHERE r.request_id = ? FOR UPDATE OF r";
        try (PreparedStatement ps = conn.prepareStatement(checkReq)) {
            ps.setObject(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                String existingPasswordHash = rs.getString("password_hash");
                String existingRequestHash = rs.getString("request_hash");
                if (!crypto.matchesPassword(existingPasswordHash)
                        || !existingRequestHash.equals(crypto.idempotenceHash(existingPasswordHash))) {
                    throw new ServiceException(ErrorCode.REQUEST_ID_CONFLICT, "Conflit sur requestId");
                }
                return Optional.of((UUID) rs.getObject("user_id"));
            }
        }
    }

    @Override
    public List<UUID> assignAgencyManager(UUID userId, UUID agencyId) {
        try {
            return pool.inTransaction(conn -> {
                UUID previousLinkedManager;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT manager_user_id FROM agence WHERE id = ? FOR UPDATE")) {
                    ps.setObject(1, agencyId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new ServiceException(ErrorCode.NOT_FOUND, "Agence introuvable");
                        previousLinkedManager = (UUID) rs.getObject("manager_user_id");
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM users WHERE id = ? FOR UPDATE")) {
                    ps.setObject(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new ServiceException(ErrorCode.NOT_FOUND, "Utilisateur introuvable");
                    }
                }

                Set<UUID> revoked = new LinkedHashSet<>();
                if (previousLinkedManager != null && !previousLinkedManager.equals(userId)) {
                    revoked.add(previousLinkedManager);
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id FROM users WHERE agency_id = ? AND role = 'AGENCY_MANAGER' AND id <> ? FOR UPDATE")) {
                    ps.setObject(1, agencyId);
                    ps.setObject(2, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            revoked.add((UUID) rs.getObject("id"));
                        }
                    }
                }

                for (UUID oldManagerId : revoked) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE agence SET manager_user_id = NULL WHERE manager_user_id = ?")) {
                        ps.setObject(1, oldManagerId);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE users SET role = 'TRAVELER', agency_id = NULL WHERE id = ? AND role = 'AGENCY_MANAGER'")) {
                        ps.setObject(1, oldManagerId);
                        ps.executeUpdate();
                    }
                }

                // Detacher toute ancienne agence geree par le manager promu afin de garantir 1 seul agency_id actif
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE agence SET manager_user_id = NULL WHERE manager_user_id = ? AND id <> ?")) {
                    ps.setObject(1, userId);
                    ps.setObject(2, agencyId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET role = 'AGENCY_MANAGER', agency_id = ? WHERE id = ?")) {
                    ps.setObject(1, agencyId);
                    ps.setObject(2, userId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE agence SET manager_user_id = ? WHERE id = ?")) {
                    ps.setObject(1, userId);
                    ps.setObject(2, agencyId);
                    ps.executeUpdate();
                }
                return new ArrayList<>(revoked);
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    @Override
    public void setUserEnabled(UUID userId, boolean enabled) {
        try {
            pool.withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET enabled = ? WHERE id = ?")) {
                    ps.setBoolean(1, enabled);
                    ps.setObject(2, userId);
                    if (ps.executeUpdate() == 0) {
                        throw new ServiceException(ErrorCode.NOT_FOUND, "Utilisateur introuvable");
                    }
                    return null;
                }
            });
        } catch (ServiceException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    private static UserAccount mapUser(ResultSet rs) throws SQLException {
        return new UserAccount(
                (UUID) rs.getObject("id"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("display_name"),
                Role.valueOf(rs.getString("role")),
                (UUID) rs.getObject("agency_id"),
                rs.getBoolean("enabled"));
    }
}
