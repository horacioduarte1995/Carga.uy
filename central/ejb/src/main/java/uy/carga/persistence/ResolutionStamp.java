package uy.carga.persistence;

import java.time.Instant;

/** La resolución que quedó en la auditoría: no se copia al caso. */
public record ResolutionStamp(Long caseId, String username, Instant occurredAt) {
}
