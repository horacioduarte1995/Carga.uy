package uy.carga.business;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.domain.Waybill;
import uy.carga.domain.Position;
import uy.carga.mock.SessionUser;
import uy.carga.persistence.WaybillDaoLocal;
import uy.carga.persistence.PositionRepository;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * R6.4: el rol se controla en la capa de servicios (letra, Seguridad 3). Sin servidor: el
 * repositorio y el DAO son dobles, porque lo que se prueba es la regla, no el SQL.
 */
class RouteServiceBeanTest {

    private static final Long WAYBILL = 1L;
    private static final String ROUTE = "{\"type\":\"FeatureCollection\",\"features\":[]}";

    private final RouteServiceLocal service = service();

    @Test
    void withoutUserIsDenied() {
        assertThrows(AccessDeniedException.class, () -> service.routeOf(WAYBILL, null));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"CITIZEN", "DRIVER"})
    void onlyAnOfficialGetsTheRoute(String role) {
        assertThrows(AccessDeniedException.class, () -> service.routeOf(WAYBILL, user(role)));
    }

    @Test
    void anOfficialGetsTheRoute() throws AccessDeniedException {
        assertEquals(Optional.of(ROUTE), service.routeOf(WAYBILL, user("OFFICIAL")));
    }

    @Test
    void aWaybillThatDoesNotExistHasNoRoute() throws AccessDeniedException {
        assertEquals(Optional.empty(), service.routeOf(2L, user("OFFICIAL")));
    }

    private static SessionUser user(String role) {
        return new SessionUser(1L, "uid", "Nombre", "mail@example.com", "12345678", role, 1L, "Empresa");
    }

    // En el servidor los dos campos los inyecta el contenedor; acá se ponen a mano
    private static RouteServiceLocal service() {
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
            return service;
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
