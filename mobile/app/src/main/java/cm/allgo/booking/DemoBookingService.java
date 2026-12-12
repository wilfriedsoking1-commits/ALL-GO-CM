package cm.allgo.booking;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;

import java.util.Locale;

import cm.allgo.session.SessionStore;

/**
 * Réservations FICTIVES, stockées localement.
 * Un même UUID ne crée qu'une seule réservation : la reprise est idempotente.
 */
public final class DemoBookingService implements BookingService {

    private static final String PREFS = "allgo_demo_bookings";
    private static final String PREFIX = "booking_";
    private static final long FAKE_DELAY_MS = 700L;

    private final SharedPreferences prefs;
    private final BookingHistoryStore history;
    private final String requestPrefix;
    private final Handler ui = new Handler(Looper.getMainLooper());

    public DemoBookingService(Context context) {
        Context app = context.getApplicationContext();
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        history = new BookingHistoryStore(app);
        requestPrefix = PREFIX + SessionStore.ownerKey(app) + "_";
    }

    @Override
    public void createBooking(BookingRequest request, boolean simulateLostResponse,
                              Callback callback) {
        ui.postDelayed(() -> {
            String requestId = request.getRequestId();
            String bookingId = prefs.getString(requestPrefix + requestId, null);
            if (bookingId == null) {
                bookingId = "RES-DEMO-" + requestId.substring(0, 8).toUpperCase(Locale.US);
                prefs.edit().putString(requestPrefix + requestId, bookingId).apply();
            }
            if (simulateLostResponse) {
                // La réservation existe mais la réponse est perdue : jamais « échoué ».
                callback.onResult(BookingResult.unknown("réponse perdue"));
            } else {
                callback.onResult(BookingResult.confirmed(bookingId));
            }
        }, FAKE_DELAY_MS);
    }

    @Override
    public void checkStatus(String requestId, Callback callback) {
        ui.postDelayed(() -> {
            String bookingId = prefs.getString(requestPrefix + requestId, null);
            if (bookingId != null) {
                callback.onResult(BookingResult.confirmed(bookingId));
            } else {
                // NOT_FOUND n'est pas une preuve d'échec : on garde le même UUID.
                callback.onResult(BookingResult.unknown("statut non trouvé"));
            }
        }, FAKE_DELAY_MS);
    }

    @Override
    public void cancelBooking(String bookingId, Callback callback) {
        ui.postDelayed(() -> {
            BookingRecord record = history.find(bookingId);
            if (record == null) {
                callback.onResult(BookingResult.unknown("réservation introuvable"));
                return;
            }
            if (record.isCancelled()) {
                // Idempotent : une seconde annulation ne change rien.
                callback.onResult(BookingResult.cancelled(bookingId));
                return;
            }
            try {
                history.save(record.asCancelled(String.valueOf(System.currentTimeMillis())));
                callback.onResult(BookingResult.cancelled(bookingId));
            } catch (JSONException e) {
                callback.onResult(BookingResult.unknown("historique illisible"));
            }
        }, FAKE_DELAY_MS);
    }
}
