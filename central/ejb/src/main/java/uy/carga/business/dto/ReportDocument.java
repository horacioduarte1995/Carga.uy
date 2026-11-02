package uy.carga.business.dto;

import java.time.LocalDateTime;

/**
 * Lo que se exporta (RF-11): el mismo ReportSummary que ve el tablero, más lo que el documento
 * necesita y el resumen no trae. cargoTypeName es el nombre del tipo de carga filtrado, si lo hay;
 * issuedAt es la fecha de emisión en hora de Uruguay.
 */
public record ReportDocument(
        ReportSummary summary,
        ReportFilter filter,
        String cargoTypeName,
        Granularity granularity,
        LocalDateTime issuedAt) {
}
