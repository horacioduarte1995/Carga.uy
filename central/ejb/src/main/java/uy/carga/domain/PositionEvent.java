package uy.carga.domain;

import  jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;


// Las mismas reglas que el contrato (contracts/position-event.schema.json)
public record PositionEvent(@NotNull @Pattern(regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") String id,
                            @NotNull @NotBlank @Size(max = 255) String licensePlate,
                            @NotNull(message = "La fecha de registro es obligatoria")
                             Instant measuredAt,
                            @Valid @NotNull Coordinates coordinates, Instant receivedAt) { }
