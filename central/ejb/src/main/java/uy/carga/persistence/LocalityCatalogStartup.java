package uy.carga.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jboss.logging.Logger;
import uy.carga.domain.Locality;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Carga el catálogo de localidades (db/localities.json) al arrancar. Como los rubros y los tipos
 * de carga, son datos precargados del sistema (letra).
 *
 * Agrega las que faltan por nombre y no toca las que ya están: así una localidad nueva en el
 * archivo llega también a una base que ya existía, que el seed de InitialDataBean no vuelve a
 * cargar.
 */
@Singleton
@Startup
public class LocalityCatalogStartup {

    private static final Logger LOG = Logger.getLogger(LocalityCatalogStartup.class);

    static final String RESOURCE = "db/localities.json";

    @PersistenceContext
    private EntityManager em;

    @PostConstruct
    void load() {
        Set<String> existing = new HashSet<>(
                em.createQuery("select l.name from Locality l", String.class).getResultList());
        List<Locality> missing = read().stream()
                .filter(locality -> !existing.contains(locality.getName()))
                .toList();
        missing.forEach(em::persist);
        if (!missing.isEmpty()) {
            LOG.infof("%d localities added to the catalog", missing.size());
        }
    }

    static List<Locality> read() {
        try (InputStream in = LocalityCatalogStartup.class.getClassLoader().getResourceAsStream(RESOURCE);
             Jsonb jsonb = JsonbBuilder.create()) {
            if (in == null) {
                throw new IllegalStateException(RESOURCE + " is not in the classpath");
            }
            return List.of(jsonb.fromJson(in, Locality[].class));
        } catch (Exception e) {
            // Sin catálogo no se puede crear ninguna Guía: mejor que el central no despliegue
            throw new IllegalStateException("could not read " + RESOURCE, e);
        }
    }
}
