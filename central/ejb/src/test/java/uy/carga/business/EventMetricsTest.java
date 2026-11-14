package uy.carga.business;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EventMetricsTest {

    @Test
    void countsProcessedErrorsAndProcessingTime() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        EventMetrics.processed(registry, "weighings", "found");
        EventMetrics.processed(registry, "weighings", "unavailable");
        EventMetrics.error(registry, "weighings", "unavailable");
        EventMetrics.processing(registry, "weighings", System.nanoTime());

        assertEquals(1.0, registry.get("weighings.processed").tag("result", "found").counter().count());
        assertEquals(1.0, registry.get("weighings.processed").tag("result", "unavailable").counter().count());
        assertEquals(1.0, registry.get("weighings.errors").tag("type", "unavailable").counter().count());
        assertEquals(1, registry.get("weighings.processing").timer().count());
    }

    @Test
    void withoutARegistryItDoesNothing() {
        EventMetrics.processed(null, "trip_events", "applied");
        EventMetrics.error(null, "trip_events", "RuntimeException");
        EventMetrics.processing(null, "trip_events", System.nanoTime());
    }
}
