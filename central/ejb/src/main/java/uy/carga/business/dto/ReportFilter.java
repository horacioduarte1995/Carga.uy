package uy.carga.business.dto;

import java.time.LocalDate;

/**
 * Filtros del reporte (RF-11). Todos son opcionales. from y to son inclusivos. department es el
 * departamento de la localidad de origen del viaje. companyId es la empresa de la guía o, si el
 * caso no tiene guía, la del caso.
 */
public record ReportFilter(Long cargoTypeId, String department, LocalDate from, LocalDate to, Long companyId) {

    public ReportFilter(Long cargoTypeId, String department, LocalDate from, LocalDate to) {
        this(cargoTypeId, department, from, to, null);
    }

    public ReportFilter {
        if (department != null && department.isBlank()) {
            department = null;
        }
    }

    public static ReportFilter none() {
        return new ReportFilter(null, null, null, null, null);
    }

    /** Carga y ubicación solo se pueden aplicar a los casos que tienen guía. La empresa, a todos. */
    public boolean hasCargoOrLocationFilter() {
        return cargoTypeId != null || department != null;
    }
}
