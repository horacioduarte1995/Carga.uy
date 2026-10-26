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
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;
import uy.carga.persistence.DetectionFinder.ActiveTrip;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lo que el motor de fiscalización le pregunta a la base (CUC-02), contra PostgreSQL de verdad,
 * como JPAWaybillFinderIT: las consultas con funciones de texto solo se prueban así.
 */
class JPADetectionFinderIT {

    private static final PostgreSQLContainer POSTGIS = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:18-3.6-alpine").asCompatibleSubstituteFor("postgres"));

    private static final LocalDate TRIP_DAY = LocalDate.parse("2026-10-16");

    private static EntityManagerFactory factory;
    private static Long assigned;
    private static Long inProgress;

    @BeforeAll
    static void start() {
        POSTGIS.start();
        factory = new PersistenceConfiguration("detection-it")
                .managedClass(Waybill.class)
                .managedClass(Vehicle.class)
                .managedClass(Driver.class)
                .managedClass(Company.class)
                .managedClass(Industry.class)
                .managedClass(CargoType.class)
                .property(PersistenceConfiguration.JDBC_URL, POSTGIS.getJdbcUrl())
                .property(PersistenceConfiguration.JDBC_USER, POSTGIS.getUsername())
                .property(PersistenceConfiguration.JDBC_PASSWORD, POSTGIS.getPassword())
                .property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "create")
                // Como en JPAPositionRepositoryIT: sin EL, Hibernate Validator no arranca
                .validationMode(ValidationMode.NONE)
                .createEntityManagerFactory();
        factory.runInTransaction(em -> {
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
            Vehicle withSpace = vehicle(em, company, "STP 4521");
            // Escrita a mano en el ABM, sin espacio y en minúsculas
            Vehicle handTyped = vehicle(em, company, "sba1234");
            Vehicle idle = vehicle(em, company, "STP 9999");

            assigned = waybill(em, company, industry, cargoType, withSpace, WaybillStatus.ASSIGNED).getId();
            inProgress = waybill(em, company, industry, cargoType, handTyped, WaybillStatus.IN_PROGRESS).getId();
            waybill(em, company, industry, cargoType, null, WaybillStatus.PENDING_ASSIGNMENT);
            waybill(em, company, industry, cargoType, idle, WaybillStatus.PENDING_ASSIGNMENT);
        });
    }

    @AfterAll
    static void stop() {
        if (factory != null) {
            factory.close();
        }
        POSTGIS.stop();
    }

    @Test
    void theVehicleIsFoundWithTheSamePlate() {
        assertEquals(Optional.of("STP 4521"), plateOfVehicle("STP 4521"));
    }

    @Test
    void thePlateIsComparedWithoutSpacesHyphensOrCase() {
        assertEquals(Optional.of("STP 4521"), plateOfVehicle("stp4521"));
        assertEquals(Optional.of("STP 4521"), plateOfVehicle("STP-4521"));
        assertEquals(Optional.of("sba1234"), plateOfVehicle("SBA 1234"));
    }

    @Test
    void anUnknownPlateHasNoVehicle() {
        assertEquals(Optional.empty(), plateOfVehicle("STP 0000"));
    }

    @Test
    void theWaybillIsFoundWithAnotherWayOfWritingThePlate() {
        assertTrue(hasWaybillOn("SBA-1234", TRIP_DAY));
        assertFalse(hasWaybillOn("SBA-1234", TRIP_DAY.plusDays(1)));
    }

    // Solo las asignadas y en curso, con la matrícula como está registrada, que es la que se le
    // manda a Balanzas
    @Test
    void theActiveTripsOfTheDayAreTheAssignedAndInProgressOnes() {
        assertEquals(List.of(new ActiveTrip(assigned, "STP 4521"), new ActiveTrip(inProgress, "sba1234")),
                inTransaction(finder -> finder.activeTripsOn(TRIP_DAY)));
    }

    @Test
    void anotherDayHasNoActiveTrips() {
        assertEquals(List.of(), inTransaction(finder -> finder.activeTripsOn(TRIP_DAY.plusDays(1))));
    }

    private static Optional<String> plateOfVehicle(String licensePlate) {
        return inTransaction(finder -> finder.findVehicle(licensePlate).map(Vehicle::getLicensePlate));
    }

    private static boolean hasWaybillOn(String licensePlate, LocalDate day) {
        return inTransaction(finder -> finder.hasWaybillOn(licensePlate, day));
    }

    private static <T> T inTransaction(java.util.function.Function<JPADetectionFinder, T> query) {
        return factory.callInTransaction(em -> query.apply(finderWith(em)));
    }

    // Como en JPAWaybillFinderIT: sin contenedor, el EntityManager se pone a mano
    private static JPADetectionFinder finderWith(EntityManager em) {
        try {
            JPADetectionFinder finder = new JPADetectionFinder();
            Field field = JPADetectionFinder.class.getDeclaredField("em");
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
                                   Vehicle vehicle, WaybillStatus status) {
        Waybill waybill = new Waybill();
        waybill.setCompany(company);
        waybill.setIndustry(industry);
        waybill.setCargoType(cargoType);
        waybill.setVolume(new BigDecimal("20.00"));
        waybill.setTripDate(TRIP_DAY);
        waybill.setOrigin("Montevideo");
        waybill.setDestination("Paysandú");
        waybill.setStatus(status);
        waybill.setVehicle(vehicle);
        waybill.setCreatedBy("prueba");
        waybill.setCreatedAt(LocalDateTime.parse("2026-10-15T09:00:00"));
        em.persist(waybill);
        return waybill;
    }
}
