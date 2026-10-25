package uy.carga.business.dto;

import java.time.LocalDate;

/** Vehículo que ve el frontoffice. Las fechas van como {@code YYYY-MM-DD}. */
public record VehicleView(
        Long id,
        Long companyId,
        String licensePlate,
        String brand,
        String model,
        Double tareWeightKg,
        Double loadCapacityKg,
        String configuration,
        String pncNumber,
        LocalDate pncValidUntil,
        LocalDate itvValidUntil) {
}
