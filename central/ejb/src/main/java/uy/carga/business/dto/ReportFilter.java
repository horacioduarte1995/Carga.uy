package uy.carga.business.dto;

import java.time.LocalDate;

/**
 * Filtros del reporte (RF-11). Todos son opcionales. from y to son inclusivos. department es el
 * departamento de la localidad de origen del viaje.
 */
public record ReportFilter(Long cargoTypeId, String department, LocalDate from, LocalDate to) {

    public ReportFilter {
        if (department != null && department.isBlank()) {
            department = null;
        }
    }

    public static ReportFilter none() {
        return new ReportFilter(null, null, null, null);
    }

    /** Carga y ubicación solo se pueden aplicar a los casos que tienen guía. */
    public boolean hasCargoOrLocationFilter() {
        return cargoTypeId != null || department != null;
    }
}
