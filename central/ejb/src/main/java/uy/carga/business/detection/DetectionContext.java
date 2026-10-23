package uy.carga.business.detection;

import java.util.Objects;

/**
 * Lo que el central sabe del vehículo en el momento del hecho. Lo arma quien llama al motor:
 * así las reglas no consultan la base y se prueban sin el servidor.
 *
 * hasActiveWaybill dice si el vehículo tenía un viaje asignado y en curso cuando ocurrió el
 * hecho.
 */
public record DetectionContext(VehicleSnapshot vehicle, boolean hasActiveWaybill, Thresholds thresholds) {

    public DetectionContext {
        Objects.requireNonNull(vehicle, "vehicle");
        Objects.requireNonNull(thresholds, "thresholds");
    }

    /**
     * Umbrales que el administrador cambia sin redesplegar (AC025). Hoy solo el de exceso de
     * carga; el de desvío de ruta llega con esa regla.
     */
    public record Thresholds(double excessWeightTolerancePercent) {

        public Thresholds {
            if (excessWeightTolerancePercent < 0) {
                throw new IllegalArgumentException("La tolerancia de exceso de carga no puede ser negativa.");
            }
        }
    }
}
