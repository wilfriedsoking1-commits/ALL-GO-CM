package cm.allgo.network;

import cm.allgo.model.Offer;
import org.junit.Test;

import static org.junit.Assert.*;

public class OfferMapperTest {

    @Test
    public void mapsCategoryAndCursorFromSearchTrajets() throws Exception {
        String json = "{\"items\":[{"
                + "\"departureId\":\"d1\",\"tarifId\":\"t1\","
                + "\"agencyName\":\"Agence Mvan Touristique _DEMO\","
                + "\"origin\":\"Yaoundé\",\"destination\":\"Douala\","
                + "\"departureAt\":\"2027-01-03T06:30:00Z\","
                + "\"category\":\"VIP\",\"priceXaf\":8000,\"remainingSeats\":20}],"
                + "\"nextCursor\":\"next\"}";
        OfferMapper.OffersPage page = OfferMapper.fromDataJson(json);
        assertTrue(page.hasMore());
        assertEquals("next", page.getNextCursor());
        assertEquals(1, page.getOffers().size());
        Offer offer = page.getOffers().get(0);
        assertEquals("d1", offer.getDepartureId());
        assertEquals("t1", offer.getTarifId());
        assertEquals("VIP", offer.getCategory());
        assertEquals(8000, offer.getPriceXaf());
        assertEquals(20, offer.getSeatsLeft());
        assertEquals("07:30", offer.getDepartureTime());
        assertTrue(offer.isServerOffer());
    }

    @Test
    public void categoryIsEmptyWhenAbsent() throws Exception {
        Offer offer = OfferMapper.fromDataJson("{\"items\":[{"
                + "\"departureId\":\"d1\",\"tarifId\":\"t1\","
                + "\"agencyName\":\"Agence\",\"origin\":\"Yaoundé\","
                + "\"destination\":\"Douala\",\"departureAt\":\"2027-01-03T06:30:00Z\","
                + "\"priceXaf\":5000,\"remainingSeats\":10}],\"nextCursor\":null}")
                .getOffers().get(0);
        assertEquals("", offer.getCategory());
    }
}
