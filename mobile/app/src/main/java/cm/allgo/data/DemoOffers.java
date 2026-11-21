package cm.allgo.data;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.model.Offer;

/** Données de DÉMONSTRATION (fictives) : agences, prix et horaires inventés. */
public final class DemoOffers {

    private DemoOffers() { }

    public static List<Offer> search(String from, String to) {
        List<Offer> offers = new ArrayList<>();
        offers.add(new Offer("Agence Démo Express", from, to, "07:00", 4000, 12));
        offers.add(new Offer("Agence Démo Confort", from, to, "09:30", 5500, 5));
        offers.add(new Offer("Agence Démo Voyages", from, to, "13:00", 3500, 20));
        return offers;
    }
}