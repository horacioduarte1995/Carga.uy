package uy.carga.business.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportDocument;
import uy.carga.business.dto.ReportFilter;

class CsvExporterTest {

    private static final String NOTE = "Sin guía asociada: Viaje sin guía no tiene guía, así que no tiene "
            + "tipo de carga ni departamento. Con esos filtros esa fila queda en 0; el período y la empresa sí la acotan.";

    private final CsvExporter exporter = new CsvExporter();

    @Test
    void theFileIsUtf8WithBomAndSaysSo() throws Exception {
        byte[] bytes = exporter.export(ReportFixtures.unfiltered());

        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        // Los acentos sobreviven: es UTF-8 y no otra codificación
        assertTrue(new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8).contains("Fecha de emisión"));
        assertEquals("csv", exporter.fileExtension());
        assertEquals("text/csv; charset=UTF-8", exporter.contentType());
    }

    @Test
    void linesEndWithCrlfAndNoLoneLineFeedsRemain() {
        String text = text(ReportFixtures.unfiltered());

        assertFalse(text.replace("\r\n", "").contains("\n"));
        assertTrue(text.endsWith("\r\n"));
    }

    @Test
    void theHeaderHasTheIssueDateAndTheFiltersWithAllWhenThereAreNone() {
        List<String> lines = lines(ReportFixtures.unfiltered());

        assertEquals(List.of("Reporte de indicadores de fiscalización", "Fecha de emisión;02/11/2026 15:30", "",
                "Filtros aplicados", "Tipo de carga;Todos", "Empresa;Todos", "Departamento;Todos", "Desde;Sin límite",
                "Hasta;Sin límite", "Agrupación de viajes;Día", ""), lines.subList(0, 11));
    }

    @Test
    void theAppliedFiltersAreWrittenWithTheNameOfTheCargoType() {
        ReportFilter filter = new ReportFilter(3L, "Montevideo", java.time.LocalDate.of(2026, 10, 1),
                java.time.LocalDate.of(2026, 10, 31));

        List<String> lines = lines(ReportFixtures.document(filter, "Granos", Granularity.MONTH, false, "Agropecuario"));

        assertTrue(lines.contains("Tipo de carga;Granos"));
        assertTrue(lines.contains("Empresa;Todos"));
        assertTrue(lines.contains("Departamento;Montevideo"));
        assertTrue(lines.contains("Desde;01/10/2026"));
        assertTrue(lines.contains("Hasta;31/10/2026"));
        assertTrue(lines.contains("Agrupación de viajes;Mes"));
        assertTrue(lines.contains("octubre 2026;2"), lines.toString());
    }

    @Test
    void aCargoTypeWithoutNameSaysWhichOneWasFiltered() {
        ReportFilter filter = new ReportFilter(99L, null, null, null);

        List<String> lines = lines(ReportFixtures.document(filter, null, Granularity.DAY, false, "Agropecuario"));

        assertTrue(lines.contains("Tipo de carga;Tipo de carga N°99"));
    }

    @Test
    void eachIndicatorIsASectionWithTitleAndHeaders() {
        List<String> lines = lines(ReportFixtures.unfiltered());

        assertEquals(List.of("Habilitados a la fecha (no dependen de los filtros)", "Indicador;Total",
                "Empresas habilitadas;2", "Vehículos habilitados;3", ""), section(lines, "Habilitados"));
        assertEquals(List.of("Viajes finalizados por período", "Período;Viajes finalizados", "05/10/2026;2",
                "14/10/2026;1", ""), section(lines, "Viajes finalizados"));
        // Kilos del central, toneladas en el reporte y con coma decimal
        assertEquals(List.of("Volumen transportado (viajes finalizados) por rubro",
                "Rubro;Volumen transportado (t)", "Agropecuario;85,5", "Forestal;70", ""),
                section(lines, "Volumen transportado"));
    }

    @Test
    void infractionsHaveWithAndWithoutWaybillAndTheTotalWhenItComes() {
        List<String> lines = lines(ReportFixtures.unfiltered());

        assertEquals(List.of("Infracciones por tipo", "Tipo;Con guía;Sin guía asociada;Total",
                "Exceso de carga;2;0;2", "Vehículo sin habilitación;0;2;2", "Viaje sin guía;0;2;2",
                "Desvío de ruta;3;0;3", "Detectadas;5;4;9", "Confirmadas;3;2;5",
                "Tasa de confirmadas;60,00 %;50,00 %;55,56 %",
                // La nota lleva ";" y por eso va entre comillas
                "\"" + NOTE + "\"", ""), section(lines, "Infracciones"));
    }

    @Test
    void withoutATotalTheTotalColumnIsLeftOut() {
        ReportFilter filter = new ReportFilter(3L, null, null, null);

        List<String> lines = section(lines(ReportFixtures.document(filter, "Granos", Granularity.DAY, false,
                "Agropecuario")), "Infracciones");

        assertEquals("Tipo;Con guía;Sin guía asociada", lines.get(1));
        assertEquals("Exceso de carga;2;0", lines.get(2));
        assertEquals("Detectadas;5;4", lines.get(6));
        assertEquals("Tasa de confirmadas;60,00 %;50,00 %", lines.get(8));
        assertTrue(lines.contains("\"" + NOTE + "\""));
    }

    @Test
    void anIndicatorWithoutDataSaysSo() {
        List<String> lines = lines(ReportFixtures.withoutData());

        assertEquals(List.of("Viajes finalizados por período", "Período;Viajes finalizados",
                "Sin datos para los filtros elegidos.;", ""), section(lines, "Viajes finalizados"));
        assertEquals("Sin datos para los filtros elegidos.;", section(lines, "Volumen transportado").get(2));
    }

    @Test
    void aFieldWithSeparatorQuotesOrLineBreaksIsQuotedAndTheQuotesAreDoubled() {
        assertEquals("simple", CsvExporter.field("simple"));
        assertEquals("", CsvExporter.field(null));
        assertEquals("\"a;b\"", CsvExporter.field("a;b"));
        assertEquals("\"dijo \"\"hola\"\"\"", CsvExporter.field("dijo \"hola\""));
        assertEquals("\"línea 1\nlínea 2\"", CsvExporter.field("línea 1\nlínea 2"));
        assertEquals("\"línea 1\r\nlínea 2\"", CsvExporter.field("línea 1\r\nlínea 2"));
        // La coma no separa: el separador es ";"
        assertEquals("85,5", CsvExporter.field("85,5"));
    }

    @Test
    void aTextThatStartsLikeAFormulaIsKeptAsText() {
        assertEquals("'=SUM(A1:A9)", CsvExporter.field("=SUM(A1:A9)"));
        assertEquals("'+1", CsvExporter.field("+1"));
        assertEquals("'-1", CsvExporter.field("-1"));
        assertEquals("'@usuario", CsvExporter.field("@usuario"));
        assertEquals("\"'=1;2\"", CsvExporter.field("=1;2"));
        // Un texto normal, o con el signo en el medio, no se toca
        assertEquals("Exceso - carga", CsvExporter.field("Exceso - carga"));
    }

    @Test
    void aCatalogNameWithSpecialCharactersStaysInOneCell() {
        ReportDocument document = ReportFixtures.document(ReportFilter.none(), null, Granularity.DAY, true,
                "Carga \"especial\"; con\nsalto");

        String text = text(document);

        assertTrue(text.contains("\"Carga \"\"especial\"\"; con\nsalto\";85,5\r\n"), text);
    }

    private String text(ReportDocument document) {
        byte[] bytes = exporter.export(document);
        return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
    }

    private List<String> lines(ReportDocument document) {
        return Arrays.asList(text(document).split("\r\n", -1));
    }

    // Desde el título que empieza con prefix hasta la fila en blanco que cierra la sección, inclusive
    private static List<String> section(List<String> lines, String prefix) {
        int start = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                start = i;
                break;
            }
        }
        assertTrue(start >= 0, "no hay sección " + prefix);
        int end = start;
        while (!lines.get(end).isEmpty()) {
            end++;
        }
        return lines.subList(start, end + 1);
    }
}
