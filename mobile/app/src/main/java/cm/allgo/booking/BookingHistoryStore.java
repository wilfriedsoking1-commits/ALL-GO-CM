package cm.allgo.booking;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import cm.allgo.session.SessionStore;

/**
 * Historique local des réservations confirmées (idempotent par bookingId),
 * isolé par compte : chaque voyageur ne voit que son propre historique (F06).
 */
public final class BookingHistoryStore {

    private static final String PREFS = "allgo_bookings";
    private static final String KEY_IDS = "booking_ids";
    private static final String PREFIX = "record_";
    private static final String GUEST = "invite";

    private final SharedPreferences prefs;
    private final String idsKey;
    private final String recordPrefix;

    public BookingHistoryStore(Context context) {
        Context app = context.getApplicationContext();
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String owner = SessionStore.ownerKey(app);
        idsKey = KEY_IDS + "_" + owner;
        recordPrefix = PREFIX + owner + "_";
        migrateLegacyGuest(owner);
    }

    public void save(BookingRecord record) throws JSONException {
        Set<String> ids = new HashSet<>(prefs.getStringSet(idsKey, new HashSet<>()));
        ids.add(record.getBookingId());
        prefs.edit()
                .putString(recordPrefix + record.getBookingId(), record.toJson().toString())
                .putStringSet(idsKey, ids)
                .apply();
    }

    public List<BookingRecord> list() {
        List<BookingRecord> records = new ArrayList<>();
        Set<String> ids = prefs.getStringSet(idsKey, new HashSet<>());
        for (String id : ids) {
            String raw = prefs.getString(recordPrefix + id, null);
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
        String raw = prefs.getString(recordPrefix + bookingId, null);
        if (raw == null) return null;
        try {
            return BookingRecord.fromJson(raw);
        } catch (JSONException e) {
            return null;
        }
    }

    /**
     * Les versions précédentes stockaient les réservations invité sans clé de compte.
     * On les recopie une seule fois vers l'historique invité pour ne rien perdre.
     */
    private void migrateLegacyGuest(String owner) {
        if (!GUEST.equals(owner) || prefs.contains(idsKey)) return;
        Set<String> legacy = prefs.getStringSet(KEY_IDS, null);
        if (legacy == null || legacy.isEmpty()) return;

        SharedPreferences.Editor editor = prefs.edit();
        Set<String> migrated = new HashSet<>();
        for (String id : legacy) {
            String raw = prefs.getString(PREFIX + id, null);
            if (raw != null) {
                editor.putString(recordPrefix + id, raw);
                migrated.add(id);
            }
        }
        if (!migrated.isEmpty()) {
            editor.putStringSet(idsKey, migrated);
        }
        editor.apply();
    }
}
