package cm.allgo.server.model;

import cm.allgo.security.AccessPolicy.Role;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Enregistrements immuables du domaine metier ALL GO CM. */
public final class DomainModels {
    private DomainModels() {}

    public record UserAccount(
            UUID id,
            String email,
            String passwordHash,
            String displayName,
            Role role,
            UUID agencyId,
            boolean enabled) {}

    public record AgencyView(
            UUID agencyId,
            String name,
            String operator,
            String city,
            String district,
            String address,
            double latitude,
            double longitude,
            List<String> services,
            Double distanceKm,
            boolean active) {}

    public record DepartureSearchRow(
            UUID departureId,
            UUID tarifId,
            UUID agencyId,
            String agencyName,
            String operator,
            String service,
            String origin,
            String destination,
            Instant departureAt,
            int priceXaf,
            int remainingSeats,
            String category) {}

    public record TariffView(
            UUID tarifId,
            String category,
            int priceXaf,
            int remainingSeats) {}

    public record DepartureDetailView(
            UUID departureId,
            UUID agencyId,
            String agencyName,
            String operator,
            String service,
            String origin,
            String destination,
            LocalDate departureDate,
            LocalTime departureTime,
            Instant departureAt,
            int capacity,
            int remainingSeats,
            String status,
            List<TariffView> tariffs) {}

    public record AdminDepartureRow(
            UUID departureId,
            UUID agencyId,
            UUID trajetId,
            String service,
            String origin,
            String destination,
            Instant departureAt,
            LocalDate departureDate,
            LocalTime departureTime,
            int capacity,
            int remainingSeats,
            String status) {}

    public record BookingDetail(
            UUID id,
            String reference,
            UUID departureId,
            UUID tarifId,
            int priceXaf,
            Instant departureAt,
            String status,
            Instant createdAt,
            Instant cancelledAt) {}

    public record BookingListRow(
            UUID id,
            String reference,
            UUID departureId,
            String agencyName,
            String origin,
            String destination,
            Instant departureAt,
            int priceXaf,
            String status,
            Instant createdAt) {}

    public record ReceiptView(
            String reference,
            String agencyName,
            String operator,
            String origin,
            String destination,
            Instant departureAt,
            int priceXaf,
            String category,
            String passengerDisplayName,
            String status,
            String paymentState,
            Instant issuedAt) {}

    public record RequestStatusView(
            String state,
            BookingDetail booking) {}

    public record OfferView(
            UUID id,
            String mode,
            String origin,
            String destination,
            Instant departureAt,
            int priceXaf,
            int remainingSeats,
            String operator,
            boolean active) {}
}
