package uy.carga.nodo.batch;

import io.quarkus.runtime.annotations.RegisterForReflection;

// En nativo GraalVM asume un "mundo cerrado" y elimina lo que no se llama directo; Jackson lee
// los campos de este record por reflexión al escribir la respuesta, así que hay que registrarlo.
@RegisterForReflection
public record Rejection(String id, String reason) { }
