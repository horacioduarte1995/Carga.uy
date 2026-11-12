package uy.carga.business;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Estado de un PNC o una ITV (RF-08): mismo criterio que la regla de vehículo sin habilitación.
 */
class PermitStatusTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 9);

    @Test
    void withoutADateItIsMissing() {
        assertEquals(PermitStatus.MISSING, PermitStatus.of(null, TODAY));
    }

    @Test
    void yesterdayItExpired() {
        assertEquals(PermitStatus.EXPIRED, PermitStatus.of(TODAY.minusDays(1), TODAY));
    }

    @Test
    void theDayItExpiresItIsStillValidButExpiring() {
        assertEquals(PermitStatus.EXPIRING, PermitStatus.of(TODAY, TODAY));
    }

    @Test
    void withinThirtyDaysItIsExpiring() {
        assertEquals(PermitStatus.EXPIRING, PermitStatus.of(TODAY.plusDays(30), TODAY));
    }

    @Test
    void afterThirtyDaysItIsValid() {
        assertEquals(PermitStatus.VALID, PermitStatus.of(TODAY.plusDays(31), TODAY));
    }
}
