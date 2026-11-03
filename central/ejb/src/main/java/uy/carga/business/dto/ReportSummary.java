package uy.carga.business.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import uy.carga.domain.ViolationType;

/** Lo que muestra el tablero de indicadores (RF-11). */
public record ReportSummary(
        EnabledTotals enabled,
        List<TripsInPeriod> trips,
        List<IndustryVolume> volumeByIndustry,
        Infractions infractions) {

    /**
     * Empresas y vehículos habilitados a la fecha. No dependen de los filtros.
     * companyRows y vehicleRows son el detalle de esos totales.
     */
    public record EnabledTotals(long companies, long vehicles, List<EnabledCompany> companyRows,
                                List<EnabledVehicle> vehicleRows) {

        public EnabledTotals(long companies, long vehicles) {
            this(companies, vehicles, List.of(), List.of());
        }
    }

    /** Una empresa con al menos un vehículo habilitado, y cuántos tiene. */
    public record EnabledCompany(Long id, String name, long vehicles) {
    }

    /** Un vehículo con el PNC y la ITV vigentes. companyId permite filtrar el listado. */
    public record EnabledVehicle(Long id, Long companyId, String licensePlate, String company,
                                 LocalDate pncValidUntil, LocalDate itvValidUntil) {
    }

    /** period es el día, el lunes de la semana o el primer día del mes, según la granularidad. */
    public record TripsInPeriod(LocalDate period, long trips) {
    }

    public record IndustryVolume(Long industryId, String industry, BigDecimal volume) {
    }

    public record TypeCount(ViolationType type, long count) {
    }

    /** rate es CONFIRMADA sobre detectados, entre 0 y 1 con 4 decimales; 0 si no hay detectados. */
    public record InfractionBlock(List<TypeCount> byType, long detected, long confirmed, BigDecimal rate) {
    }

    /**
     * withWaybill se filtra por período, carga, ubicación y empresa. withoutWaybill, por período
     * y empresa; con filtro de carga o de ubicación queda en cero, porque no hay guía de donde
     * tomar esos datos. total es la suma de ambos y es null en ese caso.
     */
    public record Infractions(InfractionBlock withWaybill, InfractionBlock withoutWaybill, InfractionBlock total) {
    }
}
