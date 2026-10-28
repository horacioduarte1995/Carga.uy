package uy.carga.business.detection;

/**
 * Tolerancias de exceso de carga y de desvío de ruta (CUC-02, AC025). Se leen al arrancar de
 * {@code EXCESS_WEIGHT_TOLERANCE_PERCENT} y {@code ROUTE_DEVIATION_TOLERANCE_PERCENT}. Si no
 * están, quedan en 5 y 20.
 */
public final class DetectionThresholds {

    public static final String ENV = "EXCESS_WEIGHT_TOLERANCE_PERCENT";
    public static final String ROUTE_ENV = "ROUTE_DEVIATION_TOLERANCE_PERCENT";

    static final double DEFAULT_PERCENT = 5;
    // Ver RouteDeviationRule: deja pasar rutas alternativas razonables
    static final double DEFAULT_ROUTE_PERCENT = 20;

    private DetectionThresholds() {
    }

    public static DetectionContext.Thresholds fromEnvironment() {
        return parse(System.getenv(ENV), System.getenv(ROUTE_ENV));
    }

    static DetectionContext.Thresholds parse(String value) {
        return parse(value, null);
    }

    static DetectionContext.Thresholds parse(String excessWeight, String routeDeviation) {
        return new DetectionContext.Thresholds(percent(ENV, excessWeight, DEFAULT_PERCENT),
                percent(ROUTE_ENV, routeDeviation, DEFAULT_ROUTE_PERCENT));
    }

    private static double percent(String name, String value, double defaultPercent) {
        if (value == null || value.isBlank()) {
            return defaultPercent;
        }
        try {
            double percent = Double.parseDouble(value.trim());
            if (percent >= 0) {
                return percent;
            }
        } catch (NumberFormatException e) {
            // cae al error de abajo
        }
        throw new IllegalStateException(name + " must be a percentage greater than or equal to 0, not '" + value + "'");
    }
}
