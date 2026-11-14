package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import uy.carga.business.dto.VehicleData;
import uy.carga.business.dto.VehicleView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.Locality;
import uy.carga.domain.UserRole;
import uy.carga.domain.Vehicle;
import uy.carga.persistence.CatalogDaoLocal;
import org.junit.jupiter.api.Test;

class VehicleServiceTest {

    @Test
    void aCitizenCreatesAVehicleForTheirCompany() throws Exception {
        Store store = new Store();
        VehicleView created = service(store).create(citizen(1L), data("STP 1000", "Scania", "R 450", 15000d, 25000d));

        assertEquals(1L, created.companyId());
        assertEquals("Scania", created.brand());
        assertEquals(15000d, created.tareWeightKg());
        assertEquals(1, store.vehicles.size());
    }

    @Test
    void weightMustBeGreaterThanZero() {
        Store store = new Store();
        BusinessException error = assertThrows(BusinessException.class,
                () -> service(store).create(citizen(1L), data("STP 1000", "Scania", "R 450", 0d, 25000d)));
        assertEquals("El peso del vehiculo debe ser mayor a cero.", error.getMessage());
    }

    @Test
    void aDriverCannotManageVehicles() {
        assertThrows(AccessDeniedException.class,
                () -> service(new Store()).list(new Actor("chofer", UserRole.DRIVER, 1L)));
    }

    @Test
    void anotherCompanyDoesNotSeeTheVehicle() throws Exception {
        Store store = new Store();
        VehicleView created = service(store).create(citizen(1L), data("STP 1000", "Scania", "R 450", 15000d, 25000d));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service(store).get(citizen(2L), created.id()));
        assertEquals(VehicleServiceBean.NOT_FOUND, error.getMessage());
    }

    @Test
    void aVehicleInUseCannotBeDeleted() throws Exception {
        Store store = new Store();
        VehicleView created = service(store).create(citizen(1L), data("STP 1000", "Scania", "R 450", 15000d, 25000d));
        store.inUse = true;

        BusinessException error = assertThrows(BusinessException.class,
                () -> service(store).delete(citizen(1L), created.id()));
        assertEquals("El vehiculo tiene guias o casos y no se puede dar de baja.", error.getMessage());
    }

    private static Actor citizen(Long companyId) {
        return new Actor("ciudadano", UserRole.CITIZEN, companyId);
    }

    private static VehicleData data(String plate, String brand, String model, double tare, double capacity) {
        VehicleData data = new VehicleData();
        data.setLicensePlate(plate);
        data.setBrand(brand);
        data.setModel(model);
        data.setTareWeightKg(tare);
        data.setLoadCapacityKg(capacity);
        data.setPncValidUntil(LocalDate.now().plusYears(1));
        return data;
    }

    private static VehicleServiceBean service(Store store) throws Exception {
        VehicleServiceBean service = new VehicleServiceBean();
        Field field = VehicleServiceBean.class.getDeclaredField("catalogDao");
        field.setAccessible(true);
        field.set(service, store);
        return service;
    }

    private static final class Store implements CatalogDaoLocal {

        private final List<Vehicle> vehicles = new ArrayList<>();
        private long nextId = 1;
        private boolean inUse;

        @Override
        public Company findCompany(Long id) {
            Company company = new Company();
            company.setId(id);
            return company;
        }

        @Override
        public Company save(Company company) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Vehicle findVehicle(Long id) {
            return vehicles.stream().filter(vehicle -> id.equals(vehicle.getId())).findFirst().orElse(null);
        }

        @Override
        public List<Vehicle> listVehiclesByCompany(Long companyId) {
            return vehicles.stream().filter(vehicle -> companyId.equals(vehicle.getCompany().getId())).toList();
        }

        @Override
        public Vehicle findByLicensePlate(String licensePlate) {
            return vehicles.stream().filter(vehicle -> licensePlate.equals(vehicle.getLicensePlate())).findFirst()
                    .orElse(null);
        }

        @Override
        public Vehicle save(Vehicle vehicle) {
            if (vehicle.getId() == null) {
                vehicle.setId(nextId++);
                vehicles.add(vehicle);
                return vehicle;
            }
            return vehicle;
        }

        @Override
        public void delete(Vehicle vehicle) {
            vehicles.removeIf(current -> current.getId().equals(vehicle.getId()));
        }

        @Override
        public boolean isInUse(Long vehicleId) {
            return inUse;
        }

        @Override
        public Industry findIndustry(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CargoType findCargoType(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Driver findDriver(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Driver findDriverByNationalId(String nationalId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Industry> listIndustries() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<CargoType> listCargoTypes() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Locality> listLocalities() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Locality findLocalityByName(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Driver> listDriversByCompany(Long companyId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Company> listCompanies() {
            throw new UnsupportedOperationException();
        }
    }
}
