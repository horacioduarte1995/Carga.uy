package uy.carga.domain;

import java.time.LocalDate;

/**
 * Único acceso a la fecha de notificación del caso.
 * Si CUC-02 la guarda en otro lugar, se cambia solo esta clase: {@link DefenseDeadline}
 * y el servicio siguen trabajando con un {@link LocalDate} y no se tocan.
 */
public final class CaseNotificationDate {

    private CaseNotificationDate() {
    }

    public static LocalDate from(InspectionCase inspectionCase) {
        if (inspectionCase == null) {
            throw new IllegalArgumentException("El caso es obligatorio.");
        }
        return inspectionCase.getNotificationDate();
    }
}
