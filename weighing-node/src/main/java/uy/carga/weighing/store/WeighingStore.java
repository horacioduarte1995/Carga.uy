package uy.carga.weighing.store;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import uy.carga.weighing.domain.Weighing;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Los pesajes que registraron las balanzas. Este nodo simula el Sistema de Balanzas, así que
 * los toma de weighings.json, que coincide con los vehículos de prueba del central: STP 4521
 * pesa lo normal en Santa Lucía y pasa con exceso de carga por Mercedes (el caso de la demo,
 * porque tiene la Guía de Postman), y STP 9999, que no tiene Guía, también viene con exceso.
 * El resto del archivo es el juego de RF-15; esos cuatro registros no se tocan porque los tests
 * cuentan los de STP 4521 y STP 9999.
 *
 * Las fechas se calculan al arrancar: si el nodo queda prendido varios días, hay que
 * reiniciarlo para volver a tener pesajes de hoy. @Startup lo carga al arrancar, así un
 * weighings.json roto aparece enseguida y no en la primera consulta.
 */
@Startup
@ApplicationScoped
public class WeighingStore {

    // El día que pide el central es el de Uruguay (contrato): un pesaje de las 23:30 en
    // Montevideo ya es del día siguiente en UTC
    static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    private static final String SEED = "weighings.json";

    private final List<Stored> weighings;

    public WeighingStore(ObjectMapper json) {
        LocalDate today = LocalDate.now(URUGUAY);
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(SEED)) {
            if (in == null) {
                throw new IllegalStateException("No está " + SEED + " en el classpath");
            }
            weighings = Arrays.stream(json.readValue(in, SeedWeighing[].class))
                    .map(seed -> new Stored(normalize(seed.licensePlate()), seed.toWeighing(today, URUGUAY)))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + SEED, e);
        }
    }

    public List<Weighing> find(String licensePlate, LocalDate date) {
        String plate = normalize(licensePlate);
        return weighings.stream()
                .filter(stored -> stored.plate().equals(plate))
                .map(Stored::weighing)
                .filter(weighing -> LocalDate.ofInstant(weighing.measuredAt(), URUGUAY).equals(date))
                .sorted(Comparator.comparing(Weighing::measuredAt))
                .toList();
    }

    // "STP 4521", "stp4521" y "STP-4521" son el mismo vehículo: sin esto, una diferencia de
    // formato daría una lista vacía y el central creería que no hubo pesajes
    static String normalize(String licensePlate) {
        return licensePlate.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    private record Stored(String plate, Weighing weighing) {
    }
}
