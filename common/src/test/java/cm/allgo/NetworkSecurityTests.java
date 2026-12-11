package cm.allgo;

import cm.allgo.network.UdpTransport;
import cm.allgo.security.AccessPolicy;
import cm.allgo.security.AccessPolicy.Principal;
import cm.allgo.security.AccessPolicy.Role;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Real loopback UDP tests. Text fixtures isolate transport from the future JSON codec. */
public class NetworkSecurityTests {
    static int passed;
    static final UUID ID = UUID.fromString("4ec6a9d2-a79e-4d05-9b72-cb814908f495");
    static byte[] bytes(String text) { return text.getBytes(StandardCharsets.UTF_8); }
    static String text(byte[] bytes) { return new String(bytes, StandardCharsets.UTF_8); }
    static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    interface Test { void run() throws Exception; }
    interface Handler { void accept(DatagramSocket socket, DatagramPacket packet, int count) throws Exception; }
    static void test(String label, Test test) throws Exception {
        test.run(); passed++; System.out.println("PASS " + label);
    }
    static final class Peer implements AutoCloseable {
        final DatagramSocket socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
        final AtomicInteger count = new AtomicInteger();
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread thread;
        Peer(Handler handler) throws Exception {
            thread = new Thread(() -> {
                try {
                    while (!socket.isClosed()) {
                        DatagramPacket packet = new DatagramPacket(new byte[2000], 2000);
                        socket.receive(packet);
                        handler.accept(socket, packet, count.incrementAndGet());
                    }
                } catch (SocketException closed) { if (!socket.isClosed()) failure.set(closed); }
                catch (Throwable error) { failure.set(error); }
            }, "test-udp-peer");
            thread.setDaemon(true); thread.start();
        }
        InetSocketAddress address() { return new InetSocketAddress(InetAddress.getLoopbackAddress(), socket.getLocalPort()); }
        public void close() {
            socket.close();
            try { thread.join(2000); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new AssertionError(error); }
            check(!thread.isAlive(), "peer did not stop");
            if (failure.get() != null) throw new AssertionError("peer failed", failure.get());
        }
    }
    static void send(DatagramSocket s, DatagramPacket p, byte[] bytes) throws Exception {
        s.send(new DatagramPacket(bytes, bytes.length, p.getSocketAddress()));
    }
    static UdpTransport client(Peer peer) { return new UdpTransport(peer.address(), new int[]{100, 150, 200}); }
    static byte[] exchange(UdpTransport c) throws Exception {
        return c.exchange(ID, bytes("PING " + ID), (id, response) -> text(response).equals("PONG " + id));
    }
    public static void main(String[] args) throws Exception {
        test("correlated response and UTF-8", () -> {
            try (Peer p = new Peer((s,q,n) -> send(s,q,bytes("Réponse " + ID))); UdpTransport c = client(p)) {
                byte[] result = c.exchange(ID, bytes("Yaoundé"), (id,r) -> text(r).equals("Réponse " + id));
                check(text(result).startsWith("Réponse"), "encoding");
            }
        });
        test("lost first response retries identical bytes and id", () -> {
            AtomicReference<byte[]> original = new AtomicReference<>();
            try (Peer p = new Peer((s,q,n) -> {
                byte[] received = Arrays.copyOf(q.getData(),q.getLength());
                if (n == 1) { original.set(received); return; }
                check(Arrays.equals(original.get(),received), "retry changed bytes");
                send(s,q,bytes("PONG " + ID));
            }); UdpTransport c = client(p)) {
                exchange(c); check(p.count.get() == 2,"expected two attempts");
            }
        });
        test("wrong request id and malformed response ignored", () -> {
            try (Peer p = new Peer((s,q,n) -> {
                send(s,q,bytes("PONG " + UUID.randomUUID()));
                send(s,q,bytes("malformed")); send(s,q,bytes("PONG " + ID));
            }); UdpTransport c = client(p)) { exchange(c); }
        });
        test("oversized and empty response ignored", () -> {
            try (Peer p = new Peer((s,q,n) -> {
                send(s,q,new byte[1201]); send(s,q,new byte[0]); send(s,q,bytes("PONG " + ID));
            }); UdpTransport c = client(p)) { exchange(c); }
        });
        test("foreign source cannot supply matching response", () -> {
            try (Peer p = new Peer((s,q,n) -> {
                try (DatagramSocket foreign = new DatagramSocket()) { send(foreign,q,bytes("PONG " + ID)); }
            }); UdpTransport c = client(p)) {
                try { exchange(c); throw new AssertionError("foreign response accepted"); }
                catch (UdpTransport.UnknownOutcomeException expected) { check(expected.getRequestId().equals(ID),"id lost"); }
            }
        });
        test("three attempts then unknown outcome", () -> {
            try (Peer p = new Peer((s,q,n) -> {}); UdpTransport c = client(p)) {
                try { exchange(c); throw new AssertionError("missing timeout"); }
                catch (UdpTransport.UnknownOutcomeException expected) { check(p.count.get() == 3,"attempt bound"); }
            }
        });
        test("junk never extends deadline", () -> {
            try (Peer p = new Peer((s,q,n) -> {
                long end = System.nanoTime() + 700_000_000L;
                while (System.nanoTime() < end) { send(s,q,bytes("junk")); Thread.sleep(2); }
            }); UdpTransport c = new UdpTransport(p.address(), new int[]{100})) {
                long begin = System.nanoTime();
                try { exchange(c); throw new AssertionError("junk accepted"); }
                catch (UdpTransport.UnknownOutcomeException expected) {
                    check(System.nanoTime()-begin < 600_000_000L,"deadline extended");
                }
            }
        });
        test("invalid request sizes rejected before send", () -> {
            try (Peer p = new Peer((s,q,n) -> {}); UdpTransport c = client(p)) {
                for (int size : new int[]{0,1201}) {
                    try { c.exchange(ID,new byte[size],(id,r)->true); throw new AssertionError("bad size accepted"); }
                    catch (IllegalArgumentException expected) { }
                }
                check(p.count.get()==0,"sent invalid request");
            }
        });
        test("close cancels pending receive and prevents reuse", () -> {
            CountDownLatch received = new CountDownLatch(1);
            try (Peer p = new Peer((s,q,n) -> received.countDown()); UdpTransport c = client(p)) {
                ExecutorService executor = Executors.newSingleThreadExecutor();
                try {
                    Future<?> task = executor.submit(() -> {
                        try { exchange(c); throw new AssertionError("expected cancellation"); }
                        catch (SocketException expected) { }
                        catch (Exception ex) { throw new RuntimeException(ex); }
                    });
                    check(received.await(2,TimeUnit.SECONDS),"request not sent"); c.close(); task.get(2,TimeUnit.SECONDS);
                    try { exchange(c); throw new AssertionError("closed transport reused"); }
                    catch (SocketException expected) { }
                } finally { executor.shutdownNow(); }
            }
        });
        test("interruption cancels without sending", () -> {
            try (Peer p = new Peer((s,q,n)->{}); UdpTransport c = client(p)) {
                Thread.currentThread().interrupt();
                try { exchange(c); throw new AssertionError("interrupt ignored"); }
                catch (java.io.InterruptedIOException expected) { check(p.count.get()==0,"sent on cancelled thread"); }
                finally { Thread.interrupted(); }
            }
        });
        test("concurrent calls isolated by socket and request id", () -> {
            try (Peer p = new Peer((s,q,n)->send(s,q,Arrays.copyOf(q.getData(),q.getLength()))); UdpTransport c = client(p)) {
                ExecutorService executor = Executors.newFixedThreadPool(4);
                try {
                    List<Future<?>> jobs = new ArrayList<>();
                    for (int i=0;i<8;i++) jobs.add(executor.submit(() -> {
                        UUID id=UUID.randomUUID();
                        try { c.exchange(id,bytes(id.toString()),(expected,r)->text(r).equals(expected.toString())); }
                        catch(Exception e) { throw new RuntimeException(e); }
                    }));
                    for(Future<?> job:jobs) job.get(3,TimeUnit.SECONDS);
                } finally { executor.shutdownNow(); }
            }
        });
        Principal alice = new Principal("alice",Role.TRAVELER,null);
        Principal bob = new Principal("bob",Role.TRAVELER,null);
        Principal manager = new Principal("manager",Role.AGENCY_MANAGER,"agency-A");
        Principal admin = new Principal("admin",Role.PLATFORM_ADMIN,null);
        test("unauthenticated denied", () -> check(!AccessPolicy.canReadBooking(null,"alice","agency-A"),"anonymous"));
        test("owner can read own receipt", () -> check(AccessPolicy.canReadBooking(alice,"alice","agency-A"),"owner"));
        test("other traveler denied", () -> check(!AccessPolicy.canReadBooking(bob,"alice","agency-A"),"other user"));
        test("manager confined to agency", () -> {
            check(AccessPolicy.canReadBooking(manager,"alice","agency-A"),"manager own agency");
            check(!AccessPolicy.canReadBooking(manager,"alice","agency-B"),"manager other agency");
            check(!AccessPolicy.canManageAgenciesAndRoles(manager),"manager elevated role");
        });
        test("global admin and owner cancellation policy", () -> {
            check(AccessPolicy.canManageAgenciesAndRoles(admin),"admin");
            check(AccessPolicy.canManageAgency(admin,"agency-B"),"admin agency");
            check(AccessPolicy.canCancelOwnBooking(alice,"alice"),"owner cancellation");
            check(!AccessPolicy.canCancelOwnBooking(manager,"alice"),"staff cancellation");
        });
        test("invalid principal and missing resource denied", () -> {
            try { new Principal("manager",Role.AGENCY_MANAGER,null); throw new AssertionError("missing agency"); }
            catch(IllegalArgumentException expected) { }
            check(!AccessPolicy.canManageAgency(admin,null),"null resource");
        });
        System.out.println("ALL PASS: " + passed + " scenarios");
    }
}
