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
    // Montevideo a Paysandú son 337 km en línea recta
    private static final double DIRECT = 337_000;

    private final RouteDeviationRule rule = new RouteDeviationRule();

    @Test
    void aPositionFarFromTheRouteIsADeviation() {
        // Pasando por Rivera el viaje es 735 km: un 118 % más largo
        Detection detection = rule.evaluate(position(RIVERA), context(735_000, 20)).orElseThrow();

        assertEquals("ROUTE_DEVIATION", detection.rule());
        assertEquals("Vehículo STP 4521 con actividad el 26/10/2026 14:00 (posición p1, en -30.9053, -55.5508)"
                        + " fuera del recorrido de la Guía de Montevideo a Paysandú: pasar por ahí hace el viaje un"
                        + " 118% más largo que ir directo (337 km), y la tolerancia es 20%.",
                detection.summary());
    }

    @Test
    void aPositionOnTheRouteIsNotADeviation() {
        // Sobre la Ruta 3, cerca de Young: 1 % más largo
        assertTrue(rule.evaluate(position(new Coordinates(-33.119, -57.192)), context(340_370, 20)).isEmpty());
    }

    @Test
    void exactlyTheToleranceIsNotADeviation() {
        assertTrue(rule.evaluate(position(RIVERA), context(DIRECT * 1.2, 20)).isEmpty());
    }

    @Test
    void theToleranceComesFromTheThresholds() {
        // Un 19 % más largo: pasa con 20 y no con 10
        assertTrue(rule.evaluate(position(RIVERA), context(DIRECT * 1.19, 20)).isEmpty());
        assertTrue(rule.evaluate(position(RIVERA), context(DIRECT * 1.19, 10)).isPresent());
    }

    @Test
    void oneCasePerTrip() {
        Detection detection = rule.evaluate(position(RIVERA), context(735_000, 20)).orElseThrow();

        assertEquals("ROUTE_DEVIATION|waybill-7", detection.key().value());
    }

    @Test
    void withoutARouteThereIsNothingToCompare() {
        assertTrue(rule.evaluate(position(RIVERA),
                new DetectionContext(TRUCK, true, new DetectionContext.Thresholds(5, 20))).isEmpty());
    }

    @Test
    void sameOriginAndDestinationIsNotEvaluated() {
        DetectionContext.RouteDetour roundTrip = new DetectionContext.RouteDetour(7, "Montevideo", "Montevideo", 0, 2_000);

        assertTrue(rule.evaluate(position(RIVERA),
                new DetectionContext(TRUCK, true, new DetectionContext.Thresholds(5, 20), roundTrip)).isEmpty());
    }

    @Test
    void aWeighingIsNotAPosition() {
        Fact weighing = new Fact.Weighing("w1", PLATE, OCT_26_AFTERNOON, "Peaje Mercedes", 30_000);

        assertTrue(rule.evaluate(weighing, context(735_000, 20)).isEmpty());
    }

    @Test
    void aPositionWithoutCoordinatesIsNotEvaluated() {
        assertTrue(rule.evaluate(new Fact.Position("p1", PLATE, OCT_26_AFTERNOON), context(735_000, 20)).isEmpty());
    }

    private static Fact.Position position(Coordinates coordinates) {
        return new Fact.Position("p1", PLATE, OCT_26_AFTERNOON, coordinates);
    }

    private static DetectionContext context(double viaPositionMeters, double tolerancePercent) {
        DetectionContext.RouteDetour route =
                new DetectionContext.RouteDetour(7, "Montevideo", "Paysandú", DIRECT, viaPositionMeters);
        return new DetectionContext(TRUCK, true, new DetectionContext.Thresholds(5, tolerancePercent), route);
    }
}
