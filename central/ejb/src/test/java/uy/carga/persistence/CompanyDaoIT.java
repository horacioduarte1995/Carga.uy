package uy.carga.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.ValidationMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import uy.carga.business.PermitStatus;
import uy.carga.business.dto.PermitOverview;
import uy.carga.domain.Company;
import uy.carga.domain.Vehicle;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RF-08 contra PostgreSQL: el panorama de permisos cuenta en la base, así que acá se comprueba
 * que esas cuentas dan lo mismo que PermitStatus en los bordes (vence ayer, hoy, en 30 y en 31
 * días, sin fecha), y la búsqueda y las páginas de empresas.
 */
class CompanyDaoIT {

    private static final PostgreSQLContainer POSTGIS = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:18-3.6-alpine").asCompatibleSubstituteFor("postgres"));

    private static final LocalDate TODAY = LocalDate.parse("2026-11-14");
    private static final LocalDate EXPIRING_UNTIL = TODAY.plusDays(PermitStatus.EXPIRING_DAYS);

    private static EntityManagerFactory factory;

    @BeforeAll
    static void start() {
        POSTGIS.start();
        factory = new PersistenceConfiguration("company-it")
                .managedClass(Company.class)
                .managedClass(Vehicle.class)
                .property(PersistenceConfiguration.JDBC_URL, POSTGIS.getJdbcUrl())
                .property(PersistenceConfiguration.JDBC_USER, POSTGIS.getUsername())
                .property(PersistenceConfiguration.JDBC_PASSWORD, POSTGIS.getPassword())
                .property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "create")
                // Como en los otros IT: sin EL, Hibernate Validator no arranca
                .validationMode(ValidationMode.NONE)
                .createEntityManagerFactory();
        factory.runInTransaction(CompanyDaoIT::load);
    }

    @AfterAll
    static void stop() {
        if (factory != null) {
            factory.close();
        }
        POSTGIS.stop();
    }

    @Test
    void everyVehicleCountsOnceByItsWorstDocument() {
        PermitOverview.Counts totals = inTransaction(dao -> dao.permitTotals(TODAY, EXPIRING_UNTIL));

        // Problemas: STP 1001 (PNC vencido ayer), STP 1002 (sin PNC), STP 1006 (vencido y por vencer)
        // Por vencer: STP 1003 (vence hoy) y STP 1004 (vence en 30 días)
        // Al día: STP 1005 (vence en 31 días) y ABC-1234
        assertEquals(new PermitOverview.Counts(7, 2, 2, 3), totals);
    }

    @Test
    void theDatabaseCountsLikePermitStatus() {
        List<Vehicle> vehicles = factory.callInTransaction(em ->
                em.createQuery("SELECT v FROM Vehicle v", Vehicle.class).getResultList());
        long withProblems = vehicles.stream().filter(CompanyDaoIT::hasProblem).count();
        long expiring = vehicles.stream()
                .filter(vehicle -> !hasProblem(vehicle) && (expiring(vehicle.getPncValidUntil())
                        || expiring(vehicle.getItvValidUntil())))
                .count();

        assertEquals(PermitOverview.Counts.of(vehicles.size(), expiring, withProblems),
                inTransaction(dao -> dao.permitTotals(TODAY, EXPIRING_UNTIL)));
    }

    @Test
    void companiesComeByNameWithTheirCountsEvenWithoutVehicles() {
        List<PermitOverview.CompanyRow> rows = inTransaction(dao -> dao.permitCounts(null, TODAY, EXPIRING_UNTIL, 0, 20));

        // Litoral por su nombre público; Zeta tiene el nombre público en blanco y va por la razón social
        assertEquals(List.of("Agro Sin Camiones S.A.", "Litoral", "Transportes del Este S.A.", "Zeta Transportes S.A."),
                rows.stream().map(PermitOverview.CompanyRow::name).toList());
        assertEquals(new PermitOverview.Counts(0, 0, 0, 0), rows.get(0).counts());
        assertEquals(new PermitOverview.Counts(6, 1, 2, 3), rows.get(1).counts());
        assertEquals("214567890012", rows.get(1).rut());
        assertEquals(new PermitOverview.Counts(1, 1, 0, 0), rows.get(2).counts());
    }

    @Test
    void companiesComeInPages() {
        List<PermitOverview.CompanyRow> second = inTransaction(dao -> dao.permitCounts(null, TODAY, EXPIRING_UNTIL, 2, 2));

        assertEquals(List.of("Transportes del Este S.A.", "Zeta Transportes S.A."),
                second.stream().map(PermitOverview.CompanyRow::name).toList());
        assertEquals(4, count(null));
    }

    @Test
    void theSearchLooksAtNamesRutRegistrationNumberAndPlates() {
        assertEquals(List.of("Transportes del Este S.A."), names("ESTE"));
        assertEquals(List.of("Litoral"), names("litoral"));
        assertEquals(List.of("Litoral"), names("21.456.789"));
        assertEquals(List.of("Litoral"), names("12345"));
        // La matrícula, con o sin espacio o guion
        assertEquals(List.of("Litoral"), names("stp1003"));
        assertEquals(List.of("Transportes del Este S.A."), names("abc 1234"));
        assertEquals(1, count("stp 1003"));
    }

    @Test
    void findingACompanyByAPlateKeepsAllItsVehiclesInTheCounts() {
        List<PermitOverview.CompanyRow> rows = inTransaction(dao -> dao.permitCounts("STP 1003", TODAY, EXPIRING_UNTIL, 0, 20));

        assertEquals(6, rows.get(0).counts().vehicles());
    }

    @Test
    void aSearchWithoutMatchesIsEmpty() {
        assertTrue(names("no existe").isEmpty());
        assertEquals(0, count("no existe"));
    }

    private static long count(String search) {
        return inTransaction(dao -> dao.countCompanies(search));
    }

    private static List<String> names(String search) {
        return inTransaction(dao -> dao.permitCounts(search, TODAY, EXPIRING_UNTIL, 0, 20)).stream()
                .map(PermitOverview.CompanyRow::name)
                .toList();
    }

    private static boolean hasProblem(Vehicle vehicle) {
        return bad(PermitStatus.of(vehicle.getPncValidUntil(), TODAY))
                || bad(PermitStatus.of(vehicle.getItvValidUntil(), TODAY));
    }

    private static boolean bad(PermitStatus status) {
        return status == PermitStatus.EXPIRED || status == PermitStatus.MISSING;
    }

    private static boolean expiring(LocalDate validUntil) {
        return PermitStatus.of(validUntil, TODAY) == PermitStatus.EXPIRING;
    }

    private static <T> T inTransaction(Function<CompanyDaoBean, T> query) {
        return factory.callInTransaction(em -> query.apply(daoWith(em)));
    }

    // Como en ReportDaoIT: sin contenedor, el EntityManager se pone a mano
    private static CompanyDaoBean daoWith(EntityManager em) {
        try {
            CompanyDaoBean dao = new CompanyDaoBean();
            Field field = CompanyDaoBean.class.getDeclaredField("em");
            field.setAccessible(true);
            field.set(dao, em);
            return dao;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void load(EntityManager em) {
        Company litoral = company(em, "Transportes del Litoral S.A.", "Litoral", "214567890012", "12345");
        Company este = company(em, "Transportes del Este S.A.", null, "210000000002", null);
        company(em, "Agro Sin Camiones S.A.", null, "210000000003", null);
        company(em, "Zeta Transportes S.A.", "   ", "210000000004", null);
        LocalDate farAway = TODAY.plusYears(1);
        vehicle(em, litoral, "STP 1001", TODAY.minusDays(1), farAway);
        vehicle(em, litoral, "STP 1002", null, farAway);
        vehicle(em, litoral, "STP 1003", TODAY, farAway);
        vehicle(em, litoral, "STP 1004", TODAY.plusDays(30), TODAY.plusDays(31));
        vehicle(em, litoral, "STP 1005", TODAY.plusDays(31), farAway);
        vehicle(em, litoral, "STP 1006", TODAY.minusDays(5), TODAY.plusDays(10));
        vehicle(em, este, "ABC-1234", farAway, farAway);
    }

    private static Company company(EntityManager em, String name, String publicName, String rut,
                                   String registrationNumber) {
        Company company = new Company();
        company.setName(name);
        company.setPublicName(publicName);
        company.setRut(rut);
        company.setRegistrationNumber(registrationNumber);
        em.persist(company);
        return company;
    }

    private static void vehicle(EntityManager em, Company company, String licensePlate,
                                LocalDate pncValidUntil, LocalDate itvValidUntil) {
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setLicensePlate(licensePlate);
        vehicle.setBrand("Scania");
        vehicle.setModel("R 450");
        vehicle.setTareWeightKg(15_000d);
        vehicle.setLoadCapacityKg(25_000d);
        vehicle.setPncValidUntil(pncValidUntil);
        vehicle.setItvValidUntil(itvValidUntil);
        em.persist(vehicle);
    }
}
