package uy.carga.business.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Listado público (AC020). No hay empresa, matrícula ni chofer: solo rubro o tipo de carga,
 * y cada fila reúne al menos {@code threshold} empresas distintas. {@code published} es false
 * cuando el corte pedido no llega al umbral; en ese caso las listas van vacías, sin cantidades.
 */
public record PublicStatisticsView(
        int threshold,
        String industry,
        String cargoType,
        boolean published,
        List<Row> byIndustry,
        List<Row> byCargo,
        List<String> industries,
        List<String> cargoTypes) {

    public PublicStatisticsView(int threshold, String industry, String cargoType, boolean published,
                                List<Row> byIndustry, List<Row> byCargo) {
        this(threshold, industry, cargoType, published, byIndustry, byCargo, List.of(), List.of());
    }

    /** {@code companies} es la cantidad de empresas distintas, nunca su identidad. */
    public record Row(String label, long companies, long trips, BigDecimal volumeKg) {
    }
}
