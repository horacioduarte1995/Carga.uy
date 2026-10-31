package uy.carga.business.detection;

/**
 * Tolerancias de exceso de carga y de desvío de ruta (CUC-02, AC025). Se leen al arrancar de
 * {@code EXCESS_WEIGHT_TOLERANCE_PERCENT} y {@code ROUTE_DEVIATION_TOLERANCE_METERS}. Si no
 * están, quedan en 5 y 500.
 */
public final class DetectionThresholds {

    public static final String ENV = "EXCESS_WEIGHT_TOLERANCE_PERCENT";
    public static final String ROUTE_ENV = "ROUTE_DEVIATION_TOLERANCE_METERS";

    static final double DEFAULT_PERCENT = 5;
    // Metros desde la ruta prevista. 500 absorbe el error del GPS sin marcar un carril paralelo.
    static final double DEFAULT_ROUTE_METERS = 500;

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
                meters(routeDeviation));
    }

    private static double meters(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_ROUTE_METERS;
        }
        try {
            double meters = Double.parseDouble(value.trim());
            if (meters >= 0) {
                return meters;
            }
        } catch (NumberFormatException e) {
            // cae al error de abajo
        }
        throw new IllegalStateException(ROUTE_ENV + " must be a number of meters greater than or equal to 0, not '"
                + value + "'");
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
