package uy.carga.business.dto;

import java.time.Instant;
import uy.carga.domain.TripEventType;

/** Un evento tal como lo manda el teléfono, antes de guardarlo. */
public record TripEventCommand(
        String id,
        Long tripId,
        Long driverId,
        Integer knownTripVersion,
        TripEventType type,
        Instant occurredAt,
        Double latitude,
        Double longitude,
        String description,
        boolean hasPhoto) {
}
