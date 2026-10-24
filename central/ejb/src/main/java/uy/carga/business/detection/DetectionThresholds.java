package uy.carga.business.detection;

/**
 * Tolerancia de exceso de carga (CUC-02, AC025). Se lee al arrancar de
 * {@code EXCESS_WEIGHT_TOLERANCE_PERCENT}. Si no está, queda en 5.
 */
public final class DetectionThresholds {

    public static final String ENV = "EXCESS_WEIGHT_TOLERANCE_PERCENT";

    static final double DEFAULT_PERCENT = 5;

    private DetectionThresholds() {
    }

    public static DetectionContext.Thresholds fromEnvironment() {
        return parse(System.getenv(ENV));
    }

    static DetectionContext.Thresholds parse(String value) {
        if (value == null || value.isBlank()) {
            return new DetectionContext.Thresholds(DEFAULT_PERCENT);
        }
        try {
            return new DetectionContext.Thresholds(Double.parseDouble(value.trim()));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(
                    ENV + " must be a percentage greater than or equal to 0, not '" + value + "'");
        }
    }
}
