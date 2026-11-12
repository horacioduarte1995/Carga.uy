package uy.carga.business;

import jakarta.ejb.Local;
import java.time.LocalDate;
import java.time.LocalDateTime;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportFile;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSummary;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;

/**
 * Indicadores de fiscalización (RF-11). Cada operación recibe al Actor y rechaza a quien no sea
 * AUTHORITY, acá y no en el resource (AD-05).
 */
@Local
public interface ReportServiceLocal {

    /**
     * Arma el tablero. Sin filtro se usa ReportFilter.none() y sin granularidad, por mes. today es
     * la fecha contra la que se evalúa la habilitación de vehículos y empresas. Si from es posterior
     * a to, rechaza con BusinessException en lugar de devolver un reporte vacío.
     */
    ReportSummary summary(Actor actor, ReportFilter filter, Granularity granularity, LocalDate today)
            throws AccessDeniedException, BusinessException;

    /**
     * El mismo reporte que summary, como archivo. format es "csv" o "pdf", sin distinguir
     * mayúsculas; cualquier otro, o ninguno, es un BusinessException. issuedAt es la fecha de
     * emisión en hora de Uruguay: va en el documento y en el nombre del archivo, y es el "hoy" con
     * el que se evalúa la habilitación. Misma autorización y misma validación del rango.
     */
    ReportFile export(Actor actor, ReportFilter filter, Granularity granularity, String format,
                      LocalDateTime issuedAt) throws AccessDeniedException, BusinessException;

    /**
     * Igual que {@link #export(Actor, ReportFilter, Granularity, String, LocalDateTime)}. section es
     * "companies" o "vehicles" para exportar solo ese listado; null exporta el reporte completo.
     */
    ReportFile export(Actor actor, ReportFilter filter, Granularity granularity, String format,
                      String section, LocalDateTime issuedAt) throws AccessDeniedException, BusinessException;
}
