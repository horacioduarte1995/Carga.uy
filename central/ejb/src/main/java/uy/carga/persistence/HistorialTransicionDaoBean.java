package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.HistorialTransicion;

@Stateless
public class HistorialTransicionDaoBean implements HistorialTransicionDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public HistorialTransicion guardar(HistorialTransicion transicion) {
        em.persist(transicion);
        em.flush();
        return transicion;
    }

    @Override
    public List<HistorialTransicion> listarPorCaso(Long casoId) {
        return em.createQuery(
                        "SELECT h FROM HistorialTransicion h WHERE h.caso.id = :casoId ORDER BY h.fecha ASC",
                        HistorialTransicion.class)
                .setParameter("casoId", casoId)
                .getResultList();
    }
}
