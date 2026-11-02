package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportDocument;
import uy.carga.business.dto.ReportFile;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSummary;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.business.export.CsvExporter;
import uy.carga.business.export.PdfExporter;
import uy.carga.business.export.ReportExporter;
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.persistence.CatalogDaoLocal;
import uy.carga.persistence.ReportDaoLocal;

/**
 * Indicadores de fiscalización. La autorización está en este bean (AD-05): si el Actor no es
 * AUTHORITY, no se lee nada, aunque el resource o la pantalla lo permitan. Solo lee: no usa
 * InspectionAudit.
 */
@Stateless
public class ReportServiceBean implements ReportServiceLocal {

    static final String SOLO_AUTORIDAD = "Solo una autoridad puede ver los indicadores.";

    static final String RANGO_INVERTIDO = "La fecha desde no puede ser posterior a la fecha hasta.";

    static final String FORMATO_INVALIDO = "El formato tiene que ser csv o pdf.";

    @EJB
    private ReportDaoLocal reportDao;

    @EJB
    private CatalogDaoLocal catalog;

    @Override
    public ReportSummary summary(Actor actor, ReportFilter filter, Granularity granularity, LocalDate today)
            throws AccessDeniedException, BusinessException {
        exigirAutoridad(actor);
        ReportFilter applied = filter == null ? ReportFilter.none() : filter;
        if (applied.from() != null && applied.to() != null && applied.from().isAfter(applied.to())) {
            throw new BusinessException(RANGO_INVERTIDO);
        }
        Granularity grouping = granularity == null ? Granularity.DAY : granularity;
        return new ReportSummary(
                reportDao.enabledTotals(today),
                reportDao.tripsByPeriod(applied, grouping),
                reportDao.volumeByIndustry(applied),
                reportDao.infractions(applied));
    }

    @Override
    public ReportFile export(Actor actor, ReportFilter filter, Granularity granularity, String format,
                             LocalDateTime issuedAt) throws AccessDeniedException, BusinessException {
        exigirAutoridad(actor);
        ReportExporter exporter = exporter(format);
        ReportFilter applied = filter == null ? ReportFilter.none() : filter;
        Granularity grouping = granularity == null ? Granularity.DAY : granularity;
        // Mismo resumen, y la misma validación del rango, que ve el tablero. La habilitación se
        // evalúa el día de la emisión
        ReportSummary summary = summary(actor, applied, grouping, issuedAt.toLocalDate());
        ReportDocument document = new ReportDocument(summary, applied, cargoTypeName(applied), companyName(applied),
                grouping, issuedAt);
        try {
            return new ReportFile(exporter.export(document), exporter.contentType(),
                    "indicadores-" + issuedAt.toLocalDate() + "." + exporter.fileExtension());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ReportExporter exporter(String format) throws BusinessException {
        String name = format == null ? "" : format.trim().toLowerCase(Locale.ROOT);
        return switch (name) {
            case "csv" -> new CsvExporter();
            case "pdf" -> new PdfExporter();
            default -> throw new BusinessException(FORMATO_INVALIDO);
        };
    }

    // Null si no hay filtro de carga o el id no existe: el documento dice "Tipo de carga N°<id>"
    private String cargoTypeName(ReportFilter filter) {
        if (filter.cargoTypeId() == null) {
            return null;
        }
        CargoType cargoType = catalog.findCargoType(filter.cargoTypeId());
        return cargoType == null ? null : cargoType.getName();
    }

    // Null si no hay filtro de empresa o el id no existe: el documento dice "Empresa N°<id>"
    private String companyName(ReportFilter filter) {
        if (filter.companyId() == null) {
            return null;
        }
        Company company = catalog.findCompany(filter.companyId());
        return company == null ? null : company.getName();
    }

    private static void exigirAutoridad(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.AUTHORITY) {
            throw new AccessDeniedException(SOLO_AUTORIDAD);
        }
    }
}
