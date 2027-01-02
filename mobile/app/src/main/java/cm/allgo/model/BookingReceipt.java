package cm.allgo.model;

/** Reçu de réservation renvoyé par GET_BOOKING_RECEIPT (source : serveur). */
public final class BookingReceipt {

    public static final String STATUS_CANCELLED = "CANCELLED";

    private final String bookingId;
    private final String reference;
    private final String agencyName;
    private final String operator;
    private final String origin;
    private final String destination;
    private final String departureAt;
    private final int priceXaf;
    private final String category;
    private final String passengerDisplayName;
    private final String status;
    private final String paymentState;
    private final String issuedAt;

    public BookingReceipt(String bookingId, String reference, String agencyName,
                          String operator, String origin, String destination,
                          String departureAt, int priceXaf, String category,
                          String passengerDisplayName, String status,
                          String paymentState, String issuedAt) {
        this.bookingId = bookingId;
        this.reference = reference;
        this.agencyName = agencyName;
        this.operator = operator;
        this.origin = origin;
        this.destination = destination;
        this.departureAt = departureAt;
        this.priceXaf = priceXaf;
        this.category = category;
        this.passengerDisplayName = passengerDisplayName;
        this.status = status;
        this.paymentState = paymentState;
        this.issuedAt = issuedAt;
    }

    public String getBookingId() { return bookingId; }
    public String getReference() { return reference; }
    public String getAgencyName() { return agencyName; }
    public String getOperator() { return operator; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public String getDepartureAt() { return departureAt; }
    public int getPriceXaf() { return priceXaf; }
    public String getCategory() { return category; }
    public String getPassengerDisplayName() { return passengerDisplayName; }
    public String getStatus() { return status; }
    public String getPaymentState() { return paymentState; }
    public String getIssuedAt() { return issuedAt; }

    public boolean isCancelled() { return STATUS_CANCELLED.equals(status); }
}
