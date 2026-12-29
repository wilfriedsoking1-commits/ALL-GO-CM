package cm.allgo.server.repositories.pg;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.BookingDetail;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Utilitaires JDBC et JSONB partages pour les repositories PostgreSQL. */
final class PgHelper {
    private static final JsonFactory JSON = new JsonFactory();

    private PgHelper() {}

    static UUID parseUuidOrNotFound(String raw, String message) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException | NullPointerException invalid) {
            throw new ServiceException(ErrorCode.NOT_FOUND, message);
        }
    }

    static Instant toUtcInstant(LocalDate date, LocalTime time, ZoneId zone) {
        return ZonedDateTime.of(date, time, zone).toInstant();
    }

    static Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }

    static boolean isUniqueViolation(SQLException ex) {
        return "23505".equals(ex.getSQLState());
    }

    static boolean isCheckOrFkViolation(SQLException ex) {
        String state = ex.getSQLState();
        return state != null && (state.startsWith("23503") || state.startsWith("23514"));
    }

    static String serializeBooking(BookingDetail b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (JsonGenerator g = JSON.createGenerator(out)) {
            g.writeStartObject();
            g.writeStringField("id", b.id().toString());
            g.writeStringField("reference", b.reference());
            g.writeStringField("departureId", b.departureId().toString());
            g.writeStringField("tarifId", b.tarifId().toString());
            g.writeNumberField("priceXaf", b.priceXaf());
            g.writeStringField("departureAt", b.departureAt().toString());
            g.writeStringField("status", b.status());
            g.writeStringField("createdAt", b.createdAt().toString());
            if (b.cancelledAt() != null) {
                g.writeStringField("cancelledAt", b.cancelledAt().toString());
            }
            g.writeEndObject();
        } catch (IOException ex) {
            throw new IllegalStateException("JSON serialization failed", ex);
        }
        return out.toString(StandardCharsets.UTF_8);
    }

    static BookingDetail deserializeBooking(String json) {
        Map<String, Object> fields = parseFlatObject(json);
        return new BookingDetail(
                UUID.fromString((String) fields.get("id")),
                (String) fields.get("reference"),
                UUID.fromString((String) fields.get("departureId")),
                UUID.fromString((String) fields.get("tarifId")),
                ((Number) fields.get("priceXaf")).intValue(),
                Instant.parse((String) fields.get("departureAt")),
                (String) fields.get("status"),
                Instant.parse((String) fields.get("createdAt")),
                fields.containsKey("cancelledAt") ? Instant.parse((String) fields.get("cancelledAt")) : null);
    }

    static String serializeReceiptData(
            String reference,
            String agencyName,
            String operator,
            String origin,
            String destination,
            Instant departureAt,
            int priceXaf,
            String category,
            String passengerName,
            String status,
            String paymentState) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (JsonGenerator g = JSON.createGenerator(out)) {
            g.writeStartObject();
            g.writeStringField("reference", reference);
            g.writeStringField("agencyName", agencyName);
            g.writeStringField("operator", operator);
            g.writeStringField("origin", origin);
            g.writeStringField("destination", destination);
            g.writeStringField("departureAt", departureAt.toString());
            g.writeNumberField("priceXaf", priceXaf);
            g.writeStringField("category", category);
            g.writeStringField("passengerName", passengerName);
            g.writeStringField("status", status);
            g.writeStringField("paymentState", paymentState);
            g.writeEndObject();
        } catch (IOException ex) {
            throw new IllegalStateException("Receipt serialization failed", ex);
        }
        return out.toString(StandardCharsets.UTF_8);
    }

    private static Map<String, Object> parseFlatObject(String json) {
        Map<String, Object> map = new LinkedHashMap<>();
        try (JsonParser p = JSON.createParser(json)) {
            if (p.nextToken() != JsonToken.START_OBJECT) {
                throw new IllegalStateException("Invalid stored JSON object");
            }
            while (p.nextToken() != JsonToken.END_OBJECT) {
                String name = p.currentName();
                JsonToken val = p.nextToken();
                if (val == JsonToken.VALUE_STRING) map.put(name, p.getText());
                else if (val == JsonToken.VALUE_NUMBER_INT) map.put(name, p.getLongValue());
                else if (val == JsonToken.VALUE_TRUE) map.put(name, Boolean.TRUE);
                else if (val == JsonToken.VALUE_FALSE) map.put(name, Boolean.FALSE);
                else if (val == JsonToken.VALUE_NULL) map.put(name, null);
                else throw new IllegalStateException("Unexpected JSON token");
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to parse stored JSON", ex);
        }
        return map;
    }
}
