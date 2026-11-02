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

    /** Empresas y vehículos habilitados a la fecha. No dependen de los filtros. */
    public record EnabledTotals(long companies, long vehicles) {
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
     * withWaybill se filtra por período, carga y ubicación. withoutWaybill, solo por período.
     * total es la suma de ambos y es null cuando hay filtro de carga o de ubicación.
     */
    public record Infractions(InfractionBlock withWaybill, InfractionBlock withoutWaybill, InfractionBlock total) {
    }
}
