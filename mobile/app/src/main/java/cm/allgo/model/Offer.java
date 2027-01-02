package cm.allgo.model;

public class Offer {
    private final String departureId;
    private final String tarifId;
    private final String agencyName;
    private final String from;
    private final String to;
    private final String date;
    private final String departureTime;
    private final int priceXaf;
    private final int seatsLeft;
    private final String category;

    public Offer(String agencyName, String from, String to, String date,
                 String departureTime, int priceXaf, int seatsLeft) {
        this(null, null, agencyName, from, to, date, departureTime, priceXaf, seatsLeft, "");
    }

    public Offer(String departureId, String tarifId, String agencyName,
                 String from, String to, String date, String departureTime,
                 int priceXaf, int seatsLeft) {
        this(departureId, tarifId, agencyName, from, to, date, departureTime,
                priceXaf, seatsLeft, "");
    }

    public Offer(String departureId, String tarifId, String agencyName,
                 String from, String to, String date, String departureTime,
                 int priceXaf, int seatsLeft, String category) {
        this.departureId = departureId;
        this.tarifId = tarifId;
        this.agencyName = agencyName;
        this.from = from;
        this.to = to;
        this.date = date;
        this.departureTime = departureTime;
        this.priceXaf = priceXaf;
        this.seatsLeft = seatsLeft;
        this.category = category == null ? "" : category;
    }

    public String getDepartureId() { return departureId; }
    /** Alias de compatibilité (mobile dev) : même valeur que departureId. */
    public String getOfferId() { return departureId; }
    public String getTarifId() { return tarifId; }
    public boolean isServerOffer() {
        return departureId != null && !departureId.isEmpty()
                && tarifId != null && !tarifId.isEmpty();
    }
    public String getAgencyName() { return agencyName; }
    public String getFrom() { return from; }
    public String getTo() { return to; }
    public String getDate() { return date; }
    public String getDepartureTime() { return departureTime; }
    public int getPriceXaf() { return priceXaf; }
    public int getSeatsLeft() { return seatsLeft; }
    public String getCategory() { return category; }
}
