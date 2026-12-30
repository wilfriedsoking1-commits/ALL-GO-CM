package cm.allgo.network;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.model.Agency;

/** Convertit les réponses SEARCH_AGENCIES et GET_AGENCY en objets Agency. */
public final class AgencyMapper {

    private AgencyMapper() { }

    /** Une page d'agences et le curseur de la suivante (pagination serveur). */
    public static final class AgenciesPage {
        private final List<Agency> agencies;
        private final String nextCursor;

        AgenciesPage(List<Agency> agencies, String nextCursor) {
            this.agencies = agencies;
            this.nextCursor = nextCursor;
        }

        public List<Agency> getAgencies() {
            return agencies;
        }

        public String getNextCursor() {
            return nextCursor;
        }

        public boolean hasMore() {
            return nextCursor != null && !nextCursor.isEmpty();
        }
    }

    public static AgenciesPage fromApiResult(ApiResult result) throws JSONException {
        if (result == null || !result.isOk() || result.getData() == null) {
            throw new JSONException("Réponse OK attendue");
        }
        return fromDataJson(result.getData());
    }

    public static AgenciesPage fromDataJson(String dataJson) throws JSONException {
        JSONObject data = new JSONObject(dataJson);
        JSONArray items = data.getJSONArray("items");
        List<Agency> agencies = new ArrayList<>();
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                agencies.add(fromItem(items.getJSONObject(i)));
            }
        }
        Object cursor = data.opt("nextCursor");
        String nextCursor = (cursor == null || cursor == JSONObject.NULL)
                ? null
                : String.valueOf(cursor);
        return new AgenciesPage(agencies, nextCursor);
    }

    /** GET_AGENCY renvoie directement l'agence avec latitude et longitude. */
    public static Agency fromAgencyDataJson(String dataJson) throws JSONException {
        return fromItem(new JSONObject(dataJson));
    }

    private static Agency fromItem(JSONObject item) throws JSONException {
        if (text(item, "agencyId").isEmpty()) {
            throw new JSONException("Identifiant agence absent");
        }
        Object distance = item.opt("distanceKm");
        Float distanceKm = (distance == null || distance == JSONObject.NULL)
                ? null
                : (float) item.optDouble("distanceKm", Double.NaN);
        return new Agency(
                text(item, "agencyId"),
                text(item, "name"),
                text(item, "operator"),
                text(item, "city"),
                text(item, "district"),
                text(item, "address"),
                num(item, "latitude"),
                num(item, "longitude"),
                distanceKm);
    }

    private static String text(JSONObject item, String key) {
        Object value = item.opt(key);
        return (value == null || value == JSONObject.NULL) ? "" : String.valueOf(value);
    }

    private static double num(JSONObject item, String key) {
        Object value = item.opt(key);
        return (value == null || value == JSONObject.NULL) ? Double.NaN : item.optDouble(key, Double.NaN);
    }
}
