package cm.allgo.security;

/** Validated coordinates; great-circle distance only, not a route or arrival-time estimate. */
public final class LocationPolicy {
    private LocationPolicy() {}
    public static boolean valid(double latitude, double longitude) {
        return Double.isFinite(latitude) && Double.isFinite(longitude)
            && latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180;
    }
    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        if (!valid(lat1, lon1) || !valid(lat2, lon2)) throw new IllegalArgumentException("Invalid coordinates");
        double dLat = Math.toRadians(lat2-lat1), dLon = Math.toRadians(lon2-lon1);
        double a = Math.sin(dLat/2)*Math.sin(dLat/2)
            + Math.cos(Math.toRadians(lat1))*Math.cos(Math.toRadians(lat2))*Math.sin(dLon/2)*Math.sin(dLon/2);
        return 6371.0088 * 2 * Math.asin(Math.sqrt(Math.max(0, Math.min(1,a))));
    }
}
