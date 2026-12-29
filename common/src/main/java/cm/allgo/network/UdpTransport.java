package cm.allgo.network;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.*;
import java.util.*;

/** Blocking, bounded UDP transport. Not encryption, authentication or server idempotency. */
public final class UdpTransport implements AutoCloseable {
    public static final int MAX_BYTES = 1200;
    private final InetSocketAddress server;
    private final int[] waits;
    private final Set<DatagramSocket> active = new HashSet<>();
    private boolean closed;

    /** Implement with a real JSON parser: verify v, requestId and response envelope. */
    public interface ResponseMatcher {
        boolean matches(UUID expectedId, byte[] response);
    }

    public static final class UnknownOutcomeException extends IOException {
        private static final long serialVersionUID = 1L;
        private final UUID requestId;
        public UnknownOutcomeException(UUID requestId) {
            super("No valid response: operation outcome unknown; check its status");
            this.requestId = requestId;
        }
        public UUID getRequestId() { return requestId; }
    }

    public UdpTransport(InetSocketAddress server) {
        this(server, new int[]{1000, 2000, 4000});
    }

    /** Custom deadlines support fast deterministic tests. At most three transmissions. */
    public UdpTransport(InetSocketAddress server, int[] waitsMillis) {
        this.server = Objects.requireNonNull(server, "server");
        if (server.isUnresolved() || server.getPort() < 1)
            throw new IllegalArgumentException("Resolved address and port 1..65535 required");
        Objects.requireNonNull(waitsMillis, "waitsMillis");
        if (waitsMillis.length < 1 || waitsMillis.length > 3)
            throw new IllegalArgumentException("One to three attempts required");
        waits = waitsMillis.clone();
        for (int wait : waits) if (wait < 1 || wait > 10000)
            throw new IllegalArgumentException("Wait must be 1..10000 ms");
    }

    /**
     * Encode once before calling. Reuse BOTH id and exact payload for a resumed mutation.
     * Run off Android's UI thread. Returned bytes are validated by the caller's matcher.
     * Closing this transport cancels outstanding calls; each call owns its own socket.
     */
    public byte[] exchange(UUID requestId, byte[] payload, ResponseMatcher matcher) throws IOException {
        Objects.requireNonNull(requestId, "requestId");
        Objects.requireNonNull(matcher, "matcher");
        Objects.requireNonNull(payload, "payload");
        if (payload.length == 0 || payload.length > MAX_BYTES)
            throw new IllegalArgumentException("Payload must contain 1..1200 bytes");
        final byte[] request = payload.clone();
        checkInterrupted();
        final DatagramSocket socket;
        synchronized (this) {
            if (closed) throw new SocketException("Transport closed");
            socket = new DatagramSocket();
            active.add(socket);
        }
        try {
            socket.connect(server); // Filters foreign endpoints, but does NOT authenticate the server.
            for (int wait : waits) {
                checkInterrupted();
                socket.send(new DatagramPacket(request, request.length));
                long deadline = System.nanoTime() + wait * 1_000_000L;
                while (true) {
                    checkInterrupted();
                    long remaining = deadline - System.nanoTime();
                    if (remaining <= 0) break;
                    // Poll for cancellation; receiving junk never resets the absolute deadline.
                    socket.setSoTimeout((int)Math.max(1, Math.min(100, (remaining + 999999L) / 1000000L)));
                    byte[] buffer = new byte[MAX_BYTES + 1];
                    DatagramPacket response = new DatagramPacket(buffer, buffer.length);
                    try { socket.receive(response); }
                    catch (SocketTimeoutException timeout) { continue; }
                    if (response.getLength() == 0 || response.getLength() > MAX_BYTES) continue;
                    byte[] bytes = Arrays.copyOf(response.getData(), response.getLength());
                    if (matcher.matches(requestId, bytes)) return bytes;
                }
            }
            throw new UnknownOutcomeException(requestId);
        } finally {
            socket.close();
            synchronized (this) { active.remove(socket); }
        }
    }

    private static void checkInterrupted() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted())
            throw new InterruptedIOException("UDP operation cancelled; outcome may be unknown");
    }

    @Override public synchronized void close() {
        closed = true;
        for (DatagramSocket socket : active) socket.close();
        active.clear();
    }
}
