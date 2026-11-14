package uy.carga.business;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/** Una consulta mínima. Si la base no responde, el health del central devuelve 503. */
@Stateless
public class HealthCheckBean implements HealthCheckLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public boolean databaseUp() {
        try {
            em.createNativeQuery("select 1").getSingleResult();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
