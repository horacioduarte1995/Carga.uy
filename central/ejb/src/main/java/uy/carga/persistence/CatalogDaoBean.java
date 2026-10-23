package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.Driver;
import uy.carga.domain.Company;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Vehicle;

@Stateless
public class CatalogDaoBean implements CatalogDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Company findCompany(Long id) {
        return em.find(Company.class, id);
    }

    @Override
    public Industry findIndustry(Long id) {
        return em.find(Industry.class, id);
    }

    @Override
    public CargoType findCargoType(Long id) {
        return em.find(CargoType.class, id);
    }

    @Override
    public Vehicle findVehicle(Long id) {
        return em.find(Vehicle.class, id);
    }

    @Override
    public Driver findDriver(Long id) {
        return em.find(Driver.class, id);
    }

    @Override
    public Driver findDriverByNationalId(String nationalId) {
        List<Driver> found = em.createQuery(
                        "SELECT d FROM Driver d WHERE d.nationalId = :nationalId", Driver.class)
                .setParameter("nationalId", nationalId)
                .setMaxResults(2)
                .getResultList();
        return found.size() == 1 ? found.get(0) : null;
    }

    @Override
    public List<Industry> listIndustries() {
        return em.createQuery("SELECT i FROM Industry i ORDER BY i.name", Industry.class).getResultList();
    }

    @Override
    public List<CargoType> listCargoTypes() {
        return em.createQuery("SELECT ct FROM CargoType ct ORDER BY ct.name", CargoType.class).getResultList();
    }

    @Override
    public List<Vehicle> listVehiclesByCompany(Long companyId) {
        return em.createQuery(
                        "SELECT v FROM Vehicle v WHERE v.company.id = :companyId ORDER BY v.licensePlate",
                        Vehicle.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<Driver> listDriversByCompany(Long companyId) {
        return em.createQuery(
                        "SELECT d FROM Driver d WHERE d.company.id = :companyId ORDER BY d.name",
                        Driver.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<Company> listCompanies() {
        return em.createQuery("SELECT c FROM Company c ORDER BY c.name", Company.class).getResultList();
    }
}
