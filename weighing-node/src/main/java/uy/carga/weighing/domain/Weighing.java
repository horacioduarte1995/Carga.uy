package uy.carga.weighing.domain;

import io.quarkus.runtime.annotations.RegisterForReflection;

import java.time.Instant;

/**
 * Un pesaje tal como lo devuelve el nodo (contracts/weighing-node.openapi.yaml). El id es fijo
 * para cada pesaje: el central lo usa como clave del caso de exceso de carga, así que consultar
 * dos veces el mismo pesaje no abre dos casos (AD-03).
 */
// En nativo, Jackson escribe los records por reflexión y hay que registrarlos
@RegisterForReflection
public record Weighing(String id, TollStation tollStation, Instant measuredAt, double grossWeightKg) {

    @RegisterForReflection
    public record TollStation(String id, String name) {
    }
}
