package uy.carga.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefenseDeadlineTest {

    private static final LocalDate NOTIFICATION = LocalDate.of(2026, 10, 1);

    @Test
    void elDiaDeLaNotificacionYElDiaLimiteSiguenVigentes() {
        assertOpen(10, NOTIFICATION, true);
        assertOpen(10, NOTIFICATION.plusDays(10), true);
        assertOpen(10, NOTIFICATION.plusDays(11), false);
    }

    @Test
    void elPlazoNoEstaFijadoEnDiezDias() {
        assertOpen(3, NOTIFICATION.plusDays(3), true);
        assertOpen(3, NOTIFICATION.plusDays(4), false);
        assertOpen(0, NOTIFICATION, true);
        assertOpen(0, NOTIFICATION.plusDays(1), false);
    }

    @Test
    void rechazaDatosQueNoPermitenCalcular() {
        assertThrows(IllegalArgumentException.class, () -> DefenseDeadline.isOpen(null, 10, NOTIFICATION));
        assertThrows(IllegalArgumentException.class, () -> DefenseDeadline.isOpen(NOTIFICATION, 10, null));
        assertThrows(IllegalArgumentException.class, () -> DefenseDeadline.isOpen(NOTIFICATION, -1, NOTIFICATION));
    }

    private static void assertOpen(int dias, LocalDate hoy, boolean esperado) {
        assertEquals(esperado, DefenseDeadline.isOpen(NOTIFICATION, dias, hoy));
        assertEquals(!esperado, DefenseDeadline.isExpired(NOTIFICATION, dias, hoy));
    }
}
