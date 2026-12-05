package cm.allgo.booking;

/** Interface pour pouvoir remplacer la démo par l'API réseau au jalon 4. */
public interface BookingService {

    interface Callback {
        void onResult(BookingResult result);
    }

    /** simulateLostResponse sert uniquement au scénario de test « réponse perdue ». */
    void createBooking(BookingRequest request, boolean simulateLostResponse, Callback callback);

    void checkStatus(String requestId, Callback callback);

    /** Annulation idempotente : annuler deux fois ne restitue qu'une seule place. */
    void cancelBooking(String bookingId, Callback callback);
}
