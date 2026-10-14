package uy.carga.jms;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.Timeout;
import jakarta.ejb.TimerConfig;
import jakarta.ejb.TimerService;
import jakarta.inject.Inject;
import jakarta.json.bind.Jsonb;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

/**
 * Tamaño de la cola de posiciones (letra §4.4.8): cuántas esperan en el broker a que el MDB las
 * procese. Ese número lo tiene el broker, y Artemis no lo exporta solo (trae únicamente los plugins
 * de métricas Logging y Simple), así que se le pregunta cada tanto por Jolokia, la API de
 * administración que usa su consola web, y se publica junto con las demás métricas.
 *
 * Usa el usuario del broker que el central ya tiene. Si en T13 se separan los usuarios por
 * componente, el del central va a necesitar permiso de lectura de la administración.
 *
 * Cada cuánto pregunta el central y cuánto espera la respuesta del broker se configuran con
 * QUEUE_SIZE_POLL_INTERVAL_SECONDS (15 por defecto) y QUEUE_SIZE_POLL_TIMEOUT_SECONDS (5).
 */
@Singleton
@Startup
public class QueueSizeMetric {

    private static final Logger LOG = Logger.getLogger(QueueSizeMetric.class);

    private static final String QUEUE = "eventPositionQueue";

    // broker=* porque el nombre del broker lo pone la imagen de Artemis ("0.0.0.0")
    private static final String READ_MESSAGE_COUNT = """
            {"type":"read","attribute":"MessageCount","mbean":"org.apache.activemq.artemis:broker=*,\
            component=addresses,address=\\"%1$s\\",subcomponent=queues,routing-type=\\"anycast\\",queue=\\"%1$s\\""}"""
            .formatted(QUEUE);

    @Inject
    private MeterRegistry metrics;

    @Inject
    private Jsonb jsonb;

    // Un timer armado al arrancar y no @Schedule: los valores de una anotación quedan fijos al compilar
    @Resource
    private TimerService timers;

    private HttpClient http;
    private HttpRequest request;

    // NaN mientras no se pudo leer: un número viejo haría creer que la cola está quieta
    private volatile double size = Double.NaN;
    private boolean failing;

    @PostConstruct
    void start() {
        Duration interval = seconds("QUEUE_SIZE_POLL_INTERVAL_SECONDS", 15);
        // Con 2 s, en un pico de carga se perdió una lectura, justo cuando más importa (medido el 14/10)
        Duration timeout = seconds("QUEUE_SIZE_POLL_TIMEOUT_SECONDS", 5);
        if (timeout.compareTo(interval) >= 0) {
            // Si no, una consulta podría seguir esperando cuando ya toca la siguiente
            throw new IllegalStateException(
                    "QUEUE_SIZE_POLL_TIMEOUT_SECONDS tiene que ser menor que QUEUE_SIZE_POLL_INTERVAL_SECONDS");
        }
        String credentials = System.getenv("BROKER_USER") + ":" + System.getenv("BROKER_PASSWORD");
        http = HttpClient.newBuilder().connectTimeout(timeout).build();
        request = HttpRequest.newBuilder(URI.create(env("BROKER_JOLOKIA_URL", "http://broker:8161/console/jolokia/")))
                .timeout(timeout)
                .header("Authorization", "Basic " + Base64.getEncoder()
                        .encodeToString(credentials.getBytes(StandardCharsets.UTF_8)))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(READ_MESSAGE_COUNT))
                .build();
        Gauge.builder("positions.queue.size", this, metric -> metric.size)
                .description("Posiciones esperando en " + QUEUE)
                .register(metrics);
        // Sin persistir: un timer de métricas no tiene que sobrevivir a un reinicio
        timers.createIntervalTimer(0, interval.toMillis(), new TimerConfig(null, false));
    }

    @Timeout
    void refresh() {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            size = messageCount(response.body());
            if (failing) {
                LOG.info("se volvió a leer el tamaño de la cola");
                failing = false;
            }
        } catch (IOException | RuntimeException e) {
            size = Double.NaN;
            // Una sola vez por caída, no cada 15 s: la caída del broker ya se ve en el nodo y el MDB
            if (!failing) {
                LOG.warnf("no se pudo leer el tamaño de la cola: %s", e.getMessage());
                failing = true;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Jolokia responde {"value": {"<nombre del MBean>": {"MessageCount": n}}, "status": 200}
    @SuppressWarnings("unchecked")
    private double messageCount(String body) {
        Map<String, Object> response = jsonb.fromJson(body, Map.class);
        if (!(response.get("value") instanceof Map<?, ?> queues) || queues.isEmpty()) {
            throw new IllegalStateException("el broker no devolvió la cola " + QUEUE + ": " + response.get("error"));
        }
        Map<String, Object> queue = (Map<String, Object>) queues.values().iterator().next();
        return ((Number) queue.get("MessageCount")).doubleValue();
    }

    // Un valor inválido no deja arrancar, en lugar de seguir con uno que nadie eligió (como el nodo)
    private static Duration seconds(String name, long defaultSeconds) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return Duration.ofSeconds(defaultSeconds);
        }
        try {
            long parsed = Long.parseLong(value.trim());
            if (parsed > 0) {
                return Duration.ofSeconds(parsed);
            }
        } catch (NumberFormatException e) {
            // cae al error de abajo
        }
        throw new IllegalStateException(name + " tiene que ser una cantidad de segundos mayor que 0, no '" + value + "'");
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
