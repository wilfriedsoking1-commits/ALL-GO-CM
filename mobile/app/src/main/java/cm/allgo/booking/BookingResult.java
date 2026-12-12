package cm.allgo.booking;

/** Résultat d'une demande. Un statut non trouvé n'est JAMAIS présenté comme un échec. */
public final class BookingResult {

    public enum Status {
        CONFIRMED, CANCELLED, UNKNOWN
    }

    private final Status status;
    private final String bookingId;
    private final String message;

    private BookingResult(Status status, String bookingId, String message) {
        this.status = status;
        this.bookingId = bookingId;
        this.message = message;
    }

    public static BookingResult confirmed(String bookingId) {
        return new BookingResult(Status.CONFIRMED, bookingId, null);
    }

    public static BookingResult cancelled(String bookingId) {
        return new BookingResult(Status.CANCELLED, bookingId, null);
    }

    public static BookingResult unknown(String message) {
        return new BookingResult(Status.UNKNOWN, null, message);
    }

    public Status getStatus() {
        return status;
    }

    public String getBookingId() {
        return bookingId;
    }

    public String getMessage() {
        return message;
    }
}
