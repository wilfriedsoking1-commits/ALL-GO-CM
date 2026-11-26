package cm.allgo.booking;

import org.json.JSONException;
import org.json.JSONObject;

/** Réservation confirmée conservée localement (fictive tant que M2 n'est pas prêt). */
public final class BookingRecord {

    private final String bookingId;
    private final String requestId;
    private final String agency;
    private final String from;
    private final String to;
    private final String date;
    private final String time;
    private final int priceXaf;
    private final int seats;

    public BookingRecord(String bookingId, String requestId, String agency,
                         String from, String to, String date, String time,
                         int priceXaf, int seats) {
        this.bookingId = bookingId;
        this.requestId = requestId;
        this.agency = agency;
        this.from = from;
        this.to = to;
        this.date = date;
        this.time = time;
        this.priceXaf = priceXaf;
        this.seats = seats;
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
        return json;
    }

    public static BookingRecord fromJson(String raw) throws JSONException {
        JSONObject json = new JSONObject(raw);
        return new BookingRecord(
                json.optString("bookingId", ""),
                json.optString("requestId", ""),
                json.optString("agency", ""),
                json.optString("from", ""),
                json.optString("to", ""),
                json.optString("date", ""),
                json.optString("time", ""),
                json.optInt("priceXaf", 0),
                json.optInt("seats", 0));
    }
}
