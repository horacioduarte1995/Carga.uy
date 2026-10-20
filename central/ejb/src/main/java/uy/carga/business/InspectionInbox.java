package uy.carga.business;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.CaseNotificationDate;
import uy.carga.domain.DefenseDeadline;

/**
 * Casos que el funcionario puede resolver: {@code en_descargo}, y {@code notificada} con plazo vencido.
 * Orden por fecha de notificación ascendente. La fecha se lee solo por {@link CaseNotificationDate}.
 */
public final class InspectionInbox {

    private InspectionInbox() {
    }

    public static List<InspectionCase> select(List<InspectionCase> casos, int dias, LocalDate hoy) {
        return casos.stream()
                .filter(inspectionCase -> applies(inspectionCase, dias, hoy))
                .sorted(Comparator.comparing(CaseNotificationDate::from, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(InspectionCase::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private static boolean applies(InspectionCase inspectionCase, int dias, LocalDate hoy) {
        if (inspectionCase.getStatus() == InspectionCaseStatus.EN_DESCARGO) {
            return true;
        }
        if (inspectionCase.getStatus() != InspectionCaseStatus.NOTIFICADA) {
            return false;
        }
        LocalDate fecha = CaseNotificationDate.from(inspectionCase);
        if (fecha == null) {
            return false;
        }
        return DefenseDeadline.isExpired(fecha, dias, hoy);
    }
}
