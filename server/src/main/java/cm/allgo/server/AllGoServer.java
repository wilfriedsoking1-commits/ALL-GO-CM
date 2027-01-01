package cm.allgo.server;

import cm.allgo.dtls.DtlsMultiServer;
import cm.allgo.security.LoginService;
import cm.allgo.security.SessionStore;
import cm.allgo.server.ServerConfig.TransportMode;
import cm.allgo.server.handlers.AdminHandler;
import cm.allgo.server.handlers.AuthHandler;
import cm.allgo.server.handlers.BookingHandler;
import cm.allgo.server.handlers.SearchHandler;
import cm.allgo.server.repositories.AgencyRepository;
import cm.allgo.server.repositories.BookingRepository;
import cm.allgo.server.repositories.DepartureRepository;
import cm.allgo.server.repositories.UserRepository;
import cm.allgo.server.repositories.pg.PgAgencyRepository;
import cm.allgo.server.repositories.pg.PgBookingRepository;
import cm.allgo.server.repositories.pg.PgDepartureRepository;
import cm.allgo.server.repositories.pg.PgUserRepository;
import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

/** Assemblage complet du serveur metier ALL GO CM (UDP / DTLS multi-pair + PostgreSQL). */
public final class AllGoServer implements AutoCloseable {
    private final DbPool ownedPool;
    private final SessionStore sessions;
    private final DatagramDispatcher dispatcher;
    private final UdpListener udpListener;
    private final DtlsMultiServer dtlsServer;
    private final DatagramSocket dtlsSocket;

    public AllGoServer(
            DbPool ownedPool,
            SessionStore sessions,
            UserRepository users,
            AgencyRepository agencies,
            DepartureRepository departures,
            BookingRepository bookings,
            Clock clock,
            InetSocketAddress udpBind,
            InetSocketAddress dtlsBind,
            X509Certificate dtlsCert,
            PrivateKey dtlsKey,
            int workerThreads,
            int maxQueue) throws IOException {
        this.ownedPool = ownedPool;
        this.sessions = Objects.requireNonNull(sessions);

        LoginService loginService = new LoginService(users, sessions);
        SessionResolver resolver = new SessionResolver(sessions);
        AuthHandler auth = new AuthHandler(users, sessions, loginService, clock);
        SearchHandler search = new SearchHandler(agencies, departures, clock);
        BookingHandler booking = new BookingHandler(bookings, clock);
        AdminHandler admin = new AdminHandler(agencies, departures, bookings, users, sessions);

        this.dispatcher = new DatagramDispatcher(resolver, auth, search, booking, admin);

        if (udpBind != null) {
            DatagramSocket sock = new DatagramSocket(udpBind);
            this.udpListener = new UdpListener(sock, dispatcher, workerThreads, maxQueue);
        } else {
            this.udpListener = null;
        }

        if (dtlsBind != null) {
            Objects.requireNonNull(dtlsCert, "DTLS certificate required");
            Objects.requireNonNull(dtlsKey, "DTLS private key required");
            this.dtlsSocket = new DatagramSocket(dtlsBind);
            this.dtlsServer = DtlsMultiServer.open(dtlsSocket, dtlsCert, dtlsKey, (peer, message, server) -> {
                byte[] reply = dispatcher.dispatch(message, peer.address().getAddress());
                if (reply != null && reply.length > 0 && reply.length <= DtlsMultiServer.MAX_APPLICATION_BYTES) {
                    server.send(peer.address(), reply);
                }
            });
        } else {
            this.dtlsSocket = null;
            this.dtlsServer = null;
        }
    }

    public static AllGoServer startFromConfig(ServerConfig config) throws IOException, GeneralSecurityException {
        DbPool pool = new DbPool(config.getJdbcUrl(), config.getDbUser(), config.getDbPassword(), 16);
        UserRepository users = new PgUserRepository(pool);
        AgencyRepository agencies = new PgAgencyRepository(pool);
        DepartureRepository departures = new PgDepartureRepository(pool, config.getZoneId());
        BookingRepository bookings = new PgBookingRepository(pool, config.getZoneId());
        SessionStore sessions = new SessionStore(Clock.systemUTC(), Duration.ofMinutes(30), 1024);

        InetAddress bind = InetAddress.getByName(config.getBindAddress());
        InetSocketAddress udpBind = (config.getMode() == TransportMode.UDP || config.getMode() == TransportMode.BOTH)
                ? new InetSocketAddress(bind, config.getUdpPort()) : null;
        InetSocketAddress dtlsBind = (config.getMode() == TransportMode.DTLS || config.getMode() == TransportMode.BOTH)
                ? new InetSocketAddress(bind, config.getDtlsPort()) : null;

        X509Certificate cert = null;
        PrivateKey key = null;
        if (dtlsBind != null) {
            if (config.getP12Path() == null || config.getP12Password() == null) {
                pool.close();
                sessions.close();
                throw new IllegalStateException("SERVER_P12_PATH et SERVER_P12_PASSWORD requis en mode DTLS");
            }
            KeyStore ks = KeyStore.getInstance("PKCS12");
            char[] pass = config.getP12Password();
            try (InputStream in = Files.newInputStream(config.getP12Path())) {
                ks.load(in, pass);
            } finally {
                java.util.Arrays.fill(pass, '\0');
            }
            String alias = ks.aliases().nextElement();
            char[] keyPass = config.getP12Password();
            try {
                key = (PrivateKey) ks.getKey(alias, keyPass);
            } finally {
                java.util.Arrays.fill(keyPass, '\0');
            }
            cert = (X509Certificate) ks.getCertificate(alias);
        }

        return new AllGoServer(
                pool, sessions, users, agencies, departures, bookings,
                Clock.systemUTC(), udpBind, dtlsBind, cert, key,
                config.getWorkerThreads(), config.getMaxQueue());
    }

    public InetSocketAddress udpAddress() {
        return udpListener == null ? null : udpListener.address();
    }

    public InetSocketAddress dtlsAddress() {
        return dtlsSocket == null ? null : (InetSocketAddress) dtlsSocket.getLocalSocketAddress();
    }

    public DatagramDispatcher dispatcher() {
        return dispatcher;
    }

    public SessionStore sessions() {
        return sessions;
    }

    public DtlsMultiServer dtlsServer() {
        return dtlsServer;
    }

    @Override
    public void close() {
        if (udpListener != null) udpListener.close();
        if (dtlsServer != null) dtlsServer.close();
        if (dtlsSocket != null && !dtlsSocket.isClosed()) dtlsSocket.close();
        sessions.close();
        if (ownedPool != null) ownedPool.close();
    }
}
