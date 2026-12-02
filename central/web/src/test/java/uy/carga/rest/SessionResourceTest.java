package uy.carga.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import uy.carga.business.AuthServiceBean;
import uy.carga.business.AuthServiceLocal;
import uy.carga.domain.CitizenProfile;
import uy.carga.mock.SessionUser;
import uy.carga.rest.SessionResource.SessionBody;

class SessionResourceTest {

    private final Map<String, Object> attributes = new HashMap<>();
    private final RecordingAuth auth = new RecordingAuth();
    private final SessionResource resource = resource(auth);

    @Test
    void withoutSessionIs401() {
        HttpServletRequest request = request(null);
        assertEquals(401, resource.session(request).getStatus());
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
    void citizenSessionHidesTheDnicNotice() {
        auth.notice = "La PDI no respondió. Los datos de la DNIC se completan cuando vuelva a estar disponible.";
        attributes.put(
                SessionUser.SESSION_KEY,
                new SessionUser(9L, "dev-ana", "Ana", null, "12345678", "CITIZEN", 3L, "Acme"));

        SessionBody body = (SessionBody) resource.session(request(session())).getEntity();

        assertNull(body.aviso);
        assertEquals(1, auth.finds);
    }

    @Test
    void citizenSessionKeepsTheMinorNotice() {
        auth.notice = AuthServiceBean.MINOR;
        attributes.put(
                SessionUser.SESSION_KEY,
                new SessionUser(9L, "dev-ana", "Ana", null, "12345678", "CITIZEN", 3L, "Acme"));

        SessionBody body = (SessionBody) resource.session(request(session())).getEntity();

        assertEquals(AuthServiceBean.MINOR, body.aviso);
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

        private int finds;
        private String notice;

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
        public CitizenProfile relinkByNationalId(String uid, String nationalId) {
            throw new UnsupportedOperationException();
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
    }
}

