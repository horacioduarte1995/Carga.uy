package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.Vehicle;

@Stateless
public class CompanyDaoBean implements CompanyDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public List<Company> list() {
        return em.createQuery("SELECT c FROM Company c ORDER BY c.name", Company.class).getResultList();
    }

    @Override
    public Company find(Long id) {
        return em.find(Company.class, id);
    }

    @Override
    public Company findByRut(String rut) {
        return em.createQuery("SELECT c FROM Company c WHERE c.rut = :rut", Company.class)
                .setParameter("rut", rut)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    @Override
    public Company findByRegistrationNumber(String registrationNumber) {
        return em.createQuery(
                        "SELECT c FROM Company c WHERE LOWER(c.registrationNumber) = LOWER(:number)", Company.class)
                .setParameter("number", registrationNumber)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    @Override
    public Company save(Company company) {
        if (company.getId() == null) {
            em.persist(company);
            return company;
        }
        return em.merge(company);
    }

    @Override
    public List<CitizenProfile> listCitizens(Long companyId) {
        return em.createQuery("SELECT p FROM CitizenProfile p WHERE p.company.id = :companyId ORDER BY p.name",
                        CitizenProfile.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<UserAssignment> listPendingUsers(Long companyId) {
        return em.createQuery("SELECT a FROM UserAssignment a WHERE a.company.id = :companyId ORDER BY a.id",
                        UserAssignment.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<Driver> listDrivers(Long companyId) {
        return em.createQuery("SELECT d FROM Driver d WHERE d.company.id = :companyId ORDER BY d.name", Driver.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<Vehicle> listVehicles(Long companyId) {
        return em.createQuery("SELECT v FROM Vehicle v WHERE v.company.id = :companyId ORDER BY v.licensePlate",
                        Vehicle.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<Vehicle> listAllVehicles() {
        return em.createQuery("SELECT v FROM Vehicle v JOIN FETCH v.company", Vehicle.class).getResultList();
    }

    @Override
    public List<InspectionCase> listCases(Long companyId) {
        // Los más nuevos primero: el funcionario busca lo que acaba de pasar
        return em.createQuery("SELECT c FROM InspectionCase c WHERE c.company.id = :companyId ORDER BY c.id DESC",
                        InspectionCase.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }
}
