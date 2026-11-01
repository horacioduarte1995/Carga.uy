package uy.carga.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jboss.logging.Logger;
import uy.carga.domain.CargoType;
import uy.carga.domain.Industry;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Carga rubros y tipos de carga (db/catalogs.json) al arrancar. Son datos precargados y no tienen
 * ABM (letra, RF-15), igual que las localidades.
 *
 * Agrega los que faltan por nombre y no toca los que ya están.
 */
@Singleton
@Startup
public class CatalogStartup {

    private static final Logger LOG = Logger.getLogger(CatalogStartup.class);

    static final String RESOURCE = "db/catalogs.json";

    @PersistenceContext
    private EntityManager em;

    @PostConstruct
    void load() {
        CatalogDocument catalog = read();
        int industries = addIndustries(catalog.getIndustries());
        int cargoTypes = addCargoTypes(catalog.getCargoTypes());
        if (industries > 0 || cargoTypes > 0) {
            LOG.infof("%d industries and %d cargo types added to the catalog", industries, cargoTypes);
        }
    }

    private int addIndustries(List<String> names) {
        Set<String> existing = new HashSet<>(
                em.createQuery("select i.name from Industry i", String.class).getResultList());
        int added = 0;
        for (String name : names) {
            if (existing.contains(name)) {
                continue;
            }
            Industry industry = new Industry();
            industry.setName(name);
            em.persist(industry);
            existing.add(name);
            added++;
        }
        return added;
    }

    private int addCargoTypes(List<String> names) {
        Set<String> existing = new HashSet<>(
                em.createQuery("select c.name from CargoType c", String.class).getResultList());
        int added = 0;
        for (String name : names) {
            if (existing.contains(name)) {
                continue;
            }
            CargoType cargoType = new CargoType();
            cargoType.setName(name);
            em.persist(cargoType);
            existing.add(name);
            added++;
        }
        return added;
    }

    static CatalogDocument read() {
        try (InputStream in = CatalogStartup.class.getClassLoader().getResourceAsStream(RESOURCE);
             Jsonb jsonb = JsonbBuilder.create()) {
            if (in == null) {
                throw new IllegalStateException(RESOURCE + " is not in the classpath");
            }
            CatalogDocument catalog = jsonb.fromJson(in, CatalogDocument.class);
            if (catalog == null || catalog.getIndustries() == null || catalog.getIndustries().isEmpty()
                    || catalog.getCargoTypes() == null || catalog.getCargoTypes().isEmpty()) {
                throw new IllegalStateException(RESOURCE + " has no industries or cargo types");
            }
            return catalog;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            // Sin catálogo no hay rubro para una Guía: mejor que el central no despliegue
            throw new IllegalStateException("could not read " + RESOURCE, e);
        }
    }

    /** Lo que escribe catalogs.json. JSON-B lo arma con el constructor vacío y los setters. */
    public static final class CatalogDocument {

        private List<String> industries;
        private List<String> cargoTypes;

        public List<String> getIndustries() {
            return industries;
        }

        public void setIndustries(List<String> industries) {
            this.industries = industries;
        }

        public List<String> getCargoTypes() {
            return cargoTypes;
        }

        public void setCargoTypes(List<String> cargoTypes) {
            this.cargoTypes = cargoTypes;
        }
    }
}
