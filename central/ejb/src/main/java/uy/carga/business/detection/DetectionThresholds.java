package uy.carga.business.detection;

import uy.carga.domain.InspectionParameter;

/**
 * Tolerancias de exceso de carga y de desvío de ruta (CUC-02, AC025). Las cambia el
 * administrador desde el backoffice (RF-14) y se leen de la base en cada hecho: un cambio vale
 * desde el hecho siguiente, sin reiniciar ni redesplegar. Sin fila de parámetros, 5 % y 500 m.
 */
public final class DetectionThresholds {

    static final double DEFAULT_PERCENT = InspectionParameter.DEFAULT_EXCESS_WEIGHT_TOLERANCE_PERCENT;
    static final double DEFAULT_ROUTE_METERS = InspectionParameter.DEFAULT_ROUTE_DEVIATION_TOLERANCE_METERS;

    private DetectionThresholds() {
    }

    public static DetectionContext.Thresholds of(InspectionParameter parameter) {
        if (parameter == null) {
            return defaults();
        }
        return new DetectionContext.Thresholds(parameter.getExcessWeightTolerancePercent(),
                parameter.getRouteDeviationToleranceMeters());
    }

    public static DetectionContext.Thresholds defaults() {
        return new DetectionContext.Thresholds(DEFAULT_PERCENT, DEFAULT_ROUTE_METERS);
    }
}
