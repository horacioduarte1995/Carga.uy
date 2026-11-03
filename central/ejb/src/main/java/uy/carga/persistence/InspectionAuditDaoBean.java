package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.AuditAction;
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

    @Override
    public List<ResolutionStamp> listResolutions(List<Long> caseIds) {
        if (caseIds == null || caseIds.isEmpty()) {
            return List.of();
        }
        return em.createQuery(
                        "select new uy.carga.persistence.ResolutionStamp("
                                + "a.inspectionCase.id, a.username, a.occurredAt) "
                                + "from InspectionAudit a "
                                + "where a.action = :action and a.inspectionCase.id in :ids "
                                + "order by a.occurredAt asc, a.id asc",
                        ResolutionStamp.class)
                .setParameter("action", AuditAction.RESOLVER)
                .setParameter("ids", caseIds)
                .getResultList();
    }
}
