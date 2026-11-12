package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.InspectionAudit;

/**
 * Solo alta y lectura. No hay actualizar ni eliminar: la pista es de solo agregado.
 */
@Local
public interface InspectionAuditDaoLocal {

    InspectionAudit save(InspectionAudit audit);

    List<InspectionAudit> listByCase(Long caseId);

    /**
     * Resoluciones de esos casos, de la más antigua a la más nueva. Una sola consulta:
     * no trae el caso, solo el id, el usuario y el momento.
     */
    List<ResolutionStamp> listResolutions(List<Long> caseIds);
}
