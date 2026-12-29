package cm.allgo.security;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;

/** Bounded, single-server in-memory sessions. Raw bearer tokens are never stored. */
public final class SessionStore implements AutoCloseable {
    private final Map<String, Entry> entries = new HashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;
    private final Duration ttl;
    private final int capacity;
    private boolean closed;

    public static final class Grant {
        private final String token;
        private final Instant expiresAt;
        private Grant(String token, Instant expiresAt) { this.token = token; this.expiresAt = expiresAt; }
        public String getToken() { return token; }
        public Instant getExpiresAt() { return expiresAt; }
        @Override public String toString() { return "SessionGrant[REDACTED]"; }
    }
    private static final class Entry {
        final AccessPolicy.Principal principal;
        final Instant expiry;
        Entry(AccessPolicy.Principal principal, Instant expiry) { this.principal = principal; this.expiry = expiry; }
    }

    public SessionStore() { this(Clock.systemUTC(), Duration.ofMinutes(30), 1024); }
    public SessionStore(Clock clock, Duration ttl, int capacity) {
        this.clock = Objects.requireNonNull(clock);
        this.ttl = Objects.requireNonNull(ttl);
        if (ttl.isNegative() || ttl.isZero() || ttl.compareTo(Duration.ofHours(8)) > 0
                || capacity < 1 || capacity > 100000) throw new IllegalArgumentException("Invalid session bounds");
        this.capacity = capacity;
    }

    /** Call only after server-side credential verification; never accept a principal from JSON. */
    public synchronized Grant issue(AccessPolicy.Principal principal) {
        Objects.requireNonNull(principal);
        if (closed) throw new IllegalStateException("Session store closed");
        Instant now = clock.instant();
        entries.values().removeIf(e -> !e.expiry.isAfter(now));
        if (entries.size() >= capacity) throw new IllegalStateException("Session capacity reached");
        String token;
        String hash;
        do {
            byte[] entropy = new byte[32];
            random.nextBytes(entropy);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
            Arrays.fill(entropy, (byte)0);
            hash = digest(token);
        } while (entries.containsKey(hash));
        Instant expiry = now.plus(ttl);
        entries.put(hash, new Entry(principal, expiry));
        return new Grant(token, expiry);
    }

    public synchronized Optional<AccessPolicy.Principal> find(String token) {
        if (closed || !validToken(token)) return Optional.empty();
        String hash = digest(token);
        Entry entry = entries.get(hash);
        if (entry == null) return Optional.empty();
        if (!entry.expiry.isAfter(clock.instant())) { entries.remove(hash); return Optional.empty(); }
        return Optional.of(entry.principal);
    }

    public synchronized void revoke(String token) {
        if (validToken(token)) entries.remove(digest(token));
    }

    /** Mandatory after disabling a user or changing their role/agency/password. */
    public synchronized void revokeUser(String userId) {
        Objects.requireNonNull(userId);
        entries.values().removeIf(e -> userId.equals(e.principal.getUserId()));
    }

    private static boolean validToken(String token) {
        return token != null && token.length() == 43 && token.matches("[A-Za-z0-9_-]{43}");
    }
    private static String digest(String token) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException unavailable) { throw new IllegalStateException(unavailable); }
    }
    @Override public synchronized void close() { closed = true; entries.clear(); }
}
