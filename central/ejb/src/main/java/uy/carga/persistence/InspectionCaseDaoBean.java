package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.util.List;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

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
                        "select c from InspectionCase c join fetch c.company join fetch c.vehicle"
                                + " left join fetch c.waybill"
                                + " where c.company.id = :companyId order by c.id",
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

    @Override
    public List<InspectionCase> listForInbox(List<InspectionCaseStatus> statuses, ViolationType type, Long companyId) {
        if (statuses == null || statuses.isEmpty()) {
            return List.of();
        }
        StringBuilder jpql = new StringBuilder(
                "select c from InspectionCase c join fetch c.company join fetch c.vehicle"
                        + " left join fetch c.waybill where c.status in :statuses");
        filters(jpql, type, companyId);
        jpql.append(" order by c.notificationDate asc nulls last, c.id asc");
        var query = em.createQuery(jpql.toString(), InspectionCase.class);
        bind(query, statuses, type, companyId);
        return query.getResultList();
    }

    @Override
    public long countForInbox(List<InspectionCaseStatus> statuses, ViolationType type, Long companyId) {
        if (statuses == null || statuses.isEmpty()) {
            return 0;
        }
        StringBuilder jpql = new StringBuilder("select count(c) from InspectionCase c where c.status in :statuses");
        filters(jpql, type, companyId);
        var query = em.createQuery(jpql.toString(), Long.class);
        bind(query, statuses, type, companyId);
        return query.getSingleResult();
    }

    private static void filters(StringBuilder jpql, ViolationType type, Long companyId) {
        if (type != null) {
            jpql.append(" and c.type = :type");
        }
        if (companyId != null) {
            jpql.append(" and c.company.id = :companyId");
        }
    }

    private static void bind(Query query, List<InspectionCaseStatus> statuses, ViolationType type, Long companyId) {
        query.setParameter("statuses", statuses);
        if (type != null) {
            query.setParameter("type", type);
        }
        if (companyId != null) {
            query.setParameter("companyId", companyId);
        }
    }
}
