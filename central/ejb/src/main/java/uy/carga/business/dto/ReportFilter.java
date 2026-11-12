package uy.carga.business.dto;

import java.time.LocalDate;

/**
 * Filtros del reporte (RF-11). Todos son opcionales. from y to son inclusivos. department es el
 * departamento de la localidad de origen del viaje. companyId es la empresa de la guía o, si el
 * caso no tiene guía, la del caso: acota viajes, volumen e infracciones. vehicleCompanyId solo
 * recorta el listado de vehículos habilitados; los totales de habilitación no cambian.
 */
public record ReportFilter(Long cargoTypeId, String department, LocalDate from, LocalDate to, Long companyId,
                           Long vehicleCompanyId) {

    public ReportFilter(Long cargoTypeId, String department, LocalDate from, LocalDate to, Long companyId) {
        this(cargoTypeId, department, from, to, companyId, null);
    }

    public ReportFilter(Long cargoTypeId, String department, LocalDate from, LocalDate to) {
        this(cargoTypeId, department, from, to, null, null);
    }

    public ReportFilter {
        if (department != null && department.isBlank()) {
            department = null;
        }
    }

    public static ReportFilter none() {
        return new ReportFilter(null, null, null, null, null, null);
    }

    /** Carga y ubicación solo se pueden aplicar a los casos que tienen guía. La empresa, a todos. */
    public boolean hasCargoOrLocationFilter() {
        return cargoTypeId != null || department != null;
    }
}
