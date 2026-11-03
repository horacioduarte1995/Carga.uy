package uy.carga.business.detection;

import org.junit.jupiter.api.Test;
import uy.carga.domain.InspectionParameter;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DetectionThresholdsTest {

    @Test
    void withoutParametersItUsesFivePercentAndFiveHundredMeters() {
        DetectionContext.Thresholds thresholds = DetectionThresholds.of(null);

        assertEquals(5, thresholds.excessWeightTolerancePercent());
        assertEquals(500, thresholds.routeDeviationToleranceMeters());
    }

    // Una fila creada antes de RF-14 toma los defaults de las columnas
    @Test
    void aNewParameterRowHasTheSameDefaults() {
        assertEquals(DetectionThresholds.defaults(), DetectionThresholds.of(new InspectionParameter()));
    }

    @Test
    void theAdministratorsValuesAreUsed() {
        InspectionParameter parameter = new InspectionParameter();
        parameter.setExcessWeightTolerancePercent(12.5);
        parameter.setRouteDeviationToleranceMeters(800);

        DetectionContext.Thresholds thresholds = DetectionThresholds.of(parameter);

        assertEquals(12.5, thresholds.excessWeightTolerancePercent());
        assertEquals(800, thresholds.routeDeviationToleranceMeters());
    }
}
