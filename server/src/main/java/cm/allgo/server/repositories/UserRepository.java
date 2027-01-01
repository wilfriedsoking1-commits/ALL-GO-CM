package cm.allgo.server.repositories;

import cm.allgo.security.LoginService;
import cm.allgo.server.model.DomainModels.UserAccount;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Acces aux utilisateurs et roles. */
public interface UserRepository extends LoginService.AccountRepository {
    interface RegistrationCrypto {
        String newPasswordHash();

        String idempotenceHash(String passwordHash);

        boolean matchesPassword(String existingPasswordHash);
    }

    Optional<UserAccount> findUserByNormalizedEmail(String email);

    Optional<UserAccount> findUserById(UUID userId);

    UUID registerTravelerIdempotent(
            UUID requestId,
            String normalizedEmail,
            String displayName,
            RegistrationCrypto crypto);

    List<UUID> assignAgencyManager(UUID userId, UUID agencyId);

    void setUserEnabled(UUID userId, boolean enabled);

    @Override
    default Optional<LoginService.Account> findByNormalizedEmail(String email) {
        return findUserByNormalizedEmail(email).map(u -> new LoginService.Account(
                u.passwordHash(),
                new cm.allgo.security.AccessPolicy.Principal(
                        u.id().toString(),
                        u.role(),
                        u.agencyId() == null ? null : u.agencyId().toString()),
                u.enabled()));
    }
}
