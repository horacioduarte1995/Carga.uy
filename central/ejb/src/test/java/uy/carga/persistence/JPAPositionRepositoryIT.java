package uy.carga.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.ValidationMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import uy.carga.domain.Position;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R3.3: el repositorio contra PostgreSQL + PostGIS de verdad, con la imagen del compose levantada
 * por Testcontainers. Lo que se prueba es el SQL (el ON CONFLICT y la geografía), que un doble
 * no puede mostrar.
 *
 * Sin WildFly: el EntityManager lo arma la prueba con la API de JPA 3.2 y la transacción es
 * local, en lugar de la del MDB. La tabla la crea Hibernate a partir de la entidad, igual que en
 * el servidor (schema-generation "create").
 */
class JPAPositionRepositoryIT {

    private static final PostgreSQLContainer POSTGIS = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:18-3.6-alpine").asCompatibleSubstituteFor("postgres"));

    private static EntityManagerFactory factory;

    @BeforeAll
    static void start() {
        POSTGIS.start();
        factory = new PersistenceConfiguration("position-it")
                .managedClass(Position.class)
                .property(PersistenceConfiguration.JDBC_URL, POSTGIS.getJdbcUrl())
                .property(PersistenceConfiguration.JDBC_USER, POSTGIS.getUsername())
                .property(PersistenceConfiguration.JDBC_PASSWORD, POSTGIS.getPassword())
                .property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "create")
                // Hibernate Validator está en el classpath y sin EL no arranca; en
                // WildFly EL lo pone el servidor. Position no tiene restricciones que validar.
                .validationMode(ValidationMode.NONE)
                .createEntityManagerFactory();
    }

    @AfterAll
    static void stop() {
        if (factory != null) {
            factory.close();
        }
        POSTGIS.stop();
    }

    @BeforeEach
    void emptyTable() {
        factory.runInTransaction(em -> em.createNativeQuery("truncate position").executeUpdate());
    }

    @Test
    void sameIdTwiceLeavesOneRowAndKeepsTheFirst() {
        String id = UUID.randomUUID().toString();

        boolean first = factory.callInTransaction(em -> repositoryWith(em).save(position(id, -34.9, -56.16)));
        boolean second = factory.callInTransaction(em -> repositoryWith(em).save(position(id, -30.0, -57.0)));

        assertTrue(first);
        assertFalse(second);
        assertEquals(1L, count(id));
        // El reenvío no pisa la primera, y la latitud y la longitud quedan cada una en su lugar
        assertEquals(List.of(-34.9, -56.16), latitudeAndLongitude(id));
    }

    // Con varias instancias del MDB, el original y su reenvío se pueden procesar a la vez
    @Test
    void concurrentDuplicateWaitsForTheFirstAndIsDiscarded() throws Exception {
        String id = UUID.randomUUID().toString();
        EntityManager first = factory.createEntityManager();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            first.getTransaction().begin();
            assertTrue(repositoryWith(first).save(position(id, -34.9, -56.16)));

            Future<Boolean> second = executor.submit(() ->
                    factory.callInTransaction(em -> repositoryWith(em).save(position(id, -34.9, -56.16))));
            // PostgreSQL frena el segundo insert hasta que la primera transacción termine
            assertThrows(TimeoutException.class, () -> second.get(1, TimeUnit.SECONDS));
            first.getTransaction().commit();

            assertFalse(second.get(10, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
            first.close();
        }
        assertEquals(1L, count(id));
    }

    // Si el MDB que guardó primero falla y hace rollback, el reenvío no se puede perder
    @Test
    void concurrentDuplicateIsSavedIfTheFirstRollsBack() throws Exception {
        String id = UUID.randomUUID().toString();
        EntityManager first = factory.createEntityManager();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            first.getTransaction().begin();
            assertTrue(repositoryWith(first).save(position(id, -34.9, -56.16)));

            Future<Boolean> second = executor.submit(() ->
                    factory.callInTransaction(em -> repositoryWith(em).save(position(id, -34.9, -56.16))));
            assertThrows(TimeoutException.class, () -> second.get(1, TimeUnit.SECONDS));
            first.getTransaction().rollback();

            assertTrue(second.get(10, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
            first.close();
        }
        assertEquals(1L, count(id));
    }

    // En el servidor el EntityManager lo inyecta el contenedor (@PersistenceContext); acá no hay
    // contenedor, así que se pone a mano en el campo
    private static JPAPositionRepository repositoryWith(EntityManager em) {
        try {
            JPAPositionRepository repository = new JPAPositionRepository();
            Field field = JPAPositionRepository.class.getDeclaredField("em");
            field.setAccessible(true);
            field.set(repository, em);
            return repository;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Position position(String id, double latitude, double longitude) {
        return Position.builder()
                .id(id)
                .licensePlate("SBA1234")
                .measuredAt(Instant.parse("2026-10-14T12:00:00Z"))
                // JTS: (x, y) = (longitud, latitud)
                .location(new GeometryFactory(new PrecisionModel(), 4326)
                        .createPoint(new Coordinate(longitude, latitude)))
                .build();
    }

    private static long count(String id) {
        return factory.callInTransaction(em -> ((Number) em
                .createNativeQuery("select count(*) from position where id = :id")
                .setParameter("id", id)
                .getSingleResult()).longValue());
    }

    private static List<Double> latitudeAndLongitude(String id) {
        Object[] row = factory.callInTransaction(em -> (Object[]) em
                .createNativeQuery("select ST_Y(location::geometry), ST_X(location::geometry) from position where id = :id")
                .setParameter("id", id)
                .getSingleResult());
        return List.of(((Number) row[0]).doubleValue(), ((Number) row[1]).doubleValue());
    }
}
