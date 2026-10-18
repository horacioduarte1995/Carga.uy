package uy.carga.domain;

import java.time.LocalDate;

/**
 * Días corridos desde la fecha de notificación, con ese día y el día límite inclusive.
 * Con N días, {@code fechaNotificacion.plusDays(N)} sigue vigente y el día siguiente está vencido.
 * N lo aporta el parámetro persistido; esta clase no fija un valor.
 */
public final class PlazoDescargo {

    private PlazoDescargo() {
    }

    public static boolean vigente(LocalDate fechaNotificacion, int diasCorridos, LocalDate hoy) {
        if (fechaNotificacion == null || hoy == null) {
            throw new IllegalArgumentException("La fecha de notificación y la fecha de hoy son obligatorias.");
        }
        if (diasCorridos < 0) {
            throw new IllegalArgumentException("El plazo en días no puede ser negativo.");
        }
        return !hoy.isAfter(fechaNotificacion.plusDays(diasCorridos));
    }

    public static boolean vencido(LocalDate fechaNotificacion, int diasCorridos, LocalDate hoy) {
        return !vigente(fechaNotificacion, diasCorridos, hoy);
    }
}
