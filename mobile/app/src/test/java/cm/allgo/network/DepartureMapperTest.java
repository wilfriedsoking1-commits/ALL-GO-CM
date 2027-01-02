package cm.allgo.network;

import cm.allgo.model.DepartureDetail;
import cm.allgo.model.DepartureGroup;
import cm.allgo.model.Offer;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class DepartureMapperTest {

    private static final String GET_DEPART_JSON = "{\"departure\":{"
            + "\"departureId\":\"dep-1\",\"agencyId\":\"ag-1\","
            + "\"agencyName\":\"Agence Mvan Touristique _DEMO\","
            + "\"operator\":\"Touristique Express _DEMO\",\"service\":\"BUS\","
            + "\"origin\":\"Yaoundé\",\"destination\":\"Douala\","
            + "\"departureDate\":\"2027-01-03\",\"departureTime\":\"07:30:00\","
            + "\"departureAt\":\"2027-01-03T06:30:00Z\","
            + "\"capacity\":70,\"remainingSeats\":20,\"status\":\"OPEN\","
            + "\"tariffs\":["
            + "{\"tarifId\":\"t1\",\"category\":\"STANDARD\",\"priceXaf\":5000,\"remainingSeats\":20},"
            + "{\"tarifId\":\"t2\",\"category\":\"VIP\",\"priceXaf\":8000,\"remainingSeats\":20},"
            + "{\"tarifId\":\"t3\",\"category\":\"AFFAIRE\",\"priceXaf\":12000,\"remainingSeats\":20},"
            + "{\"tarifId\":\"t4\",\"category\":\"TOURISTE\",\"priceXaf\":6500,\"remainingSeats\":20}"
            + "]}}";

    @Test
    public void mapsGetDepartWithAllTariffs() throws Exception {
        DepartureDetail detail = DepartureMapper.fromDataJson(GET_DEPART_JSON);
        assertEquals("dep-1", detail.getDepartureId());
        assertEquals("ag-1", detail.getAgencyId());
        assertEquals("OPEN", detail.getStatus());
        assertEquals(70, detail.getCapacity());
        assertEquals(20, detail.getRemainingSeats());
        assertEquals(4, detail.getTariffs().size());
        assertEquals("AFFAIRE", detail.getTariffs().get(2).getCategory());
        assertEquals(12000, detail.getTariffs().get(2).getPriceXaf());

        List<Offer> offers = DepartureMapper.toOffers(detail);
        assertEquals(4, offers.size());
        assertEquals("dep-1", offers.get(0).getDepartureId());
        assertEquals("t1", offers.get(0).getTarifId());
        assertEquals("03/01/2027", offers.get(0).getDate());
        assertEquals("07:30", offers.get(0).getDepartureTime());
        assertEquals("STANDARD", offers.get(0).getCategory());
        assertEquals(5000, offers.get(0).getPriceXaf());
        assertEquals(20, offers.get(0).getSeatsLeft());
        assertEquals("VIP", offers.get(1).getCategory());
        assertEquals("TOURISTE", offers.get(3).getCategory());
    }

    @Test
    public void groupsItemsSplitAcrossSeveralPagesByDepartureId() {
        List<Offer> pageOne = Arrays.asList(
                offer("dep-A", "t1", "Agence Mvan", "07:30", "STANDARD", 5000, 20),
                offer("dep-A", "t2", "Agence Mvan", "07:30", "VIP", 8000, 20));
        List<Offer> pageTwo = Arrays.asList(
                offer("dep-A", "t3", "Agence Mvan", "07:30", "AFFAIRE", 12000, 20),
                offer("dep-B", "t4", "Agence Nsam", "08:00", "STANDARD", 4800, 30));

        List<Offer> all = new ArrayList<>();
        all.addAll(pageOne);
        all.addAll(pageTwo);
        List<DepartureGroup> groups = DepartureMapper.groupByDepartureId(all);
        assertEquals(2, groups.size());
        assertEquals("dep-A", groups.get(0).getDepartureId());
        assertEquals(3, groups.get(0).getTariffs().size());
        assertEquals("dep-B", groups.get(1).getDepartureId());
        assertEquals(1, groups.get(1).getTariffs().size());
        assertEquals(5000, groups.get(0).getCheapestPriceXaf());
        assertEquals(20, groups.get(0).getTotalSeatsLeft());
    }

    @Test
    public void ignoresDuplicateTarifAndOffersWithoutDepartureId() {
        List<Offer> offers = Arrays.asList(
                offer("dep-A", "t1", "Agence Mvan", "07:30", "STANDARD", 5000, 20),
                offer("dep-A", "t1", "Agence Mvan", "07:30", "STANDARD", 5000, 20),
                offer("", "t9", "Agence Inconnue", "07:30", "STANDARD", 1000, 5));
        List<DepartureGroup> groups = DepartureMapper.groupByDepartureId(offers);
        assertEquals(1, groups.size());
        assertEquals(1, groups.get(0).getTariffs().size());
    }

    @Test
    public void replacesTariffsFromGetDepartWithoutDuplicates() {
        DepartureDetail detail = detailWithOnlyStandard();
        DepartureGroup group = DepartureMapper.groupByDepartureId(Arrays.asList(
                offer("dep-1", "t1", "Agence", "07:30", "STANDARD", 5000, 20))).get(0);
        group.setTariffs(DepartureMapper.toOffers(detail));
        assertEquals(1, group.getTariffs().size());
        assertEquals(4000, group.getTariffs().get(0).getPriceXaf());
    }

    @Test
    public void fallsBackToDepartureDateAndTimeWhenDepartureAtMissing() throws Exception {
        String json = "{\"departure\":{\"departureId\":\"dep-2\","
                + "\"origin\":\"Yaoundé\",\"destination\":\"Douala\","
                + "\"departureDate\":\"2027-01-04\",\"departureTime\":\"09:15:00\","
                + "\"tariffs\":[{\"tarifId\":\"t1\",\"category\":\"VIP\","
                + "\"priceXaf\":9000,\"remainingSeats\":7}]}}";
        List<Offer> offers = DepartureMapper.toOffers(
                DepartureMapper.fromDataJson(json));
        assertEquals(1, offers.size());
        assertEquals("04/01/2027", offers.get(0).getDate());
        assertEquals("09:15", offers.get(0).getDepartureTime());
        assertEquals(7, offers.get(0).getSeatsLeft());
    }

    @Test(expected = org.json.JSONException.class)
    public void rejectsMissingDepartureObject() throws Exception {
        DepartureMapper.fromDataJson("{\"items\":[]}");
    }

    @Test(expected = org.json.JSONException.class)
    public void rejectsDepartureWithoutId() throws Exception {
        DepartureMapper.fromDataJson("{\"departure\":{\"status\":\"OPEN\"}}");
    }

    private static DepartureDetail detailWithOnlyStandard() {
        return new DepartureDetail("dep-1", "ag-1", "Agence", "Op", "BUS",
                "Yaoundé", "Douala", "2027-01-03", "07:30:00", "2027-01-03T06:30:00Z",
                70, 20, "OPEN",
                Arrays.asList(new DepartureDetail.Tariff("t1", "STANDARD", 4000, 18)));
    }

    private static Offer offer(String departureId, String tarifId, String agency,
                               String time, String category, int price, int seats) {
        return new Offer(departureId, tarifId, agency, "Yaoundé", "Douala",
                "03/01/2027", time, price, seats, category);
    }
}
