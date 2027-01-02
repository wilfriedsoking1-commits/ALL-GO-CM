package cm.allgo.network;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.model.DepartureDetail;
import cm.allgo.model.DepartureGroup;
import cm.allgo.model.Offer;

/** Convertit GET_DEPART en DepartureDetail et regroupe les items par departureId. */
public final class DepartureMapper {

    private DepartureMapper() { }

    public static DepartureDetail fromApiResult(ApiResult result) throws JSONException {
        if (result == null || !result.isOk() || result.getData() == null) {
            throw new JSONException("Réponse OK attendue");
        }
        return fromDataJson(result.getData());
    }

    public static DepartureDetail fromDataJson(String dataJson) throws JSONException {
        JSONObject data = new JSONObject(dataJson);
        JSONObject dep = data.optJSONObject("departure");
        if (dep == null) {
            throw new JSONException("Champ departure absent");
        }
        String departureId = text(dep, "departureId");
        if (departureId.isEmpty()) {
            throw new JSONException("Identifiant de départ absent");
        }
        List<DepartureDetail.Tariff> tariffs = new ArrayList<>();
        JSONArray array = dep.optJSONArray("tariffs");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                JSONObject t = array.getJSONObject(i);
                tariffs.add(new DepartureDetail.Tariff(
                        text(t, "tarifId"),
                        text(t, "category"),
                        t.optInt("priceXaf", 0),
                        t.optInt("remainingSeats", 0)));
            }
        }
        return new DepartureDetail(
                departureId,
                text(dep, "agencyId"),
                text(dep, "agencyName"),
                text(dep, "operator"),
                text(dep, "service"),
                text(dep, "origin"),
                text(dep, "destination"),
                text(dep, "departureDate"),
                text(dep, "departureTime"),
                text(dep, "departureAt"),
                dep.optInt("capacity", 0),
                dep.optInt("remainingSeats", 0),
                text(dep, "status"),
                tariffs);
    }

    /** Convertit les tarifs d'un détail en lignes comparables (une Offer par tarifId). */
    public static List<Offer> toOffers(DepartureDetail detail) {
        List<Offer> offers = new ArrayList<>();
        if (detail == null) return offers;
        String[] local = OfferMapper.toDouala(detail.getDepartureAt());
        String date = local[0].isEmpty()
                ? isoToDisplay(detail.getDepartureDate())
                : local[0];
        String time = local[1].isEmpty()
                ? shortTime(detail.getDepartureTime())
                : local[1];
        String agency = detail.getAgencyName().isEmpty()
                ? detail.getOperator()
                : detail.getAgencyName();
        for (DepartureDetail.Tariff tariff : detail.getTariffs()) {
            offers.add(new Offer(
                    detail.getDepartureId(),
                    tariff.getTarifId(),
                    agency,
                    detail.getOrigin(),
                    detail.getDestination(),
                    date,
                    time,
                    tariff.getPriceXaf(),
                    tariff.getRemainingSeats(),
                    tariff.getCategory()));
        }
        return offers;
    }

    /** SEARCH_TRAJETS et SEARCH_DEPARTS renvoient des items (departureId, tarifId). */
    public static List<DepartureGroup> groupByDepartureId(List<Offer> offers) {
        return DepartureGroup.fromOffers(offers);
    }

    private static String isoToDisplay(String iso) {
        if (iso == null || !iso.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return "";
        return iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4);
    }

    private static String shortTime(String time) {
        if (time == null) return "";
        return time.length() >= 5 ? time.substring(0, 5) : time;
    }

    private static String text(JSONObject item, String key) {
        Object value = item.opt(key);
        return (value == null || value == JSONObject.NULL) ? "" : String.valueOf(value);
    }
}
