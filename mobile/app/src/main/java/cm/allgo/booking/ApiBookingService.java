package cm.allgo.booking;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import cm.allgo.R;
import cm.allgo.model.Offer;
import cm.allgo.network.ApiClient;
import cm.allgo.network.ApiResult;
import cm.allgo.network.ServerConfig;
import cm.allgo.session.SessionStore;

/**
 * Réservations réelles (F09) : création, reprise après perte de réponse et
 * annulation contre le serveur ALL GO CM. Le jeton de session est requis.
 */
public final class ApiBookingService implements BookingService {

    private final Context context;
    private final ApiClient api = new ApiClient();
    private final SessionStore session;
    private final BookingHistoryStore history;

    public ApiBookingService(Context context) {
        this.context = context.getApplicationContext();
        this.session = new SessionStore(this.context);
        this.history = new BookingHistoryStore(this.context);
    }

    public boolean hasSession() {
        return session.isLoggedIn();
    }

    @Override
    public void createBooking(BookingRequest request, boolean simulateLostResponse,
                              Callback callback) {
        String problem = prepare();
        if (problem != null) {
            deliver(callback, BookingResult.failed(problem));
            return;
        }
        Offer offer = request.getOffer();
        if (offer == null || !offer.isServerOffer() || isBlank(offer.getTarifId())) {
            deliver(callback, BookingResult.failed(
                    context.getString(R.string.booking_error_not_found)));
            return;
        }

        api.createBooking(request.getRequestId(), offer.getOfferId(), offer.getTarifId(),
                result -> {
                    if (!result.isOk()) {
                        deliver(callback, isDefinitive(result)
                                ? BookingResult.failed(describe(result))
                                : BookingResult.unknown(describe(result)));
                        return;
                    }
                    ParsedBooking booking = parseBooking(result.getData());
                    if (booking == null) {
                        deliver(callback, BookingResult.unknown(
                                context.getString(R.string.booking_error_bad_response)));
                        return;
                    }
                    if (simulateLostResponse) {
                        // La réservation existe côté serveur : on simule seulement la perte
                        // de la réponse, puis « Vérifier le statut » la retrouve.
                        deliver(callback, BookingResult.unknown(
                                context.getString(R.string.booking_lost_simulated)));
                    } else {
                        deliver(callback, BookingResult.confirmed(
                                booking.id, booking.reference));
                    }
                });
    }

    @Override
    public void checkStatus(String requestId, Callback callback) {
        String problem = prepare();
        if (problem != null) {
            deliver(callback, BookingResult.unknown(problem));
            return;
        }
        api.getRequestStatus(requestId, result -> {
            if (!result.isOk()) {
                deliver(callback, BookingResult.unknown(describe(result)));
                return;
            }
            try {
                JSONObject data = new JSONObject(result.getData());
                String state = data.optString("state", "");
                JSONObject booking = data.optJSONObject("booking");
                if ("COMPLETED".equals(state) && booking != null) {
                    String id = booking.optString("id", "");
                    String reference = booking.optString("reference", "");
                    String status = booking.optString("status", "CONFIRMED");
                    if (id.isEmpty()) {
                        deliver(callback, BookingResult.unknown(
                                context.getString(R.string.booking_error_bad_response)));
                        return;
                    }
                    if ("CANCELLED".equals(status)) {
                        deliver(callback, BookingResult.cancelled(id, emptyToNull(reference)));
                    } else {
                        deliver(callback, BookingResult.confirmed(id, emptyToNull(reference)));
                    }
                } else {
                    deliver(callback, BookingResult.unknown(
                            context.getString(R.string.booking_status_not_found)));
                }
            } catch (JSONException e) {
                deliver(callback, BookingResult.unknown(
                        context.getString(R.string.booking_error_bad_response)));
            }
        });
    }

    @Override
    public void cancelBooking(String bookingId, Callback callback) {
        String problem = prepare();
        if (problem != null) {
            deliver(callback, BookingResult.failed(problem));
            return;
        }
        api.cancelBooking(bookingId, result -> {
            if (!result.isOk()) {
                deliver(callback, isDefinitive(result)
                        ? BookingResult.failed(describe(result))
                        : BookingResult.unknown(describe(result)));
                return;
            }
            try {
                JSONObject data = new JSONObject(result.getData());
                JSONObject booking = data.optJSONObject("booking");
                String status = booking == null ? "" : booking.optString("status", "");
                String reference = booking == null
                        ? null
                        : emptyToNull(booking.optString("reference", ""));
                if (booking == null || "CANCELLED".equals(status)) {
                    markLocalCancelled(bookingId);
                    deliver(callback, BookingResult.cancelled(bookingId, reference));
                } else {
                    deliver(callback, BookingResult.unknown(
                            context.getString(R.string.booking_error_bad_response)));
                }
            } catch (JSONException e) {
                deliver(callback, BookingResult.unknown(
                        context.getString(R.string.booking_error_bad_response)));
            }
        });
    }

    public void shutdown() {
        api.shutdown();
    }

    /** Vérifie session et adresse, puis configure le client. */
    private String prepare() {
        if (!session.isLoggedIn()) {
            return context.getString(R.string.booking_error_unauthenticated);
        }
        String host = ServerConfig.host(context);
        if (host.isEmpty()) {
            return context.getString(R.string.booking_error_no_server);
        }
        api.configure(host, ApiClient.DEFAULT_PORT);
        api.setSessionToken(session.getToken());
        return null;
    }

    /** Met à jour l'historique local après une annulation confirmée par le serveur. */
    private void markLocalCancelled(String bookingId) {
        BookingRecord record = history.find(bookingId);
        if (record == null || record.isCancelled()) return;
        try {
            history.save(record.asCancelled(String.valueOf(System.currentTimeMillis())));
        } catch (JSONException ignored) {
            // L'annulation serveur reste valide ; l'historique sera relu tel quel.
        }
    }

    /**
     * Un échec n'est définitif que si le serveur a explicitement refusé la demande.
     * Les timeouts et erreurs internes restent « inconnus » pour conserver l'UUID.
     */
    private static boolean isDefinitive(ApiResult result) {
        if (result.getKind() != ApiResult.Kind.ERROR) return false;
        String code = result.getCode();
        if (code == null) return false;
        switch (code) {
            case "BAD_REQUEST":
            case "UNSUPPORTED_VERSION":
            case "UNKNOWN_ACTION":
            case "UNAUTHENTICATED":
            case "FORBIDDEN":
            case "NOT_FOUND":
            case "NO_CAPACITY":
            case "ALREADY_DEPARTED":
            case "REQUEST_ID_CONFLICT":
                return true;
            default:
                return false;
        }
    }

    private String describe(ApiResult result) {
        if (result.getKind() == ApiResult.Kind.TIMEOUT) {
            return context.getString(R.string.booking_error_unreachable);
        }
        if (result.getKind() == ApiResult.Kind.INVALID_RESPONSE) {
            return context.getString(R.string.booking_error_bad_response);
        }
        String code = result.getCode();
        if (code != null) {
            switch (code) {
                case "UNAUTHENTICATED":
                    return context.getString(R.string.booking_error_unauthenticated);
                case "FORBIDDEN":
                    return context.getString(R.string.booking_error_forbidden);
                case "NO_CAPACITY":
                    return context.getString(R.string.booking_error_no_capacity);
                case "ALREADY_DEPARTED":
                    return context.getString(R.string.booking_error_already_departed);
                case "NOT_FOUND":
                    return context.getString(R.string.booking_error_not_found);
                case "REQUEST_ID_CONFLICT":
                    return context.getString(R.string.booking_error_conflict);
                case "RATE_LIMITED":
                    return context.getString(R.string.booking_error_rate_limited);
                case "INTERNAL_ERROR":
                case "TEMPORARILY_UNAVAILABLE":
                    return context.getString(R.string.booking_error_server);
                default:
                    break;
            }
        }
        String message = result.getMessage();
        return message == null || message.trim().isEmpty() ? result.getLabel() : message;
    }

    private static ParsedBooking parseBooking(String dataJson) {
        try {
            JSONObject data = new JSONObject(dataJson);
            JSONObject booking = data.optJSONObject("booking");
            if (booking == null) return null;
            String id = booking.optString("id", "");
            if (id.isEmpty()) return null;
            return new ParsedBooking(id, emptyToNull(booking.optString("reference", "")));
        } catch (JSONException e) {
            return null;
        }
    }

    private static String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static void deliver(Callback callback, BookingResult result) {
        if (callback != null) callback.onResult(result);
    }

    private static final class ParsedBooking {
        final String id;
        final String reference;

        ParsedBooking(String id, String reference) {
            this.id = id;
            this.reference = reference;
        }
    }
}
