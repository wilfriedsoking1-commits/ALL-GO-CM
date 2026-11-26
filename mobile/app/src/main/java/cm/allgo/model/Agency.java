package cm.allgo.model;

/** Agence de démonstration (coordonnées fictives). */
public final class Agency {

    private final String name;
    private final String city;
    private final double latitude;
    private final double longitude;

    public Agency(String name, String city, double latitude, double longitude) {
        this.name = name;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getName() { return name; }
    public String getCity() { return city; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
}
