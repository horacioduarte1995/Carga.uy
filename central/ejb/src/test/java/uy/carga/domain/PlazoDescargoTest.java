package uy.carga.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlazoDescargoTest {

    private static final LocalDate NOTIFICACION = LocalDate.of(2026, 10, 1);

    @Test
    void elDiaDeLaNotificacionYElDiaLimiteSiguenVigentes() {
        assertVigente(10, NOTIFICACION, true);
        assertVigente(10, NOTIFICACION.plusDays(10), true);
        assertVigente(10, NOTIFICACION.plusDays(11), false);
    }

    @Test
    void elPlazoNoEstaFijadoEnDiezDias() {
        assertVigente(3, NOTIFICACION.plusDays(3), true);
        assertVigente(3, NOTIFICACION.plusDays(4), false);
        assertVigente(0, NOTIFICACION, true);
        assertVigente(0, NOTIFICACION.plusDays(1), false);
    }

    @Test
    void rechazaDatosQueNoPermitenCalcular() {
        assertThrows(IllegalArgumentException.class, () -> PlazoDescargo.vigente(null, 10, NOTIFICACION));
        assertThrows(IllegalArgumentException.class, () -> PlazoDescargo.vigente(NOTIFICACION, 10, null));
        assertThrows(IllegalArgumentException.class, () -> PlazoDescargo.vigente(NOTIFICACION, -1, NOTIFICACION));
    }

    private static void assertVigente(int dias, LocalDate hoy, boolean esperado) {
        assertEquals(esperado, PlazoDescargo.vigente(NOTIFICACION, dias, hoy));
        assertEquals(!esperado, PlazoDescargo.vencido(NOTIFICACION, dias, hoy));
    }
}
