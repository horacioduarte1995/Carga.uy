package uy.carga.node;

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Singleton;
import uy.carga.node.domain.PositionEvent;
import uy.carga.node.jms.PositionPublisher;
import uy.carga.node.jms.PublishException;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Publicador falso para las pruebas. Al ser @Alternative con prioridad, CDI lo elige en lugar de
 * ArtemisPublisher, así que las pruebas no necesitan broker. @Singleton y no @ApplicationScoped
 * para que las pruebas reciban la instancia y no un proxy.
 */
@Alternative
@Priority(1)
@Singleton
public class RecordingPublisher implements PositionPublisher {

    private final List<List<PositionEvent>> batches = new CopyOnWriteArrayList<>();
    private final AtomicInteger calls = new AtomicInteger();
    private volatile boolean failing;

    @Override
    public void publish(List<PositionEvent> positions) throws PublishException {
        calls.incrementAndGet();
        if (failing) {
            throw new PublishException("broker caído", null);
        }
        batches.add(positions);
    }

    public List<List<PositionEvent>> batches() {
        return batches;
    }

    public int calls() {
        return calls.get();
    }

    public void failing(boolean failing) {
        this.failing = failing;
    }

    public void reset() {
        batches.clear();
        calls.set(0);
        failing = false;
    }
}
