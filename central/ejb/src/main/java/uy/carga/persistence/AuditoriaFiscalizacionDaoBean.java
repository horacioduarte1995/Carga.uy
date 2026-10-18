package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.AuditoriaFiscalizacion;

@Stateless
public class AuditoriaFiscalizacionDaoBean implements AuditoriaFiscalizacionDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public AuditoriaFiscalizacion guardar(AuditoriaFiscalizacion auditoria) {
        em.persist(auditoria);
        em.flush();
        return auditoria;
    }

    @Override
    public List<AuditoriaFiscalizacion> listarPorCaso(Long casoId) {
        return em.createQuery(
                        "SELECT a FROM AuditoriaFiscalizacion a WHERE a.caso.id = :casoId ORDER BY a.fechaHora ASC",
                        AuditoriaFiscalizacion.class)
                .setParameter("casoId", casoId)
                .getResultList();
    }
}
