package uy.carga.nodo.domain;

import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/**
 * La posición tal como el nodo la publica en eventPositionQueue. El contrato está en
 * contracts/position-event.schema.json: el central tiene su propia clase y las dos se prueban
 * contra ese esquema, sin compartir código entre los desplegables.
 */
// En nativo GraalVM asume un "mundo cerrado" y elimina lo que no se llama directo; Jackson crea
// este record por reflexión (treeToValue), así que hay que registrarlo para que no desaparezca.
@RegisterForReflection
public record PositionEvent(@NotBlank(message = "El id es obligatorio") String id,
                            @NotBlank(message = "La matrícula es obligatoria") String licensePlate,
                            @NotNull(message = "La fecha de registro es obligatoria") Instant measuredAt,
                            @Valid @NotNull(message = "Las coordenadas son obligatorias") Coordinates coordinates,
                            Instant receivedAt) {

    // receivedAt lo pone el nodo; si el celular manda uno, se pisa
    public PositionEvent withReceivedAt(Instant receivedAt) {
        return new PositionEvent(id, licensePlate, measuredAt, coordinates, receivedAt);
    }
}
