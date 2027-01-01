package cm.allgo.server.handlers;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.protocol.JsonProtocol.Request;
import cm.allgo.security.AccessPolicy;
import cm.allgo.security.AccessPolicy.Principal;
import cm.allgo.security.AccessPolicy.Role;
import cm.allgo.security.SessionStore;
import cm.allgo.server.PageBuilder;
import cm.allgo.server.PageBuilder.TimeUuidCursor;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.AdminDepartureRow;
import cm.allgo.server.model.DomainModels.AgencyView;
import cm.allgo.server.model.DomainModels.BookingListRow;
import cm.allgo.server.model.DomainModels.DepartureDetailView;
import cm.allgo.server.model.DomainModels.OfferView;
import cm.allgo.server.repositories.AgencyRepository;
import cm.allgo.server.repositories.BookingRepository;
import cm.allgo.server.repositories.DepartureRepository;
import cm.allgo.server.repositories.UserRepository;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Gere toutes les actions d'administration avec garde stricte de role et d'agence. */
public final class AdminHandler {
    private final AgencyRepository agencies;
    private final DepartureRepository departures;
    private final BookingRepository bookings;
    private final UserRepository users;
    private final SessionStore sessions;

    public AdminHandler(
            AgencyRepository agencies,
            DepartureRepository departures,
            BookingRepository bookings,
            UserRepository users,
            SessionStore sessions) {
        this.agencies = agencies;
        this.departures = departures;
        this.bookings = bookings;
        this.users = users;
        this.sessions = sessions;
    }

    public Map<String, Object> listDeparts(Request req, Principal principal) throws IOException {
        Map<String, Object> p = req.getPayload();
        String rawAgencyId = HandlerHelper.str(p, "agencyId");
        if (!AccessPolicy.canManageAgency(principal, rawAgencyId)) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
        }
        UUID agencyId = HandlerHelper.parseUuid(rawAgencyId, "Agence introuvable");
        if (!departures.agencyExists(agencyId)) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "Agence introuvable");
        }
        LocalDate date = HandlerHelper.optDate(p, "date");
        UUID afterId = PageBuilder.decodeSingleUuid(HandlerHelper.str(p, "cursor"));
        int limit = HandlerHelper.limit(p);

        List<AdminDepartureRow> rows = departures.listDeparts(agencyId, date, afterId, limit + 1);
        return PageBuilder.buildPage(
                req.getId(),
                rows,
                limit,
                HandlerHelper::adminDepartureMap,
                r -> PageBuilder.encodeSingleUuid(r.departureId()));
    }

    public Map<String, Object> createDepart(Request req, Principal principal) {
        Map<String, Object> p = req.getPayload();
        String rawAgencyId = HandlerHelper.str(p, "agencyId");
        if (!AccessPolicy.canManageAgency(principal, rawAgencyId)) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
        }
        UUID agencyId = HandlerHelper.parseUuid(rawAgencyId, "Agence introuvable");
        UUID trajetId = HandlerHelper.parseUuid(HandlerHelper.str(p, "trajetId"), "Trajet introuvable");
        String service = HandlerHelper.str(p, "service");
        LocalDate date = HandlerHelper.optDate(p, "date");
        LocalTime time = HandlerHelper.optTime(p, "time");
        int capacity = HandlerHelper.optInt(p, "capacity");

        UUID departureId = departures.createDepart(agencyId, trajetId, service, date, time, capacity);
        return Map.of("departureId", departureId.toString());
    }

    public Map<String, Object> updateDepart(Request req, Principal principal) {
        Map<String, Object> p = req.getPayload();
        UUID departureId = HandlerHelper.parseUuid(HandlerHelper.str(p, "departureId"), "Depart introuvable");
        DepartureDetailView existing = departures.getDepart(departureId)
                .orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Depart introuvable"));
        if (!AccessPolicy.canManageAgency(principal, existing.agencyId().toString())) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
        }
        AdminDepartureRow updated = departures.updateDepart(
                departureId,
                HandlerHelper.optDate(p, "date"),
                HandlerHelper.optTime(p, "time"),
                HandlerHelper.optInt(p, "capacity"));
        return Map.of("departure", HandlerHelper.adminDepartureMap(updated));
    }

    public Map<String, Object> createAgency(Request req, Principal principal) {
        if (!AccessPolicy.canManageAgenciesAndRoles(principal)) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Reserve aux administrateurs plateforme");
        }
        Map<String, Object> p = req.getPayload();
        Boolean active = HandlerHelper.optBool(p, "active");
        UUID agencyId = agencies.createAgency(
                HandlerHelper.str(p, "name"),
                HandlerHelper.str(p, "service"),
                HandlerHelper.str(p, "city"),
                HandlerHelper.str(p, "district"),
                HandlerHelper.str(p, "address"),
                HandlerHelper.optDouble(p, "latitude"),
                HandlerHelper.optDouble(p, "longitude"),
                HandlerHelper.str(p, "description"),
                active == null || active);
        return Map.of("agencyId", agencyId.toString());
    }

    public Map<String, Object> updateAgency(Request req, Principal principal) {
        Map<String, Object> p = req.getPayload();
        String rawAgencyId = HandlerHelper.str(p, "agencyId");
        if (!AccessPolicy.canManageAgency(principal, rawAgencyId)) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
        }
        UUID agencyId = HandlerHelper.parseUuid(rawAgencyId, "Agence introuvable");
        AgencyView updated = agencies.updateAgency(
                agencyId,
                HandlerHelper.str(p, "name"),
                HandlerHelper.str(p, "service"),
                HandlerHelper.str(p, "city"),
                HandlerHelper.str(p, "district"),
                HandlerHelper.str(p, "address"),
                HandlerHelper.optDouble(p, "latitude"),
                HandlerHelper.optDouble(p, "longitude"),
                HandlerHelper.str(p, "description"),
                HandlerHelper.optBool(p, "active"));
        return Map.of("agency", HandlerHelper.agencyMap(updated, false));
    }

    public Map<String, Object> assignManager(Request req, Principal principal) {
        if (!AccessPolicy.canManageAgenciesAndRoles(principal)) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Reserve aux administrateurs plateforme");
        }
        Map<String, Object> p = req.getPayload();
        UUID userId = HandlerHelper.parseUuid(HandlerHelper.str(p, "userId"), "Utilisateur introuvable");
        UUID agencyId = HandlerHelper.parseUuid(HandlerHelper.str(p, "agencyId"), "Agence introuvable");
        List<UUID> revokedManagers = users.assignAgencyManager(userId, agencyId);
        // Obligation securite : invalider toute session active du nouveau et de l'ancien manager
        for (UUID revokedId : revokedManagers) {
            sessions.revokeUser(revokedId.toString());
        }
        sessions.revokeUser(userId.toString());
        return Map.of(
                "userId", userId.toString(),
                "agencyId", agencyId.toString(),
                "role", Role.AGENCY_MANAGER.name());
    }

    public Map<String, Object> listBookings(Request req, Principal principal) throws IOException {
        Map<String, Object> p = req.getPayload();
        String requestedAgency = HandlerHelper.str(p, "agencyId");
        UUID effectiveAgencyId;

        if (principal.getRole() == Role.PLATFORM_ADMIN) {
            effectiveAgencyId = requestedAgency == null
                    ? null
                    : HandlerHelper.parseUuid(requestedAgency, "Agence introuvable");
        } else if (principal.getRole() == Role.AGENCY_MANAGER) {
            if (requestedAgency != null && !requestedAgency.equals(principal.getAgencyId())) {
                throw new ServiceException(ErrorCode.FORBIDDEN, "Acces limite a votre agence");
            }
            effectiveAgencyId = HandlerHelper.parseUuid(principal.getAgencyId(), "Agence introuvable");
        } else {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
        }

        TimeUuidCursor cursor = PageBuilder.decodeTimeUuid(HandlerHelper.str(p, "cursor"));
        int limit = HandlerHelper.limit(p);
        List<BookingListRow> rows = bookings.listAdminBookings(
                effectiveAgencyId,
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

    public Map<String, Object> createOfferV1(Request req, Principal principal) {
        Map<String, Object> p = req.getPayload();
        String rawAgencyId = HandlerHelper.str(p, "agencyId");
        if (!AccessPolicy.canManageAgency(principal, rawAgencyId)) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
        }
        UUID agencyId = HandlerHelper.parseUuid(rawAgencyId, "Agence introuvable");
        OfferView offer = departures.createOfferV1(
                agencyId,
                HandlerHelper.str(p, "mode"),
                HandlerHelper.str(p, "operator"),
                HandlerHelper.str(p, "origin"),
                HandlerHelper.str(p, "destination"),
                HandlerHelper.optInstant(p, "departureAt"),
                HandlerHelper.optInt(p, "priceXaf"),
                HandlerHelper.optInt(p, "capacity"));
        return Map.of("offer", HandlerHelper.offerMap(offer));
    }

    public Map<String, Object> updateOfferV1(Request req, Principal principal) {
        Map<String, Object> p = req.getPayload();
        UUID offerId = HandlerHelper.parseUuid(HandlerHelper.str(p, "offerId"), "Offre introuvable");
        DepartureDetailView existing = departures.getDepart(offerId)
                .orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Offre introuvable"));
        if (!AccessPolicy.canManageAgency(principal, existing.agencyId().toString())) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
        }
        OfferView offer = departures.updateOfferV1(
                offerId,
                HandlerHelper.str(p, "mode"),
                HandlerHelper.str(p, "operator"),
                HandlerHelper.str(p, "origin"),
                HandlerHelper.str(p, "destination"),
                HandlerHelper.optInstant(p, "departureAt"),
                HandlerHelper.optInt(p, "priceXaf"),
                HandlerHelper.optInt(p, "capacity"));
        return Map.of("offer", HandlerHelper.offerMap(offer));
    }

    public Map<String, Object> disableOfferV1(Request req, Principal principal) {
        UUID offerId = HandlerHelper.parseUuid(
                HandlerHelper.str(req.getPayload(), "offerId"), "Offre introuvable");
        DepartureDetailView existing = departures.getDepart(offerId)
                .orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Offre introuvable"));
        if (!AccessPolicy.canManageAgency(principal, existing.agencyId().toString())) {
            throw new ServiceException(ErrorCode.FORBIDDEN, "Acces refuse");
        }
        OfferView offer = departures.disableOfferV1(offerId);
        return Map.of("offer", HandlerHelper.offerMap(offer));
    }
}
