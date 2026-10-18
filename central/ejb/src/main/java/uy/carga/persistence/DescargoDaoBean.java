package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.Descargo;

@Stateless
public class DescargoDaoBean implements DescargoDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Descargo guardar(Descargo descargo) {
        em.persist(descargo);
        em.flush();
        return descargo;
    }

    @Override
    public Descargo findPorCaso(Long casoId) {
        List<Descargo> descargos = em.createQuery(
                        "SELECT d FROM Descargo d WHERE d.caso.id = :casoId", Descargo.class)
                .setParameter("casoId", casoId)
                .getResultList();
        return descargos.isEmpty() ? null : descargos.get(0);
    }
}
