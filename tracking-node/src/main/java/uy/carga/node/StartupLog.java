package uy.carga.node;

import io.quarkus.logging.Log;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.event.Observes;

import java.time.Duration;
import java.time.Instant;

/**
 * Cuánto tardó el nodo en estar listo desde que arrancó el proceso: es lo que pesa en el
 * arranque en frío de Knative. El "started in" que imprime Quarkus no cuenta lo que tarda el
 * proceso en llegar al main.
 *
 * No lleva anotación de scope: en Quarkus una clase con un método observador ya es un bean
 * (@Dependent), y el observador se dispara al arrancar.
 */
class StartupLog {

    void onStart(@Observes StartupEvent event, NodeConfig config) {
        // ProcessHandle en vez de RuntimeMXBean para no cargar java.management solo por esto
        Instant start = ProcessHandle.current().info().startInstant().orElseThrow();
        Log.infof("tracking-node started, %d ms after the process started; queue=%s maxBatch=%d futureTolerance=%s",
                Duration.between(start, Instant.now()).toMillis(), config.queue(), config.maxBatch(), config.futureTolerance());
    }
}
