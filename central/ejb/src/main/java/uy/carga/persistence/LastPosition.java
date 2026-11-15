package uy.carga.persistence;

import java.time.Instant;

/** Última posición conocida de una guía, para el listado de viajes en curso. */
public record LastPosition(long waybillId, double latitude, double longitude, Instant measuredAt) {
}
