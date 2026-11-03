package uy.carga.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.ValidationMode;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import uy.carga.business.InboxTab;
import uy.carga.domain.AuditAction;
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.InspectionAudit;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;
import uy.carga.domain.Waybill;

/**
 * Filtros combinados de la bandeja contra PostgreSQL. La empresa y el vehículo salen en la misma
 * consulta del listado: no hay una consulta extra por fila.
 */
class InspectionCaseDaoIT {

    private static final PostgreSQLContainer POSTGIS = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:18-3.6-alpine").asCompatibleSubstituteFor("postgres"));

    private static EntityManagerFactory factory;
    private static Long companyA;
    private static Long companyB;
    private static Long resolvedA;

    @BeforeAll
    static void start() {
        POSTGIS.start();
        factory = new PersistenceConfiguration("inbox-it")
                .managedClass(Waybill.class)
                .managedClass(InspectionCase.class)
                .managedClass(InspectionAudit.class)
                .managedClass(Vehicle.class)
                .managedClass(Driver.class)
                .managedClass(Company.class)
                .managedClass(Industry.class)
                .managedClass(CargoType.class)
                .managedClass(Locality.class)
                .property(PersistenceConfiguration.JDBC_URL, POSTGIS.getJdbcUrl())
                .property(PersistenceConfiguration.JDBC_USER, POSTGIS.getUsername())
                .property(PersistenceConfiguration.JDBC_PASSWORD, POSTGIS.getPassword())
                .property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "create")
                .property("hibernate.generate_statistics", "true")
                .validationMode(ValidationMode.NONE)
                .createEntityManagerFactory();
        factory.runInTransaction(InspectionCaseDaoIT::load);
    }

    @AfterAll
    static void stop() {
        if (factory != null) {
            factory.close();
        }
        POSTGIS.stop();
    }

    @Test
    void typeCompanyAndStatusFilterTogetherAndThePendingTabStaysOldestFirst() {
        List<String> excesoDeA = inTransaction(dao -> dao.listForInbox(
                        InboxTab.BANDEJA.statuses(), ViolationType.EXCESO_CARGA, companyA))
                .stream().map(InspectionCase::getDetectionKey).toList();
        List<String> bandeja = inTransaction(dao -> dao.listForInbox(InboxTab.BANDEJA.statuses(), null, null))
                .stream().map(InspectionCase::getDetectionKey).toList();

        // d1 es exceso de A y está detectado. El exceso confirmado de A queda en la otra pestaña.
        assertEquals(List.of("d1"), excesoDeA);
        // Notificación ascendente, y la detectada (sin fecha) al final.
        assertEquals(List.of("d3", "d2", "d1"), bandeja);
        long bandejaDeA = inTransaction(dao -> dao.countForInbox(InboxTab.BANDEJA.statuses(), null, companyA));
        long resueltosExcesoDeA = inTransaction(dao -> dao.countForInbox(
                InboxTab.RESUELTOS.statuses(), ViolationType.EXCESO_CARGA, companyA));
        long bandejaDeB = inTransaction(dao -> dao.countForInbox(InboxTab.BANDEJA.statuses(), null, companyB));
        long resueltos = inTransaction(dao -> dao.countForInbox(InboxTab.RESUELTOS.statuses(), null, null));
        assertEquals(3L, bandejaDeA);
        assertEquals(1L, resueltosExcesoDeA);
        assertEquals(0L, bandejaDeB);
        assertEquals(3L, resueltos);
    }

    @Test
    void theCompanyNameAndThePlateComeFromTheListQuery() {
        Statistics statistics = factory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        factory.callInTransaction(em -> {
            statistics.clear();
            List<InspectionCase> rows = daoWith(em).listForInbox(
                    InboxTab.BANDEJA.statuses(), ViolationType.EXCESO_CARGA, companyA);
            for (InspectionCase row : rows) {
                row.getCompany().getName();
                row.getVehicle().getLicensePlate();
            }
            assertEquals(1, rows.size());
            assertEquals("Transportes del Litoral S.A.", rows.get(0).getCompany().getName());
            assertEquals("AAA 0001", rows.get(0).getVehicle().getLicensePlate());
            assertEquals(1, statistics.getPrepareStatementCount(), Arrays.toString(statistics.getQueries()));
            return null;
        });
    }

    @Test
    void resolutionsOfACaseComeBackInOrderFromOneQuery() {
        List<String> officials = inAudit(dao -> dao.listResolutions(List.of(resolvedA))).stream()
                .map(ResolutionStamp::username)
                .toList();

        assertEquals(List.of("ana", "beto"), officials);
    }

    private static <T> T inTransaction(Function<InspectionCaseDaoBean, T> query) {
        return factory.callInTransaction(em -> query.apply(daoWith(em)));
    }

    private static <T> T inAudit(Function<InspectionAuditDaoBean, T> query) {
        return factory.callInTransaction(em -> query.apply(auditWith(em)));
    }

    private static InspectionCaseDaoBean daoWith(EntityManager em) {
        return inject(new InspectionCaseDaoBean(), em);
    }

    private static InspectionAuditDaoBean auditWith(EntityManager em) {
        return inject(new InspectionAuditDaoBean(), em);
    }

    private static <T> T inject(T dao, EntityManager em) {
        try {
            Field field = dao.getClass().getDeclaredField("em");
            field.setAccessible(true);
            field.set(dao, em);
            return dao;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void load(EntityManager em) {
        Company litoral = company(em, "Transportes del Litoral S.A.", "210000000011");
        Company otra = company(em, "Transportes B S.A.", "210000000012");
        companyA = litoral.getId();
        companyB = otra.getId();
        Vehicle aaa = vehicle(em, litoral, "AAA 0001");
        Vehicle bbb = vehicle(em, otra, "BBB 0001");
        inspectionCase(em, "d1", aaa, ViolationType.EXCESO_CARGA, InspectionCaseStatus.DETECTADA, null);
        inspectionCase(em, "d2", aaa, ViolationType.DESVIO_DE_RUTA, InspectionCaseStatus.NOTIFICADA, "2026-10-01");
        inspectionCase(em, "d3", aaa, ViolationType.VIAJE_SIN_GUIA, InspectionCaseStatus.EN_DESCARGO, "2026-09-01");
        InspectionCase confirmedB = inspectionCase(
                em, "r1", bbb, ViolationType.EXCESO_CARGA, InspectionCaseStatus.CONFIRMADA, "2026-08-01");
        inspectionCase(em, "r2", bbb, ViolationType.VEHICULO_SIN_HABILITACION, InspectionCaseStatus.DESESTIMADA, "2026-07-15");
        InspectionCase confirmedA = inspectionCase(
                em, "r3", aaa, ViolationType.EXCESO_CARGA, InspectionCaseStatus.CONFIRMADA, "2026-08-20");
        resolvedA = confirmedA.getId();
        audit(em, confirmedA, "ana", "2026-08-20T12:00:00Z");
        audit(em, confirmedA, "beto", "2026-08-21T12:00:00Z");
        audit(em, confirmedB, "ana", "2026-08-01T12:00:00Z");
    }

    private static Company company(EntityManager em, String name, String rut) {
        Company company = new Company();
        company.setName(name);
        company.setRut(rut);
        em.persist(company);
        return company;
    }

    private static Vehicle vehicle(EntityManager em, Company company, String plate) {
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setLicensePlate(plate);
        vehicle.setBrand("Scania");
        vehicle.setModel("R 450");
        vehicle.setTareWeightKg(15_000d);
        vehicle.setLoadCapacityKg(25_000d);
        em.persist(vehicle);
        return vehicle;
    }

    private static InspectionCase inspectionCase(EntityManager em, String key, Vehicle vehicle, ViolationType type,
                                                 InspectionCaseStatus status, String notification) {
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setDetectionKey(key);
        inspectionCase.setType(type);
        inspectionCase.setStatus(status);
        inspectionCase.setCompany(vehicle.getCompany());
        inspectionCase.setVehicle(vehicle);
        inspectionCase.setNotificationDate(notification == null ? null : LocalDate.parse(notification));
        em.persist(inspectionCase);
        return inspectionCase;
    }

    private static void audit(EntityManager em, InspectionCase inspectionCase, String username, String at) {
        InspectionAudit audit = new InspectionAudit();
        audit.setInspectionCase(inspectionCase);
        audit.setUsername(username);
        audit.setAction(AuditAction.RESOLVER);
        audit.setGrounds("Fundamento de la prueba.");
        audit.setOccurredAt(Instant.parse(at));
        audit.setPreviousStatus(InspectionCaseStatus.EN_DESCARGO);
        audit.setNewStatus(inspectionCase.getStatus());
        em.persist(audit);
    }
}
