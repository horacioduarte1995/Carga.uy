package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.domain.Company;
import uy.carga.domain.CompanyNotification;
import uy.carga.domain.CompanyNotificationType;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.InspectionException;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.UserRole;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;
import uy.carga.persistence.CompanyNotificationDaoLocal;
import uy.carga.persistence.DefenseDaoLocal;
import uy.carga.persistence.InspectionAuditDaoLocal;
import uy.carga.persistence.InspectionCaseDaoLocal;
import uy.carga.persistence.InspectionParameterDaoLocal;
import uy.carga.persistence.TransitionHistoryDaoLocal;

class InspectionResolutionNoticeTest {

    private static final Actor FUNCIONARIO = new Actor("funcionario", UserRole.OFFICIAL, null);

    @Test
    void resolvingStoresOneNoticeWithTheDecisionAndTheGrounds() throws Exception {
        InspectionCase inspectionCase = notifiedCase();
        Notices notices = new Notices();

        new InspectionResolutionNoticeTest.Servicio(inspectionCase, notices, days(10))
                .resolve(FUNCIONARIO, ResolutionDecision.CONFIRMAR, "hay evidencia suficiente");

        assertEquals(1, notices.rows.size());
        CompanyNotification notice = notices.rows.get(0);
        assertEquals(CompanyNotificationType.CASO_RESUELTO, notice.getType());
        assertEquals("La infracción fue confirmada. Fundamento: hay evidencia suficiente", notice.getMessage());
        assertEquals(InspectionCaseStatus.CONFIRMADA, inspectionCase.getStatus());
    }

    @Test
    void anInvalidResolutionDoesNotStoreANotice() throws Exception {
        InspectionCase inspectionCase = notifiedCase();
        inspectionCase.setStatus(InspectionCaseStatus.DETECTADA);
        Notices notices = new Notices();

        InspectionException error = assertThrows(InspectionException.class, () ->
                new Servicio(inspectionCase, notices, days(10))
                        .resolve(FUNCIONARIO, ResolutionDecision.CONFIRMAR, "hay evidencia suficiente"));

        assertEquals(InspectionErrorCode.ESTADO_INVALIDO, error.getCode());
        assertTrue(notices.rows.isEmpty());
        assertEquals(InspectionCaseStatus.DETECTADA, inspectionCase.getStatus());
    }

    @Test
    void presentingADefenseStoresOneNotice() throws Exception {
        InspectionCase inspectionCase = notifiedCase();
        inspectionCase.setNotificationDate(LocalDate.now());
        Notices notices = new Notices();
        Actor citizen = new Actor("ciudadano", UserRole.CITIZEN, 7L);

        new Servicio(inspectionCase, notices, days(10)).defend(citizen, "El pesaje no corresponde.");

        assertEquals(1, notices.rows.size());
        CompanyNotification notice = notices.rows.get(0);
        assertEquals(CompanyNotificationType.DESCARGO_PRESENTADO, notice.getType());
        assertTrue(notice.getMessage().contains("exceso de carga"));
        assertTrue(notice.getMessage().contains("El pesaje no corresponde."));
        assertEquals(InspectionCaseStatus.EN_DESCARGO, inspectionCase.getStatus());
    }

    @Test
    void aFailedInboxLeavesTheResolutionUnconfirmed() throws Exception {
        InspectionCase inspectionCase = notifiedCase();
        Notices notices = new Notices();
        notices.fail = true;

        assertThrows(IllegalStateException.class, () ->
                new Servicio(inspectionCase, notices, days(10))
                        .resolve(FUNCIONARIO, ResolutionDecision.DESESTIMAR, "no se sostiene la falta"));
        assertTrue(notices.rows.isEmpty());
    }

    private static InspectionCase notifiedCase() {
        Company company = new Company();
        company.setId(7L);
        Vehicle vehicle = new Vehicle();
        vehicle.setId(3L);
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setId(4L);
        inspectionCase.setType(ViolationType.EXCESO_CARGA);
        inspectionCase.setStatus(InspectionCaseStatus.NOTIFICADA);
        inspectionCase.setVersion(1L);
        inspectionCase.setCompany(company);
        inspectionCase.setVehicle(vehicle);
        inspectionCase.setNotificationDate(LocalDate.of(2020, 1, 1));
        return inspectionCase;
    }

    private static InspectionParameterDaoLocal days(int value) {
        return new InspectionParameterDaoLocal() {
            @Override
            public Integer defenseDeadlineDays() {
                return value;
            }

            @Override
            public uy.carga.domain.InspectionParameter find() {
                throw new UnsupportedOperationException();
            }

            @Override
            public uy.carga.domain.InspectionParameter save(uy.carga.domain.InspectionParameter parameter) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static final class Servicio {

        private final InspectionServiceBean bean = new InspectionServiceBean();

        Servicio(InspectionCase inspectionCase, Notices notices, InspectionParameterDaoLocal parameters)
                throws ReflectiveOperationException {
            inject("caseDao", new InspectionCaseDaoLocal() {
                @Override
                public InspectionCase find(Long id) {
                    return inspectionCase;
                }

                @Override
                public List<InspectionCase> listByCompany(Long companyId) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public List<InspectionCase> listByStatuses(List<InspectionCaseStatus> statuses) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public List<InspectionCase> listForInbox(
                        List<InspectionCaseStatus> statuses, ViolationType type, Long companyId) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public long countForInbox(List<InspectionCaseStatus> statuses, ViolationType type, Long companyId) {
                    throw new UnsupportedOperationException();
                }
            });
            inject("defenseDao", new DefenseDaoLocal() {
                @Override
                public uy.carga.domain.Defense save(uy.carga.domain.Defense defense) {
                    return defense;
                }

                @Override
                public uy.carga.domain.Defense findByCase(Long caseId) {
                    return null;
                }
            });
            inject("historyDao", new TransitionHistoryDaoLocal() {
                @Override
                public uy.carga.domain.TransitionHistory save(uy.carga.domain.TransitionHistory transicion) {
                    return transicion;
                }

                @Override
                public List<uy.carga.domain.TransitionHistory> listByCase(Long caseId) {
                    return List.of();
                }
            });
            inject("auditDao", new InspectionAuditDaoLocal() {
                @Override
                public uy.carga.domain.InspectionAudit save(uy.carga.domain.InspectionAudit audit) {
                    return audit;
                }

                @Override
                public List<uy.carga.domain.InspectionAudit> listByCase(Long caseId) {
                    return List.of();
                }

                @Override
                public List<uy.carga.persistence.ResolutionStamp> listResolutions(List<Long> caseIds) {
                    return List.of();
                }
            });
            inject("parameterDao", parameters);
            inject("notificationDao", notices);
        }

        void resolve(Actor actor, ResolutionDecision decision, String grounds) throws InspectionException {
            bean.resolveCase(actor, 4L, decision, grounds, 1L);
        }

        void defend(Actor actor, String text) throws InspectionException {
            bean.registerDefense(actor, 4L, text);
        }

        private void inject(String name, Object value) throws ReflectiveOperationException {
            Field field = InspectionServiceBean.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(bean, value);
        }
    }

    private static final class Notices implements CompanyNotificationDaoLocal {

        final List<CompanyNotification> rows = new ArrayList<>();
        boolean fail;

        @Override
        public void saveGenerated(CompanyNotification notification) {
            rows.add(notification);
        }

        @Override
        public void saveResolution(CompanyNotification notification) {
            if (fail) {
                throw new IllegalStateException("bandeja");
            }
            rows.add(notification);
        }

        @Override
        public CompanyNotification find(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompanyNotification findByCaseAndType(Long caseId, CompanyNotificationType type) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<CompanyNotification> listByCompany(Long companyId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long countUnread(Long companyId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void flush(CompanyNotification notification) {
            throw new UnsupportedOperationException();
        }
    }
}
