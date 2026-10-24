package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import uy.carga.domain.DriverAccessToken;

@Stateless
public class DriverTokenDaoBean implements DriverTokenDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public void replace(String nationalId, String token, Instant expiresAt) {
        em.createQuery("DELETE FROM DriverAccessToken t WHERE t.nationalId = :nationalId")
                .setParameter("nationalId", nationalId)
                .executeUpdate();
        DriverAccessToken access = new DriverAccessToken();
        access.setToken(token);
        access.setNationalId(nationalId);
        access.setExpiresAt(expiresAt);
        em.persist(access);
    }

    @Override
    public DriverAccessToken find(String token) {
        return em.find(DriverAccessToken.class, token);
    }
}
