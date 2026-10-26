package uy.carga.business.detection;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoWaybillRuleTest {

    private static final String PLATE = "SBA1234";
    // 15/10/2026 a las 14:00 en Uruguay (UTC-3)
    private static final Instant OCT_15_AFTERNOON = Instant.parse("2026-10-15T17:00:00Z");
    private static final LocalDate VALID = LocalDate.of(2027, 1, 1);
    private static final VehicleSnapshot TRUCK = new VehicleSnapshot(PLATE, VALID, VALID, null, null);

    private final NoWaybillRule rule = new NoWaybillRule();

    @Test
    void positionWithoutActiveWaybillIsAViolation() {
        Detection detection = rule.evaluate(new Fact.Position("p1", PLATE, OCT_15_AFTERNOON), context(false))
                .orElseThrow();

        assertEquals("NO_WAYBILL", detection.rule());
        assertEquals("Vehículo SBA1234 con actividad el 15/10/2026 14:00 (posición p1) sin un viaje asignado y en curso.",
                detection.summary());
    }

    @Test
    void weighingWithoutActiveWaybillIsAViolation() {
        Fact weighing = new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Santa Lucía", 30000);

        Detection detection = rule.evaluate(weighing, context(false)).orElseThrow();

        assertTrue(detection.summary().contains("(pesaje w1 en Peaje Santa Lucía)"), detection.summary());
    }

    @Test
    void activeWaybillIsNotAViolation() {
        assertTrue(rule.evaluate(new Fact.Position("p1", PLATE, OCT_15_AFTERNOON), context(true)).isEmpty());
    }

    @Test
    void oneCasePerVehiclePerDay() {
        Detection detection = rule.evaluate(new Fact.Position("p1", PLATE, OCT_15_AFTERNOON), context(false))
                .orElseThrow();

        assertEquals("NO_WAYBILL|SBA1234|2026-10-15", detection.key().value());
    }

    // Si un nodo manda la matrícula escrita distinto, el caso es el mismo
    @Test
    void theCaseUsesTheRegisteredPlate() {
        Detection detection = rule.evaluate(new Fact.Position("p1", "sba-1234", OCT_15_AFTERNOON), context(false))
                .orElseThrow();

        assertEquals("NO_WAYBILL|SBA1234|2026-10-15", detection.key().value());
        assertTrue(detection.summary().startsWith("Vehículo SBA1234 "), detection.summary());
    }

    private static DetectionContext context(boolean hasActiveWaybill) {
        return new DetectionContext(TRUCK, hasActiveWaybill, new DetectionContext.Thresholds(0));
    }
}
