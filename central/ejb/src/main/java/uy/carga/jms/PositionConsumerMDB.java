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

@MessageDriven(activationConfig = {
        @ActivationConfigProperty(propertyName = "destinationLookup", propertyValue = "java:jboss/exported/jms/queue/eventPositionQueue"),
        @ActivationConfigProperty(propertyName = "destinationType", propertyValue = "jakarta.jms.Queue")
})
public class PositionConsumerMDB implements MessageListener {

    private static final Logger LOG = Logger.getLogger(PositionConsumerMDB.class);

    @Inject
    private Jsonb jsonb;

    @Inject
    private PositionRepository positionRepository;

    @Override
    public void onMessage(Message message) {
        try {
            String contentMessage = ((TextMessage) message).getText();
            PositionEvent positionEvent = jsonb.fromJson(contentMessage, PositionEvent.class);
            Position position = Position.builder()
                    .id(positionEvent.id())
                    .measuredAt(positionEvent.measuredAt())
                    .licensePlate(positionEvent.licensePlate())
                    .location(new GeometryFactory(new PrecisionModel(), 4326)
                            .createPoint(new Coordinate(positionEvent.coordinates().longitude(),
                                    positionEvent.coordinates().latitude()))).build();

            boolean isExists = !positionRepository.save(position);

            // receivedAt lo pone el nodo; sin él (por ejemplo, probando con curl) no se pueden
            // calcular los tiempos, pero el evento igual tiene que quedar en el log
            if (positionEvent.receivedAt() == null) {
                LOG.infof("event=%s licensePlate=%s duplicated=%b",
                        positionEvent.id(),
                        positionEvent.licensePlate(),
                        isExists);
                return;
            }

            // El tiempo de espera en la queue te lo da processedAt - receivedAt
            long waitQueueMs = ChronoUnit.MILLIS.between(positionEvent.receivedAt(), Instant.now());

            //Demora de llegada receivedAt - measuredAt
            long arrivalDelayMs = ChronoUnit.MILLIS.between(positionEvent.measuredAt(), positionEvent.receivedAt());

            LOG.infof("event=%s licensePlate=%s duplicated=%b wait_queue_ms=%d arrival_delay_ms=%d",
                    positionEvent.id(),
                    positionEvent.licensePlate(),
                    isExists,
                    waitQueueMs,
                    arrivalDelayMs);

        } catch (JMSException e) {
            throw new RuntimeException(e);
        }
    }
}
