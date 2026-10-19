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
}
