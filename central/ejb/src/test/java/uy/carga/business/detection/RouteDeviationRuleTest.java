package uy.carga.business.detection;

import org.junit.jupiter.api.Test;
import uy.carga.domain.Coordinates;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteDeviationRuleTest {

    private static final String PLATE = "STP 4521";
    // 26/10/2026 a las 14:00 en Uruguay (UTC-3)
    private static final Instant OCT_26_AFTERNOON = Instant.parse("2026-10-26T17:00:00Z");
    private static final LocalDate VALID = LocalDate.of(2027, 1, 1);
    private static final VehicleSnapshot TRUCK = new VehicleSnapshot(PLATE, VALID, VALID, null, null);
    private static final Coordinates RIVERA = new Coordinates(-30.9053, -55.5508);

    private final RouteDeviationRule rule = new RouteDeviationRule();

    @Test
    void aPositionFarFromThePlannedRouteIsADeviation() {
        Detection detection = rule.evaluate(position(RIVERA), context(12_000, 500)).orElseThrow();

        assertEquals("ROUTE_DEVIATION", detection.rule());
        assertEquals("Vehículo STP 4521 con actividad el 26/10/2026 14:00 (posición p1, en -30.9053, -55.5508)"
                        + " a 12 km de la ruta prevista de la Guía de Montevideo a Paysandú. La tolerancia es 500 m.",
                detection.summary());
    }

    @Test
    void aPositionOnThePlannedRouteIsNotADeviation() {
        assertTrue(rule.evaluate(position(RIVERA), context(100, 500)).isEmpty());
    }

    @Test
    void exactlyTheToleranceIsNotADeviation() {
        assertTrue(rule.evaluate(position(RIVERA), context(500, 500)).isEmpty());
    }

    @Test
    void theToleranceComesFromTheThresholds() {
        assertTrue(rule.evaluate(position(RIVERA), context(800, 1000)).isEmpty());
        assertTrue(rule.evaluate(position(RIVERA), context(800, 500)).isPresent());
    }

    @Test
    void oneCasePerTrip() {
        Detection detection = rule.evaluate(position(RIVERA), context(12_000, 500)).orElseThrow();

        assertEquals("ROUTE_DEVIATION|waybill-7", detection.key().value());
    }

    @Test
    void withoutAPlannedRouteThereIsNothingToCompare() {
        assertTrue(rule.evaluate(position(RIVERA),
                new DetectionContext(TRUCK, true, new DetectionContext.Thresholds(5, 500))).isEmpty());
    }

    @Test
    void aWeighingIsNotAPosition() {
        Fact weighing = new Fact.Weighing("w1", PLATE, OCT_26_AFTERNOON, "Peaje Mercedes", 30_000);

        assertTrue(rule.evaluate(weighing, context(12_000, 500)).isEmpty());
    }

    @Test
    void aPositionWithoutCoordinatesIsNotEvaluated() {
        assertTrue(rule.evaluate(new Fact.Position("p1", PLATE, OCT_26_AFTERNOON), context(12_000, 500)).isEmpty());
    }

    private static Fact.Position position(Coordinates coordinates) {
        return new Fact.Position("p1", PLATE, OCT_26_AFTERNOON, coordinates);
    }

    private static DetectionContext context(double distanceMeters, double toleranceMeters) {
        DetectionContext.RouteDetour route =
                new DetectionContext.RouteDetour(7, "Montevideo", "Paysandú", distanceMeters);
        return new DetectionContext(TRUCK, true, new DetectionContext.Thresholds(5, toleranceMeters), route);
    }
}
