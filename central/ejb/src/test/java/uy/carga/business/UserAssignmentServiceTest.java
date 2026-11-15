package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.dto.AssignmentView;
import uy.carga.business.dto.DirectoryEntry;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.UserRole;
import uy.carga.persistence.UserAssignmentDaoLocal;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Asociación de usuarios por cédula (RF-07), sin base: perfiles, pendientes y choferes en memoria.
 */
class UserAssignmentServiceTest {

    private static final Actor OFFICIAL = new Actor("funcionario", UserRole.OFFICIAL, null);
    private static final Actor ADMIN = new Actor("admin", UserRole.ADMIN, null);
    private static final Actor CITIZEN = new Actor("ciudadano", UserRole.CITIZEN, 1L);

    private final MemoryDao dao = new MemoryDao();
    private final UserAssignmentServiceBean service = service(dao);
    private final Company litoral = dao.company(1L, "Transportes del Litoral");
    private final Company este = dao.company(2L, "Transportes del Este");

    @Test
    void onlyAnOfficialAssociatesToACompany() {
        assertThrows(AccessDeniedException.class,
                () -> service.assignToCompany(CITIZEN, 1L, "12345678", "Ana", UserRole.CITIZEN));
        assertThrows(AccessDeniedException.class,
                () -> service.assignToCompany(ADMIN, 1L, "12345678", "Ana", UserRole.CITIZEN));
    }

    @Test
    void anAdministratorSeesEveryGubuyPerson() throws AccessDeniedException {
        dao.profile("11111111", "Ana", UserRole.CITIZEN, litoral);
        dao.profile("22222222", "Juan", null, null);
        assertThrows(AccessDeniedException.class, () -> service.listDirectory(OFFICIAL));
        List<DirectoryEntry> people = service.listDirectory(ADMIN);
        assertEquals(2, people.size());
        assertEquals("Ana", people.get(0).name());
        assertEquals("CITIZEN", people.get(0).role());
        assertEquals("Transportes del Litoral", people.get(0).companyName());
        assertFalse(people.get(0).pending());
        assertEquals("Juan", people.get(1).name());
        assertNull(people.get(1).role());
    }

    @Test
    void onlyAnAdministratorGivesTheOfficialRole() {
        assertThrows(AccessDeniedException.class, () -> service.assignOfficial(OFFICIAL, "12345678", "Ana"));
        assertThrows(AccessDeniedException.class, () -> service.listOfficials(OFFICIAL));
        assertThrows(AccessDeniedException.class, () -> service.listDirectory(OFFICIAL));
    }

    @Test
    void someoneWhoAlreadyLoggedInIsAssociatedRightAway() throws Exception {
        CitizenProfile ana = dao.profile("12345678", "Ana", null, null);

        AssignmentView view = service.assignToCompany(OFFICIAL, 1L, "1.234.567-8", null, UserRole.CITIZEN);

        assertFalse(view.pending());
        assertSame(litoral, ana.getCompany());
        assertEquals(UserRole.CITIZEN, ana.getRole());
        assertTrue(dao.pending.isEmpty());
    }

    @Test
    void someoneWhoNeverLoggedInStaysPending() throws Exception {
        AssignmentView view = service.assignToCompany(OFFICIAL, 1L, "12345678", "Ana", UserRole.CITIZEN);

        assertTrue(view.pending());
        UserAssignment pending = dao.pending.get(0);
        assertEquals("12345678", pending.getNationalId());
        assertSame(litoral, pending.getCompany());
        assertEquals("funcionario", pending.getCreatedBy());
    }

    @Test
    void theFirstLoginAppliesThePendingAssignment() throws Exception {
        service.assignToCompany(OFFICIAL, 1L, "12345678", "Ana", UserRole.DRIVER);
        CitizenProfile ana = dao.profile("12345678", "Ana", null, null);

        service.applyPending(ana);

        assertSame(litoral, ana.getCompany());
        assertEquals(UserRole.DRIVER, ana.getRole());
        assertTrue(dao.pending.isEmpty());
    }

    @Test
    void withoutPendingAssignmentTheProfileStaysAsIs() {
        CitizenProfile ana = dao.profile("12345678", "Ana", null, null);

        service.applyPending(ana);

        assertNull(ana.getRole());
    }

    @Test
    void associatingADriverCreatesItsDriverRecord() throws Exception {
        service.assignToCompany(OFFICIAL, 1L, "45000001", "Carlos Rodríguez", UserRole.DRIVER);

        Driver driver = dao.drivers.get(0);
        assertEquals("Carlos Rodríguez", driver.getName());
        assertEquals("45000001", driver.getNationalId());
        assertSame(litoral, driver.getCompany());
    }

    @Test
    void aDriverWhoNeverLoggedInNeedsAName() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.assignToCompany(OFFICIAL, 1L, "45000001", " ", UserRole.DRIVER));

        assertEquals("El nombre del chofer es obligatorio.", error.getMessage());
        assertTrue(dao.pending.isEmpty() && dao.drivers.isEmpty());
    }

    @Test
    void aDriverOfAnotherCompanyIsRejected() {
        dao.driver("45000001", este);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.assignToCompany(OFFICIAL, 1L, "45000001", "Carlos", UserRole.DRIVER));

        assertEquals("El chofer 45000001 ya es de otra empresa: Transportes del Este", error.getMessage());
        assertTrue(dao.pending.isEmpty());
    }

    @Test
    void someoneOfAnotherCompanyIsRejected() {
        CitizenProfile ana = dao.profile("12345678", "Ana", UserRole.CITIZEN, este);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.assignToCompany(OFFICIAL, 1L, "12345678", null, UserRole.CITIZEN));

        assertEquals("La cédula 12345678 ya es de otra empresa: Transportes del Este", error.getMessage());
        assertSame(este, ana.getCompany());
    }

    @Test
    void anOfficialIsNotAssociatedToACompany() {
        dao.profile("12345678", "Ana", UserRole.OFFICIAL, null);

        assertThrows(BusinessException.class,
                () -> service.assignToCompany(OFFICIAL, 1L, "12345678", null, UserRole.CITIZEN));
    }

    @Test
    void onlyCitizenOrDriver() {
        assertThrows(BusinessException.class,
                () -> service.assignToCompany(OFFICIAL, 1L, "12345678", "Ana", UserRole.OFFICIAL));
    }

    @Test
    void theNationalIdHasSixToEightDigits() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.assignToCompany(OFFICIAL, 1L, "12345", "Ana", UserRole.CITIZEN));

        assertEquals("La cédula tiene que tener entre 6 y 8 dígitos.", error.getMessage());
        assertThrows(BusinessException.class,
                () -> service.assignToCompany(OFFICIAL, 1L, "1234567A", "Ana", UserRole.CITIZEN));
    }

    @Test
    void anUnknownCompanyIsAnError() {
        assertThrows(BusinessException.class,
                () -> service.assignToCompany(OFFICIAL, 99L, "12345678", "Ana", UserRole.CITIZEN));
    }

    @Test
    void theAdministratorGivesTheOfficialRole() throws Exception {
        CitizenProfile ana = dao.profile("12345678", "Ana", null, null);

        service.assignOfficial(ADMIN, "12345678", null);
        service.assignOfficial(ADMIN, "87654321", "Beto");

        assertEquals(UserRole.OFFICIAL, ana.getRole());
        assertNull(ana.getCompany());
        assertEquals(List.of(new AssignmentView("12345678", "Ana", "OFFICIAL", null, false),
                new AssignmentView("87654321", "Beto", "OFFICIAL", null, true)), service.listOfficials(ADMIN));
    }

    @Test
    void someoneOfACompanyIsNotMadeAnOfficial() {
        dao.profile("12345678", "Ana", UserRole.CITIZEN, litoral);

        assertThrows(BusinessException.class, () -> service.assignOfficial(ADMIN, "12345678", null));
    }

    private static UserAssignmentServiceBean service(UserAssignmentDaoLocal dao) {
        try {
            UserAssignmentServiceBean service = new UserAssignmentServiceBean();
            Field field = UserAssignmentServiceBean.class.getDeclaredField("dao");
            field.setAccessible(true);
            field.set(service, dao);
            return service;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class MemoryDao implements UserAssignmentDaoLocal {

        private final List<Company> companies = new ArrayList<>();
        private final List<CitizenProfile> profiles = new ArrayList<>();
        private final List<UserAssignment> pending = new ArrayList<>();
        private final List<Driver> drivers = new ArrayList<>();

        Company company(Long id, String name) {
            Company company = new Company();
            company.setId(id);
            company.setName(name);
            companies.add(company);
            return company;
        }

        CitizenProfile profile(String nationalId, String name, UserRole role, Company company) {
            CitizenProfile profile = new CitizenProfile();
            profile.setNationalId(nationalId);
            profile.setName(name);
            profile.setRole(role);
            profile.setCompany(company);
            profiles.add(profile);
            return profile;
        }

        void driver(String nationalId, Company company) {
            Driver driver = new Driver();
            driver.setNationalId(nationalId);
            driver.setCompany(company);
            drivers.add(driver);
        }

        @Override
        public Company findCompany(Long id) {
            return companies.stream().filter(company -> company.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public CitizenProfile findProfile(String nationalId) {
            return profiles.stream().filter(p -> nationalId.equals(p.getNationalId())).findFirst().orElse(null);
        }

        @Override
        public UserAssignment findPending(String nationalId) {
            return pending.stream().filter(a -> nationalId.equals(a.getNationalId())).findFirst().orElse(null);
        }

        @Override
        public List<UserAssignment> listPendingByCompany(Long companyId) {
            return pending.stream().filter(a -> a.getCompany() != null && a.getCompany().getId().equals(companyId))
                    .toList();
        }

        @Override
        public List<UserAssignment> listPendingByRole(UserRole role) {
            return pending.stream().filter(a -> a.getRole() == role).toList();
        }

        @Override
        public List<CitizenProfile> listProfilesByRole(UserRole role) {
            return profiles.stream().filter(p -> p.getRole() == role).toList();
        }

        @Override
        public List<CitizenProfile> listProfiles() {
            return List.copyOf(profiles);
        }

        @Override
        public List<UserAssignment> listPending() {
            return List.copyOf(pending);
        }

        @Override
        public UserAssignment savePending(UserAssignment assignment) {
            if (!pending.contains(assignment)) {
                pending.add(assignment);
            }
            return assignment;
        }

        @Override
        public void deletePending(UserAssignment assignment) {
            pending.remove(assignment);
        }

        @Override
        public Driver findDriver(String nationalId) {
            return drivers.stream().filter(d -> nationalId.equals(d.getNationalId())).findFirst().orElse(null);
        }

        @Override
        public Driver saveDriver(Driver driver) {
            drivers.add(driver);
            return driver;
        }
    }
}
