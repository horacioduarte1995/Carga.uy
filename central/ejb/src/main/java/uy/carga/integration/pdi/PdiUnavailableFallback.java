package uy.carga.integration.pdi;

import jakarta.enterprise.context.Dependent;
import org.eclipse.microprofile.faulttolerance.ExecutionContext;
import org.eclipse.microprofile.faulttolerance.FallbackHandler;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;

import java.util.logging.Logger;

/** Si la PDI no está, el login sigue y los datos quedan para después (AD-06). */
@Dependent
public class PdiUnavailableFallback implements FallbackHandler<PdiLookup> {

    private static final Logger LOG = Logger.getLogger(PdiUnavailableFallback.class.getName());

    @Override
    public PdiLookup handle(ExecutionContext context) {
        String reason = reason(context.getFailure());
        LOG.warning("PDI no disponible: " + reason);
        return new PdiLookup.Unavailable(reason);
    }

    static String reason(Throwable failure) {
        if (failure instanceof CircuitBreakerOpenException) {
            return "circuito abierto: no se consulta a la PDI por ahora";
        }
        if (failure instanceof TimeoutException) {
            return "la PDI no respondió a tiempo";
        }
        return failure == null || failure.getMessage() == null ? "la PDI no respondió" : failure.getMessage();
    }
}
