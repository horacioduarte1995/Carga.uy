package uy.carga.business.export;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import uy.carga.business.dto.ReportDocument;
import uy.carga.business.export.ReportLabels.Table;

/**
 * Reporte de indicadores en PDF, con OpenPDF: título, fecha de emisión, filtros aplicados y una
 * tabla por indicador. Lee las mismas tablas que CsvExporter (ReportLabels), así que los dos
 * formatos muestran lo mismo que el tablero. Usa Helvetica, que trae todo PDF: cubre los acentos
 * y la ñ del español sin incrustar fuentes.
 */
public class PdfExporter implements ReportExporter {

    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
    private static final Font SECTION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
    private static final Font HEADER = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
    private static final Font TEXT = FontFactory.getFont(FontFactory.HELVETICA, 9);
    private static final Font NOTE = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8);

    private static final Color HEADER_BACKGROUND = new Color(0xE8, 0xEE, 0xF5);

    @Override
    public String contentType() {
        return "application/pdf";
    }

    @Override
    public String fileExtension() {
        return "pdf";
    }

    @Override
    public byte[] export(ReportDocument report) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document pdf = new Document(PageSize.A4, 36, 36, 36, 36);
        try {
            PdfWriter.getInstance(pdf, out);
            pdf.addTitle(ReportLabels.TITLE);
            pdf.open();
            pdf.add(new Paragraph(ReportLabels.TITLE, TITLE));
            Paragraph issued = new Paragraph(ReportLabels.ISSUED + ": " + ReportLabels.issuedAt(report), TEXT);
            issued.setSpacingAfter(8);
            pdf.add(issued);
            pdf.add(new Paragraph(ReportLabels.FILTERS, SECTION));
            for (List<String> filter : ReportLabels.filterRows(report)) {
                pdf.add(new Paragraph(filter.get(0) + ": " + filter.get(1), TEXT));
            }
            for (Table table : ReportLabels.tables(report)) {
                Paragraph title = new Paragraph(table.title(), SECTION);
                title.setSpacingBefore(14);
                title.setSpacingAfter(4);
                pdf.add(title);
                pdf.add(toPdf(table));
                if (table.note() != null) {
                    Paragraph note = new Paragraph(table.note(), NOTE);
                    note.setSpacingBefore(4);
                    pdf.add(note);
                }
            }
        } catch (DocumentException e) {
            throw new IOException("No se pudo armar el PDF del reporte.", e);
        } finally {
            // Cierra también si falló antes de abrir: el Document sin páginas lanza al cerrar
            if (pdf.isOpen()) {
                pdf.close();
            }
        }
        return out.toByteArray();
    }

    private static PdfPTable toPdf(Table table) {
        int columns = table.headers().size();
        PdfPTable pdf = new PdfPTable(columns);
        pdf.setWidthPercentage(100);
        pdf.setHeaderRows(1);
        for (String header : table.headers()) {
            PdfPCell cell = cell(header, HEADER);
            cell.setBackgroundColor(HEADER_BACKGROUND);
            pdf.addCell(cell);
        }
        for (List<String> row : table.rows()) {
            if (ReportLabels.NO_DATA.equals(row.get(0))) {
                PdfPCell message = cell(row.get(0), TEXT);
                message.setColspan(columns);
                pdf.addCell(message);
                continue;
            }
            for (int i = 0; i < row.size(); i++) {
                PdfPCell cell = cell(row.get(i), TEXT);
                // La primera columna es texto; el resto son cantidades
                cell.setHorizontalAlignment(i == 0 ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
                pdf.addCell(cell);
            }
        }
        return pdf;
    }

    private static PdfPCell cell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(4);
        return cell;
    }
}
