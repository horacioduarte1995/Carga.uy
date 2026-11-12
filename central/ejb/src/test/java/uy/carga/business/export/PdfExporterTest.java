package uy.carga.business.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportDocument;
import uy.carga.business.dto.ReportFilter;

/** El PDF se lee de vuelta con OpenPDF: un PDF mal armado no se puede abrir. */
class PdfExporterTest {

    private static final String NOTE = "Sin guía asociada: Con guía: se filtran por tipo de carga, departamento y "
            + "período. Sin guía asociada: solo por período; con filtro de carga o departamento, viaje sin guía queda "
            + "en 0 porque no tiene guía.";

    private final PdfExporter exporter = new PdfExporter();

    @Test
    void theResultIsAPdfThatCanBeReadBack() throws IOException {
        byte[] bytes = exporter.export(ReportFixtures.unfiltered());

        assertEquals("%PDF-", new String(bytes, 0, 5, StandardCharsets.ISO_8859_1));
        try (PdfReader reader = new PdfReader(bytes)) {
            assertTrue(reader.getNumberOfPages() >= 1);
        }
        assertEquals("pdf", exporter.fileExtension());
        assertEquals("application/pdf", exporter.contentType());
    }

    @Test
    void itHasTheTitleTheIssueDateAndTheFiltersWithAllWhenThereAreNone() throws IOException {
        String text = text(ReportFixtures.unfiltered());

        assertTrue(text.contains("Reporte de indicadores de fiscalización"), text);
        assertTrue(text.contains("Fecha de emisión: 02/11/2026 15:30"), text);
        assertTrue(text.contains("Filtros aplicados"), text);
        assertTrue(text.contains("Tipo de carga: Todos"), text);
        assertFalse(text.contains("Empresa: Todos"), text);
        assertTrue(text.contains("Departamento: Todos"), text);
        assertTrue(text.contains("Desde: Sin límite"), text);
        assertTrue(text.contains("Hasta: Sin límite"), text);
        assertTrue(text.contains("Agrupación de viajes: Día"), text);
    }

    @Test
    void theAppliedFiltersAreShown() throws IOException {
        ReportFilter filter = new ReportFilter(3L, "Paysandú", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

        String text = text(ReportFixtures.document(filter, "Granos", Granularity.WEEK, false, "Agropecuario"));

        assertTrue(text.contains("Tipo de carga: Granos"), text);
        assertTrue(text.contains("Departamento: Paysandú"), text);
        assertTrue(text.contains("Desde: 01/10/2026"), text);
        assertTrue(text.contains("Hasta: 31/10/2026"), text);
        assertTrue(text.contains("Agrupación de viajes: Semana"), text);
        assertTrue(text.contains("Semana del 05/10/2026"), text);
    }

    @Test
    void thereIsATablePerIndicatorWithTheFinishedTripsLabels() throws IOException {
        String text = text(ReportFixtures.unfiltered());

        assertTrue(text.contains("Habilitados a la fecha"), text);
        assertTrue(text.contains("Empresas habilitadas"), text);
        assertTrue(text.contains("Vehículos habilitados"), text);
        assertTrue(text.contains("Viajes finalizados por período"), text);
        assertTrue(text.contains("Volumen transportado (viajes finalizados) por rubro"), text);
        assertTrue(text.contains("Infracciones por tipo"), text);
        // Valores de las tablas, con coma decimal y en toneladas
        assertTrue(text.contains("05/10/2026"), text);
        assertTrue(text.contains("Agropecuario"), text);
        assertTrue(text.contains("85,5"), text);
        assertTrue(text.contains("Exceso de carga"), text);
        assertTrue(text.contains("Vehículo sin habilitación"), text);
    }

    @Test
    void infractionsShowTheTotalOnlyWhenItComesAndAlwaysTheNote() throws IOException {
        String withTotal = text(ReportFixtures.unfiltered());
        assertTrue(withTotal.contains("Con guía"), withTotal);
        assertTrue(withTotal.contains("Sin guía asociada"), withTotal);
        assertTrue(withTotal.contains("60,00 %"), withTotal);
        assertTrue(withTotal.contains("50,00 %"), withTotal);
        assertTrue(withTotal.contains("55,56 %"), withTotal);
        assertTrue(withTotal.contains(NOTE), withTotal);

        ReportFilter filter = new ReportFilter(3L, null, null, null);
        String withoutTotal = text(ReportFixtures.document(filter, "Granos", Granularity.DAY, false, "Agropecuario"));
        assertTrue(withoutTotal.contains("60,00 %"), withoutTotal);
        assertFalse(withoutTotal.contains("55,56 %"), withoutTotal);
        assertTrue(withoutTotal.contains(NOTE), withoutTotal);
    }

    @Test
    void anEmptyReportStillMakesAPdf() throws IOException {
        String text = text(ReportFixtures.withoutData());

        assertTrue(text.contains("No hay datos para los filtros seleccionados."), text);
        assertTrue(text.contains("Infracciones por tipo"), text);
    }

    // Texto de todas las páginas, con los espacios y saltos de línea juntos: una frase larga puede
    // partirse en dos renglones
    private String text(ReportDocument document) throws IOException {
        try (PdfReader reader = new PdfReader(exporter.export(document))) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                text.append(extractor.getTextFromPage(page)).append(' ');
            }
            return text.toString().replaceAll("\\s+", " ");
        }
    }
}
