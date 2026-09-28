package uy.carga.domain;

import  jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;


public record PositionEvent(@NotNull @NotBlank String id,
                            @NotNull @NotBlank String licensePlate,
                            @NotNull(message = "La fecha de registro es obligatoria")
                             Instant measuredAt,
                            @Valid @NotNull Coordinates coordinates, Instant receivedAt) { }
