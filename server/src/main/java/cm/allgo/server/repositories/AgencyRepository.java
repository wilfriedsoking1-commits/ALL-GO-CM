package cm.allgo.server.repositories;

import cm.allgo.server.model.DomainModels.AgencyView;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Acces aux agences de transport. */
public interface AgencyRepository {
    List<AgencyView> searchAgencies(
            String service,
            String city,
            String district,
            Double lat,
            Double lon,
            int offset,
            int limitPlusOne);

    Optional<AgencyView> getAgency(UUID agencyId);

    UUID createAgency(
            String name,
            String service,
            String city,
            String district,
            String address,
            double latitude,
            double longitude,
            String description,
            boolean active);

    AgencyView updateAgency(
            UUID agencyId,
            String name,
            String service,
            String city,
            String district,
            String address,
            Double latitude,
            Double longitude,
            String description,
            Boolean active);
}
