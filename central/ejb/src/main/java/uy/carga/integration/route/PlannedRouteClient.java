package uy.carga.integration.route;

import jakarta.ejb.Lock;
import jakarta.ejb.LockType;
import jakarta.ejb.Singleton;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonException;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.PrecisionModel;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ruta por carretera entre dos puntos, con GraphHopper. El modelo propio descarta las vías cuyo
 * {@code maxweight} de OpenStreetMap es menor que el peso del vehículo más la carga. El peso de
 * OSM está en toneladas.
 *
 * Si GraphHopper no responde, no hay ruta: quien llama guarda la Guía igual (RNF-03).
 * El lock es de lectura: varias rutas pueden calcularse a la vez y ninguna espera el tope de 5 s.
 */
@Singleton
@Lock(LockType.READ)
public class PlannedRouteClient {

    static final String URL_ENV = "GRAPHHOPPER_URL";
    static final String DEFAULT_URL = "http://graphhopper:8989";

    private static final Logger LOG = Logger.getLogger(PlannedRouteClient.class.getName());
    private static final GeometryFactory GEOMETRY = new GeometryFactory(new PrecisionModel(), 4326);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public Optional<LineString> route(double originLat, double originLon, double destinationLat, double destinationLon,
                                      double weightKg) {
        String body = requestBody(originLon, originLat, destinationLon, destinationLat, weightKg);
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/route"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOG.warning("GraphHopper respondió " + response.statusCode());
                return Optional.empty();
            }
            return line(parseCoordinates(response.body()));
        } catch (IOException e) {
            LOG.log(Level.WARNING, "GraphHopper no respondió", e);
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    /** Toneladas con punto decimal, que es lo que compara el custom model. */
    static String tonnes(double weightKg) {
        return String.format(Locale.ROOT, "%.3f", weightKg / 1000d);
    }

    static String requestBody(double originLon, double originLat, double destinationLon, double destinationLat,
                              double weightKg) {
        String tonnes = tonnes(weightKg);
        return """
                {"points":[[%s,%s],[%s,%s]],"profile":"car","ch.disable":true,"points_encoded":false,\
                "custom_model":{"priority":[{"if":"max_weight < %s","multiply_by":"0"}]}}\
                """.formatted(
                num(originLon), num(originLat), num(destinationLon), num(destinationLat), tonnes);
    }

    /**
     * Pares [longitud, latitud] de la ruta: {@code paths[0].points.coordinates}. Se lee como JSON y
     * no buscando pares en el texto: después de las coordenadas vienen otras listas de dos números
     * (los intervalos de las indicaciones, los puntos de partida y llegada) que se colaban como
     * puntos de la ruta y la hacían dar la vuelta al mundo.
     */
    static List<double[]> parseCoordinates(String body) {
        if (body == null || body.isBlank()) {
            return List.of();
        }
        try (JsonReader reader = Json.createReader(new StringReader(body))) {
            JsonArray paths = reader.readObject().getJsonArray("paths");
            if (paths == null || paths.isEmpty()) {
                return List.of();
            }
            JsonObject points = paths.getJsonObject(0).getJsonObject("points");
            JsonArray coordinates = points == null ? null : points.getJsonArray("coordinates");
            if (coordinates == null) {
                return List.of();
            }
            List<double[]> result = new ArrayList<>();
            for (JsonValue value : coordinates) {
                // Con elevación, cada punto trae un tercer número: se ignora
                JsonArray pair = value.asJsonArray();
                result.add(new double[] {pair.getJsonNumber(0).doubleValue(), pair.getJsonNumber(1).doubleValue()});
            }
            return result;
        } catch (JsonException | ClassCastException | IndexOutOfBoundsException e) {
            LOG.log(Level.WARNING, "GraphHopper devolvió una ruta que no se pudo leer", e);
            return List.of();
        }
    }

    private static Optional<LineString> line(List<double[]> points) {
        if (points.size() < 2) {
            return Optional.empty();
        }
        Coordinate[] coordinates = new Coordinate[points.size()];
        for (int i = 0; i < points.size(); i++) {
            coordinates[i] = new Coordinate(points.get(i)[0], points.get(i)[1]);
        }
        return Optional.of(GEOMETRY.createLineString(coordinates));
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.6f", value);
    }

    private static String baseUrl() {
        String value = System.getenv(URL_ENV);
        if (value == null || value.isBlank()) {
            return DEFAULT_URL;
        }
        String url = value.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }
}
