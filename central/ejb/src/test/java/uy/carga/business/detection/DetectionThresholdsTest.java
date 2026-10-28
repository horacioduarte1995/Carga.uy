package uy.carga.business.detection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DetectionThresholdsTest {

    @Test
    void missingValueUsesFivePercent() {
        assertEquals(5, DetectionThresholds.parse(null).excessWeightTolerancePercent());
        assertEquals(5, DetectionThresholds.parse("  ").excessWeightTolerancePercent());
    }

    @Test
    void aConfiguredValueIsUsed() {
        assertEquals(0, DetectionThresholds.parse("0").excessWeightTolerancePercent());
        assertEquals(12.5, DetectionThresholds.parse(" 12.5 ").excessWeightTolerancePercent());
    }

    @Test
    void aNegativeOrGarbageValueDoesNotStart() {
        assertThrows(IllegalStateException.class, () -> DetectionThresholds.parse("-1"));
        assertThrows(IllegalStateException.class, () -> DetectionThresholds.parse("cinco"));
    }

    @Test
    void routeDeviationUsesTwentyPercentByDefault() {
        assertEquals(20, DetectionThresholds.parse(null, null).routeDeviationTolerancePercent());
        assertEquals(20, DetectionThresholds.parse(null, " ").routeDeviationTolerancePercent());
    }

    @Test
    void routeDeviationCanBeConfigured() {
        assertEquals(35, DetectionThresholds.parse(null, "35").routeDeviationTolerancePercent());
        assertThrows(IllegalStateException.class, () -> DetectionThresholds.parse(null, "-5"));
    }
}
