package cm.allgo.booking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import cm.allgo.model.Offer;

/** La clé d'idempotence ne dépend pas des données affichées (M1-S2, R1/R7). */
public class BookingRequestStoreTest {

    private static Offer offer(int price, int seats, String agency, String time) {
        return new Offer(
                "11111111-1111-1111-1111-111111111111",
                "22222222-2222-2222-2222-222222222222",
                agency, "Yaoundé", "Douala", "30/12/2026", time, price, seats);
    }

    @Test
    public void displayedPriceSeatsAndLabelsDoNotChangeKey() {
        String first = BookingRequestStore.keyOf(offer(5000, 18, "Agence A", "08:00"));
        String changed = BookingRequestStore.keyOf(offer(8500, 2, "Agence B", "14:30"));
        assertEquals(first, changed);
    }

    @Test
    public void departureOrTariffChangeProducesAnotherKey() {
        String first = BookingRequestStore.keyOf(offer(5000, 18, "Agence A", "08:00"));
        Offer otherDeparture = new Offer(
                "33333333-3333-3333-3333-333333333333",
                "22222222-2222-2222-2222-222222222222",
                "Agence A", "Yaoundé", "Douala", "30/12/2026", "08:00", 5000, 18);
        Offer otherTariff = new Offer(
                "11111111-1111-1111-1111-111111111111",
                "44444444-4444-4444-4444-444444444444",
                "Agence A", "Yaoundé", "Douala", "30/12/2026", "08:00", 5000, 18);
        assertNotEquals(first, BookingRequestStore.keyOf(otherDeparture));
        assertNotEquals(first, BookingRequestStore.keyOf(otherTariff));
    }
}
