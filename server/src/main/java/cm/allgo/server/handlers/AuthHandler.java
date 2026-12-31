package cm.allgo.server.handlers;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.protocol.JsonProtocol.Request;
import cm.allgo.security.FixedWindowRateLimiter;
import cm.allgo.security.LoginService;
import cm.allgo.security.PasswordHasher;
import cm.allgo.security.SessionStore;
import cm.allgo.server.IdempotenceHasher;
import cm.allgo.server.ServiceException;
import cm.allgo.server.repositories.UserRepository;
import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Gere PING, REGISTER, LOGIN et LOGOUT avec limitation de debit et hachage PBKDF2. */
public final class AuthHandler {
    private final UserRepository users;
    private final SessionStore sessions;
    private final LoginService loginService;
    private final PasswordHasher hasher = new PasswordHasher();
    private final Clock clock;
    private final FixedWindowRateLimiter pingLimiter = new FixedWindowRateLimiter(120, Duration.ofMinutes(1), 4096);
    private final FixedWindowRateLimiter registerSourceLimiter = new FixedWindowRateLimiter(5, Duration.ofMinutes(1), 2048);
    private final FixedWindowRateLimiter registerGlobalLimiter = new FixedWindowRateLimiter(30, Duration.ofMinutes(1), 1);

    public AuthHandler(UserRepository users, SessionStore sessions, LoginService loginService, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.loginService = loginService;
        this.clock = clock;
    }

    public Map<String, Object> ping(InetAddress source) {
        String key = source == null ? "unknown" : source.getHostAddress();
        if (!pingLimiter.tryAcquire(key)) {
            throw new ServiceException(ErrorCode.RATE_LIMITED, "Trop de requetes PING");
        }
        return Map.of("serverTime", clock.instant().toString());
    }

    public Map<String, Object> register(Request req, InetAddress source) {
        String key = source == null ? "unknown" : source.getHostAddress();
        if (!registerGlobalLimiter.tryAcquire("register") || !registerSourceLimiter.tryAcquire(key)) {
            throw new ServiceException(ErrorCode.RATE_LIMITED, "Trop de tentatives d'inscription");
        }
        String rawEmail = HandlerHelper.str(req.getPayload(), "email");
        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        String displayName = HandlerHelper.str(req.getPayload(), "displayName").trim();
        if (displayName.isEmpty()) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "Nom affiche invalide");
        }

        char[] password = HandlerHelper.str(req.getPayload(), "password").toCharArray();
        try {
            UserRepository.RegistrationCrypto crypto = new UserRepository.RegistrationCrypto() {
                @Override
                public String newPasswordHash() {
                    return hasher.hash(password);
                }

                @Override
                public String idempotenceHash(String passwordHash) {
                    return IdempotenceHasher.hash(
                            req.getAction(),
                            Map.of(
                                    "email", normalizedEmail,
                                    "displayName", displayName,
                                    "passwordHash", passwordHash));
                }

                @Override
                public boolean matchesPassword(String existingPasswordHash) {
                    return hasher.verify(password, existingPasswordHash);
                }
            };
            UUID userId = users.registerTravelerIdempotent(
                    req.getId(), normalizedEmail, displayName, crypto);
            return Map.of("userId", userId.toString());
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public Map<String, Object> login(Request req, InetAddress source) {
        String email = HandlerHelper.str(req.getPayload(), "email");
        char[] password = HandlerHelper.str(req.getPayload(), "password").toCharArray();
        LoginService.Result result;
        try {
            result = loginService.login(email, password, source);
        } finally {
            Arrays.fill(password, '\0');
        }
        switch (result.getStatus()) {
            case SUCCESS -> {
                SessionStore.Grant grant = result.getGrant().orElseThrow();
                return Map.of(
                        "sessionToken", grant.getToken(),
                        "expiresAt", grant.getExpiresAt().toString());
            }
            case INVALID_CREDENTIALS ->
                throw new ServiceException(ErrorCode.UNAUTHENTICATED, "Identifiants invalides");
            case RATE_LIMITED ->
                throw new ServiceException(ErrorCode.RATE_LIMITED, "Trop de tentatives de connexion");
            case TEMPORARILY_UNAVAILABLE ->
                throw new ServiceException(ErrorCode.TEMPORARILY_UNAVAILABLE, "Service temporairement sature");
            default ->
                throw new ServiceException(ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    public Map<String, Object> logout(Request req) {
        sessions.revoke(req.getToken());
        return Map.of("loggedOut", true);
    }
}
