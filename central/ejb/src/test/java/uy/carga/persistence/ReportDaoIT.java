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
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSummary;
import uy.carga.business.dto.ReportSummary.InfractionBlock;
import uy.carga.business.dto.ReportSummary.Infractions;
import uy.carga.business.dto.ReportSummary.TripsInPeriod;
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Las consultas del reporte (RF-11) contra PostgreSQL de verdad, como JPADetectionFinderIT. Tiene
 * su propia unidad de persistencia y carga sus datos: no depende del seed ni de otros IT.
 *
 * Los datos (hoy es 2026-11-01; el 2026-10-05 es lunes):
 *
 * Guías finalizadas (volumen entre paréntesis):
 *   w1 10-05 Montevideo, Granos/Agropecuario (10)    w2 10-05 Montevideo, Madera/Forestal (20)
 *   w3 10-07 Paysandú,   Granos/Agropecuario (30)    w4 10-14 Montevideo, Granos/Agropecuario (40)
 *   w5 11-02 Paysandú,   Madera/Forestal (50)        w7 10-06 sin localidad, Granos/Agropecuario (5)
 * Guía asignada, que no cuenta: w6 10-06 Montevideo, Granos (1000).
 *
 * Casos con guía: c1 EXCESO confirmado (w1), c2 DESVIO desestimado (w3), c3 DESVIO confirmado (w2),
 * c4 EXCESO detectado (w4), c11 DESVIO confirmado (w7).
 * Casos sin guía: c5 SIN_GUIA confirmado 10-06, c6 SIN_GUIA notificado 10-20, c7 SIN_HABILITACION
 * confirmado 10-05 23:30 en Uruguay (ya es 10-06 en UTC), c8 SIN_HABILITACION detectado 10-06 00:30
 * en Uruguay, c9 sin detectedAt (nunca cuenta).
 */
class ReportDaoIT {

    private static final PostgreSQLContainer POSTGIS = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:18-3.6-alpine").asCompatibleSubstituteFor("postgres"));

    private static final LocalDate TODAY = LocalDate.parse("2026-11-01");

    private static EntityManagerFactory factory;
    private static Long granos;
    private static Long madera;
    private static Long companyA;
    private static Long companyB;

    @BeforeAll
    static void start() {
        POSTGIS.start();
        factory = new PersistenceConfiguration("report-it")
                .managedClass(Waybill.class)
                .managedClass(InspectionCase.class)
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
                // Como en los otros IT: sin EL, Hibernate Validator no arranca
                .validationMode(ValidationMode.NONE)
                .createEntityManagerFactory();
        factory.runInTransaction(ReportDaoIT::load);
    }

    @AfterAll
    static void stop() {
        if (factory != null) {
            factory.close();
        }
        POSTGIS.stop();
    }

    // Vehículos: A tiene dos habilitados (uno vence justo hoy) y uno con el PNC vencido; B, uno sin
    // ITV y otro con la ITV vencida; C, uno habilitado
    @Test
    void enabledVehiclesAndCompaniesAreCountedAtToday() {
        ReportSummary.EnabledTotals totals = inTransaction(dao -> dao.enabledTotals(TODAY));

        assertEquals(3, totals.vehicles());
        assertEquals(2, totals.companies());
        assertEquals(List.of("Transportes A S.A.", "Transportes C S.A."),
                totals.companyRows().stream().map(ReportSummary.EnabledCompany::name).toList());
        assertEquals(List.of(2L, 1L), totals.companyRows().stream().map(ReportSummary.EnabledCompany::vehicles).toList());
        assertEquals(List.of("AAA 0001", "AAA 0002", "CCC 0001"),
                totals.vehicleRows().stream().map(ReportSummary.EnabledVehicle::licensePlate).toList());
    }

    @Test
    void enabledVehiclesCanBeLimitedToOneCompanyWithoutChangingTheTotals() {
        ReportSummary.EnabledTotals totals = inTransaction(dao -> dao.enabledTotals(TODAY, companyA));

        assertEquals(3, totals.vehicles());
        assertEquals(2, totals.companies());
        assertEquals(List.of("Transportes A S.A.", "Transportes C S.A."),
                totals.companyRows().stream().map(ReportSummary.EnabledCompany::name).toList());
        assertEquals(List.of("AAA 0001", "AAA 0002"),
                totals.vehicleRows().stream().map(ReportSummary.EnabledVehicle::licensePlate).toList());
    }

    @Test
    void theDayAfterTheExpiryTheVehicleIsNoLongerEnabled() {
        ReportSummary.EnabledTotals totals = inTransaction(dao -> dao.enabledTotals(TODAY.plusDays(1)));

        // Solo siguen A (vigente hasta 2027) y C
        assertEquals(2, totals.vehicles());
        assertEquals(2, totals.companies());
    }

    @Test
    void tripsAreGroupedByDayCountingOnlyFinishedWaybills() {
        assertEquals(List.of(
                        trips("2026-10-05", 2), trips("2026-10-06", 1), trips("2026-10-07", 1),
                        trips("2026-10-14", 1), trips("2026-11-02", 1)),
                inTransaction(dao -> dao.tripsByPeriod(ReportFilter.none(), Granularity.DAY)));
    }

    @Test
    void tripsAreGroupedByWeekStartingOnMonday() {
        assertEquals(List.of(trips("2026-10-05", 4), trips("2026-10-12", 1), trips("2026-11-02", 1)),
                inTransaction(dao -> dao.tripsByPeriod(ReportFilter.none(), Granularity.WEEK)));
    }

    @Test
    void tripsAreGroupedByMonth() {
        assertEquals(List.of(trips("2026-10-01", 5), trips("2026-11-01", 1)),
                inTransaction(dao -> dao.tripsByPeriod(ReportFilter.none(), Granularity.MONTH)));
    }

    @Test
    void tripsAreFilteredByCargoTypeDepartmentAndPeriod() {
        assertEquals(List.of(trips("2026-10-05", 1), trips("2026-10-06", 1), trips("2026-10-07", 1),
                        trips("2026-10-14", 1)),
                inTransaction(dao -> dao.tripsByPeriod(new ReportFilter(granos, null, null, null), Granularity.DAY)));
        // Sin localidad de origen no hay departamento: w7 queda afuera
        assertEquals(List.of(trips("2026-10-05", 2), trips("2026-10-14", 1)),
                inTransaction(dao -> dao.tripsByPeriod(new ReportFilter(null, "Montevideo", null, null), Granularity.DAY)));
        assertEquals(List.of(trips("2026-10-14", 1)),
                inTransaction(dao -> dao.tripsByPeriod(new ReportFilter(granos, "Montevideo",
                        LocalDate.parse("2026-10-06"), LocalDate.parse("2026-10-14")), Granularity.DAY)));
    }

    @Test
    void thePeriodIncludesBothEnds() {
        assertEquals(List.of(trips("2026-10-07", 1), trips("2026-10-14", 1)),
                inTransaction(dao -> dao.tripsByPeriod(new ReportFilter(null, null,
                        LocalDate.parse("2026-10-07"), LocalDate.parse("2026-10-14")), Granularity.DAY)));
    }

    @Test
    void tripsAndInfractionsCanBeLimitedToOneCompany() {
        assertEquals(List.of(), inTransaction(dao -> dao.tripsByPeriod(
                new ReportFilter(null, null, null, null, companyB), Granularity.DAY)));
        assertEquals(List.of(), inTransaction(dao -> dao.volumeByIndustry(
                new ReportFilter(null, null, null, null, companyB))));
        Infractions ofA = inTransaction(dao -> dao.infractions(new ReportFilter(null, null, null, null, companyA)));
        assertBlock(ofA.withWaybill(), 5, 3, "0.6000", 2, 0, 0, 3);
        assertBlock(ofA.withoutWaybill(), 0, 0, "0.0000", 0, 0, 0, 0);
        assertBlock(ofA.total(), 5, 3, "0.6000", 2, 0, 0, 3);
        Infractions ofB = inTransaction(dao -> dao.infractions(new ReportFilter(null, null, null, null, companyB)));
        assertBlock(ofB.withWaybill(), 0, 0, "0.0000", 0, 0, 0, 0);
        assertBlock(ofB.withoutWaybill(), 4, 2, "0.5000", 0, 2, 2, 0);
        assertBlock(ofB.total(), 4, 2, "0.5000", 0, 2, 2, 0);
    }

    @Test
    void aPeriodWithoutTripsIsEmpty() {
        assertEquals(List.of(), inTransaction(dao -> dao.tripsByPeriod(
                new ReportFilter(null, null, LocalDate.parse("2027-01-01"), null), Granularity.MONTH)));
    }

    @Test
    void volumeIsTheSumPerIndustryOfFinishedWaybills() {
        assertEquals(List.of(volume("Agropecuario", "85.00"), volume("Forestal", "70.00")),
                inTransaction(dao -> dao.volumeByIndustry(ReportFilter.none())).stream().map(ReportDaoIT::bare).toList());
    }

    @Test
    void volumeIsFilteredWithTheSameFiltersAsTrips() {
        assertEquals(List.of(volume("Agropecuario", "85.00")),
                inTransaction(dao -> dao.volumeByIndustry(new ReportFilter(granos, null, null, null)))
                        .stream().map(ReportDaoIT::bare).toList());
        assertEquals(List.of(volume("Agropecuario", "10.00"), volume("Forestal", "20.00")),
                inTransaction(dao -> dao.volumeByIndustry(new ReportFilter(null, "Montevideo",
                        LocalDate.parse("2026-10-05"), LocalDate.parse("2026-10-05"))))
                        .stream().map(ReportDaoIT::bare).toList());
        assertEquals(List.of(volume("Forestal", "50.00")),
                inTransaction(dao -> dao.volumeByIndustry(new ReportFilter(madera, "Paysandú", null, null)))
                        .stream().map(ReportDaoIT::bare).toList());
    }

    @Test
    void infractionsWithNoFiltersHaveBothSetsAndTheTotal() {
        Infractions infractions = inTransaction(dao -> dao.infractions(ReportFilter.none()));

        assertBlock(infractions.withWaybill(), 5, 3, "0.6000", 2, 0, 0, 3);
        assertBlock(infractions.withoutWaybill(), 4, 2, "0.5000", 0, 2, 2, 0);
        assertBlock(infractions.total(), 9, 5, "0.5556", 2, 2, 2, 3);
    }

    @Test
    void theCasesWithoutDetectedAtAreLeftOut() {
        // c9 es SIN_GUIA confirmado y no tiene detectedAt: si contara, serían 3 y 3
        assertEquals(2, inTransaction(dao -> dao.infractions(ReportFilter.none()))
                .withoutWaybill().byType().get(ViolationType.VIAJE_SIN_GUIA.ordinal()).count());
    }

    @Test
    void theCargoFilterOnlyReachesTheCasesWithAWaybillAndHidesTheTotal() {
        Infractions infractions = inTransaction(dao -> dao.infractions(new ReportFilter(madera, null, null, null)));

        assertBlock(infractions.withWaybill(), 1, 1, "1.0000", 0, 0, 0, 1);
        assertBlock(infractions.withoutWaybill(), 0, 0, "0.0000", 0, 0, 0, 0);
        assertNull(infractions.total());
    }

    @Test
    void theDepartmentFilterOnlyReachesTheCasesWithAWaybillAndHidesTheTotal() {
        Infractions infractions = inTransaction(dao -> dao.infractions(new ReportFilter(null, "Montevideo", null, null)));

        // c1, c3 y c4; c11 es de una guía sin localidad
        assertBlock(infractions.withWaybill(), 3, 2, "0.6667", 2, 0, 0, 1);
        assertBlock(infractions.withoutWaybill(), 0, 0, "0.0000", 0, 0, 0, 0);
        assertNull(infractions.total());
    }

    @Test
    void thePeriodIsInUruguayDaysAndAppliesToBothSets() {
        Infractions infractions = inTransaction(dao -> dao.infractions(new ReportFilter(null, null,
                LocalDate.parse("2026-10-05"), LocalDate.parse("2026-10-05"))));

        assertBlock(infractions.withWaybill(), 2, 2, "1.0000", 1, 0, 0, 1);
        // Solo c7 (23:30 del 10-05 en Uruguay). c8, de las 00:30 del 10-06, queda afuera
        assertBlock(infractions.withoutWaybill(), 1, 1, "1.0000", 0, 1, 0, 0);
        assertBlock(infractions.total(), 3, 3, "1.0000", 1, 1, 0, 1);
    }

    @Test
    void cargoAndDepartmentLeaveTheCasesWithoutAWaybillOut() {
        Infractions infractions = inTransaction(dao -> dao.infractions(new ReportFilter(granos, "Montevideo",
                LocalDate.parse("2026-10-05"), LocalDate.parse("2026-10-05"))));

        // c1 es la única con guía de Granos en Montevideo ese día
        assertBlock(infractions.withWaybill(), 1, 1, "1.0000", 1, 0, 0, 0);
        // La carga y el departamento dejan afuera los casos sin guía, aunque el período los incluiría
        assertBlock(infractions.withoutWaybill(), 0, 0, "0.0000", 0, 0, 0, 0);
        assertNull(infractions.total());
    }

    @Test
    void withNoCasesInThePeriodTheRateIsZero() {
        Infractions infractions = inTransaction(dao -> dao.infractions(new ReportFilter(null, null,
                LocalDate.parse("2027-01-01"), null)));

        assertBlock(infractions.withWaybill(), 0, 0, "0.0000", 0, 0, 0, 0);
        assertBlock(infractions.withoutWaybill(), 0, 0, "0.0000", 0, 0, 0, 0);
        assertBlock(infractions.total(), 0, 0, "0.0000", 0, 0, 0, 0);
    }

    // Orden de byType: el de ViolationType (exceso, sin habilitación, sin guía, desvío)
    private static void assertBlock(InfractionBlock block, long detected, long confirmed, String rate,
                                    long excess, long unauthorized, long noWaybill, long deviation) {
        assertNotNull(block);
        assertEquals(detected, block.detected());
        assertEquals(confirmed, block.confirmed());
        assertEquals(new BigDecimal(rate), block.rate());
        assertEquals(List.of(excess, unauthorized, noWaybill, deviation),
                block.byType().stream().map(ReportSummary.TypeCount::count).toList());
    }

    private static TripsInPeriod trips(String period, long count) {
        return new TripsInPeriod(LocalDate.parse(period), count);
    }

    private static ReportSummary.IndustryVolume volume(String industry, String volume) {
        return new ReportSummary.IndustryVolume(null, industry, new BigDecimal(volume));
    }

    // Sin el id de la industria, que genera la base
    private static ReportSummary.IndustryVolume bare(ReportSummary.IndustryVolume volume) {
        return new ReportSummary.IndustryVolume(null, volume.industry(), volume.volume());
    }

    private static <T> T inTransaction(Function<ReportDaoBean, T> query) {
        return factory.callInTransaction(em -> query.apply(daoWith(em)));
    }

    // Como en JPADetectionFinderIT: sin contenedor, el EntityManager se pone a mano
    private static ReportDaoBean daoWith(EntityManager em) {
        try {
            ReportDaoBean dao = new ReportDaoBean();
            Field field = ReportDaoBean.class.getDeclaredField("em");
            field.setAccessible(true);
            field.set(dao, em);
            return dao;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void load(EntityManager em) {
        Company transportesA = company(em, "Transportes A S.A.", "210000000001");
        Company transportesB = company(em, "Transportes B S.A.", "210000000002");
        Company transportesC = company(em, "Transportes C S.A.", "210000000003");
        companyA = transportesA.getId();
        companyB = transportesB.getId();
        Industry agro = industry(em, "Agropecuario");
        Industry forestal = industry(em, "Forestal");
        CargoType granosType = cargoType(em, "Granos");
        CargoType maderaType = cargoType(em, "Madera");
        granos = granosType.getId();
        madera = maderaType.getId();
        Locality montevideo = locality(em, "Montevideo", "Montevideo");
        Locality paysandu = locality(em, "Paysandú", "Paysandú");

        // Vehículos de A: vence hoy (habilitado), vigente (habilitado) y con el PNC vencido
        Vehicle a1 = vehicle(em, transportesA, "AAA 0001", TODAY, TODAY.plusMonths(6));
        vehicle(em, transportesA, "AAA 0002", TODAY.plusYears(1), TODAY.plusYears(1));
        vehicle(em, transportesA, "AAA 0003", TODAY.minusDays(1), TODAY.plusMonths(6));
        // B: sin ITV registrada y con la ITV vencida
        Vehicle b1 = vehicle(em, transportesB, "BBB 0001", TODAY.plusMonths(6), null);
        vehicle(em, transportesB, "BBB 0002", TODAY.plusMonths(6), TODAY.minusDays(1));
        vehicle(em, transportesC, "CCC 0001", TODAY.plusYears(1), TODAY.plusYears(1));

        Waybill w1 = waybill(em, transportesA, agro, granosType, "10.00", "2026-10-05", montevideo, WaybillStatus.FINISHED);
        Waybill w2 = waybill(em, transportesA, forestal, maderaType, "20.00", "2026-10-05", montevideo, WaybillStatus.FINISHED);
        Waybill w3 = waybill(em, transportesA, agro, granosType, "30.00", "2026-10-07", paysandu, WaybillStatus.FINISHED);
        Waybill w4 = waybill(em, transportesA, agro, granosType, "40.00", "2026-10-14", montevideo, WaybillStatus.FINISHED);
        waybill(em, transportesA, forestal, maderaType, "50.00", "2026-11-02", paysandu, WaybillStatus.FINISHED);
        waybill(em, transportesA, agro, granosType, "1000.00", "2026-10-06", montevideo, WaybillStatus.ASSIGNED);
        Waybill w7 = waybill(em, transportesA, agro, granosType, "5.00", "2026-10-06", null, WaybillStatus.FINISHED);

        inspectionCase(em, 1, a1, w1, ViolationType.EXCESO_CARGA, InspectionCaseStatus.CONFIRMADA, "2026-10-05T15:00:00Z");
        inspectionCase(em, 2, a1, w3, ViolationType.DESVIO_DE_RUTA, InspectionCaseStatus.DESESTIMADA, "2026-10-07T15:00:00Z");
        inspectionCase(em, 3, a1, w2, ViolationType.DESVIO_DE_RUTA, InspectionCaseStatus.CONFIRMADA, "2026-10-05T16:00:00Z");
        inspectionCase(em, 4, a1, w4, ViolationType.EXCESO_CARGA, InspectionCaseStatus.DETECTADA, "2026-10-14T15:00:00Z");
        inspectionCase(em, 11, a1, w7, ViolationType.DESVIO_DE_RUTA, InspectionCaseStatus.CONFIRMADA, "2026-10-06T15:00:00Z");
        inspectionCase(em, 5, b1, null, ViolationType.VIAJE_SIN_GUIA, InspectionCaseStatus.CONFIRMADA, "2026-10-06T15:00:00Z");
        inspectionCase(em, 6, b1, null, ViolationType.VIAJE_SIN_GUIA, InspectionCaseStatus.NOTIFICADA, "2026-10-20T15:00:00Z");
        // 23:30 del 10-05 en Uruguay (UTC-3) es 02:30 del 10-06 en UTC
        inspectionCase(em, 7, b1, null, ViolationType.VEHICULO_SIN_HABILITACION, InspectionCaseStatus.CONFIRMADA, "2026-10-06T02:30:00Z");
        inspectionCase(em, 8, b1, null, ViolationType.VEHICULO_SIN_HABILITACION, InspectionCaseStatus.DETECTADA, "2026-10-06T03:30:00Z");
        inspectionCase(em, 9, b1, null, ViolationType.VIAJE_SIN_GUIA, InspectionCaseStatus.CONFIRMADA, null);
    }

    private static Company company(EntityManager em, String name, String rut) {
        Company company = new Company();
        company.setName(name);
        company.setRut(rut);
        em.persist(company);
        return company;
    }

    private static Industry industry(EntityManager em, String name) {
        Industry industry = new Industry();
        industry.setName(name);
        em.persist(industry);
        return industry;
    }

    private static CargoType cargoType(EntityManager em, String name) {
        CargoType cargoType = new CargoType();
        cargoType.setName(name);
        em.persist(cargoType);
        return cargoType;
    }

    private static Locality locality(EntityManager em, String name, String department) {
        Locality locality = new Locality();
        locality.setName(name);
        locality.setDepartment(department);
        locality.setLatitude(-34.9);
        locality.setLongitude(-56.2);
        em.persist(locality);
        return locality;
    }

    private static Vehicle vehicle(EntityManager em, Company company, String licensePlate,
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
        return vehicle;
    }

    private static Waybill waybill(EntityManager em, Company company, Industry industry, CargoType cargoType,
                                   String volume, String tripDate, Locality origin, WaybillStatus status) {
        Waybill waybill = new Waybill();
        waybill.setCompany(company);
        waybill.setIndustry(industry);
        waybill.setCargoType(cargoType);
        waybill.setVolume(new BigDecimal(volume));
        waybill.setTripDate(LocalDate.parse(tripDate));
        waybill.setOrigin("Origen");
        waybill.setDestination("Destino");
        waybill.setOriginLocality(origin);
        waybill.setStatus(status);
        waybill.setCreatedBy("prueba");
        waybill.setCreatedAt(LocalDateTime.parse("2026-10-01T09:00:00"));
        em.persist(waybill);
        return waybill;
    }

    private static void inspectionCase(EntityManager em, int number, Vehicle vehicle, Waybill waybill,
                                       ViolationType type, InspectionCaseStatus status, String detectedAt) {
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setType(type);
        inspectionCase.setStatus(status);
        inspectionCase.setCompany(vehicle.getCompany());
        inspectionCase.setVehicle(vehicle);
        inspectionCase.setWaybill(waybill);
        inspectionCase.setDetectionKey("c" + number);
        inspectionCase.setDetectedAt(detectedAt == null ? null : Instant.parse(detectedAt));
        em.persist(inspectionCase);
    }
}
