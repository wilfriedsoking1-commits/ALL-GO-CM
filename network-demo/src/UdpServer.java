import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Local educational PING only. No authentication or encryption. */
public class UdpServer {
    public static void main(String[] args) throws Exception {
        String bind = args.length > 0 ? args[0] : "127.0.0.1";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 50000;
        try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress(bind, port))) {
            System.out.println("UDP demo listening on " + bind + ":" + port);
            while (true) {
                byte[] buffer = new byte[1201];
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                if (packet.getLength() > 1200) continue;
                String input = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
                if (!input.matches("PING [0-9a-fA-F-]{36}")) continue;
                String id = input.substring(5);
                try { if (!UUID.fromString(id).toString().equalsIgnoreCase(id)) continue; }
                catch (IllegalArgumentException ex) { continue; }
                byte[] output = ("PONG " + id).getBytes(StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(output, output.length, packet.getSocketAddress()));
            }
        }
    }
}
