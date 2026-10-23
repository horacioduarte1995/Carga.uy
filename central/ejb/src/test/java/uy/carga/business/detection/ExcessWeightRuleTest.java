package uy.carga.business.detection;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExcessWeightRuleTest {

    private static final String PLATE = "SBA1234";
    // 15/10/2026 a las 14:00 en Uruguay (UTC-3)
    private static final Instant OCT_15_AFTERNOON = Instant.parse("2026-10-15T17:00:00Z");
    private static final LocalDate VALID = LocalDate.of(2027, 1, 1);
    // Peso 15.000 + capacidad 25.000 = 40.000 kg declarados; con 5%, el límite es 42.000 kg
    private static final VehicleSnapshot TRUCK = new VehicleSnapshot(PLATE, VALID, VALID, 15000.0, 25000.0);

    private final ExcessWeightRule rule = new ExcessWeightRule();

    @Test
    void overTheLimitIsAViolation() {
        Detection detection = rule.evaluate(weighing("w1", 46500), context(TRUCK, 5)).orElseThrow();

        assertEquals("EXCESS_WEIGHT", detection.rule());
        assertEquals("Vehículo SBA1234 pesó 46.500 kg el 15/10/2026 14:00 (pesaje w1 en Peaje Santa Lucía). "
                + "Declarado: 40.000 kg (peso 15.000 kg + capacidad 25.000 kg); con 5% de tolerancia el límite "
                + "es 42.000 kg. Exceso sobre lo declarado: 6.500 kg.", detection.summary());
    }

    @Test
    void withinToleranceIsNotAViolation() {
        assertTrue(rule.evaluate(weighing("w1", 41000), context(TRUCK, 5)).isEmpty());
    }

    @Test
    void exactlyAtTheLimitIsNotAViolation() {
        assertTrue(rule.evaluate(weighing("w1", 42000), context(TRUCK, 5)).isEmpty());
    }

    @Test
    void decimalToleranceIsShownTheUruguayanWay() {
        Detection detection = rule.evaluate(weighing("w1", 41500), context(TRUCK, 2.5)).orElseThrow();

        assertTrue(detection.summary().contains("con 2,5% de tolerancia el límite es 41.000 kg"), detection.summary());
    }

    @Test
    void withoutDeclaredWeightTheRuleIsNotEvaluated() {
        VehicleSnapshot undeclared = new VehicleSnapshot(PLATE, VALID, VALID, null, 25000.0);

        assertTrue(rule.evaluate(weighing("w1", 90000), context(undeclared, 5)).isEmpty());
    }

    @Test
    void onlyAppliesToWeighings() {
        Fact position = new Fact.Position("p1", PLATE, OCT_15_AFTERNOON);

        assertTrue(rule.evaluate(position, context(TRUCK, 5)).isEmpty());
    }

    @Test
    void oneCasePerWeighing() {
        DetectionKey first = rule.evaluate(weighing("w1", 46500), context(TRUCK, 5)).orElseThrow().key();
        DetectionKey again = rule.evaluate(weighing("w1", 46500), context(TRUCK, 5)).orElseThrow().key();
        DetectionKey other = rule.evaluate(weighing("w2", 46500), context(TRUCK, 5)).orElseThrow().key();

        assertEquals(first, again);
        assertNotEquals(first, other);
        assertEquals("EXCESS_WEIGHT|w1", first.value());
    }

    @Test
    void negativeToleranceIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new DetectionContext.Thresholds(-1));
    }

    private static Fact weighing(String id, double grossWeightKg) {
        return new Fact.Weighing(id, PLATE, OCT_15_AFTERNOON, "Peaje Santa Lucía", grossWeightKg);
    }

    private static DetectionContext context(VehicleSnapshot vehicle, double tolerancePercent) {
        return new DetectionContext(vehicle, true, new DetectionContext.Thresholds(tolerancePercent));
    }
}
