package uy.carga.integration.weighing;

import jakarta.enterprise.context.Dependent;
import org.eclipse.microprofile.faulttolerance.ExecutionContext;
import org.eclipse.microprofile.faulttolerance.FallbackHandler;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

/**
 * Respuesta alternativa de WeighingGateway cuando se agotaron los intentos: devuelve
 * Unavailable con el motivo y lo deja en el log.
 *
 * Un rechazo es un error del central (falta la clave o está mal) y va como error; lo demás es
 * Balanzas caído o lento y va como advertencia. @Dependent la hace un bean: Fault Tolerance la
 * pide a CDI.
 */
@Dependent
public class WeighingUnavailableFallback implements FallbackHandler<WeighingLookup> {

    private static final Logger LOG = Logger.getLogger(WeighingUnavailableFallback.class);

    private static final String[] MDC_KEYS = {"licensePlate", "date", "tripId", "reason"};

    @Override
    public WeighingLookup handle(ExecutionContext context) {
        Throwable failure = context.getFailure();
        String reason = reason(failure);
        Object[] parameters = context.getParameters();
        try {
            MDC.put("licensePlate", String.valueOf(parameters[0]));
            MDC.put("date", String.valueOf(parameters[1]));
            MDC.put("tripId", parameters[2] == null ? "" : String.valueOf(parameters[2]));
            MDC.put("reason", reason);
            if (failure instanceof WeighingRequestRejectedException) {
                LOG.error("weighings query rejected");
            } else {
                LOG.warn("weighings unavailable");
            }
        } finally {
            for (String key : MDC_KEYS) {
                MDC.remove(key);
            }
        }
        return new WeighingLookup.Unavailable(reason);
    }

    static String reason(Throwable failure) {
        if (failure instanceof CircuitBreakerOpenException) {
            return "circuito abierto: no se consulta al nodo por ahora";
        }
        if (failure instanceof TimeoutException) {
            return "el nodo no respondió a tiempo";
        }
        return failure.getMessage();
    }
}
