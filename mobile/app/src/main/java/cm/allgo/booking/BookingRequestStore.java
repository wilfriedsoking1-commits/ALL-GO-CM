package cm.allgo.booking;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.UUID;

import cm.allgo.model.Offer;

/** Conserve l'UUID d'une demande non résolue, y compris après redémarrage. */
public final class BookingRequestStore {

    private static final String PREFS = "allgo_booking";
    private static final String KEY_REQUEST_ID = "pending_request_id";
    private static final String KEY_OFFER_KEY = "pending_offer_key";

    private final SharedPreferences prefs;

    public BookingRequestStore(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Réutilise l'UUID existant si la même offre est toujours en attente. */
    public BookingRequest getOrCreate(Offer offer) {
        String key = keyOf(offer);
        String id = prefs.getString(KEY_REQUEST_ID, null);
        if (id == null || !key.equals(prefs.getString(KEY_OFFER_KEY, null))) {
            id = UUID.randomUUID().toString();
            prefs.edit()
                    .putString(KEY_REQUEST_ID, id)
                    .putString(KEY_OFFER_KEY, key)
                    .apply();
        }
        return new BookingRequest(id, offer);
    }

    public boolean hasPendingFor(Offer offer) {
        String id = prefs.getString(KEY_REQUEST_ID, null);
        return id != null && keyOf(offer).equals(prefs.getString(KEY_OFFER_KEY, null));
    }

    public String pendingRequestId() {
        return prefs.getString(KEY_REQUEST_ID, null);
    }

    public void markResolved() {
        prefs.edit()
                .remove(KEY_REQUEST_ID)
                .remove(KEY_OFFER_KEY)
                .apply();
    }

    private static String keyOf(Offer offer) {
        return offer.getAgencyName() + "|" + offer.getFrom() + "|" + offer.getTo()
                + "|" + offer.getDate() + "|" + offer.getDepartureTime()
                + "|" + offer.getPriceXaf() + "|" + offer.getSeatsLeft();
    }
}
