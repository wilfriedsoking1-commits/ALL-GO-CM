package cm.allgo.model;

public class Offer {
    private final String agencyName;
    private final String from;
    private final String to;
    private final String date;
    private final String departureTime;
    private final int priceXaf;
    private final int seatsLeft;

    public Offer(String agencyName, String from, String to, String date,
                 String departureTime, int priceXaf, int seatsLeft) {
        this.agencyName = agencyName;
        this.from = from;
        this.to = to;
        this.date = date;
        this.departureTime = departureTime;
        this.priceXaf = priceXaf;
        this.seatsLeft = seatsLeft;
    }

    public String getAgencyName() { return agencyName; }
    public String getFrom() { return from; }
    public String getTo() { return to; }
    public String getDate() { return date; }
    public String getDepartureTime() { return departureTime; }
    public int getPriceXaf() { return priceXaf; }
    public int getSeatsLeft() { return seatsLeft; }
}
