package uy.carga.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.business.TripMonitorServiceLocal;
import uy.carga.business.dto.TripDetail;
import uy.carga.business.dto.TripPage;
import uy.carga.business.dto.TripSummary;
import uy.carga.business.dto.WeighingPage;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.UserRole;
import uy.carga.domain.WaybillStatus;
import uy.carga.mock.SessionUser;

/** 401 sin sesión, 403 sin el rol, 404 si la guía no está y 200 para el funcionario. */
class OfficialTripRestResourceTest {

    private final OfficialTripRestResource trips = resource(new OfficialTripRestResource(), "trips");
    private final OfficialWeighingRestResource weighings = resource(new OfficialWeighingRestResource(), "trips");

    @Test
    void withoutSessionIs401() {
        assertEquals(401, trips.list("IN_PROGRESS", null, null, null, null, "1", "20", request(null)).getStatus());
        assertEquals(401, weighings.list(null, null, null, "1", "20", request(null)).getStatus());
    }

    @Test
    void aCitizenIs403() {
        HttpServletRequest citizen = request(session(user("CITIZEN")));
        assertEquals(403, trips.list("IN_PROGRESS", null, null, null, null, "1", "20", citizen).getStatus());
        assertEquals(403, trips.detail(1L, citizen).getStatus());
        assertEquals(403, weighings.list(null, null, null, "1", "20", citizen).getStatus());
    }

    @Test
    void anOfficialGetsTheList() {
        Response response = trips.list("IN_PROGRESS", null, null, null, null, "1", "20", request(session(user("OFFICIAL"))));
        assertEquals(200, response.getStatus());
        assertEquals(0L, ((TripPage) response.getEntity()).getTotal());
    }

    @Test
    void aMissingTripIs404() {
        assertEquals(404, trips.detail(9L, request(session(user("OFFICIAL")))).getStatus());
    }

    @Test
    void anOfficialGetsTheTrip() {
        Response response = trips.detail(1L, request(session(user("OFFICIAL"))));
        assertEquals(200, response.getStatus());
        assertEquals(1L, ((TripDetail) response.getEntity()).getId());
    }

    @Test
    void aBadStatusIs400() {
        assertEquals(400, trips.list("ASSIGNED", null, null, null, null, "1", "20", request(session(user("OFFICIAL")))).getStatus());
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

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, BiFunction<String, Object[], Object> answer) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> answer.apply(method.getName(), args));
    }

    private static <T> T resource(T resource, String field) {
        try {
            Field target = resource.getClass().getDeclaredField(field);
            target.setAccessible(true);
            target.set(resource, new Gate());
            return resource;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** El servicio de verdad está cubierto en TripMonitorServiceBeanTest. Acá solo se mira el código HTTP. */
    private static final class Gate implements TripMonitorServiceLocal {

        @Override
        public TripPage list(Actor actor, String status, String from, String to, String companyId, String licensePlate,
                             String page, String size) throws AccessDeniedException, BusinessException {
            official(actor);
            if (!"IN_PROGRESS".equals(status) && !"FINISHED".equals(status)) {
                throw new BusinessException("El estado tiene que ser en curso o realizado.");
            }
            return new TripPage(List.of(), 0, 1, 20);
        }

        @Override
        public Optional<TripDetail> detail(Actor actor, Long waybillId) throws AccessDeniedException {
            official(actor);
            if (Long.valueOf(9L).equals(waybillId)) {
                return Optional.empty();
            }
            TripSummary summary = new TripSummary(1L, WaybillStatus.IN_PROGRESS, LocalDate.of(2026, 11, 14),
                    "Montevideo", "Paysandú", 1L, "Empresa", "STP 4521", null, null, null, false);
            return Optional.of(new TripDetail(summary, List.of(),
                    "{\"type\":\"FeatureCollection\",\"features\":[]}", null, List.of(), 500));
        }

        @Override
        public WeighingPage weighings(Actor actor, String from, String to, String licensePlate, String page, String size)
                throws AccessDeniedException {
            official(actor);
            return new WeighingPage(List.of(), 0, 1, 20);
        }

        private static void official(Actor actor) throws AccessDeniedException {
            if (actor.getRole() != UserRole.OFFICIAL) {
                throw new AccessDeniedException("Solo un funcionario puede monitorear viajes y pesajes.");
            }
        }
    }
}
