package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.CasoFiscalizacion;
import uy.carga.domain.EstadoCasoFiscalizacion;

@Stateless
public class CasoFiscalizacionDaoBean implements CasoFiscalizacionDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public CasoFiscalizacion find(Long id) {
        return em.find(CasoFiscalizacion.class, id);
    }

    @Override
    public List<CasoFiscalizacion> listarPorEmpresa(Long empresaId) {
        return em.createQuery(
                        "SELECT c FROM CasoFiscalizacion c WHERE c.empresa.id = :empresaId ORDER BY c.id",
                        CasoFiscalizacion.class)
                .setParameter("empresaId", empresaId)
                .getResultList();
    }

    @Override
    public List<CasoFiscalizacion> listarPorEstados(List<EstadoCasoFiscalizacion> estados) {
        if (estados == null || estados.isEmpty()) {
            return List.of();
        }
        return em.createQuery(
                        "SELECT c FROM CasoFiscalizacion c WHERE c.estado IN :estados", CasoFiscalizacion.class)
                .setParameter("estados", estados)
                .getResultList();
    }
}
