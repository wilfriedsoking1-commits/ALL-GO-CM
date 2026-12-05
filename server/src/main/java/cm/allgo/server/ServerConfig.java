package cm.allgo.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Configuration serveur chargee depuis les arguments CLI, l'environnement et .env local. */
public final class ServerConfig {
    public enum TransportMode { UDP, DTLS, BOTH }

    private final String bindAddress;
    private final int udpPort;
    private final int dtlsPort;
    private final TransportMode mode;
    private final Path p12Path;
    private final char[] p12Password;
    private final String dbHost;
    private final int dbPort;
    private final String dbName;
    private final String dbUser;
    private final String dbPassword;
    private final ZoneId zoneId;
    private final int workerThreads;
    private final int maxQueue;

    public ServerConfig(String bindAddress, int udpPort, int dtlsPort, TransportMode mode,
                        Path p12Path, char[] p12Password,
                        String dbHost, int dbPort, String dbName, String dbUser, String dbPassword,
                        ZoneId zoneId, int workerThreads, int maxQueue) {
        this.bindAddress = bindAddress;
        this.udpPort = udpPort;
        this.dtlsPort = dtlsPort;
        this.mode = mode;
        this.p12Path = p12Path;
        this.p12Password = p12Password == null ? null : p12Password.clone();
        this.dbHost = dbHost;
        this.dbPort = dbPort;
        this.dbName = dbName;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
        this.zoneId = zoneId;
        this.workerThreads = workerThreads;
        this.maxQueue = maxQueue;
    }

    public static ServerConfig load(String[] args) throws IOException {
        Map<String, String> env = new HashMap<>(System.getenv());
        Path dotEnv = Path.of(".env");
        if (Files.isRegularFile(dotEnv)) {
            for (String line : Files.readAllLines(dotEnv, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                int eq = trimmed.indexOf('=');
                if (eq <= 0) continue;
                String key = trimmed.substring(0, eq).trim();
                String val = trimmed.substring(eq + 1).trim();
                env.putIfAbsent(key, val);
            }
        }

        String bind = env.getOrDefault("SERVER_BIND", "127.0.0.1");
        int udpPort = parseInt(env.getOrDefault("SERVER_UDP_PORT", "50000"), 1, 65535);
        int dtlsPort = parseInt(env.getOrDefault("SERVER_DTLS_PORT", "50443"), 1, 65535);
        String modeRaw = env.getOrDefault("SERVER_MODE", "UDP").toUpperCase(Locale.ROOT);
        String p12PathRaw = env.get("SERVER_P12_PATH");
        String p12PassRaw = env.get("SERVER_P12_PASSWORD");

        int positional = 0;
        for (String arg : args) {
            if (arg.startsWith("--mode=")) {
                modeRaw = arg.substring("--mode=".length()).toUpperCase(Locale.ROOT);
            } else if (arg.startsWith("--dtls-port=")) {
                dtlsPort = parseInt(arg.substring("--dtls-port=".length()), 1, 65535);
            } else if (!arg.startsWith("--")) {
                if (positional == 0) bind = arg;
                else if (positional == 1) {
                    udpPort = parseInt(arg, 1, 65535);
                    if (!env.containsKey("SERVER_DTLS_PORT") && "DTLS".equals(modeRaw)) {
                        dtlsPort = udpPort;
                    }
                }
                positional++;
            }
        }

        TransportMode mode = TransportMode.valueOf(modeRaw);
        if (mode == TransportMode.DTLS && !env.containsKey("SERVER_DTLS_PORT") && positional >= 2) {
            dtlsPort = udpPort;
        }
        Path p12Path = (p12PathRaw == null || p12PathRaw.isBlank()) ? null : Path.of(p12PathRaw);
        char[] p12Pass = p12PassRaw == null ? null : p12PassRaw.toCharArray();

        String dbHost = env.getOrDefault("DB_HOST", "localhost");
        int dbPort = parseInt(env.getOrDefault("DB_PORT", "5432"), 1, 65535);
        String dbName = env.getOrDefault("DB_NAME", "allgocm");
        String dbUser = env.getOrDefault("DB_USER", "allgocm_app");
        String dbPass = env.getOrDefault("DB_PASSWORD", "");
        ZoneId zone = ZoneId.of(env.getOrDefault("ALLGO_TIMEZONE", "Africa/Douala"));

        return new ServerConfig(bind, udpPort, dtlsPort, mode, p12Path, p12Pass,
                dbHost, dbPort, dbName, dbUser, dbPass, zone, 8, 256);
    }

    private static int parseInt(String text, int min, int max) {
        int v = Integer.parseInt(text.trim());
        if (v < min || v > max) throw new IllegalArgumentException("Out of range: " + v);
        return v;
    }

    public String getBindAddress() { return bindAddress; }
    public int getUdpPort() { return udpPort; }
    public int getDtlsPort() { return dtlsPort; }
    public TransportMode getMode() { return mode; }
    public Path getP12Path() { return p12Path; }
    public char[] getP12Password() { return p12Password == null ? null : p12Password.clone(); }
    public String getDbHost() { return dbHost; }
    public int getDbPort() { return dbPort; }
    public String getDbName() { return dbName; }
    public String getDbUser() { return dbUser; }
    public String getDbPassword() { return dbPassword; }
    public String getJdbcUrl() { return "jdbc:postgresql://" + dbHost + ":" + dbPort + "/" + dbName; }
    public ZoneId getZoneId() { return zoneId; }
    public int getWorkerThreads() { return workerThreads; }
    public int getMaxQueue() { return maxQueue; }

    public void clearSecrets() {
        if (p12Password != null) Arrays.fill(p12Password, '\0');
    }
}
