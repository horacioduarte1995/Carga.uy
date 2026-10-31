package uy.carga.integration.pdi;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Fallback;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;

/**
 * Consulta a la DNIC a través de la PDI (AD-06). Timeout, dos reintentos y corte de circuito.
 * Nunca lanza: si la plataforma no está, devuelve Unavailable y el login sigue.
 */
@ApplicationScoped
public class PdiGateway {

    @Inject
    private PdiClient client;

    @Timeout(2000)
    @Retry(maxRetries = 2, delay = 500, jitter = 200, abortOn = CircuitBreakerOpenException.class)
    @CircuitBreaker(requestVolumeThreshold = 4, failureRatio = 0.5, delay = 30000, successThreshold = 2)
    @Fallback(PdiUnavailableFallback.class)
    public PdiLookup lookup(String nationalId) {
        return client.fetch(nationalId);
    }
}
