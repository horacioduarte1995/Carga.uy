package uy.carga.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import java.util.logging.Logger;

/**
 * Al desplegar, deja instalado el trigger de solo agregado. No guarda estado.
 * El {@code @PostConstruct} no corre en una transacción, así que la instalación
 * la hace {@link AuditoriaAppendOnlyBean}.
 */
@Singleton
@Startup
public class AuditoriaAppendOnlyStartup {

    private static final Logger LOG = Logger.getLogger(AuditoriaAppendOnlyStartup.class.getName());

    @EJB
    private AuditoriaAppendOnlyBean auditoriaAppendOnly;

    @PostConstruct
    public void init() {
        auditoriaAppendOnly.instalar();
        LOG.info("Trigger de auditoría append-only instalado.");
    }
}
