package uy.carga.node.jms;

import uy.carga.node.domain.PositionEvent;

import java.util.List;

public interface PositionPublisher {

    /** Publica el lote entero o nada (R1.4). */
    void publish(List<PositionEvent> positions) throws PublishException;
}
