package uy.carga.business;

import java.util.List;
import uy.carga.domain.InspectionCaseStatus;

/**
 * Pestañas de la bandeja. El ciclo de vida no cambia: acá solo se agrupa el listado.
 */
public enum InboxTab {
    BANDEJA(List.of(
            InspectionCaseStatus.DETECTADA,
            InspectionCaseStatus.NOTIFICADA,
            InspectionCaseStatus.EN_DESCARGO)),
    RESUELTOS(List.of(InspectionCaseStatus.CONFIRMADA, InspectionCaseStatus.DESESTIMADA));

    private final List<InspectionCaseStatus> statuses;

    InboxTab(List<InspectionCaseStatus> statuses) {
        this.statuses = statuses;
    }

    public List<InspectionCaseStatus> statuses() {
        return statuses;
    }

    public boolean admits(InspectionCaseStatus status) {
        return status != null && statuses.contains(status);
    }
}
