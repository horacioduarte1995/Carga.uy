package uy.carga.nodo.jms;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapPropagator;
import io.opentelemetry.context.propagation.TextMapSetter;
import io.quarkus.logging.Log;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSException;
import jakarta.jms.MessageProducer;
import jakarta.jms.Session;
import jakarta.jms.TextMessage;
import uy.carga.nodo.NodoConfig;
import uy.carga.nodo.domain.PositionEvent;

import java.util.List;

/**
 * Publica en el broker. La ConnectionFactory la arma la extensión quarkus-artemis-jms con
 * quarkus.artemis.url, username y password; acá solo se inyecta.
 *
 * Una sola Connection para todo el nodo (la especificación JMS permite usarla
 * desde varios hilos y una Session no), una sesión por lote, la conexión se abre con el primer
 * lote para que el nodo arranque aunque el broker no esté, y se descarta cuando falla. Lo que
 * muestran los ejemplos de la extensión, un JMSContext por envío, abriría una conexión TCP
 * por lote.
 */
@ApplicationScoped
public class ArtemisPublisher implements PositionPublisher {

    // El central continúa la traza con estas propiedades del mensaje: OpenTelemetry no define cómo
    // viaja el contexto en JMS, así que es una convención entre los dos (D3). Si una no se puede
    // poner, el lote igual se publica: la traza nunca puede frenar una posición.
    // quarkus-artemis-jms 3.15.0 también propaga el contexto y agrega un tramo por mensaje (medido
    // el 14/10), pero no lo documenta: esto no depende de eso.
    private static final TextMapSetter<TextMessage> PROPERTIES = (message, key, value) -> {
        try {
            message.setStringProperty(key, value);
        } catch (JMSException e) {
            Log.debugf("no se pudo propagar %s: %s", key, e.getMessage());
        }
    };

    private final ConnectionFactory factory;
    private final ObjectMapper json;
    private final String queueName;
    private final Tracer tracer;
    private final TextMapPropagator propagator;

    private Connection connection;

    public ArtemisPublisher(ConnectionFactory factory, ObjectMapper json, NodoConfig config, OpenTelemetry openTelemetry) {
        this.factory = factory;
        this.json = json;
        this.queueName = config.queue();
        this.tracer = openTelemetry.getTracer("uy.carga.nodo");
        this.propagator = openTelemetry.getPropagators().getTextMapPropagator();
    }

    @Override
    public void publish(List<PositionEvent> positions) throws PublishException {
        // Un tramo por lote, hijo del request HTTP que trazó Quarkus (letra §4.4.9)
        Span span = tracer.spanBuilder(queueName + " publish")
                .setSpanKind(SpanKind.PRODUCER)
                .setAttribute("messaging.destination.name", queueName)
                .setAttribute("messaging.batch.message_count", positions.size())
                .startSpan();
        Connection used = null;
        try (Scope ignored = span.makeCurrent()) {
            used = connection();
            // Sesión transaccional: si algo falla antes del commit, el broker descarta todo el lote
            try (Session session = used.createSession(Session.SESSION_TRANSACTED);
                 MessageProducer producer = session.createProducer(session.createQueue(queueName))) {
                for (PositionEvent position : positions) {
                    TextMessage message = session.createTextMessage(json.writeValueAsString(position));
                    propagator.inject(Context.current(), message, PROPERTIES);
                    producer.send(message);
                }
                session.commit();
            }
        } catch (JMSException e) {
            failed(span, e);
            // La que usó este lote: mientras fallaba, otro lote pudo haberla reemplazado ya
            if (used != null) {
                discard(used);
            }
            throw new PublishException("no se pudo publicar en " + queueName, e);
        } catch (JsonProcessingException e) {
            failed(span, e);
            throw new PublishException("no se pudo serializar la posición", e);
        } finally {
            span.end();
        }
    }

    private static void failed(Span span, Exception e) {
        span.recordException(e);
        span.setStatus(StatusCode.ERROR);
    }

    private synchronized Connection connection() throws JMSException {
        if (connection == null) {
            // Sin usuario ni clave: la extensión ya se los pasó a la factory
            Connection created = factory.createConnection();
            try {
                // El aviso llega por otro hilo y puede llegar tarde, con otra conexión ya en uso
                created.setExceptionListener(e -> {
                    Log.warn("se cayó la conexión con el broker", e);
                    discard(created);
                });
            } catch (JMSException | RuntimeException e) {
                // Todavía no está guardada: si no se cierra acá, no la cierra nadie
                closeQuietly(created);
                throw e;
            }
            connection = created;
        }
        return connection;
    }

    // Solo la deja de usar si sigue siendo la actual; cerrarla de nuevo no hace nada (JMS)
    private synchronized void discard(Connection failed) {
        if (connection == failed) {
            connection = null;
        }
        closeQuietly(failed);
    }

    private  void closeQuietly(Connection connection) {
        try {
            connection.close();
        } catch (JMSException ignored) {}
    }

    @PreDestroy
    synchronized void close() {
        if (connection != null) {
            discard(connection);
        }
    }
}
