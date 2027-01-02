package cm.allgo.model;

/** Ligne d'historique renvoyée par LIST_MY_BOOKINGS (source : serveur). */
public final class BookingSummary {

    public static final String STATUS_CANCELLED = "CANCELLED";

    private final String id;
    private final String reference;
    private final String departureId;
    private final String agencyName;
    private final String origin;
    private final String destination;
    private final String departureAt;
    private final int priceXaf;
    private final String status;
    private final String createdAt;

    public BookingSummary(String id, String reference, String departureId,
                          String agencyName, String origin, String destination,
                          String departureAt, int priceXaf, String status,
                          String createdAt) {
        this.id = id;
        this.reference = reference;
        this.departureId = departureId;
        this.agencyName = agencyName;
        this.origin = origin;
        this.destination = destination;
        this.departureAt = departureAt;
        this.priceXaf = priceXaf;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getReference() { return reference; }
    public String getDisplayReference() {
        return reference == null || reference.trim().isEmpty() ? id : reference;
    }
    public String getDepartureId() { return departureId; }
    public String getAgencyName() { return agencyName; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public String getDepartureAt() { return departureAt; }
    public int getPriceXaf() { return priceXaf; }
    public String getStatus() { return status; }
    public String getCreatedAt() { return createdAt; }

    public boolean isCancelled() { return STATUS_CANCELLED.equals(status); }
}
