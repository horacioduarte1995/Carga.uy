package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.dto.PublicStatisticsView;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * k = 5 del juego de prueba: Agropecuario 6 y Forestal 5 se publican; Industrial 4 y
 * Comercial 2 no. Ganado en pie son 2 empresas y no puede recuperarse restando del rubro.
 */
class PublicAggregateTest {

    @Test
    void groupsUnderFiveCompaniesAreDroppedAndTheParentIgnoresThem() {
        List<PublicAggregate.Contribution> rows = seed();

        PublicStatisticsView view = PublicAggregate.of(rows, null, null);

        assertEquals(5, view.threshold());
        assertTrue(view.published());
        assertEquals(List.of("Agropecuario", "Forestal"), labels(view.byIndustry()));
        assertEquals(List.of(6L, 5L), companies(view.byIndustry()));
        // 6 empresas × 10 viajes de granos. Los 200 de ganado no entran.
        assertEquals(60L, view.byIndustry().get(0).trips());
        assertEquals(new BigDecimal("6000"), view.byIndustry().get(0).volumeKg());
        assertEquals(List.of("Granos", "Madera"), labels(view.byCargo()));
        assertEquals(60L, tripsOf(view.byCargo(), "Granos"));
        assertEquals(5L, tripsOf(view.byCargo(), "Madera"));
    }

    @Test
    void fiveCompaniesIsTheThreshold() {
        PublicStatisticsView forestal = PublicAggregate.of(seed(), "Forestal", null);

        assertTrue(forestal.published());
        assertEquals(List.of("Forestal"), labels(forestal.byIndustry()));
        assertEquals(5L, forestal.byIndustry().get(0).companies());
    }

    @Test
    void aCombinedCutBelowTheThresholdPublishesNothing() {
        PublicStatisticsView ganado = PublicAggregate.of(seed(), "Agropecuario", "Ganado en pie");
        PublicStatisticsView industrial = PublicAggregate.of(seed(), "Industrial", null);
        PublicStatisticsView comercial = PublicAggregate.of(seed(), null, "Carga general");

        assertFalse(ganado.published());
        assertTrue(ganado.byIndustry().isEmpty() && ganado.byCargo().isEmpty());
        assertFalse(industrial.published());
        assertFalse(comercial.published());
    }

    @Test
    void grainsPassBecauseSixCompaniesDeclareThem() {
        PublicStatisticsView granos = PublicAggregate.of(seed(), "Agropecuario", "Granos");

        assertTrue(granos.published());
        assertEquals(60L, granos.byCargo().get(0).trips());
        assertEquals(6L, granos.byCargo().get(0).companies());
    }

    private static long tripsOf(List<PublicStatisticsView.Row> rows, String label) {
        return rows.stream().filter(row -> row.label().equals(label)).findFirst().orElseThrow().trips();
    }

    private static List<String> labels(List<PublicStatisticsView.Row> rows) {
        return rows.stream().map(PublicStatisticsView.Row::label).toList();
    }

    private static List<Long> companies(List<PublicStatisticsView.Row> rows) {
        return rows.stream().map(PublicStatisticsView.Row::companies).toList();
    }

    /**
     * El mismo reparto que datos-prueba: 6 agropecuarias con granos, 2 de ellas también con
     * ganado, 5 forestales con madera, 4 industriales y 2 comerciales.
     */
    private static List<PublicAggregate.Contribution> seed() {
        List<PublicAggregate.Contribution> rows = new ArrayList<>();
        for (long company = 1; company <= 6; company++) {
            rows.add(trip("Agropecuario", "Granos", company, 10, "1000"));
        }
        rows.add(trip("Agropecuario", "Ganado en pie", 5, 100, "5000"));
        rows.add(trip("Agropecuario", "Ganado en pie", 6, 100, "5000"));
        for (long company = 7; company <= 11; company++) {
            rows.add(trip("Forestal", "Madera", company, 1, "100"));
        }
        rows.add(trip("Industrial", "Contenedor", 1, 4, "400"));
        rows.add(trip("Industrial", "Contenedor", 12, 4, "400"));
        rows.add(trip("Industrial", "Contenedor", 13, 4, "400"));
        rows.add(trip("Industrial", "Carga general", 14, 4, "400"));
        rows.add(trip("Comercial", "Carga general", 2, 3, "300"));
        rows.add(trip("Comercial", "Carga general", 3, 3, "300"));
        return rows;
    }

    private static PublicAggregate.Contribution trip(String industry, String cargo, long company, long trips,
                                                     String volume) {
        return new PublicAggregate.Contribution(industry, cargo, company, trips, new BigDecimal(volume));
    }
}
