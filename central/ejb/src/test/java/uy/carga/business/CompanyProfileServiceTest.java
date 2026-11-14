package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.json.bind.JsonbBuilder;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.CompanyProfileData;
import uy.carga.business.dto.CompanyProfileView;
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

/**
 * Perfil de la empresa del ciudadano responsable, sin base: las filas viven en memoria.
 */
class CompanyProfileServiceTest {

    @Test
    void aCitizenReadsAndUpdatesTheirCompany() throws Exception {
        Store store = new Store();
        store.add(company(1L, "214567890012", "Transportes del Litoral S.A.", "Litoral", "12345", "Rambla 1"));

        CompanyProfileView read = service(store).get(citizen(1L));

        assertEquals(1L, read.id());
        assertEquals("214567890012", read.rut());
        assertEquals("Transportes del Litoral S.A.", read.name());
        assertEquals("Litoral", read.publicName());
        assertEquals("12345", read.registrationNumber());
        assertEquals("Rambla 1", read.address());

        CompanyProfileView updated = service(store).update(citizen(1L),
                data("  Transportes del Sur S.A. ", " Sur ", " R-9 ", " Ruta 1 km 20 "));

        assertEquals("Transportes del Sur S.A.", updated.name());
        assertEquals("Sur", updated.publicName());
        assertEquals("R-9", updated.registrationNumber());
        assertEquals("Ruta 1 km 20", updated.address());
        assertEquals("214567890012", updated.rut());
        assertEquals("214567890012", store.findCompany(1L).getRut());
    }

    @Test
    void aDriverAnOfficialAndACitizenWithoutCompanyAreDenied() throws Exception {
        Store store = new Store();
        store.add(company(1L, "214567890012", "Transportes S.A.", null, null, null));
        CompanyProfileServiceBean service = service(store);
        CompanyProfileData data = data("Otra S.A.", null, null, null);

        assertThrows(AccessDeniedException.class, () -> service.get(new Actor("chofer", UserRole.DRIVER, 1L)));
        assertThrows(AccessDeniedException.class, () -> service.update(new Actor("chofer", UserRole.DRIVER, 1L), data));
        assertThrows(AccessDeniedException.class, () -> service.get(new Actor("funcionario", UserRole.OFFICIAL, null)));
        assertThrows(AccessDeniedException.class, () -> service.update(new Actor("funcionario", UserRole.OFFICIAL, null), data));
        assertThrows(AccessDeniedException.class, () -> service.get(new Actor("autoridad", UserRole.AUTHORITY, null)));
        assertThrows(AccessDeniedException.class, () -> service.get(new Actor("admin", UserRole.ADMIN, null)));
        assertThrows(AccessDeniedException.class, () -> service.get(citizen(null)));
        assertThrows(AccessDeniedException.class, () -> service.update(citizen(null), data));
        assertEquals("Transportes S.A.", store.findCompany(1L).getName());
    }

    @Test
    void anUnknownCompanyIsAnError() throws Exception {
        CompanyProfileServiceBean service = service(new Store());

        BusinessException error = assertThrows(BusinessException.class, () -> service.get(citizen(1L)));
        assertEquals("Empresa no encontrada.", error.getMessage());
        assertThrows(BusinessException.class, () -> service.update(citizen(1L), data("Transportes S.A.", null, null, null)));
    }

    @Test
    void theLegalNameIsRequiredAndLongValuesAreRejected() throws Exception {
        Store store = new Store();
        store.add(company(1L, "214567890012", "Transportes S.A.", "Litoral", "12345", "Rambla 1"));
        CompanyProfileServiceBean service = service(store);

        BusinessException empty = assertThrows(BusinessException.class,
                () -> service.update(citizen(1L), data(" ", "Sur", "1", "Calle")));
        assertEquals("La razón social es obligatoria.", empty.getMessage());

        BusinessException name = assertThrows(BusinessException.class,
                () -> service.update(citizen(1L), data("x".repeat(201), null, null, null)));
        assertEquals("La razón social no puede tener más de 200 caracteres.", name.getMessage());

        BusinessException publicName = assertThrows(BusinessException.class,
                () -> service.update(citizen(1L), data("Transportes S.A.", "x".repeat(201), null, null)));
        assertEquals("El nombre público no puede tener más de 200 caracteres.", publicName.getMessage());

        BusinessException registration = assertThrows(BusinessException.class,
                () -> service.update(citizen(1L), data("Transportes S.A.", null, "x".repeat(51), null)));
        assertEquals("El Nro. de empresa no puede tener más de 50 caracteres.", registration.getMessage());

        BusinessException address = assertThrows(BusinessException.class,
                () -> service.update(citizen(1L), data("Transportes S.A.", null, null, "x".repeat(301))));
        assertEquals("La dirección no puede tener más de 300 caracteres.", address.getMessage());

        assertEquals("Transportes S.A.", store.findCompany(1L).getName());
        assertEquals("Litoral", store.findCompany(1L).getPublicName());
        assertEquals("214567890012", store.findCompany(1L).getRut());
    }

    @Test
    void blankOptionalFieldsAreCleared() throws Exception {
        Store store = new Store();
        store.add(company(1L, "214567890012", "Transportes S.A.", "Litoral", "12345", "Rambla 1"));

        CompanyProfileView updated = service(store).update(citizen(1L), data("Transportes S.A.", " ", "", null));

        assertNull(updated.publicName());
        assertNull(updated.registrationNumber());
        assertNull(updated.address());
        assertEquals("214567890012", updated.rut());
    }

    @Test
    void anActorOfCompanyANeverChangesCompanyB() throws Exception {
        Store store = new Store();
        store.add(company(1L, "214567890012", "Empresa A", "A", "10", "Calle A"));
        store.add(company(2L, "219876540013", "Empresa B", "B", "20", "Calle B"));
        String body = """
                {"id":2,"companyId":2,"rut":"219876540013","name":"Empresa A nueva","publicName":"Pública","registrationNumber":"99","address":"Calle nueva"}
                """;
        CompanyProfileData data = JsonbBuilder.create().fromJson(body, CompanyProfileData.class);

        CompanyProfileView updated = service(store).update(citizen(1L), data);

        assertEquals(List.of(1L), store.lookedUp);
        assertEquals(List.of(1L), store.saved);
        assertEquals(1L, updated.id());
        assertEquals("Empresa A nueva", updated.name());
        assertEquals("214567890012", updated.rut());
        Company other = store.findCompany(2L);
        assertEquals("Empresa B", other.getName());
        assertEquals("219876540013", other.getRut());
        assertEquals("B", other.getPublicName());
        assertEquals("20", other.getRegistrationNumber());
        assertEquals("Calle B", other.getAddress());
    }

    private static Actor citizen(Long companyId) {
        return new Actor("ciudadano", UserRole.CITIZEN, companyId);
    }

    private static CompanyProfileData data(String name, String publicName, String registrationNumber, String address) {
        CompanyProfileData data = new CompanyProfileData();
        data.setName(name);
        data.setPublicName(publicName);
        data.setRegistrationNumber(registrationNumber);
        data.setAddress(address);
        return data;
    }

    private static Company company(Long id, String rut, String name, String publicName, String registrationNumber,
                                   String address) {
        Company company = new Company();
        company.setId(id);
        company.setRut(rut);
        company.setName(name);
        company.setPublicName(publicName);
        company.setRegistrationNumber(registrationNumber);
        company.setAddress(address);
        return company;
    }

    private static CompanyProfileServiceBean service(Store store) throws Exception {
        CompanyProfileServiceBean service = new CompanyProfileServiceBean();
        Field field = CompanyProfileServiceBean.class.getDeclaredField("catalogDao");
        field.setAccessible(true);
        field.set(service, store);
        return service;
    }

    private static final class Store implements CatalogDaoLocal {

        private final Map<Long, Company> companies = new HashMap<>();
        private final List<Long> lookedUp = new ArrayList<>();
        private final List<Long> saved = new ArrayList<>();

        void add(Company company) {
            companies.put(company.getId(), company);
        }

        @Override
        public Company findCompany(Long id) {
            lookedUp.add(id);
            return companies.get(id);
        }

        @Override
        public Company save(Company company) {
            saved.add(company.getId());
            companies.put(company.getId(), company);
            return company;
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
        public Vehicle findVehicle(Long id) {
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
        public List<Vehicle> listVehiclesByCompany(Long companyId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Vehicle findByLicensePlate(String licensePlate) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Vehicle save(Vehicle vehicle) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(Vehicle vehicle) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isInUse(Long vehicleId) {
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
