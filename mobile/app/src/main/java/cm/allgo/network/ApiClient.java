package cm.allgo.network;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Client UDP JSON v1, sans dépendance externe.
 * Le réseau tourne sur un ExecutorService ; le callback est toujours appelé
 * sur le thread principal (UI).
 */
public final class ApiClient {

    public interface Callback {
        void onResult(ApiResult result);
    }

    public static final int DEFAULT_PORT = 50000;
    private static final int MAX_PAYLOAD_BYTES = 1200;
    private static final long[] RETRY_WAIT_MS = {1000L, 2000L, 4000L};
    private static final long ABSOLUTE_DEADLINE_MS = 7000L;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private volatile String host;
    private volatile int port = DEFAULT_PORT;
    private volatile String sessionToken;

    public void configure(String host, int port) {
        this.host = host;
        this.port = port;
    }

    /** Jeton renvoyé par LOGIN ; null en mode démonstration. */
    public void setSessionToken(String token) {
        this.sessionToken = token;
    }

    public void register(String email, String displayName, String password, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("email", email == null ? "" : email);
            payload.put("displayName", displayName == null ? "" : displayName);
            payload.put("password", password == null ? "" : password);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload d'inscription"));
            return;
        }
        send("REGISTER", payload, callback);
    }

    public void login(String email, String password, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("email", email == null ? "" : email);
            payload.put("password", password == null ? "" : password);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload de connexion"));
            return;
        }
        send("LOGIN", payload, callback);
    }

    public void logout(Callback callback) {
        send("LOGOUT", new JSONObject(), callback);
    }

    public void ping(Callback callback) {
        send("PING", new JSONObject(), callback);
    }

    /**
     * Création idempotente (F05) : requestId doit rester identique pour toutes les
     * reprises de la même demande.
     */
    public void createBooking(String requestId, String departureId, String tarifId,
                              Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("departureId", departureId == null ? "" : departureId);
            payload.put("tarifId", tarifId == null ? "" : tarifId);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload de réservation"));
            return;
        }
        send("CREATE_BOOKING", payload, requestId, callback);
    }

    /** Statut d'une demande, même après perte de réponse (F10). */
    public void getRequestStatus(String originalRequestId, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("originalRequestId",
                    originalRequestId == null ? "" : originalRequestId);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload de statut"));
            return;
        }
        send("GET_REQUEST_STATUS", payload, callback);
    }

    /** Annulation idempotente (F07) : le serveur renvoie l'état annulé sans double restitution. */
    public void cancelBooking(String bookingId, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("bookingId", bookingId);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload d'annulation"));
            return;
        }
        send("CANCEL_BOOKING", payload, callback);
    }

    /** Historique paginé du voyageur connecté (M1-S5). */
    public void listMyBookings(String cursor, int limit, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("cursor",
                    cursor == null || cursor.isEmpty() ? JSONObject.NULL : cursor);
            payload.put("limit", limit);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload d'historique"));
            return;
        }
        send("LIST_MY_BOOKINGS", payload, callback);
    }

    /** Reçu de réservation émis par le serveur (M1-S5). */
    public void getBookingReceipt(String bookingId, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("bookingId", bookingId == null ? "" : bookingId);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("identifiant de réservation"));
            return;
        }
        send("GET_BOOKING_RECEIPT", payload, callback);
    }

    /** Liste paginée des réservations (F08/M06) ; le serveur vérifie le rôle admin. */
    public void adminListBookings(String cursor, int limit, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("cursor",
                    cursor == null || cursor.isEmpty() ? JSONObject.NULL : cursor);
            payload.put("limit", limit);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload d'administration"));
            return;
        }
        send("ADMIN_LIST_BOOKINGS", payload, callback);
    }

    /** Création d'un départ (M1-S7) ; le serveur vérifie le rôle et l'agence. */
    public void adminCreateDepart(String agencyId, String trajetId, String service,
                                  String date, String time, int capacity,
                                  Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("agencyId", agencyId == null ? "" : agencyId);
            payload.put("trajetId", trajetId == null ? "" : trajetId);
            payload.put("service", service == null ? "" : service);
            payload.put("date", date == null ? "" : date);
            payload.put("time", time == null ? "" : time);
            payload.put("capacity", capacity);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload de création de départ"));
            return;
        }
        send("ADMIN_CREATE_DEPART", payload, callback);
    }

    /** Recherche paginée des agences par ville ou coordonnées. */
    public void searchAgencies(String city, Double lat, Double lon, String cursor,
                               int limit, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            if (city != null && !city.trim().isEmpty()) {
                payload.put("city", canonicalCity(city));
            }
            if (lat != null && lon != null) {
                payload.put("lat", lat);
                payload.put("lon", lon);
            }
            payload.put("cursor", cursor == null ? JSONObject.NULL : cursor);
            payload.put("limit", limit);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("recherche d'agence"));
            return;
        }
        send("SEARCH_AGENCIES", payload, callback);
    }

    /** Charge le détail d'une agence depuis son identifiant serveur. */
    public void getAgency(String agencyId, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("agencyId", agencyId);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("identifiant d'agence"));
            return;
        }
        send("GET_AGENCY", payload, callback);
    }

    /** Départs d'une agence, paginés ; chaque item porte departureId + tarifId. */
    public void searchDeparts(String agencyId, String date, String cursor,
                              int limit, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("agencyId", agencyId == null ? "" : agencyId);
            String isoDate = toIsoDate(date);
            if (isoDate != null) {
                payload.put("date", isoDate);
            }
            payload.put("cursor", cursor == null ? JSONObject.NULL : cursor);
            payload.put("limit", limit);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload de départs"));
            return;
        }
        send("SEARCH_DEPARTS", payload, callback);
    }

    /** Détail complet d'un départ et de tous ses tarifs (GET_DEPART). */
    public void getDepart(String departureId, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("departureId", departureId == null ? "" : departureId);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("identifiant de départ"));
            return;
        }
        send("GET_DEPART", payload, callback);
    }

    /**
     * Recherche des départs réels. On utilise SEARCH_TRAJETS car cette action
     * renvoie le couple departureId + tarifId nécessaire à la réservation,
     * contrairement à SEARCH_OFFERS (identifiant de départ seul).
     * Le serveur exige une date : on retombe sur la date du jour si besoin.
     */
    public void searchOffers(String from, String to, String date, String cursor,
                             int limit, Callback callback) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("originCity", canonicalCity(from));
            payload.put("destCity", canonicalCity(to));
            String isoDate = toIsoDate(date);
            if (isoDate == null) {
                isoDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            }
            payload.put("date", isoDate);
            payload.put("cursor", cursor == null ? JSONObject.NULL : cursor);
            payload.put("limit", limit);
        } catch (JSONException e) {
            deliver(callback, ApiResult.invalidResponse("payload de recherche"));
            return;
        }
        send("SEARCH_TRAJETS", payload, callback);
    }

    /**
     * Le serveur compare les villes sans tenir compte de la casse mais avec les
     * accents. On rétablit donc les accents des villes camerounaises courantes
     * pour que « Yaounde » trouve bien « Yaoundé ».
     */
    static String canonicalCity(String city) {
        if (city == null) return "";
        String trimmed = city.trim();
        if (trimmed.isEmpty()) return "";
        String key = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replace('’', '\'')
                .replaceAll("\\s+", " ");
        String canonical = CITY_NAMES.get(key);
        return canonical != null ? canonical : trimmed;
    }

    private static final Map<String, String> CITY_NAMES = new HashMap<>();
    static {
        CITY_NAMES.put("douala", "Douala");
        CITY_NAMES.put("yaounde", "Yaoundé");
        CITY_NAMES.put("bafoussam", "Bafoussam");
        CITY_NAMES.put("bamenda", "Bamenda");
        CITY_NAMES.put("garoua", "Garoua");
        CITY_NAMES.put("ngaoundere", "Ngaoundéré");
        CITY_NAMES.put("maroua", "Maroua");
        CITY_NAMES.put("bertoua", "Bertoua");
        CITY_NAMES.put("ebolowa", "Ebolowa");
        CITY_NAMES.put("kribi", "Kribi");
        CITY_NAMES.put("limbe", "Limbé");
        CITY_NAMES.put("buea", "Buea");
        CITY_NAMES.put("kumba", "Kumba");
        CITY_NAMES.put("edea", "Edéa");
        CITY_NAMES.put("loum", "Loum");
        CITY_NAMES.put("mbouda", "Mbouda");
        CITY_NAMES.put("dschang", "Dschang");
        CITY_NAMES.put("foumban", "Foumban");
        CITY_NAMES.put("bafang", "Bafang");
        CITY_NAMES.put("mbalmayo", "Mbalmayo");
        CITY_NAMES.put("sangmelima", "Sangmélima");
        CITY_NAMES.put("abong-mbang", "Abong-Mbang");
        CITY_NAMES.put("meiganga", "Meiganga");
        CITY_NAMES.put("tibati", "Tibati");
        CITY_NAMES.put("yagoua", "Yagoua");
        CITY_NAMES.put("guider", "Guider");
        CITY_NAMES.put("kaele", "Kaélé");
        CITY_NAMES.put("kousseri", "Kousséri");
        CITY_NAMES.put("bafia", "Bafia");
    }

    /** dd/MM/yyyy -> yyyy-MM-dd ; vide ou "Non précisée" -> null. */
    static String toIsoDate(String displayDate) {
        if (displayDate == null) return null;
        String value = displayDate.trim();
        if (value.isEmpty() || !value.matches("[0-9/]+")) return null;
        String[] parts = value.split("/");
        if (parts.length == 3) {
            return parts[2] + "-" + pad(parts[1]) + "-" + pad(parts[0]);
        }
        if (parts.length == 1 && value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            return value;
        }
        return null;
    }

    private static String pad(String part) {
        return part.length() == 1 ? "0" + part : part;
    }

    private void send(String action, JSONObject payload, Callback callback) {
        send(action, payload, null, callback);
    }

    private void send(String action, JSONObject payload, String forcedRequestId, Callback callback) {
        final String targetHost = host;
        final int targetPort = port;

        executor.execute(() -> {
            ApiResult result;
            try {
                result = call(targetHost, targetPort, action, payload, forcedRequestId);
            } catch (Exception e) {
                result = ApiResult.invalidResponse(e.getClass().getSimpleName());
            }
            deliver(callback, result);
        });
    }

    private ApiResult call(String targetHost, int targetPort, String action, JSONObject payload) {
        return call(targetHost, targetPort, action, payload, null);
    }

    private ApiResult call(String targetHost, int targetPort, String action,
                           JSONObject payload, String forcedRequestId) {
        if (targetHost == null || targetHost.trim().isEmpty()) {
            return ApiResult.error("BAD_HOST", "Adresse du serveur non renseignée");
        }

        String requestId = forcedRequestId == null || forcedRequestId.isEmpty()
                ? UUID.randomUUID().toString()
                : forcedRequestId;
        JSONObject envelope = new JSONObject();
        try {
            envelope.put("v", 1);
            envelope.put("requestId", requestId);
            envelope.put("action", action);
            envelope.put("sessionToken",
                    sessionToken == null ? JSONObject.NULL : sessionToken);
            envelope.put("payload", payload);
        } catch (JSONException e) {
            return ApiResult.invalidResponse("enveloppe JSON");
        }

        // Mêmes octets pour les 3 envois : UUID et contenu identiques.
        byte[] request = envelope.toString().getBytes(StandardCharsets.UTF_8);
        if (request.length > MAX_PAYLOAD_BYTES) {
            return ApiResult.error("REQUEST_TOO_LARGE", "Requête supérieure à 1200 octets");
        }

        final InetAddress address;
        try {
            address = InetAddress.getByName(targetHost.trim());
        } catch (UnknownHostException e) {
            return ApiResult.error("BAD_HOST", "Adresse du serveur invalide");
        }

        long absoluteDeadline = System.nanoTime() + ABSOLUTE_DEADLINE_MS * 1_000_000L;

        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(address, targetPort);
            DatagramPacket requestPacket =
                    new DatagramPacket(request, request.length, address, targetPort);

            for (int attempt = 0; attempt < RETRY_WAIT_MS.length; attempt++) {
                long now = System.nanoTime();
                if (now >= absoluteDeadline) break;

                socket.send(requestPacket);

                long attemptDeadline = Math.min(
                        now + RETRY_WAIT_MS[attempt] * 1_000_000L,
                        absoluteDeadline);

                while (System.nanoTime() < attemptDeadline) {
                    long remainingMs = (attemptDeadline - System.nanoTime()) / 1_000_000L;
                    socket.setSoTimeout((int) Math.max(1, remainingMs));
                    byte[] buffer = new byte[MAX_PAYLOAD_BYTES + 1];
                    DatagramPacket response = new DatagramPacket(buffer, buffer.length);
                    try {
                        socket.receive(response);
                    } catch (SocketTimeoutException e) {
                        break; // pas de réponse : tentative suivante
                    }

                    if (response.getLength() > MAX_PAYLOAD_BYTES) {
                        continue; // datagramme trop grand : abandon silencieux
                    }

                    String raw = new String(response.getData(), response.getOffset(),
                            response.getLength(), StandardCharsets.UTF_8);
                    JSONObject answer;
                    try {
                        answer = new JSONObject(raw);
                    } catch (JSONException e) {
                        continue; // non corrélé : ignoré sans prolonger le délai
                    }

                    String answerId = answer.optString("requestId", null);
                    if (!requestId.equals(answerId)) {
                        continue; // mauvais identifiant : délai inchangé
                    }

                    return parseAnswer(answer);
                }
            }
            return ApiResult.timeout();
        } catch (IOException e) {
            return ApiResult.timeout();
        }
    }

    private static ApiResult parseAnswer(JSONObject answer) {
        try {
            if (answer.getInt("v") != 1) {
                return ApiResult.invalidResponse("version non prise en charge");
            }
            if (!answer.has("ok")) {
                return ApiResult.invalidResponse("champ ok absent");
            }
            if (answer.getBoolean("ok")) {
                JSONObject data = answer.optJSONObject("data");
                return ApiResult.ok(data == null ? "{}" : data.toString());
            }
            JSONObject error = answer.optJSONObject("error");
            if (error == null) {
                return ApiResult.invalidResponse("détail d'erreur absent");
            }
            return ApiResult.error(
                    error.optString("code", null),
                    error.optString("message", null));
        } catch (JSONException e) {
            return ApiResult.invalidResponse("structure JSON inattendue");
        }
    }

    private void deliver(Callback callback, ApiResult result) {
        uiHandler.post(() -> {
            if (callback != null) callback.onResult(result);
        });
    }

    /** À appeler depuis onDestroy() pour libérer le thread réseau. */
    public void shutdown() {
        executor.shutdownNow();
    }
}
