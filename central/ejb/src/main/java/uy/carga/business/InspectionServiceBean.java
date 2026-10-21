package uy.carga.business;

import jakarta.ejb.Asynchronous;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;
import uy.carga.business.detection.PositionInspector;
import uy.carga.domain.PositionEvent;

/**
 * Entrada del motor de fiscalización para las posiciones (SAD, Fig. 7 y secuencia del CUC-02).
 * Es asincrónica (letra, Fiscalización Automática a): el MDB delega y sigue, así la detección no
 * frena la recepción, y si la detección falla la posición ya quedó guardada en la transacción
 * del MDB.
 */
@Stateless
public class InspectionServiceBean implements InspectionServiceLocal {

    private static final Logger LOG = Logger.getLogger(InspectionServiceBean.class);

    private static final String[] MDC_KEYS = {"eventId", "licensePlate"};

    @Inject
    private PositionInspector inspector;

    @Asynchronous
    @Override
    public void positionApplied(PositionEvent event) {
        // El MDC no pasa de un hilo a otro: se vuelve a poner para que el log tenga el evento
        try {
            MDC.put("eventId", event.id());
            MDC.put("licensePlate", event.licensePlate());
            inspector.inspect(event);
        } catch (RuntimeException e) {
            // Nadie espera el resultado: si no se loguea acá, el error no queda asociado al evento
            LOG.error("position inspection failed", e);
        } finally {
            for (String key : MDC_KEYS) {
                MDC.remove(key);
            }
        }
    }
}
