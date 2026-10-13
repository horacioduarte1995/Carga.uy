package uy.carga.nodo.http;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.smallrye.faulttolerance.api.CircuitBreakerMaintenance;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uy.carga.nodo.RecordingPublisher;
import uy.carga.nodo.domain.PositionEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Los casos de POST /positions contra el endpoint real. @QuarkusTest levanta la aplicación
 * entera una vez, en un puerto libre al azar, y la reusa en todas las pruebas.
 */
@QuarkusTest
class PositionsResourceTest {

    @Inject
    RecordingPublisher publisher;

    @Inject
    CircuitBreakerMaintenance breakers;

    // La aplicación es la misma para todas las pruebas: el publicador y el circuito se limpian
    @BeforeEach
    void reset() {
        publisher.reset();
        breakers.resetAll();
    }

    @Test
    void validBatchIsPublishedWithReceivedAt() {
        Instant before = Instant.now();
        Response response = post(array(position(uuid(), "SBA1234", -34.9, now()),
                position(uuid(), "SBA1234", -34.8, now())));

        assertEquals(202, response.statusCode());
        assertEquals(2, response.jsonPath().getInt("accepted"));
        assertEquals(0, response.jsonPath().getList("rejected").size());
        assertEquals(1, publisher.batches().size());
        for (PositionEvent published : publisher.batches().getFirst()) {
            assertNotNull(published.receivedAt());
            assertTrue(!published.receivedAt().isBefore(before));
        }
    }

    @Test
    void invalidPositionsAreRejectedWithTheirReasonAndNothingIsPublished() {
        String a = uuid();
        String b = uuid();
        Response response = post(array(position(a, "SBA1234", 95.0, now()),
                position(b, "", -34.9, now())));

        assertEquals(202, response.statusCode());
        assertEquals(0, response.jsonPath().getInt("accepted"));
        assertEquals("La latitud debe ser menor o igual a 90", reasonOf(response, a));
        assertEquals("La matrícula es obligatoria", reasonOf(response, b));
        assertEquals(0, publisher.batches().size());
    }

    @Test
    void mixedBatchPublishesOnlyTheValidOnes() {
        String ok = uuid();
        String bad = uuid();
        Response response = post(array(position(ok, "SBA1234", -34.9, now()),
                position(bad, "SBA1234", -91.0, now())));

        assertEquals(202, response.statusCode());
        assertEquals(1, response.jsonPath().getInt("accepted"));
        assertEquals(bad, response.jsonPath().getString("rejected[0].id"));
        assertEquals(List.of(ok), publisher.batches().getFirst().stream().map(PositionEvent::id).toList());
    }

    // Si se leyera el array de una vez, este campo haría fallar el lote entero con 400
    @Test
    void wronglyTypedFieldRejectsOnlyThatPosition() {
        String bad = uuid();
        String badType = """
                {"id":"%s","licensePlate":"SBA1234","measuredAt":"%s",
                 "coordinates":{"latitude":"abc","longitude":-56.16}}""".formatted(bad, now());
        Response response = post(array(position(uuid(), "SBA1234", -34.9, now()), badType));

        assertEquals(202, response.statusCode());
        assertEquals(1, response.jsonPath().getInt("accepted"));
        assertEquals("formato inválido en coordinates.latitude", reasonOf(response, bad));
    }

    @Test
    void measuredAtMoreThanFiveMinutesAheadIsRejected() {
        Instant now = Instant.now();
        String future = uuid();
        Response response = post(array(
                position(uuid(), "SBA1234", -34.9, now.plus(Duration.ofMinutes(4)).toString()),
                position(future, "SBA1234", -34.9, now.plus(Duration.ofMinutes(6)).toString())));

        assertEquals(202, response.statusCode());
        assertEquals(1, response.jsonPath().getInt("accepted"));
        assertEquals("measuredAt en el futuro", reasonOf(response, future));
    }

    // El central descarta los repetidos por id (R3): un id que no es UUID se rechaza acá
    @Test
    void idThatIsNotAUuidIsRejected() {
        Response response = post(array(position("p1", "SBA1234", -34.9, now()),
                position("x".repeat(300), "SBA1234", -34.9, now())));

        assertEquals(202, response.statusCode());
        assertEquals(0, response.jsonPath().getInt("accepted"));
        assertEquals("El id debe ser un UUID", reasonOf(response, "p1"));
        assertEquals("El id debe ser un UUID", reasonOf(response, "x".repeat(300)));
        assertEquals(0, publisher.batches().size());
    }

    // iOS genera los UUID en mayúsculas y Android en minúsculas
    @Test
    void uuidInUppercaseIsAccepted() {
        Response response = post(array(position(uuid().toUpperCase(), "SBA1234", -34.9, now())));

        assertEquals(202, response.statusCode());
        assertEquals(1, response.jsonPath().getInt("accepted"));
    }

    // La columna es varchar(255): con 256 el central fallaba al insertar y el lote ya tenía su 202
    @Test
    void licensePlateUpTo255IsAccepted() {
        String tooLong = uuid();
        Response response = post(array(position(uuid(), "x".repeat(255), -34.9, now()),
                position(tooLong, "x".repeat(256), -34.9, now())));

        assertEquals(202, response.statusCode());
        assertEquals(1, response.jsonPath().getInt("accepted"));
        assertEquals("La matrícula admite hasta 255 caracteres", reasonOf(response, tooLong));
    }

    @Test
    void batchOfExactly120IsAccepted() {
        Response response = post(batchOf(120));

        assertEquals(202, response.statusCode());
        assertEquals(120, response.jsonPath().getInt("accepted"));
    }

    @Test
    void batchOver120Is413AndNothingIsPublished() {
        Response response = post(batchOf(121));

        assertEquals(413, response.statusCode());
        assertEquals(0, publisher.batches().size());
    }

    @Test
    void malformedJsonIs400() {
        Response response = post("[{\"id\":");

        assertEquals(400, response.statusCode());
        assertEquals("JSON mal formado", response.jsonPath().getString("error"));
    }

    @Test
    void singleObjectInsteadOfArrayIs400() {
        assertEquals(400, post(position(uuid(), "SBA1234", -34.9, now())).statusCode());
    }

    // Jackson por defecto lee el primer valor y descarta lo que sigue
    @Test
    void anythingAfterTheArrayIs400AndNothingIsPublished() {
        String batch = array(position(uuid(), "SBA1234", -34.9, now()));

        assertEquals(400, post(batch + " not-json").statusCode());
        assertEquals(400, post(batch + " []").statusCode());
        assertEquals(0, publisher.batches().size());
    }

    @Test
    void emptyBodyIs400() {
        assertEquals(400, post("").statusCode());
    }

    @Test
    void whenItCannotPublishItAnswers503() {
        publisher.failing(true);

        Response response = post(array(position(uuid(), "SBA1234", -34.9, now())));

        assertEquals(503, response.statusCode());
        assertEquals(0, publisher.batches().size());
    }

    @Test
    void getIs405() {
        assertEquals(405, given().get("/positions").statusCode());
    }

    private static Response post(String body) {
        return given().contentType(ContentType.JSON).body(body).post("/positions");
    }

    private static String reasonOf(Response response, String id) {
        String reason = response.jsonPath().getString("rejected.find { it.id == '%s' }.reason".formatted(id));
        if (reason == null) {
            throw new AssertionError("no se rechazó " + id + ": " + response.asString());
        }
        return reason;
    }

    private static String uuid() {
        return UUID.randomUUID().toString();
    }

    private static String now() {
        return Instant.now().toString();
    }

    private static String position(String id, String licensePlate, double latitude, String measuredAt) {
        return """
                {"id":"%s","licensePlate":"%s","measuredAt":"%s",
                 "coordinates":{"latitude":%s,"longitude":-56.16}}""".formatted(id, licensePlate, measuredAt, latitude);
    }

    private static String array(String... positions) {
        return "[" + String.join(",", positions) + "]";
    }

    private static String batchOf(int size) {
        return IntStream.range(0, size)
                .mapToObj(i -> position(uuid(), "SBA1234", -34.9, now()))
                .collect(Collectors.joining(",", "[", "]"));
    }
}
