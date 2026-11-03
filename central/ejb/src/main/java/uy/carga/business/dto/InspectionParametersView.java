package uy.carga.business.dto;

import java.time.Instant;

/**
 * Parámetros de fiscalización que ve y cambia el administrador (RF-14). updatedBy y updatedAt
 * vacíos si nunca se cambiaron desde el backoffice.
 */
public record InspectionParametersView(
        int defenseDeadlineDays,
        double excessWeightTolerancePercent,
        double routeDeviationToleranceMeters,
        String updatedBy,
        Instant updatedAt) {
}
