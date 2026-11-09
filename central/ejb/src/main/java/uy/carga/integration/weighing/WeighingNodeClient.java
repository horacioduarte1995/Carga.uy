package uy.carga.integration.weighing;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbException;
import uy.carga.business.PeripheralNodeServiceLocal;
import uy.carga.business.detection.Fact;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Pide al nodo de balanzas los pesajes de un vehículo en una fecha
 * (contracts/weighing-node.openapi.yaml). Hace un solo intento y lanza una excepción si falla:
 * el timeout, los reintentos y el corte de circuito los agrega WeighingGateway, que es lo que
 * usa el resto del central.
 */
@ApplicationScoped
public class WeighingNodeClient {

    private static final String PATH = "/api/v1/weighings";

    // Rechazar la conexión es instantáneo; esto acota el caso de un host que no contesta
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(1);

    // Lo que devuelve el nodo. Públicos para que JSON-B los pueda armar
    public record WeighingListResponse(String licensePlate, LocalDate date, List<WeighingResponse> weighings) {
    }

    public record WeighingResponse(String id, TollStationResponse tollStation, Instant measuredAt, double grossWeightKg) {
    }

    public record TollStationResponse(String id, String name) {
    }

    private WeighingNodeSettings settings;
    private Jsonb jsonb;
    private HttpClient http;

    @Inject
    private PeripheralNodeServiceLocal nodes;

    // Para el proxy de CDI
    protected WeighingNodeClient() {
    }

    @Inject
    public WeighingNodeClient(WeighingNodeSettings settings, Jsonb jsonb) {
        this.settings = settings;
        this.jsonb = jsonb;
        this.http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    }

    // tripId puede ser null: el nodo no lo interpreta, solo lo deja en su log
    public List<Fact.Weighing> fetch(String licensePlate, LocalDate date, Long tripId) {
        WeighingNodeSettings current = currentSettings();
        if (!current.hasApiKey()) {
            throw new WeighingRequestRejectedException("falta WEIGHING_NODE_API_KEY");
        }
        HttpRequest request = HttpRequest.newBuilder(uri(current, licensePlate, date, tripId))
                .timeout(current.requestTimeout())
                .header("X-Api-Key", current.apiKey())
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            // El timeout de WeighingGateway interrumpe el hilo
            Thread.currentThread().interrupt();
            throw new WeighingNodeUnavailableException("consulta interrumpida", e);
        } catch (IOException e) {
            // Conexión rechazada, timeout del cliente HTTP o conexión cortada
            throw new WeighingNodeUnavailableException("sin respuesta del nodo: " + e, e);
        }

        int status = response.statusCode();
        if (status >= 500) {
            throw new WeighingNodeUnavailableException("el nodo respondió " + status);
        }
        if (status != 200) {
            throw new WeighingRequestRejectedException("el nodo rechazó la consulta con " + status + ": " + response.body());
        }
        try {
            WeighingListResponse body = jsonb.fromJson(response.body(), WeighingListResponse.class);
            return body.weighings().stream()
                    .map(weighing -> new Fact.Weighing(weighing.id(), licensePlate, weighing.measuredAt(),
                            weighing.tollStation().name(), weighing.grossWeightKg()))
                    .toList();
        } catch (JsonbException | NullPointerException e) {
            throw new WeighingNodeUnavailableException("respuesta del nodo ilegible", e);
        }
    }

    private WeighingNodeSettings currentSettings() {
        if (nodes != null) {
            WeighingNodeSettings configured = nodes.weighingSettings();
            if (configured != null) {
                return configured;
            }
        }
        return settings;
    }

    private URI uri(WeighingNodeSettings current, String licensePlate, LocalDate date, Long tripId) {
        String base = current.baseUrl().toString().replaceAll("/+$", "");
        String query = "licensePlate=" + encode(licensePlate) + "&date=" + date
                + (tripId == null ? "" : "&tripId=" + tripId);
        return URI.create(base + PATH + "?" + query);
    }

    // %20 y no +: "STP 9999" tiene que llegar con el espacio
    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
