package uy.carga.business;

import io.micrometer.core.instrument.MeterRegistry;

import java.util.concurrent.TimeUnit;

/**
 * El mismo patrón que las posiciones (letra §4.4.8): un contador de procesados, un timer de
 * latencia y un contador de errores. Sin registro (las pruebas de unidad) no hace nada.
 * Los nombres quedan {@code evento.processed}, {@code evento.processing} y {@code evento.errors}.
 */
public final class EventMetrics {

    private EventMetrics() {
    }

    public static void processed(MeterRegistry registry, String event, String result) {
        if (registry == null) {
            return;
        }
        registry.counter(event + ".processed", "result", result).increment();
    }

    public static void error(MeterRegistry registry, String event, String type) {
        if (registry == null) {
            return;
        }
        registry.counter(event + ".errors", "type", type).increment();
    }

    public static void processing(MeterRegistry registry, String event, long startNanos) {
        if (registry == null) {
            return;
        }
        registry.timer(event + ".processing").record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
    }
}
