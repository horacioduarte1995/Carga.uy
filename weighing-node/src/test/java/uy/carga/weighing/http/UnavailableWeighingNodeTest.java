package uy.carga.weighing.http;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Con SIMULATE_UNAVAILABLE el nodo responde 503, para probar el escenario de Balanzas
 * indisponible que pide la letra. El perfil levanta otra instancia de la aplicación con la
 * falla prendida.
 */
@QuarkusTest
@TestProfile(UnavailableWeighingNodeTest.Unavailable.class)
class UnavailableWeighingNodeTest {

    public static class Unavailable implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("weighing.unavailable", "true");
        }
    }

    @Test
    void weighingsAre503() {
        String error = given().header("X-Api-Key", "test-key")
                .queryParam("licensePlate", "STP 9999")
                .queryParam("date", LocalDate.now(ZoneId.of("America/Montevideo")).toString())
                .get("/api/v1/weighings").then().statusCode(503).extract().jsonPath().getString("error");

        assertEquals("el sistema de balanzas no está disponible", error);
    }

    @Test
    void theNodeItselfIsStillHealthy() {
        given().get("/health").then().statusCode(200);
    }
}
