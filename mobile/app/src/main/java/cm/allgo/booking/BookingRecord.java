package cm.allgo.booking;

import org.json.JSONException;
import org.json.JSONObject;

/** Réservation confirmée conservée localement : démo fictive ou serveur réel. */
public final class BookingRecord {

    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private final String bookingId;
    private final String requestId;
    private final String agency;
    private final String from;
    private final String to;
    private final String date;
    private final String time;
    private final int priceXaf;
    private final int seats;
    private final String status;
    private final String cancelledAt;
    private final String reference;
    private final boolean remote;

    public BookingRecord(String bookingId, String requestId, String agency,
                         String from, String to, String date, String time,
                         int priceXaf, int seats) {
        this(bookingId, requestId, agency, from, to, date, time,
                priceXaf, seats, STATUS_CONFIRMED, null, null, false);
    }

    public BookingRecord(String bookingId, String requestId, String agency,
                         String from, String to, String date, String time,
                         int priceXaf, int seats, String status, String cancelledAt) {
        this(bookingId, requestId, agency, from, to, date, time,
                priceXaf, seats, status, cancelledAt, null, false);
    }

    public BookingRecord(String bookingId, String requestId, String agency,
                         String from, String to, String date, String time,
                         int priceXaf, int seats, String status, String cancelledAt,
                         String reference, boolean remote) {
        this.bookingId = bookingId;
        this.requestId = requestId;
        this.agency = agency;
        this.from = from;
        this.to = to;
        this.date = date;
        this.time = time;
        this.priceXaf = priceXaf;
        this.seats = seats;
        this.status = status == null ? STATUS_CONFIRMED : status;
        this.cancelledAt = cancelledAt;
        this.reference = reference;
        this.remote = remote;
    }

    public String getBookingId() { return bookingId; }
    public String getRequestId() { return requestId; }
    public String getAgency() { return agency; }
    public String getFrom() { return from; }
    public String getTo() { return to; }
    public String getDate() { return date; }
    public String getTime() { return time; }
    public int getPriceXaf() { return priceXaf; }
    public int getSeats() { return seats; }
    public String getStatus() { return status; }
    public String getCancelledAt() { return cancelledAt; }
    public String getReference() { return reference; }

    /** Référence à afficher : référence serveur si présente, sinon identifiant local. */
    public String getDisplayReference() {
        return reference == null || reference.trim().isEmpty() ? bookingId : reference;
    }

    /** Vrai pour une réservation créée sur le serveur (annulation distante). */
    public boolean isRemote() { return remote; }

    public boolean isCancelled() {
        return STATUS_CANCELLED.equals(status);
    }

    /** Copie la réservation à l'état annulé (idempotent côté appelant). */
    public BookingRecord asCancelled(String cancelledAt) {
        return new BookingRecord(bookingId, requestId, agency, from, to, date, time,
                priceXaf, seats, STATUS_CANCELLED, cancelledAt, reference, remote);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("bookingId", bookingId);
        json.put("requestId", requestId);
        json.put("agency", agency);
        json.put("from", from);
        json.put("to", to);
        json.put("date", date);
        json.put("time", time);
        json.put("priceXaf", priceXaf);
        json.put("seats", seats);
        json.put("status", status);
        json.put("cancelledAt", cancelledAt == null ? JSONObject.NULL : cancelledAt);
        json.put("reference", reference == null ? JSONObject.NULL : reference);
        json.put("remote", remote);
        return json;
    }

    public static BookingRecord fromJson(String raw) throws JSONException {
        JSONObject json = new JSONObject(raw);
        String reference = json.has("reference") && !json.isNull("reference")
                ? json.optString("reference")
                : null;
        return new BookingRecord(
                json.optString("bookingId", ""),
                json.optString("requestId", ""),
                json.optString("agency", ""),
                json.optString("from", ""),
                json.optString("to", ""),
                json.optString("date", ""),
                json.optString("time", ""),
                json.optInt("priceXaf", 0),
                json.optInt("seats", 0),
                json.optString("status", STATUS_CONFIRMED),
                json.has("cancelledAt") && !json.isNull("cancelledAt")
                        ? json.optString("cancelledAt")
                        : null,
                reference,
                json.optBoolean("remote", false));
    }
}
