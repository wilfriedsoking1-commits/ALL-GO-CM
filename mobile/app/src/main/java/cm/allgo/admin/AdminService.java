package cm.allgo.admin;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.R;
import cm.allgo.network.ApiClient;
import cm.allgo.network.ApiResult;
import cm.allgo.network.ServerConfig;
import cm.allgo.session.SessionStore;

/**
 * Actions d'administration (F08/M06) contre le serveur réel :
 * liste des réservations et désactivation d'un départ.
 * Le rôle n'est pas renvoyé par LOGIN : c'est le serveur qui tranche (FORBIDDEN).
 */
public final class AdminService {

    private static final int DEFAULT_LIMIT = 10;

    public enum Status {
        OK, FORBIDDEN, UNAUTHENTICATED, NO_SERVER, SERVER_UNREACHABLE, ERROR
    }

    public interface PageCallback {
        void onResult(Status status, String message, Page page);
    }

    public interface ActionCallback {
        void onResult(Status status, String message, boolean active);
    }

    /** Une page de réservations et le curseur de la suivante. */
    public static final class Page {
        private final List<AdminBooking> bookings;
        private final String nextCursor;

        Page(List<AdminBooking> bookings, String nextCursor) {
            this.bookings = bookings;
            this.nextCursor = nextCursor;
        }

        public List<AdminBooking> getBookings() {
            return bookings;
        }

        public String getNextCursor() {
            return nextCursor;
        }

        public boolean hasMore() {
            return nextCursor != null && !nextCursor.isEmpty();
        }
    }

    private final Context context;
    private final ApiClient api = new ApiClient();
    private final SessionStore session;

    public AdminService(Context context) {
        this.context = context.getApplicationContext();
        this.session = new SessionStore(this.context);
    }

    public boolean hasSession() {
        return session.isLoggedIn();
    }

    public void listBookings(String cursor, PageCallback callback) {
        String problem = prepare();
        if (problem != null) {
            deliverPage(callback, Status.NO_SERVER, problem, null);
            return;
        }
        api.adminListBookings(cursor, DEFAULT_LIMIT, result -> {
            if (!result.isOk()) {
                Status status = mapStatus(result);
                deliverPage(callback, status, message(result, status), null);
                return;
            }
            try {
                JSONObject data = new JSONObject(result.getData());
                List<AdminBooking> bookings = new ArrayList<>();
                JSONArray items = data.optJSONArray("items");
                if (items != null) {
                    for (int i = 0; i < items.length(); i++) {
                        bookings.add(AdminBooking.fromJson(items.getJSONObject(i)));
                    }
                }
                Object rawCursor = data.opt("nextCursor");
                String next = (rawCursor == null || rawCursor == JSONObject.NULL)
                        ? null
                        : String.valueOf(rawCursor);
                deliverPage(callback, Status.OK, null, new Page(bookings, next));
            } catch (JSONException e) {
                deliverPage(callback, Status.ERROR,
                        context.getString(R.string.admin_error_bad_response), null);
            }
        });
    }

    public void disableOffer(String offerId, ActionCallback callback) {
        String problem = prepare();
        if (problem != null) {
            deliverAction(callback, Status.NO_SERVER, problem, true);
            return;
        }
        api.adminDisableOffer(offerId, result -> {
            if (!result.isOk()) {
                Status status = mapStatus(result);
                deliverAction(callback, status, message(result, status), true);
                return;
            }
            try {
                JSONObject data = new JSONObject(result.getData());
                JSONObject offer = data.optJSONObject("offer");
                boolean active = offer == null || offer.optBoolean("active", false);
                String message = active
                        ? context.getString(R.string.admin_disable_already)
                        : context.getString(R.string.admin_disable_done);
                deliverAction(callback, Status.OK, message, active);
            } catch (JSONException e) {
                deliverAction(callback, Status.ERROR,
                        context.getString(R.string.admin_error_bad_response), true);
            }
        });
    }

    public void shutdown() {
        api.shutdown();
    }

    /** Vérifie la session puis configure l'adresse ; renvoie un message d'erreur ou null. */
    private String prepare() {
        if (!session.isLoggedIn()) {
            return context.getString(R.string.admin_error_unauthenticated);
        }
        String host = ServerConfig.host(context);
        if (host.isEmpty()) {
            return context.getString(R.string.admin_error_no_server);
        }
        api.configure(host, ApiClient.DEFAULT_PORT);
        api.setSessionToken(session.getToken());
        return null;
    }

    private Status mapStatus(ApiResult result) {
        if (result.getKind() == ApiResult.Kind.TIMEOUT) {
            return Status.SERVER_UNREACHABLE;
        }
        if ("FORBIDDEN".equals(result.getCode())) {
            return Status.FORBIDDEN;
        }
        if ("UNAUTHENTICATED".equals(result.getCode())) {
            return Status.UNAUTHENTICATED;
        }
        return Status.ERROR;
    }

    private String message(ApiResult result, Status status) {
        switch (status) {
            case FORBIDDEN:
                return context.getString(R.string.admin_error_forbidden);
            case UNAUTHENTICATED:
                return context.getString(R.string.admin_error_unauthenticated);
            case SERVER_UNREACHABLE:
                return context.getString(R.string.admin_error_unreachable);
            case ERROR:
                String detail = result.getMessage();
                if (detail == null || detail.trim().isEmpty()) {
                    detail = result.getLabel();
                }
                return context.getString(R.string.admin_error_generic, detail);
            default:
                return result.getLabel();
        }
    }

    private static void deliverPage(PageCallback callback, Status status,
                                    String message, Page page) {
        if (callback != null) callback.onResult(status, message, page);
    }

    private static void deliverAction(ActionCallback callback, Status status,
                                      String message, boolean active) {
        if (callback != null) callback.onResult(status, message, active);
    }
}
