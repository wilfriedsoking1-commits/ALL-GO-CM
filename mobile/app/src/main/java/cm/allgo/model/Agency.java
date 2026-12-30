package cm.allgo.model;

/** Agence renvoyée par le serveur (jeu _DEMO fictif) ou par le jeu de démonstration local. */
public final class Agency {

    private final String agencyId;
    private final String name;
    private final String operator;
    private final String city;
    private final String district;
    private final String address;
    private final double latitude;
    private final double longitude;
    private final Float distanceKm;

    /** Constructeur historique du jeu de démonstration local. */
    public Agency(String name, String city, double latitude, double longitude) {
        this("", name, "", city, "", "", latitude, longitude, null);
    }

    public Agency(String agencyId, String name, String operator, String city,
                  String district, String address, double latitude,
                  double longitude, Float distanceKm) {
        this.agencyId = agencyId == null ? "" : agencyId;
        this.name = name == null ? "" : name;
        this.operator = operator == null ? "" : operator;
        this.city = city == null ? "" : city;
        this.district = district == null ? "" : district;
        this.address = address == null ? "" : address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.distanceKm = distanceKm;
    }

    public String getAgencyId() { return agencyId; }
    public String getName() { return name; }
    public String getOperator() { return operator; }
    public String getCity() { return city; }
    public String getDistrict() { return district; }
    public String getAddress() { return address; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public Float getDistanceKm() { return distanceKm; }
}
