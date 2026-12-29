package cm.allgo.server;

import cm.allgo.protocol.JsonProtocol.Action;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.TreeMap;

/** Empreinte SHA-256 canonique (action + payload trie) pour detecter REQUEST_ID_CONFLICT. */
public final class IdempotenceHasher {
    private IdempotenceHasher() {}

    public static String hash(Action action, Map<String, Object> payload) {
        StringBuilder sb = new StringBuilder();
        sb.append(action.name()).append('{');
        TreeMap<String, Object> sorted = new TreeMap<>(payload);
        boolean first = true;
        for (Map.Entry<String, Object> e : sorted.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append(e.getKey()).append('=').append(String.valueOf(e.getValue()));
        }
        sb.append('}');
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >>> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
