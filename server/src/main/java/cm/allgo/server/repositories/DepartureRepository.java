package cm.allgo.server.repositories;

import cm.allgo.server.model.DomainModels.AdminDepartureRow;
import cm.allgo.server.model.DomainModels.DepartureDetailView;
import cm.allgo.server.model.DomainModels.DepartureSearchRow;
import cm.allgo.server.model.DomainModels.OfferView;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Acces aux trajets, departs programmes, tarifs et offres v1. */
public interface DepartureRepository {
    List<DepartureSearchRow> searchTrajets(
            String originCity,
            String destCity,
            LocalDate date,
            Instant now,
            UUID afterDepartureId,
            UUID afterTarifId,
            int limitPlusOne);

    List<DepartureSearchRow> searchDeparts(
            UUID agencyId,
            LocalDate date,
            Instant now,
            UUID afterDepartureId,
            UUID afterTarifId,
            int limitPlusOne);

    boolean agencyExists(UUID agencyId);

    List<AdminDepartureRow> listDeparts(
            UUID agencyId,
            LocalDate date,
            UUID afterDepartureId,
            int limitPlusOne);

    Optional<DepartureDetailView> getDepart(UUID departureId);

    UUID createDepart(
            UUID agencyId,
            UUID trajetId,
            String service,
            LocalDate date,
            LocalTime time,
            int capacity);

    AdminDepartureRow updateDepart(
            UUID departureId,
            LocalDate date,
            LocalTime time,
            Integer capacity);

    // Compatibilite contrat v1 (SEARCH_OFFERS, GET_OFFER, ADMIN_*_OFFER)
    List<OfferView> searchOffersV1(
            String mode,
            String origin,
            String destination,
            LocalDate date,
            Instant now,
            UUID agencyId,
            UUID afterDepartureId,
            UUID afterTarifId,
            int limitPlusOne);

    Optional<OfferView> getOfferV1(UUID offerId);

    OfferView createOfferV1(
            UUID agencyId,
            String mode,
            String operator,
            String origin,
            String destination,
            Instant departureAt,
            int priceXaf,
            int capacity);

    OfferView updateOfferV1(
            UUID offerId,
            String mode,
            String operator,
            String origin,
            String destination,
            Instant departureAt,
            Integer priceXaf,
            Integer capacity);

    OfferView disableOfferV1(UUID offerId);
}
