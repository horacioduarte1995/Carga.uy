package uy.carga.weighing.http;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Los casos de GET /api/v1/weighings contra el endpoint real, con los pesajes de prueba de
 * weighings.json. @QuarkusTest levanta la aplicación una vez y la reusa en todas las pruebas.
 */
@QuarkusTest
class WeighingsResourceTest {

    private static final String PATH = "/api/v1/weighings";
    private static final String KEY = "test-key";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Montevideo"));

    @Test
    void healthDoesNotNeedTheKey() {
        given().get("/health").then().statusCode(200);
    }

    @Test
    void withoutTheKeyIs401() {
        JsonPath body = given().queryParam("licensePlate", "STP 9999").queryParam("date", TODAY.toString())
                .get(PATH).then().statusCode(401).extract().jsonPath();

        assertEquals("falta la clave del central o no es válida", body.getString("error"));
    }

    @Test
    void withAWrongKeyIs401() {
        given().header("X-Api-Key", "otra-clave").queryParam("licensePlate", "STP 9999")
                .queryParam("date", TODAY.toString()).get(PATH).then().statusCode(401);
    }

    @Test
    void returnsTheWeighingsOfThatDay() {
        JsonPath body = withKey().queryParam("licensePlate", "STP 9999").queryParam("date", TODAY.toString())
                .get(PATH).then().statusCode(200).extract().jsonPath();

        assertEquals("STP 9999", body.getString("licensePlate"));
        assertEquals(TODAY.toString(), body.getString("date"));
        assertEquals(1, body.getList("weighings").size());
        assertEquals("2e6f8a0c-4d2b-4e9a-b1c3-5f7d9e0a2c4e", body.getString("weighings[0].id"));
        assertEquals("PEAJE-SANTA-LUCIA", body.getString("weighings[0].tollStation.id"));
        assertEquals("Peaje Santa Lucía", body.getString("weighings[0].tollStation.name"));
        assertEquals(46500.0, body.getDouble("weighings[0].grossWeightKg"));
    }

    @Test
    void weighingsComeOrderedByTime() {
        List<String> stations = withKey().queryParam("licensePlate", "STP 4521").queryParam("date", TODAY.toString())
                .get(PATH).then().statusCode(200).extract().jsonPath().getList("weighings.tollStation.name");

        assertEquals(List.of("Peaje Santa Lucía", "Peaje Mercedes"), stations);
    }

    @Test
    void aWeighingAt2330IsFromThatDayInUruguay() {
        // El de Pando es de ayer a las 23:30 en Uruguay, que en UTC ya es hoy: tiene que
        // aparecer ayer y no hoy
        List<String> yesterday = withKey().queryParam("licensePlate", "STP 4521")
                .queryParam("date", TODAY.minusDays(1).toString())
                .get(PATH).then().statusCode(200).extract().jsonPath().getList("weighings.tollStation.name");

        assertEquals(List.of("Peaje Pando"), yesterday);
    }

    @Test
    void thePlateIgnoresSpacesAndCase() {
        int found = withKey().queryParam("licensePlate", "stp9999").queryParam("date", TODAY.toString())
                .get(PATH).then().statusCode(200).extract().jsonPath().getList("weighings").size();

        assertEquals(1, found);
    }

    @Test
    void aDayWithoutWeighingsIsAnEmptyListAndNotA404() {
        List<Object> weighings = withKey().queryParam("licensePlate", "STP 9999")
                .queryParam("date", TODAY.minusDays(10).toString())
                .get(PATH).then().statusCode(200).extract().jsonPath().getList("weighings");

        assertTrue(weighings.isEmpty());
    }

    @Test
    void tripIdIsAccepted() {
        withKey().queryParam("licensePlate", "STP 9999").queryParam("date", TODAY.toString())
                .queryParam("tripId", "42").get(PATH).then().statusCode(200);
    }

    @Test
    void missingPlateIs400() {
        JsonPath body = withKey().queryParam("date", TODAY.toString())
                .get(PATH).then().statusCode(400).extract().jsonPath();

        assertEquals("falta licensePlate", body.getString("error"));
    }

    @Test
    void badDateIs400() {
        withKey().queryParam("licensePlate", "STP 9999").queryParam("date", "18/10/2026")
                .get(PATH).then().statusCode(400);
    }

    @Test
    void badTripIdIs400() {
        withKey().queryParam("licensePlate", "STP 9999").queryParam("date", TODAY.toString())
                .queryParam("tripId", "abc").get(PATH).then().statusCode(400);
    }

    private static RequestSpecification withKey() {
        return given().header("X-Api-Key", KEY);
    }
}
