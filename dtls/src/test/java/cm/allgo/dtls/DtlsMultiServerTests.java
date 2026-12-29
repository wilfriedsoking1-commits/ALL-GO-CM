package cm.allgo.dtls;

import java.io.IOException;
import java.math.BigInteger;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/** Real DTLS over UDP with several peers on one socket, generated ephemeral certificates. */
public class DtlsMultiServerTests {
    interface Test {void run() throws Exception;}
    static int passed;

    static void check(boolean ok, String message) {if (!ok) throw new AssertionError(message);}
    static void test(String name, Test body) throws Exception {
        body.run();
        passed++;
        System.out.println("PASS " + name);
    }
    static byte[] bytes(String text) {return text.getBytes(StandardCharsets.UTF_8);}

    static final class Identity {
        final KeyPair key;
        final X509Certificate certificate;
        Identity(KeyPair key, X509Certificate certificate) {this.key = key; this.certificate = certificate;}
    }

    static Identity issue(Identity issuer, String name, boolean ca, String dns) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair key = generator.generateKeyPair();
        X500Name subject = new X500Name("CN=" + name);
        X500Name issuerName = issuer == null
                ? subject : new X500Name(issuer.certificate.getSubjectX500Principal().getName());
        Instant now = Instant.now();
        JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(issuerName,
                new BigInteger(120, new SecureRandom()).add(BigInteger.ONE),
                Date.from(now.minusSeconds(60)), Date.from(now.plusSeconds(172800)), subject, key.getPublic());
        builder.addExtension(org.bouncycastle.asn1.x509.Extension.basicConstraints, true, new BasicConstraints(ca));
        builder.addExtension(org.bouncycastle.asn1.x509.Extension.keyUsage, true,
                new KeyUsage(ca ? KeyUsage.keyCertSign | KeyUsage.cRLSign : KeyUsage.digitalSignature));
        if (!ca) {
            builder.addExtension(org.bouncycastle.asn1.x509.Extension.subjectAlternativeName, false,
                    new GeneralNames(new GeneralName(GeneralName.dNSName, dns)));
            builder.addExtension(org.bouncycastle.asn1.x509.Extension.extendedKeyUsage, false,
                    new ExtendedKeyUsage(KeyPurposeId.id_kp_serverAuth));
        }
        X509Certificate cert = new JcaX509CertificateConverter().getCertificate(builder.build(
                new JcaContentSignerBuilder("SHA256withECDSA")
                        .build(issuer == null ? key.getPrivate() : issuer.key.getPrivate())));
        return new Identity(key, cert);
    }

    /** Echo handler shaped like the future business dispatcher: reply inside the channel thread. */
    static final class Echo implements DtlsMultiServer.MessageHandler {
        final AtomicBoolean called = new AtomicBoolean();
        public void onMessage(DtlsMultiServer.Peer peer, byte[] message, DtlsMultiServer server) throws Exception {
            called.set(true);
            server.send(peer.address(), bytes("PONG:" + new String(message, StandardCharsets.UTF_8)));
        }
    }

    static String echo(InetSocketAddress server, Identity trusted, String message) throws Exception {
        try (DatagramSocket socket = new DatagramSocket();
             DtlsChannels.Channel channel = DtlsChannels.connect(socket, server,
                     new ServerCertificateVerifier(trusted.certificate, "allgo.test"))) {
            channel.send(bytes(message));
            byte[] reply = channel.receive(5000);
            check(reply != null, "no encrypted reply for " + message);
            return new String(reply, StandardCharsets.UTF_8);
        }
    }

    public static void main(String[] args) throws Exception {
        Identity ca = issue(null, "ALLGO Multi Test CA", true, null);
        Identity serverIdentity = issue(ca, "ALLGO Multi Server", false, "allgo.test");

        test("two concurrent peers keep separate encrypted channels", () -> {
            try (DatagramSocket socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
                 DtlsMultiServer server = new DtlsMultiServer(socket, serverIdentity.certificate,
                         serverIdentity.key.getPrivate(), new Echo(), 4, 4, 5000, 60000)) {
                InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(),
                        socket.getLocalPort());
                ExecutorService pool = Executors.newFixedThreadPool(2);
                try {
                    Future<String> first = pool.submit(() -> echo(address, ca, "PING-A"));
                    Future<String> second = pool.submit(() -> echo(address, ca, "PING-B"));
                    check("PONG:PING-A".equals(first.get(20, TimeUnit.SECONDS)), "peer A reply mixed up");
                    check("PONG:PING-B".equals(second.get(20, TimeUnit.SECONDS)), "peer B reply mixed up");
                    check(server.channels() == 2, "expected 2 channels, got " + server.channels());
                } finally {
                    pool.shutdownNow();
                }
            }
        });

        test("channel bound refuses a new peer instead of growing without limit", () -> {
            try (DatagramSocket socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
                 DtlsMultiServer server = new DtlsMultiServer(socket, serverIdentity.certificate,
                         serverIdentity.key.getPrivate(), new Echo(), 1, 1, 5000, 60000)) {
                InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(),
                        socket.getLocalPort());
                check("PONG:ONE".equals(echo(address, ca, "ONE")), "first peer refused");
                ExecutorService pool = Executors.newSingleThreadExecutor();
                try {
                    Future<String> refused = pool.submit(() -> echo(address, ca, "TWO"));
                    Thread.sleep(400);
                    check(server.channels() == 1, "channel bound exceeded: " + server.channels());
                    check(server.refusedPeers() >= 1, "refusal was not counted");
                    check(server.pendingHandshakes() <= 1, "pending handshakes unbounded");
                    server.close();
                    try {
                        refused.get(15, TimeUnit.SECONDS);
                        throw new AssertionError("second peer established beyond the channel bound");
                    } catch (java.util.concurrent.ExecutionException expected) {
                        check(expected.getCause() instanceof IOException, "unexpected refusal cause");
                    }
                } finally {
                    pool.shutdownNow();
                }
            }
        });

        test("inactive channel expires and frees its slot", () -> {
            try (DatagramSocket socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
                 DtlsMultiServer server = new DtlsMultiServer(socket, serverIdentity.certificate,
                         serverIdentity.key.getPrivate(), new Echo(), 1, 2, 5000, 400)) {
                InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(),
                        socket.getLocalPort());
                check("PONG:HI".equals(echo(address, ca, "HI")), "first exchange failed");
                check(server.channels() == 1, "channel not established");
                Thread.sleep(1500);
                check(server.channels() == 0, "inactive channel still open: " + server.channels());
                check("PONG:HI2".equals(echo(address, ca, "HI2")), "freed slot not reusable");
            }
        });

        test("plain UDP never reaches the handler and opens no channel", () -> {
            Echo handler = new Echo();
            try (DatagramSocket socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
                 DtlsMultiServer server = new DtlsMultiServer(socket, serverIdentity.certificate,
                         serverIdentity.key.getPrivate(), handler, 4, 4, 700, 60000);
                 DatagramSocket plain = new DatagramSocket()) {
                InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(),
                        socket.getLocalPort());
                byte[] forged = bytes("{\"v\":1,\"action\":\"LOGIN\",\"payload\":{}}");
                plain.send(new DatagramPacket(forged, forged.length, address));
                Thread.sleep(400);
                check(!handler.called.get(), "plaintext datagram reached the application handler");
                check(server.channels() == 0, "plaintext datagram created a channel");
            }
        });

        test("application message bound and unknown peer enforced on send", () -> {
            try (DatagramSocket socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
                 DtlsMultiServer server = new DtlsMultiServer(socket, serverIdentity.certificate,
                         serverIdentity.key.getPrivate(), new Echo(), 2, 2, 700, 60000)) {
                InetSocketAddress unknown = new InetSocketAddress(InetAddress.getLoopbackAddress(), 9);
                try {
                    server.send(unknown, new byte[0]);
                    throw new AssertionError("empty message accepted");
                } catch (IllegalArgumentException expected) { /* bounded */ }
                try {
                    server.send(unknown, new byte[1201]);
                    throw new AssertionError("oversized message accepted");
                } catch (IllegalArgumentException expected) { /* bounded */ }
                try {
                    server.send(unknown, bytes("x"));
                    throw new AssertionError("send to an unknown peer accepted");
                } catch (IOException expected) { /* no plaintext channel */ }
            }
        });

        System.out.println("ALL PASS: " + passed + " DTLS multi-pair scenarios");
    }
}
