package uy.carga.business;

import uy.carga.domain.TripEventResult;

/** Qué pasó con un evento. reason va cuando el resultado es REJECTED o CONFLICT. */
public record TripEventOutcome(String eventId, TripEventResult result, String reason) {

    public static TripEventOutcome applied(String eventId) {
        return new TripEventOutcome(eventId, TripEventResult.APPLIED, null);
    }

    public static TripEventOutcome duplicate(String eventId) {
        return new TripEventOutcome(eventId, TripEventResult.DUPLICATE, null);
    }

    public static TripEventOutcome rejected(String eventId, String reason) {
        return new TripEventOutcome(eventId, TripEventResult.REJECTED, reason);
    }

    public static TripEventOutcome conflict(String eventId, String reason) {
        return new TripEventOutcome(eventId, TripEventResult.CONFLICT, reason);
    }
}
