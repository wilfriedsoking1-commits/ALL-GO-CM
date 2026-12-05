package cm.allgo.server;

import cm.allgo.protocol.JsonProtocol;
import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.protocol.JsonProtocol.ProtocolException;
import cm.allgo.protocol.JsonProtocol.Request;
import cm.allgo.security.AccessPolicy.Principal;
import cm.allgo.server.handlers.AdminHandler;
import cm.allgo.server.handlers.AuthHandler;
import cm.allgo.server.handlers.BookingHandler;
import cm.allgo.server.handlers.SearchHandler;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.StreamReadConstraints;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.LongAdder;

/** Routeur strict : decode JsonProtocol, resout SessionStore, puis delegue aux handlers metier. */
public final class DatagramDispatcher {
    private static final JsonFactory ID_PROBE_FACTORY = JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder()
                    .maxNestingDepth(8).maxStringLength(512).maxNameLength(64).maxNumberLength(24).build())
            .build();

    private final SessionResolver sessionResolver;
    private final AuthHandler auth;
    private final SearchHandler search;
    private final BookingHandler booking;
    private final AdminHandler admin;
    private final LongAdder droppedInvalidPackets = new LongAdder();

    public DatagramDispatcher(
            SessionResolver sessionResolver,
            AuthHandler auth,
            SearchHandler search,
            BookingHandler booking,
            AdminHandler admin) {
        this.sessionResolver = sessionResolver;
        this.auth = auth;
        this.search = search;
        this.booking = booking;
        this.admin = admin;
    }

    /** Retourne null si le datagramme doit etre ignore silencieusement (aucune amplification). */
    public byte[] dispatch(byte[] datagram, InetAddress source) {
        if (datagram == null || datagram.length == 0 || datagram.length > 1200) {
            droppedInvalidPackets.increment();
            return null;
        }

        final Request request;
        try {
            request = JsonProtocol.decodeRequest(datagram);
        } catch (ProtocolException ex) {
            UUID id = tryExtractCanonicalRequestId(datagram);
            if (id == null) {
                droppedInvalidPackets.increment();
                return null;
            }
            return safeError(id, ex.getCode(), safeMessage(ex.getCode()));
        } catch (IOException ex) {
            droppedInvalidPackets.increment();
            return null;
        }

        try {
            Principal principal = null;
            if (JsonProtocol.requiresSession(request.getAction())) {
                Optional<Principal> resolved = sessionResolver.resolve(request.getToken());
                if (resolved.isEmpty()) {
                    return safeError(request.getId(), ErrorCode.UNAUTHENTICATED, "Session invalide ou expiree");
                }
                principal = resolved.get();
            }

            Map<String, Object> data = route(request, principal, source);
            return JsonProtocol.success(request.getId(), data);
        } catch (ServiceException ex) {
            return safeError(request.getId(), ex.getCode(), ex.getMessage());
        } catch (ProtocolException ex) {
            return safeError(request.getId(), ex.getCode(), safeMessage(ex.getCode()));
        } catch (Throwable unexpected) {
            // Jamais de trace SQL ou pile Java dans les reponses reseau.
            System.err.println("[SERVER] Erreur interne lors de " + request.getAction()
                    + ": " + unexpected.getClass().getSimpleName());
            return safeError(request.getId(), ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
        }
    }

    public long getDroppedInvalidPackets() {
        return droppedInvalidPackets.sum();
    }

    public void recordDroppedPacket() {
        droppedInvalidPackets.increment();
    }

    public void recordInvalidPacketDrop() {
        droppedInvalidPackets.increment();
    }

    private Map<String, Object> route(Request req, Principal principal, InetAddress source) throws IOException {
        return switch (req.getAction()) {
            case PING -> auth.ping(source);
            case REGISTER -> auth.register(req, source);
            case LOGIN -> auth.login(req, source);
            case LOGOUT -> auth.logout(req);
            case SEARCH_TRAJETS -> search.searchTrajets(req);
            case SEARCH_DEPARTS -> search.searchDeparts(req);
            case GET_DEPART -> search.getDepart(req);
            case SEARCH_AGENCIES -> search.searchAgencies(req);
            case GET_AGENCY -> search.getAgency(req);
            case SEARCH_OFFERS -> search.searchOffersV1(req);
            case GET_OFFER -> search.getOfferV1(req);
            case CREATE_BOOKING -> booking.createBooking(req, principal);
            case CANCEL_BOOKING -> booking.cancelBooking(req, principal);
            case GET_REQUEST_STATUS -> booking.getRequestStatus(req, principal);
            case LIST_MY_BOOKINGS -> booking.listMyBookings(req, principal);
            case GET_BOOKING_RECEIPT -> booking.getBookingReceipt(req, principal);
            case LIST_DEPARTS -> admin.listDeparts(req, principal);
            case ADMIN_CREATE_DEPART -> admin.createDepart(req, principal);
            case ADMIN_UPDATE_DEPART -> admin.updateDepart(req, principal);
            case ADMIN_CREATE_AGENCY -> admin.createAgency(req, principal);
            case ADMIN_UPDATE_AGENCY -> admin.updateAgency(req, principal);
            case ADMIN_ASSIGN_MANAGER -> admin.assignManager(req, principal);
            case ADMIN_LIST_BOOKINGS -> admin.listBookings(req, principal);
            case ADMIN_CREATE_OFFER -> admin.createOfferV1(req, principal);
            case ADMIN_UPDATE_OFFER -> admin.updateOfferV1(req, principal);
            case ADMIN_DISABLE_OFFER -> admin.disableOfferV1(req, principal);
        };
    }

    private static byte[] safeError(UUID requestId, ErrorCode code, String message) {
        String safe = (message == null || message.isBlank()) ? safeMessage(code) : message;
        if (safe.length() > 160) safe = safe.substring(0, 160);
        try {
            return JsonProtocol.error(requestId, code, safe);
        } catch (IOException ex) {
            return null;
        }
    }

    private static String safeMessage(ErrorCode code) {
        return switch (code) {
            case BAD_REQUEST -> "Requete invalide";
            case UNSUPPORTED_VERSION -> "Version de protocole non supportee";
            case UNKNOWN_ACTION -> "Action inconnue";
            case UNAUTHENTICATED -> "Authentification requise";
            case FORBIDDEN -> "Acces refuse";
            case NOT_FOUND -> "Ressource introuvable";
            case NO_CAPACITY -> "Aucune place disponible";
            case ALREADY_DEPARTED -> "Depart deja passe ou annule";
            case REQUEST_ID_CONFLICT -> "Conflit sur requestId";
            case RATE_LIMITED -> "Trop de requetes";
            case RESPONSE_TOO_LARGE -> "Reponse trop volumineuse";
            case TEMPORARILY_UNAVAILABLE -> "Service temporairement indisponible";
            case INTERNAL_ERROR -> "Erreur interne du serveur";
        };
    }

    private static UUID tryExtractCanonicalRequestId(byte[] datagram) {
        try (JsonParser p = ID_PROBE_FACTORY.createParser(datagram)) {
            if (p.nextToken() != JsonToken.START_OBJECT) return null;
            UUID found = null;
            int fields = 0;
            while (p.nextToken() != JsonToken.END_OBJECT) {
                if (p.currentToken() != JsonToken.FIELD_NAME || ++fields > 40) return null;
                String name = p.currentName();
                JsonToken val = p.nextToken();
                if (val == null) return null;
                if ("requestId".equals(name)) {
                    if (val != JsonToken.VALUE_STRING) return null;
                    String text = p.getText();
                    if (text.length() != 36) return null;
                    UUID id = UUID.fromString(text);
                    if (!id.toString().equals(text)) return null;
                    found = id;
                } else {
                    p.skipChildren();
                }
            }
            return found;
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }
}
