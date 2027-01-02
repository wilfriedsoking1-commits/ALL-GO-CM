package cm.allgo.network;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.model.BookingReceipt;
import cm.allgo.model.BookingSummary;

/** Convertit les réponses LIST_MY_BOOKINGS et GET_BOOKING_RECEIPT du serveur. */
public final class BookingMapper {

    private BookingMapper() { }

    public static List<BookingSummary> listFromApiResult(ApiResult result) throws JSONException {
        if (result == null || !result.isOk() || result.getData() == null) {
            throw new JSONException("Réponse OK attendue");
        }
        return listFromDataJson(result.getData());
    }

    public static List<BookingSummary> listFromDataJson(String dataJson) throws JSONException {
        JSONObject data = new JSONObject(dataJson);
        JSONArray items = data.optJSONArray("items");
        if (items == null) {
            throw new JSONException("Champ items absent");
        }
        List<BookingSummary> summaries = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            String id = text(item, "id");
            if (id.isEmpty()) {
                throw new JSONException("Identifiant de réservation absent");
            }
            summaries.add(new BookingSummary(
                    id,
                    text(item, "reference"),
                    text(item, "departureId"),
                    text(item, "agencyName"),
                    text(item, "origin"),
                    text(item, "destination"),
                    text(item, "departureAt"),
                    item.optInt("priceXaf", 0),
                    text(item, "status"),
                    text(item, "createdAt")));
        }
        return summaries;
    }

    public static String nextCursorFromDataJson(String dataJson) throws JSONException {
        JSONObject data = new JSONObject(dataJson);
        return data.isNull("nextCursor") ? null : data.optString("nextCursor", null);
    }

    public static BookingReceipt receiptFromApiResult(ApiResult result) throws JSONException {
        if (result == null || !result.isOk() || result.getData() == null) {
            throw new JSONException("Réponse OK attendue");
        }
        return receiptFromDataJson(result.getData());
    }

    public static BookingReceipt receiptFromDataJson(String dataJson) throws JSONException {
        JSONObject data = new JSONObject(dataJson);
        String reference = text(data, "reference");
        JSONObject departure = data.optJSONObject("departure");
        JSONObject passenger = data.optJSONObject("passenger");
        if (reference.isEmpty() || departure == null) {
            throw new JSONException("Reçu de réservation incomplet");
        }
        return new BookingReceipt(
                null,
                reference,
                text(departure, "agencyName"),
                text(departure, "operator"),
                text(departure, "origin"),
                text(departure, "destination"),
                text(departure, "departureAt"),
                departure.optInt("priceXaf", 0),
                text(departure, "category"),
                passenger == null ? "" : text(passenger, "displayName"),
                text(data, "status"),
                text(data, "paymentState"),
                text(data, "issuedAt"));
    }

    /** "2027-01-03T07:30:00..." -> {"2027-01-03", "07:30"} ; sinon valeurs brutes. */
    public static String[] splitDepartureAt(String departureAt) {
        String value = departureAt == null ? "" : departureAt.trim();
        if (value.length() >= 16 && value.charAt(4) == '-' && value.charAt(7) == '-'
                && value.charAt(10) == 'T' && value.charAt(13) == ':') {
            String date = value.substring(0, 10);
            String[] d = date.split("-");
            String displayDate = d.length == 3 ? d[2] + "/" + d[1] + "/" + d[0] : date;
            return new String[]{displayDate, value.substring(11, 16)};
        }
        return new String[]{value, ""};
    }

    private static String text(JSONObject json, String key) {
        Object value = json.opt(key);
        return value == null || value == JSONObject.NULL ? "" : String.valueOf(value).trim();
    }
}
