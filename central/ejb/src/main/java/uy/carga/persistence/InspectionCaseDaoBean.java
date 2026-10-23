package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;

@Stateless
public class InspectionCaseDaoBean implements InspectionCaseDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public InspectionCase find(Long id) {
        return em.find(InspectionCase.class, id);
    }

    @Override
    public List<InspectionCase> listByCompany(Long companyId) {
        return em.createQuery(
                        "SELECT c FROM InspectionCase c WHERE c.company.id = :companyId ORDER BY c.id",
                        InspectionCase.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<InspectionCase> listByStatuses(List<InspectionCaseStatus> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return List.of();
        }
        return em.createQuery(
                        "SELECT c FROM InspectionCase c WHERE c.status IN :statuses", InspectionCase.class)
                .setParameter("statuses", statuses)
                .getResultList();
    }
}
