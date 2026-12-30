package cm.allgo.network;

import cm.allgo.model.Agency;
import org.junit.Test;

import static org.junit.Assert.*;

public class AgencyMapperTest {
    @Test
    public void mapsSearchPageAndCursor() throws Exception {
        String json = "{\"items\":[{\"agencyId\":\"A1\",\"name\":\"Agence A_DEMO\","
                + "\"city\":\"Yaoundé\",\"district\":\"Mvan\",\"distanceKm\":2.5}],"
                + "\"nextCursor\":\"page2\"}";
        AgencyMapper.AgenciesPage page = AgencyMapper.fromDataJson(json);
        assertTrue(page.hasMore());
        assertEquals("page2", page.getNextCursor());
        assertEquals(1, page.getAgencies().size());
        Agency agency = page.getAgencies().get(0);
        assertEquals("A1", agency.getAgencyId());
        assertEquals("Mvan", agency.getDistrict());
        assertEquals(2.5f, agency.getDistanceKm(), 0.001f);
        assertTrue(Double.isNaN(agency.getLatitude()));
    }

    @Test
    public void mapsDetailsAndNullableFields() throws Exception {
        Agency agency = AgencyMapper.fromAgencyDataJson("{\"agencyId\":\"A2\","
                + "\"name\":\"Agence B_DEMO\",\"city\":\"Yaoundé\",\"district\":null,"
                + "\"latitude\":3.86,\"longitude\":11.52,\"distanceKm\":null}");
        assertEquals("", agency.getDistrict());
        assertNull(agency.getDistanceKm());
        assertEquals(3.86, agency.getLatitude(), 0.0001);
        assertEquals(11.52, agency.getLongitude(), 0.0001);
    }

    @Test(expected = org.json.JSONException.class)
    public void rejectsMissingItems() throws Exception {
        AgencyMapper.fromDataJson("{\"nextCursor\":null}");
    }

    @Test(expected = org.json.JSONException.class)
    public void rejectsAgencyWithoutId() throws Exception {
        AgencyMapper.fromDataJson("{\"items\":[{\"name\":\"Agence\"}]}");
    }
    @Test
    public void recognizesLastPage() throws Exception {
        AgencyMapper.AgenciesPage page =
                AgencyMapper.fromDataJson("{\"items\":[],\"nextCursor\":null}");
        assertFalse(page.hasMore());
        assertTrue(page.getAgencies().isEmpty());
    }
}