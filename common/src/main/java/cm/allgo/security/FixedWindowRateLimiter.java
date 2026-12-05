package cm.allgo.security;

import java.time.Duration;
import java.util.*;
import java.util.function.LongSupplier;

/** In-memory bounded limiter. Use both a global instance and a source-IP/account instance. */
public final class FixedWindowRateLimiter {
    private static final class Window {
        final long start;
        int count;
        Window(long start) { this.start = start; }
    }
    private final Map<String, Window> windows = new HashMap<>();
    private final int limit;
    private final int maxKeys;
    private final long period;
    private final LongSupplier ticker;

    public FixedWindowRateLimiter(int limit, Duration period, int maxKeys) {
        this(limit, period, maxKeys, System::nanoTime);
    }
    public FixedWindowRateLimiter(int limit, Duration period, int maxKeys, LongSupplier ticker) {
        Objects.requireNonNull(period);
        if (limit < 1 || limit > 100000 || maxKeys < 1 || maxKeys > 100000
                || period.isZero() || period.isNegative() || period.compareTo(Duration.ofHours(1)) > 0)
            throw new IllegalArgumentException("Invalid rate bounds");
        this.limit = limit; this.maxKeys = maxKeys; this.period = period.toNanos();
        this.ticker = Objects.requireNonNull(ticker);
    }

    /** Key from actual datagram source or validated identity, never arbitrary client-supplied IP. */
    public synchronized boolean tryAcquire(String key) {
        if (key == null || key.isEmpty() || key.length() > 128) return false;
        long now = ticker.getAsLong();
        Window window = windows.get(key);
        if (window != null && now - window.start >= period) { windows.remove(key); window = null; }
        if (window == null) {
            if (windows.size() >= maxKeys) windows.values().removeIf(w -> now - w.start >= period);
            if (windows.size() >= maxKeys) return false; // No eviction allowing an attacker to reset quotas.
            window = new Window(now); windows.put(key, window);
        }
        if (window.count >= limit) return false;
        window.count++;
        return true;
    }
}
