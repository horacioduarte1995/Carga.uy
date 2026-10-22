package uy.carga.integration.weighing;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import uy.carga.business.detection.Fact;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El cliente solo, sin Fault Tolerance: cómo arma el pedido, cómo lee la respuesta y qué
 * excepción lanza en cada falla. Los reintentos y el circuito se prueban en WeighingGatewayTest.
 */
class WeighingNodeClientTest {

    private static final LocalDate DAY = LocalDate.of(2026, 10, 19);

    private final WeighingNodeStub node = WeighingNodeStub.start();
    private final Jsonb jsonb = JsonbBuilder.create();

    @AfterEach
    void stop() throws Exception {
        node.close();
        jsonb.close();
    }

    @Test
    void readsTheWeighingsAndSendsTheKeyAndTheParameters() {
        List<Fact.Weighing> weighings = client(node.url(), "test-key", Duration.ofSeconds(5)).fetch("STP 9999", DAY, 42L);

        assertEquals(List.of(new Fact.Weighing("2e6f8a0c-4d2b-4e9a-b1c3-5f7d9e0a2c4e", "STP 9999",
                Instant.parse("2026-10-19T12:30:00Z"), "Peaje Santa Lucía", 46500)), weighings);
        assertEquals("/api/v1/weighings", node.lastPath());
        assertEquals("licensePlate=STP%209999&date=2026-10-19&tripId=42", node.lastQuery());
        assertEquals("test-key", node.lastApiKey());
    }

    @Test
    void withoutTripTheParameterIsNotSent() {
        client(node.url(), "test-key", Duration.ofSeconds(5)).fetch("STP 9999", DAY, null);

        assertEquals("licensePlate=STP%209999&date=2026-10-19", node.lastQuery());
    }

    @Test
    void aTrailingSlashInTheUrlIsIgnored() {
        client(URI.create(node.url() + "/"), "test-key", Duration.ofSeconds(5)).fetch("STP 9999", DAY, null);

        assertEquals("/api/v1/weighings", node.lastPath());
    }

    @Test
    void aDayWithoutWeighingsIsAnEmptyList() {
        node.answer(200, WeighingNodeStub.NO_WEIGHINGS);

        assertTrue(client(node.url(), "test-key", Duration.ofSeconds(5)).fetch("STP 9999", DAY, null).isEmpty());
    }

    @Test
    void serverErrorsMeanUnavailable() {
        for (int status : new int[]{500, 503}) {
            node.answer(status, "{\"error\":\"el sistema de balanzas no está disponible\"}");

            WeighingNodeUnavailableException e = assertThrows(WeighingNodeUnavailableException.class,
                    () -> client(node.url(), "test-key", Duration.ofSeconds(5)).fetch("STP 9999", DAY, null));
            assertEquals("el nodo respondió " + status, e.getMessage());
        }
    }

    @Test
    void clientErrorsMeanRejected() {
        for (int status : new int[]{400, 401}) {
            node.answer(status, "{\"error\":\"falta la clave del central o no es válida\"}");

            WeighingRequestRejectedException e = assertThrows(WeighingRequestRejectedException.class,
                    () -> client(node.url(), "test-key", Duration.ofSeconds(5)).fetch("STP 9999", DAY, null));
            assertTrue(e.getMessage().contains(String.valueOf(status)), e.getMessage());
        }
    }

    @Test
    void aStoppedNodeMeansUnavailable() {
        URI url = node.url();
        node.close();

        assertThrows(WeighingNodeUnavailableException.class,
                () -> client(url, "test-key", Duration.ofSeconds(5)).fetch("STP 9999", DAY, null));
    }

    @Test
    void aSlowNodeMeansUnavailable() {
        node.delay(Duration.ofSeconds(3));

        long start = System.nanoTime();
        assertThrows(WeighingNodeUnavailableException.class,
                () -> client(node.url(), "test-key", Duration.ofMillis(200)).fetch("STP 9999", DAY, null));
        assertTrue(Duration.ofNanos(System.nanoTime() - start).compareTo(Duration.ofSeconds(2)) < 0);
    }

    @Test
    void anUnreadableAnswerMeansUnavailable() {
        for (String body : new String[]{"<html>error</html>", "{\"licensePlate\":\"STP 9999\"}"}) {
            node.answer(200, body);

            assertThrows(WeighingNodeUnavailableException.class,
                    () -> client(node.url(), "test-key", Duration.ofSeconds(5)).fetch("STP 9999", DAY, null));
        }
    }

    @Test
    void withoutTheKeyItIsRejectedWithoutCallingTheNode() {
        assertThrows(WeighingRequestRejectedException.class,
                () -> client(node.url(), null, Duration.ofSeconds(5)).fetch("STP 9999", DAY, null));
        assertEquals(0, node.requests());
    }

    private WeighingNodeClient client(URI url, String apiKey, Duration requestTimeout) {
        return new WeighingNodeClient(new WeighingNodeSettings(url, apiKey, requestTimeout), jsonb);
    }
}
