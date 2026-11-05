import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class UdpClient {
    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "127.0.0.1";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 50000;
        String id = UUID.randomUUID().toString();
        byte[] request = ("PING " + id).getBytes(StandardCharsets.UTF_8);
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(InetAddress.getByName(host), port);
            for (int attempt = 0; attempt < 3; attempt++) {
                socket.send(new DatagramPacket(request, request.length));
                long deadline = System.nanoTime() + (1000L << attempt) * 1_000_000L;
                while (System.nanoTime() < deadline) {
                    long remaining = (deadline - System.nanoTime()) / 1_000_000L;
                    socket.setSoTimeout((int)Math.max(1, remaining));
                    byte[] data = new byte[1201];
                    DatagramPacket response = new DatagramPacket(data, data.length);
                    try { socket.receive(response); }
                    catch (SocketTimeoutException ex) { break; }
                    String text = new String(data, 0, response.getLength(), StandardCharsets.UTF_8);
                    if (text.equals("PONG " + id)) { System.out.println(text); return; }
                }
            }
            throw new SocketTimeoutException("No matching PONG after three attempts");
        }
    }
}
