package uy.carga.node.jms;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.faulttolerance.api.CircuitBreakerMaintenance;
import io.smallrye.faulttolerance.api.CircuitBreakerState;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uy.carga.node.RecordingPublisher;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * El corte no se arma a mano en la prueba: hay que pasar por el bean, porque SmallRye Fault
 * Tolerance actúa como interceptor de CDI.
 */
@QuarkusTest
class CircuitBreakerPublisherTest {

    @Inject
    CircuitBreakerPublisher publisher;

    @Inject
    RecordingPublisher broker;

    @Inject
    CircuitBreakerMaintenance breakers;

    @BeforeEach
    void reset() {
        broker.reset();
        breakers.resetAll();
    }

    @Test
    void afterRepeatedFailuresItStopsCallingTheBroker() {
        broker.failing(true);

        // Las 5 primeras fallan con PublishException; con el circuito abierto, las otras 3
        // con CircuitBreakerOpenException sin llegar al publicador
        for (int i = 0; i < 8; i++) {
            assertThrows(Exception.class, () -> publisher.publish(List.of()));
        }

        assertEquals(5, broker.calls());
        assertEquals(CircuitBreakerState.OPEN, breakers.currentState(CircuitBreakerPublisher.CIRCUIT));
    }
}
