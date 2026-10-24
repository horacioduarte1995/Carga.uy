package uy.carga.business.detection;

import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;
import uy.carga.domain.InspectionCase;

/**
 * Notificación simulada: la letra no define el canal (correo, mensaje, bandeja) y el prototipo
 * no tiene servidor de correo. Deja el aviso en el log con lo que diría el mensaje; la empresa
 * ve el caso en "mis casos" de CU_03.
 */
@ApplicationScoped
public class LoggingCompanyNotifier implements CompanyNotifier {

    private static final Logger LOG = Logger.getLogger(LoggingCompanyNotifier.class);

    private static final String[] MDC_KEYS = {"caseId", "companyId", "violationType", "evidence"};

    @Override
    public void notifyCompany(InspectionCase inspectionCase) {
        try {
            MDC.put("caseId", String.valueOf(inspectionCase.getId()));
            MDC.put("companyId", String.valueOf(inspectionCase.getCompany().getId()));
            MDC.put("violationType", String.valueOf(inspectionCase.getType()));
            MDC.put("evidence", inspectionCase.getEvidence());
            LOG.info("company notified of the case (simulated)");
        } finally {
            for (String key : MDC_KEYS) {
                MDC.remove(key);
            }
        }
    }
}
