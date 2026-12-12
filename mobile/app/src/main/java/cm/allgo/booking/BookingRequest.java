package cm.allgo.booking;

import cm.allgo.model.Offer;

/** Demande de réservation : son UUID doit rester identique à chaque reprise. */
public final class BookingRequest {

    private final String requestId;
    private final Offer offer;

    public BookingRequest(String requestId, Offer offer) {
        this.requestId = requestId;
        this.offer = offer;
    }

    public String getRequestId() {
        return requestId;
    }

    public Offer getOffer() {
        return offer;
    }
}
