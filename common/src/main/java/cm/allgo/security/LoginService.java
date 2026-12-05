package cm.allgo.security;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;

/** Server-side orchestration; expose only through authenticated DTLS transport. */
public final class LoginService {
    public interface AccountRepository {
        Optional<Account> findByNormalizedEmail(String email);
    }
    public static final class Account {
        final String passwordRecord;
        final AccessPolicy.Principal principal;
        final boolean enabled;
        public Account(String passwordRecord, AccessPolicy.Principal principal, boolean enabled) {
            this.passwordRecord = Objects.requireNonNull(passwordRecord);
            this.principal = Objects.requireNonNull(principal);
            this.enabled = enabled;
        }
    }
    public enum Status { SUCCESS, INVALID_CREDENTIALS, RATE_LIMITED, TEMPORARILY_UNAVAILABLE }
    public static final class Result {
        private final Status status;
        private final SessionStore.Grant grant;
        private Result(Status status, SessionStore.Grant grant) { this.status = status; this.grant = grant; }
        public Status getStatus() { return status; }
        public Optional<SessionStore.Grant> getGrant() { return Optional.ofNullable(grant); }
        @Override public String toString() { return "LoginResult[" + status + "]"; }
    }

    // Public test password fixture, NOT an account: equal KDF work for unknown accounts.
    private static final String DUMMY = "pbkdf2-sha256$600000$AAECAwQFBgcICQoLDA0ODw==$PwcSV13peW5AC4DGr5SwoLKFg9gebajA1/7Kk9BtI24=";
    private final AccountRepository repository;
    private final SessionStore sessions;
    private final PasswordHasher hasher = new PasswordHasher();
    private final FixedWindowRateLimiter global = new FixedWindowRateLimiter(60, Duration.ofMinutes(1), 1);
    private final FixedWindowRateLimiter sources = new FixedWindowRateLimiter(10, Duration.ofMinutes(1), 2048);
    private final FixedWindowRateLimiter accounts = new FixedWindowRateLimiter(5, Duration.ofMinutes(1), 2048);
    private final Semaphore expensiveWork = new Semaphore(2);

    public LoginService(AccountRepository repository, SessionStore sessions) {
        this.repository = Objects.requireNonNull(repository);
        this.sessions = Objects.requireNonNull(sessions);
    }

    /** source MUST be the datagram address, not an IP field from the client's JSON. */
    public Result login(String email, char[] password, InetAddress source) {
        if (source == null || !global.tryAcquire("login") || !sources.tryAcquire(source.getHostAddress()))
            return new Result(Status.RATE_LIMITED, null);
        if (email == null || email.length() > 254 || password == null
                || password.length < 1 || password.length > 128)
            return new Result(Status.INVALID_CREDENTIALS, null);
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || !accounts.tryAcquire(accountKey(normalized)))
            return new Result(Status.RATE_LIMITED, null);
        if (!expensiveWork.tryAcquire()) return new Result(Status.TEMPORARILY_UNAVAILABLE, null);
        try {
            Optional<Account> found = repository.findByNormalizedEmail(normalized);
            boolean verified = hasher.verify(password, found.map(a -> a.passwordRecord).orElse(DUMMY));
            if (found.isEmpty() || !verified || !found.get().enabled)
                return new Result(Status.INVALID_CREDENTIALS, null);
            try { return new Result(Status.SUCCESS, sessions.issue(found.get().principal)); }
            catch (IllegalStateException capacityOrClosed) { return new Result(Status.TEMPORARILY_UNAVAILABLE, null); }
        } finally { expensiveWork.release(); }
    }

    private static String accountKey(String email) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
                .digest(email.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException unavailable) { throw new IllegalStateException(unavailable); }
    }
}
