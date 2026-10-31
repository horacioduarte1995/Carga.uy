package uy.carga.integration.pdi;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

import java.net.URI;
import java.time.Duration;

/** Si la PDI no está, el central arranca igual (AD-06). */
@ApplicationScoped
public class PdiSettingsProducer {

    private static final String DEFAULT_URL = "http://pdi:8080/dnic";
    /** Menor que el timeout de 2 s del gateway, para que el intento falle y se pueda reintentar. */
    private static final Duration REQUEST_TIMEOUT = Duration.ofMillis(1500);

    @Produces
    public PdiSettings fromEnvironment() {
        String url = System.getenv().getOrDefault("PDI_URL", DEFAULT_URL);
        return new PdiSettings(URI.create(url), REQUEST_TIMEOUT);
    }
}
