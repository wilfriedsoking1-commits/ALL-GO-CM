package cm.allgo.booking;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Date;

import cm.allgo.network.ApiClient;
import cm.allgo.network.ApiResult;
import cm.allgo.network.ServerConfig;
import cm.allgo.session.SessionStore;

/** Réservations réelles contre le serveur M2, avec reprise par requestId. */
public final class ApiBookingService implements BookingService {

    private final ApiClient api = new ApiClient();
    private final BookingHistoryStore history;
    private final SessionStore session;
    private final String host;

    public ApiBookingService(Context context) {
        Context app = context.getApplicationContext();
        history = new BookingHistoryStore(app);
        session = new SessionStore(app);
        host = ServerConfig.host(app);
        api.configure(host, ApiClient.DEFAULT_PORT);
        api.setSessionToken(session.getToken());
    }

    public static boolean isAvailable(Context context) {
        return !ServerConfig.host(context).isEmpty() && new SessionStore(context).isLoggedIn();
    }

    @Override
    public void createBooking(BookingRequest request, boolean simulateLostResponse,
                              Callback callback) {
        if (!ready(callback)) return;
        if (request == null || request.getOffer() == null
                || !request.getOffer().isServerOffer()) {
            if (callback != null) callback.onResult(
                    BookingResult.unknown("Offre serveur incomplète"));
            return;
        }
        api.createBooking(
                request.getRequestId(),
                request.getOffer().getDepartureId(),
                request.getOffer().getTarifId(),
                simulateLostResponse,
                result -> callback.onResult(parseBooking(result, "CONFIRMED")));
    }

    @Override
    public void checkStatus(String requestId, Callback callback) {
        if (!ready(callback)) return;
        api.getRequestStatus(requestId, result -> {
            if (!result.isOk()) {
                callback.onResult(BookingResult.unknown(result.getLabel()));
                return;
            }
            try {
                JSONObject data = new JSONObject(result.getData());
                if (!"COMPLETED".equals(data.optString("state"))) {
                    callback.onResult(BookingResult.unknown(
                            "Résultat encore inconnu : la demande peut être rejouée"));
                    return;
                }
                callback.onResult(parseBookingObject(data.optJSONObject("booking"), "CONFIRMED"));
            } catch (JSONException e) {
                callback.onResult(BookingResult.unknown("Réponse de statut invalide"));
            }
        });
    }

    @Override
    public void cancelBooking(String bookingId, Callback callback) {
        if (!ready(callback)) return;
        api.cancelBooking(bookingId, result -> {
            BookingResult parsed = parseBooking(result, "CANCELLED");
            if (parsed.getStatus() == BookingResult.Status.CANCELLED) {
                BookingRecord record = history.find(bookingId);
                if (record != null) {
                    try {
                        history.save(record.asCancelled(new Date().toString()));
                    } catch (JSONException ignored) {
                        // Le serveur reste la source de vérité ; l'UI se resynchronisera.
                    }
                }
            }
            callback.onResult(parsed);
        });
    }

    private boolean ready(Callback callback) {
        if (host.isEmpty()) {
            if (callback != null) callback.onResult(BookingResult.unknown("Serveur non configuré"));
            return false;
        }
        if (!session.isLoggedIn()) {
            if (callback != null) callback.onResult(BookingResult.unknown("Connexion requise"));
            return false;
        }
        api.setSessionToken(session.getToken());
        return true;
    }

    private static BookingResult parseBooking(ApiResult result, String expectedStatus) {
        if (result == null || !result.isOk()) {
            return BookingResult.unknown(result == null ? "Réponse absente" : result.getLabel());
        }
        try {
            JSONObject data = new JSONObject(result.getData());
            return parseBookingObject(data.optJSONObject("booking"), expectedStatus);
        } catch (JSONException e) {
            return BookingResult.unknown("Réponse de réservation invalide");
        }
    }

    private static BookingResult parseBookingObject(JSONObject booking, String expectedStatus) {
        if (booking == null) return BookingResult.unknown("Réservation absente de la réponse");
        String id = booking.optString("id", "");
        String status = booking.optString("status", "");
        if (id.isEmpty() || !expectedStatus.equals(status)) {
            return BookingResult.unknown("État de réservation inattendu");
        }
        return "CANCELLED".equals(status)
                ? BookingResult.cancelled(id)
                : BookingResult.confirmed(id);
    }

    public void shutdown() {
        api.shutdown();
    }
}
