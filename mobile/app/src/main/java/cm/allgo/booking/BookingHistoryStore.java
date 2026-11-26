package cm.allgo.booking;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Historique local des réservations confirmées (idempotent par bookingId). */
public final class BookingHistoryStore {

    private static final String PREFS = "allgo_bookings";
    private static final String KEY_IDS = "booking_ids";
    private static final String PREFIX = "record_";

    private final SharedPreferences prefs;

    public BookingHistoryStore(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void save(BookingRecord record) throws JSONException {
        Set<String> ids = new HashSet<>(prefs.getStringSet(KEY_IDS, new HashSet<>()));
        ids.add(record.getBookingId());
        prefs.edit()
                .putString(PREFIX + record.getBookingId(), record.toJson().toString())
                .putStringSet(KEY_IDS, ids)
                .apply();
    }

    public List<BookingRecord> list() {
        List<BookingRecord> records = new ArrayList<>();
        Set<String> ids = prefs.getStringSet(KEY_IDS, new HashSet<>());
        for (String id : ids) {
            String raw = prefs.getString(PREFIX + id, null);
            if (raw == null) continue;
            try {
                records.add(BookingRecord.fromJson(raw));
            } catch (JSONException ignored) {
                // Enregistrement illisible : on ne l'affiche pas.
            }
        }
        Collections.sort(records, (a, b) -> b.getBookingId().compareTo(a.getBookingId()));
        return records;
    }

    public BookingRecord find(String bookingId) {
        String raw = prefs.getString(PREFIX + bookingId, null);
        if (raw == null) return null;
        try {
            return BookingRecord.fromJson(raw);
        } catch (JSONException e) {
            return null;
        }
    }
}
