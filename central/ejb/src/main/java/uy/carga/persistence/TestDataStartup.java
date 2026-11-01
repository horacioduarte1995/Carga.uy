package uy.carga.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.DependsOn;
import jakarta.ejb.EJB;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import java.util.logging.Logger;

/**
 * Juego de datos de prueba (RF-15). Solo corre si SEED_TEST_DATA es true.
 *
 * Después de los catálogos, de la empresa de demostración y del seed de fiscalización, para
 * reusar esas dos empresas y no pisar sus seis casos. El nombre del EJB en DependsOn es el de
 * la clase: el compilador no lo controla.
 */
@Singleton
@Startup
@DependsOn({"CatalogStartup", "LocalityCatalogStartup", "InitialDataBean", "InspectionSeedStartup"})
public class TestDataStartup {

    private static final Logger LOG = Logger.getLogger(TestDataStartup.class.getName());

    static final String FLAG = "SEED_TEST_DATA";

    @EJB
    private TestDataSeedBean seed;

    @PostConstruct
    public void init() {
        if (!enabled(System.getenv(FLAG))) {
            LOG.info("SEED_TEST_DATA is not true: test data was not loaded.");
            return;
        }
        seed.load();
        LOG.info("Test data seed finished.");
    }

    static boolean enabled(String value) {
        return value != null && value.trim().equalsIgnoreCase("true");
    }
}
