package uy.carga.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.ValidationMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.Locality;
import uy.carga.domain.RecordedWeighing;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El listado de viajes, la última posición, los desvíos y la idempotencia del pesaje,
 * contra PostgreSQL + PostGIS. Corre en {@code mvn verify} porque necesita Docker.
 */
class TripMonitorDaoIT {

    private static final PostgreSQLContainer POSTGIS = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:18-3.6-alpine").asCompatibleSubstituteFor("postgres"));

    private static final GeometryFactory GEOMETRY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final LocalDate DAY = LocalDate.parse("2026-11-14");

    private static EntityManagerFactory factory;
    private static Long inProgress;
    private static Long finished;
    private static Long companyId;

    @BeforeAll
    static void start() {
        POSTGIS.start();
        factory = new PersistenceConfiguration("trip-monitor-it")
                .managedClass(Waybill.class)
                .managedClass(Vehicle.class)
                .managedClass(Driver.class)
                .managedClass(Company.class)
                .managedClass(Industry.class)
                .managedClass(CargoType.class)
                .managedClass(Locality.class)
                .managedClass(uy.carga.domain.Position.class)
                .managedClass(RecordedWeighing.class)
                .property(PersistenceConfiguration.JDBC_URL, POSTGIS.getJdbcUrl())
                .property(PersistenceConfiguration.JDBC_USER, POSTGIS.getUsername())
                .property(PersistenceConfiguration.JDBC_PASSWORD, POSTGIS.getPassword())
                .property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "create")
                .validationMode(ValidationMode.NONE)
                .createEntityManagerFactory();
        factory.runInTransaction(TripMonitorDaoIT::load);
    }

    @AfterAll
    static void stop() {
        if (factory != null) {
            factory.close();
        }
        POSTGIS.stop();
    }

    @Test
    void theListFiltersByStatusPlateCompanyAndDate() {
        List<TripRow> page = trips(dao -> dao.searchTrips(
                WaybillStatus.IN_PROGRESS, DAY, DAY, companyId, "%4521%", 0, 20));
        long total = trips(dao -> dao.countTrips(
                WaybillStatus.IN_PROGRESS, DAY, DAY, companyId, "%4521%"));

        assertEquals(1L, total);
        assertEquals(List.of(inProgress), page.stream().map(TripRow::getId).toList());
        assertEquals("STP 4521", page.get(0).getLicensePlate());
        long finishedWithThatPlate = trips(dao -> dao.countTrips(
                WaybillStatus.FINISHED, DAY, DAY, companyId, "%4521%"));
        assertEquals(0L, finishedWithThatPlate);
    }

    @Test
    void theSecondPageDoesNotRepeatTheFirst() {
        List<TripRow> first = trips(dao -> dao.searchTrips(WaybillStatus.FINISHED, null, null, null, null, 0, 1));
        List<TripRow> second = trips(dao -> dao.searchTrips(WaybillStatus.FINISHED, null, null, null, null, 1, 1));

        assertEquals(1, first.size());
        assertEquals(1, second.size());
        assertTrue(!first.get(0).getId().equals(second.get(0).getId()));
    }

    @Test
    void theLastPositionIsTheLatestOfThatWaybill() {
        List<LastPosition> latest = route(positions -> positions.lastPositions(List.of(inProgress, finished)));

        LastPosition moving = latest.stream().filter(position -> position.waybillId() == inProgress).findFirst().orElseThrow();
        assertEquals(-34.90, moving.latitude(), 0.0001);
        assertEquals(-56.15, moving.longitude(), 0.0001);
        assertEquals(Instant.parse("2026-11-14T18:00:00Z"), moving.measuredAt());
    }

    @Test
    void aPointFarFromThePlannedRouteIsADeviation() {
        String planned = route(positions -> positions.plannedRouteGeoJson(inProgress));
        List<RouteDeviation> deviations = route(positions -> positions.deviations(inProgress, 500));

        assertTrue(planned.contains("LineString"));
        assertEquals(1, deviations.size());
        assertEquals(-34.88, deviations.get(0).latitude(), 0.0001);
        assertTrue(deviations.get(0).meters() > 500);
        assertNull(route(positions -> positions.plannedRouteGeoJson(finished)));
    }

    @Test
    void savingTheSameWeighingTwiceKeepsOneRow() {
        stored(dao -> {
            dao.save(weighing("w1", 30_000));
            return null;
        });
        stored(dao -> {
            dao.save(weighing("w1", 31_000));
            return null;
        });

        List<RecordedWeighing> rows = stored(dao -> dao.search("%4521%", null, null, inProgress, 0, 20));
        long saved = stored(dao -> dao.count("%4521%", null, null, inProgress));
        assertEquals(1L, saved);
        assertEquals(31_000d, rows.get(0).getGrossWeightKg());
    }

    private static RecordedWeighing weighing(String id, double kilos) {
        RecordedWeighing weighing = new RecordedWeighing();
        weighing.setId(id);
        weighing.setLicensePlate("STP 4521");
        weighing.setTollStation("Peaje Santa Lucía");
        weighing.setMeasuredAt(Instant.parse("2026-11-14T16:00:00Z"));
        weighing.setGrossWeightKg(kilos);
        weighing.setWaybillId(inProgress);
        return weighing;
    }

    private static <T> T trips(java.util.function.Function<WaybillDaoBean, T> query) {
        return factory.callInTransaction(em -> query.apply(waybillsWith(em)));
    }

    private static <T> T route(PositionsCall<T> query) {
        return factory.callInTransaction(em -> query.run(positionsWith(em)));
    }

    private static <T> T stored(WeighingsCall<T> query) {
        return factory.callInTransaction(em -> query.run(weighingsWith(em)));
    }

    private static WaybillDaoBean waybillsWith(EntityManager em) {
        return with(new WaybillDaoBean(), em);
    }

    private static JPAPositionRepository positionsWith(EntityManager em) {
        return with(new JPAPositionRepository(), em);
    }

    private static RecordedWeighingDaoBean weighingsWith(EntityManager em) {
        return with(new RecordedWeighingDaoBean(), em);
    }

    private static <T> T with(T dao, EntityManager em) {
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
        Company company = new Company();
        company.setName("Transporte Sur S.A.");
        company.setPublicName("Transporte Sur");
        company.setRut("210000000014");
        em.persist(company);
        companyId = company.getId();
        Industry industry = new Industry();
        industry.setName("Agropecuario");
        em.persist(industry);
        CargoType cargo = new CargoType();
        cargo.setName("Granos");
        em.persist(cargo);
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setLicensePlate("STP 4521");
        vehicle.setBrand("Scania");
        vehicle.setModel("R 450");
        vehicle.setTareWeightKg(15_000d);
        vehicle.setLoadCapacityKg(25_000d);
        em.persist(vehicle);
        Vehicle otherVehicle = new Vehicle();
        otherVehicle.setCompany(company);
        otherVehicle.setLicensePlate("STP 9999");
        otherVehicle.setBrand("Volvo");
        otherVehicle.setModel("FH");
        otherVehicle.setTareWeightKg(15_000d);
        otherVehicle.setLoadCapacityKg(25_000d);
        em.persist(otherVehicle);

        Waybill moving = waybill(company, industry, cargo, vehicle, WaybillStatus.IN_PROGRESS, DAY);
        moving.setPlannedRoute(GEOMETRY.createLineString(new Coordinate[] {
                new Coordinate(-56.16, -34.90),
                new Coordinate(-56.10, -34.90)
        }));
        em.persist(moving);
        Waybill done = waybill(company, industry, cargo, vehicle, WaybillStatus.FINISHED, DAY.minusDays(1));
        em.persist(done);
        Waybill other = waybill(company, industry, cargo, otherVehicle, WaybillStatus.FINISHED, DAY.minusDays(2));
        em.persist(other);
        em.flush();
        inProgress = moving.getId();
        finished = done.getId();

        JPAPositionRepository positions = positionsWith(em);
        positions.save(point("early", inProgress, "2026-11-14T12:00:00Z", -34.90, -56.16));
        positions.save(point("late", inProgress, "2026-11-14T18:00:00Z", -34.90, -56.15));
        positions.save(point("on-line", inProgress, "2026-11-14T13:00:00Z", -34.90, -56.13));
        positions.save(point("off-line", inProgress, "2026-11-14T14:00:00Z", -34.88, -56.13));
        positions.save(point("finished", finished, "2026-11-13T12:00:00Z", -34.90, -56.16));
    }

    private static uy.carga.domain.Position point(String id, Long waybillId, String at, double latitude, double longitude) {
        return uy.carga.domain.Position.builder()
                .id(id)
                .licensePlate("STP 4521")
                .measuredAt(Instant.parse(at))
                .waybillId(waybillId)
                .location(GEOMETRY.createPoint(new Coordinate(longitude, latitude)))
                .build();
    }

    private static Waybill waybill(Company company, Industry industry, CargoType cargo, Vehicle vehicle,
                                   WaybillStatus status, LocalDate date) {
        Waybill waybill = new Waybill();
        waybill.setCompany(company);
        waybill.setIndustry(industry);
        waybill.setCargoType(cargo);
        waybill.setVehicle(vehicle);
        waybill.setVolume(new BigDecimal("10.00"));
        waybill.setTripDate(date);
        waybill.setOrigin("Montevideo");
        waybill.setDestination("Paysandú");
        waybill.setStatus(status);
        waybill.setCreatedBy("prueba");
        waybill.setCreatedAt(LocalDateTime.parse("2026-11-01T09:00:00"));
        return waybill;
    }

    @FunctionalInterface
    private interface PositionsCall<T> {
        T run(JPAPositionRepository positions);
    }

    @FunctionalInterface
    private interface WeighingsCall<T> {
        T run(RecordedWeighingDaoBean weighings);
    }
}
