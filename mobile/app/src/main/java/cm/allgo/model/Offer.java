package cm.allgo.model;

public class Offer {
    private final String offerId;
    private final String tarifId;
    private final String agencyName;
    private final String from;
    private final String to;
    private final String date;
    private final String departureTime;
    private final int priceXaf;
    private final int seatsLeft;

    public Offer(String agencyName, String from, String to, String date,
                 String departureTime, int priceXaf, int seatsLeft) {
        this(null, null, agencyName, from, to, date, departureTime, priceXaf, seatsLeft);
    }

    public Offer(String offerId, String tarifId, String agencyName, String from, String to,
                 String date, String departureTime, int priceXaf, int seatsLeft) {
        this.offerId = offerId;
        this.tarifId = tarifId;
        this.agencyName = agencyName;
        this.from = from;
        this.to = to;
        this.date = date;
        this.departureTime = departureTime;
        this.priceXaf = priceXaf;
        this.seatsLeft = seatsLeft;
    }

    public String getOfferId() { return offerId; }
    public String getTarifId() { return tarifId; }
    public boolean isServerOffer() { return offerId != null && !offerId.isEmpty(); }
    public String getAgencyName() { return agencyName; }
    public String getFrom() { return from; }
    public String getTo() { return to; }
    public String getDate() { return date; }
    public String getDepartureTime() { return departureTime; }
    public int getPriceXaf() { return priceXaf; }
    public int getSeatsLeft() { return seatsLeft; }
}
