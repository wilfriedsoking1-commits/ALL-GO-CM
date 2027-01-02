package cm.allgo.admin;

import java.util.Locale;
import java.util.regex.Pattern;

/** Validation locale des champs de ADMIN_CREATE_DEPART (contrat v2.2, M1-S7). */
public final class AdminDepartValidator {

    private static final Pattern UUID = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$");
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern TIME = Pattern.compile("^\\d{2}:\\d{2}:\\d{2}$");
    private static final Pattern CAPACITY = Pattern.compile("^\\d{1,3}$");

    public enum Error {
        AGENCY_ID, TRAJET_ID, SERVICE, DATE, TIME, CAPACITY
    }

    private AdminDepartValidator() { }

    /** Renvoie le premier champ invalide, ou null si le formulaire est valide. */
    public static Error validate(String agencyId, String trajetId, String service,
                                 String date, String time, String capacity) {
        if (!isUuid(agencyId)) return Error.AGENCY_ID;
        if (!isUuid(trajetId)) return Error.TRAJET_ID;
        if (!isService(service)) return Error.SERVICE;
        if (!isDate(date)) return Error.DATE;
        if (!isTime(time)) return Error.TIME;
        Integer cap = parseCapacity(capacity);
        if (cap == null || cap < 1 || cap > 500) return Error.CAPACITY;
        return null;
    }

    public static boolean isUuid(String value) {
        return value != null && UUID.matcher(value.trim()).matches();
    }

    public static boolean isService(String value) {
        if (value == null) return false;
        switch (value.trim().toUpperCase(Locale.ROOT)) {
            case "BUS":
            case "MOTO":
            case "TAXI":
            case "TRAIN":
            case "AVION":
                return true;
            default:
                return false;
        }
    }

    public static String normalizeService(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    /** Date ISO yyyy-MM-dd, avec validation du calendrier (années bissextiles incluses). */
    public static boolean isDate(String value) {
        if (value == null || !DATE.matcher(value.trim()).matches()) return false;
        int year = Integer.parseInt(value.substring(0, 4));
        int month = Integer.parseInt(value.substring(5, 7));
        int day = Integer.parseInt(value.substring(8, 10));
        if (year < 1900 || year > 2999 || month < 1 || month > 12 || day < 1) return false;
        return day <= daysInMonth(year, month);
    }

    /** Heure stricte HH:MM:SS (00..23, 00..59, 00..59). */
    public static boolean isTime(String value) {
        if (value == null || !TIME.matcher(value.trim()).matches()) return false;
        int hour = Integer.parseInt(value.substring(0, 2));
        int minute = Integer.parseInt(value.substring(3, 5));
        int second = Integer.parseInt(value.substring(6, 8));
        return hour <= 23 && minute <= 59 && second <= 59;
    }

    public static Integer parseCapacity(String value) {
        if (value == null || !CAPACITY.matcher(value.trim()).matches()) return null;
        int parsed = Integer.parseInt(value.trim());
        return parsed >= 1 && parsed <= 500 ? parsed : null;
    }

    private static int daysInMonth(int year, int month) {
        switch (month) {
            case 2:
                return leap(year) ? 29 : 28;
            case 4:
            case 6:
            case 9:
            case 11:
                return 30;
            default:
                return 31;
        }
    }

    private static boolean leap(int year) {
        return (year % 4 == 0 && year % 100 != 0) || year % 400 == 0;
    }
}
