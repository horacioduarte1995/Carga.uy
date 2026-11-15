package uy.carga.persistence;

import java.time.Instant;

/** Un punto del tracking que quedó más lejos de la ruta prevista que la tolerancia. */
public record RouteDeviation(double latitude, double longitude, Instant measuredAt, double meters) {
}
