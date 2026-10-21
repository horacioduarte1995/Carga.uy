package uy.carga.persistence;

import java.time.Instant;
import java.util.Optional;

/**
 * A qué Guía pertenece una posición (R4, findTripAt en el diagrama de secuencia del CUC-06). El
 * viaje es la Guía del CUC-05.
 */
public interface WaybillFinder {

    /** El id de la Guía del vehículo en el momento measuredAt, o vacío si no hay una sola. */
    Optional<Long> findWaybillAt(String licensePlate, Instant measuredAt);
}
