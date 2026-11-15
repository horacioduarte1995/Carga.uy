package uy.carga.business;

import jakarta.persistence.EntityManager;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.AssignmentView;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.integration.pdi.PdiGateway;
import uy.carga.integration.pdi.PdiLookup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * El primer ingreso con gub.uy (RF-07): la empresa y el rol ya no los elige cada uno; los toma
 * de la asignación que dejaron el funcionario o el administrador para su cédula.
 */
class AuthServiceBeanTest {

    @Test
    void theFirstLoginTakesThePendingAssignment() throws Exception {
        Company acme = new Company();
        acme.setId(9L);
        RecordingAssignments assignments = new RecordingAssignments(UserRole.DRIVER, acme);

        CitizenProfile profile = service(assignments).createProfile("uid-ana", "Ana", "ana@example.com", "12345678");

        assertEquals(List.of("12345678"), assignments.applied);
        assertEquals(UserRole.DRIVER, profile.getRole());
        assertSame(acme, profile.getCompany());
    }

    @Test
    void withoutAssignmentTheProfileWaitsWithoutRole() throws Exception {
        CitizenProfile profile = service(new RecordingAssignments(null, null))
                .createProfile("uid-ana", "Ana", "ana@example.com", "12345678");

        assertNull(profile.getRole());
        assertNull(profile.getCompany());
    }

    private static AuthServiceBean service(UserAssignmentServiceLocal assignments) throws Exception {
        AuthServiceBean service = new AuthServiceBean();
        set(service, "em", em());
        set(service, "pdi", new PdiGateway() {
            @Override
            public PdiLookup lookup(String nationalId) {
                return new PdiLookup.NotFound();
            }
        });
        set(service, "assignments", assignments);
        return service;
    }

    private static EntityManager em() {
        return (EntityManager) Proxy.newProxyInstance(
                EntityManager.class.getClassLoader(),
                new Class<?>[] {EntityManager.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "persist" -> null;
                    case "toString" -> "em";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    // Como si el funcionario hubiera asociado esa cédula; role null es que nadie la asoció
    private static final class RecordingAssignments implements UserAssignmentServiceLocal {

        private final UserRole role;
        private final Company company;
        private final List<String> applied = new ArrayList<>();

        RecordingAssignments(UserRole role, Company company) {
            this.role = role;
            this.company = company;
        }

        @Override
        public CitizenProfile applyPending(CitizenProfile profile) {
            applied.add(profile.getNationalId());
            if (role != null) {
                profile.setRole(role);
                profile.setCompany(company);
            }
            return profile;
        }

        @Override
        public AssignmentView assignToCompany(Actor actor, Long companyId, String nationalId, String name, UserRole role) {
            throw new UnsupportedOperationException();
        }

        @Override
        public AssignmentView assignOfficial(Actor actor, String nationalId, String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<AssignmentView> listOfficials(Actor actor) {
            throw new UnsupportedOperationException();
        }

        @Override
        public java.util.List<uy.carga.business.dto.DirectoryEntry> listDirectory(Actor actor) {
            throw new UnsupportedOperationException();
        }
    }
}
