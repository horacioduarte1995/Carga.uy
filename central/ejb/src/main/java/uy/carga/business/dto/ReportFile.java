package uy.carga.business.dto;

/** El reporte exportado, listo para descargar. */
public record ReportFile(byte[] content, String contentType, String fileName) {
}
