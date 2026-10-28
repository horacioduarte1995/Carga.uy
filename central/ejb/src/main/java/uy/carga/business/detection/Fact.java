package uy.carga.business.detection;

import uy.carga.domain.Coordinates;

import java.time.Instant;

/**
 * Hecho que reporta un nodo periférico y que evalúan las reglas. El id lo genera el origen
 * (AD-03): reprocesar el mismo hecho da la misma clave y no abre otro caso.
 */
public sealed interface Fact {

    String id();

    String licensePlate();

    Instant measuredAt();

    // Cómo se nombra el hecho en la evidencia que lee el usuario
    String description();

    // Posición GPS que llega por el nodo de tracking (CUC-06). Sin coordenadas, el desvío de ruta
    // no se evalúa
    record Position(String id, String licensePlate, Instant measuredAt, Coordinates coordinates) implements Fact {

        public Position(String id, String licensePlate, Instant measuredAt) {
            this(id, licensePlate, measuredAt, null);
        }

        @Override
        public String description() {
            return "posición " + id;
        }
    }

    // Pesaje de una balanza de peaje (contracts/weighing-node.openapi.yaml)
    record Weighing(String id, String licensePlate, Instant measuredAt, String tollStation, double grossWeightKg)
            implements Fact {

        @Override
        public String description() {
            return "pesaje " + id + " en " + tollStation;
        }
    }
}
