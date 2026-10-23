package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.TransitionHistory;

@Stateless
public class TransitionHistoryDaoBean implements TransitionHistoryDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public TransitionHistory save(TransitionHistory transicion) {
        em.persist(transicion);
        em.flush();
        return transicion;
    }

    @Override
    public List<TransitionHistory> listByCase(Long caseId) {
        return em.createQuery(
                        "SELECT h FROM TransitionHistory h WHERE h.inspectionCase.id = :caseId ORDER BY h.occurredAt ASC",
                        TransitionHistory.class)
                .setParameter("caseId", caseId)
                .getResultList();
    }
}
