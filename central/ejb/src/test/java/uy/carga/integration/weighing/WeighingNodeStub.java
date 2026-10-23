package uy.carga.integration.weighing;

import com.sun.net.httpserver.HttpServer;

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

/**
 * Nodo de balanzas falso para las pruebas: un servidor HTTP del JDK en un puerto libre que
 * contesta lo que se le pida y cuenta los pedidos que recibe.
 */
final class WeighingNodeStub implements AutoCloseable {

    // Lo que devolvió el nodo real para STP 9999 (medido el 19/10 con curl)
    static final String ONE_WEIGHING = """
            {"licensePlate":"STP 9999","date":"2026-10-19","weighings":[{"id":"2e6f8a0c-4d2b-4e9a-b1c3-5f7d9e0a2c4e",\
            "tollStation":{"id":"PEAJE-SANTA-LUCIA","name":"Peaje Santa Lucía"},"measuredAt":"2026-10-19T12:30:00Z",\
            "grossWeightKg":46500.0}]}""";

    static final String NO_WEIGHINGS = """
            {"licensePlate":"STP 9999","date":"2026-10-09","weighings":[]}""";

    private final HttpServer server;
    private final ExecutorService executor;
    private final AtomicInteger requests = new AtomicInteger();

    private volatile int status = 200;
    private volatile String body = ONE_WEIGHING;
    private volatile Duration delay = Duration.ZERO;
    private volatile String lastPath;
    private volatile String lastQuery;
    private volatile String lastApiKey;

    private WeighingNodeStub(HttpServer server, ExecutorService executor) {
        this.server = server;
        this.executor = executor;
    }

    static WeighingNodeStub start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            // Un hilo por pedido: un pedido demorado no frena a los demás
            ExecutorService executor = Executors.newCachedThreadPool();
            server.setExecutor(executor);
            WeighingNodeStub stub = new WeighingNodeStub(server, executor);
            server.createContext("/", exchange -> {
                stub.requests.incrementAndGet();
                stub.lastPath = exchange.getRequestURI().getPath();
                stub.lastQuery = exchange.getRequestURI().getRawQuery();
                stub.lastApiKey = exchange.getRequestHeaders().getFirst("X-Api-Key");
                try {
                    Thread.sleep(stub.delay.toMillis());
                } catch (InterruptedException e) {
                    exchange.close();
                    return;
                }
                byte[] bytes = stub.body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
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

    WeighingNodeStub answer(int status, String body) {
        this.status = status;
        this.body = body;
        return this;
    }

    WeighingNodeStub delay(Duration delay) {
        this.delay = delay;
        return this;
    }

    URI url() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    int requests() {
        return requests.get();
    }

    String lastPath() {
        return lastPath;
    }

    String lastQuery() {
        return lastQuery;
    }

    String lastApiKey() {
        return lastApiKey;
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
