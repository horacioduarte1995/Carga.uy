package uy.carga.business.detection;

import java.util.Objects;

/**
 * Lo que el central sabe del vehículo en el momento del hecho. Lo arma quien llama al motor:
 * así las reglas no consultan la base y se prueban sin el servidor.
 *
 * hasActiveWaybill dice si el vehículo tenía un viaje asignado y en curso cuando ocurrió el
 * hecho. route es el recorrido de ese viaje visto desde una posición; vacío si el hecho no es
 * una posición o si la Guía no tiene origen y destino del catálogo.
 */
public record DetectionContext(VehicleSnapshot vehicle, boolean hasActiveWaybill, Thresholds thresholds,
                               RouteDetour route) {

    public DetectionContext {
        Objects.requireNonNull(vehicle, "vehicle");
        Objects.requireNonNull(thresholds, "thresholds");
    }

    public DetectionContext(VehicleSnapshot vehicle, boolean hasActiveWaybill, Thresholds thresholds) {
        this(vehicle, hasActiveWaybill, thresholds, null);
    }

    /**
     * El viaje de la Guía y dos distancias que mide la base (PostGIS): directo del origen al
     * destino, y pasando por la posición.
     */
    public record RouteDetour(long waybillId, String origin, String destination, double directMeters,
                              double viaPositionMeters) {

        /** Cuánto más largo es el viaje si pasa por la posición, en porcentaje. */
        public double percent() {
            return (viaPositionMeters / directMeters - 1) * 100;
        }
    }

    /** Umbrales que el administrador cambia sin redesplegar (AC025). */
    public record Thresholds(double excessWeightTolerancePercent, double routeDeviationTolerancePercent) {

        public Thresholds {
            if (excessWeightTolerancePercent < 0) {
                throw new IllegalArgumentException("La tolerancia de exceso de carga no puede ser negativa.");
            }
            if (routeDeviationTolerancePercent < 0) {
                throw new IllegalArgumentException("La tolerancia de desvío de ruta no puede ser negativa.");
            }
        }

        // Con la tolerancia de desvío por defecto
        public Thresholds(double excessWeightTolerancePercent) {
            this(excessWeightTolerancePercent, DetectionThresholds.DEFAULT_ROUTE_PERCENT);
        }
    }
}
