package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.dto.CompanyDetailView;
import uy.carga.business.dto.CompanyView;
import uy.carga.business.dto.PublicPermitView;
import uy.carga.business.dto.VehiclePermitView;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        assertThrows(AccessDeniedException.class, () -> service.vehiclePermits(CITIZEN));
    }

    @Test
    void theVehiclesOfAllCompaniesComeWithThePermitStatus() throws Exception {
        LocalDate today = LocalDate.of(2026, 11, 9);
        Company north = company(1L, "Transportes del Norte S.A.", null);
        Company east = company(2L, "Transportes del Este S.A.", "Del Este");
        dao.vehicle("STP 4521", north, today.plusYears(1), today.minusDays(3));
        dao.vehicle("ABC 1234", east, null, today.plusDays(10));
        dao.vehicle("AAA 0001", north, today.plusDays(30), today.plusMonths(6));

        List<VehiclePermitView> permits = service.vehiclePermits(OFFICIAL, today);

        // Por empresa (nombre público si tiene) y después por matrícula
        assertEquals(List.of("ABC 1234", "AAA 0001", "STP 4521"),
                permits.stream().map(VehiclePermitView::licensePlate).toList());
        VehiclePermitView eastTruck = permits.get(0);
        assertEquals("Del Este", eastTruck.companyName());
        assertEquals(2L, eastTruck.companyId());
        assertEquals(PermitStatus.MISSING, eastTruck.pncStatus());
        assertEquals(PermitStatus.EXPIRING, eastTruck.itvStatus());
        assertEquals("Transportes del Norte S.A.", permits.get(2).companyName());
        assertEquals(PermitStatus.VALID, permits.get(2).pncStatus());
        assertEquals(PermitStatus.EXPIRED, permits.get(2).itvStatus());
        assertEquals(PermitStatus.EXPIRING, permits.get(1).pncStatus());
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
    void anyoneCanCheckPermitsByRutOrRegistrationNumber() throws Exception {
        LocalDate today = LocalDate.of(2026, 11, 14);
        CompanyView created = service.create(OFFICIAL, "21.456.789-0012", "Transportes del Litoral S.A.",
                "Litoral", "12345", null);
        Company company = dao.find(created.id());
        dao.vehicle("STP 4521", company, today.plusDays(10), today.plusYears(1));
        dao.vehicle("AAA 0001", company, today.plusYears(1), today.minusDays(1));

        PublicPermitView byRut = service.publicPermit("214567890012", today);

        assertEquals("214567890012", byRut.rut());
        assertEquals("Transportes del Litoral S.A.", byRut.name());
        assertEquals("Litoral", byRut.publicName());
        assertEquals("12345", byRut.registrationNumber());
        assertFalse(byRut.permitsCurrent());
        assertEquals(List.of("AAA 0001", "STP 4521"),
                byRut.vehicles().stream().map(VehiclePermitView::licensePlate).toList());
        assertEquals(byRut.rut(), service.publicPermit("  12345  ", today).rut());
    }

    @Test
    void aPermitAboutToExpireStillCountsAsCurrent() throws Exception {
        LocalDate today = LocalDate.of(2026, 11, 14);
        CompanyView created = service.create(OFFICIAL, "214567890012", "Transportes S.A.", null, "RF15-001", null);
        dao.vehicle("STP 4521", dao.find(created.id()), today.plusDays(30), today);

        assertTrue(service.publicPermit("rf15-001", today).permitsCurrent());
    }

    @Test
    void aCompanyWithoutVehiclesIsNotCurrent() throws Exception {
        service.create(OFFICIAL, "214567890012", "Transportes S.A.", null, "R-1", null);

        PublicPermitView view = service.publicPermit("R-1", LocalDate.of(2026, 11, 14));

        assertFalse(view.permitsCurrent());
        assertTrue(view.vehicles().isEmpty());
    }

    @Test
    void anUnknownCompanyOrABlankQueryFails() {
        LocalDate today = LocalDate.of(2026, 11, 14);
        BusinessException blank = assertThrows(BusinessException.class, () -> service.publicPermit("  ", today));
        BusinessException unknown = assertThrows(BusinessException.class, () -> service.publicPermit("999", today));

        assertEquals("Indicá el RUT o el Nro. de empresa.", blank.getMessage());
        assertEquals("No hay una empresa transportista con ese dato.", unknown.getMessage());
    }

    @Test
    void anEmptyCompanyHasEmptyLists() throws Exception {
        CompanyView company = service.create(OFFICIAL, "214567890012", "Transportes S.A.", null, null, null);

        CompanyDetailView detail = service.detail(OFFICIAL, company.id());

        assertTrue(detail.users().isEmpty() && detail.drivers().isEmpty() && detail.vehicles().isEmpty()
                && detail.cases().isEmpty());
    }

    private static Company company(Long id, String name, String publicName) {
        Company company = new Company();
        company.setId(id);
        company.setName(name);
        company.setPublicName(publicName);
        return company;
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

        void vehicle(String plate, Company company, LocalDate pncValidUntil, LocalDate itvValidUntil) {
            Vehicle vehicle = new Vehicle();
            vehicle.setLicensePlate(plate);
            vehicle.setCompany(company);
            vehicle.setPncValidUntil(pncValidUntil);
            vehicle.setItvValidUntil(itvValidUntil);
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
        public Company findByRegistrationNumber(String registrationNumber) {
            if (registrationNumber == null) {
                return null;
            }
            String wanted = registrationNumber.trim();
            return companies.stream()
                    .filter(company -> company.getRegistrationNumber() != null
                            && company.getRegistrationNumber().equalsIgnoreCase(wanted))
                    .findFirst()
                    .orElse(null);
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
        public List<Vehicle> listAllVehicles() {
            return vehicles;
        }

        @Override
        public List<InspectionCase> listCases(Long companyId) {
            return cases;
        }
    }
}
