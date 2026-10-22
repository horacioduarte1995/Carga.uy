package uy.carga.integration.weighing;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Fallback;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;

import java.time.LocalDate;

/**
 * Lo que usa el central para pedir pesajes (AD-06). Le agrega al cliente un timeout, reintentos
 * con espera, un corte de circuito y una respuesta alternativa, con MicroProfile Fault Tolerance.
 *
 * Nunca lanza una excepción: si Balanzas no está disponible devuelve Unavailable, y quien lo
 * llama difiere la regla de exceso de carga y sigue con las demás (modo degradado de AD-06).
 *
 * Los valores se pueden ajustar sin recompilar con MicroProfile Config, por ejemplo
 * uy.carga.integration.weighing.WeighingGateway/lookup/Timeout/value=3000.
 */
@ApplicationScoped
public class WeighingGateway {

    @Inject
    private WeighingNodeClient client;

    // Cada intento tiene 2 s: el nodo responde en milisegundos, y un hilo no puede quedar
    // esperando a un sistema colgado.
    // Dos reintentos, con medio segundo de espera más o menos 200 ms, para que los pedidos no
    // salgan todos juntos. No se reintenta lo que el nodo rechaza (fallaría igual) ni con el
    // circuito abierto.
    // Si fallan la mitad o más de los últimos 4 intentos, se deja de llamar al nodo por 30 s.
    // Después se prueba de nuevo, y con 2 respuestas buenas seguidas se vuelve a lo normal. Un
    // rechazo no abre el circuito: el nodo está andando.
    @Timeout(2000)
    @Retry(maxRetries = 2, delay = 500, jitter = 200,
            abortOn = {WeighingRequestRejectedException.class, CircuitBreakerOpenException.class})
    @CircuitBreaker(requestVolumeThreshold = 4, failureRatio = 0.5, delay = 30000, successThreshold = 2,
            skipOn = WeighingRequestRejectedException.class)
    @Fallback(WeighingUnavailableFallback.class)
    public WeighingLookup lookup(String licensePlate, LocalDate date, Long tripId) {
        return new WeighingLookup.Found(client.fetch(licensePlate, date, tripId));
    }
}
