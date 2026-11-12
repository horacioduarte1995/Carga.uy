package uy.carga.business.dto;

import java.time.LocalDateTime;

/**
 * Lo que se exporta (RF-11): el mismo ReportSummary que ve el tablero, más lo que el documento
 * necesita y el resumen no trae. cargoTypeName y companyName son los nombres filtrados, si los hay;
 * issuedAt es la fecha de emisión en hora de Uruguay.
 */
public record ReportDocument(
        ReportSummary summary,
        ReportFilter filter,
        String cargoTypeName,
        String companyName,
        Granularity granularity,
        LocalDateTime issuedAt,
        ReportSection section) {

    public ReportDocument(ReportSummary summary, ReportFilter filter, String cargoTypeName, String companyName,
                          Granularity granularity, LocalDateTime issuedAt) {
        this(summary, filter, cargoTypeName, companyName, granularity, issuedAt, ReportSection.FULL);
    }

    public ReportDocument(ReportSummary summary, ReportFilter filter, String cargoTypeName,
                          Granularity granularity, LocalDateTime issuedAt) {
        this(summary, filter, cargoTypeName, null, granularity, issuedAt, ReportSection.FULL);
    }
}
