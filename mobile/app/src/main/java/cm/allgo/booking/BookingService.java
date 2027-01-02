package cm.allgo.booking;

/** Contrat de réservation contre le serveur (M1-S6 : plus de service de démonstration). */
public interface BookingService {

    interface Callback {
        void onResult(BookingResult result);
    }

    void createBooking(BookingRequest request, Callback callback);

    /** Reprise après réponse perdue : GET_REQUEST_STATUS avec le même requestId. */
    void checkStatus(String requestId, Callback callback);

    /** Annulation idempotente : annuler deux fois ne restitue qu'une seule place. */
    void cancelBooking(String bookingId, Callback callback);
}
