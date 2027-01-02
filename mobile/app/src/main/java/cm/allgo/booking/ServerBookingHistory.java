package cm.allgo.booking;

import android.content.Context;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.R;
import cm.allgo.model.BookingReceipt;
import cm.allgo.model.BookingSummary;
import cm.allgo.network.ApiClient;
import cm.allgo.network.ApiResult;
import cm.allgo.network.BookingMapper;
import cm.allgo.network.ServerConfig;
import cm.allgo.session.SessionStore;

/**
 * Historique et reçu lus exclusivement sur le serveur (M1-S5).
 * BookingHistoryStore n'est plus la source de l'historique ni du billet.
 */
public final class ServerBookingHistory {

    public interface ListCallback {
        void onResult(List<BookingSummary> items, String error);
    }

    public interface ReceiptCallback {
        void onResult(BookingReceipt receipt, String error);
    }

    private static final int LIMIT = 10;
    private static final int MAX_PAGES = 25;

    private final Context context;
    private final ApiClient api = new ApiClient();
    private final SessionStore session;

    public ServerBookingHistory(Context context) {
        this.context = context.getApplicationContext();
        this.session = new SessionStore(this.context);
    }

    public void listAll(ListCallback callback) {
        String problem = prepare();
        if (problem != null) {
            callback.onResult(new ArrayList<>(), problem);
            return;
        }
        fetchPage(null, new ArrayList<>(), 0, callback);
    }

    public void getReceipt(String bookingId, ReceiptCallback callback) {
        String problem = prepare();
        if (problem != null) {
            callback.onResult(null, problem);
            return;
        }
        api.getBookingReceipt(bookingId, result -> {
            if (!result.isOk()) {
                callback.onResult(null, describe(result));
                return;
            }
            try {
                callback.onResult(BookingMapper.receiptFromApiResult(result), null);
            } catch (JSONException e) {
                callback.onResult(null, context.getString(R.string.booking_error_bad_response));
            }
        });
    }

    public void shutdown() {
        api.shutdown();
    }

    private void fetchPage(String cursor, List<BookingSummary> accumulated,
                           int page, ListCallback callback) {
        api.listMyBookings(cursor, LIMIT, result -> {
            if (!result.isOk()) {
                callback.onResult(accumulated, describe(result));
                return;
            }
            try {
                accumulated.addAll(BookingMapper.listFromApiResult(result));
                String next = BookingMapper.nextCursorFromDataJson(result.getData());
                if (next == null || next.isEmpty() || page + 1 >= MAX_PAGES) {
                    callback.onResult(accumulated, null);
                } else {
                    fetchPage(next, accumulated, page + 1, callback);
                }
            } catch (JSONException e) {
                callback.onResult(accumulated, context.getString(R.string.booking_error_bad_response));
            }
        });
    }

    private String prepare() {
        if (!session.isLoggedIn()) {
            return context.getString(R.string.my_bookings_login_required);
        }
        String host = ServerConfig.host(context);
        if (host.isEmpty()) {
            return context.getString(R.string.booking_error_no_server);
        }
        api.configure(host, ApiClient.DEFAULT_PORT);
        api.setSessionToken(session.getToken());
        return null;
    }

    private String describe(ApiResult result) {
        if (result.getKind() == ApiResult.Kind.TIMEOUT) {
            return context.getString(R.string.booking_error_unreachable);
        }
        if (result.getKind() == ApiResult.Kind.INVALID_RESPONSE) {
            return context.getString(R.string.booking_error_bad_response);
        }
        String code = result.getCode();
        if ("UNAUTHENTICATED".equals(code)) {
            return context.getString(R.string.booking_error_unauthenticated);
        }
        if ("FORBIDDEN".equals(code)) {
            return context.getString(R.string.booking_error_forbidden);
        }
        String message = result.getMessage();
        return message == null || message.trim().isEmpty() ? result.getLabel() : message;
    }
}
