package uy.carga.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.business.WaybillServiceBean;
import uy.carga.business.WaybillServiceLocal;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.mock.SessionUser;

class WaybillRestResourceTest {

    private static final Long COMPANY = 7L;
    private static final Long OTHER = 8L;

    private final RecordingWaybills waybills = new RecordingWaybills();
    private final WaybillRestResource resource = resource(waybills);

    @Test
    void withoutSessionIs401() {
        assertEquals(401, resource.list(request(null)).getStatus());
    }

    @Test
    void withoutCompanyIs403() {
        assertEquals(403, resource.list(request(session(user(null, "Ana")))).getStatus());
    }

    @Test
    void listCreateVehiclesAndDriversUseTheSessionCompany() throws BusinessException {
        HttpServletRequest request = request(session(user(COMPANY, "Ana")));

        assertEquals(200, resource.list(request).getStatus());
        assertEquals(COMPANY, waybills.listed);

        CreateWaybillRequest body = new CreateWaybillRequest();
        assertEquals(201, resource.create(body, request).getStatus());
        assertEquals(COMPANY, waybills.createdCompany);
        assertEquals("Ana", waybills.createdUser);

        assertEquals(200, resource.vehicles(1L, request).getStatus());
        assertEquals(COMPANY, waybills.vehiclesCompany);

        assertEquals(200, resource.drivers(request).getStatus());
        assertEquals(COMPANY, waybills.driversCompany);
    }

    @Test
    void anotherCompanysWaybillIs404AndIsNotAssigned() {
        waybills.companyId = OTHER;
        HttpServletRequest request = request(session(user(COMPANY, "Ana")));

        assertEquals(404, resource.get(1L, request).getStatus());
        assertEquals(404, resource.assign(1L, Map.of("vehicleId", 3L, "driverId", 4L), request).getStatus());
        assertNull(waybills.assigned);
    }

    private static SessionUser user(Long companyId, String name) {
        return new SessionUser(1L, "uid", name, "ana@example.com", "12345678", "CITIZEN", companyId, "Empresa");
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

    private static WaybillRestResource resource(WaybillServiceLocal service) {
        try {
            WaybillRestResource resource = new WaybillRestResource();
            Field field = WaybillRestResource.class.getDeclaredField("waybillService");
            field.setAccessible(true);
            field.set(resource, service);
            return resource;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class RecordingWaybills implements WaybillServiceLocal {

        private Long companyId = COMPANY;
        private Long listed;
        private Long createdCompany;
        private String createdUser;
        private Long vehiclesCompany;
        private Long driversCompany;
        private Long assigned;

        @Override
        public Waybill createWaybill(Actor actor, String createdBy, CreateWaybillRequest request)
                throws AccessDeniedException {
            createdCompany = actor.getCompanyId();
            createdUser = createdBy;
            return waybill();
        }

        @Override
        public Waybill assignVehicleAndDriver(Actor actor, Long waybillId, Long vehicleId, Long driverId)
                throws AccessDeniedException, BusinessException {
            if (!companyId.equals(actor.getCompanyId())) {
                throw new BusinessException(WaybillServiceBean.NOT_FOUND);
            }
            assigned = waybillId;
            return waybill();
        }

        @Override
        public List<Waybill> listByCompany(Actor actor) throws AccessDeniedException {
            listed = actor.getCompanyId();
            return List.of();
        }

        @Override
        public Waybill get(Actor actor, Long waybillId) throws AccessDeniedException, BusinessException {
            if (!companyId.equals(actor.getCompanyId()) || !Long.valueOf(1L).equals(waybillId)) {
                throw new BusinessException(WaybillServiceBean.NOT_FOUND);
            }
            return waybill();
        }

        @Override
        public List<Industry> listIndustries() {
            return List.of();
        }

        @Override
        public List<CargoType> listCargoTypes() {
            return List.of();
        }

        @Override
        public List<Locality> listLocalities() {
            return List.of();
        }

        @Override
        public uy.carga.business.dto.AddressSearch searchAddresses(String localityName, String query) {
            return new uy.carga.business.dto.AddressSearch(true, List.of());
        }

        @Override
        public List<Vehicle> listAuthorizedVehicles(Actor actor, Long waybillId)
                throws AccessDeniedException, BusinessException {
            if (!companyId.equals(actor.getCompanyId())) {
                throw new BusinessException(WaybillServiceBean.NOT_FOUND);
            }
            vehiclesCompany = actor.getCompanyId();
            return List.of();
        }

        @Override
        public List<Driver> listDrivers(Actor actor) throws AccessDeniedException {
            driversCompany = actor.getCompanyId();
            return List.of();
        }

        private Waybill waybill() {
            Company company = new Company();
            company.setId(companyId);
            Waybill waybill = new Waybill();
            waybill.setId(1L);
            waybill.setCompany(company);
            return waybill;
        }
    }
}
