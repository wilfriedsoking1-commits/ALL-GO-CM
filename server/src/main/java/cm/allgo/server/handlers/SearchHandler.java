package cm.allgo.server.handlers;

import cm.allgo.protocol.JsonProtocol.ErrorCode;
import cm.allgo.protocol.JsonProtocol.Request;
import cm.allgo.server.PageBuilder;
import cm.allgo.server.PageBuilder.PairUuidCursor;
import cm.allgo.server.ServiceException;
import cm.allgo.server.model.DomainModels.AgencyView;
import cm.allgo.server.model.DomainModels.DepartureDetailView;
import cm.allgo.server.model.DomainModels.DepartureSearchRow;
import cm.allgo.server.model.DomainModels.OfferView;
import cm.allgo.server.model.DomainModels.TariffView;
import cm.allgo.server.repositories.AgencyRepository;
import cm.allgo.server.repositories.DepartureRepository;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Gere les recherches publiques (trajets, departs, agences, offres v1) dans le budget de 1200 octets. */
public final class SearchHandler {
    private final AgencyRepository agencies;
    private final DepartureRepository departures;
    private final Clock clock;

    public SearchHandler(AgencyRepository agencies, DepartureRepository departures) {
        this(agencies, departures, Clock.systemUTC());
    }

    public SearchHandler(AgencyRepository agencies, DepartureRepository departures, Clock clock) {
        this.agencies = agencies;
        this.departures = departures;
        this.clock = clock;
    }

    public Map<String, Object> searchTrajets(Request req) throws IOException {
        Map<String, Object> p = req.getPayload();
        String originCity = HandlerHelper.str(p, "originCity");
        String destCity = HandlerHelper.str(p, "destCity");
        LocalDate date = HandlerHelper.optDate(p, "date");
        PairUuidCursor cursor = PageBuilder.decodePairUuid(HandlerHelper.str(p, "cursor"));
        int limit = HandlerHelper.limit(p);

        List<DepartureSearchRow> rows = departures.searchTrajets(
                originCity,
                destCity,
                date,
                clock.instant(),
                cursor == null ? null : cursor.first(),
                cursor == null ? null : cursor.second(),
                limit + 1);

        return PageBuilder.buildPage(
                req.getId(),
                rows,
                limit,
                HandlerHelper::searchRowMap,
                r -> PageBuilder.encodePairUuid(r.departureId(), r.tarifId()));
    }

    public Map<String, Object> searchDeparts(Request req) throws IOException {
        Map<String, Object> p = req.getPayload();
        UUID agencyId = HandlerHelper.parseUuid(HandlerHelper.str(p, "agencyId"), "Agence introuvable");
        if (!departures.agencyExists(agencyId)) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "Agence introuvable");
        }
        LocalDate date = HandlerHelper.optDate(p, "date");
        PairUuidCursor cursor = PageBuilder.decodePairUuid(HandlerHelper.str(p, "cursor"));
        int limit = HandlerHelper.limit(p);

        List<DepartureSearchRow> rows = departures.searchDeparts(
                agencyId,
                date,
                clock.instant(),
                cursor == null ? null : cursor.first(),
                cursor == null ? null : cursor.second(),
                limit + 1);

        return PageBuilder.buildPage(
                req.getId(),
                rows,
                limit,
                HandlerHelper::searchRowMap,
                r -> PageBuilder.encodePairUuid(r.departureId(), r.tarifId()));
    }

    public Map<String, Object> getDepart(Request req) {
        UUID departureId = HandlerHelper.parseUuid(
                HandlerHelper.str(req.getPayload(), "departureId"), "Depart introuvable");
        DepartureDetailView dep = departures.getDepart(departureId)
                .orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Depart introuvable"));

        List<Map<String, Object>> tariffMaps = new ArrayList<>();
        for (TariffView t : dep.tariffs()) {
            Map<String, Object> tm = new LinkedHashMap<>();
            tm.put("tarifId", t.tarifId().toString());
            tm.put("category", t.category());
            tm.put("priceXaf", t.priceXaf());
            tm.put("remainingSeats", t.remainingSeats());
            tariffMaps.add(tm);
        }

        Map<String, Object> d = new LinkedHashMap<>();
        d.put("departureId", dep.departureId().toString());
        d.put("agencyId", dep.agencyId().toString());
        d.put("agencyName", dep.agencyName());
        d.put("operator", dep.operator());
        d.put("service", dep.service());
        d.put("origin", dep.origin());
        d.put("destination", dep.destination());
        d.put("departureDate", dep.departureDate().toString());
        d.put("departureTime", HandlerHelper.formatClock(dep.departureTime()));
        d.put("departureAt", dep.departureAt().toString());
        d.put("capacity", dep.capacity());
        d.put("remainingSeats", dep.remainingSeats());
        d.put("status", dep.status());
        d.put("tariffs", tariffMaps);
        return Map.of("departure", d);
    }

    public Map<String, Object> searchAgencies(Request req) throws IOException {
        Map<String, Object> p = req.getPayload();
        String service = HandlerHelper.str(p, "service");
        String city = HandlerHelper.str(p, "city");
        String district = HandlerHelper.str(p, "district");
        Double lat = HandlerHelper.optDouble(p, "lat");
        Double lon = HandlerHelper.optDouble(p, "lon");
        int offset = PageBuilder.decodeOffset(HandlerHelper.str(p, "cursor"));
        int limit = HandlerHelper.limit(p);

        List<AgencyView> rows = agencies.searchAgencies(service, city, district, lat, lon, offset, limit + 1);

        List<IndexedAgency> indexed = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            indexed.add(new IndexedAgency(offset + i + 1, rows.get(i)));
        }
        return PageBuilder.buildPage(
                req.getId(),
                indexed,
                limit,
                ia -> HandlerHelper.agencyMap(ia.agency(), true),
                ia -> PageBuilder.encodeOffset(ia.nextOffset()));
    }

    public Map<String, Object> getAgency(Request req) {
        UUID agencyId = HandlerHelper.parseUuid(
                HandlerHelper.str(req.getPayload(), "agencyId"), "Agence introuvable");
        AgencyView agency = agencies.getAgency(agencyId)
                .orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Agence introuvable"));
        return HandlerHelper.agencyMap(agency, false);
    }

    public Map<String, Object> searchOffersV1(Request req) throws IOException {
        Map<String, Object> p = req.getPayload();
        String mode = HandlerHelper.str(p, "mode");
        String origin = HandlerHelper.str(p, "origin");
        String destination = HandlerHelper.str(p, "destination");
        LocalDate date = HandlerHelper.optDate(p, "date");
        String rawAgencyId = HandlerHelper.str(p, "agencyId");
        UUID agencyId = rawAgencyId == null ? null : HandlerHelper.parseUuid(rawAgencyId, "Agence introuvable");
        PairUuidCursor cursor = PageBuilder.decodePairUuid(HandlerHelper.str(p, "cursor"));
        int limit = HandlerHelper.limit(p);

        List<OfferView> rows = departures.searchOffersV1(
                mode, origin, destination, date, clock.instant(), agencyId,
                cursor == null ? null : cursor.first(),
                cursor == null ? null : cursor.second(),
                limit + 1);

        return PageBuilder.buildPage(
                req.getId(),
                rows,
                limit,
                HandlerHelper::offerMap,
                o -> PageBuilder.encodePairUuid(o.id(), o.id()));
    }

    public Map<String, Object> getOfferV1(Request req) {
        UUID offerId = HandlerHelper.parseUuid(
                HandlerHelper.str(req.getPayload(), "offerId"), "Offre introuvable");
        OfferView offer = departures.getOfferV1(offerId)
                .orElseThrow(() -> new ServiceException(ErrorCode.NOT_FOUND, "Offre introuvable"));
        return Map.of("offer", HandlerHelper.offerMap(offer));
    }

    private record IndexedAgency(int nextOffset, AgencyView agency) {}
}
