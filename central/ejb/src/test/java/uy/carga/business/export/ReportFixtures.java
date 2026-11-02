package uy.carga.business.export;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportDocument;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSummary;
import uy.carga.business.dto.ReportSummary.EnabledTotals;
import uy.carga.business.dto.ReportSummary.IndustryVolume;
import uy.carga.business.dto.ReportSummary.InfractionBlock;
import uy.carga.business.dto.ReportSummary.Infractions;
import uy.carga.business.dto.ReportSummary.TripsInPeriod;
import uy.carga.business.dto.ReportSummary.TypeCount;
import uy.carga.domain.ViolationType;

/** El mismo reporte para las pruebas de los dos formatos. */
final class ReportFixtures {

    static final LocalDateTime ISSUED_AT = LocalDateTime.of(2026, 11, 2, 15, 30);

    private ReportFixtures() {
    }

    /** Sin filtros: trae el total de infracciones. */
    static ReportDocument unfiltered() {
        return document(ReportFilter.none(), null, Granularity.DAY, true, "Agropecuario");
    }

    static ReportDocument document(ReportFilter filter, String cargoTypeName, Granularity granularity,
                                   boolean withTotal, String industry) {
        List<TripsInPeriod> trips = List.of(
                new TripsInPeriod(LocalDate.of(2026, 10, 5), 2), new TripsInPeriod(LocalDate.of(2026, 10, 14), 1));
        List<IndustryVolume> volume = List.of(
                new IndustryVolume(1L, industry, new BigDecimal("85500.00")),
                new IndustryVolume(2L, "Forestal", new BigDecimal("70000.00")));
        return new ReportDocument(summary(trips, volume, withTotal), filter, cargoTypeName, granularity, ISSUED_AT);
    }

    static ReportDocument withoutData() {
        return new ReportDocument(summary(List.of(), List.of(), true), ReportFilter.none(), null, Granularity.DAY,
                ISSUED_AT);
    }

    private static ReportSummary summary(List<TripsInPeriod> trips, List<IndustryVolume> volume, boolean withTotal) {
        InfractionBlock withWaybill = block(new long[] {2, 0, 0, 3}, 3, "0.6000");
        InfractionBlock withoutWaybill = block(new long[] {0, 2, 2, 0}, 2, "0.5000");
        InfractionBlock total = withTotal ? block(new long[] {2, 2, 2, 3}, 5, "0.5556") : null;
        return new ReportSummary(new EnabledTotals(2, 3), trips, volume,
                new Infractions(withWaybill, withoutWaybill, total));
    }

    // Los conteos van en el orden de ViolationType
    private static InfractionBlock block(long[] counts, long confirmed, String rate) {
        ViolationType[] types = ViolationType.values();
        TypeCount[] byType = new TypeCount[types.length];
        long detected = 0;
        for (int i = 0; i < types.length; i++) {
            byType[i] = new TypeCount(types[i], counts[i]);
            detected += counts[i];
        }
        return new InfractionBlock(List.of(byType), detected, confirmed, new BigDecimal(rate));
    }
}
