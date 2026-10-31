package uy.carga.integration.pdi;

import com.sun.net.httpserver.HttpServer;
import io.smallrye.config.inject.ConfigExtension;
import io.smallrye.faulttolerance.FaultToleranceExtension;
import jakarta.inject.Inject;
import org.jboss.weld.junit.MockBean;
import org.jboss.weld.junit5.EnableWeld;
import org.jboss.weld.junit5.WeldInitiator;
import org.jboss.weld.junit5.WeldSetup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La PDI caída no corta al central: timeout, reintentos y respuesta alternativa (AD-06). */
@EnableWeld
class PdiGatewayTest {

    private static final String ADULT = """
            <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
              <soap:Body>
                <obtPersonaPorDocResponse xmlns="http://ws.dnic.gub.uy/">
                  <persona>
                    <nroDocumento>11111111</nroDocumento>
                    <nombre1>Ana</nombre1><nombre2>María</nombre2>
                    <apellido1>López</apellido1><apellido2>García</apellido2>
                    <fechaNacimiento>1985-03-15</fechaNacimiento>
                    <codError>0</codError>
                  </persona>
                </obtPersonaPorDocResponse>
              </soap:Body>
            </soap:Envelope>
            """;

    private static final String MISSING = """
            <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
              <soap:Body><obtPersonaPorDocResponse xmlns="http://ws.dnic.gub.uy/">
                <persona><nroDocumento>33333333</nroDocumento><codError>1</codError></persona>
              </obtPersonaPorDocResponse></soap:Body>
            </soap:Envelope>
            """;

    private final Stub pdi = Stub.start();

    @WeldSetup
    WeldInitiator weld = WeldInitiator.from(WeldInitiator.createWeld()
                    .addExtension(new FaultToleranceExtension())
                    .addExtension(new ConfigExtension())
                    .addBeanClasses(PdiGateway.class, PdiClient.class, PdiUnavailableFallback.class))
            .addBeans(MockBean.of(new PdiSettings(pdi.url(), Duration.ofSeconds(10)), PdiSettings.class))
            .build();

    @Inject
    PdiGateway gateway;

    @AfterEach
    void stop() {
        pdi.close();
    }

    @Test
    void whenThePdiAnswersItReturnsThePerson() {
        assertInstanceOf(PdiLookup.Found.class, gateway.lookup("11111111"));
        assertEquals(1, pdi.requests());
    }

    @Test
    void aMissingCedulaIsNotRetried() {
        pdi.answer(200, MISSING);

        assertInstanceOf(PdiLookup.NotFound.class, gateway.lookup("33333333"));
        assertEquals(1, pdi.requests());
    }

    @Test
    void anUnavailablePdiIsRetriedAndThenDegrades() {
        pdi.answer(503, "");

        PdiLookup.Unavailable unavailable = assertInstanceOf(PdiLookup.Unavailable.class, gateway.lookup("11111111"));

        assertEquals("la PDI respondió 503", unavailable.reason());
        assertEquals(3, pdi.requests());
    }

    @Test
    void aHungPdiIsCutByTheTimeout() {
        pdi.delay(Duration.ofSeconds(5));

        long start = System.nanoTime();
        PdiLookup.Unavailable unavailable = assertInstanceOf(PdiLookup.Unavailable.class, gateway.lookup("11111111"));
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertEquals("la PDI no respondió a tiempo", unavailable.reason());
        assertEquals(3, pdi.requests());
        assertTrue(elapsed.compareTo(Duration.ofSeconds(3)) < 0, elapsed.toString());
    }

    private static final class Stub implements AutoCloseable {
        private final HttpServer server;
        private final ExecutorService executor;
        private final AtomicInteger requests = new AtomicInteger();
        private volatile int status = 200;
        private volatile String body = ADULT;
        private volatile Duration delay = Duration.ZERO;

        private Stub(HttpServer server, ExecutorService executor) {
            this.server = server;
            this.executor = executor;
        }

        static Stub start() {
            try {
                HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                ExecutorService executor = Executors.newCachedThreadPool();
                server.setExecutor(executor);
                Stub stub = new Stub(server, executor);
                server.createContext("/", exchange -> {
                    stub.requests.incrementAndGet();
                    try {
                        Thread.sleep(stub.delay.toMillis());
                    } catch (InterruptedException e) {
                        exchange.close();
                        return;
                    }
                    byte[] bytes = stub.body.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "text/xml");
                    exchange.sendResponseHeaders(stub.status, bytes.length);
                    try (OutputStream out = exchange.getResponseBody()) {
                        out.write(bytes);
                    }
                });
                server.start();
                return stub;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        void answer(int status, String body) {
            this.status = status;
            this.body = body;
        }

        void delay(Duration delay) {
            this.delay = delay;
        }

        URI url() {
            return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/dnic");
        }

        int requests() {
            return requests.get();
        }

        @Override
        public void close() {
            server.stop(0);
            executor.shutdownNow();
        }
    }
}
