package cm.allgo.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vue par départ : les items (departureId, tarifId) d'une même page ou de
 * plusieurs pages sont regroupés pour afficher agence, heure et tarifs comparables.
 */
public final class DepartureGroup {

    private final String departureId;
    private final String agencyName;
    private final String from;
    private final String to;
    private final String date;
    private final String departureTime;
    private final List<Offer> tariffs = new ArrayList<>();

    public DepartureGroup(Offer first) {
        this.departureId = first.getDepartureId();
        this.agencyName = first.getAgencyName();
        this.from = first.getFrom();
        this.to = first.getTo();
        this.date = first.getDate();
        this.departureTime = first.getDepartureTime();
        addTariff(first);
    }

    public String getDepartureId() { return departureId; }
    public String getAgencyName() { return agencyName; }
    public String getFrom() { return from; }
    public String getTo() { return to; }
    public String getDate() { return date; }
    public String getDepartureTime() { return departureTime; }
    public List<Offer> getTariffs() { return tariffs; }

    /** Un tarif identique reçu sur deux pages ne doit pas être affiché deux fois. */
    public boolean addTariff(Offer offer) {
        if (offer == null || !sameDeparture(offer.getDepartureId())) return false;
        for (Offer existing : tariffs) {
            if (equalId(existing.getTarifId(), offer.getTarifId())) return false;
        }
        tariffs.add(offer);
        return true;
    }

    /** Remplace les tarifs par ceux de GET_DEPART en conservant l'en-tête du groupe. */
    public void setTariffs(List<Offer> offers) {
        tariffs.clear();
        if (offers == null) return;
        for (Offer offer : offers) {
            addTariff(offer);
        }
    }

    public int getCheapestPriceXaf() {
        int cheapest = Integer.MAX_VALUE;
        for (Offer offer : tariffs) {
            if (offer.getPriceXaf() < cheapest) cheapest = offer.getPriceXaf();
        }
        return cheapest == Integer.MAX_VALUE ? 0 : cheapest;
    }

    public int getTotalSeatsLeft() {
        int max = 0;
        for (Offer offer : tariffs) {
            if (offer.getSeatsLeft() > max) max = offer.getSeatsLeft();
        }
        return max;
    }

    private boolean sameDeparture(String id) {
        return departureId.equals(id == null ? "" : id);
    }

    private static boolean equalId(String a, String b) {
        return a != null && !a.isEmpty() && a.equals(b);
    }

    /** Regroupe les items par departureId dans l'ordre de première apparition. */
    public static List<DepartureGroup> fromOffers(List<Offer> offers) {
        Map<String, DepartureGroup> groups = new LinkedHashMap<>();
        if (offers == null) return new ArrayList<>();
        for (Offer offer : offers) {
            if (offer == null || offer.getDepartureId() == null
                    || offer.getDepartureId().isEmpty()) {
                continue;
            }
            DepartureGroup group = groups.get(offer.getDepartureId());
            if (group == null) {
                group = new DepartureGroup(offer);
                groups.put(offer.getDepartureId(), group);
            } else {
                group.addTariff(offer);
            }
        }
        return new ArrayList<>(groups.values());
    }
}
