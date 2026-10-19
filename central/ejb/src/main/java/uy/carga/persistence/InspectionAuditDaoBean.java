package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.InspectionAudit;

@Stateless
public class InspectionAuditDaoBean implements InspectionAuditDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public InspectionAudit save(InspectionAudit audit) {
        em.persist(audit);
        em.flush();
        return audit;
    }

    @Override
    public List<InspectionAudit> listByCase(Long caseId) {
        return em.createQuery(
                        "SELECT a FROM InspectionAudit a WHERE a.inspectionCase.id = :caseId ORDER BY a.occurredAt ASC",
                        InspectionAudit.class)
                .setParameter("caseId", caseId)
                .getResultList();
    }
}
