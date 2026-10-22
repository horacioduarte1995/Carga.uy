package uy.carga.business.detection;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnauthorizedVehicleRuleTest {

    private static final String PLATE = "SBA1234";
    // 15/10/2026 a las 14:00 en Uruguay (UTC-3)
    private static final Instant OCT_15_AFTERNOON = Instant.parse("2026-10-15T17:00:00Z");
    private static final LocalDate VALID = LocalDate.of(2027, 1, 1);

    private final UnauthorizedVehicleRule rule = new UnauthorizedVehicleRule();

    @Test
    void expiredItvIsAViolation() {
        Detection detection = rule.evaluate(position("p1", OCT_15_AFTERNOON), context(VALID, LocalDate.of(2026, 9, 30)))
                .orElseThrow();

        assertEquals("UNAUTHORIZED_VEHICLE", detection.rule());
        assertEquals("Vehículo SBA1234 con actividad el 15/10/2026 14:00 (posición p1): ITV vencida el 30/09/2026.",
                detection.summary());
    }

    @Test
    void expiredPncIsAViolation() {
        Detection detection = rule.evaluate(position("p1", OCT_15_AFTERNOON), context(LocalDate.of(2026, 10, 1), VALID))
                .orElseThrow();

        assertTrue(detection.summary().endsWith(": PNC vencido el 01/10/2026."), detection.summary());
    }

    @Test
    void bothValidIsNotAViolation() {
        assertTrue(rule.evaluate(position("p1", OCT_15_AFTERNOON), context(VALID, VALID)).isEmpty());
    }

    @Test
    void expiryDayIsStillValid() {
        LocalDate oct15 = LocalDate.of(2026, 10, 15);

        assertTrue(rule.evaluate(position("p1", OCT_15_AFTERNOON), context(oct15, oct15)).isEmpty());
    }

    @Test
    void missingDocumentCountsAsExpired() {
        Detection detection = rule.evaluate(position("p1", OCT_15_AFTERNOON), context(null, LocalDate.of(2026, 9, 30)))
                .orElseThrow();

        assertTrue(detection.summary().endsWith(": PNC sin registrar y ITV vencida el 30/09/2026."), detection.summary());
    }

    @Test
    void activityDateUsesUruguayTime() {
        // 02:30 del 16/10 en UTC son las 23:30 del 15/10 en Uruguay: la ITV que vence el 15
        // todavía es válida. Con la fecha en UTC, la regla abriría un caso equivocado.
        Instant lateOnOct15 = Instant.parse("2026-10-16T02:30:00Z");

        assertTrue(rule.evaluate(position("p1", lateOnOct15), context(VALID, LocalDate.of(2026, 10, 15))).isEmpty());
    }

    @Test
    void appliesToWeighingsToo() {
        Fact weighing = new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Santa Lucía", 30000);

        Detection detection = rule.evaluate(weighing, context(VALID, LocalDate.of(2026, 9, 30))).orElseThrow();

        assertTrue(detection.summary().contains("(pesaje w1 en Peaje Santa Lucía)"), detection.summary());
    }

    @Test
    void oneCasePerVehiclePerDay() {
        DetectionContext expiredItv = context(VALID, LocalDate.of(2026, 9, 30));
        DetectionKey morning = key(position("a", Instant.parse("2026-10-15T11:00:00Z")), expiredItv);
        DetectionKey night = key(position("b", Instant.parse("2026-10-16T02:30:00Z")), expiredItv);
        DetectionKey nextDay = key(position("c", Instant.parse("2026-10-16T11:00:00Z")), expiredItv);

        assertEquals(morning, night);
        assertNotEquals(morning, nextDay);
        assertEquals("UNAUTHORIZED_VEHICLE|SBA1234|2026-10-15", morning.value());
    }

    private DetectionKey key(Fact fact, DetectionContext context) {
        return rule.evaluate(fact, context).map(Detection::key).orElseThrow();
    }

    private static Fact position(String id, Instant measuredAt) {
        return new Fact.Position(id, PLATE, measuredAt);
    }

    private static DetectionContext context(LocalDate pncValidUntil, LocalDate itvValidUntil) {
        VehicleSnapshot vehicle = new VehicleSnapshot(PLATE, pncValidUntil, itvValidUntil, null, null);
        return new DetectionContext(vehicle, true, new DetectionContext.Thresholds(0));
    }
}
