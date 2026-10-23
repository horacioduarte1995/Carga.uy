package uy.carga.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.DependsOn;
import jakarta.ejb.EJB;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import java.util.logging.Logger;

/**
 * Seed de desarrollo, idempotente. Corre después de los datos de guías para no
 * impedir que esa carga cree rubros y vehículos cuando la base está vacía.
 * Los tests de integración crean sus casos y no dependen de estas filas.
 */
@Singleton
@Startup
@DependsOn("DatosInicialesBean")
public class InspectionSeedStartup {

    private static final Logger LOG = Logger.getLogger(InspectionSeedStartup.class.getName());

    @EJB
    private InspectionSeedBean seed;

    @PostConstruct
    public void init() {
        seed.load();
        LOG.info("Seed de fiscalización de desarrollo aplicado.");
    }
}
