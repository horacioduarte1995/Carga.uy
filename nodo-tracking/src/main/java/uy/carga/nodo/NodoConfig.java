package uy.carga.nodo;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * Parámetros propios del nodo (D7). Los llena Quarkus: application.properties lee las variables
 * de entorno (POSITION_QUEUE, MAX_BATCH, FUTURE_TOLERANCE), y si una tiene un formato inválido
 * el nodo no arranca, en lugar de arrancar con un valor que nadie eligió.
 * Las credenciales y la URL del broker son de la extensión de Artemis (quarkus.artemis.*).
 */
@ConfigMapping(prefix = "nodo")
public interface NodoConfig {

    // Nombre de la cola en el broker standalone, sin el prefijo jms.queue. que agregaba WildFly
    @WithDefault("eventPositionQueue")
    String queue();

    // R1.5: 2 horas sin señal a un reporte por minuto
    @WithDefault("120")
    int maxBatch();

    // R2.4: ISO-8601, por ejemplo PT5M
    @WithDefault("PT5M")
    Duration futureTolerance();
}
