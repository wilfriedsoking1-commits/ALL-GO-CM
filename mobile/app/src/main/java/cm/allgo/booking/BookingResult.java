package cm.allgo.booking;

/** Résultat d'une demande. Un statut non trouvé n'est JAMAIS présenté comme un échec. */
public final class BookingResult {

    public enum Status {
        CONFIRMED, CANCELLED, UNKNOWN, FAILED
    }

    private final Status status;
    private final String bookingId;
    private final String reference;
    private final String message;

    private BookingResult(Status status, String bookingId, String reference, String message) {
        this.status = status;
        this.bookingId = bookingId;
        this.reference = reference;
        this.message = message;
    }

    public static BookingResult confirmed(String bookingId) {
        return confirmed(bookingId, null);
    }

    public static BookingResult confirmed(String bookingId, String reference) {
        return new BookingResult(Status.CONFIRMED, bookingId, reference, null);
    }

    public static BookingResult cancelled(String bookingId) {
        return cancelled(bookingId, null);
    }

    public static BookingResult cancelled(String bookingId, String reference) {
        return new BookingResult(Status.CANCELLED, bookingId, reference, null);
    }

    /** Résultat incertain : la demande peut avoir abouti, on garde le même UUID. */
    public static BookingResult unknown(String message) {
        return new BookingResult(Status.UNKNOWN, null, null, message);
    }

    /** Échec confirmé par le serveur (capacité, départ passé, droits…). */
    public static BookingResult failed(String message) {
        return new BookingResult(Status.FAILED, null, null, message);
    }

    public Status getStatus() {
        return status;
    }

    /** Identifiant technique : UUID serveur ou référence démo. */
    public String getBookingId() {
        return bookingId;
    }

    /** Référence lisible renvoyée par le serveur, ou null en démo. */
    public String getReference() {
        return reference;
    }

    public String getMessage() {
        return message;
    }
}
