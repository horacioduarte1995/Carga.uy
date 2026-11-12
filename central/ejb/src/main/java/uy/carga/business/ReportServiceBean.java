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
import uy.carga.business.dto.ReportSection;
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

    static final String EMPRESA_INEXISTENTE = "La empresa no existe.";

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
        exigirEmpresa(applied.vehicleCompanyId());
        Granularity grouping = granularity == null ? Granularity.MONTH : granularity;
        return new ReportSummary(
                reportDao.enabledTotals(today, applied.vehicleCompanyId()),
                reportDao.tripsByPeriod(applied, grouping),
                reportDao.volumeByIndustry(applied),
                reportDao.infractions(applied));
    }

    @Override
    public ReportFile export(Actor actor, ReportFilter filter, Granularity granularity, String format,
                             LocalDateTime issuedAt) throws AccessDeniedException, BusinessException {
        return export(actor, filter, granularity, format, null, issuedAt);
    }

    @Override
    public ReportFile export(Actor actor, ReportFilter filter, Granularity granularity, String format,
                             String section, LocalDateTime issuedAt) throws AccessDeniedException, BusinessException {
        exigirAutoridad(actor);
        ReportExporter exporter = exporter(format);
        ReportSection list = section(section);
        ReportFilter applied = filter == null ? ReportFilter.none() : filter;
        Granularity grouping = granularity == null ? Granularity.MONTH : granularity;
        // Mismo resumen, y la misma validación del rango, que ve el tablero. La habilitación se
        // evalúa el día de la emisión
        ReportSummary summary = summary(actor, applied, grouping, issuedAt.toLocalDate());
        ReportDocument document = new ReportDocument(summary, applied, cargoTypeName(applied), companyName(applied),
                grouping, issuedAt, list);
        try {
            return new ReportFile(exporter.export(document), exporter.contentType(),
                    filePrefix(list) + issuedAt.toLocalDate() + "." + exporter.fileExtension());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ReportSection section(String section) {
        if (section == null || section.isBlank()) {
            return ReportSection.FULL;
        }
        return switch (section.trim().toLowerCase(Locale.ROOT)) {
            case "companies" -> ReportSection.COMPANIES;
            case "vehicles" -> ReportSection.VEHICLES;
            default -> ReportSection.FULL;
        };
    }

    private static String filePrefix(ReportSection section) {
        return switch (section) {
            case COMPANIES -> "empresas-habilitadas-";
            case VEHICLES -> "vehiculos-habilitados-";
            case FULL -> "indicadores-";
        };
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
        Long id = filter.vehicleCompanyId() != null ? filter.vehicleCompanyId() : filter.companyId();
        if (id == null) {
            return null;
        }
        Company company = catalog.findCompany(id);
        return company == null ? null : company.getName();
    }

    private void exigirEmpresa(Long companyId) throws BusinessException {
        if (companyId != null && catalog.findCompany(companyId) == null) {
            throw new BusinessException(EMPRESA_INEXISTENTE);
        }
    }

    private static void exigirAutoridad(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.AUTHORITY) {
            throw new AccessDeniedException(SOLO_AUTORIDAD);
        }
    }
}
