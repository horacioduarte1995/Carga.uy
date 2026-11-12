package uy.carga.integration.weighing;

import io.smallrye.config.inject.ConfigExtension;
import io.smallrye.faulttolerance.FaultToleranceExtension;
import jakarta.inject.Inject;
import org.jboss.weld.junit.MockBean;
import org.jboss.weld.junit5.EnableWeld;
import org.jboss.weld.junit5.WeldInitiator;
import org.jboss.weld.junit5.WeldSetup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.business.PeripheralNodeServiceLocal;
import uy.carga.business.dto.PeripheralNodeView;
import uy.carga.config.GeneralConfig;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Escenario de prueba "Sistema de Balanzas indisponible" (letra, RNF de comunicación 5 y 6;
 * AD-06): el timeout, los reintentos, el corte de circuito y el modo degradado, con la misma
 * implementación de Fault Tolerance que WildFly 41 sobre un contenedor CDI de pruebas.
 *
 * Los intentos y los umbrales son los de WeighingGateway; los tiempos, más cortos para que la
 * prueba no tarde (src/test/resources/META-INF/microprofile-config.properties). Cada prueba
 * levanta su propio contenedor, así que el circuito arranca cerrado.
 */
@EnableWeld
class WeighingGatewayTest {

    private static final LocalDate DAY = LocalDate.of(2026, 10, 19);
    private static final String UNAVAILABLE = "{\"error\":\"el sistema de balanzas no está disponible\"}";

    private final WeighingNodeStub node = WeighingNodeStub.start();

    // En WildFly las dos extensiones las ponen los subsistemas de Fault Tolerance y de Config
    @WeldSetup
    WeldInitiator weld = WeldInitiator.from(WeldInitiator.createWeld()
                    .addExtension(new FaultToleranceExtension())
                    .addExtension(new ConfigExtension())
                    .addBeanClasses(WeighingGateway.class, WeighingNodeClient.class, WeighingUnavailableFallback.class,
                            GeneralConfig.class))
            .addBeans(MockBean.of(new WeighingNodeSettings(node.url(), "test-key", Duration.ofSeconds(10)),
                    WeighingNodeSettings.class),
                    MockBean.of(new NoNodesLoaded(), PeripheralNodeServiceLocal.class))
            .build();

    @Inject
    WeighingGateway gateway;

    @AfterEach
    void stop() {
        node.close();
    }

    @Test
    void whenTheNodeAnswersItReturnsTheWeighings() {
        WeighingLookup.Found found = assertInstanceOf(WeighingLookup.Found.class, lookup());

        assertEquals(1, found.weighings().size());
        assertEquals(1, node.requests());
    }

    @Test
    void anUnavailableNodeIsRetriedAndThenDegrades() {
        node.answer(503, UNAVAILABLE);

        WeighingLookup.Unavailable unavailable = assertInstanceOf(WeighingLookup.Unavailable.class, lookup());

        assertEquals("el nodo respondió 503", unavailable.reason());
        // El intento y los dos reintentos
        assertEquals(3, node.requests());
    }

    @Test
    void aRejectedQueryIsNotRetried() {
        node.answer(401, "{\"error\":\"falta la clave del central o no es válida\"}");

        WeighingLookup.Unavailable unavailable = assertInstanceOf(WeighingLookup.Unavailable.class, lookup());

        assertTrue(unavailable.reason().contains("401"), unavailable.reason());
        assertEquals(1, node.requests());
    }

    @Test
    void rejectionsDoNotOpenTheCircuit() {
        node.answer(401, "{\"error\":\"falta la clave del central o no es válida\"}");

        for (int i = 0; i < 6; i++) {
            lookup();
        }

        // Cada consulta llegó al nodo: el nodo está andando, el problema es del central
        assertEquals(6, node.requests());
    }

    @Test
    void aHungNodeIsCutByTheTimeout() {
        node.delay(Duration.ofSeconds(5));

        long start = System.nanoTime();
        WeighingLookup.Unavailable unavailable = assertInstanceOf(WeighingLookup.Unavailable.class, lookup());
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertEquals("el nodo no respondió a tiempo", unavailable.reason());
        // Tres intentos de 300 ms, en vez de quedarse esperando 5 s en cada uno
        assertEquals(3, node.requests());
        assertTrue(elapsed.compareTo(Duration.ofSeconds(3)) < 0, elapsed.toString());
    }

    @Test
    void sustainedFailuresOpenTheCircuitAndTheNodeIsLeftAlone() {
        node.answer(503, UNAVAILABLE);
        // 3 pedidos fallidos; en la segunda consulta el cuarto completa la ventana y abre el circuito
        lookup();
        lookup();
        assertEquals(4, node.requests());

        long start = System.nanoTime();
        WeighingLookup.Unavailable unavailable = assertInstanceOf(WeighingLookup.Unavailable.class, lookup());
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        // Con el circuito abierto no se llama al nodo y la respuesta es inmediata
        assertEquals(4, node.requests());
        assertEquals("circuito abierto: no se consulta al nodo por ahora", unavailable.reason());
        assertTrue(elapsed.compareTo(Duration.ofMillis(200)) < 0, elapsed.toString());
    }

    @Test
    void whenTheNodeRecoversTheCircuitClosesAgain() throws InterruptedException {
        node.answer(503, UNAVAILABLE);
        lookup();
        lookup();
        assertInstanceOf(WeighingLookup.Unavailable.class, lookup());

        node.answer(200, WeighingNodeStub.ONE_WEIGHING);
        // En las pruebas el circuito vuelve a probar a los 400 ms (en el servidor, a los 30 s)
        Thread.sleep(600);

        assertInstanceOf(WeighingLookup.Found.class, lookup());
        assertInstanceOf(WeighingLookup.Found.class, lookup());
    }

    private WeighingLookup lookup() {
        return gateway.lookup("STP 9999", DAY, 42L);
    }

    // El administrador todavía no cargó nodos (RF-13): el cliente usa la dirección de la prueba
    private static final class NoNodesLoaded implements PeripheralNodeServiceLocal {

        @Override
        public WeighingNodeSettings weighingSettings() {
            return null;
        }

        @Override
        public List<PeripheralNodeView> list(Actor actor) {
            throw new UnsupportedOperationException();
        }

        @Override
        public PeripheralNodeView create(Actor actor, String kind, String name, String baseUrl, String apiKey,
                                         boolean enabled) {
            throw new UnsupportedOperationException();
        }

        @Override
        public PeripheralNodeView update(Actor actor, Long id, String name, String baseUrl, String apiKey,
                                         boolean enabled) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(Actor actor, Long id) {
            throw new UnsupportedOperationException();
        }
    }
}
