package uy.carga.business.detection;

import java.util.Objects;

/**
 * Lo que el central sabe del vehículo en el momento del hecho. Lo arma quien llama al motor:
 * así las reglas no consultan la base y se prueban sin el servidor.
 *
 * hasActiveWaybill dice si el vehículo tenía un viaje asignado y en curso cuando ocurrió el
 * hecho. route es la distancia de una posición a la ruta prevista; vacío si el hecho no es una
 * posición o si la Guía todavía no tiene esa ruta.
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

    /** Distancia en metros de la posición a la ruta prevista de la Guía, medida por PostGIS. */
    public record RouteDetour(long waybillId, String origin, String destination, double distanceMeters) {
    }

    /** Umbrales que el administrador cambia sin redesplegar (AC025). */
    public record Thresholds(double excessWeightTolerancePercent, double routeDeviationToleranceMeters) {

        public Thresholds {
            if (excessWeightTolerancePercent < 0) {
                throw new IllegalArgumentException("La tolerancia de exceso de carga no puede ser negativa.");
            }
            if (routeDeviationToleranceMeters < 0) {
                throw new IllegalArgumentException("La tolerancia de desvío de ruta no puede ser negativa.");
            }
        }

        // Con la tolerancia de desvío por defecto
        public Thresholds(double excessWeightTolerancePercent) {
            this(excessWeightTolerancePercent, DetectionThresholds.DEFAULT_ROUTE_METERS);
        }
    }
}
