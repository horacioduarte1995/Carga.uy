package uy.carga.integration.weighing;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

import java.net.URI;
import java.time.Duration;

/**
 * Lee la configuración del nodo de balanzas de las variables de entorno, como el resto del
 * central. Si falta la clave, el central arranca igual: las consultas devuelven "no disponible"
 * y el error queda en el log. La indisponibilidad de Balanzas no puede dejar abajo al central
 * (AD-06).
 */
@ApplicationScoped
public class WeighingNodeSettingsProducer {

    // Nombre del servicio en el compose; fuera del compose se cambia con WEIGHING_NODE_URL
    private static final String DEFAULT_URL = "http://weighing-node:8080";

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(35);

    @Produces
    public WeighingNodeSettings fromEnvironment() {
        String url = System.getenv().getOrDefault("WEIGHING_NODE_URL", DEFAULT_URL);
        return new WeighingNodeSettings(URI.create(url), System.getenv("WEIGHING_NODE_API_KEY"), REQUEST_TIMEOUT);
    }
}
