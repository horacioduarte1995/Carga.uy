package uy.carga.mock;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.logging.Logger;
import uy.carga.domain.Driver;
import uy.carga.domain.Company;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Vehicle;

/**
 * Datos iniciales mock para desarrollo / demo de CUC-05.
 */
@Singleton
@Startup
public class InitialDataBean {

    private static final Logger LOG = Logger.getLogger(InitialDataBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @PostConstruct
    public void init() {
        Long count = em.createQuery("SELECT COUNT(c) FROM Company c", Long.class).getSingleResult();
        if (count != null && count > 0) {
            LOG.info("Initial data already loaded.");
            return;
        }

        Company company = new Company();
        company.setName("Transportes del Litoral S.A.");
        company.setRut("214567890012");
        company.setRegistrationNumber("12345");
        em.persist(company);

        Industry agriculture = new Industry();
        agriculture.setName("Agropecuario");
        em.persist(agriculture);

        Industry industrial = new Industry();
        industrial.setName("Industrial");
        em.persist(industrial);

        Industry commercial = new Industry();
        commercial.setName("Comercial");
        em.persist(commercial);

        CargoType rice = new CargoType();
        rice.setName("Arroz a granel");
        em.persist(rice);

        CargoType wood = new CargoType();
        wood.setName("Madera");
        em.persist(wood);

        CargoType container = new CargoType();
        container.setName("Contenedor");
        em.persist(container);

        Vehicle v1 = new Vehicle();
        v1.setCompany(company);
        v1.setLicensePlate("STP 4521");
        v1.setBrand("Scania");
        v1.setModel("R 450");
        v1.setTareWeightKg(15_000d);
        v1.setLoadCapacityKg(25_000d);
        v1.setConfiguration("Camion + semirremolque");
        v1.setPncNumber("PNC-1001");
        v1.setPncValidUntil(LocalDate.now().plusYears(1));
        v1.setItvValidUntil(LocalDate.now().plusMonths(8));
        em.persist(v1);

        Vehicle v2 = new Vehicle();
        v2.setCompany(company);
        v2.setLicensePlate("STP 9999");
        v2.setBrand("Mercedes-Benz");
        v2.setModel("Atego");
        v2.setTareWeightKg(8_000d);
        v2.setLoadCapacityKg(12_000d);
        v2.setConfiguration("Camion rígido");
        v2.setPncNumber("PNC-VENCIDO");
        v2.setPncValidUntil(LocalDate.now().minusDays(10));
        v2.setItvValidUntil(LocalDate.now().plusMonths(2));
        em.persist(v2);

        Driver d1 = new Driver();
        d1.setCompany(company);
        d1.setName("Juan Perez");
        d1.setNationalId("12345678");
        em.persist(d1);

        Driver d2 = new Driver();
        d2.setCompany(company);
        d2.setName("Maria Gomez");
        d2.setNationalId("87654321");
        em.persist(d2);

        LOG.info("Mock initial data loaded (company id=" + company.getId() + ").");
    }
}
