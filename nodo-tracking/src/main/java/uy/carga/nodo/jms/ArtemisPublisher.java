package uy.carga.nodo.jms;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.logging.Log;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSException;
import jakarta.jms.MessageProducer;
import jakarta.jms.Session;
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

    private final ConnectionFactory factory;
    private final ObjectMapper json;
    private final String queueName;

    private Connection connection;

    public ArtemisPublisher(ConnectionFactory factory, ObjectMapper json, NodoConfig config) {
        this.factory = factory;
        this.json = json;
        this.queueName = config.queue();
    }

    @Override
    public void publish(List<PositionEvent> positions) throws PublishException {
        Connection used = null;
        try {
            used = connection();
            // Sesión transaccional: si algo falla antes del commit, el broker descarta todo el lote
            try (Session session = used.createSession(Session.SESSION_TRANSACTED);
                 MessageProducer producer = session.createProducer(session.createQueue(queueName))) {
                for (PositionEvent position : positions) {
                    producer.send(session.createTextMessage(json.writeValueAsString(position)));
                }
                session.commit();
            }
        } catch (JMSException e) {
            // La que usó este lote: mientras fallaba, otro lote pudo haberla reemplazado ya
            if (used != null) {
                discard(used);
            }
            throw new PublishException("no se pudo publicar en " + queueName, e);
        } catch (JsonProcessingException e) {
            throw new PublishException("no se pudo serializar la posición", e);
        }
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
