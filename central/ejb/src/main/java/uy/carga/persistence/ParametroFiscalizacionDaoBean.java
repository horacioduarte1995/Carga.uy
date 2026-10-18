package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import uy.carga.domain.ParametroFiscalizacion;

@Stateless
public class ParametroFiscalizacionDaoBean implements ParametroFiscalizacionDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Integer plazoDescargoDias() {
        ParametroFiscalizacion parametro = em.find(ParametroFiscalizacion.class, ParametroFiscalizacion.ID);
        if (parametro == null) {
            return null;
        }
        return parametro.getPlazoDescargoDias();
    }
}
