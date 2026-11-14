package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.Driver;
import uy.carga.domain.Company;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Locality;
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
    public Company save(Company company) {
        if (company.getId() == null) {
            em.persist(company);
            return company;
        }
        return em.merge(company);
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
    public List<Locality> listLocalities() {
        return em.createQuery("SELECT l FROM Locality l ORDER BY l.name", Locality.class).getResultList();
    }

    @Override
    public Locality findLocalityByName(String name) {
        String key = name.trim();
        Locality byName = em.createQuery("SELECT l FROM Locality l WHERE lower(l.name) = lower(:name)", Locality.class)
                .setParameter("name", key)
                .getResultStream()
                .findFirst()
                .orElse(null);
        if (byName != null) {
            return byName;
        }
        // El alta elige departamento. Varios no tienen una localidad con el mismo nombre (Colonia, Flores).
        return em.createQuery(
                        "SELECT l FROM Locality l WHERE lower(l.department) = lower(:name) ORDER BY l.name",
                        Locality.class)
                .setParameter("name", key)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);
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
    public Vehicle findByLicensePlate(String licensePlate) {
        List<Vehicle> found = em.createQuery(
                        "SELECT v FROM Vehicle v WHERE v.licensePlate = :plate", Vehicle.class)
                .setParameter("plate", licensePlate)
                .setMaxResults(1)
                .getResultList();
        return found.isEmpty() ? null : found.get(0);
    }

    @Override
    public Vehicle save(Vehicle vehicle) {
        if (vehicle.getId() == null) {
            em.persist(vehicle);
            return vehicle;
        }
        return em.merge(vehicle);
    }

    @Override
    public void delete(Vehicle vehicle) {
        Vehicle managed = em.contains(vehicle) ? vehicle : em.merge(vehicle);
        em.remove(managed);
    }

    @Override
    public boolean isInUse(Long vehicleId) {
        Long waybills = em.createQuery(
                        "SELECT COUNT(w) FROM Waybill w WHERE w.vehicle.id = :id", Long.class)
                .setParameter("id", vehicleId)
                .getSingleResult();
        if (waybills != null && waybills > 0) {
            return true;
        }
        Long cases = em.createQuery(
                        "SELECT COUNT(c) FROM InspectionCase c WHERE c.vehicle.id = :id", Long.class)
                .setParameter("id", vehicleId)
                .getSingleResult();
        return cases != null && cases > 0;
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
