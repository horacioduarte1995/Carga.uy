package uy.carga.business.detection;

import org.junit.jupiter.api.Test;
import uy.carga.business.detection.Evidence.Document;
import uy.carga.business.detection.Evidence.ExpiredDocument;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnauthorizedVehicleRuleTest {

    private static final String EVENT_ID = "3f2a9c1e-7b4d-4e8a-9f10-2c6d5e8b1a47";
    private static final String PLATE = "SBA1234";
    // 15/10/2026 a las 14:00 en Uruguay (UTC-3)
    private static final Instant OCT_15_AFTERNOON = Instant.parse("2026-10-15T17:00:00Z");
    private static final LocalDate VALID = LocalDate.of(2027, 1, 1);

    private final UnauthorizedVehicleRule rule = new UnauthorizedVehicleRule();

    @Test
    void expiredItvIsAViolation() {
        LocalDate itv = LocalDate.of(2026, 9, 30);

        Evidence evidence = rule.evaluate(EVENT_ID, PLATE, OCT_15_AFTERNOON, VALID, itv).orElseThrow();

        assertEquals(List.of(new ExpiredDocument(Document.ITV, itv)), evidence.expiredDocuments());
        assertEquals(LocalDate.of(2026, 10, 15), evidence.activityDate());
    }

    @Test
    void expiredPncIsAViolation() {
        LocalDate pnc = LocalDate.of(2026, 10, 1);

        Evidence evidence = rule.evaluate(EVENT_ID, PLATE, OCT_15_AFTERNOON, pnc, VALID).orElseThrow();

        assertEquals(List.of(new ExpiredDocument(Document.PNC, pnc)), evidence.expiredDocuments());
    }

    @Test
    void bothValidIsNotAViolation() {
        assertTrue(rule.evaluate(EVENT_ID, PLATE, OCT_15_AFTERNOON, VALID, VALID).isEmpty());
    }

    @Test
    void expiryDayIsStillValid() {
        LocalDate oct15 = LocalDate.of(2026, 10, 15);

        assertTrue(rule.evaluate(EVENT_ID, PLATE, OCT_15_AFTERNOON, oct15, oct15).isEmpty());
    }

    @Test
    void missingDocumentCountsAsExpired() {
        Evidence evidence = rule.evaluate(EVENT_ID, PLATE, OCT_15_AFTERNOON, null, VALID).orElseThrow();

        assertEquals(List.of(new ExpiredDocument(Document.PNC, null)), evidence.expiredDocuments());
    }

    @Test
    void activityDateUsesUruguayTime() {
        // 02:30 del 16/10 en UTC son las 23:30 del 15/10 en Uruguay: la ITV que vence el 15
        // todavía es válida. Con la fecha en UTC, la regla abriría un caso equivocado.
        Instant lateOnOct15 = Instant.parse("2026-10-16T02:30:00Z");
        LocalDate oct15 = LocalDate.of(2026, 10, 15);

        assertTrue(rule.evaluate(EVENT_ID, PLATE, lateOnOct15, VALID, oct15).isEmpty());
    }

    @Test
    void samePlateSameDayGivesSameKey() {
        LocalDate expired = LocalDate.of(2026, 9, 30);
        Evidence morning = rule.evaluate("a", PLATE, Instant.parse("2026-10-15T11:00:00Z"), VALID, expired).orElseThrow();
        Evidence night = rule.evaluate("b", PLATE, Instant.parse("2026-10-16T02:30:00Z"), VALID, expired).orElseThrow();
        Evidence nextDay = rule.evaluate("c", PLATE, Instant.parse("2026-10-16T11:00:00Z"), VALID, expired).orElseThrow();

        assertEquals(rule.detectionKey(morning), rule.detectionKey(night));
        assertNotEquals(rule.detectionKey(morning), rule.detectionKey(nextDay));
        assertEquals("UNAUTHORIZED_VEHICLE|SBA1234|2026-10-15", rule.detectionKey(morning).value());
    }

    @Test
    void summaryExplainsTheViolation() {
        Evidence evidence = rule.evaluate(EVENT_ID, PLATE, OCT_15_AFTERNOON, null, LocalDate.of(2026, 9, 30))
                .orElseThrow();

        assertEquals("Vehículo SBA1234 con actividad el 15/10/2026 (posición " + EVENT_ID
                + "): PNC sin registrar y ITV vencida el 30/09/2026.", evidence.summary());
    }
}
