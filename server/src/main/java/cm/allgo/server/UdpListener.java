package cm.allgo.server;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Ecoute UDP clair avec pool borne de 8 workers et file bornee (developpement / smoke). */
public final class UdpListener implements AutoCloseable {
    private static final int MAX_BYTES = 1200;

    private final DatagramSocket socket;
    private final DatagramDispatcher dispatcher;
    private final ThreadPoolExecutor workers;
    private final Thread receiverThread;
    private volatile boolean closed;

    public UdpListener(DatagramSocket socket, DatagramDispatcher dispatcher, int workerThreads, int maxQueue) {
        this.socket = socket;
        this.dispatcher = dispatcher;
        this.workers = new ThreadPoolExecutor(
                workerThreads,
                workerThreads,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(maxQueue),
                r -> {
                    Thread t = new Thread(r, "allgo-udp-worker");
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.DiscardPolicy());
        this.receiverThread = new Thread(this::receiveLoop, "allgo-udp-listener");
        this.receiverThread.setDaemon(true);
        this.receiverThread.start();
    }

    public InetSocketAddress address() {
        return (InetSocketAddress) socket.getLocalSocketAddress();
    }

    private void receiveLoop() {
        byte[] buffer = new byte[MAX_BYTES + 1];
        while (!closed && !socket.isClosed()) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(packet);
            } catch (SocketException closedSocket) {
                break;
            } catch (IOException ex) {
                if (closed) break;
                continue;
            }
            int len = packet.getLength();
            if (len < 1 || len > MAX_BYTES) {
                // Datagramme vide ou > 1200 octets : abandon silencieux sans mise en file.
                dispatcher.recordInvalidPacketDrop();
                continue;
            }
            final byte[] payload = Arrays.copyOfRange(packet.getData(), packet.getOffset(), packet.getOffset() + len);
            final InetSocketAddress clientAddr = new InetSocketAddress(packet.getAddress(), packet.getPort());
            workers.execute(() -> handlePacket(payload, clientAddr));
        }
    }

    private void handlePacket(byte[] payload, InetSocketAddress clientAddr) {
        byte[] reply = dispatcher.dispatch(payload, clientAddr.getAddress());
        if (reply == null || reply.length == 0 || reply.length > MAX_BYTES) {
            return;
        }
        try {
            socket.send(new DatagramPacket(reply, reply.length, clientAddr));
        } catch (IOException ignored) {
            // UDP best-effort : le client reprendra avec le meme requestId.
        }
    }

    @Override
    public void close() {
        closed = true;
        socket.close();
        workers.shutdownNow();
    }
}
