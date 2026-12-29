package cm.allgo.server.handlers;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.AdminDepartureRow;
import cm.allgo.server.model.DomainModels.AgencyView;
import cm.allgo.server.model.DomainModels.BookingDetail;
import cm.allgo.server.model.DomainModels.BookingListRow;
import cm.allgo.server.model.DomainModels.DepartureSearchRow;
import cm.allgo.server.model.DomainModels.OfferView;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Helpers partages pour l'extraction sure des payloads et le mapping JSON. */
final class HandlerHelper {
    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private HandlerHelper() {}

    static UUID parseUuid(String raw, String notFoundMessage) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException | NullPointerException invalid) {
            throw new ServiceException(ErrorCode.NOT_FOUND, notFoundMessage);
        }
    }

    static String str(Map<String, Object> p, String key) {
        Object v = p.get(key);
        return v == null ? null : (String) v;
    }

    static int limit(Map<String, Object> p) {
        Object v = p.get("limit");
        return v == null ? 10 : ((Number) v).intValue();
    }

    static Integer optInt(Map<String, Object> p, String key) {
        Object v = p.get(key);
        return v == null ? null : ((Number) v).intValue();
    }

    static Double optDouble(Map<String, Object> p, String key) {
        Object v = p.get(key);
        return v == null ? null : ((Number) v).doubleValue();
    }

    static Boolean optBool(Map<String, Object> p, String key) {
        Object v = p.get(key);
        return v == null ? null : (Boolean) v;
    }

    static LocalDate optDate(Map<String, Object> p, String key) {
        String raw = str(p, key);
        return raw == null ? null : LocalDate.parse(raw);
    }

    static LocalTime optTime(Map<String, Object> p, String key) {
        String raw = str(p, key);
        return raw == null ? null : LocalTime.parse(raw);
    }

    static Instant optInstant(Map<String, Object> p, String key) {
        String raw = str(p, key);
        return raw == null ? null : Instant.parse(raw);
    }

    static String formatClock(LocalTime time) {
        return CLOCK_FMT.format(time);
    }

    static Map<String, Object> searchRowMap(DepartureSearchRow r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("departureId", r.departureId().toString());
        m.put("tarifId", r.tarifId().toString());
        m.put("agencyId", r.agencyId().toString());
        m.put("agencyName", r.agencyName());
        m.put("operator", r.operator());
        m.put("service", r.service());
        m.put("origin", r.origin());
        m.put("destination", r.destination());
        m.put("departureAt", r.departureAt().toString());
        m.put("priceXaf", r.priceXaf());
        m.put("remainingSeats", r.remainingSeats());
        m.put("category", r.category());
        return m;
    }

    static Map<String, Object> adminDepartureMap(AdminDepartureRow r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("departureId", r.departureId().toString());
        m.put("agencyId", r.agencyId().toString());
        m.put("trajetId", r.trajetId().toString());
        m.put("service", r.service());
        m.put("origin", r.origin());
        m.put("destination", r.destination());
        m.put("departureAt", r.departureAt().toString());
        m.put("departureDate", r.departureDate().toString());
        m.put("departureTime", formatClock(r.departureTime()));
        m.put("capacity", r.capacity());
        m.put("remainingSeats", r.remainingSeats());
        m.put("status", r.status());
        return m;
    }

    static Map<String, Object> agencyMap(AgencyView a, boolean includeDistance) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("agencyId", a.agencyId().toString());
        m.put("name", a.name());
        m.put("operator", a.operator());
        m.put("city", a.city());
        m.put("district", a.district());
        m.put("address", a.address());
        if (!includeDistance) {
            m.put("latitude", a.latitude());
            m.put("longitude", a.longitude());
        }
        m.put("services", a.services());
        if (includeDistance) {
            m.put("distanceKm", a.distanceKm());
        }
        m.put("active", a.active());
        return m;
    }

    static Map<String, Object> bookingDetailMap(BookingDetail b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.id().toString());
        m.put("reference", b.reference());
        m.put("departureId", b.departureId().toString());
        m.put("tarifId", b.tarifId().toString());
        m.put("priceXaf", b.priceXaf());
        m.put("departureAt", b.departureAt().toString());
        m.put("status", b.status());
        m.put("createdAt", b.createdAt().toString());
        return m;
    }

    static Map<String, Object> bookingListMap(BookingListRow b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.id().toString());
        m.put("reference", b.reference());
        m.put("departureId", b.departureId().toString());
        m.put("agencyName", b.agencyName());
        m.put("origin", b.origin());
        m.put("destination", b.destination());
        m.put("departureAt", b.departureAt().toString());
        m.put("priceXaf", b.priceXaf());
        m.put("status", b.status());
        m.put("createdAt", b.createdAt().toString());
        return m;
    }

    static Map<String, Object> offerMap(OfferView o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.id().toString());
        m.put("mode", o.mode());
        m.put("origin", o.origin());
        m.put("destination", o.destination());
        m.put("departureAt", o.departureAt().toString());
        m.put("priceXaf", o.priceXaf());
        m.put("remainingSeats", o.remainingSeats());
        m.put("operator", o.operator());
        m.put("active", o.active());
        return m;
    }
}
