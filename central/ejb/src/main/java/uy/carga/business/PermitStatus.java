package uy.carga.business;

import java.time.LocalDate;

/**
 * Estado de un PNC o una ITV a una fecha (RF-08). Usa el mismo criterio que la regla "vehículo
 * sin habilitación vigente" (UnauthorizedVehicleRule): sin fecha cuenta como un problema y el día
 * del vencimiento todavía es válido. Por vencer: vence dentro de los próximos 30 días.
 */
public enum PermitStatus {
    VALID,
    EXPIRING,
    EXPIRED,
    MISSING;

    public static final int EXPIRING_DAYS = 30;

    public static PermitStatus of(LocalDate validUntil, LocalDate today) {
        if (validUntil == null) {
            return MISSING;
        }
        if (validUntil.isBefore(today)) {
            return EXPIRED;
        }
        if (!validUntil.isAfter(today.plusDays(EXPIRING_DAYS))) {
            return EXPIRING;
        }
        return VALID;
    }
}
