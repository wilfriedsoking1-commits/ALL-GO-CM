package cm.allgo.server;

import cm.allgo.protocol.JsonProtocol;
import cm.allgo.protocol.JsonProtocol.ErrorCode;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Curseurs compacts (< 80 caracteres) et decoupage de page au budget strict de 1200 octets. */
public final class PageBuilder {
    private static final byte TAG_PAIR_UUID = 1;
    private static final byte TAG_SINGLE_UUID = 2;
    private static final byte TAG_TIME_UUID = 3;
    private static final byte TAG_DISTANCE_UUID = 4;
    private static final byte TAG_OFFSET = 5;

    private PageBuilder() {}

    public record PairUuidCursor(UUID first, UUID second) {}
    public record TimeUuidCursor(long epochMillis, UUID id) {}
    public record DistanceUuidCursor(double distanceKm, UUID id) {}

    public static String encodePairUuid(UUID first, UUID second) {
        ByteBuffer buf = ByteBuffer.allocate(33);
        buf.put(TAG_PAIR_UUID);
        putUuid(buf, first);
        putUuid(buf, second);
        return encode(buf.array());
    }

    public static PairUuidCursor decodePairUuid(String cursor) {
        if (cursor == null) return null;
        byte[] raw = decode(cursor, TAG_PAIR_UUID, 33);
        ByteBuffer buf = ByteBuffer.wrap(raw, 1, 32);
        return new PairUuidCursor(getUuid(buf), getUuid(buf));
    }

    public static String encodeSingleUuid(UUID id) {
        ByteBuffer buf = ByteBuffer.allocate(17);
        buf.put(TAG_SINGLE_UUID);
        putUuid(buf, id);
        return encode(buf.array());
    }

    public static UUID decodeSingleUuid(String cursor) {
        if (cursor == null) return null;
        byte[] raw = decode(cursor, TAG_SINGLE_UUID, 17);
        return getUuid(ByteBuffer.wrap(raw, 1, 16));
    }

    public static String encodeTimeUuid(long epochMillis, UUID id) {
        ByteBuffer buf = ByteBuffer.allocate(25);
        buf.put(TAG_TIME_UUID);
        buf.putLong(epochMillis);
        putUuid(buf, id);
        return encode(buf.array());
    }

    public static TimeUuidCursor decodeTimeUuid(String cursor) {
        if (cursor == null) return null;
        byte[] raw = decode(cursor, TAG_TIME_UUID, 25);
        ByteBuffer buf = ByteBuffer.wrap(raw, 1, 24);
        return new TimeUuidCursor(buf.getLong(), getUuid(buf));
    }

    public static String encodeDistanceUuid(double distanceKm, UUID id) {
        ByteBuffer buf = ByteBuffer.allocate(25);
        buf.put(TAG_DISTANCE_UUID);
        buf.putDouble(distanceKm);
        putUuid(buf, id);
        return encode(buf.array());
    }

    public static DistanceUuidCursor decodeDistanceUuid(String cursor) {
        if (cursor == null) return null;
        byte[] raw = decode(cursor, TAG_DISTANCE_UUID, 25);
        ByteBuffer buf = ByteBuffer.wrap(raw, 1, 24);
        return new DistanceUuidCursor(buf.getDouble(), getUuid(buf));
    }

    public static String encodeOffset(int offset) {
        ByteBuffer buf = ByteBuffer.allocate(5);
        buf.put(TAG_OFFSET);
        buf.putInt(offset);
        return encode(buf.array());
    }

    public static int decodeOffset(String cursor) {
        if (cursor == null) return 0;
        byte[] raw = decode(cursor, TAG_OFFSET, 5);
        int offset = ByteBuffer.wrap(raw, 1, 4).getInt();
        if (offset < 0) throw new ServiceException(ErrorCode.BAD_REQUEST, "Curseur invalide");
        return offset;
    }

    /**
     * Remplit la page jusqu'au budget de 1200 octets sans jamais tronquer un element ni en perdre
     * ni en dupliquer entre deux pages.
     */
    public static <T> Map<String, Object> buildPage(
            UUID requestId,
            List<T> candidates,
            int requestedLimit,
            Function<T, Map<String, Object>> toMap,
            Function<T, String> cursorOf) throws IOException {

        int cap = Math.min(requestedLimit, candidates.size());
        boolean hasMoreInDb = candidates.size() > requestedLimit;

        List<T> selected = new ArrayList<>();
        List<Map<String, Object>> itemMaps = new ArrayList<>();

        for (int i = 0; i < cap; i++) {
            T candidate = candidates.get(i);
            Map<String, Object> candidateMap = toMap.apply(candidate);

            List<Map<String, Object>> trialItems = new ArrayList<>(itemMaps);
            trialItems.add(candidateMap);

            boolean moreAfterThis = (i + 1 < cap) || hasMoreInDb;
            String trialCursor = moreAfterThis ? cursorOf.apply(candidate) : null;

            if (fitsBudget(requestId, trialItems, trialCursor)) {
                selected.add(candidate);
                itemMaps.add(candidateMap);
            } else {
                if (selected.isEmpty()) {
                    throw new ServiceException(ErrorCode.RESPONSE_TOO_LARGE,
                            "Un element depasse la taille maximale autorisee");
                }
                break;
            }
        }

        boolean hasMore = (selected.size() < cap) || hasMoreInDb;
        String nextCursor = hasMore && !selected.isEmpty()
                ? cursorOf.apply(selected.get(selected.size() - 1))
                : null;

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", itemMaps);
        data.put("nextCursor", nextCursor);
        return data;
    }

    private static boolean fitsBudget(UUID requestId, List<Map<String, Object>> items, String nextCursor) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("nextCursor", nextCursor);
        try {
            JsonProtocol.success(requestId, data);
            return true;
        } catch (IOException tooLargeOrInvalid) {
            return false;
        }
    }

    private static String encode(byte[] raw) {
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        if (encoded.length() > 80) {
            throw new IllegalStateException("Cursor exceeded 80 chars");
        }
        return encoded;
    }

    private static byte[] decode(String cursor, byte expectedTag, int expectedLen) {
        if (cursor.length() > 80) throw new ServiceException(ErrorCode.BAD_REQUEST, "Curseur invalide");
        final byte[] raw;
        try {
            raw = Base64.getUrlDecoder().decode(cursor);
        } catch (IllegalArgumentException invalid) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "Curseur invalide");
        }
        if (raw.length != expectedLen || raw[0] != expectedTag) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "Curseur invalide");
        }
        return raw;
    }

    private static void putUuid(ByteBuffer buf, UUID id) {
        buf.putLong(id.getMostSignificantBits());
        buf.putLong(id.getLeastSignificantBits());
    }

    private static UUID getUuid(ByteBuffer buf) {
        return new UUID(buf.getLong(), buf.getLong());
    }
}
