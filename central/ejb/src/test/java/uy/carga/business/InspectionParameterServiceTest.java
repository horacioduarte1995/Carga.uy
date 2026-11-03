package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.dto.InspectionParametersView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionParameter;
import uy.carga.domain.UserRole;
import uy.carga.persistence.InspectionParameterDaoLocal;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Parámetros de fiscalización del backoffice (RF-14), sin base: la fila vive en memoria.
 */
class InspectionParameterServiceTest {

    private static final Actor ADMIN = new Actor("admin", UserRole.ADMIN, null);
    private static final Actor AUTHORITY = new Actor("autoridad", UserRole.AUTHORITY, null);

    private final MemoryDao dao = new MemoryDao();
    private final InspectionParameterServiceBean service = service(dao);

    @Test
    void onlyAnAdministratorSeesThem() {
        assertThrows(AccessDeniedException.class, () -> service.get(AUTHORITY));
        assertThrows(AccessDeniedException.class, () -> service.get(null));
    }

    @Test
    void onlyAnAdministratorChangesThem() {
        assertThrows(AccessDeniedException.class, () -> service.update(AUTHORITY, 10, 5d, 500d));
        assertNull(dao.row);
    }

    @Test
    void withoutARowTheDefaultsAreShown() throws Exception {
        InspectionParametersView view = service.get(ADMIN);

        assertEquals(10, view.defenseDeadlineDays());
        assertEquals(5, view.excessWeightTolerancePercent());
        assertEquals(500, view.routeDeviationToleranceMeters());
        assertNull(view.updatedBy());
    }

    @Test
    void theChangeIsSavedWithWhoMadeIt() throws Exception {
        dao.row = row(10);

        InspectionParametersView view = service.update(ADMIN, 15, 8d, 750d);

        assertEquals(15, dao.row.getDefenseDeadlineDays());
        assertEquals(8, dao.row.getExcessWeightTolerancePercent());
        assertEquals(750, dao.row.getRouteDeviationToleranceMeters());
        assertEquals("admin", view.updatedBy());
        assertNotNull(view.updatedAt());
    }

    @Test
    void withoutARowTheFirstChangeCreatesIt() throws Exception {
        service.update(ADMIN, 10, 5d, 500d);

        assertEquals(InspectionParameter.ID, dao.row.getId());
    }

    @Test
    void allThreeValuesAreRequired() {
        assertThrows(BusinessException.class, () -> service.update(ADMIN, null, 5d, 500d));
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 10, null, 500d));
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 10, 5d, null));
    }

    @Test
    void valuesOutOfRangeAreRejected() {
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 0, 5d, 500d));
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 61, 5d, 500d));
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 10, -1d, 500d));
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 10, 51d, 500d));
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 10, Double.NaN, 500d));
        // Menos de 50 m confunde el error del GPS con un desvío
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 10, 5d, 49d));
        assertThrows(BusinessException.class, () -> service.update(ADMIN, 10, 5d, 50_001d));
        assertNull(dao.row);
    }

    @Test
    void theLimitsAreAccepted() throws Exception {
        service.update(ADMIN, 1, 0d, 50d);
        service.update(ADMIN, 60, 50d, 50_000d);

        assertEquals(60, dao.row.getDefenseDeadlineDays());
    }

    @Test
    void theErrorSaysTheRange() {
        BusinessException error = assertThrows(BusinessException.class, () -> service.update(ADMIN, 10, 5d, 10d));

        assertEquals("La tolerancia de desvío de ruta tiene que estar entre 50 y 50000 metros.", error.getMessage());
    }

    private static InspectionParameter row(int days) {
        InspectionParameter parameter = new InspectionParameter();
        parameter.setId(InspectionParameter.ID);
        parameter.setDefenseDeadlineDays(days);
        return parameter;
    }

    private static InspectionParameterServiceBean service(InspectionParameterDaoLocal dao) {
        try {
            InspectionParameterServiceBean service = new InspectionParameterServiceBean();
            Field field = InspectionParameterServiceBean.class.getDeclaredField("dao");
            field.setAccessible(true);
            field.set(service, dao);
            return service;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class MemoryDao implements InspectionParameterDaoLocal {

        private InspectionParameter row;

        @Override
        public Integer defenseDeadlineDays() {
            return row == null ? null : row.getDefenseDeadlineDays();
        }

        @Override
        public InspectionParameter find() {
            return row;
        }

        @Override
        public InspectionParameter save(InspectionParameter parameter) {
            row = parameter;
            return parameter;
        }
    }
}
