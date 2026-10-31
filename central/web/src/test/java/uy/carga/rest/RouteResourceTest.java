package uy.carga.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import uy.carga.business.RouteServiceBean;
import uy.carga.domain.Position;
import uy.carga.domain.Waybill;
import uy.carga.mock.SessionUser;
import uy.carga.persistence.PositionRepository;
import uy.carga.persistence.WaybillDaoLocal;

/**
 * Los casos que iban a mirarse en el navegador (T6), mientras el login de gub.uy no anda: sin
 * sesión 401, sin el rol 403, Guía que no existe 404 y funcionario 200. El recurso y el servicio
 * son los reales; la sesión, el repositorio y el DAO son dobles. Lo que no cubre es el
 * contenedor (la inyección y el ruteo de JAX-RS): eso lo muestra el despliegue, con el 401.
 */
class RouteResourceTest {

    private static final Long WAYBILL = 1L;
    private static final String ROUTE = "{\"type\":\"FeatureCollection\",\"features\":[]}";

    private final RouteResource resource = resource();

    @Test
    void withoutSessionIs401() {
        assertEquals(401, resource.route(WAYBILL, request(null)).getStatus());
    }

    // Es lo que queda después de un login fallido: /login/gubuy crea la sesión para guardar el
    // state antes de ir a gub.uy, y el usuario no llega nunca
    @Test
    void sessionWithoutUserIs401() {
        assertEquals(401, resource.route(WAYBILL, request(session(null))).getStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CITIZEN", "DRIVER"})
    void withoutTheOfficialRoleIs403(String role) {
        assertEquals(403, resource.route(WAYBILL, request(session(user(role)))).getStatus());
    }

    @Test
    void anOfficialGetsTheRoute() {
        Response response = resource.route(WAYBILL, request(session(user("OFFICIAL"))));
        assertEquals(200, response.getStatus());
        assertEquals(ROUTE, response.getEntity());
    }

    @Test
    void aWaybillThatDoesNotExistIs404() {
        assertEquals(404, resource.route(2L, request(session(user("OFFICIAL")))).getStatus());
    }

    private static SessionUser user(String role) {
        return new SessionUser(1L, "uid", "Nombre", "mail@example.com", "12345678", role, 1L, "Empresa");
    }

    private static HttpServletRequest request(HttpSession session) {
        return fake(HttpServletRequest.class, (method, args) -> "getSession".equals(method) ? session : null);
    }

    private static HttpSession session(SessionUser user) {
        return fake(HttpSession.class, (method, args) ->
                "getAttribute".equals(method) && SessionUser.SESSION_KEY.equals(args[0]) ? user : null);
    }

    // HttpServletRequest tiene decenas de métodos y el recurso usa uno solo: el resto devuelve null
    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, BiFunction<String, Object[], Object> answer) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> answer.apply(method.getName(), args));
    }

    // En el servidor los campos los inyecta el contenedor; acá se ponen a mano
    private static RouteResource resource() {
        PositionRepository positions = new PositionRepository() {
            @Override
            public boolean save(Position position) {
                throw new UnsupportedOperationException();
            }

            @Override
            public String routeGeoJson(Long waybillId) {
                return ROUTE;
            }
        };
        WaybillDaoLocal waybills = new WaybillDaoLocal() {
            @Override
            public Waybill find(Long id) {
                return WAYBILL.equals(id) ? new Waybill() : null;
            }

            @Override
            public Waybill save(Waybill waybill) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Waybill update(Waybill waybill) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<Waybill> listByCompany(Long companyId) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<Waybill> listAssignedToDriver(Long driverId) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<Waybill> pendingGeocodes() {
                return List.of();
            }

            @Override
            public List<Waybill> pendingRoutes() {
                return List.of();
            }
        };
        try {
            RouteServiceBean service = new RouteServiceBean();
            set(service, "positions", positions);
            set(service, "waybills", waybills);
            RouteResource resource = new RouteResource();
            set(resource, "routes", service);
            return resource;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
