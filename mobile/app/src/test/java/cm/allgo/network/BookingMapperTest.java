package cm.allgo.network;

import org.json.JSONException;
import org.junit.Test;

import java.util.List;

import cm.allgo.model.BookingReceipt;
import cm.allgo.model.BookingSummary;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Tests du mapping LIST_MY_BOOKINGS / GET_BOOKING_RECEIPT (M1-S5). */
public class BookingMapperTest {

    private static final String LIST_JSON = "{"
            + "\"items\":[{"
            + "\"id\":\"b1\",\"reference\":\"AGCM000000000001\","
            + "\"departureId\":\"d1\",\"agencyName\":\"Agence Mvan\","
            + "\"origin\":\"Yaoundé\",\"destination\":\"Douala\","
            + "\"departureAt\":\"2027-01-03T07:30:00\",\"priceXaf\":5000,"
            + "\"status\":\"CONFIRMED\",\"createdAt\":\"2027-01-02T10:00:00Z\""
            + "},{"
            + "\"id\":\"b2\",\"reference\":\"AGCM000000000002\","
            + "\"departureId\":\"d2\",\"agencyName\":\"Agence Nsam\","
            + "\"origin\":\"Yaoundé\",\"destination\":\"Douala\","
            + "\"departureAt\":\"2027-01-03T08:00:00\",\"priceXaf\":4800,"
            + "\"status\":\"CANCELLED\",\"createdAt\":\"2027-01-02T10:05:00Z\""
            + "}],\"nextCursor\":\"cur2\"}";

    private static final String RECEIPT_JSON = "{"
            + "\"reference\":\"AGCM000000000001\","
            + "\"departure\":{\"agencyName\":\"Agence Mvan\",\"operator\":\"ALL GO\","
            + "\"origin\":\"Yaoundé\",\"destination\":\"Douala\","
            + "\"departureAt\":\"2027-01-03T07:30:00\",\"priceXaf\":5000,"
            + "\"category\":\"STANDARD\"},"
            + "\"passenger\":{\"displayName\":\"Awa N.\"},"
            + "\"status\":\"CONFIRMED\",\"paymentState\":\"UNPAID\","
            + "\"issuedAt\":\"2027-01-02T10:00:00Z\"}";

    @Test
    public void parsesServerHistory() throws JSONException {
        List<BookingSummary> items = BookingMapper.listFromDataJson(LIST_JSON);
        assertEquals(2, items.size());
        assertEquals("b1", items.get(0).getId());
        assertEquals("AGCM000000000001", items.get(0).getDisplayReference());
        assertEquals("Agence Mvan", items.get(0).getAgencyName());
        assertEquals(5000, items.get(0).getPriceXaf());
        assertFalse(items.get(0).isCancelled());
        assertTrue(items.get(1).isCancelled());
        assertEquals("cur2", BookingMapper.nextCursorFromDataJson(LIST_JSON));
    }

    @Test
    public void parsesServerReceipt() throws JSONException {
        BookingReceipt receipt = BookingMapper.receiptFromDataJson(RECEIPT_JSON);
        assertEquals("AGCM000000000001", receipt.getReference());
        assertEquals("Agence Mvan", receipt.getAgencyName());
        assertEquals("ALL GO", receipt.getOperator());
        assertEquals("Yaoundé", receipt.getOrigin());
        assertEquals("Douala", receipt.getDestination());
        assertEquals(5000, receipt.getPriceXaf());
        assertEquals("STANDARD", receipt.getCategory());
        assertEquals("Awa N.", receipt.getPassengerDisplayName());
        assertEquals("UNPAID", receipt.getPaymentState());
        assertFalse(receipt.isCancelled());
    }

    @Test
    public void cancelledReceiptPrevails() throws JSONException {
        BookingReceipt receipt = BookingMapper.receiptFromDataJson(
                RECEIPT_JSON.replace("\"status\":\"CONFIRMED\"", "\"status\":\"CANCELLED\""));
        assertTrue(receipt.isCancelled());
    }

    @Test
    public void splitsIsoDepartureAt() {
        String[] parts = BookingMapper.splitDepartureAt("2027-01-03T07:30:00");
        assertEquals("03/01/2027", parts[0]);
        assertEquals("07:30", parts[1]);
    }

    @Test
    public void missingItemsIsRejected() {
        try {
            BookingMapper.listFromDataJson("{}");
            throw new AssertionError("Champ items absent attendu");
        } catch (JSONException expected) {
            assertTrue(expected.getMessage().contains("items"));
        }
    }

    @Test
    public void nullCursorIsReported() throws JSONException {
        assertNull(BookingMapper.nextCursorFromDataJson("{\"items\":[],\"nextCursor\":null}"));
    }
}
