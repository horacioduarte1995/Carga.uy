package uy.carga.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.business.CompanyProfileServiceLocal;
import uy.carga.business.dto.CompanyProfileData;
import uy.carga.business.dto.CompanyProfileView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

class CompanyRestResourceTest {

    private static final Long COMPANY = 7L;

    private final RecordingProfiles profiles = new RecordingProfiles();
    private final CompanyRestResource resource = resource(profiles);

    @Test
    void withoutSessionIs401() {
        Response response = resource.get(request(null));

        assertEquals(401, response.getStatus());
        assertEquals("NO_AUTENTICADO", ((InspectionError) response.getEntity()).getCodigo());
        assertEquals("Sesion requerida.", ((InspectionError) response.getEntity()).getMensaje());
        assertNull(profiles.actor);
    }

    @Test
    void wrongRoleIs403() {
        Response response = resource.get(request(session(user("DRIVER", COMPANY))));

        assertEquals(403, response.getStatus());
        assertEquals("NO_AUTORIZADO", ((InspectionError) response.getEntity()).getCodigo());
        assertNull(profiles.updated);
    }

    @Test
    void invalidDataIs400() {
        profiles.error = new BusinessException("La razón social es obligatoria.");
        CompanyProfileData data = new CompanyProfileData();
        data.setName(" ");

        Response response = resource.update(data, request(session(user("CITIZEN", COMPANY))));

        assertEquals(400, response.getStatus());
        assertEquals("DATO_INVALIDO", ((InspectionError) response.getEntity()).getCodigo());
        assertEquals("La razón social es obligatoria.", ((InspectionError) response.getEntity()).getMensaje());
    }

    @Test
    void updateUsesTheSessionCompany() throws Exception {
        CompanyProfileData data = new CompanyProfileData();
        data.setName("Transportes del Sur S.A.");

        Response response = resource.update(data, request(session(user("CITIZEN", COMPANY))));

        assertEquals(200, response.getStatus());
        assertEquals(COMPANY, profiles.actor.getCompanyId());
        assertEquals(UserRole.CITIZEN, profiles.actor.getRole());
        assertEquals("Transportes del Sur S.A.", profiles.updated.getName());
    }

    private static SessionUser user(String role, Long companyId) {
        return new SessionUser(1L, "uid", "Ana", "ana@example.com", "12345678", role, companyId, "Empresa");
    }

    private static HttpServletRequest request(HttpSession session) {
        return fake(HttpServletRequest.class, (method, args) -> "getSession".equals(method) ? session : null);
    }

    private static HttpSession session(SessionUser user) {
        return fake(HttpSession.class, (method, args) ->
                "getAttribute".equals(method) && SessionUser.SESSION_KEY.equals(args[0]) ? user : null);
    }

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, BiFunction<String, Object[], Object> answer) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> answer.apply(method.getName(), args == null ? new Object[0] : args));
    }

    private static CompanyRestResource resource(CompanyProfileServiceLocal service) {
        try {
            CompanyRestResource resource = new CompanyRestResource();
            Field field = CompanyRestResource.class.getDeclaredField("profiles");
            field.setAccessible(true);
            field.set(resource, service);
            return resource;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class RecordingProfiles implements CompanyProfileServiceLocal {

        private Actor actor;
        private CompanyProfileData updated;
        private BusinessException error;

        @Override
        public CompanyProfileView get(Actor actor) throws AccessDeniedException, BusinessException {
            return answer(actor, null);
        }

        @Override
        public CompanyProfileView update(Actor actor, CompanyProfileData data) throws AccessDeniedException, BusinessException {
            return answer(actor, data);
        }

        private CompanyProfileView answer(Actor actor, CompanyProfileData data) throws AccessDeniedException, BusinessException {
            if (actor.getRole() != UserRole.CITIZEN || actor.getCompanyId() == null) {
                throw new AccessDeniedException("Solo el ciudadano responsable de la empresa puede gestionar su perfil.");
            }
            if (error != null) {
                throw error;
            }
            this.actor = actor;
            this.updated = data;
            return new CompanyProfileView(actor.getCompanyId(), "214567890012",
                    data == null ? "Transportes S.A." : data.getName(), null, null, null);
        }
    }
}
