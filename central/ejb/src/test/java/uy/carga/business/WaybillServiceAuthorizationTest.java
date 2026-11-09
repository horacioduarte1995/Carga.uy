package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;
import uy.carga.persistence.WaybillDaoLocal;

/**
 * El ciudadano solo ve y cambia las guías de su empresa. Otro rol no entra (AC017, AD-05).
 */
class WaybillServiceAuthorizationTest {

    @Test
    void theCitizenReadsOnlyTheirWaybill() throws Exception {
        Waybill own = waybill(1L);
        assertEquals(own, service(own).get(citizen(1L), 10L));
    }

    @Test
    void anotherCompanyDoesNotSeeTheWaybill() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service(waybill(1L)).get(citizen(2L), 10L));
        assertEquals(WaybillServiceBean.NOT_FOUND, error.getMessage());
    }

    @Test
    void anotherCompanyCannotAssign() {
        Waybill waybill = waybill(1L);
        waybill.setStatus(WaybillStatus.PENDING_ASSIGNMENT);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service(waybill).assignVehicleAndDriver(citizen(2L), 10L, 20L, 30L));

        assertEquals(WaybillServiceBean.NOT_FOUND, error.getMessage());
        assertEquals(WaybillStatus.PENDING_ASSIGNMENT, waybill.getStatus());
    }

    @Test
    void theListUsesTheCompanyOfTheCaller() throws Exception {
        long[] asked = new long[1];
        WaybillServiceBean service = service(waybill(1L), asked);

        service.listByCompany(citizen(1L));

        assertEquals(1L, asked[0]);
    }

    @Test
    void aDriverCannotManageWaybills() throws Exception {
        WaybillServiceBean service = service(waybill(1L));
        Actor driver = new Actor("chofer", UserRole.DRIVER, 1L);

        assertThrows(AccessDeniedException.class, () -> service.listByCompany(driver));
        assertThrows(AccessDeniedException.class, () -> service.get(driver, 10L));
        assertThrows(AccessDeniedException.class, () -> service.listDrivers(driver));
        assertThrows(AccessDeniedException.class,
                () -> service.createWaybill(driver, "Chofer", new CreateWaybillRequest()));
        assertThrows(AccessDeniedException.class,
                () -> service.assignVehicleAndDriver(driver, 10L, 20L, 30L));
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
        return waybill;
    }

    private static WaybillServiceBean service(Waybill stored) throws Exception {
        return service(stored, new long[1]);
    }

    private static WaybillServiceBean service(Waybill stored, long[] listedCompany)
            throws Exception {
        WaybillDaoLocal waybills = new WaybillDaoLocal() {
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
                return Long.valueOf(10L).equals(id) ? stored : null;
            }

            @Override
            public List<Waybill> listByCompany(Long companyId) {
                listedCompany[0] = companyId;
                return List.of();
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
        WaybillServiceBean service = new WaybillServiceBean();
        Field field = WaybillServiceBean.class.getDeclaredField("waybillDao");
        field.setAccessible(true);
        field.set(service, waybills);
        return service;
    }
}
