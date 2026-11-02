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
import uy.carga.domain.Driver;
import uy.carga.domain.Company;
import uy.carga.domain.WaybillStatus;
import uy.carga.domain.Waybill;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * R4: a qué Guía se asocia una posición, contra PostgreSQL de verdad, como JPAPositionRepositoryIT.
 * Las tablas las crea Hibernate a partir de las entidades del CUC-05.
 */
class JPAWaybillFinderIT {

    private static final PostgreSQLContainer POSTGIS = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:18-3.6-alpine").asCompatibleSubstituteFor("postgres"));

    private static final String PLATE = "STP 4521";
    private static final LocalDate TRIP_DAY = LocalDate.parse("2026-10-16");
    // Ese día el vehículo tiene dos Guías
    private static final LocalDate TWO_WAYBILLS_DAY = LocalDate.parse("2026-10-20");
    // Ese día hay una Guía sin vehículo asignado todavía
    private static final LocalDate UNASSIGNED_DAY = LocalDate.parse("2026-10-22");

    private static EntityManagerFactory factory;
    private static Long tripWaybill;

    @BeforeAll
    static void start() {
        POSTGIS.start();
        factory = new PersistenceConfiguration("waybill-it")
                .managedClass(Waybill.class)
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
                // Como en JPAPositionRepositoryIT: sin EL, Hibernate Validator no arranca
                .validationMode(ValidationMode.NONE)
                .createEntityManagerFactory();
        tripWaybill = factory.callInTransaction(em -> {
            Company company = new Company();
            company.setName("Transportes del Litoral S.A.");
            company.setRut("214567890012");
            em.persist(company);
            Industry industry = new Industry();
            industry.setName("Agropecuario");
            em.persist(industry);
            CargoType cargoType = new CargoType();
            cargoType.setName("Arroz a granel");
            em.persist(cargoType);
            Vehicle vehicle = vehicle(em, company, PLATE);
            vehicle(em, company, "STP 9999");

            Waybill trip = waybill(em, company, industry, cargoType, TRIP_DAY, vehicle);
            waybill(em, company, industry, cargoType, TWO_WAYBILLS_DAY, vehicle);
            waybill(em, company, industry, cargoType, TWO_WAYBILLS_DAY, vehicle);
            waybill(em, company, industry, cargoType, UNASSIGNED_DAY, null);
            return trip.getId();
        });
    }

    @AfterAll
    static void stop() {
        if (factory != null) {
            factory.close();
        }
        POSTGIS.stop();
    }

    // Por measuredAt y no por cuándo llega: un lote atrasado que llega días después igual se asocia
    @Test
    void positionOnTheTripDayGetsThatWaybill() {
        assertEquals(Optional.of(tripWaybill), find(PLATE, "2026-10-16T15:00:00Z"));
    }

    // 02:30 en UTC es todavía el día anterior en Uruguay (23:30)
    @Test
    void theDayIsTheUruguayanOne() {
        assertEquals(Optional.of(tripWaybill), find(PLATE, "2026-10-17T02:30:00Z"));
        assertEquals(Optional.empty(), find(PLATE, "2026-10-16T02:30:00Z"));
    }

    @Test
    void anotherDayHasNoWaybill() {
        assertEquals(Optional.empty(), find(PLATE, "2026-10-18T15:00:00Z"));
    }

    @Test
    void anotherVehicleHasNoWaybill() {
        assertEquals(Optional.empty(), find("STP 9999", "2026-10-16T15:00:00Z"));
    }

    @Test
    void twoWaybillsTheSameDayLeaveTheWaybillEmpty() {
        assertEquals(Optional.empty(), find(PLATE, TWO_WAYBILLS_DAY + "T15:00:00Z"));
    }

    @Test
    void aWaybillWithoutVehicleDoesNotCount() {
        assertEquals(Optional.empty(), find(PLATE, UNASSIGNED_DAY + "T15:00:00Z"));
    }

    private static Optional<Long> find(String licensePlate, String measuredAt) {
        return factory.callInTransaction(em -> finderWith(em).findWaybillAt(licensePlate, Instant.parse(measuredAt)));
    }

    // Como en JPAPositionRepositoryIT: sin contenedor, el EntityManager se pone a mano
    private static JPAWaybillFinder finderWith(EntityManager em) {
        try {
            JPAWaybillFinder finder = new JPAWaybillFinder();
            Field field = JPAWaybillFinder.class.getDeclaredField("em");
            field.setAccessible(true);
            field.set(finder, em);
            return finder;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Vehicle vehicle(EntityManager em, Company company, String licensePlate) {
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setLicensePlate(licensePlate);
        vehicle.setBrand("Scania");
        vehicle.setModel("R 450");
        vehicle.setTareWeightKg(15_000d);
        vehicle.setLoadCapacityKg(25_000d);
        em.persist(vehicle);
        return vehicle;
    }

    private static Waybill waybill(EntityManager em, Company company, Industry industry, CargoType cargoType,
                             LocalDate tripDate, Vehicle vehicle) {
        Waybill waybill = new Waybill();
        waybill.setCompany(company);
        waybill.setIndustry(industry);
        waybill.setCargoType(cargoType);
        waybill.setVolume(new BigDecimal("20.00"));
        waybill.setTripDate(tripDate);
        waybill.setOrigin("Montevideo");
        waybill.setDestination("Paysandú");
        waybill.setStatus(vehicle == null ? WaybillStatus.PENDING_ASSIGNMENT : WaybillStatus.ASSIGNED);
        waybill.setVehicle(vehicle);
        waybill.setCreatedBy("prueba");
        waybill.setCreatedAt(LocalDateTime.parse("2026-10-15T09:00:00"));
        em.persist(waybill);
        return waybill;
    }
}
