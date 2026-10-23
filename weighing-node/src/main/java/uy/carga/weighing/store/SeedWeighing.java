package uy.carga.weighing.store;

import io.quarkus.runtime.annotations.RegisterForReflection;
import uy.carga.weighing.domain.Weighing;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * Un pesaje de prueba de weighings.json. La fecha va como "hace cuántos días" y la hora en hora
 * de Uruguay, así los datos siempre caen cerca de hoy y no hay que editarlos cada vez que se
 * prueba.
 */
@RegisterForReflection
record SeedWeighing(String id,
                    String licensePlate,
                    String tollStationId,
                    String tollStationName,
                    int daysAgo,
                    LocalTime time,
                    double grossWeightKg) {

    Weighing toWeighing(LocalDate today, ZoneId zone) {
        return new Weighing(id,
                new Weighing.TollStation(tollStationId, tollStationName),
                today.minusDays(daysAgo).atTime(time).atZone(zone).toInstant(),
                grossWeightKg);
    }
}
