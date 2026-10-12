package uy.carga.nodo.jms;

import io.quarkus.logging.Log;
import io.quarkus.runtime.StartupEvent;
import io.smallrye.faulttolerance.api.CircuitBreakerMaintenance;
import io.smallrye.faulttolerance.api.CircuitBreakerName;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import uy.carga.nodo.domain.PositionEvent;

import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Deja de intentar contra el broker cuando falla seguido (R1.7, D6; patrón Circuit Breaker):
 * con el circuito abierto el lote se rechaza en el acto con CircuitBreakerOpenException, en
 * lugar de que cada request espere su timeout. El corte lo pone SmallRye Fault Tolerance a
 * partir de la anotación, que es MicroProfile Fault Tolerance, lo mismo que AD-06 usa en el
 * central.
 *
 * La ventana y el mínimo de llamadas son el mismo número (requestVolumeThreshold), porque la
 * ventana tiene que llenarse antes de decidir. Se abre cuando falla la mitad o más de los últimos
 * 5 lotes: recién arrancado, a la quinta falla; si venía de 2 éxitos, a la tercera (medido el
 * 12/10 con el broker detenido).
 */
@ApplicationScoped
public class CircuitBreakerPublisher {

    static final String CIRCUIT = "broker";

    private final PositionPublisher delegate;

    public CircuitBreakerPublisher(PositionPublisher delegate) {
        this.delegate = delegate;
    }

    // Se abre si fallan la mitad de los últimos 5 lotes. A los 10 s deja pasar 2 de prueba,
    // y si los dos salen bien se cierra.
    @CircuitBreaker(requestVolumeThreshold = 5, failureRatio = 0.5,
            delay = 10, delayUnit = ChronoUnit.SECONDS, successThreshold = 2)
    @CircuitBreakerName(CIRCUIT)
    public void publish(List<PositionEvent> positions) throws PublishException {
        delegate.publish(positions);
    }

    void logStateChanges(@Observes StartupEvent event, CircuitBreakerMaintenance maintenance) {
        maintenance.onStateChange(CIRCUIT, state -> Log.warnf("circuit=%s", state));
    }
}
