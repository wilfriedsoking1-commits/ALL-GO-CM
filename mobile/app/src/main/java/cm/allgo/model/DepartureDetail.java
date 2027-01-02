package cm.allgo.model;

import java.util.ArrayList;
import java.util.List;

/** Détail d'un départ renvoyé par GET_DEPART, avec la liste complète de ses tarifs. */
public final class DepartureDetail {

    public static final class Tariff {
        private final String tarifId;
        private final String category;
        private final int priceXaf;
        private final int remainingSeats;

        public Tariff(String tarifId, String category, int priceXaf, int remainingSeats) {
            this.tarifId = tarifId == null ? "" : tarifId;
            this.category = category == null ? "" : category;
            this.priceXaf = priceXaf;
            this.remainingSeats = remainingSeats;
        }

        public String getTarifId() { return tarifId; }
        public String getCategory() { return category; }
        public int getPriceXaf() { return priceXaf; }
        public int getRemainingSeats() { return remainingSeats; }
    }

    private final String departureId;
    private final String agencyId;
    private final String agencyName;
    private final String operator;
    private final String service;
    private final String origin;
    private final String destination;
    private final String departureDate;
    private final String departureTime;
    private final String departureAt;
    private final int capacity;
    private final int remainingSeats;
    private final String status;
    private final List<Tariff> tariffs;

    public DepartureDetail(String departureId, String agencyId, String agencyName,
                           String operator, String service, String origin, String destination,
                           String departureDate, String departureTime, String departureAt,
                           int capacity, int remainingSeats, String status,
                           List<Tariff> tariffs) {
        this.departureId = departureId == null ? "" : departureId;
        this.agencyId = agencyId == null ? "" : agencyId;
        this.agencyName = agencyName == null ? "" : agencyName;
        this.operator = operator == null ? "" : operator;
        this.service = service == null ? "" : service;
        this.origin = origin == null ? "" : origin;
        this.destination = destination == null ? "" : destination;
        this.departureDate = departureDate == null ? "" : departureDate;
        this.departureTime = departureTime == null ? "" : departureTime;
        this.departureAt = departureAt == null ? "" : departureAt;
        this.capacity = capacity;
        this.remainingSeats = remainingSeats;
        this.status = status == null ? "" : status;
        this.tariffs = new ArrayList<>(tariffs == null ? List.of() : tariffs);
    }

    public String getDepartureId() { return departureId; }
    public String getAgencyId() { return agencyId; }
    public String getAgencyName() { return agencyName; }
    public String getOperator() { return operator; }
    public String getService() { return service; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public String getDepartureDate() { return departureDate; }
    public String getDepartureTime() { return departureTime; }
    public String getDepartureAt() { return departureAt; }
    public int getCapacity() { return capacity; }
    public int getRemainingSeats() { return remainingSeats; }
    public String getStatus() { return status; }
    public List<Tariff> getTariffs() { return tariffs; }
}
