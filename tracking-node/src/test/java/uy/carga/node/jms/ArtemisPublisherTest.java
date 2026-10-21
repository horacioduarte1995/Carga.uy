package uy.carga.node.jms;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.opentelemetry.api.OpenTelemetry;
import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.ExceptionListener;
import jakarta.jms.JMSException;
import jakarta.jms.MessageProducer;
import jakarta.jms.Session;
import org.junit.jupiter.api.Test;
import uy.carga.node.NodeConfig;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El manejo de la conexión, con conexiones falsas en lugar de Artemis: así cada prueba elige en
 * qué momento falla cada cosa. No prueba el cliente real; la caída y la vuelta del broker se
 * prueban en el compose.
 */
class ArtemisPublisherTest {

    @Test
    void reusesTheConnectionAndClosesItOnShutdown() throws Exception {
        FakeConnection c1 = new FakeConnection();
        ArtemisPublisher publisher = publisher(c1);

        publisher.publish(List.of());
        publisher.publish(List.of());
        publisher.close();

        assertEquals(1, c1.closes.get());
    }

    // El aviso de caída llega por otro hilo y puede llegar tarde, con otra conexión ya en uso
    @Test
    void lateFailureNoticeDoesNotCloseTheReplacement() throws Exception {
        FakeConnection c1 = new FakeConnection();
        FakeConnection c2 = new FakeConnection();
        ArtemisPublisher publisher = publisher(c1, c2);
        publisher.publish(List.of());

        c1.failSessions = true;
        assertThrows(PublishException.class, () -> publisher.publish(List.of()));
        publisher.publish(List.of());
        c1.listener.onException(new JMSException("aviso tardío"));

        assertEquals(0, c2.closes.get());
        publisher.publish(List.of());
    }

    // Dos lotes usan C1 a la vez; uno ya la descartó y se creó C2 cuando el otro falla
    @Test
    void batchThatFailsLateDoesNotCloseTheReplacement() throws Exception {
        FakeConnection c1 = new FakeConnection();
        FakeConnection c2 = new FakeConnection();
        ArtemisPublisher publisher = publisher(c1, c2);
        publisher.publish(List.of());

        c1.sessionEntered = new CountDownLatch(1);
        c1.sessionRelease = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> slowBatch = executor.submit(
                    () -> assertThrows(PublishException.class, () -> publisher.publish(List.of())));
            assertTrue(c1.sessionEntered.await(5, TimeUnit.SECONDS));

            c1.listener.onException(new JMSException("se cayó"));
            publisher.publish(List.of());
            c1.sessionRelease.countDown();
            slowBatch.get(5, TimeUnit.SECONDS);

            assertEquals(0, c2.closes.get());
        } finally {
            c1.sessionRelease.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void connectionIsClosedIfTheFailureNoticeCannotBeRegistered() throws Exception {
        FakeConnection c1 = new FakeConnection();
        FakeConnection c2 = new FakeConnection();
        c1.listenerFails = true;
        ArtemisPublisher publisher = publisher(c1, c2);

        assertThrows(PublishException.class, () -> publisher.publish(List.of()));

        assertEquals(1, c1.closes.get());
        publisher.publish(List.of());
    }

    // Cada createConnection entrega la siguiente de la lista; si pide una de más, la prueba falla
    private static ArtemisPublisher publisher(FakeConnection... connections) {
        List<FakeConnection> pending = new ArrayList<>(List.of(connections));
        ConnectionFactory factory = fake(ConnectionFactory.class,
                (proxy, method, args) -> pending.removeFirst().connection);
        return new ArtemisPublisher(factory, new ObjectMapper(), new NodeConfig() {
            public String queue() { return "eventPositionQueue"; }
            public int maxBatch() { return 120; }
            public Duration futureTolerance() { return Duration.ofMinutes(5); }
        }, OpenTelemetry.noop());
    }

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static final class FakeConnection {
        final AtomicInteger closes = new AtomicInteger();
        volatile ExceptionListener listener;
        volatile boolean listenerFails;
        volatile boolean failSessions;
        // Con estos dos, createSession se queda esperando y después falla
        volatile CountDownLatch sessionEntered;
        volatile CountDownLatch sessionRelease;

        private final MessageProducer producer = fake(MessageProducer.class, (proxy, method, args) -> null);
        private final Session session = fake(Session.class,
                (proxy, method, args) -> method.getName().equals("createProducer") ? producer : null);

        final Connection connection = fake(Connection.class, (proxy, method, args) -> switch (method.getName()) {
            case "setExceptionListener" -> {
                if (listenerFails) {
                    throw new JMSException("could not register the listener");
                }
                listener = (ExceptionListener) args[0];
                yield null;
            }
            case "createSession" -> {
                if (sessionEntered != null) {
                    sessionEntered.countDown();
                    sessionRelease.await(5, TimeUnit.SECONDS);
                    throw new JMSException("dropped halfway through the batch");
                }
                if (failSessions) {
                    throw new JMSException("conexión rota");
                }
                yield session;
            }
            case "close" -> {
                closes.incrementAndGet();
                yield null;
            }
            default -> null;
        });
    }
}
