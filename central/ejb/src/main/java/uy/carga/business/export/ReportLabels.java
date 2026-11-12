package uy.carga.business.export;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportDocument;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSection;
import uy.carga.business.dto.ReportSummary;
import uy.carga.business.dto.ReportSummary.InfractionBlock;
import uy.carga.business.dto.ReportSummary.Infractions;
import uy.carga.domain.ViolationType;

/**
 * Los textos y las tablas del reporte, en un solo lugar para que CsvExporter y PdfExporter muestren
 * lo mismo que el tablero (frontoffice/src/labels.ts y AuthorityHomeScreen.tsx). Los números salen
 * con coma decimal, como en es-UY, y las fechas como dd/MM/yyyy.
 */
final class ReportLabels {

    static final String TITLE = "Reporte de indicadores de fiscalización";
    static final String ISSUED = "Fecha de emisión";
    static final String FILTERS = "Filtros aplicados";
    static final String NO_DATA = "No hay datos para los filtros seleccionados.";
    static final String NO_WAYBILL_NOTE =
            "Con guía: se filtran por tipo de carga, departamento y período. Sin guía asociada: solo por período; con filtro de carga o departamento, viaje sin guía queda en 0 porque no tiene guía.";
    static final String NO_WAYBILL_NOTE_TITLE = "Sin guía asociada";

    private static final String ALL = "Todos";
    private static final String UNLIMITED = "Sin límite";

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final String[] MONTHS = {
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
    };

    private ReportLabels() {
    }

    /** Una tabla del reporte. note, si no es null, va debajo de la tabla. */
    record Table(String title, List<String> headers, List<List<String>> rows, String note) {
    }

    static String issuedAt(ReportDocument document) {
        return document.issuedAt().format(DATE_TIME);
    }

    /** Pares rótulo y valor de los filtros, con "Todos" o "Sin límite" cuando no hay. */
    static List<List<String>> filterRows(ReportDocument document) {
        if (document.section() == ReportSection.COMPANIES) {
            return List.of(List.of("Vigentes al", date(document.issuedAt().toLocalDate())));
        }
        if (document.section() == ReportSection.VEHICLES) {
            return List.of(List.of("Empresa", company(document)));
        }
        ReportFilter filter = document.filter();
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("Tipo de carga", cargoType(document)));
        if (filter.companyId() != null) {
            rows.add(List.of("Empresa", company(document)));
        }
        rows.add(List.of("Departamento", filter.department() == null ? ALL : filter.department()));
        rows.add(List.of("Desde", filter.from() == null ? UNLIMITED : date(filter.from())));
        rows.add(List.of("Hasta", filter.to() == null ? UNLIMITED : date(filter.to())));
        rows.add(List.of("Agrupación de viajes", granularity(document.granularity())));
        return rows;
    }

    // Si el nombre no se pudo resolver (el id no existe), el documento igual dice qué se filtró
    private static String cargoType(ReportDocument document) {
        Long id = document.filter().cargoTypeId();
        if (id == null) {
            return ALL;
        }
        return document.cargoTypeName() == null ? "Tipo de carga N°" + id : document.cargoTypeName();
    }

    private static String company(ReportDocument document) {
        if (document.companyName() != null) {
            return document.companyName();
        }
        Long id = document.filter().vehicleCompanyId() != null
                ? document.filter().vehicleCompanyId()
                : document.filter().companyId();
        if (id == null) {
            return ALL;
        }
        return "Empresa N°" + id;
    }

    static List<Table> tables(ReportDocument document) {
        ReportSummary summary = document.summary();
        if (document.section() == ReportSection.COMPANIES) {
            return List.of(enabledCompanies(summary));
        }
        if (document.section() == ReportSection.VEHICLES) {
            return List.of(enabledVehicles(summary));
        }
        List<Table> tables = new ArrayList<>();
        tables.add(new Table("Habilitados a la fecha (no dependen de los filtros)",
                List.of("Indicador", "Total"),
                List.of(List.of("Empresas habilitadas", String.valueOf(summary.enabled().companies())),
                        List.of("Vehículos habilitados", String.valueOf(summary.enabled().vehicles()))),
                null));
        tables.add(trips(summary, document.granularity()));
        tables.add(volume(summary));
        tables.add(infractions(summary.infractions()));
        return tables;
    }

    private static Table enabledCompanies(ReportSummary summary) {
        List<List<String>> rows = new ArrayList<>();
        for (ReportSummary.EnabledCompany company : summary.enabled().companyRows()) {
            rows.add(List.of(company.name()));
        }
        return new Table("Empresas habilitadas", List.of("Empresa"), orNoData(rows, 1), null);
    }

    private static Table enabledVehicles(ReportSummary summary) {
        List<List<String>> rows = new ArrayList<>();
        for (ReportSummary.EnabledVehicle vehicle : summary.enabled().vehicleRows()) {
            rows.add(List.of(vehicle.licensePlate(), vehicle.company(), date(vehicle.pncValidUntil()),
                    date(vehicle.itvValidUntil())));
        }
        return new Table("Vehículos habilitados",
                List.of("Matrícula", "Empresa", "PNC vigente hasta", "ITV vigente hasta"), orNoData(rows, 4), null);
    }

    private static Table trips(ReportSummary summary, Granularity granularity) {
        List<List<String>> rows = new ArrayList<>();
        for (ReportSummary.TripsInPeriod item : summary.trips()) {
            rows.add(List.of(period(item.period(), granularity), String.valueOf(item.trips())));
        }
        return new Table("Viajes finalizados por período", List.of("Período", "Viajes finalizados"),
                orNoData(rows, 2), null);
    }

    private static Table volume(ReportSummary summary) {
        List<List<String>> rows = new ArrayList<>();
        for (ReportSummary.IndustryVolume item : summary.volumeByIndustry()) {
            rows.add(List.of(item.industry(), tonnes(item.volume())));
        }
        return new Table("Volumen transportado (viajes finalizados) por rubro",
                List.of("Rubro", "Volumen transportado (t)"), orNoData(rows, 2), null);
    }

    // "Total" solo si el servicio lo mandó: con filtro de carga o ubicación no hay total
    private static Table infractions(Infractions infractions) {
        InfractionBlock withWaybill = infractions.withWaybill();
        InfractionBlock withoutWaybill = infractions.withoutWaybill();
        InfractionBlock total = infractions.total();

        List<String> headers = new ArrayList<>(List.of("Tipo", "Con guía", "Sin guía asociada"));
        if (total != null) {
            headers.add("Total");
        }
        List<List<String>> rows = new ArrayList<>();
        for (ViolationType type : ViolationType.values()) {
            List<String> row = new ArrayList<>(List.of(violationType(type),
                    String.valueOf(count(withWaybill, type)), String.valueOf(count(withoutWaybill, type))));
            if (total != null) {
                row.add(String.valueOf(count(total, type)));
            }
            rows.add(row);
        }
        rows.add(summaryRow("Detectadas", total, withWaybill, withoutWaybill, block -> String.valueOf(block.detected())));
        rows.add(summaryRow("Confirmadas", total, withWaybill, withoutWaybill,
                block -> String.valueOf(block.confirmed())));
        rows.add(summaryRow("Tasa de confirmadas", total, withWaybill, withoutWaybill,
                block -> percent(block.rate())));
        return new Table("Infracciones por tipo", headers, rows, NO_WAYBILL_NOTE_TITLE + ": " + NO_WAYBILL_NOTE);
    }

    private static List<String> summaryRow(String label, InfractionBlock total, InfractionBlock withWaybill,
                                           InfractionBlock withoutWaybill,
                                           Function<InfractionBlock, String> value) {
        List<String> row = new ArrayList<>(List.of(label, value.apply(withWaybill), value.apply(withoutWaybill)));
        if (total != null) {
            row.add(value.apply(total));
        }
        return row;
    }

    private static long count(InfractionBlock block, ViolationType type) {
        return block.byType().stream().filter(item -> item.type() == type).mapToLong(item -> item.count()).sum();
    }

    // Sin filas, la tabla dice que no hay datos, como el tablero
    private static List<List<String>> orNoData(List<List<String>> rows, int columns) {
        if (!rows.isEmpty()) {
            return rows;
        }
        List<String> row = new ArrayList<>();
        row.add(NO_DATA);
        while (row.size() < columns) {
            row.add("");
        }
        return List.of(row);
    }

    static String violationType(ViolationType type) {
        return switch (type) {
            case EXCESO_CARGA -> "Exceso de carga";
            case VEHICULO_SIN_HABILITACION -> "Vehículo sin habilitación";
            case VIAJE_SIN_GUIA -> "Viaje sin guía";
            case DESVIO_DE_RUTA -> "Desvío de ruta";
        };
    }

    static String granularity(Granularity granularity) {
        return switch (granularity) {
            case DAY -> "Día";
            case WEEK -> "Semana";
            case MONTH -> "Mes";
        };
    }

    /** period es el día, el lunes de la semana o el primer día del mes. */
    static String period(LocalDate period, Granularity granularity) {
        return switch (granularity) {
            case DAY -> date(period);
            case WEEK -> "Semana del " + date(period);
            case MONTH -> MONTHS[period.getMonthValue() - 1] + " " + period.getYear();
        };
    }

    static String date(LocalDate date) {
        return date.format(DATE);
    }

    /** El central guarda kilos: se muestra en toneladas, con un decimal y separador de miles. */
    static String tonnes(BigDecimal kilograms) {
        BigDecimal tonnes = kilograms.divide(BigDecimal.valueOf(1000), 1, RoundingMode.HALF_UP);
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-UY"));
        return new DecimalFormat("#,##0.0", symbols).format(tonnes);
    }

    /** La tasa va de 0 a 1: se muestra como porcentaje con dos decimales. */
    static String percent(BigDecimal rate) {
        return rate.movePointRight(2).setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " %";
    }
}
