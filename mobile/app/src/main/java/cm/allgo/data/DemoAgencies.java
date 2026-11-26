package cm.allgo.data;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.model.Agency;

/** Agences FICTIVES pour la démonstration de proximité. */
public final class DemoAgencies {

    private DemoAgencies() { }

    public static List<Agency> all() {
        List<Agency> agencies = new ArrayList<>();
        agencies.add(new Agency("Agence Démo Express", "Yaoundé", 3.8667, 11.5167));
        agencies.add(new Agency("Agence Démo Confort", "Douala", 4.0511, 9.7679));
        agencies.add(new Agency("Agence Démo Voyages", "Yaoundé", 3.8700, 11.5200));
        agencies.add(new Agency("Agence Démo Centre", "Douala", 4.0500, 9.7700));
        agencies.add(new Agency("Agence Démo Nord", "Garoua", 9.3000, 13.4000));
        agencies.add(new Agency("Agence Démo Ouest", "Bafoussam", 5.4800, 10.4200));
        return agencies;
    }
}
