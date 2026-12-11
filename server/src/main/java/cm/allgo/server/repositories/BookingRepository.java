package cm.allgo.server.repositories;

import cm.allgo.security.AccessPolicy.Principal;
import cm.allgo.server.model.DomainModels.BookingDetail;
import cm.allgo.server.model.DomainModels.BookingListRow;
import cm.allgo.server.model.DomainModels.ReceiptView;
import cm.allgo.server.model.DomainModels.RequestStatusView;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Acces transactionnel aux reservations, billets et idempotence persistante. */
public interface BookingRepository {
    BookingDetail createBookingAtomic(
            UUID userId,
            UUID requestId,
            String requestHash,
            UUID departureId,
            UUID tarifId,
            Instant now);

    BookingDetail cancelBookingAtomic(
            Principal principal,
            UUID requestId,
            String requestHash,
            UUID bookingId,
            Instant now);

    RequestStatusView getRequestStatus(UUID userId, UUID originalRequestId);

    List<BookingListRow> listMyBookings(
            UUID userId,
            Instant afterCreatedAt,
            UUID afterId,
            int limitPlusOne);

    List<BookingListRow> listAdminBookings(
            UUID optionalAgencyId,
            Instant afterCreatedAt,
            UUID afterId,
            int limitPlusOne);

    ReceiptView getBookingReceipt(Principal principal, UUID bookingId);
}
