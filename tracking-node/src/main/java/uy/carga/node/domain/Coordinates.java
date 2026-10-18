package uy.carga.node.domain;

import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

// En nativo GraalVM asume un "mundo cerrado" y elimina lo que no se llama directo; Jackson crea
// este record por reflexión (treeToValue), así que hay que registrarlo para que no desaparezca.
@RegisterForReflection
public record Coordinates(
        @NotNull(message = "latitude is required")
        @DecimalMin(value = "-90.0", message = "latitude must be greater than or equal to -90")
        @DecimalMax(value = "90.0", message = "latitude must be less than or equal to 90")
        Double latitude,
        @NotNull(message = "longitude is required")
        @DecimalMin(value = "-180.0", message = "longitude must be greater than or equal to -180")
        @DecimalMax(value = "180.0", message = "longitude must be less than or equal to 180")
        Double longitude) { }
