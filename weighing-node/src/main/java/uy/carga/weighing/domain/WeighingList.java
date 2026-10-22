package uy.carga.weighing.domain;

import io.quarkus.runtime.annotations.RegisterForReflection;

import java.time.LocalDate;
import java.util.List;

// Respuesta de GET /api/v1/weighings: si no hubo pesajes, la lista viene vacía y no es un 404
@RegisterForReflection
public record WeighingList(String licensePlate, LocalDate date, List<Weighing> weighings) {
}
