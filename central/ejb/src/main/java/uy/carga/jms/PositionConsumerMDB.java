package uy.carga.jms;

import jakarta.ejb.ActivationConfigProperty;
import jakarta.ejb.MessageDriven;
import jakarta.inject.Inject;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageListener;
import jakarta.jms.TextMessage;
import jakarta.json.bind.Jsonb;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import uy.carga.domain.Position;
import uy.carga.domain.PositionEvent;
import uy.carga.persistence.PositionRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

@MessageDriven(activationConfig = {
        @ActivationConfigProperty(propertyName = "destinationLookup", propertyValue = "java:/jms/queue/eventPositionQueue"),
        @ActivationConfigProperty(propertyName = "destinationType", propertyValue = "jakarta.jms.Queue")
})
public class PositionConsumerMDB implements MessageListener {

    private static final Logger LOG = Logger.getLogger(PositionConsumerMDB.class);

    // Campos que el log en JSON muestra como datos y no dentro del texto (T7)
    private static final String[] MDC_KEYS = {"eventId", "licensePlate", "duplicated", "waitQueueMs", "arrivalDelayMs"};

    @Inject
    private Jsonb jsonb;

    @Inject
    private PositionRepository positionRepository;

    @Override
    public void onMessage(Message message) {
        try {
            String contentMessage = ((TextMessage) message).getText();
            PositionEvent positionEvent = jsonb.fromJson(contentMessage, PositionEvent.class);
            // Identificador de correlación (letra §4.4.7): todo lo que loguee este hilo mientras
            // procesa el mensaje, incluso un error de Hibernate, sale con el id del evento
            MDC.put("eventId", positionEvent.id());
            MDC.put("licensePlate", positionEvent.licensePlate());
            Position position = Position.builder()
                    .id(positionEvent.id())
                    .measuredAt(positionEvent.measuredAt())
                    .licensePlate(positionEvent.licensePlate())
                    .location(new GeometryFactory(new PrecisionModel(), 4326)
                            .createPoint(new Coordinate(positionEvent.coordinates().longitude(),
                                    positionEvent.coordinates().latitude()))).build();

            boolean isExists = !positionRepository.save(position);
            MDC.put("duplicated", isExists);

            // receivedAt lo pone el nodo; sin él (por ejemplo, probando con curl) no se pueden
            // calcular los tiempos, pero el evento igual tiene que quedar en el log
            if (positionEvent.receivedAt() == null) {
                LOG.info("posición procesada");
                return;
            }

            // El tiempo de espera en la queue te lo da processedAt - receivedAt
            long waitQueueMs = ChronoUnit.MILLIS.between(positionEvent.receivedAt(), Instant.now());

            //Demora de llegada receivedAt - measuredAt
            long arrivalDelayMs = ChronoUnit.MILLIS.between(positionEvent.measuredAt(), positionEvent.receivedAt());

            MDC.put("waitQueueMs", waitQueueMs);
            MDC.put("arrivalDelayMs", arrivalDelayMs);
            LOG.info("posición procesada");

        } catch (JMSException e) {
            throw new RuntimeException(e);
        } finally {
            // WildFly reusa el hilo para el próximo mensaje: sin esto arrancaría con este id
            for (String key : MDC_KEYS) {
                MDC.remove(key);
            }
        }
    }
}
