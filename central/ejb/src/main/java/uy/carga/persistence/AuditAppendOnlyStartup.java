package uy.carga.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import java.util.logging.Logger;

/**
 * Al desplegar, deja instalado el trigger de solo agregado. No guarda estado.
 * El {@code @PostConstruct} no corre en una transacción, así que la instalación
 * la hace {@link AuditAppendOnlyBean}.
 */
@Singleton
@Startup
public class AuditAppendOnlyStartup {

    private static final Logger LOG = Logger.getLogger(AuditAppendOnlyStartup.class.getName());

    @EJB
    private AuditAppendOnlyBean auditoriaAppendOnly;

    @PostConstruct
    public void init() {
        auditoriaAppendOnly.install();
        LOG.info("Trigger de auditoría append-only instalado.");
    }
}
