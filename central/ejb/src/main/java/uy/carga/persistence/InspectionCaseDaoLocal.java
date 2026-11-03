package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

@Local
public interface InspectionCaseDaoLocal {

    InspectionCase find(Long id);

    List<InspectionCase> listByCompany(Long companyId);

    List<InspectionCase> listByStatuses(List<InspectionCaseStatus> statuses);

    /**
     * Casos de esos estados, con empresa y vehículo en la misma consulta.
     * Tipo y empresa son opcionales. Orden: fecha de notificación ascendente (las nulas al final), luego id.
     */
    List<InspectionCase> listForInbox(List<InspectionCaseStatus> statuses, ViolationType type, Long companyId);

    /** Misma población que {@link #listForInbox}, sin el recorte de un estado suelto: cuenta la pestaña. */
    long countForInbox(List<InspectionCaseStatus> statuses, ViolationType type, Long companyId);
}
