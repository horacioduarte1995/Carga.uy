package uy.carga.business.detection;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;
import uy.carga.domain.InspectionCase;

/**
 * Aviso solo en el log, para desarrollo. No está activo: {@link InboxCompanyNotifier} es la
 * implementación. El módulo ejb no tiene {@code beans.xml} y el del web
 * ({@code bean-discovery-mode="annotated"}) no selecciona esta alternativa. Para usarla en
 * desarrollo hay que declararla como alternativa en un {@code beans.xml}; no dejarla seleccionada
 * fuera de ese entorno.
 */
@Alternative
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
