package uy.carga.nodo.domain;

import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * La posición tal como el nodo la publica en eventPositionQueue. El contrato está en
 * contracts/position-event.schema.json: el central tiene su propia clase y las dos se prueban
 * contra ese esquema, sin compartir código entre los desplegables.
 *
 * El id es un UUID (R2.5): el central descarta los repetidos por id, así que tiene que ser único
 * entre todos los celulares. La matrícula llega hasta 255, el largo de su columna: con más, el
 * central fallaba al insertar cuando el lote ya había recibido su 202.
 */
// En nativo GraalVM asume un "mundo cerrado" y elimina lo que no se llama directo; Jackson crea
// este record por reflexión (treeToValue), así que hay que registrarlo para que no desaparezca.
@RegisterForReflection
public record PositionEvent(@NotNull(message = "El id es obligatorio")
                            @Pattern(regexp = PositionEvent.UUID_PATTERN, message = "El id debe ser un UUID") String id,
                            @NotBlank(message = "La matrícula es obligatoria")
                            @Size(max = 255, message = "La matrícula admite hasta 255 caracteres") String licensePlate,
                            @NotNull(message = "La fecha de registro es obligatoria") Instant measuredAt,
                            @Valid @NotNull(message = "Las coordenadas son obligatorias") Coordinates coordinates,
                            Instant receivedAt) {

    // 8-4-4-4-12 en hexadecimal, de cualquier versión. La RFC 9562 admite mayúsculas y minúsculas
    // (§4) y no pide revisar la versión al leerlo (§6.12).
    static final String UUID_PATTERN = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";

    // receivedAt lo pone el nodo; si el celular manda uno, se pisa
    public PositionEvent withReceivedAt(Instant receivedAt) {
        return new PositionEvent(id, licensePlate, measuredAt, coordinates, receivedAt);
    }
}
