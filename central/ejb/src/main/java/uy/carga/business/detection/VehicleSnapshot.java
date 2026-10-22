package uy.carga.business.detection;

import java.time.LocalDate;

/**
 * Lo que las reglas necesitan saber del vehículo según el registro del central. El peso y la
 * capacidad pueden faltar: la letra los pide en el alta de vehículos, pero todavía no están en
 * la entidad.
 */
public record VehicleSnapshot(String licensePlate,
                              LocalDate pncValidUntil,
                              LocalDate itvValidUntil,
                              Double tareWeightKg,
                              Double loadCapacityKg) {
}
