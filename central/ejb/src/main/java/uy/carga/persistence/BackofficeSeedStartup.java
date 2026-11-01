package uy.carga.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import java.util.logging.Logger;

/**
 * Seed de usuarios internos del backoffice, idempotente.
 * No lleva @DependsOn: no lee empresas ni el seed de fiscalización.
 * BackofficeSeedBean se inyecta con @EJB y el contenedor lo resuelve antes del @PostConstruct.
 */
@Singleton
@Startup
public class BackofficeSeedStartup {

    private static final Logger LOG = Logger.getLogger(BackofficeSeedStartup.class.getName());

    @EJB
    private BackofficeSeedBean seed;

    @PostConstruct
    public void init() {
        seed.load();
        LOG.info("Seed de usuarios de backoffice aplicado.");
    }
}
