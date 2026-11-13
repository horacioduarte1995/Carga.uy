package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.CompanyNotificationView;
import uy.carga.domain.Company;
import uy.carga.domain.CompanyNotification;
import uy.carga.domain.CompanyNotificationType;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.InspectionException;
import uy.carga.domain.UserRole;
import uy.carga.persistence.CompanyNotificationDaoLocal;

class CompanyNotificationServiceBeanTest {

    private static final Actor CIUDADANO = new Actor("ciudadano", UserRole.CITIZEN, 7L);
    private static final Actor OTRA_EMPRESA = new Actor("otro", UserRole.CITIZEN, 8L);
    private static final Actor FUNCIONARIO = new Actor("funcionario", UserRole.OFFICIAL, null);

    @Test
    void aCitizenListsAndCountsOnlyTheirCompany() throws Exception {
        Memory memory = new Memory();
        memory.rows.add(notice(1L, 7L));

        CompanyNotificationServiceBean service = service(memory);

        assertEquals(1, service.list(CIUDADANO).size());
        assertEquals(List.of(7L), memory.listed);
        assertEquals(1, service.unread(CIUDADANO).getUnread());
        assertEquals(List.of(7L), memory.counted);
    }

    @Test
    void anotherRoleOrAnotherCompanyIsForbidden() throws Exception {
        Memory memory = new Memory();
        memory.rows.add(notice(1L, 7L));
        CompanyNotificationServiceBean service = service(memory);

        InspectionException role = assertThrows(InspectionException.class, () -> service.list(FUNCIONARIO));
        InspectionException other = assertThrows(InspectionException.class, () -> service.markRead(OTRA_EMPRESA, 1L));
        InspectionException missing = assertThrows(InspectionException.class, () -> service.markRead(CIUDADANO, 99L));

        assertEquals(InspectionErrorCode.NO_AUTORIZADO, role.getCode());
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, other.getCode());
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, missing.getCode());
        assertNull(memory.rows.get(0).getReadAt());
    }

    @Test
    void theOwnerMarksTheNoticeRead() throws Exception {
        Memory memory = new Memory();
        memory.rows.add(notice(1L, 7L));

        CompanyNotificationView read = service(memory).markRead(CIUDADANO, 1L);

        assertNotNull(read.getReadAt());
        assertNotNull(memory.rows.get(0).getReadAt());
    }

    private static CompanyNotificationServiceBean service(Memory memory) throws ReflectiveOperationException {
        CompanyNotificationServiceBean service = new CompanyNotificationServiceBean();
        Field field = CompanyNotificationServiceBean.class.getDeclaredField("notifications");
        field.setAccessible(true);
        field.set(service, memory);
        return service;
    }

    private static CompanyNotification notice(long id, long companyId) {
        Company company = new Company();
        company.setId(companyId);
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setId(4L);
        CompanyNotification notification = new CompanyNotification();
        notification.setId(id);
        notification.setCompany(company);
        notification.setInspectionCase(inspectionCase);
        notification.setType(CompanyNotificationType.CASO_GENERADO);
        notification.setMessage("aviso");
        notification.setCreatedAt(Instant.parse("2026-11-12T15:00:00Z"));
        return notification;
    }

    private static final class Memory implements CompanyNotificationDaoLocal {

        final List<CompanyNotification> rows = new ArrayList<>();
        final List<Long> listed = new ArrayList<>();
        final List<Long> counted = new ArrayList<>();

        @Override
        public void saveGenerated(CompanyNotification notification) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void saveResolution(CompanyNotification notification) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompanyNotification find(Long id) {
            return rows.stream().filter(row -> row.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public CompanyNotification findByCaseAndType(Long caseId, CompanyNotificationType type) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<CompanyNotification> listByCompany(Long companyId) {
            listed.add(companyId);
            return rows.stream().filter(row -> row.getCompany().getId().equals(companyId)).toList();
        }

        @Override
        public long countUnread(Long companyId) {
            counted.add(companyId);
            return rows.stream()
                    .filter(row -> row.getCompany().getId().equals(companyId) && row.getReadAt() == null)
                    .count();
        }

        @Override
        public void flush(CompanyNotification notification) {
        }
    }
}
