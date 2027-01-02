package cm.allgo.network;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import cm.allgo.model.Offer;

/** Convertit la réponse JSON de SEARCH_OFFERS en objets Offer pour l'UI. */
public final class OfferMapper {

    private OfferMapper() { }

    /** Une page d'offres et le curseur de la suivante (pagination serveur). */
    public static final class OffersPage {
        private final List<Offer> offers;
        private final String nextCursor;

        OffersPage(List<Offer> offers, String nextCursor) {
            this.offers = offers;
            this.nextCursor = nextCursor;
        }

        public List<Offer> getOffers() {
            return offers;
        }

        public String getNextCursor() {
            return nextCursor;
        }

        public boolean hasMore() {
            return nextCursor != null && !nextCursor.isEmpty();
        }
    }

    public static OffersPage fromApiResult(ApiResult result) throws JSONException {
        if (result == null || !result.isOk() || result.getData() == null) {
            throw new JSONException("Réponse OK attendue");
        }
        return fromDataJson(result.getData());
    }

    public static OffersPage fromDataJson(String dataJson) throws JSONException {
        JSONObject data = new JSONObject(dataJson);
        JSONArray items = data.optJSONArray("items");
        List<Offer> offers = new ArrayList<>();

        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                String[] localTime = toDouala(item.optString("departureAt", ""));
                offers.add(new Offer(
                        departureId(item),
                        text(item, "tarifId"),
                        agencyName(item),
                        text(item, "origin"),
                        text(item, "destination"),
                        localTime[0],
                        localTime[1],
                        item.optInt("priceXaf", 0),
                        item.optInt("remainingSeats", 0),
                        text(item, "category")));
            }
        }

        Object cursor = data.opt("nextCursor");
        String nextCursor = (cursor == null || cursor == JSONObject.NULL)
                ? null
                : String.valueOf(cursor);
        return new OffersPage(offers, nextCursor);
    }

    /** SEARCH_TRAJETS fournit agencyName ; SEARCH_OFFERS fournit operator. */
    private static String agencyName(JSONObject item) {
        String name = text(item, "agencyName");
        return name.isEmpty() ? text(item, "operator") : name;
    }

    /** Le serveur nomme l'identifiant « departureId » ; « id » reste accepté. */
    private static String departureId(JSONObject item) {
        String value = text(item, "departureId");
        return value.isEmpty() ? text(item, "id") : value;
    }

    private static String text(JSONObject item, String key) {
        Object value = item.opt(key);
        return (value == null || value == JSONObject.NULL) ? "" : String.valueOf(value);
    }

    /** departureAt est fourni en UTC ISO 8601 ; affichage en Africa/Douala (+1). */
    public static String[] toDouala(String departureAt) {
        if (departureAt == null || departureAt.length() < 16) {
            return new String[]{"", ""};
        }
        try {
            SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
            parser.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date utc = parser.parse(departureAt.substring(0, 16));

            SimpleDateFormat day = new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE);
            day.setTimeZone(TimeZone.getTimeZone("Africa/Douala"));
            SimpleDateFormat hour = new SimpleDateFormat("HH:mm", Locale.FRANCE);
            hour.setTimeZone(TimeZone.getTimeZone("Africa/Douala"));
            return new String[]{day.format(utc), hour.format(utc)};
        } catch (ParseException e) {
            return new String[]{"", ""};
        }
    }
}
