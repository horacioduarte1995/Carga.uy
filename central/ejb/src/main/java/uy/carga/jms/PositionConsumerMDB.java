package uy.carga.jms;

import io.micrometer.core.instrument.MeterRegistry;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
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
import uy.carga.business.InspectionServiceLocal;
import uy.carga.domain.Position;
import uy.carga.domain.PositionEvent;
import uy.carga.persistence.WaybillFinder;
import uy.carga.persistence.PositionRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

@MessageDriven(activationConfig = {
        @ActivationConfigProperty(propertyName = "destinationLookup", propertyValue = "java:/jms/queue/eventPositionQueue"),
        @ActivationConfigProperty(propertyName = "destinationType", propertyValue = "jakarta.jms.Queue")
})
public class PositionConsumerMDB implements MessageListener {

    private static final Logger LOG = Logger.getLogger(PositionConsumerMDB.class);

    // Campos que el log en JSON muestra como datos y no dentro del texto (T7)
    private static final String[] MDC_KEYS = {"eventId", "licensePlate", "waybillId", "duplicated", "waitQueueMs", "arrivalDelayMs", "traceId"};

    // El nodo manda el contexto de la traza como propiedades del mensaje: OpenTelemetry no define
    // cómo viaja en JMS, así que es una convención entre los dos (D3)
    private static final TextMapGetter<Message> PROPERTIES = new TextMapGetter<>() {
        @Override
        public Iterable<String> keys(Message message) {
            try {
                return Collections.list((java.util.Enumeration<String>) message.getPropertyNames());
            } catch (JMSException e) {
                return Collections.emptyList();
            }
        }

        @Override
        public String get(Message message, String key) {
            try {
                return message == null ? null : message.getStringProperty(key);
            } catch (JMSException e) {
                return null;
            }
        }
    };

    @Inject
    private Jsonb jsonb;

    @Inject
    private PositionRepository positionRepository;

    @Inject
    private WaybillFinder waybillFinder;

    // Motor de fiscalización (CUC-02)
    @Inject
    private InspectionServiceLocal inspection;

    // Los tres los ponen los subsistemas de WildFly (micrometer y opentelemetry) por CDI
    @Inject
    private MeterRegistry metrics;

    @Inject
    private Tracer tracer;

    @Inject
    private OpenTelemetry openTelemetry;

    @Override
    public void onMessage(Message message) {
        long start = System.nanoTime();
        // Continúa la traza del lote que empezó en el nodo (letra §4.4.9)
        Span span = tracer.spanBuilder("eventPositionQueue process")
                .setSpanKind(SpanKind.CONSUMER)
                .setParent(openTelemetry.getPropagators().getTextMapPropagator()
                        .extract(Context.current(), message, PROPERTIES))
                .startSpan();
        try (Scope ignored = span.makeCurrent()) {
            if (span.getSpanContext().isValid()) {
                MDC.put("traceId", span.getSpanContext().getTraceId());
            }
            String contentMessage = ((TextMessage) message).getText();
            PositionEvent positionEvent = jsonb.fromJson(contentMessage, PositionEvent.class);
            // Identificador de correlación (letra §4.4.7): todo lo que loguee este hilo mientras
            // procesa el mensaje, incluso un error de Hibernate, sale con el id del evento
            MDC.put("eventId", positionEvent.id());
            MDC.put("licensePlate", positionEvent.licensePlate());
            // Por measuredAt y no por la hora de llegada: un lote atrasado puede llegar cuando
            // el viaje ya terminó (R4.1). Sin Guía, la posición se guarda igual (R4.2)
            Long waybillId = waybillFinder.findWaybillAt(positionEvent.licensePlate(), positionEvent.measuredAt())
                    .orElse(null);
            if (waybillId != null) {
                MDC.put("waybillId", waybillId);
            }
            Position position = Position.builder()
                    .id(positionEvent.id())
                    .measuredAt(positionEvent.measuredAt())
                    .licensePlate(positionEvent.licensePlate())
                    .waybillId(waybillId)
                    .location(new GeometryFactory(new PrecisionModel(), 4326)
                            .createPoint(new Coordinate(positionEvent.coordinates().longitude(),
                                    positionEvent.coordinates().latitude()))).build();

            boolean isExists = !positionRepository.save(position);
            MDC.put("duplicated", isExists);
            // Eventos procesados (letra §4.4.8), separando los duplicados que se descartaron
            metrics.counter("positions.processed", "duplicated", String.valueOf(isExists)).increment();

            // Fiscalización automática (CUC-02), solo con las posiciones nuevas: un reenvío no se
            // evalúa dos veces (CUC-06, A1). Es asincrónica: el MDB sigue sin esperar
            if (!isExists) {
                inspection.positionApplied(positionEvent);
            }

            // receivedAt lo pone el nodo; sin él (por ejemplo, probando con curl) no se pueden
            // calcular los tiempos, pero el evento igual tiene que quedar en el log
            if (positionEvent.receivedAt() == null) {
                LOG.info("position processed");
                return;
            }

            // El tiempo de espera en la queue te lo da processedAt - receivedAt
            long waitQueueMs = ChronoUnit.MILLIS.between(positionEvent.receivedAt(), Instant.now());

            //Demora de llegada receivedAt - measuredAt
            long arrivalDelayMs = ChronoUnit.MILLIS.between(positionEvent.measuredAt(), positionEvent.receivedAt());

            MDC.put("waitQueueMs", waitQueueMs);
            MDC.put("arrivalDelayMs", arrivalDelayMs);
            metrics.timer("positions.queue.wait").record(waitQueueMs, TimeUnit.MILLISECONDS);
            LOG.info("position processed");

        } catch (JMSException | RuntimeException e) {
            // Errores por tipo (letra §4.4.8). El contenedor deshace la transacción y el broker
            // reentrega el mensaje, así que cada intento fallido cuenta
            metrics.counter("positions.errors", "type", e.getClass().getSimpleName()).increment();
            span.recordException(e);
            span.setStatus(StatusCode.ERROR);
            throw e instanceof RuntimeException runtime ? runtime : new RuntimeException(e);
        } finally {
            // Latencia de procesamiento (letra §4.4.8), sin contar la espera en la cola
            metrics.timer("positions.processing").record(System.nanoTime() - start, TimeUnit.NANOSECONDS);
            span.end();
            for (String key : MDC_KEYS) {
                MDC.remove(key);
            }
        }
    }
}
