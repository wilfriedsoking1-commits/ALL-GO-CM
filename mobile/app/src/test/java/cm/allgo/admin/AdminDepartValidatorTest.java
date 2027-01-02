package cm.allgo.admin;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Tests des règles de ADMIN_CREATE_DEPART (M1-S7). */
public class AdminDepartValidatorTest {

    private static final String AGENCY = "b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51";
    private static final String TRAJET = "2c3d4e5f-6a7b-4c8d-9e0f-1a2b3c4d5e6f";

    @Test
    public void acceptsValidDepart() {
        assertNull(AdminDepartValidator.validate(
                AGENCY, TRAJET, "BUS", "2027-01-08", "06:15:00", "45"));
        assertEquals(Integer.valueOf(500), AdminDepartValidator.parseCapacity("500"));
        assertEquals(Integer.valueOf(1), AdminDepartValidator.parseCapacity("1"));
    }

    @Test
    public void rejectsBadUuids() {
        assertEquals(AdminDepartValidator.Error.AGENCY_ID,
                AdminDepartValidator.validate(
                        "1-2-3-4-5", TRAJET, "BUS", "2027-01-08", "06:15:00", "45"));
        assertEquals(AdminDepartValidator.Error.TRAJET_ID,
                AdminDepartValidator.validate(
                        AGENCY, "", "BUS", "2027-01-08", "06:15:00", "45"));
    }

    @Test
    public void rejectsUnknownService() {
        assertEquals(AdminDepartValidator.Error.SERVICE,
                AdminDepartValidator.validate(
                        AGENCY, TRAJET, "BATEAU", "2027-01-08", "06:15:00", "45"));
        assertTrue(AdminDepartValidator.isService(" train "));
    }

    @Test
    public void rejectsInvalidDates() {
        assertFalse(AdminDepartValidator.isDate("2027-02-29"));
        assertFalse(AdminDepartValidator.isDate("2027-13-01"));
        assertFalse(AdminDepartValidator.isDate("08/01/2027"));
        assertTrue(AdminDepartValidator.isDate("2028-02-29"));
        assertEquals(AdminDepartValidator.Error.DATE,
                AdminDepartValidator.validate(
                        AGENCY, TRAJET, "BUS", "2027-02-29", "06:15:00", "45"));
    }

    @Test
    public void rejectsNonStrictTime() {
        assertFalse(AdminDepartValidator.isTime("7:30:00"));
        assertFalse(AdminDepartValidator.isTime("07:30"));
        assertFalse(AdminDepartValidator.isTime("24:00:00"));
        assertFalse(AdminDepartValidator.isTime("07:30:60"));
        assertTrue(AdminDepartValidator.isTime("23:59:59"));
        assertEquals(AdminDepartValidator.Error.TIME,
                AdminDepartValidator.validate(
                        AGENCY, TRAJET, "BUS", "2027-01-08", "7:30:00", "45"));
    }

    @Test
    public void rejectsOutOfRangeCapacity() {
        assertNull(AdminDepartValidator.parseCapacity("0"));
        assertNull(AdminDepartValidator.parseCapacity("501"));
        assertNull(AdminDepartValidator.parseCapacity("45,5"));
        assertEquals(AdminDepartValidator.Error.CAPACITY,
                AdminDepartValidator.validate(
                        AGENCY, TRAJET, "BUS", "2027-01-08", "06:15:00", "501"));
    }
}
