package uy.carga.business.detection;

import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

/**
 * Mientras el caso de fiscalización de CU_03 no está en main, cada infracción queda en el log
 * con su regla, su clave y su evidencia. Cuando esté, se reemplaza por la implementación que
 * guarda el caso.
 */
@ApplicationScoped
public class LoggingCaseOpener implements CaseOpener {

    private static final Logger LOG = Logger.getLogger(LoggingCaseOpener.class);

    private static final String[] MDC_KEYS = {"rule", "detectionKey", "factId", "evidence"};

    @Override
    public void open(Detection detection, Fact fact) {
        try {
            MDC.put("rule", detection.rule());
            MDC.put("detectionKey", detection.key().value());
            MDC.put("factId", fact.id());
            MDC.put("evidence", detection.summary());
            LOG.info("violation detected");
        } finally {
            for (String key : MDC_KEYS) {
                MDC.remove(key);
            }
        }
    }
}
