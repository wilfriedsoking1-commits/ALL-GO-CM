package cm.allgo.server;

import java.util.concurrent.CountDownLatch;

/** Point d'entree du serveur metier ALL GO CM. */
public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        ServerConfig config = ServerConfig.load(args);
        AllGoServer server = AllGoServer.startFromConfig(config);
        config.clearSecrets();

        CountDownLatch shutdown = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.close();
            shutdown.countDown();
        }, "allgo-shutdown"));

        if (server.udpAddress() != null) {
            System.out.println("ALL GO CM UDP server listening on " + server.udpAddress());
        }
        if (server.dtlsAddress() != null) {
            System.out.println("ALL GO CM DTLS server listening on " + server.dtlsAddress());
        }
        shutdown.await();
    }
}
