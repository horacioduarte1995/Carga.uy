package uy.carga.weighing;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * Parámetros del nodo. Los llena Quarkus desde application.properties, que lee las variables de
 * entorno; si una tiene un formato inválido, el nodo no arranca.
 */
@ConfigMapping(prefix = "weighing")
public interface WeighingConfig {

    // Clave que tiene que mandar el central en X-Api-Key
    String apiKey();

    // Simula que el sistema de balanzas está caído: responde 503
    @WithDefault("false")
    boolean unavailable();

    // Simula un sistema lento, para probar el timeout del central. ISO-8601, por ejemplo PT3S
    @WithDefault("PT0S")
    Duration responseDelay();
}
