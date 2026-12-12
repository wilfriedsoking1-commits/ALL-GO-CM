package cm.allgo.booking;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.UUID;

import cm.allgo.model.Offer;
import cm.allgo.session.SessionStore;

/** Conserve l'UUID d'une demande non résolue, isolé par compte (F05/F06). */
public final class BookingRequestStore {

    private static final String PREFS = "allgo_booking";
    private static final String KEY_REQUEST_ID = "pending_request_id";
    private static final String KEY_OFFER_KEY = "pending_offer_key";

    private final SharedPreferences prefs;
    private final String keyRequestId;
    private final String keyOfferKey;

    public BookingRequestStore(Context context) {
        Context app = context.getApplicationContext();
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String owner = SessionStore.ownerKey(app);
        keyRequestId = KEY_REQUEST_ID + "_" + owner;
        keyOfferKey = KEY_OFFER_KEY + "_" + owner;
    }

    /** Réutilise l'UUID existant si la même offre est toujours en attente. */
    public BookingRequest getOrCreate(Offer offer) {
        String key = keyOf(offer);
        String id = prefs.getString(keyRequestId, null);
        if (id == null || !key.equals(prefs.getString(keyOfferKey, null))) {
            id = UUID.randomUUID().toString();
            prefs.edit()
                    .putString(keyRequestId, id)
                    .putString(keyOfferKey, key)
                    .apply();
        }
        return new BookingRequest(id, offer);
    }

    public boolean hasPendingFor(Offer offer) {
        String id = prefs.getString(keyRequestId, null);
        return id != null && keyOf(offer).equals(prefs.getString(keyOfferKey, null));
    }

    public String pendingRequestId() {
        return prefs.getString(keyRequestId, null);
    }

    public void markResolved() {
        prefs.edit()
                .remove(keyRequestId)
                .remove(keyOfferKey)
                .apply();
    }

    private static String keyOf(Offer offer) {
        return String.valueOf(offer.getDepartureId()) + "|" + String.valueOf(offer.getTarifId())
                + "|" + offer.getAgencyName() + "|" + offer.getFrom() + "|" + offer.getTo()
                + "|" + offer.getDate() + "|" + offer.getDepartureTime()
                + "|" + offer.getPriceXaf() + "|" + offer.getSeatsLeft();
    }
}
