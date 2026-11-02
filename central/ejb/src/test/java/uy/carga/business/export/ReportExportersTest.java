package uy.carga.business.export;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import uy.carga.business.dto.ReportDocument;

/** Los dos formatos leen el mismo reporte: cada dato del tablero está en el CSV y en el PDF. */
class ReportExportersTest {

    @Test
    void bothFormatsShowTheSameFiguresAndTheSameNote() throws IOException {
        ReportDocument document = ReportFixtures.unfiltered();
        String csv = new String(new CsvExporter().export(document), StandardCharsets.UTF_8);
        String pdf = pdfText(new PdfExporter().export(document));

        List<String> shared = List.of(
                ReportLabels.TITLE, "02/11/2026 15:30", "Empresas habilitadas", "Vehículos habilitados",
                "Viajes finalizados por período", "05/10/2026", "14/10/2026",
                "Volumen transportado (viajes finalizados) por rubro", "Agropecuario", "85,5", "Forestal",
                "Con guía", "Sin guía asociada", "Total", "Exceso de carga", "Vehículo sin habilitación",
                "Viaje sin guía", "Desvío de ruta", "Detectadas", "Confirmadas", "Tasa de confirmadas",
                "60,00 %", "50,00 %", "55,56 %", ReportLabels.NO_WAYBILL_NOTE);
        for (String expected : shared) {
            assertTrue(csv.contains(expected), "CSV sin: " + expected);
            assertTrue(pdf.contains(expected), "PDF sin: " + expected);
        }
    }

    private static String pdfText(byte[] bytes) throws IOException {
        try (PdfReader reader = new PdfReader(bytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                text.append(extractor.getTextFromPage(page)).append(' ');
            }
            return text.toString().replaceAll("\\s+", " ");
        }
    }
}
