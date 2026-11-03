package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import uy.carga.domain.InspectionParameter;

@Stateless
public class InspectionParameterDaoBean implements InspectionParameterDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Integer defenseDeadlineDays() {
        InspectionParameter parameter = em.find(InspectionParameter.class, InspectionParameter.ID);
        if (parameter == null) {
            return null;
        }
        return parameter.getDefenseDeadlineDays();
    }

    @Override
    public InspectionParameter find() {
        return em.find(InspectionParameter.class, InspectionParameter.ID);
    }

    @Override
    public InspectionParameter save(InspectionParameter parameter) {
        return em.merge(parameter);
    }
}
