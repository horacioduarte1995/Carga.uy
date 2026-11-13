package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import java.util.List;
import org.hibernate.exception.ConstraintViolationException;
import uy.carga.domain.CompanyNotification;
import uy.carga.domain.CompanyNotificationType;

@Stateless
public class CompanyNotificationDaoBean implements CompanyNotificationDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public void saveGenerated(CompanyNotification notification) {
        CompanyNotification existing = findByCaseAndType(
                notification.getInspectionCase().getId(), notification.getType());
        if (alreadyStored(existing)) {
            return;
        }
        try {
            em.persist(notification);
            em.flush();
        } catch (PersistenceException ex) {
            if (isUnique(ex)) {
                return;
            }
            throw ex;
        }
    }

    @Override
    public void saveResolution(CompanyNotification notification) {
        em.persist(notification);
        em.flush();
    }

    @Override
    public CompanyNotification find(Long id) {
        if (id == null) {
            return null;
        }
        return em.find(CompanyNotification.class, id);
    }

    @Override
    public CompanyNotification findByCaseAndType(Long caseId, CompanyNotificationType type) {
        List<CompanyNotification> found = em.createQuery(
                        "select n from CompanyNotification n "
                                + "where n.inspectionCase.id = :caseId and n.type = :type",
                        CompanyNotification.class)
                .setParameter("caseId", caseId)
                .setParameter("type", type)
                .setMaxResults(1)
                .getResultList();
        return found.isEmpty() ? null : found.get(0);
    }

    @Override
    public List<CompanyNotification> listByCompany(Long companyId) {
        return em.createQuery(
                        "select n from CompanyNotification n where n.company.id = :companyId "
                                + "order by n.createdAt desc",
                        CompanyNotification.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public long countUnread(Long companyId) {
        return em.createQuery(
                        "select count(n) from CompanyNotification n "
                                + "where n.company.id = :companyId and n.readAt is null",
                        Long.class)
                .setParameter("companyId", companyId)
                .getSingleResult();
    }

    @Override
    public void flush(CompanyNotification notification) {
        em.flush();
    }

    /** El mismo hecho reprocesado ya avisó: no se inserta otra fila. */
    static boolean alreadyStored(CompanyNotification existing) {
        return existing != null;
    }

    private static boolean isUnique(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof ConstraintViolationException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
