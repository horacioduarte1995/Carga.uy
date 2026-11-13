package uy.carga.business.detection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.domain.Company;
import uy.carga.domain.CompanyNotification;
import uy.carga.domain.CompanyNotificationType;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.ViolationType;
import uy.carga.persistence.CompanyNotificationDaoLocal;
import uy.carga.persistence.InspectionParameterDaoLocal;
import uy.carga.domain.InspectionParameter;

class InboxCompanyNotifierTest {

    @Test
    void notifyingStoresOneGeneratedNoticeAndASecondPassDoesNotDuplicateIt() {
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setId(4L);
        inspectionCase.setType(ViolationType.DESVIO_DE_RUTA);
        inspectionCase.setEvidence("Se apartó del recorrido.");
        inspectionCase.setDetectedAt(Instant.parse("2026-11-12T18:00:00Z"));
        Company company = new Company();
        company.setId(7L);
        inspectionCase.setCompany(company);
        MemoryDao dao = new MemoryDao();

        InboxCompanyNotifier notifier = new InboxCompanyNotifier(dao, days(10));
        notifier.notifyCompany(inspectionCase);
        notifier.notifyCompany(inspectionCase);

        assertEquals(1, dao.rows.size());
        CompanyNotification stored = dao.rows.get(0);
        assertEquals(CompanyNotificationType.CASO_GENERADO, stored.getType());
        assertEquals(7L, stored.getCompany().getId());
        assertTrue(stored.getMessage().contains("desvío de ruta"));
        assertTrue(stored.getMessage().contains("Se apartó del recorrido."));
        assertTrue(stored.getMessage().contains("Plazo de descargo: 10 días corridos"));
    }

    private static InspectionParameterDaoLocal days(int value) {
        return new InspectionParameterDaoLocal() {
            @Override
            public Integer defenseDeadlineDays() {
                return value;
            }

            @Override
            public InspectionParameter find() {
                throw new UnsupportedOperationException();
            }

            @Override
            public InspectionParameter save(InspectionParameter parameter) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static final class MemoryDao implements CompanyNotificationDaoLocal {

        final List<CompanyNotification> rows = new ArrayList<>();

        @Override
        public void saveGenerated(CompanyNotification notification) {
            CompanyNotification existing = rows.stream()
                    .filter(row -> row.getInspectionCase().getId().equals(notification.getInspectionCase().getId())
                            && row.getType() == notification.getType())
                    .findFirst()
                    .orElse(null);
            if (existing != null) {
                return;
            }
            rows.add(notification);
        }

        @Override
        public void saveResolution(CompanyNotification notification) {
            throw new UnsupportedOperationException();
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
