package cm.allgo.server.handlers;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.protocol.JsonProtocol.Request;
import cm.allgo.security.AccessPolicy.Principal;
import cm.allgo.security.AccessPolicy.Role;
import cm.allgo.server.IdempotenceHasher;
import cm.allgo.server.PageBuilder;
import cm.allgo.server.PageBuilder.TimeUuidCursor;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.BookingDetail;
import cm.allgo.server.model.DomainModels.BookingListRow;
import cm.allgo.server.model.DomainModels.ReceiptView;
import cm.allgo.server.model.DomainModels.RequestStatusView;
import cm.allgo.server.repositories.BookingRepository;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Gere CREATE_BOOKING, CANCEL_BOOKING, GET_REQUEST_STATUS, LIST_MY_BOOKINGS et GET_BOOKING_RECEIPT. */
public final class BookingHandler {
    private final BookingRepository bookings;
    private final Clock clock;

    public BookingHandler(BookingRepository bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    public Map<String, Object> createBooking(Request req, Principal principal) {
        if (principal.getRole() != Role.TRAVELER) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Reservation reservee aux voyageurs");
        }
        UUID userId = HandlerHelper.parseUuid(principal.getUserId(), "Utilisateur introuvable");
        UUID departureId = HandlerHelper.parseUuid(
                HandlerHelper.str(req.getPayload(), "departureId"), "Depart introuvable");
        UUID tarifId = HandlerHelper.parseUuid(
                HandlerHelper.str(req.getPayload(), "tarifId"), "Tarif introuvable");

        String requestHash = IdempotenceHasher.hash(req.getAction(), req.getPayload());
        BookingDetail created = bookings.createBookingAtomic(
                userId, req.getId(), requestHash, departureId, tarifId, clock.instant());
        return Map.of("booking", HandlerHelper.bookingDetailMap(created));
    }

    public Map<String, Object> cancelBooking(Request req, Principal principal) {
        UUID bookingId = HandlerHelper.parseUuid(
                HandlerHelper.str(req.getPayload(), "bookingId"), "Reservation introuvable");
        String requestHash = IdempotenceHasher.hash(req.getAction(), req.getPayload());
        BookingDetail cancelled = bookings.cancelBookingAtomic(
                principal, req.getId(), requestHash, bookingId, clock.instant());

        Map<String, Object> b = new LinkedHashMap<>();
        b.put("id", cancelled.id().toString());
        b.put("status", cancelled.status());
        b.put("cancelledAt", (cancelled.cancelledAt() != null ? cancelled.cancelledAt() : clock.instant()).toString());
        return Map.of("booking", b);
    }

    public Map<String, Object> getRequestStatus(Request req, Principal principal) {
        UUID userId = HandlerHelper.parseUuid(principal.getUserId(), "Utilisateur introuvable");
        UUID originalRequestId = UUID.fromString(HandlerHelper.str(req.getPayload(), "originalRequestId"));
        RequestStatusView status = bookings.getRequestStatus(userId, originalRequestId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("state", status.state());
        if (status.booking() != null) {
            data.put("booking", HandlerHelper.bookingDetailMap(status.booking()));
        }
        return data;
    }

    public Map<String, Object> listMyBookings(Request req, Principal principal) throws IOException {
        if (principal.getRole() != Role.TRAVELER) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Historique reserve aux voyageurs");
        }
        UUID userId = HandlerHelper.parseUuid(principal.getUserId(), "Utilisateur introuvable");
        TimeUuidCursor cursor = PageBuilder.decodeTimeUuid(HandlerHelper.str(req.getPayload(), "cursor"));
        int limit = HandlerHelper.limit(req.getPayload());

        List<BookingListRow> rows = bookings.listMyBookings(
                userId,
                cursor == null ? null : Instant.ofEpochMilli(cursor.epochMillis()),
                cursor == null ? null : cursor.id(),
                limit + 1);

        return PageBuilder.buildPage(
                req.getId(),
                rows,
                limit,
                HandlerHelper::bookingListMap,
                r -> PageBuilder.encodeTimeUuid(r.createdAt().toEpochMilli(), r.id()));
    }

    public Map<String, Object> getBookingReceipt(Request req, Principal principal) {
        UUID bookingId = HandlerHelper.parseUuid(
                HandlerHelper.str(req.getPayload(), "bookingId"), "Reservation introuvable");
        ReceiptView receipt = bookings.getBookingReceipt(principal, bookingId);

        Map<String, Object> dep = new LinkedHashMap<>();
        dep.put("agencyName", receipt.agencyName());
        dep.put("operator", receipt.operator());
        dep.put("origin", receipt.origin());
        dep.put("destination", receipt.destination());
        dep.put("departureAt", receipt.departureAt().toString());
        dep.put("priceXaf", receipt.priceXaf());
        dep.put("category", receipt.category());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reference", receipt.reference());
        data.put("departure", dep);
        data.put("passenger", Map.of("displayName", receipt.passengerDisplayName()));
        data.put("status", receipt.status());
        data.put("paymentState", receipt.paymentState());
        data.put("issuedAt", receipt.issuedAt().toString());
        return data;
    }
}
