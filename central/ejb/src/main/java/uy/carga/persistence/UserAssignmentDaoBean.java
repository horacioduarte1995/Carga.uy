package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.UserRole;

@Stateless
public class UserAssignmentDaoBean implements UserAssignmentDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Company findCompany(Long id) {
        return id == null ? null : em.find(Company.class, id);
    }

    @Override
    public CitizenProfile findProfile(String nationalId) {
        return em.createQuery("SELECT p FROM CitizenProfile p WHERE p.nationalId = :nationalId ORDER BY p.id",
                        CitizenProfile.class)
                .setParameter("nationalId", nationalId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    @Override
    public UserAssignment findPending(String nationalId) {
        return em.createQuery("SELECT a FROM UserAssignment a WHERE a.nationalId = :nationalId", UserAssignment.class)
                .setParameter("nationalId", nationalId)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<UserAssignment> listPendingByCompany(Long companyId) {
        return em.createQuery("SELECT a FROM UserAssignment a WHERE a.company.id = :companyId ORDER BY a.id",
                        UserAssignment.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<UserAssignment> listPendingByRole(UserRole role) {
        return em.createQuery("SELECT a FROM UserAssignment a WHERE a.role = :role ORDER BY a.id", UserAssignment.class)
                .setParameter("role", role)
                .getResultList();
    }

    @Override
    public List<CitizenProfile> listProfilesByRole(UserRole role) {
        return em.createQuery("SELECT p FROM CitizenProfile p WHERE p.role = :role ORDER BY p.name", CitizenProfile.class)
                .setParameter("role", role)
                .getResultList();
    }

    @Override
    public List<CitizenProfile> listProfiles() {
        return em.createQuery("SELECT p FROM CitizenProfile p ORDER BY p.name", CitizenProfile.class).getResultList();
    }

    @Override
    public List<UserAssignment> listPending() {
        return em.createQuery("SELECT a FROM UserAssignment a ORDER BY a.id", UserAssignment.class).getResultList();
    }

    @Override
    public UserAssignment savePending(UserAssignment assignment) {
        if (assignment.getId() == null) {
            em.persist(assignment);
            return assignment;
        }
        return em.merge(assignment);
    }

    @Override
    public void deletePending(UserAssignment assignment) {
        em.remove(em.contains(assignment) ? assignment : em.merge(assignment));
    }

    @Override
    public Driver findDriver(String nationalId) {
        return em.createQuery("SELECT d FROM Driver d WHERE d.nationalId = :nationalId ORDER BY d.id", Driver.class)
                .setParameter("nationalId", nationalId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    @Override
    public Driver saveDriver(Driver driver) {
        em.persist(driver);
        return driver;
    }
}
