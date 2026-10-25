package uy.carga.business.detection;

import java.time.LocalDate;

/**
 * Lo que las reglas necesitan saber del vehículo según el registro del central. El peso y la
 * capacidad salen del alta. Si faltan, la regla de exceso de carga no evalúa.
 */
public record VehicleSnapshot(String licensePlate,
                              LocalDate pncValidUntil,
                              LocalDate itvValidUntil,
                              Double tareWeightKg,
                              Double loadCapacityKg) {
}
