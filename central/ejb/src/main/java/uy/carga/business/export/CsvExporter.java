package uy.carga.business.export;

import java.nio.charset.StandardCharsets;
import java.util.List;
import uy.carga.business.dto.ReportDocument;
import uy.carga.business.export.ReportLabels.Table;

/**
 * Reporte de indicadores en CSV: un solo archivo con una sección por indicador, cada una con su
 * título, sus encabezados y una fila en blanco al final. UTF-8 con BOM para que Excel respete los
 * acentos, separador ";" (con coma decimal, Excel en español no usa la coma para separar) y saltos
 * de línea CRLF. Un campo con ";", comillas o saltos de línea va entre comillas, y las comillas
 * internas se duplican.
 */
public class CsvExporter implements ReportExporter {

    private static final char SEPARATOR = ';';
    private static final String NEW_LINE = "\r\n";
    private static final String BOM = "﻿";

    @Override
    public String contentType() {
        return "text/csv; charset=UTF-8";
    }

    @Override
    public String fileExtension() {
        return "csv";
    }

    @Override
    public byte[] export(ReportDocument document) {
        StringBuilder csv = new StringBuilder(BOM);
        line(csv, List.of(ReportLabels.TITLE));
        line(csv, List.of(ReportLabels.ISSUED, ReportLabels.issuedAt(document)));
        line(csv, List.of());
        line(csv, List.of(ReportLabels.FILTERS));
        for (List<String> filter : ReportLabels.filterRows(document)) {
            line(csv, filter);
        }
        line(csv, List.of());
        for (Table table : ReportLabels.tables(document)) {
            line(csv, List.of(table.title()));
            line(csv, table.headers());
            for (List<String> row : table.rows()) {
                line(csv, row);
            }
            if (table.note() != null) {
                line(csv, List.of(table.note()));
            }
            line(csv, List.of());
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void line(StringBuilder csv, List<String> fields) {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                csv.append(SEPARATOR);
            }
            csv.append(field(fields.get(i)));
        }
        csv.append(NEW_LINE);
    }

    static String field(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String safe = formulaGuard(value);
        if (safe.indexOf(SEPARATOR) < 0 && safe.indexOf('"') < 0 && safe.indexOf('\r') < 0 && safe.indexOf('\n') < 0) {
            return safe;
        }
        return '"' + safe.replace("\"", "\"\"") + '"';
    }

    // Excel interpreta como fórmula un texto que empieza con =, +, - o @: un apóstrofo lo deja como texto
    private static String formulaGuard(String value) {
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
