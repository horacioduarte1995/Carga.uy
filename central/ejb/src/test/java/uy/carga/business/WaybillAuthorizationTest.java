package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;
import uy.carga.persistence.WaybillDaoLocal;

/**
 * La guía se lee y se asigna solo para el ciudadano de esa empresa (AC017, AD-05).
 */
class WaybillAuthorizationTest {

    @Test
    void aDriverCannotListWaybills() {
        assertThrows(AccessDeniedException.class,
                () -> service(waybill(1L)).listByCompany(new Actor("chofer", UserRole.DRIVER, 1L)));
    }

    @Test
    void anOfficialCannotReadAWaybill() {
        assertThrows(AccessDeniedException.class,
                () -> service(waybill(1L)).get(new Actor("funcionario", UserRole.OFFICIAL, null), 10L));
    }

    @Test
    void anotherCompanyGetsNotFoundAndTheWaybillStaysUnassigned() throws Exception {
        Waybill waybill = waybill(2L);
        WaybillServiceBean service = service(waybill);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.get(citizen(1L), 10L));
        assertEquals(WaybillServiceBean.NOT_FOUND, error.getMessage());

        BusinessException assign = assertThrows(BusinessException.class,
                () -> service.assignVehicleAndDriver(citizen(1L), 10L, 20L, 30L));
        assertEquals(WaybillServiceBean.NOT_FOUND, assign.getMessage());
        assertEquals(WaybillStatus.PENDING_ASSIGNMENT, waybill.getStatus());
    }

    @Test
    void theCitizenReadsOnlyTheirCompany() throws Exception {
        Waybill waybill = waybill(1L);
        RecordingWaybills dao = new RecordingWaybills(waybill);
        WaybillServiceBean service = new WaybillServiceBean();
        set(service, "waybillDao", dao);

        assertSame(waybill, service.get(citizen(1L), 10L));
        assertEquals(List.of(waybill), service.listByCompany(citizen(1L)));
        assertEquals(1L, dao.listedCompany);
    }

    private static Actor citizen(Long companyId) {
        return new Actor("ciudadano", UserRole.CITIZEN, companyId);
    }

    private static Waybill waybill(Long companyId) {
        Company company = new Company();
        company.setId(companyId);
        Waybill waybill = new Waybill();
        waybill.setId(10L);
        waybill.setCompany(company);
        waybill.setStatus(WaybillStatus.PENDING_ASSIGNMENT);
        return waybill;
    }

    private static WaybillServiceBean service(Waybill stored) throws Exception {
        WaybillServiceBean service = new WaybillServiceBean();
        set(service, "waybillDao", new RecordingWaybills(stored));
        return service;
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static final class RecordingWaybills implements WaybillDaoLocal {

        private final Waybill stored;
        private Long listedCompany;

        private RecordingWaybills(Waybill stored) {
            this.stored = stored;
        }

        @Override
        public Waybill save(Waybill waybill) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Waybill update(Waybill waybill) {
            return waybill;
        }

        @Override
        public Waybill find(Long id) {
            return stored != null && id.equals(stored.getId()) ? stored : null;
        }

        @Override
        public List<Waybill> listByCompany(Long companyId) {
            listedCompany = companyId;
            return List.of(stored);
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
    }
}
