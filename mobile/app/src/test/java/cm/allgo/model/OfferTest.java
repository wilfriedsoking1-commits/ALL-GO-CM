package cm.allgo.model;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OfferTest {

    @Test
    public void serverOfferRequiresDepartureAndTariffIds() {
        Offer server = new Offer(
                "11111111-1111-1111-1111-111111111111",
                "22222222-2222-2222-2222-222222222222",
                "Agence", "Yaoundé", "Douala", "12/12/2026", "08:00", 5000, 3);
        Offer demo = new Offer(
                "Agence", "Yaoundé", "Douala", "12/12/2026", "08:00", 5000, 3);
        Offer incomplete = new Offer(
                "11111111-1111-1111-1111-111111111111", null,
                "Agence", "Yaoundé", "Douala", "12/12/2026", "08:00", 5000, 3);

        assertTrue(server.isServerOffer());
        assertFalse(demo.isServerOffer());
        assertFalse(incomplete.isServerOffer());
    }
}
