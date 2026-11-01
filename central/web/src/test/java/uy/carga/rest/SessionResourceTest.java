package uy.carga.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import uy.carga.business.AuthServiceLocal;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;
import uy.carga.rest.SessionResource.LinkRequest;
import uy.carga.rest.SessionResource.SessionBody;

class SessionResourceTest {

    private final Map<String, Object> attributes = new HashMap<>();
    private final RecordingAuth auth = new RecordingAuth();
    private final SessionResource resource = resource(auth);

    @Test
    void withoutSessionIs401() {
        HttpServletRequest request = request(null);
        assertEquals(401, resource.session(request).getStatus());
        assertEquals(401, resource.companies(request).getStatus());
        assertEquals(401, resource.link(link(3L, "CITIZEN"), request).getStatus());
    }

    @Test
    void sessionReturnsRoleCompanyNameAndNationalId() {
        attributes.put(SessionUser.SESSION_KEY, user(null));
        SessionBody body = (SessionBody) resource.session(request(session())).getEntity();
        assertEquals("dev-ana", body.usuarioId);
        assertNull(body.rol);
        assertNull(body.empresaId);
        assertEquals("Ana", body.nombre);
        assertEquals("12345678", body.cedula);
        assertNull(body.aviso);
        assertEquals(1, auth.finds);
    }

    @Test
    void backofficeSessionDoesNotReadCitizenProfile() {
        auth.notice = "La PDI no respondió.";
        attributes.put(
                SessionUser.SESSION_KEY,
                new SessionUser(1L, "ana", "Ana Admin", null, null, "ADMIN", null, null));

        SessionBody admin = (SessionBody) resource.session(request(session())).getEntity();

        attributes.put(
                SessionUser.SESSION_KEY,
                new SessionUser(2L, "leo", "Leo", null, null, "AUTHORITY", null, null));
        SessionBody authority = (SessionBody) resource.session(request(session())).getEntity();

        assertEquals("ADMIN", admin.rol);
        assertNull(admin.aviso);
        assertNull(admin.empresaId);
        assertEquals("AUTHORITY", authority.rol);
        assertNull(authority.aviso);
        assertEquals(0, auth.finds);
    }

    @Test
    void citizenSessionStillReadsThePdiNotice() {
        auth.notice = "La PDI no respondió.";
        attributes.put(
                SessionUser.SESSION_KEY,
                new SessionUser(9L, "dev-ana", "Ana", null, "12345678", "CITIZEN", 3L, "Acme"));

        SessionBody body = (SessionBody) resource.session(request(session())).getEntity();

        assertEquals("La PDI no respondió.", body.aviso);
        assertEquals(1, auth.finds);
    }

    @Test
    void companiesComeFromTheAuthService() {
        attributes.put(SessionUser.SESSION_KEY, user(null));
        Response response = resource.companies(request(session()));
        assertEquals(200, response.getStatus());
        assertSame(auth.companies, response.getEntity());
    }

    @Test
    void linkStoresTheUpdatedSession() {
        attributes.put(SessionUser.SESSION_KEY, user(null));
        Response response = resource.link(link(3L, "DRIVER"), request(session()));
        SessionBody body = (SessionBody) response.getEntity();
        SessionUser stored = (SessionUser) attributes.get(SessionUser.SESSION_KEY);

        assertEquals(200, response.getStatus());
        assertEquals(9L, auth.linkedProfile);
        assertEquals(3L, auth.linkedCompany);
        assertEquals(UserRole.DRIVER, auth.linkedRole);
        assertEquals("DRIVER", body.rol);
        assertEquals(3L, body.empresaId);
        assertEquals(3L, stored.getCompanyId());
        assertEquals("DRIVER", stored.getRole());
    }

    @Test
    void unknownCompanyDoesNotReplaceTheSession() {
        SessionUser original = user(null);
        attributes.put(SessionUser.SESSION_KEY, original);
        auth.failure = new BusinessException("La empresa no existe.");

        Response response = resource.link(link(99L, "CITIZEN"), request(session()));

        assertEquals(400, response.getStatus());
        assertSame(original, attributes.get(SessionUser.SESSION_KEY));
    }

    private static LinkRequest link(Long companyId, String role) {
        LinkRequest body = new LinkRequest();
        body.companyId = companyId;
        body.role = role;
        return body;
    }

    private static SessionUser user(Long companyId) {
        return new SessionUser(9L, "dev-ana", "Ana", "ana@example.com", "12345678", null, companyId, null);
    }

    private HttpSession session() {
        return fake(HttpSession.class, (method, args) -> switch (method) {
            case "getAttribute" -> attributes.get(args[0]);
            case "setAttribute" -> {
                attributes.put((String) args[0], args[1]);
                yield null;
            }
            default -> null;
        });
    }

    private static HttpServletRequest request(HttpSession session) {
        return fake(HttpServletRequest.class, (method, args) -> "getSession".equals(method) ? session : null);
    }

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, BiFunction<String, Object[], Object> answer) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> answer.apply(method.getName(), args));
    }

    private static SessionResource resource(AuthServiceLocal service) {
        try {
            SessionResource resource = new SessionResource();
            Field field = SessionResource.class.getDeclaredField("auth");
            field.setAccessible(true);
            field.set(resource, service);
            return resource;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class RecordingAuth implements AuthServiceLocal {

        private final List<Company> companies = List.of(company(3L));
        private Long linkedProfile;
        private Long linkedCompany;
        private UserRole linkedRole;
        private BusinessException failure;
        private int finds;
        private String notice;

        @Override
        public CitizenProfile linkCompany(Long profileId, Long companyId, UserRole role) throws BusinessException {
            if (failure != null) {
                throw failure;
            }
            linkedProfile = profileId;
            linkedCompany = companyId;
            linkedRole = role;
            Company company = company(companyId);
            CitizenProfile profile = new CitizenProfile();
            profile.setUid("dev-ana");
            profile.setName("Ana");
            profile.setNationalId("12345678");
            profile.setCompany(company);
            profile.setRole(role);
            return profile;
        }

        @Override
        public List<Company> listCompanies() {
            return companies;
        }

        @Override
        public CitizenProfile findByUid(String uid) {
            finds++;
            if (notice == null) {
                return null;
            }
            CitizenProfile profile = new CitizenProfile();
            profile.setPdiNotice(notice);
            return profile;
        }

        @Override
        public CitizenProfile createProfile(String uid, String name, String email, String nationalId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CitizenProfile refreshPending(String uid) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void completePendingProfiles() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void recordLoginEvent(String identifier, String result, String detail) {
            throw new UnsupportedOperationException();
        }

        private static Company company(Long id) {
            Company company = new Company();
            company.setId(id);
            company.setName("Transportes del Este");
            company.setRut("210000000000");
            return company;
        }
    }
}
