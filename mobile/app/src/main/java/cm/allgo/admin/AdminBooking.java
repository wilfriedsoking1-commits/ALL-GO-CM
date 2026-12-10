package cm.allgo.admin;

import org.json.JSONObject;

import cm.allgo.network.OfferMapper;

/**
 * Ligne de la liste d'administration (ADMIN_LIST_BOOKINGS), en lecture seule.
 * Les dates arrivent en UTC ISO 8601 et sont affichées en Africa/Douala.
 */
public final class AdminBooking {

    private final String id;
    private final String reference;
    private final String departureId;
    private final String agencyName;
    private final String origin;
    private final String destination;
    private final String date;
    private final String time;
    private final String createdAt;
    private final int priceXaf;
    private final String status;

    private AdminBooking(String id, String reference, String departureId,
                         String agencyName, String origin, String destination,
                         String date, String time, String createdAt,
                         int priceXaf, String status) {
        this.id = id;
        this.reference = reference;
        this.departureId = departureId;
        this.agencyName = agencyName;
        this.origin = origin;
        this.destination = destination;
        this.date = date;
        this.time = time;
        this.createdAt = createdAt;
        this.priceXaf = priceXaf;
        this.status = status;
    }

    public static AdminBooking fromJson(JSONObject item) {
        String[] departure = OfferMapper.toDouala(item.optString("departureAt", ""));
        String[] created = OfferMapper.toDouala(item.optString("createdAt", ""));
        return new AdminBooking(
                text(item, "id"),
                text(item, "reference"),
                text(item, "departureId"),
                text(item, "agencyName"),
                text(item, "origin"),
                text(item, "destination"),
                departure[0],
                departure[1],
                join(created[0], created[1]),
                item.optInt("priceXaf", 0),
                text(item, "status"));
    }

    private static String text(JSONObject item, String key) {
        Object value = item.opt(key);
        return (value == null || value == JSONObject.NULL) ? "" : String.valueOf(value);
    }

    private static String join(String date, String time) {
        if (date.isEmpty()) return "";
        return time.isEmpty() ? date : date + " · " + time;
    }

    public String getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public String getDepartureId() {
        return departureId;
    }

    public String getAgencyName() {
        return agencyName;
    }

    public String getOrigin() {
        return origin;
    }

    public String getDestination() {
        return destination;
    }

    public String getDate() {
        return date;
    }

    public String getTime() {
        return time;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public int getPriceXaf() {
        return priceXaf;
    }

    public String getStatus() {
        return status;
    }

    public boolean isCancelled() {
        return "CANCELLED".equalsIgnoreCase(status);
    }
}
