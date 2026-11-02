package uy.carga.business.export;

import java.io.IOException;
import uy.carga.business.dto.ReportDocument;

/** Un formato de exportación del reporte de indicadores (RF-11). */
public interface ReportExporter {

    String contentType();

    /** Sin punto: "csv", "pdf". */
    String fileExtension();

    byte[] export(ReportDocument document) throws IOException;
}
