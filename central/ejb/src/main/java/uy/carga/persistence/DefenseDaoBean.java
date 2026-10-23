package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.Defense;

@Stateless
public class DefenseDaoBean implements DefenseDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Defense save(Defense defense) {
        em.persist(defense);
        em.flush();
        return defense;
    }

    @Override
    public Defense findByCase(Long caseId) {
        List<Defense> defenses = em.createQuery(
                        "SELECT d FROM Defense d WHERE d.inspectionCase.id = :caseId", Defense.class)
                .setParameter("caseId", caseId)
                .getResultList();
        return defenses.isEmpty() ? null : defenses.get(0);
    }
}
