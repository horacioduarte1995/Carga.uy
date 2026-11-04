package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.dto.CompanyDetailView;
import uy.carga.business.dto.CompanyView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.UserRole;
import uy.carga.domain.Vehicle;
import uy.carga.persistence.CompanyDaoLocal;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Gestión de empresas por los funcionarios (RF-07), sin base: las filas viven en memoria.
 */
class CompanyServiceTest {

    private static final Actor OFFICIAL = new Actor("funcionario", UserRole.OFFICIAL, null);
    private static final Actor CITIZEN = new Actor("ciudadano", UserRole.CITIZEN, 1L);

    private final MemoryDao dao = new MemoryDao();
    private final CompanyServiceBean service = service(dao);

    @Test
    void onlyAnOfficialManagesCompanies() {
        assertThrows(AccessDeniedException.class, () -> service.list(CITIZEN));
        assertThrows(AccessDeniedException.class,
                () -> service.create(CITIZEN, "214567890012", "Transportes S.A.", null, null, null));
        assertThrows(AccessDeniedException.class, () -> service.detail(CITIZEN, 1L));
        assertThrows(AccessDeniedException.class, () -> service.list(null));
    }

    @Test
    void aNewCompanyKeepsItsData() throws Exception {
        CompanyView created = service.create(OFFICIAL, "21.456.789-0012", "  Transportes del Este S.A. ",
                "Del Este", "R-77", "Ruta 9 km 120, Rocha");

        assertEquals("214567890012", created.rut());
        assertEquals("Transportes del Este S.A.", created.name());
        assertEquals("Del Este", created.publicName());
        assertEquals("R-77", created.registrationNumber());
        assertEquals("Ruta 9 km 120, Rocha", created.address());
        assertEquals(List.of(created), service.list(OFFICIAL));
    }

    @Test
    void onlyRutAndLegalNameAreRequired() throws Exception {
        CompanyView created = service.create(OFFICIAL, "214567890012", "Transportes S.A.", " ", null, "");

        assertNull(created.publicName());
        assertNull(created.address());
    }

    @Test
    void theRutHasTwelveDigits() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.create(OFFICIAL, "12345", "Transportes S.A.", null, null, null));

        assertEquals("El RUT tiene que tener 12 dígitos.", error.getMessage());
        assertThrows(BusinessException.class, () -> service.create(OFFICIAL, null, "Transportes S.A.", null, null, null));
        assertThrows(BusinessException.class,
                () -> service.create(OFFICIAL, "21456789001A", "Transportes S.A.", null, null, null));
    }

    @Test
    void theRutCannotRepeat() throws Exception {
        service.create(OFFICIAL, "214567890012", "Transportes S.A.", null, null, null);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.create(OFFICIAL, "214 567 890 012", "Otra S.A.", null, null, null));
        assertEquals("Ya hay una empresa con el RUT 214567890012.", error.getMessage());
    }

    @Test
    void theLegalNameIsRequired() {
        assertThrows(BusinessException.class, () -> service.create(OFFICIAL, "214567890012", " ", null, null, null));
    }

    @Test
    void longValuesAreRejected() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.create(OFFICIAL, "214567890012", "Transportes S.A.", null, "x".repeat(51), null));

        assertEquals("El Nro. de empresa no puede tener más de 50 caracteres.", error.getMessage());
    }

    @Test
    void theDetailHasUsersDriversVehiclesAndCases() throws Exception {
        CompanyView company = service.create(OFFICIAL, "214567890012", "Transportes S.A.", null, null, null);
        dao.citizen("Ana Pérez", "11111111", UserRole.CITIZEN);
        dao.driver("Juan Perez", "22222222");
        dao.vehicle("STP 4521");
        dao.inspectionCase("STP 4521");

        CompanyDetailView detail = service.detail(OFFICIAL, company.id());

        assertEquals("Transportes S.A.", detail.company().name());
        assertEquals(List.of(new CompanyDetailView.User(null, "Ana Pérez", "11111111", "CITIZEN", false)), detail.users());
        assertEquals(List.of(new CompanyDetailView.Driver(null, "Juan Perez", "22222222")), detail.drivers());
        assertEquals("STP 4521", detail.vehicles().get(0).licensePlate());
        assertEquals("STP 4521", detail.cases().get(0).licensePlate());
    }

    @Test
    void aUserWhoNeverLoggedInShowsAsPending() throws Exception {
        CompanyView company = service.create(OFFICIAL, "214567890012", "Transportes S.A.", null, null, null);
        UserAssignment assignment = new UserAssignment();
        assignment.setNationalId("33333333");
        assignment.setName("Pedro Gómez");
        assignment.setRole(UserRole.DRIVER);
        dao.pending.add(assignment);

        assertEquals(List.of(new CompanyDetailView.User(null, "Pedro Gómez", "33333333", "DRIVER", true)),
                service.detail(OFFICIAL, company.id()).users());
    }

    @Test
    void anUnknownCompanyIsAnError() {
        assertThrows(BusinessException.class, () -> service.detail(OFFICIAL, 99L));
        assertThrows(BusinessException.class, () -> service.detail(OFFICIAL, null));
    }

    @Test
    void anEmptyCompanyHasEmptyLists() throws Exception {
        CompanyView company = service.create(OFFICIAL, "214567890012", "Transportes S.A.", null, null, null);

        CompanyDetailView detail = service.detail(OFFICIAL, company.id());

        assertTrue(detail.users().isEmpty() && detail.drivers().isEmpty() && detail.vehicles().isEmpty()
                && detail.cases().isEmpty());
    }

    private static CompanyServiceBean service(CompanyDaoLocal dao) {
        try {
            CompanyServiceBean service = new CompanyServiceBean();
            Field field = CompanyServiceBean.class.getDeclaredField("dao");
            field.setAccessible(true);
            field.set(service, dao);
            return service;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // Una sola empresa con datos: alcanza para ver que el detalle trae todo
    private static final class MemoryDao implements CompanyDaoLocal {

        private final List<Company> companies = new ArrayList<>();
        private final List<CitizenProfile> citizens = new ArrayList<>();
        private final List<Driver> drivers = new ArrayList<>();
        private final List<Vehicle> vehicles = new ArrayList<>();
        private final List<InspectionCase> cases = new ArrayList<>();
        private final List<UserAssignment> pending = new ArrayList<>();

        void citizen(String name, String nationalId, UserRole role) {
            CitizenProfile profile = new CitizenProfile();
            profile.setName(name);
            profile.setNationalId(nationalId);
            profile.setRole(role);
            citizens.add(profile);
        }

        void driver(String name, String nationalId) {
            Driver driver = new Driver();
            driver.setName(name);
            driver.setNationalId(nationalId);
            drivers.add(driver);
        }

        void vehicle(String plate) {
            Vehicle vehicle = new Vehicle();
            vehicle.setLicensePlate(plate);
            vehicles.add(vehicle);
        }

        void inspectionCase(String plate) {
            Vehicle vehicle = new Vehicle();
            vehicle.setLicensePlate(plate);
            InspectionCase inspectionCase = new InspectionCase();
            inspectionCase.setType(uy.carga.domain.ViolationType.EXCESO_CARGA);
            inspectionCase.setStatus(uy.carga.domain.InspectionCaseStatus.NOTIFICADA);
            inspectionCase.setVehicle(vehicle);
            cases.add(inspectionCase);
        }

        @Override
        public List<Company> list() {
            return companies;
        }

        @Override
        public Company find(Long id) {
            return companies.stream().filter(company -> company.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public Company findByRut(String rut) {
            return companies.stream().filter(company -> company.getRut().equals(rut)).findFirst().orElse(null);
        }

        @Override
        public Company save(Company company) {
            company.setId((long) companies.size() + 1);
            companies.add(company);
            return company;
        }

        @Override
        public List<CitizenProfile> listCitizens(Long companyId) {
            return citizens;
        }

        @Override
        public List<UserAssignment> listPendingUsers(Long companyId) {
            return pending;
        }

        @Override
        public List<Driver> listDrivers(Long companyId) {
            return drivers;
        }

        @Override
        public List<Vehicle> listVehicles(Long companyId) {
            return vehicles;
        }

        @Override
        public List<InspectionCase> listCases(Long companyId) {
            return cases;
        }
    }
}
