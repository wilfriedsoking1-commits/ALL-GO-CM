package cm.allgo.dtls;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.bouncycastle.crypto.util.PrivateKeyFactory;
import org.bouncycastle.tls.CipherSuite;
import org.bouncycastle.tls.DTLSServerProtocol;
import org.bouncycastle.tls.DTLSTransport;
import org.bouncycastle.tls.DTLSVerifier;
import org.bouncycastle.tls.DatagramSender;
import org.bouncycastle.tls.DatagramTransport;
import org.bouncycastle.tls.DefaultTlsServer;
import org.bouncycastle.tls.HashAlgorithm;
import org.bouncycastle.tls.ProtocolVersion;
import org.bouncycastle.tls.RenegotiationPolicy;
import org.bouncycastle.tls.SignatureAlgorithm;
import org.bouncycastle.tls.SignatureAndHashAlgorithm;
import org.bouncycastle.tls.TlsCredentialedSigner;
import org.bouncycastle.tls.crypto.TlsCryptoParameters;
import org.bouncycastle.tls.crypto.impl.bc.BcDefaultTlsCredentialedSigner;
import org.bouncycastle.tls.crypto.impl.bc.BcTlsCrypto;

/**
 * Bounded multi-peer DTLS 1.2 listener: the transport preparation of S01.
 *
 * <p>One channel per peer address/port, at most {@code maxChannels} simultaneous channels,
 * at most {@code maxPending} concurrent handshakes, the HelloVerifyRequest cookie verified
 * before any handshake state is allocated, an inactivity expiry per channel and bounded
 * per-peer inbound queues. No plaintext fallback: a datagram that is not a valid DTLS
 * record never reaches {@link MessageHandler}.
 *
 * <p>The handler runs on the channel thread and may call {@link #send(InetSocketAddress, byte[])}
 * directly. {@code send} is serialised with the channel read loop and can wait up to the
 * poll interval (default 200 ms). Application messages are bounded to 1..1200 bytes.
 *
 * <p>This class is a transport preparation. Dispatch JSON, sessions, roles, SQL and
 * booking idempotency remain the business server's responsibility (M2/B06).
 */
public final class DtlsMultiServer implements AutoCloseable {
    public static final int MAX_APPLICATION_BYTES = 1200;
    public static final int DEFAULT_MAX_CHANNELS = 32;
    public static final int DEFAULT_MAX_PENDING = 8;
    public static final int DEFAULT_HANDSHAKE_MILLIS = 5000;
    public static final int DEFAULT_INACTIVITY_MILLIS = 600000;
    private static final int WIRE_LIMIT = 1280;
    private static final int INBOX_CAPACITY = 128;
    private static final int[] CIPHERS = {CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256};

    /** Called once per validated application message, on the channel's thread. */
    public interface MessageHandler {
        void onMessage(Peer peer, byte[] message, DtlsMultiServer server) throws Exception;
    }

    /** An authenticated transport peer. Not a user account: LoginService still decides identity. */
    public static final class Peer {
        private final InetSocketAddress address;
        Peer(InetSocketAddress address) {this.address = address;}
        public InetSocketAddress address() {return address;}
        @Override public String toString() {return "Peer[" + address + "]";}
    }

    private enum Phase {PENDING, OPEN, CLOSED}

    private final class PeerState {
        final InetSocketAddress address;
        final ArrayBlockingQueue<byte[]> inbox = new ArrayBlockingQueue<>(INBOX_CAPACITY);
        final Object io = new Object(); // Serialises DTLS send/receive on one channel.
        volatile DTLSTransport dtls;
        volatile Phase phase = Phase.PENDING;
        volatile long lastActivity = System.nanoTime();
        PeerState(InetSocketAddress address) {this.address = address;}
    }

    private final DatagramSocket socket;
    private final X509Certificate certificate;
    private final PrivateKey privateKey;
    private final MessageHandler handler;
    private final int maxChannels;
    private final int maxPending;
    private final int handshakeMillis;
    private final int inactivityMillis;
    private final int pollMillis;
    private final BcTlsCrypto crypto = new BcTlsCrypto(new SecureRandom());
    private final Object lock = new Object();
    private final Map<InetSocketAddress, PeerState> peers = new LinkedHashMap<>();
    private final AtomicInteger open = new AtomicInteger();
    private final AtomicInteger pending = new AtomicInteger();
    private final AtomicInteger refusedPeers = new AtomicInteger();
    private final AtomicInteger droppedDatagrams = new AtomicInteger();
    private final Thread reader;
    private volatile boolean closed;

    /** Starts the listener immediately. The caller keeps ownership of {@code socket}. */
    public DtlsMultiServer(DatagramSocket socket, X509Certificate certificate, PrivateKey privateKey,
            MessageHandler handler, int maxChannels, int maxPending, int handshakeMillis,
            int inactivityMillis) {
        this(socket, certificate, privateKey, handler, maxChannels, maxPending,
                handshakeMillis, inactivityMillis, 200);
    }

    DtlsMultiServer(DatagramSocket socket, X509Certificate certificate, PrivateKey privateKey,
            MessageHandler handler, int maxChannels, int maxPending, int handshakeMillis,
            int inactivityMillis, int pollMillis) {
        this.socket = Objects.requireNonNull(socket, "socket");
        this.certificate = Objects.requireNonNull(certificate, "certificate");
        this.privateKey = Objects.requireNonNull(privateKey, "privateKey");
        this.handler = Objects.requireNonNull(handler, "handler");
        if (!socket.isBound() || socket.isConnected())
            throw new IllegalArgumentException("Bound, unconnected socket required");
        if (maxChannels < 1 || maxChannels > 128) throw new IllegalArgumentException("maxChannels 1..128");
        if (maxPending < 1 || maxPending > 32) throw new IllegalArgumentException("maxPending 1..32");
        if (handshakeMillis < 1 || handshakeMillis > 60000) throw new IllegalArgumentException("handshakeMillis 1..60000");
        if (inactivityMillis < 100 || inactivityMillis > 3600000) throw new IllegalArgumentException("inactivityMillis 100..3600000");
        if (pollMillis < 10 || pollMillis > 1000) throw new IllegalArgumentException("pollMillis 10..1000");
        this.maxChannels = maxChannels;
        this.maxPending = maxPending;
        this.handshakeMillis = handshakeMillis;
        this.inactivityMillis = inactivityMillis;
        this.pollMillis = pollMillis;
        this.reader = new Thread(this::readLoop, "dtls-multi-reader");
        this.reader.setDaemon(true);
        this.reader.start();
    }

    /** Default bounds: 32 channels, 8 pending handshakes, 5 s cookie wait, 10 min inactivity. */
    public static DtlsMultiServer open(DatagramSocket socket, X509Certificate certificate,
            PrivateKey privateKey, MessageHandler handler) {
        return new DtlsMultiServer(socket, certificate, privateKey, handler,
                DEFAULT_MAX_CHANNELS, DEFAULT_MAX_PENDING, DEFAULT_HANDSHAKE_MILLIS,
                DEFAULT_INACTIVITY_MILLIS);
    }

    public int channels() {return open.get();}
    public int pendingHandshakes() {return pending.get();}
    public long refusedPeers() {return refusedPeers.get();}
    public long droppedDatagrams() {return droppedDatagrams.get();}
    public boolean isClosed() {return closed;}

    /** Encrypted reply to one open channel. Never sends plaintext and never resizes silently. */
    public void send(InetSocketAddress address, byte[] message) throws IOException {
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(message, "message");
        if (message.length < 1 || message.length > MAX_APPLICATION_BYTES)
            throw new IllegalArgumentException("Application message must fit 1..1200 bytes");
        PeerState state;
        synchronized (lock) {state = peers.get(address);}
        if (state == null || state.dtls == null || state.phase != Phase.OPEN)
            throw new IOException("No established channel for this peer");
        synchronized (state.io) {state.dtls.send(message, 0, message.length);}
    }

    private void readLoop() {
        byte[] buffer = new byte[WIRE_LIMIT + 1];
        while (!closed) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(packet);
            } catch (IOException failure) {
                if (closed) return;
                close(); // A broken listener must not spin on a dead socket.
                return;
            }
            int length = packet.getLength();
            if (length <= 0 || length > WIRE_LIMIT) {droppedDatagrams.incrementAndGet(); continue;}
            if (!(packet.getSocketAddress() instanceof InetSocketAddress peer)) continue;
            dispatch(peer, Arrays.copyOf(packet.getData(), length));
        }
    }

    private void dispatch(InetSocketAddress address, byte[] datagram) {
        PeerState state;
        boolean created = false;
        synchronized (lock) {
            if (closed) return;
            state = peers.get(address);
            if (state == null) {
                // Bounds are checked before allocating any handshake state for an unverified peer.
                if (open.get() >= maxChannels || pending.get() >= maxPending) {
                    refusedPeers.incrementAndGet();
                    return;
                }
                state = new PeerState(address);
                peers.put(address, state);
                pending.incrementAndGet();
                created = true;
            }
        }
        if (!state.inbox.offer(datagram)) droppedDatagrams.incrementAndGet();
        if (created) startHandshake(state);
    }

    private void startHandshake(PeerState state) {
        Thread thread = new Thread(() -> handshake(state), "dtls-pair-" + state.address.getPort());
        thread.setDaemon(true);
        thread.start();
    }

    private void handshake(PeerState state) {
        try {
            DTLSVerifier verifier = new DTLSVerifier(crypto);
            byte[] identity = identity(state.address);
            long deadline = System.nanoTime() + handshakeMillis * 1_000_000L;
            DTLSRequestRecord verified = null;
            while (verified == null) {
                long remaining = (deadline - System.nanoTime()) / 1_000_000L;
                if (remaining <= 0) throw new SocketTimeoutException("DTLS cookie deadline expired");
                byte[] record = state.inbox.poll(remaining, TimeUnit.MILLISECONDS);
                if (record == null) throw new SocketTimeoutException("DTLS cookie deadline expired");
                verified = verify(verifier, identity, record, state);
            }
            DTLSTransport dtls;
            synchronized (state.io) {
                dtls = new DTLSServerProtocol().accept(
                        new TlsServerConfig(crypto, certificate, privateKey),
                        new PeerTransport(state), verified.request());
            }
            synchronized (lock) {
                if (state.phase != Phase.PENDING || closed) {
                    try {dtls.close();} catch (IOException alreadyClosed) { /* closing */ }
                    return;
                }
                state.dtls = dtls;
                state.phase = Phase.OPEN;
                state.lastActivity = System.nanoTime();
                pending.decrementAndGet();
                open.incrementAndGet();
            }
            serve(state, dtls);
        } catch (Exception failure) {
            closePeer(state);
        }
    }

    private DTLSRequestRecord verify(DTLSVerifier verifier, byte[] identity, byte[] record, PeerState state)
            throws IOException {
        org.bouncycastle.tls.DTLSRequest request = verifier.verifyRequest(identity, record, 0, record.length,
                new DatagramSender() {
                    public int getSendLimit() {return WIRE_LIMIT;}
                    public void send(byte[] buffer, int offset, int length) throws IOException {
                        socket.send(new DatagramPacket(buffer, offset, length, state.address));
                    }
                });
        return request == null ? null : new DTLSRequestRecord(request);
    }

    private void serve(PeerState state, DTLSTransport dtls) {
        byte[] buffer = new byte[MAX_APPLICATION_BYTES + 1];
        try {
            while (!closed && state.phase == Phase.OPEN) {
                long limit = inactivityMillis * 1_000_000L;
                long idle = System.nanoTime() - state.lastActivity;
                if (idle >= limit) break; // Inactivity expiry, not a protocol failure.
                int poll = (int) Math.max(1, Math.min(pollMillis, (limit - idle + 999_999L) / 1_000_000L));
                int length;
                synchronized (state.io) {
                    if (state.phase != Phase.OPEN) break;
                    length = dtls.receive(buffer, 0, buffer.length, poll);
                }
                if (length < 0) continue; // Timeout: re-check inactivity and shutdown.
                state.lastActivity = System.nanoTime();
                if (length == 0) continue; // Handshake or alert record, no application data.
                if (length > MAX_APPLICATION_BYTES) continue; // Bounded, never escalated.
                handler.onMessage(new Peer(state.address), Arrays.copyOf(buffer, length), this);
            }
        } catch (Exception failure) {
            // Closed transport, alert, or a failing handler: this peer only is dropped.
        } finally {
            closePeer(state);
        }
    }

    private void closePeer(PeerState state) {
        DTLSTransport dtls;
        synchronized (lock) {
            if (state.phase == Phase.CLOSED) return;
            Phase previous = state.phase;
            state.phase = Phase.CLOSED;
            peers.remove(state.address);
            if (previous == Phase.PENDING) pending.decrementAndGet();
            else open.decrementAndGet();
            dtls = state.dtls;
            state.dtls = null;
        }
        state.inbox.clear();
        if (dtls != null) {
            try {dtls.close();} catch (IOException alreadyClosed) { /* local closure */ }
        }
    }

    @Override public void close() {
        List<PeerState> current;
        synchronized (lock) {
            if (closed) return;
            closed = true;
            current = new ArrayList<>(peers.values());
        }
        socket.close();
        for (PeerState state : current) closePeer(state);
        try {reader.join(2000);} catch (InterruptedException interrupted) {Thread.currentThread().interrupt();}
    }

    private static byte[] identity(InetSocketAddress address) {
        byte[] ip = address.getAddress().getAddress();
        return ByteBuffer.allocate(ip.length + 2).put(ip).putShort((short) address.getPort()).array();
    }

    private record DTLSRequestRecord(org.bouncycastle.tls.DTLSRequest request) {}

    /** Per-peer wire: reads only this peer's queued datagrams, writes only to this peer. */
    private final class PeerTransport implements DatagramTransport {
        private final PeerState state;
        PeerTransport(PeerState state) {this.state = state;}
        public int getReceiveLimit() {return WIRE_LIMIT;}
        public int getSendLimit() {return WIRE_LIMIT;}
        public int receive(byte[] buffer, int offset, int length, int waitMillis) throws IOException {
            if (waitMillis <= 0) return -1;
            byte[] record;
            try {
                record = state.inbox.poll(waitMillis, TimeUnit.MILLISECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return -1;
            }
            if (record == null || record.length > length) return -1;
            System.arraycopy(record, 0, buffer, offset, record.length);
            return record.length;
        }
        public void send(byte[] buffer, int offset, int length) throws IOException {
            if (length > WIRE_LIMIT) throw new IOException("DTLS wire limit exceeded");
            socket.send(new DatagramPacket(buffer, offset, length, state.address));
        }
        public void close() { /* The shared socket belongs to the listener. */ }
    }

    private static final class TlsServerConfig extends DefaultTlsServer {
        private final BcTlsCrypto crypto;
        private final X509Certificate certificate;
        private final PrivateKey privateKey;
        TlsServerConfig(BcTlsCrypto crypto, X509Certificate certificate, PrivateKey privateKey) {
            super(crypto);
            this.crypto = crypto;
            this.certificate = certificate;
            this.privateKey = privateKey;
        }
        @Override protected ProtocolVersion[] getSupportedVersions() {return new ProtocolVersion[]{ProtocolVersion.DTLSv12};}
        @Override protected int[] getSupportedCipherSuites() {return CIPHERS.clone();}
        @Override public int getHandshakeTimeoutMillis() {return DEFAULT_HANDSHAKE_MILLIS;}
        @Override public int getMaxCertificateChainLength() {return 2;}
        @Override public int getMaxHandshakeMessageSize() {return 16384;}
        @Override public boolean requiresExtendedMasterSecret() {return true;}
        @Override public int getRenegotiationPolicy() {return RenegotiationPolicy.DENY;}
        @Override protected TlsCredentialedSigner getECDSASignerCredentials() throws IOException {
            try {
                org.bouncycastle.tls.Certificate chain = new org.bouncycastle.tls.Certificate(
                        new org.bouncycastle.tls.crypto.TlsCertificate[]{crypto.createCertificate(certificate.getEncoded())});
                return new BcDefaultTlsCredentialedSigner(new TlsCryptoParameters(context), crypto,
                        PrivateKeyFactory.createKey(privateKey.getEncoded()), chain,
                        new SignatureAndHashAlgorithm(HashAlgorithm.sha256, SignatureAlgorithm.ecdsa));
            } catch (GeneralSecurityException invalid) {
                throw new IOException("Invalid server credentials", invalid);
            }
        }
    }
}
